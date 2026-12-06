package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side

/**
 * La ventana de «¿en qué quieres coronar?». Sin ella, un peón que llega a la última fila siempre
 * salía dama y los ejercicios de coronar a pieza menor no se podían resolver.
 */
object Promocion {

    fun preguntar(actividad: Activity, lado: Side, alElegir: (Piece) -> Unit) {
        val nombres = arrayOf("Dama", "Torre", "Alfil", "Caballo")
        val blancas = arrayOf(
            Piece.WHITE_QUEEN, Piece.WHITE_ROOK, Piece.WHITE_BISHOP, Piece.WHITE_KNIGHT
        )
        val negras = arrayOf(
            Piece.BLACK_QUEEN, Piece.BLACK_ROOK, Piece.BLACK_BISHOP, Piece.BLACK_KNIGHT
        )
        AlertDialog.Builder(actividad)
            .setTitle(R.string.promocion)
            .setItems(nombres) { _, i ->
                alElegir(if (lado == Side.WHITE) blancas[i] else negras[i])
            }
            .show()
    }
}
