package es.ebano.training

import com.github.bhlangonijr.chesslib.Side
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Los puntos de la partida tienen que leerse desde el lado del alumno. Antes, jugando con negras,
 * ganar restaba 2 y perder sumaba 4 o 5.
 */
class PuntuacionTest {

    @Test
    fun `con blancas, ganar suma 4 y perder resta 2`() {
        assertEquals(4, Progreso.puntosDePartida("1-0", Side.WHITE, 1200, false))
        assertEquals(-2, Progreso.puntosDePartida("0-1", Side.WHITE, 1200, false))
    }

    @Test
    fun `con negras, ganar es 0-1 y suma 4`() {
        assertEquals(4, Progreso.puntosDePartida("0-1", Side.BLACK, 1200, false))
        assertEquals(-2, Progreso.puntosDePartida("1-0", Side.BLACK, 1200, false))
    }

    @Test
    fun `un rival de 1800 o mas paga 5, y las tablas 2`() {
        assertEquals(5, Progreso.puntosDePartida("1-0", Side.WHITE, 1800, false))
        assertEquals(5, Progreso.puntosDePartida("0-1", Side.BLACK, 2100, false))
        assertEquals(2, Progreso.puntosDePartida("1/2-1/2", Side.WHITE, 1500, false))
        assertEquals(2, Progreso.puntosDePartida("1/2-1/2", Side.BLACK, 1500, false))
    }

    @Test
    fun `los finales valen una vez y media`() {
        assertEquals(6, Progreso.puntosDePartida("1-0", Side.WHITE, 1200, true))
        assertEquals(-3, Progreso.puntosDePartida("0-1", Side.WHITE, 1200, true))
        // 5 * 1,5 = 7,5 -> 7 con la división entera
        assertEquals(7, Progreso.puntosDePartida("0-1", Side.BLACK, 1900, true))
    }

    @Test
    fun `una partida sin resultado no suma ni resta`() {
        assertEquals(0, Progreso.puntosDePartida("*", Side.WHITE, 1200, false))
    }

    @Test
    fun `la base del EBANELO sale del Elo FIDE con prioridad clasico, rapido, blitz`() {
        assertEquals(1650, Progreso.baseDesdeFide(1650, 1600, 1580))
        assertEquals(1600, Progreso.baseDesdeFide(0, 1600, 1580))
        assertEquals(1580, Progreso.baseDesdeFide(0, 0, 1580))
        assertEquals(1000, Progreso.baseDesdeFide(0, 0, 0))
        assertEquals(1000, Progreso.baseDesdeFide(-1, 0, 0))
    }

    @Test
    fun `un ejercicio mucho mas facil que el alumno no suma`() {
        // con 1300, un problema de 700 no cuenta; uno de 1250 sí; uno de 1100, la mitad
        assertEquals(0.0, Progreso.factorDificultad(700, 1300), 0.001)
        assertEquals(1.0, Progreso.factorDificultad(1250, 1300), 0.001)
        assertEquals(0.5, Progreso.factorDificultad(1100, 1300), 0.001)
        assertEquals(1.0, Progreso.factorDificultad(2100, 1300), 0.001)
    }

    @Test
    fun `los rangos del club`() {
        assertEquals("Canterano", Progreso.rango(999))
        assertEquals("Tercera", Progreso.rango(1000))
        assertEquals("Segunda", Progreso.rango(1350))
        assertEquals("Primera", Progreso.rango(1700))
        assertEquals("Preferente", Progreso.rango(2000))
        assertEquals("Maestro Ébano", Progreso.rango(2250))
    }
}
