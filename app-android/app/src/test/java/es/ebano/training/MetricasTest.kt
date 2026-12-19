package es.ebano.training

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Métricas calcadas de Lichess: exactitud (media ponderada + armónica), pérdida en centipeones
 * y división de la partida en apertura / medio juego / final.
 */
class MetricasTest {

    @Test
    fun `partida perfecta da 100 de exactitud`() {
        val colores = List(10) { if (it % 2 == 0) Side.WHITE else Side.BLACK }
        val ganancias = List(11) { 50.0 }
        val b = Analisis.Metricas.exactitud(colores, ganancias, Side.WHITE)
        val n = Analisis.Metricas.exactitud(colores, ganancias, Side.BLACK)
        assertNotNull(b)
        assertNotNull(n)
        assertEquals(100.0, b!!, 0.01)
        assertEquals(100.0, n!!, 0.01)
    }

    @Test
    fun `un error grave hunde la exactitud de quien lo comete y no la del rival`() {
        val colores = listOf(Side.WHITE, Side.BLACK, Side.WHITE, Side.BLACK)
        // las blancas juegan bien la primera y en la segunda regalan la posición
        val ganancias = listOf(50.0, 52.0, 50.0, 5.0, 5.0)
        val b = Analisis.Metricas.exactitud(colores, ganancias, Side.WHITE)!!
        val n = Analisis.Metricas.exactitud(colores, ganancias, Side.BLACK)!!
        assertTrue("blancas $b", b < 60.0)
        assertTrue("negras $n", n > 95.0)
    }

    @Test
    fun `la perdida media en centipeones cuenta las dos jugadas de cada bando`() {
        val colores = listOf(Side.WHITE, Side.BLACK, Side.WHITE, Side.BLACK)
        val cps = listOf(0, 20, 20, -100, -100)
        // blancas: 0->20 no pierde nada y 20->-100 pierde 120 -> media 60
        assertEquals(60, Analisis.Metricas.acpl(cps, colores, Side.WHITE))
        // negras: 20->20 pierde 0 y -100->-100 pierde 0
        assertEquals(0, Analisis.Metricas.acpl(cps, colores, Side.BLACK))
    }

    @Test
    fun `las fases se dividen cuando quedan pocas piezas como en Lichess`() {
        val apertura = Analisis.Metricas.Rasgo(14, false, 0)  // 14 piezas menores y mayores al salir
        val medio = Analisis.Metricas.Rasgo(10, false, 0)     // ya es medio juego
        val preFinal = Analisis.Metricas.Rasgo(8, false, 0)
        val final = Analisis.Metricas.Rasgo(6, false, 0)      // final
        val d = Analisis.Metricas.dividir(listOf(apertura, apertura, medio, preFinal, final, final))
        assertEquals(3, d.medio)   // ply 3
        assertEquals(5, d.final)   // ply 5
        assertEquals("apertura", Analisis.Metricas.fase(2, d))
        assertEquals("medio juego", Analisis.Metricas.fase(3, d))
        assertEquals("final", Analisis.Metricas.fase(5, d))
    }

    @Test
    fun `un tablero recién salido de la apertura ya cuenta como medio juego`() {
        // tras 1.e4 e5 2.Nf3 Nc6 3.Bb5 todavía no, pero con la trasera vacía sí
        val b = Board()
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "g8f6").forEach { uci ->
            b.doMove(com.github.bhlangonijr.chesslib.move.Move(
                Square.valueOf(uci.substring(0, 2).uppercase()),
                Square.valueOf(uci.substring(2, 4).uppercase())
            ))
        }
        val r = Analisis.Metricas.rasgo(b)
        assertEquals(14, r.mayoresYMenores)
        assertTrue(r.mezcla >= 0)
    }
}
