package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList

const val FEN_INICIAL = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/**
 * Partida como árbol de jugadas: la línea principal más las variantes.
 *
 * Cada nodo es una jugada (la raíz es la posición inicial). Se puede navegar por cualquier rama,
 * añadir variantes sin perder la línea original y exportar todo a PGN con paréntesis.
 */
class Partida(private val fenInicial: String = FEN_INICIAL) {

    class Nodo(
        var padre: Nodo?,
        val jugada: Move?,
        val san: String,
        val numero: Int,
        val color: Side
    ) {
        val hijos = ArrayList<Nodo>()
        val esRaiz: Boolean get() = padre == null
        fun hermanos(): List<Nodo> = padre?.hijos?.filter { it !== this } ?: emptyList()
        fun tamano(): Int = 1 + hijos.sumOf { it.tamano() }
    }

    /** FEN desde el que empieza la partida (para PGN con SetUp/FEN). */
    val inicio: String get() = fenInicial

    val raiz = Nodo(null, null, "", 1, Side.WHITE)
    var actual: Nodo = raiz
        private set

    private val tablero = Board().apply { loadFromFen(fenInicial) }

    val board: Board get() = tablero
    val fen: String get() = tablero.fen
    val turno: Side get() = tablero.sideToMove
    val acabada: Boolean
        get() = tablero.isMated || tablero.isStaleMate || tablero.isDraw || tablero.isInsufficientMaterial

    val profundidad: Int get() = camino(actual).size
    val lineaPrincipal: List<Nodo> get() = lineaDesde(raiz)
    val variantes: Int get() = contarVariantes(raiz)
    val enVariante: Boolean get() = actual !== raiz && !lineaPrincipal.contains(actual)

    fun legales(): List<Move> = tablero.legalMoves()

    fun legalesDesde(sq: Square): List<Move> = tablero.legalMoves().filter { it.from == sq }

    fun camino(nodo: Nodo = actual): List<Nodo> {
        val lista = ArrayList<Nodo>()
        var n: Nodo? = nodo
        while (n != null && !n.esRaiz) {
            lista.add(n)
            n = n.padre
        }
        return lista.reversed()
    }

    private fun lineaDesde(n: Nodo): List<Nodo> {
        val lista = ArrayList<Nodo>()
        var actualN: Nodo? = if (n.esRaiz) n.hijos.firstOrNull() else n
        while (actualN != null) {
            lista.add(actualN)
            actualN = actualN.hijos.firstOrNull()
        }
        return lista
    }

    private fun contarVariantes(n: Nodo): Int =
        maxOf(0, n.hijos.size - if (n.esRaiz) 0 else 1) + n.hijos.sumOf { contarVariantes(it) }

    fun sanDe(m: Move): String = try {
        MoveList(tablero.fen).apply { add(m) }.toSanArray().firstOrNull() ?: m.toString()
    } catch (t: Throwable) {
        m.toString()
    }

    private fun numeroDe(padre: Nodo): Int =
        if (padre.color == Side.WHITE) padre.numero else padre.numero + 1

    /** Juega la jugada desde la posición actual: reutiliza la rama si ya existe, si no la crea. */
    fun jugar(m: Move): Nodo? {
        if (!tablero.isMoveLegal(m, true)) return null
        val san = sanDe(m)
        val yaExiste = actual.hijos.firstOrNull {
            it.jugada!!.from == m.from && it.jugada.to == m.to && it.jugada.promotion == m.promotion
        }
        if (yaExiste != null) {
            actual = yaExiste
            tablero.doMove(yaExiste.jugada!!)
            return yaExiste
        }
        val nodo = Nodo(actual, m, san, numeroDe(actual), tablero.sideToMove)
        actual.hijos.add(nodo)
        actual = nodo
        tablero.doMove(m)
        return nodo
    }

