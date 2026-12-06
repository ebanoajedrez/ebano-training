package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList
import kotlin.math.exp

/**
 * Análisis de una partida con Stockfish: precisión con la fórmula de Lichess, errores por fase,
 * momentos clave y el texto del informe en castellano.
 */
class Analisis(private val partida: Partida, private val motor: MotorStockfish) {

    data class Eval(
        val numero: Int,
        val color: Side,
        val san: String,
        val fase: String,
        val ganAntes: Double,
        val ganDespues: Double,
        val pierde: Double,
        val precision: Double,
        val clasificacion: String,
        val mejor: String?,
        val cpAntes: Int,
        val cpDespues: Int,
        /** Jugadas para el mate (negativo si es mate contra quien mueve); null si no hay mate. */
        val mate: Int? = null,
        val motivo: String?,
        /** Marca de Lichess: ??, ?, ?!, !, !! (vacío si es una jugada normal). */
        val marca: String = "",
        /** Los hechos de la jugada, en frases cortas. */
        val detalle: String = ""
    )

    data class Resultado(
        val jugadas: List<Eval>,
        val evaluaciones: List<Int>,       // centipeones tras cada jugada, desde el punto de vista de las blancas
        val evalInicial: Int,
        val precisionBlancas: Double,
        val precisionNegras: Double
    )

    fun ejecutar(progreso: (Int, Int) -> Unit = { _, _ -> }): Resultado {
        val linea = partida.lineaPrincipal
        val total = linea.size
        val jugadas = ArrayList<Eval>()
        val evaluaciones = ArrayList<Int>()
        var evalInicial = 0

        // la evaluación de después de una jugada es la de antes de la siguiente: se guarda y se
        // reutiliza, así el análisis tarda la mitad
        var anterior: MotorStockfish.Evaluacion? = null
        for ((i, nodo) in linea.withIndex()) {
            progreso(i, total)
            val tablero = tableroAntes(nodo)
            val fen = tablero.fen
            val antes = anterior ?: motor.evaluar(fen)
            anterior = null
            val cpAntes = antes.cp ?: 0
            if (i == 0) evalInicial = if (tablero.sideToMove == Side.WHITE) cpAntes else -cpAntes

            val antesBoard = Board().apply { loadFromFen(fen) }
            tablero.doMove(nodo.jugada!!)
            val despues = motor.evaluar(tablero.fen)
            anterior = despues
            val cpDespuesRival = despues.cp ?: 0
            val cpDespues = -cpDespuesRival
            // evaluación después de la jugada, desde el punto de vista de las blancas
            evaluaciones.add(if (nodo.color == Side.WHITE) cpDespues else -cpDespues)
            // la distancia de mate, vista desde las blancas
            val mateBlancas = despues.mate?.let { if (nodo.color == Side.WHITE) it + 1 else -it }

            val ganAntes = ganancia(cpAntes)
            val ganDespues = ganancia(cpDespues)
            val pierde = (ganAntes - ganDespues).coerceAtLeast(0.0)
            val mejor = antes.mejor?.let { uciASan(fen, it) }
            val motivo = motivoDe(tablero, despues.mejor, nodo.jugada, cpDespues)
            val clasificacion = clasificar(pierde)
            val detalle = try {
                Explicar.comentario(antesBoard, nodo.jugada!!, tablero, mejor, clasificacion)
            } catch (e: Exception) {
                ""
            }

            jugadas.add(
                Eval(
                    numero = nodo.numero,
                    color = nodo.color,
                    san = nodo.san,
                    fase = fase(tablero, i),
                    ganAntes = ganAntes,
                    ganDespues = ganDespues,
                    pierde = pierde,
                    precision = precision(pierde),
                    clasificacion = clasificar(pierde),
                    mejor = mejor,
                    cpAntes = cpAntes,
                    cpDespues = cpDespues,
                    mate = mateBlancas,
                    motivo = motivo,
                    marca = marcaDe(clasificacion, mejor, nodo.san, ganAntes, ganDespues),
                    detalle = detalle
                )
            )
        }
        progreso(total, total)

        val blancas = jugadas.filter { it.color == Side.WHITE }
        val negras = jugadas.filter { it.color == Side.BLACK }
        fun media(l: List<Eval>) = if (l.isEmpty()) 0.0 else l.sumOf { it.precision } / l.size

        return Resultado(jugadas, evaluaciones, evalInicial, media(blancas), media(negras))
    }

