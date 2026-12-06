package es.ebano.training

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * El progreso del jugador y su gamificación:
 *
 * - **EBANELO**: la puntuación propia del club. Sube resolviendo ejercicios, ganando partidas y
 *   jugando finales; baja poco cuando las cosas salen mal.
 * - **Peones, caballo y estrella**: cada día se pueden ganar 3 peones (una partida, 5 ejercicios,
 *   un análisis). Los 3 peones dan el **caballo del día**. Tres días seguidos con caballo dan una
 *   **estrella**.
 * - **Tiempo de uso**: se cuenta el rato con la app abierta; a la hora se avisa para parar.
 */
object Progreso {

    const val EBANELO_INICIAL = 800
    const val MAX_EJERCICIOS_DIA = 25      // tope de puntos por ejercicios y análisis
    const val MAX_PARTIDAS_DIA = 50        // tope de puntos por partidas y finales
    const val MINUTOS_LIMITE = 60
    const val MINUTOS_EXTRA = 5
    const val EXTRAS_MAXIMOS = 2

    private const val FICHERO = "progreso"

    /** Lo que se puede ganar en un día. */
    enum class Premio { PEON, CABALLO, ESTRELLA }

    /** Lo que ha pasado hoy. */
    data class Dia(
        val fecha: String,
        val peones: Int,
        val caballo: Boolean,
        val estrella: Boolean,
        val minutos: Int,
        val extras: Int,
        val partidas: Int,
        val ejercicios: Int,
        val aciertos: Int
    )

    // ------------------------------------------------------------------ lectura

    private fun prefs(c: Context) = c.getSharedPreferences(FICHERO, Context.MODE_PRIVATE)

    fun ebanelo(c: Context): Int = prefs(c).getInt("ebanelo", EBANELO_INICIAL)
    fun ebaneloMaximo(c: Context): Int = prefs(c).getInt("ebanelo_max", ebanelo(c))
    fun totalEjercicios(c: Context): Int = prefs(c).getInt("total_ejercicios", 0)
    fun totalPartidas(c: Context): Int = prefs(c).getInt("total_partidas", 0)
    fun racha(c: Context): Int = prefs(c).getInt("racha", 0)
    fun estrellas(c: Context): Int = prefs(c).getInt("estrellas", 0)

    fun hoy(c: Context): Dia {
        val p = prefs(c)
        val fecha = hoyTexto()
        val delDia = if (p.getString("dia", "") == fecha) fecha else fecha
        val mismoDia = p.getString("dia", "") == fecha
        return Dia(
            fecha = delDia,
            peones = if (mismoDia) p.getInt("peones", 0) else 0,
            caballo = mismoDia && p.getBoolean("caballo", false),
            estrella = mismoDia && p.getBoolean("estrella_hoy", false),
            minutos = if (mismoDia) p.getInt("minutos", 0) else 0,
            extras = if (mismoDia) p.getInt("extras", 0) else 0,
            partidas = if (mismoDia) p.getInt("partidas_hoy", 0) else 0,
            ejercicios = if (mismoDia) p.getInt("ejercicios_hoy", 0) else 0,
            aciertos = if (mismoDia) p.getInt("aciertos_hoy", 0) else 0
        )
    }

