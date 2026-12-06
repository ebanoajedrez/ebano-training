package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/**
 * El material que falta a cada bando, como en Lichess: las piezas que te han comido y las que has
 * comido, con la diferencia de puntos al lado de quien va arriba.
 */
object Material {

    data class Balance(
        val comidasPorBlancas: String,   // piezas negras que ha capturado el blanco
        val comidasPorNegras: String,    // piezas blancas que ha capturado el negro
        val ventaja: Int                 // positiva si van arriba las blancas
    )

    private val VALOR = mapOf(
        PieceType.PAWN to 1, PieceType.KNIGHT to 3, PieceType.BISHOP to 3,
        PieceType.ROOK to 5, PieceType.QUEEN to 9
    )

    private val SIMBOLO_NEGRA = mapOf(
        PieceType.PAWN to "♟", PieceType.KNIGHT to "♞", PieceType.BISHOP to "♝",
        PieceType.ROOK to "♜", PieceType.QUEEN to "♛"
    )
    private val SIMBOLO_BLANCA = mapOf(
        PieceType.PAWN to "♙", PieceType.KNIGHT to "♘", PieceType.BISHOP to "♗",
        PieceType.ROOK to "♖", PieceType.QUEEN to "♕"
    )

    fun calcular(inicio: String, actual: Board): Balance {
        val inicial = try {
            Board().apply { loadFromFen(inicio) }
        } catch (e: Exception) {
            Board()
        }
        var ventaja = 0
        val blancas = StringBuilder()
        val negras = StringBuilder()

        PieceType.entries.filter { it in VALOR.keys }.forEach { tipo ->
            val antesBlancas = contar(inicial, tipo, Side.WHITE)
            val ahoraBlancas = contar(actual, tipo, Side.WHITE)
            val antesNegras = contar(inicial, tipo, Side.BLACK)
            val ahoraNegras = contar(actual, tipo, Side.BLACK)

            // piezas blancas que faltan: las ha comido el negro
            repeat((antesBlancas - ahoraBlancas).coerceAtLeast(0)) {
                negras.append(SIMBOLO_BLANCA[tipo] ?: "")
                ventaja -= VALOR[tipo] ?: 0
            }
            // piezas negras que faltan: las ha comido el blanco
            repeat((antesNegras - ahoraNegras).coerceAtLeast(0)) {
                blancas.append(SIMBOLO_NEGRA[tipo] ?: "")
                ventaja += VALOR[tipo] ?: 0
            }
        }
        return Balance(blancas.toString(), negras.toString(), ventaja)
    }

    private fun contar(board: Board, tipo: PieceType, lado: Side): Int {
        var n = 0
        for (sq in Square.values()) {
            if (sq == Square.NONE) continue
            val p = board.getPiece(sq) ?: continue
            if (p == Piece.NONE) continue
            if (p.pieceType == tipo && p.pieceSide == lado) n++
        }
        return n
    }
}
