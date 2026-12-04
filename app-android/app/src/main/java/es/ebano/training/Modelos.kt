package es.ebano.training

import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.File

/** Los modelos de Maia viven fuera del APK, como paquetes: el APK se queda en menos de 1 MB. */
object Modelos {

    fun carpeta(context: Context): File = File(context.filesDir, "modelos").apply { mkdirs() }

    fun disponibles(context: Context): List<File> =
        carpeta(context).listFiles { f -> f.isFile && f.name.endsWith(".onnx") }
            ?.sortedBy { it.length() }
            ?: emptyList()

    /** La red de Stockfish (nn-*.nnue), si está instalada. */
    fun red(context: Context): File? =
        carpeta(context).listFiles { f -> f.isFile && f.name.endsWith(".nnue") }?.firstOrNull()

    /** Copia un .onnx elegido con el selector de archivos a la carpeta de modelos. */
    fun importar(context: Context, uri: Uri): File? = try {
        val nombre = nombreDe(context, uri) ?: "maia.onnx"
        val destino = File(carpeta(context), nombre)
        context.contentResolver.openInputStream(uri)?.use { entrada ->
            destino.outputStream().use { salida -> entrada.copyTo(salida) }
        }
        if (destino.exists() && destino.length() > 1024) destino else null
    } catch (e: Exception) {
        null
    }

    private fun nombreDe(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        var nombre: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex("_display_name")
            if (idx >= 0 && c.moveToFirst()) nombre = c.getString(idx)
        }
        return nombre ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    fun etiqueta(archivo: File): String {
        val mb = archivo.length() / (1024.0 * 1024.0)
        val nombre = archivo.name.removeSuffix(".onnx")
        return "$nombre (%.0f MB)".format(mb)
    }

    fun esAndroid(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

    /** Un modelo que la app puede bajar sola, con su tamaño y su huella para comprobarlo. */
    class Remoto(
        val nombre: String,
        val archivo: String,
        val url: String,
        val bytes: Long,
        val sha256: String
    ) {
        val etiqueta: String get() = "%.0f MB".format(bytes / (1024.0 * 1024.0))
    }

    /**
     * De dónde se descargan los modelos. Ahora mismo el sitio público donde están publicados
     * (Hugging Face, sin registro). Cuando el proyecto se publique en GitHub, basta cambiar BASE
     * por la dirección de la release: https://github.com/<usuario>/ebonotraining/releases/download/...
     */
    private const val BASE = "https://huggingface.co/cstr/maia3-onnx-int32/resolve/main/"

    /** La red de Stockfish, para el análisis. Se descarga aparte, como los modelos. */
    val RED = Remoto(
        "Red de Stockfish (análisis)", "nn-1a298aa575a0.nnue",
        "https://data.stockfishchess.org/nn/nn-1a298aa575a0.nnue",
        98511183L, "1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2"
    )

    val CATALOGO = listOf(
        Remoto(
            "Maia 23M (recomendado)", "maia3_23m.onnx", BASE + "maia3_23m_int32.onnx",
            92501472L, "6d4c5fca95570c0100aa76e615538218cb2214d40ce375bf85b3c5825100441d"
        ),
        Remoto(
            "Maia 5M (ligero, para móviles modestos)", "maia3_5m.onnx", BASE + "maia3_5m_int32.onnx",
            22423285L, "f7734c6f6e88821b1373225102e2f6063f86223f064978a30630a592e2af3e87"
        )
    )
}
