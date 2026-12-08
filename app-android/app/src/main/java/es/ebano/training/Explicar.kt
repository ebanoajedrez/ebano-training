package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

/**
 * Los hechos de la jugada, medidos (no inventados): material, piezas colgadas, jaques,
 * enroques y qué hacía la jugada buena. Con esto el comentario puede ser concreto.
 */
object Explicar {

    private val VALOR = mapOf(
        PieceType.PAWN to 1, PieceType.KNIGHT to 3, PieceType.BISHOP to 3,
        PieceType.ROOK to 5, PieceType.QUEEN to 9, PieceType.KING to 0
    )

    fun nombre(tipo: PieceType): String = when (tipo) {
        PieceType.PAWN -> "peón"
        PieceType.KNIGHT -> "caballo"
        PieceType.BISHOP -> "alfil"
        PieceType.ROOK -> "torre"
        PieceType.QUEEN -> "dama"
        PieceType.KING -> "rey"
        else -> ""
    }

    /** La figura: ♘ en blanco o ♞ en negro. */
    fun figura(tipo: PieceType, lado: Side): String {
        val blancas = mapOf(
            PieceType.PAWN to "♙", PieceType.KNIGHT to "♘", PieceType.BISHOP to "♗",
            PieceType.ROOK to "♖", PieceType.QUEEN to "♕", PieceType.KING to "♔"
        )
        val negras = mapOf(
            PieceType.PAWN to "♟", PieceType.KNIGHT to "♞", PieceType.BISHOP to "♝",
            PieceType.ROOK to "♜", PieceType.QUEEN to "♛", PieceType.KING to "♚"
        )
        return (if (lado == Side.WHITE) blancas else negras)[tipo] ?: ""
    }

    /** Diferencia de material del bando indicado (positiva si va por delante). */
    fun material(board: Board, lado: Side): Int {
        var propio = 0
        var rival = 0
        for (sq in Square.values()) {
            val p = board.getPiece(sq) ?: continue
            if (p == Piece.NONE) continue
            val v = VALOR[p.pieceType] ?: 0
            if (p.pieceSide == lado) propio += v else rival += v
        }
        return propio - rival
    }

    /** Piezas del bando que quedan atacadas y sin defensa (colgadas). */
    fun colgadas(board: Board, lado: Side): List<String> {
        val salida = ArrayList<String>()
        for (sq in Square.values()) {
            val p = board.getPiece(sq) ?: continue
            if (p == Piece.NONE || p.pieceSide != lado || p.pieceType == PieceType.KING) continue
            val atacada = board.squareAttackedBy(sq, lado.flip()) != 0L
            if (!atacada) continue
            val defendida = board.squareAttackedBy(sq, lado) != 0L
            val sePuedeComer = board.squareAttackedByPieceType(
                sq, lado.flip(),
                if (p.pieceType == PieceType.KING) PieceType.QUEEN else p.pieceType
            )
            // un peón atacado por un peón no es "colgado" y molesta en el texto
            if (!defendida && (sePuedeComer != 0L || p.pieceType != PieceType.PAWN)) {
                salida.add(figura(p.pieceType, lado) + sq.value().lowercase())
            }
        }
        return salida
    }

    private fun porSan(board: Board, san: String): Move? {
        val copia = Board().apply { loadFromFen(board.fen) }
        for (m in copia.legalMoves()) {
            val texto = try {
                com.github.bhlangonijr.chesslib.move.MoveList(board.fen).apply { add(m) }
                    .toSanArray().lastOrNull()
            } catch (e: Exception) {
                null
            }
            if (texto == san) return m
        }
        return null
    }

    /** Qué pieza enemiga queda atacada por la pieza que acaba de mover (la más valiosa). */
    fun aQuienAtaca(despues: Board, desde: Square, lado: Side): String? {
        var mejor: String? = null
        var valorMejor = 0
        val bit = 1L shl desde.ordinal
        for (sq in Square.values()) {
            val p = despues.getPiece(sq) ?: continue
            if (p == Piece.NONE || p.pieceSide == lado || p.pieceType == PieceType.KING) continue
            if (despues.squareAttackedBy(sq, lado) and bit == 0L) continue
            val v = VALOR[p.pieceType] ?: 0
            if (v > valorMejor) {
                valorMejor = v
                mejor = figura(p.pieceType, p.pieceSide) + sq.value().lowercase()
            }
        }
        return if (valorMejor >= 3) mejor else null
    }