    private fun tableroAntes(nodo: Partida.Nodo): Board {
        // la partida puede empezar en una posición montada (FEN), no siempre en la inicial
        val t = Board().apply { loadFromFen(partida.inicio) }
        partida.camino(nodo).dropLast(1).forEach { t.doMove(it.jugada!!) }
        return t
    }

    private fun fase(tablero: Board, indice: Int): String {
        if (tablero.moveCounter * 2 < 24) return "apertura"
        val piezas = tablero.boardToArray().count { it != Piece.NONE }
        val damas = tablero.boardToArray().count { it.pieceType == com.github.bhlangonijr.chesslib.PieceType.QUEEN }
        return if (piezas <= 12 || (damas == 0 && piezas <= 16)) "final" else "medio juego"
    }

    private fun motivoDe(tablero: Board, respuesta: String?, jugada: Move, cpDespues: Int): String? {
        if (respuesta == null) return null
        return try {
            val r = uciAMovimiento(respuesta) ?: return null
            val san = uciASan(tablero.fen, respuesta)
                ?.let { Simbolos.san(it, tablero.sideToMove == Side.BLACK) } ?: respuesta
            val pieza = tablero.getPiece(r.to) ?: Piece.NONE
            if (pieza != Piece.NONE && pieza.pieceType != com.github.bhlangonijr.chesslib.PieceType.KING) {
                val valor = when (pieza.pieceType) {
                    com.github.bhlangonijr.chesslib.PieceType.PAWN -> 1
                    com.github.bhlangonijr.chesslib.PieceType.KNIGHT,
                    com.github.bhlangonijr.chesslib.PieceType.BISHOP -> 3
                    com.github.bhlangonijr.chesslib.PieceType.ROOK -> 5
                    com.github.bhlangonijr.chesslib.PieceType.QUEEN -> 9
                    else -> 0
                }
                if (r.to == jugada.to) "la pieza que acabas de mover se quedó sin defensa" +
                    " ($san la captura, $valor puntos)"
                else "había una captura a mano: $san"
            } else if (cpDespues <= -9000) {
                "la posición entraba en mate forzado"
            } else null
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        fun ganancia(cp: Int): Double {
            val c = cp.coerceIn(-1000, 1000)
            return 50 + 50 * (2 / (1 + exp(-0.00368208 * c)) - 1)
        }

        fun precision(pierde: Double): Double {
            val a = 103.1668 * exp(-0.04354 * pierde.coerceAtLeast(0.0)) - 3.1669
            return a.coerceIn(0.0, 100.0)
        }

        /**
         * Las marcas de siempre: ?? error grave, ? error, ?! imprecisión y, para lo bueno,
         * ! cuando encuentra la única jugada en una posición peor y !! si además da la vuelta.
         */
        fun marcaDe(clasificacion: String, mejor: String?, san: String, ganAntes: Double, ganDespues: Double): String =
            when {
                clasificacion == "error grave" -> "??"
                clasificacion == "error" -> "?"
                clasificacion == "imprecisión" -> "?!"
                mejor != null && mejor == san && ganAntes <= 15 && ganDespues >= 40 -> "!!"
                mejor != null && mejor == san && ganAntes <= 30 && ganDespues >= ganAntes - 1 -> "!"
                else -> ""
            }

        fun clasificar(pierde: Double): String = when {
            pierde < 2 -> "buena"
            pierde < 8 -> "imprecisión"
            pierde < 18 -> "error"
            else -> "error grave"
        }

        fun uciAMovimiento(uci: String): Move? {
            return try {
                if (uci.length < 4) return null
                val desde = Square.fromValue(uci.substring(0, 2).uppercase())
                val hasta = Square.fromValue(uci.substring(2, 4).uppercase())
                if (desde == Square.NONE || hasta == Square.NONE) return null
                val promo = if (uci.length > 4) when (uci[4].lowercaseChar()) {
                    'q' -> Piece.WHITE_QUEEN
                    'r' -> Piece.WHITE_ROOK
                    'b' -> Piece.WHITE_BISHOP
                    else -> Piece.WHITE_KNIGHT
                } else Piece.NONE
                Move(desde, hasta, promo)
            } catch (e: Exception) {
                null
            }
        }

        fun uciASan(fen: String, uci: String): String? {
            return try {
                val m = uciAMovimiento(uci) ?: return null
                MoveList(fen).apply { add(m) }.toSanArray().firstOrNull()
            } catch (e: Exception) {
                null
            }
        }
    }
}
