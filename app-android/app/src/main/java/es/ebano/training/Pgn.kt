package es.ebano.training

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lectura y escritura de PGN: cabeceras, movetext con variantes y envoltorio a 80 columnas.
 * El árbol de jugadas vive en [Partida]; aquí solo se lee y se formatea el texto.
 */
object Pgn {

    private val CABECERA = Regex("""\[(\w+)\s+"([^"]*)"]""")
    private val NUMERO = Regex("""^\d+\.+$""")
    private val NUMERO_PEGADO = Regex("""^\d+\.+""")
    private val RESULTADOS = setOf("1-0", "0-1", "1/2-1/2", "*")

    /** Lo que sale de leer un PGN: cabeceras, jugadas y variantes en orden, y resultado. */
    data class Leido(
        val cabeceras: LinkedHashMap<String, String>,
        val tokens: List<String>,
        val resultado: String
    ) {
        val jugadas: List<String> get() = tokens.filter { it != "(" && it != ")" }
    }

    fun hoy(): String = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())

    /** Un valor de cabecera no puede llevar comillas ni saltos: se rompe el fichero. */
    private fun valor(v: String): String =
        v.replace("\"", "'").replace("\n", " ").replace("\r", " ").trim()

    /** Un comentario PGN no puede llevar llaves anidadas ni saltos de línea. */
    fun comentario(v: String): String =
        v.replace("{", "(").replace("}", ")").replace("\n", " ").replace("\r", " ").trim()

    /** NAG de cada marca, para el PGN (solo se ponen en las jugadas del alumno). */
    private val NAG = mapOf(
        "!!" to "$3", "!" to "$1", "!?" to "$5", "?!" to "$6", "?" to "$2", "??" to "$4"
    )

    fun construir(
        partida: Partida,
        extra: Map<String, String> = emptyMap(),
        marcas: Map<Partida.Nodo, String> = emptyMap(),
        comentarios: Map<Partida.Nodo, String> = emptyMap()
    ): String {
        val h = LinkedHashMap<String, String>()
        h["Event"] = extra["Event"].orEmpty().ifBlank { "ÉbanoTraining" }
        h["Site"] = extra["Site"].orEmpty().ifBlank { "Club Ajedrez Ébano" }
        h["Date"] = extra["Date"].orEmpty().ifBlank { hoy() }
        h["Round"] = extra["Round"].orEmpty().ifBlank { "-" }
        h["White"] = extra["White"].orEmpty().ifBlank { "Blancas" }
        h["Black"] = extra["Black"].orEmpty().ifBlank { "Negras" }
        val declarado = extra["Result"]
        h["Result"] = if (!declarado.isNullOrBlank() && declarado != "*") declarado else partida.resultado()
        extra.forEach { (k, v) -> if (k !in h && v.isNotBlank() && k != "Result") h[k] = v }
        // si la partida empieza en una posición montada, el PGN tiene que llevarlo
        if (partida.inicio != FEN_INICIAL) {
            h["SetUp"] = "1"
            h["FEN"] = partida.inicio
        }

        val sb = StringBuilder()
        h.forEach { (k, v) -> sb.append('[').append(k).append(" \"").append(valor(v)).append("\"]\n") }
        sb.append('\n')

        // las marcas del análisis se convierten en NAG (solo las del alumno, que vienen ya filtradas)
        val conNag = marcas.filterValues { it.isNotEmpty() }.mapValues { (_, m) ->
            when {
                m.matches(Regex("""\$\d+""")) -> m          // ya es un NAG
                else -> NAG[m] ?: ""                      // «!!» → $3
            }
        }.filterValues { it.isNotEmpty() }
        val movetext = partida.movetext(conNag, comentarios)
        val tokens = ArrayList<String>()
        if (movetext.isNotEmpty()) tokens.addAll(movetext.split(' ').filter { it.isNotEmpty() })
        tokens.add(h["Result"]!!)

        var linea = 0
        tokens.forEach { t ->
            if (linea > 0 && linea + t.length + 1 > 80) {
                sb.append('\n'); linea = 0
            }
            if (linea > 0) { sb.append(' '); linea++ }
            sb.append(t); linea += t.length
        }
        sb.append('\n')
        return sb.toString()
    }

    /** Un PGN puede traer varias partidas: se separan por la cabecera [Event]. */
    fun leerTodas(texto: String): List<Leido> {
        val trozos = ArrayList<String>()
        val sb = StringBuilder()
        for (linea in texto.lines()) {
            if (linea.trimStart().startsWith("[Event ") && sb.isNotBlank()) {
                trozos.add(sb.toString())
                sb.setLength(0)
            }
            sb.append(linea).append('\n')
        }
        if (sb.isNotBlank()) trozos.add(sb.toString())
        val salida = trozos.mapNotNull { leer(it) }
        return if (salida.isEmpty()) listOfNotNull(leer(texto)) else salida
    }

    fun leer(texto: String): Leido? {
        val cabeceras = LinkedHashMap<String, String>()
        CABECERA.findAll(texto).forEach { cabeceras[it.groupValues[1]] = it.groupValues[2] }
        val cuerpo = CABECERA.replace(texto, " ")
        val tokens = tokenizar(cuerpo)
        if (tokens.isEmpty()) return null
        val resultado = cabeceras["Result"] ?: tokens.lastOrNull { it in RESULTADOS } ?: "*"
        return Leido(cabeceras, tokens.filter { it !in RESULTADOS }, resultado)
    }

    /** Quita comentarios {…} y punto y coma, y separa los paréntesis de las variantes. */
    private fun limpiar(s: String): String {
        val out = StringBuilder()
        var enLlave = false
        var comentarioLinea = false
        for (c in s) {
            when {
                c == '{' -> enLlave = true
                c == '}' -> { enLlave = false; out.append(' ') }
                enLlave -> {}
                c == ';' -> comentarioLinea = true
                c == '\n' -> { comentarioLinea = false; out.append(' ') }
                comentarioLinea -> {}
                c == '(' || c == ')' -> out.append(' ').append(c).append(' ')
                else -> out.append(c)
            }
        }
        return out.toString()
    }

    private fun tokenizar(texto: String): List<String> =
        limpiar(texto)
            .split(' ', '\t', '\r')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.replace(NUMERO_PEGADO, "") }        // "1.e4" -> "e4"
            .filter { it.isNotEmpty() }
            .filterNot { NUMERO.matches(it) }
            .filterNot { it.startsWith("$") }
            .filterNot { it.startsWith("[") }
}
