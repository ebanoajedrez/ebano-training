package es.ebano.training

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Descarga de modelos: solo cuando el usuario lo pide, con progreso y comprobación de tamaño. */
object Descargas {

    /** Copia `url` en `destino`; devuelve el fichero o null si falla o se cancela. */
    fun descargar(
        url: String,
        destino: File,
        tamanoEsperado: Long = 0,
        progreso: (hecho: Long, total: Long) -> Unit = { _, _ -> },
        cancelado: () -> Boolean = { false }
    ): File? {
        var conexion: HttpURLConnection? = null
        val temporal = File(destino.parentFile, destino.name + ".parcial")
        try {
            conexion = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20000
                readTimeout = 30000
                setRequestProperty("User-Agent", "EbanoTraining")
            }
            if (conexion.responseCode !in 200..299) return null
            val total = if (conexion.contentLengthLong > 0) conexion.contentLengthLong else tamanoEsperado
            conexion.inputStream.use { entrada ->
                temporal.outputStream().use { salida ->
                    val buffer = ByteArray(64 * 1024)
                    var hecho = 0L
                    while (true) {
                        if (cancelado()) {
                            salida.close()
                            temporal.delete()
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
            if (total > 0 && temporal.length() != total) {
                temporal.delete()
                return null
            }
            destino.parentFile?.mkdirs()
            if (destino.exists()) destino.delete()
            return if (temporal.renameTo(destino)) destino else null
        } catch (e: Exception) {
            temporal.delete()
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
