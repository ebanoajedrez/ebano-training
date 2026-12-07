package es.ebano.training

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Descarga de los ficheros grandes (modelos, red de análisis y biblioteca) con lo necesario para una
 * conexión móvil inestable: se comprueba el espacio libre, se baja sobre un `.part` y, si se corta,
 * se reanuda con la cabecera Range; la huella SHA-256 se comprueba antes de dar el archivo por bueno.
 */
object Descargas {

    /**
     * Copia `url` en `destino`; devuelve el fichero o null si falla o se cancela.
     *
     * @param tamanoEsperado bytes que debe tener (0 si no se sabe).
     * @param sha256Esperado huella SHA-256 (vacío si no se quiere comprobar).
     */
    fun descargar(
        url: String,
        destino: File,
        tamanoEsperado: Long = 0,
        progreso: (hecho: Long, total: Long) -> Unit = { _, _ -> },
        cancelado: () -> Boolean = { false },
        sha256Esperado: String = ""
    ): File? {
        val carpeta = destino.parentFile ?: return null
        carpeta.mkdirs()
        val temporal = File(carpeta, destino.name + ".part")

        // 1) espacio libre: hace falta el archivo entero y un poco de margen
        if (tamanoEsperado > 0) {
            val libre = carpeta.usableSpace
            if (libre in 1 until (tamanoEsperado * 11 / 10)) {
                temporal.delete()
                return null
            }
        }

        var conexion: HttpURLConnection? = null
        try {
            // 2) si hay un .part a medias, se sigue desde donde se quedó
            var desde = if (temporal.exists()) temporal.length() else 0L
            conexion = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20000
                readTimeout = 30000
                setRequestProperty("User-Agent", "EbanoTraining")
                if (desde > 0) setRequestProperty("Range", "bytes=$desde-")
            }
            val codigo = conexion.responseCode
            if (codigo !in 200..299) return null

            if (desde > 0 && codigo == HttpURLConnection.HTTP_OK) {
                // el servidor no admite reanudar: se empieza de cero
                desde = 0
                temporal.delete()
            }
            val total = if (conexion.contentLengthLong > 0) conexion.contentLengthLong + desde
            else tamanoEsperado

            conexion.inputStream.use { entrada ->
                java.io.FileOutputStream(temporal, desde > 0).use { salida ->
                    val buffer = ByteArray(64 * 1024)
                    var hecho = desde
                    progreso(hecho, total)
                    while (true) {
                        if (cancelado()) {
                            // se deja el .part para poder reanudar la próxima vez
                            return null
                        }
                        val leidos = entrada.read(buffer)
                        if (leidos < 0) break
                        salida.write(buffer, 0, leidos)
                        hecho += leidos
                        progreso(hecho, total)
                    }
                }
            }

            // 3) tamaño y huella antes de renombrar: si algo no cuadra, no se toca el bueno
            if (total > 0 && temporal.length() != total) return null
            if (sha256Esperado.isNotEmpty()) {
                val huella = sha256(temporal)
                if (huella.isEmpty() || huella != sha256Esperado) {
                    temporal.delete()
                    return null
                }
            }
            if (destino.exists()) destino.delete()
            return if (temporal.renameTo(destino)) destino else null
        } catch (e: Exception) {
            // se conserva el .part: al reintentar se reanuda
            return null
        } finally {
            conexion?.disconnect()
        }
    }

    fun sha256(f: File): String = try {
        val resumen = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { entrada ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = entrada.read(buffer)
                if (n < 0) break
                resumen.update(buffer, 0, n)
            }
        }
        resumen.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        ""
    }
}