    /** Últimos días, del más reciente al más antiguo (para la pantalla de progreso). */
    fun historial(c: Context): List<JSONObject> {
        val crudo = prefs(c).getString("historial", "[]") ?: "[]"
        return try {
            val arr = JSONArray(crudo)
            (0 until arr.length()).map { arr.getJSONObject(it) }.reversed()
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ------------------------------------------------------------------ eventos

    /** Un ejercicio resuelto: 2 puntos, o 1 si has usado la pista. Con tope diario. */
    fun ejercicioResuelto(c: Context, conPista: Boolean, distancia: Int): Premio? {
        val base = if (conPista) 1 else 2
        sumarConTope(c, base, "puntos_ejercicios_hoy", MAX_EJERCICIOS_DIA, "ejercicio resuelto")
        val p = prefs(c).edit()
        p.putInt("total_ejercicios", totalEjercicios(c) + 1)
        p.putInt("aciertos_hoy", hoy(c).aciertos + 1)
        p.apply()
        return avanzarEjerciciosDelDia(c)
    }

    /**
     * Ejercicio fallado: resta poco, para que se pueda seguir entrenando, y NO cuenta como ejercicio
     * hecho (si no, el peón de «5 ejercicios» se consigue fallando cinco veces el mismo).
     */
    fun ejercicioFallado(c: Context) {
        sumar(c, -2, "ejercicio fallado")
        prefs(c).edit().putInt("total_ejercicios", totalEjercicios(c) + 1).apply()
    }

    /**
     * Partida terminada. El alumno juega con blancas en esta app, así que «1-0» es victoria,
     * «0-1» derrota (resta poco) y las tablas suman un poco. Los finales valen más.
     */
    /**
     * Los puntos de una partida, vistos desde el lado del alumno: con negras, ganar es «0-1».
     * Ganar vale 4, o 5 si el rival es de 1800 para arriba; tablas 2; perder resta 2. Los finales
     * valen una vez y media.
     */
    fun puntosDePartida(
        resultado: String,
        ladoAlumno: com.github.bhlangonijr.chesslib.Side,
        eloRival: Int,
        esFinal: Boolean
    ): Int {
        val gano = (resultado.startsWith("1-0") && ladoAlumno == com.github.bhlangonijr.chesslib.Side.WHITE) ||
            (resultado.startsWith("0-1") && ladoAlumno == com.github.bhlangonijr.chesslib.Side.BLACK)
        val perdio = (resultado.startsWith("0-1") && ladoAlumno == com.github.bhlangonijr.chesslib.Side.WHITE) ||
            (resultado.startsWith("1-0") && ladoAlumno == com.github.bhlangonijr.chesslib.Side.BLACK)
        val puntos = when {
            resultado.startsWith("1/2") -> 2
            gano -> if (eloRival >= 1800) 5 else 4
            perdio -> -2
            else -> 0
        }
        return if (esFinal) puntos * 3 / 2 else puntos
    }

    fun partidaTerminada(
        c: Context,
        resultado: String,
        eloRival: Int,
        esFinal: Boolean,
        ladoAlumno: com.github.bhlangonijr.chesslib.Side =
            com.github.bhlangonijr.chesslib.Side.WHITE
    ): Premio? {
        val ajuste = puntosDePartida(resultado, ladoAlumno, eloRival, esFinal)
        if (ajuste != 0) {
            sumarConTope(c, ajuste, "puntos_partidas_hoy", MAX_PARTIDAS_DIA, "partida")
        }
        prefs(c).edit()
            .putInt("total_partidas", totalPartidas(c) + 1)
            .putInt("partidas_hoy", hoy(c).partidas + 1)   // «partidas de hoy» se quedaba en 0
            .apply()
        return darPeon(c, 1)   // jugar una partida ya cuenta como actividad del día
    }

    /** Análisis de una partida terminado. */
    fun analisisTerminado(c: Context): Premio? {
        sumarConTope(c, 3, "puntos_ejercicios_hoy", MAX_EJERCICIOS_DIA, "análisis")
        return darPeon(c, 3)
    }

    /**
     * Suma puntos respetando el tope diario de ese tipo de actividad. Las restas no tienen tope.
     */
    private fun sumarConTope(c: Context, puntos: Int, clave: String, tope: Int, motivo: String) {
        if (puntos <= 0) {
            sumar(c, puntos, motivo)
            return
        }
        val prefs = prefs(c)
        val usado = prefs.getInt(clave, 0)
        val disponible = tope - usado
        if (disponible <= 0) return
        val reales = minOf(puntos, disponible)
        prefs.edit().putInt(clave, usado + reales).apply()
        sumar(c, reales, motivo)
    }

    /** Cuántos puntos de cada tipo llevas hoy (se muestra en Progreso). */
    fun puntosEjerciciosHoy(c: Context): Int = prefs(c).getInt("puntos_ejercicios_hoy", 0)
    fun puntosPartidasHoy(c: Context): Int = prefs(c).getInt("puntos_partidas_hoy", 0)

    /** Suma (o resta) EBANELO y actualiza el máximo. */
    fun sumar(c: Context, puntos: Int, motivo: String = ""): Int {
        val actual = ebanelo(c)
        val nuevo = (actual + puntos).coerceAtLeast(0)
        val p = prefs(c).edit()
        p.putInt("ebanelo", nuevo)
        if (nuevo > ebaneloMaximo(c)) p.putInt("ebanelo_max", nuevo)
        p.apply()
        apuntarHistorial(c, nuevo)
        return nuevo
    }

    // ------------------------------------------------------------------ peones y estrellas

    /**
     * Da el peón del día `cual` (1 partida, 2 ejercicios, 3 análisis) si aún no estaba.
     * Con los tres sale el caballo, y con tres días seguidos de caballo, la estrella.
     */
    fun darPeon(c: Context, cual: Int): Premio? {
        val p = prefs(c).edit()
        val clave = "peon_$cual"
        if (prefs(c).getBoolean(clave, false)) return null
        val hoy = hoy(c)
        val peones = hoy.peones + 1
        p.putBoolean(clave, true)
        p.putInt("peones", peones)
        p.apply()

        if (peones >= 3 && !hoy.caballo) {
            prefs(c).edit().putBoolean("caballo", true).apply()
            sumar(c, 5, "caballo del día")
            return cerrarRacha(c) ?: Premio.CABALLO
        }
        return Premio.PEON
    }

    private fun avanzarEjerciciosDelDia(c: Context): Premio? {
        val p = prefs(c).edit()
        val hoy = hoy(c)
        p.putInt("ejercicios_hoy", hoy.ejercicios + 1).apply()
        return if (hoy.ejercicios + 1 >= 5) darPeon(c, 2) else null
    }

    /** Cierra el día: apunta si hubo caballo y calcula la racha y la estrella. */
    private fun cerrarRacha(c: Context): Premio? {
        val p = prefs(c).edit()
        val ayer = ayerTexto()
        val ultimo = prefs(c).getString("ultimo_dia", "") ?: ""
        val rachaActual = if (ultimo == ayer) racha(c) + 1 else 1
        p.putInt("racha", rachaActual)
        p.putString("ultimo_dia", hoyTexto())
        if (rachaActual >= 3) {
            p.putBoolean("estrella_hoy", true)
            p.apply()
            sumar(c, 25, "estrella: 3 días seguidos")
            prefs(c).edit().putInt("estrellas", estrellas(c) + 1).apply()
            return Premio.ESTRELLA
        }
        p.apply()
        return null
    }

    // ------------------------------------------------------------------ tiempo de uso

    fun minutosHoy(c: Context): Int = hoy(c).minutos

    fun sumarMinuto(c: Context) {
        // si ha cambiado el día con la app abierta, primero se cierra el día anterior
        empezarDia(c)
        val p = prefs(c).edit()
        val hoy = hoy(c)
        p.putInt("minutos", hoy.minutos + 1)
        p.putString("dia", hoy.fecha)
        p.apply()
    }

    /** ¿Se puede seguir entrenando? Si se ha pasado de la hora y no quedan extras, no. */
    fun puedeSeguir(c: Context): Boolean {
        val hoy = hoy(c)
        return hoy.minutos < MINUTOS_LIMITE + hoy.extras * MINUTOS_EXTRA
    }

    fun darExtra(c: Context): Boolean {
        val hoy = hoy(c)
        if (hoy.extras >= EXTRAS_MAXIMOS) return false
        prefs(c).edit().putInt("extras", hoy.extras + 1).apply()
        return true
    }

    // ------------------------------------------------------------------ casa

    /** Rellena los campos del día si ha cambiado la fecha (peones, minutos, contadores). */
    fun empezarDia(c: Context) {
        val p = prefs(c)
        val hoy = hoyTexto()
        if (p.getString("dia", "") != hoy) {
            p.edit()
                .putString("dia", hoy)
                .putInt("peones", 0)
                .putBoolean("caballo", false)
                .putBoolean("estrella_hoy", false)
                .putInt("minutos", 0)
                .putInt("extras", 0)
                .putInt("partidas_hoy", 0)
                .putInt("ejercicios_hoy", 0)
                .putInt("aciertos_hoy", 0)
                .putBoolean("peon_1", false)
                .putBoolean("peon_2", false)
                .putBoolean("peon_3", false)
                .putInt("puntos_ejercicios_hoy", 0)
                .putInt("puntos_partidas_hoy", 0)
                .apply()
        }
    }

    private fun apuntarHistorial(c: Context, nuevoEbanelo: Int) {
        val hoy = hoy(c)
        val lista = historial(c).toMutableList()
        val registro = JSONObject().apply {
            put("dia", hoy.fecha)
            put("ebanelo", nuevoEbanelo)
            put("peones", hoy.peones)
            put("caballo", hoy.caballo)
        }
        val sinHoy = lista.filter { it.optString("dia") != hoy.fecha }
        val fin = (listOf(registro) + sinHoy).take(30)
        val arr = JSONArray()
        fin.forEach { arr.put(it) }
        prefs(c).edit().putString("historial", arr.toString()).apply()
    }

    fun hoyTexto(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    private fun ayerTexto(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
}
