package es.ebano.training

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Partidas guardadas como archivos .pgn dentro de la app (nada sale del teléfono si no se comparte). */
class GameStore(context: Context) {

    private val carpeta = File(context.filesDir, "partidas").apply { mkdirs() }

    fun lista(): List<File> =
        carpeta.listFiles { f -> f.isFile && f.name.endsWith(".pgn") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun nombreNuevo(blancas: String, negras: String): String {
        val marca = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        return "$marca-${limpiar(blancas)}-${limpiar(negras)}.pgn"
    }

    fun guardar(nombre: String, pgn: String): File {
        val f = File(carpeta, if (nombre.endsWith(".pgn")) nombre else "$nombre.pgn")
        f.writeText(pgn)
        return f
    }

    fun leer(f: File): String = f.readText()

    fun borrar(f: File): Boolean = f.delete()

    /** Título legible: los nombres del PGN, no el nombre del archivo. */
    fun titulo(f: File): String {
        val cab = try {
            Pgn.leer(leer(f))?.cabeceras
        } catch (e: Exception) {
            null
        } ?: return f.name.removeSuffix(".pgn").replace('_', ' ')
        val blancas = cab["White"].orEmpty().ifBlank { "Blancas" }
        val negras = cab["Black"].orEmpty().ifBlank { "Negras" }
        return "$blancas – $negras"
    }

    /** Resultado declarado en el PGN (1-0, 0-1, 1/2-1/2). */
    fun resultado(f: File): String = try {
        Pgn.leer(leer(f))?.cabeceras?.get("Result") ?: "*"
    } catch (e: Exception) {
        "*"
    }

    private fun limpiar(s: String): String =
        s.trim().replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').ifEmpty { "sin_nombre" }
}
