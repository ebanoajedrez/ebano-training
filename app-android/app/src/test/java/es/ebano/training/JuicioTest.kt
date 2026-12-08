package es.ebano.training

import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import org.junit.Assert.assertEquals
import org.junit.Test

/** Las reglas nuevas de errores y aciertos, y la conversión del mate en centipeones. */
class JuicioTest {

    private fun juzgar(
        cpPv1: Int, cpPv2: Int?, cpDespues: Int,
        numero: Int = 12, unica: Boolean = false, recaptura: Boolean = false,
        colgada: Boolean = false, sacrificio: Boolean = false
    ) = Analisis.juzgar(cpPv1, cpPv2, cpDespues, numero, unica, recaptura, colgada, sacrificio)

    @Test
    fun `los umbrales de 80, 150 y 300 centipeones`() {
        assertEquals("imprecisión", juzgar(100, 100, 20).clasificacion)   // pierde 80
        assertEquals("?!", juzgar(100, 100, 20).marca)
        assertEquals("error", juzgar(200, 200, 40).clasificacion)          // pierde 160
        assertEquals("error grave", juzgar(350, 350, 40).clasificacion)    // pierde 310
        assertEquals("??", juzgar(350, 350, 40).marca)
        assertEquals("buena", juzgar(100, 100, 30).clasificacion)          // pierde 70
    }

    @Test
    fun `una posicion ya perdida no se regana`() {
        // iba 6 abajo y sigue 9 abajo: no es un error suyo, ya estaba perdido
        assertEquals("buena", juzgar(-600, -700, -900).clasificacion)
        // pero si entra en mate forzado, si cuenta
        assertEquals("error grave", juzgar(-600, -700, -9960).clasificacion)
    }

    @Test
    fun `si sigue ganando no se regana la simplificacion`() {
        assertEquals("buena", juzgar(550, 500, 380).clasificacion)
        // tirar una ganada sí es error grave
        assertEquals("error grave", juzgar(500, 400, 0).clasificacion)
    }

    @Test
    fun `entrar en mate forzado es error grave`() {
        assertEquals("error grave", juzgar(50, 30, -9000).clasificacion)
    }

    @Test
    fun `los aciertos obvios no llevan marca`() {
        // única jugada legal
        assertEquals("", juzgar(300, 300, 350, unica = true).marca)
        // recaptura
        assertEquals("", juzgar(200, 100, 220, recaptura = true).marca)
        // captura de pieza colgada
        assertEquals("", juzgar(400, 100, 500, colgada = true).marca)
        // apertura sin ganancia decisiva
        assertEquals("", juzgar(200, 100, 250, numero = 3).marca)
    }

    @Test
    fun `brillante con sacrificio y jugada unica`() {
        val j = juzgar(80, -150, 100, sacrificio = true)   // brecha 230, pierde 0
        assertEquals("brillante", j.clasificacion)
        assertEquals("!!", j.marca)
        // sin sacrificio no es brillante
        assertEquals("gran jugada", juzgar(80, -150, 100, sacrificio = false).clasificacion)
    }

    @Test
    fun `gran jugada por remate y por unica buena`() {
        assertEquals("!", juzgar(120, -40, 400).marca)          // remate: 2a opción no ganaba
        assertEquals("!", juzgar(-50, -300, 50).marca)          // única que sostiene
    }

    @Test
    fun `defensa tenaz en posicion inferior`() {
        // aguanta sin colapsar y la segunda opción era mucho peor; no llega a "gran jugada"
        val j = juzgar(-250, -400, -260)
        assertEquals("defensa tenaz", j.clasificacion)
        assertEquals("!?", j.marca)
        // si la segunda opción colapsaba de verdad, es "gran jugada" (salvación)
        assertEquals("gran jugada", juzgar(-250, -400, -240).clasificacion)
    }

    @Test
    fun `el mate se convierte en centipeones y no en cero`() {
        val mate3 = MotorStockfish.Evaluacion(null, 3, "e1e2")
        assertEquals(9970, Analisis.cpDesde(mate3, Side.WHITE))
        assertEquals(-9970, Analisis.cpDesde(mate3, Side.BLACK))
        val mateContra = MotorStockfish.Evaluacion(null, -2, "e1e2")
        assertEquals(-9980, Analisis.cpDesde(mateContra, Side.WHITE))
        // sin mate, el cp tal cual
        assertEquals(-35, Analisis.cpDesde(MotorStockfish.Evaluacion(-35, null, "a2a3"), Side.WHITE))
        assertEquals(35, Analisis.cpDesde(MotorStockfish.Evaluacion(-35, null, "a2a3"), Side.BLACK))
    }

    @Test
    fun `la coronacion de negras usa piezas negras`() {
        val negra = Analisis.uciAMovimiento("e2e1q")
        assertEquals(Piece.BLACK_QUEEN, negra!!.promotion)
        val blanca = Analisis.uciAMovimiento("e7e8n")
        assertEquals(Piece.WHITE_KNIGHT, blanca!!.promotion)
    }
}
