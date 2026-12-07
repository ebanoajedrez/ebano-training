package es.ebano.training

import android.content.Context
import java.io.File

/**
 * La preparación de la app: nada más instalarla se baja sola lo que hace falta para entrenar
 * sin conexión —Maia, la red de análisis y la biblioteca de ejercicios—.
 */
object Preparacion {

    /** El paquete de ejercicios del club, en Drive. */
    const val BIBLIOTECA_URL =
        "https://github.com/ebanoajedrez/ebano-training/releases/download/datos-v1/biblioteca.db"

    /** Huella de la biblioteca publicada (387.000 ejercicios). */
    const val BIBLIOTECA_SHA256 =
        "6b3e8ce01fefcbe785216c1867696d95428b6e01cd2f30bbda389facb5448f5b"

    data class Estado(val maia: Boolean, val red: Boolean, val biblioteca: Boolean) {
        val completa: Boolean get() = maia && red && biblioteca
    }

    fun estado(context: Context): Estado = Estado(
        maia = Modelos.disponibles(context).isNotEmpty(),
        red = Modelos.red(context) != null,
        biblioteca = Biblioteca.existe(context)
    )

    /** Lo que falta, con su nombre para contarlo. */
    fun pendientes(context: Context): List<String> {
        val e = estado(context)
        val lista = ArrayList<String>()
        if (!e.maia) lista.add("Maia")
        if (!e.red) lista.add("análisis")
        if (!e.biblioteca) lista.add("ejercicios")
        return lista
    }

    /**
     * Descarga seguida de lo que falte. `progreso` recibe el texto de la tarea y el avance;
     * `fin` recibe cuántas fallaron. Se llama desde un hilo de fondo.
     */
    /** La descarga ya comprueba tamaño y huella antes de renombrar: aquí solo se mira si vino. */
    private fun comprobado(remoto: Modelos.Remoto, f: java.io.File?): Boolean = f != null

    fun ejecutar(
        context: Context,
        progreso: (texto: String, hecho: Long, total: Long) -> Unit,
        fin: (fallos: Int) -> Unit
    ) {
        var fallos = 0

        if (Modelos.disponibles(context).isEmpty()) {
            val remoto = Modelos.CATALOGO.first()
            val destino = File(Modelos.carpeta(context), remoto.archivo)
            val f = Descargas.descargar(
                remoto.url, destino, remoto.bytes,
                progreso = { h, t -> progreso("Maia 23M", h, t) },
                sha256Esperado = remoto.sha256
            )
            if (!comprobado(remoto, f)) fallos++
        }

        if (Modelos.red(context) == null) {
            val remoto = Modelos.RED
            val destino = File(Modelos.carpeta(context), remoto.archivo)
            val f = Descargas.descargar(
                remoto.url, destino, remoto.bytes,
                progreso = { h, t -> progreso("Análisis (Stockfish)", h, t) },
                sha256Esperado = remoto.sha256
            )
            if (!comprobado(remoto, f)) fallos++
        }

        if (!Biblioteca.existe(context)) {
            val temporal = File(context.cacheDir, "biblioteca.descarga")
            val f = Descargas.descargar(
                BIBLIOTECA_URL, temporal, 0L,
                progreso = { h, t -> progreso("Ejercicios", h, t) },
                sha256Esperado = BIBLIOTECA_SHA256
            )
            if (f == null) {
                fallos++
            } else {
                progreso("Preparando los ejercicios", 0, 0)
                if (!Biblioteca.instalar(context, f)) fallos++
                f.delete()
            }
        }

        fin(fallos)
    }
}
