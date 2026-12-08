package es.ebano.training

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * El catálogo vivo del club: un JSON en el repositorio con los PGN que se van añadiendo. La app lo
 * consulta cuando el monitor toca «Buscar nuevos del club» y se baja solo lo que falte o haya
 * cambiado, sin publicar una versión nueva del APK.
 */
object Club {

    /** Se sirve por raw.githubusercontent.com, que no tiene el límite de la API de GitHub. */
    const val CATALOGO =
        "https://raw.githubusercontent.com/ebanoajedrez/ebano-training/main/catalogo-club/catalogo.json"

    data class Pack(
        val id: String,
        val titulo: String,
        val version: Int,
        val bytes: Long,
        val sha256: String,
        val url: String
    )

    private fun prefs(c: Context) = c.getSharedPreferences("club", Context.MODE_PRIVATE)

    fun versionGuardada(c: Context, id: String): Int = prefs(c).getInt("v_$id", 0)

    /** Lee el catálogo del repositorio. Devuelve null si no hay red o el JSON no vale. */
    fun catalogo(timeoutMs: Int = 4000): List<Pack>? {
        var conexion: HttpURLConnection? = null
        return try {
            conexion = (URL(CATALOGO).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("User-Agent", "EbanoTraining")
            }
            if (conexion.responseCode !in 200..299) return null
            val texto = conexion.inputStream.bufferedReader().use { it.readText() }
            val raiz = JSONObject(texto)
            val packs = raiz.optJSONArray("packs") ?: return emptyList()
            (0 until packs.length()).mapNotNull { i ->
                val p = packs.optJSONObject(i) ?: return@mapNotNull null
                val id = p.optString("id")
                val url = p.optString("url")
                if (id.isBlank() || url.isBlank()) return@mapNotNull null
                Pack(
                    id = id,
                    titulo = p.optString("titulo", id),
                    version = p.optInt("version", 1),
                    bytes = p.optLong("bytes", 0),
                    sha256 = p.optString("sha256", ""),
                    url = url
                )
            }
        } catch (e: Exception) {
            null
        } finally {
            conexion?.disconnect()
        }
    }

    /**
     * Se baja los packs nuevos o actualizados a `filesDir/aprende` y devuelve cuántos han entrado.
     * Usa la misma descarga con huella que los modelos.
     */
    fun actualizar(c: Context, packs: List<Pack>): Int {
        val carpeta = File(c.filesDir, "aprende").apply { mkdirs() }
        var nuevos = 0
        for (p in packs) {
            if (versionGuardada(c, p.id) >= p.version) continue
            val destino = File(carpeta, "${p.id}.pgn")
            val f = Descargas.descargar(
                p.url, destino, p.bytes,
                sha256Esperado = p.sha256
            ) ?: continue
            prefs(c).edit().putInt("v_${p.id}", p.version).apply()
            nuevos++
        }
        // los packs que se bajaron del club y ya no están en el catálogo se borran del teléfono:
        // así no se quedan los estudios viejos mezclados con los nuevos
        val enCatalogo = packs.map { it.id }.toSet()
        val instalados = prefs(c).getStringSet("instalados", emptySet()) ?: emptySet()
        val sobran = instalados - enCatalogo
        // se borra recorriendo la carpeta: así no depende de cómo esté montada
        carpeta.listFiles()?.forEach { f ->
            val id = f.name.removeSuffix(".pgn")
            if (f.isFile && f.name.endsWith(".pgn") && id in sobran) {
                f.delete()
                prefs(c).edit().remove("v_$id").apply()
            }
        }
        prefs(c).edit().putStringSet("instalados", (instalados - sobran) + enCatalogo).apply()
        return nuevos
    }
}