    /** Qué hace la jugada buena: una descripción corta y verificable. */
    fun queHace(antes: Board, jugada: Move): String {
        val pieza = antes.getPiece(jugada.from) ?: Piece.NONE
        val capturada = antes.getPiece(jugada.to) ?: Piece.NONE
        val tipo = pieza.pieceType
        val prueba = Board().apply { loadFromFen(antes.fen) }
        prueba.doMove(jugada)
        val daJaque = prueba.isKingAttacked
        val esMate = prueba.isMated
        if (esMate) return "daba mate"
        val sb = StringBuilder()
        val enroque = tipo == PieceType.KING &&
            Math.abs(jugada.from.ordinal % 8 - jugada.to.ordinal % 8) == 2
        when {
            enroque -> sb.append("enrocaba")
            capturada != Piece.NONE && capturada.pieceType != PieceType.KING ->
                sb.append("ganaba ${nombre(capturada.pieceType)}")
            daJaque -> sb.append("daba jaque")
            tipo == PieceType.KING -> sb.append("apartaba el rey")
            tipo == PieceType.PAWN && (jugada.to == Square.D4 || jugada.to == Square.E4 ||
                jugada.to == Square.D5 || jugada.to == Square.E5) -> sb.append("ocupaba el centro")
            else -> {
                val victima = aQuienAtaca(prueba, jugada.to, antes.sideToMove)
                if (victima != null) sb.append("atacaba $victima") else sb.append("mejoraba la posición")
            }
        }
        if (daJaque && sb.toString() != "daba jaque") sb.append(" con jaque")
        return sb.toString()
    }

    /**
     * El comentario de la jugada, con los hechos comprobados. Devuelve frases cortas.
     */
    fun comentario(antes: Board, jugada: Move, despues: Board, mejorSan: String?, clasificacion: String): String {
        val lado = antes.sideToMove
        val frases = ArrayList<String>()
        val materialAntes = material(antes, lado)
        val materialDespues = material(despues, lado)

        val positivo = clasificacion == "buena" || clasificacion == "brillante" ||
            clasificacion == "gran jugada" || clasificacion == "defensa tenaz"
        if (positivo) {
            when (clasificacion) {
                "brillante" -> frases.add("Jugada brillante: lo mejor y con sacrificio.")
                "gran jugada" -> frases.add("Gran jugada: la única que sostenía la posición.")
                "defensa tenaz" -> frases.add("Defensa tenaz: aguantas en una posición difícil.")
            }
            val que = queHace(antes, jugada)
            if (que.isNotEmpty()) frases.add(que.replaceFirstChar { it.uppercase() } + ".")
            if (materialDespues > materialAntes) {
                frases.add("Te llevabas material: +${materialDespues} en total.")
            }
            return frases.joinToString(" ")
        }

        // jugada mala: qué se quedó mal (solo en errores de verdad, no en cada imprecisión)
        val grave = clasificacion == "error" || clasificacion == "error grave"
        val colgadasDespues = if (grave) colgadas(despues, lado) else emptyList()
        if (colgadasDespues.isNotEmpty()) {
            frases.add(
                if (colgadasDespues.size == 1) "Dejabas ${colgadasDespues[0]} sin defensa."
                else "Dejabas ${colgadasDespues[0]} y ${colgadasDespues[1]} sin defensa."
            )
        }
        if (materialDespues < materialAntes) {
            frases.add("Perdías ${materialAntes - materialDespues} de material.")
        }
        val rey = despues.getKingSquare(lado)
        val enElCentro = rey.value().lowercase() == (if (lado == Side.WHITE) "e1" else "e8")
        if (enElCentro && despues.moveCounter > 12 && frases.size < 2) {
            frases.add("El rey seguía en el centro.")
        }
        if (mejorSan != null) {
            val mejor = porSan(antes, mejorSan)
            if (mejor != null) {
                val que = queHace(antes, mejor)
                frases.add("La jugada era ${Simbolos.san(mejorSan, lado == Side.BLACK)}: $que.")
            }
        }
        return frases.joinToString(" ")
    }
}
