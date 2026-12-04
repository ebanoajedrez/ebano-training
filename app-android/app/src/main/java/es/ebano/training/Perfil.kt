package es.ebano.training

import android.content.Context

/**
 * Quién juega: nombre, FIDE ID y sus Elo. Se guarda en el propio teléfono y se usa para las
 * cabeceras de los PGN (White) y para el análisis («tu jugada»).
 */
object Perfil {

    private const val FICHERO = "perfil"

    data class Datos(
        val nombre: String,
        val fide: String,
        val clasico: Int,
        val rapido: Int,
        val blitz: Int
    ) {
        val vacio: Boolean get() = nombre.isBlank() && fide.isBlank()
        /** «1234 · 1200 · 1150» */
        val elos: String get() = "$clasico · $rapido · $blitz"
    }

    fun leer(context: Context): Datos {
        val p = context.getSharedPreferences(FICHERO, Context.MODE_PRIVATE)
        return Datos(
            nombre = p.getString("nombre", "") ?: "",
            fide = p.getString("fide", "") ?: "",
            clasico = p.getInt("clasico", 0),
            rapido = p.getInt("rapido", 0),
            blitz = p.getInt("blitz", 0)
        )
    }

    fun guardar(context: Context, datos: Datos) {
        context.getSharedPreferences(FICHERO, Context.MODE_PRIVATE).edit()
            .putString("nombre", datos.nombre.trim())
            .putString("fide", datos.fide.trim())
            .putInt("clasico", datos.clasico)
            .putInt("rapido", datos.rapido)
            .putInt("blitz", datos.blitz)
            .apply()
    }

    /** El nombre para el PGN: el del perfil o «Alumno». */
    fun nombreOAlumno(context: Context): String =
        leer(context).nombre.ifBlank { "Alumno" }
}
