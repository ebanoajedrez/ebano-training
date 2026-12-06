package es.ebano.training

import android.content.Context

/**
 * Por dónde vas en cada tipo de ejercicio: cuántas posiciones llevas vistas de ese tema y cuántas
 * vueltas has dado (cuando terminas todas, se empieza otra vez y se marca ×2, ×3…).
 */
object Recorrido {

    private const val FICHERO = "recorrido"

    private fun prefs(c: Context) = c.getSharedPreferences(FICHERO, Context.MODE_PRIVATE)

    private fun clave(tema: String, dif: String?) = "$tema|${dif ?: "todas"}"

    /** Cuántas llevas vistas de este tema y dificultad. */
    fun hechas(c: Context, tema: String, dif: String?): Int =
        prefs(c).getInt("hechas_" + clave(tema, dif), 0)

    fun guardarHechas(c: Context, tema: String, dif: String?, cuantas: Int) {
        prefs(c).edit().putInt("hechas_" + clave(tema, dif), cuantas.coerceAtLeast(0)).apply()
    }

    /** Cuántas vueltas completas llevas. */
    fun vueltas(c: Context, tema: String, dif: String?): Int =
        prefs(c).getInt("vueltas_" + clave(tema, dif), 0)

    fun sumarVuelta(c: Context, tema: String, dif: String?) {
        val v = vueltas(c, tema, dif) + 1
        prefs(c).edit()
            .putInt("vueltas_" + clave(tema, dif), v)
            .putInt("hechas_" + clave(tema, dif), 0)
            .apply()
    }

    /** El total del tema, para la barra. */
    fun total(c: Context, tema: String, dif: String?): Int {
        val todas = Biblioteca.cuantasDe(c, tema)
        return when (dif) {
            "facil", "medio", "dificil" -> todas / 3   // aproximado; el exacto no hace falta para la barra
            else -> todas
        }
    }

    /** Del 0 al 100, para pintar la barra. */
    fun porcentaje(c: Context, tema: String, dif: String?): Int {
        val t = total(c, tema, dif)
        if (t <= 0) return 0
        return (100 * hechas(c, tema, dif) / t).coerceIn(0, 100)
    }
}