    fun jugarDesdeHasta(desde: Square, hasta: Square, promocion: Piece? = null): Nodo? {
        val opciones = tablero.legalMoves().filter { it.from == desde && it.to == hasta }
        if (opciones.isEmpty()) return null
        val elegida = when {
            opciones.size == 1 -> opciones[0]
            promocion != null -> opciones.firstOrNull { it.promotion == promocion } ?: return null
            else -> opciones.firstOrNull { it.promotion == Piece.WHITE_QUEEN || it.promotion == Piece.BLACK_QUEEN }
                ?: opciones[0]
        }
        return jugar(elegida)
    }

    fun necesitaPromocion(desde: Square, hasta: Square): Boolean =
        tablero.legalMoves().count { it.from == desde && it.to == hasta } > 1

    fun jugarSan(texto: String): Nodo? {
        val norm = normalizar(texto)
        if (norm.isEmpty()) return null
        val m = tablero.legalMoves().firstOrNull { normalizar(sanDe(it)) == norm } ?: return null
        return jugar(m)
    }

    // ------------------------------------------------------------------ navegación
    fun irA(nodo: Nodo) {
        actual = nodo
        reconstruir()
    }

    fun atras(): Boolean {
        val padre = actual.padre ?: return false
        irA(padre)
        return true
    }

    fun adelante(): Boolean {
        val hijo = actual.hijos.firstOrNull() ?: return false
        irA(hijo)
        return true
    }

    fun irARaiz() = irA(raiz)

    /** Va al final de la línea en la que estás (sigue siempre la primera rama). */
    fun irAlFinal() {
        var n = actual
        while (n.hijos.isNotEmpty()) n = n.hijos[0]
        irA(n)
    }

    private fun reconstruir() {
        tablero.loadFromFen(fenInicial)
        camino(actual).forEach { tablero.doMove(it.jugada!!) }
    }

    // ------------------------------------------------------------------ edición
    /** Borra la jugada actual y todo lo que sale de ella. Devuelve cuántas jugadas se han borrado. */
    fun borrarActual(): Int {
        val nodo = actual
        if (nodo.esRaiz) return 0
        val padre = nodo.padre!!
        val borradas = nodo.tamano()
        padre.hijos.remove(nodo)
        irA(padre)
        return borradas
    }

    /**
     * Quita la jugada actual y todo lo que venía detrás. Antes había un «fusionar» que enganchaba
     * las continuaciones al padre sin mirar de quién era cada jugada: dejaba posiciones ilegales
     * (tras quitar 1.e4, la línea empezaba por 1...e5).
     */
    fun quitarActual(): Int {
        val nodo = actual
        if (nodo.esRaiz) return 0
        val padre = nodo.padre!!
        var quitadas = 0
        fun contar(n: Nodo) { quitadas++; n.hijos.forEach { contar(it) } }
        contar(nodo)
        padre.hijos.remove(nodo)
        irA(padre)
        return quitadas
    }

    /** Convierte esta variante en la línea principal (sube al primer puesto de su padre). */
    fun subirALaPrincipal(): Boolean {
        val nodo = actual
        val padre = nodo.padre ?: return false
        if (padre.hijos.firstOrNull() === nodo) return false
        padre.hijos.remove(nodo)
        padre.hijos.add(0, nodo)
        return true
    }

    // ------------------------------------------------------------------ resultado
    fun resultado(): String {
        val final = Board().apply { loadFromFen(fenInicial) }
        lineaPrincipal.forEach { final.doMove(it.jugada!!) }
        return when {
            final.isMated -> if (final.sideToMove == Side.WHITE) "0-1" else "1-0"
            final.isStaleMate || final.isDraw || final.isInsufficientMaterial -> "1/2-1/2"
            else -> "*"
        }
    }

    fun estadoTexto(): String {
        if (tablero.isMated) {
            return if (tablero.sideToMove == Side.WHITE) "Jaque mate · ganan negras" else "Jaque mate · ganan blancas"
        }
        if (tablero.isStaleMate) return "Rey ahogado · tablas"
        if (tablero.isDraw || tablero.isInsufficientMaterial) return "Tablas"
        val base = if (tablero.sideToMove == Side.WHITE) "Juegan blancas" else "Juegan negras"
        return if (tablero.isKingAttacked) "$base · ¡jaque!" else base
    }

