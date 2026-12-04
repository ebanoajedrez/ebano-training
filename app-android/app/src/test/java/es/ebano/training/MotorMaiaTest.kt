package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Comprueba el codificador de Maia contra los resultados de referencia (tools/maia.py).
 * Si el modelo no está en disco, la prueba se salta.
 */
class MotorMaiaTest {

    private val modelo = File("/home/jfebles/Documentos/Ebonotraining/modelos/maia3_5m.onnx")

    @Test
    fun `indice de jugada normal y de peon volteado`() {
        val e2e4 = Move(Square.E2, Square.E4)
        assertEquals(796, MotorMaia.indiceDe(e2e4, negras = false))
        // las negras se voltean: e7e5 ocupa el mismo hueco que e2e4
        val e7e5 = Move(Square.E7, Square.E5)
        assertEquals(796, MotorMaia.indiceDe(e7e5, negras = true))
    }

    @Test
    fun `indice de promocion`() {
        val a7a8q = Move(Square.A7, Square.A8, Piece.WHITE_QUEEN)
        assertEquals(4096, MotorMaia.indiceDe(a7a8q, negras = false))
        val b7a8n = Move(Square.B7, Square.A8, Piece.WHITE_KNIGHT)
        assertEquals(4096 + (1 * 8 + 0) * 4 + 3, MotorMaia.indiceDe(b7a8n, negras = false))
    }

    @Test
    fun `con maia 1500 abre con e4 y responde a e4 con e5`() {
        assumeTrue("falta el modelo", modelo.exists())
        MotorMaia(modelo, 1500, temperatura = 0f).use { m ->
            val board = Board()
            val primera = m.elegir(board)!!
            assertEquals(Square.E2, primera.jugada.from)
            assertEquals(Square.E4, primera.jugada.to)
            assertTrue(primera.probabilidad > 0.05f)

            board.doMove(primera.jugada)
            val respuesta = m.elegir(board)!!
            assertEquals(Square.E7, respuesta.jugada.from)
            assertEquals(Square.E5, respuesta.jugada.to)
        }
    }

    @Test
    fun `el nivel cambia las probabilidades`() {
        assumeTrue("falta el modelo", modelo.exists())
        // con temperatura > 0 la probabilidad es la distribución real (a temperatura 0 es argmax = 1.0)
        MotorMaia(modelo, 600, temperatura = 1f).use { bajo ->
            MotorMaia(modelo, 2400, temperatura = 1f).use { alto ->
                val board = Board()
                val a = bajo.elegir(board)!!
                val b = alto.elegir(board)!!
                assertTrue("600=${a.probabilidad} 2400=${b.probabilidad}",
                    Math.abs(a.probabilidad - b.probabilidad) > 0.01f)
            }
        }
    }
}
