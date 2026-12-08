package es.ebano.training

import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Análisis de punta a punta en la JVM contra el Stockfish del escritorio:
 * evalúa, clasifica, calcula precisión y escribe el informe.
 */
class AnalisisTest {

    private val motorEscritorio = File("/home/jfebles/Documentos/Planilla2PGN/engines/stockfish/stockfish")

    @Test
    fun `con negras se juzga al alumno y no al rival`() {
        assumeTrue("falta stockfish", motorEscritorio.exists())
        val p = Partida()
        listOf(
            Square.E2 to Square.E4, Square.F7 to Square.F6,
            Square.F1 to Square.C4, Square.G7 to Square.G5
        ).forEach { (d, h) -> p.jugarDesdeHasta(d, h) }

        MotorStockfish(motorEscritorio.absolutePath, 8).use { motor ->
            val r = Analisis(p, motor, Side.BLACK).ejecutar()
            val mios = r.jugadas.filter { it.esUsuario }
            assertEquals(2, mios.size)
            assertTrue(
                "el alumno regaló la partida: ${mios.map { it.clasificacion }}",
                mios.any { it.clasificacion == "error grave" }
            )
            assertTrue("precisión del alumno ${r.precisionUsuario}", r.precisionUsuario < 60.0)
            // las blancas jugaron bien: su precisión tiene que ser alta, no un 45 %
            assertTrue("precisión de las blancas ${r.precisionBlancas}", r.precisionBlancas > 60.0)
        }
    }

    @Test
    fun `con blancas el que pierde material baja de precisión`() {
        assumeTrue("falta stockfish", motorEscritorio.exists())
        val p = Partida()
        listOf(
            Square.F2 to Square.F3, Square.E7 to Square.E5,
            Square.G2 to Square.G4, Square.D8 to Square.H4
        ).forEach { (d, h) -> p.jugarDesdeHasta(d, h) }

        MotorStockfish(motorEscritorio.absolutePath, 8).use { motor ->
            val r = Analisis(p, motor, Side.WHITE).ejecutar()
            assertTrue("precisión del alumno ${r.precisionUsuario}", r.precisionUsuario < 60.0)
            assertTrue(
                "mate en contra del alumno: ${r.jugadas.last().cpDespues}",
                r.jugadas.filter { it.esUsuario }.any { it.cpDespues <= -9000 }
            )
        }
    }

    @Test
    fun `el informe de una partida corta tiene las secciones y números`() {
        assumeTrue("falta stockfish", motorEscritorio.exists())
        val p = Partida()
        listOf(
            Square.E2 to Square.E4, Square.E7 to Square.E5,
            Square.G1 to Square.F3, Square.B8 to Square.C6,
            Square.F1 to Square.B5, Square.G8 to Square.F6
        ).forEach { (d, h) -> p.jugarDesdeHasta(d, h) }

        MotorStockfish(motorEscritorio.absolutePath, 8).use { motor ->
            val r = Analisis(p, motor, Side.WHITE).ejecutar()
            assertEquals(6, r.jugadas.size)
            // solo se evalúa al alumno: las jugadas de las negras no llevan nota ni marca
            assertTrue("precisión del alumno ${r.precisionUsuario}", r.precisionUsuario in 40.0..100.0)
            assertEquals(Side.WHITE, r.jugadas.first().color)
            assertTrue(r.jugadas.first { it.color == Side.BLACK }.esUsuario == false)
            assertTrue(r.jugadas.filter { !it.esUsuario }.all { it.marca.isEmpty() && it.clasificacion.isEmpty() })
            // la barra mide a los dos, así que la precisión del rival también se calcula
            assertTrue("precisión negra ${r.precisionNegras}", r.precisionNegras in 0.0..100.0)

            val texto = Informe.markdown(
                r,
                linkedMapOf("White" to "Blancas", "Black" to "Negras", "Result" to "*", "Event" to "Prueba")
            )
            assertTrue(texto.contains("## Los números"))
            assertTrue(texto.contains("## Tu patrón de error"))
            assertTrue(texto.contains("## Plan para la próxima semana"))
        }
    }

    @Test
    fun `la ganancia y la precision siguen la formula de lichess`() {
        assertEquals(50.0, Analisis.ganancia(0), 0.01)
        assertTrue(Analisis.ganancia(300) > 70.0)
        assertTrue(Analisis.ganancia(-300) < 30.0)
        assertTrue(Analisis.precision(0.0) > 99.0)
        assertTrue(Analisis.precision(30.0) < 30.0)
        // los umbrales nuevos, en centipeones y desde el punto de vista del alumno
        assertEquals("error grave", Analisis.juzgar(300, 300, 0, 12, false, false, false, false).clasificacion)
        assertEquals("buena", Analisis.juzgar(300, 300, 295, 12, false, false, false, false).clasificacion)
    }

    @Test
    fun `los comentarios traen hechos comprobados`() {
        assumeTrue("falta stockfish", motorEscritorio.exists())
        val pgn = File("/home/jfebles/Documentos/Ajedrez-PGN/partida-socas-rodriguez-2026-01-31.pgn")
        assumeTrue("falta la partida de prueba", pgn.exists())
        val leido = Pgn.leer(pgn.readText())!!
        val partida = Partida()
        leido.cabeceras.forEach { (k, v) -> }
        partida.cargar(leido.tokens)

        MotorStockfish(motorEscritorio.absolutePath, 8).use { motor ->
            val r = Analisis(partida, motor).ejecutar()
            val conHechos = r.jugadas.filter { it.detalle.isNotEmpty() }
            println("jugadas con comentario: ${conHechos.size} de ${r.jugadas.size}")
            r.jugadas.filter { it.clasificacion != "buena" }.take(8).forEach {
                println("  ${it.numero}${if (it.color == Side.WHITE) "." else "..."} ${it.san} ${it.marca} -> ${it.detalle}")
            }
            assertTrue("todos los errores deberían llevar comentario",
                r.jugadas.filter { it.clasificacion == "error" || it.clasificacion == "error grave" }
                    .all { it.detalle.isNotEmpty() })
        }
    }
}