    // ------------------------------------------------------------------ PGN
    /** Movetext con variantes entre paréntesis y números de jugada donde toca. */
    fun movetext(
        marcas: Map<Nodo, String> = emptyMap(),
        comentarios: Map<Nodo, String> = emptyMap()
    ): String {
        val primera = raiz.hijos.firstOrNull() ?: return ""
        val sb = StringBuilder()
        escribir(primera, sb, true, false, marcas, comentarios)
        return sb.toString().trim().replace(" )", ")")
    }

    /**
     * Escribe una línea (la principal o una variante). Las alternativas de cada posición se
     * escriben una sola vez, como hermanos posteriores: así no se muerde la cola.
     */
    private fun escribir(
        nodo: Nodo,
        sb: StringBuilder,
        inicioDeLinea: Boolean,
        esVariante: Boolean,
        marcas: Map<Nodo, String> = emptyMap(),
        comentarios: Map<Nodo, String> = emptyMap()
    ) {
        var n: Nodo? = nodo
        var primero = inicioDeLinea
        var primeraDeVariante = esVariante
        while (n != null) {
            if (n.color == Side.WHITE) sb.append("${n.numero}. ")
            else if (primero) sb.append("${n.numero}... ")
            sb.append(n.san)
            // el NAG de la jugada, si el análisis se lo puso
            marcas[n]?.let { if (it.isNotEmpty()) sb.append(' ').append(it) }
            // el comentario del análisis, entre llaves, como lo lee cualquier programa
            comentarios[n]?.let {
                val limpio = Pgn.comentario(it)
                if (limpio.isNotEmpty()) sb.append(" {").append(limpio).append('}')
            }
            sb.append(' ')
            primero = false

            if (!primeraDeVariante) {
                val padre = n.padre!!
                val desde = padre.hijos.indexOf(n) + 1
                for (i in desde until padre.hijos.size) {
                    sb.append("( ")
                    escribir(padre.hijos[i], sb, true, true, marcas, comentarios)
                    sb.append(") ")
                    primero = true              // tras una variante, la negra repite el número
                }
            }
            primeraDeVariante = false
            n = n.hijos.firstOrNull()
        }
    }

    /** Añade a la partida las jugadas de un PGN (admite variantes anidadas). */
    fun cargar(tokens: List<String>): Int {
        var nodo = raiz
        val pila = ArrayDeque<Nodo>()
        var creadas = 0
        for (tok in tokens) {
            when (tok) {
                "(" -> {
                    pila.addLast(nodo)
                    nodo = nodo.padre ?: nodo
                }
                ")" -> {
                    nodo = pila.removeLastOrNull() ?: raiz
                }
                else -> {
                    val hijo = crearDesdeSan(nodo, tok)
                    if (hijo != null) {
                        nodo = hijo
                        creadas++
                    }
                }
            }
        }
        irARaiz()
        return creadas
    }

    private fun crearDesdeSan(padre: Nodo, san: String): Nodo? {
        val t = tableroEn(padre)
        val norm = normalizar(san)
        val legal = t.legalMoves().firstOrNull { norm == normalizar(sanEn(t, it)) } ?: return null
        val ya = padre.hijos.firstOrNull {
            it.jugada!!.from == legal.from && it.jugada.to == legal.to &&
                it.jugada.promotion == legal.promotion
        }
        if (ya != null) return ya
        val nodo = Nodo(padre, legal, sanEn(t, legal), numeroDe(padre), t.sideToMove)
        padre.hijos.add(nodo)
        return nodo
    }

    private fun tableroEn(nodo: Nodo): Board {
        val t = Board().apply { loadFromFen(fenInicial) }
        camino(nodo).forEach { t.doMove(it.jugada!!) }
        return t
    }

    companion object {
        fun sanEn(t: Board, m: Move): String = try {
            MoveList(t.fen).apply { add(m) }.toSanArray().firstOrNull() ?: m.toString()
        } catch (e: Throwable) {
            m.toString()
        }

        fun normalizar(s: String): String = s.trim()
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
            .replace("+", "")
            .replace("#", "")
            .replace("!", "")
            .replace("?", "")
            .replace("e.p.", "")
            .trim()
    }
}
