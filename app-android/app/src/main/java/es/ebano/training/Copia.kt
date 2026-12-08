package es.ebano.training

import android.content.Context
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Copia de seguridad de los datos del alumno en un .zip: perfil, progreso, ajustes, ejercicios
 * (por dónde va), partidas guardadas y PGN de Aprende. Sirve para cambiar de móvil sin empezar de cero.
 *
 * Nada sale del teléfono: el archivo lo elige el usuario en sus Documentos o Drive.
 */
object Copia {

    /** Ficheros de preferencias que se guardan. */
    private val PREFERENCIAS = listOf(
        "perfil.xml", "progreso.xml", "ajustes.xml", "recorrido.xml", "club.xml"
    )

    /** Carpetas dentro de filesDir que se incluyen. */
    private val CARPETAS = listOf("partidas", "aprende")

    fun exportar(c: Context, salida: OutputStream): Int {
        var n = 0
        ZipOutputStream(salida).use { zip ->
            for (nombre in PREFERENCIAS) {
                val f = File(c.filesDir.parentFile, "shared_prefs/$nombre")
                if (f.exists()) {
                    zip.putNextEntry(ZipEntry("prefs/$nombre"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    n++
                }
            }
            for (carpeta in CARPETAS) {
                val dir = File(c.filesDir, carpeta)
                if (!dir.exists()) continue
                dir.listFiles()?.filter { it.isFile }?.forEach { f ->
                    zip.putNextEntry(ZipEntry("$carpeta/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    n++
                }
            }
            // una nota para quien abra el zip por curiosidad
            zip.putNextEntry(ZipEntry("LEEME.txt"))
            zip.write(
                ("Copia de ÉbanoTraining\n\nPerfil, EBANELO, partidas guardadas y PGN de Aprende.\n" +
                    "Para restaurarla: Ajustes → Importar mis datos (.zip).\n").toByteArray()
            )
            zip.closeEntry()
        }
        return n
    }

    fun importar(c: Context, entrada: InputStream): Int {
        var n = 0
        ZipInputStream(entrada).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val nombre = e.name
                val destino = when {
                    nombre.startsWith("prefs/") ->
                        File(c.filesDir.parentFile, "shared_prefs/" + nombre.removePrefix("prefs/"))
                    nombre.startsWith("partidas/") ->
                        File(File(c.filesDir, "partidas"), nombre.removePrefix("partidas/"))
                    nombre.startsWith("aprende/") ->
                        File(File(c.filesDir, "aprende"), nombre.removePrefix("aprende/"))
                    else -> null
                }
                if (destino != null && !e.isDirectory) {
                    destino.parentFile?.mkdirs()
                    destino.outputStream().use { zip.copyTo(it) }
                    n++
                }
                zip.closeEntry()
            }
        }
        return n
    }
}
