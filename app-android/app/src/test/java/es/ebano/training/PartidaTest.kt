package es.ebano.training

import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartidaTest {

    private fun con(vararg pares: Pair<Square, Square>) = Partida().apply {
        pares.forEach { (d, h) -> jugarDesdeHasta(d, h) }
    }

    @Test
    fun `posicion inicial tiene 20 jugadas legales`() {
        assertEquals(20, Partida().legales().size)
    }

    @Test
    fun `notacion de las primeras jugadas`() {
        val p = con(Square.E2 to Square.E4, Square.E7 to Square.E5, Square.G1 to Square.F3)
        assertEquals(listOf("e4", "e5", "Nf3"), p.camino().map { it.san })
        assertEquals(3, p.profundidad)
        assertEquals(3, p.lineaPrincipal.size)
    }

    @Test
    fun `una jugada ilegal no se aplica`() {
        val p = Partida()
        assertNull(p.jugarDesdeHasta(Square.E2, Square.E5))
        assertEquals(0, p.profundidad)
        assertEquals(20, p.legales().size)
    }

    @Test
    fun `atras y adelante recorren la linea sin perderla`() {
        val p = con(Square.D2 to Square.D4)
        val fen0 = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        assertTrue(p.atras())
        assertEquals(0, p.profundidad)
        assertEquals(fen0, p.fen)
        assertEquals(1, p.lineaPrincipal.size)
        assertTrue(p.adelante())
        assertEquals(1, p.profundidad)
    }

    @Test
    fun `enroque y promocion en notacion`() {
        val p = Partida("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        p.jugarDesdeHasta(Square.E1, Square.G1)
        assertEquals("O-O", p.camino().first().san)

        val c = Partida("8/P7/8/8/8/8/8/k6K w - - 0 1")
        assertTrue(c.necesitaPromocion(Square.A7, Square.A8))
        c.jugarDesdeHasta(Square.A7, Square.A8, Piece.WHITE_QUEEN)
        assertTrue(c.camino().first().san.startsWith("a8=Q"))
    }

    @Test
    fun `pgn de ida y vuelta conserva la partida`() {
        val p = con(
            Square.E2 to Square.E4, Square.C7 to Square.C5,
            Square.G1 to Square.F3, Square.D7 to Square.D6
        )
        val texto = Pgn.construir(p, mapOf("White" to "Juan", "Black" to "Maia", "Event" to "Prueba"))
        assertTrue(texto.contains("[White \"Juan\"]"))
        assertTrue(texto.contains("1. e4 c5 2. Nf3 d6"))
        assertTrue(texto.endsWith("*\n"))

        val leido = Pgn.leer(texto)!!
        assertEquals(listOf("e4", "c5", "Nf3", "d6"), leido.jugadas)

        val otra = Partida()
        assertEquals(4, otra.cargar(leido.tokens))
        assertEquals(p.movetext(), otra.movetext())
    }

    @Test
    fun `una variante se exporta entre parentesis y no borra la linea`() {
        val p = con(Square.E2 to Square.E4, Square.E7 to Square.E5, Square.G1 to Square.F3)
        assertEquals(3, p.lineaPrincipal.size)

        p.irARaiz()
        p.jugarDesdeHasta(Square.D2, Square.D4)          // 1.d4 como variante de 1.e4
        assertEquals(3, p.lineaPrincipal.size)           // la principal sigue igual
        val textos = p.movetext()
        assertTrue(textos, textos.startsWith("1. e4 ( 1. d4"))
        assertTrue(textos, textos.contains(") 1... e5 2. Nf3"))

        // y una variante dentro de la variante
        val q = con(Square.E2 to Square.E4, Square.E7 to Square.E5)
        q.irARaiz()
        q.jugarDesdeHasta(Square.D2, Square.D4)
        q.jugarDesdeHasta(Square.D7, Square.D5)
        q.jugarDesdeHasta(Square.C2, Square.C4)
        val t2 = q.movetext()
        assertTrue(t2, t2.contains("( 1. d4 d5 2. c4)"))
    }

    @Test
    fun `borrar una jugada quita su rama y vuelve al padre`() {
        val p = con(Square.E2 to Square.E4, Square.E7 to Square.E5)
        p.irARaiz()
        p.jugarDesdeHasta(Square.D2, Square.D4)          // variante de 1.e4
        assertEquals(1, p.borrarActual())                 // se borra solo 1.d4
        assertEquals(2, p.lineaPrincipal.size)            // la principal sigue: e4 e5
        assertEquals(0, p.profundidad)                    // y volvemos a la posición inicial
        assertTrue(p.actual.esRaiz)
    }

    @Test
    fun `quitar una jugada borra lo que venia detras y deja la linea legal`() {
        val p = con(Square.E2 to Square.E4, Square.E7 to Square.E5, Square.G1 to Square.F3)
        p.irARaiz()
        p.adelante()                                  // situados en 1.e4
        assertEquals("e4", p.actual.san)
        assertEquals(3, p.quitarActual())             // e4, e5 y Nf3
        assertTrue(p.lineaPrincipal.isEmpty())        // se queda en la posición inicial
        assertTrue(p.board.legalMoves().isNotEmpty()) // el tablero sigue siendo legal
    }

    @Test
    fun `subir una variante la convierte en principal`() {
        val p = con(Square.E2 to Square.E4, Square.E7 to Square.E5)
        p.irARaiz()
        p.jugarDesdeHasta(Square.D2, Square.D4)       // 1.d4 como variante
        assertTrue(p.subirALaPrincipal())
        assertEquals("d4", p.lineaPrincipal.first().san)
        assertTrue(p.movetext(), p.movetext().startsWith("1. d4 ( 1. e4 e5)"))
    }

    @Test
    fun `importar pgn con variantes reconstruye el arbol`() {
        val texto = """
            [Event "Clase"]
            [White "Ana"]
            [Black "Luis"]
            [Result "1-0"]

            1. e4 (1. d4 d5 2. c4) 1... e5 2. Nf3 Nc6 1-0
        """.trimIndent()
        val leido = Pgn.leer(texto)!!
        assertEquals("Ana", leido.cabeceras["White"])
        val p = Partida()
        assertTrue(p.cargar(leido.tokens) >= 5)
        assertEquals(4, p.lineaPrincipal.size)        // e4 e5 Nf3 Nc6
        val raiz = p.raiz
        assertEquals(2, raiz.hijos.size)              // e4 y d4
        assertEquals("d5", raiz.hijos[1].hijos[0].san)
    }

    @Test
    fun `pgn con comentarios se limpia`() {
        val texto = """
            [Event "Clase"]
            1. e4 {salida} e5 ; comentario hasta fin de linea
            2. Nf3 Nc6 1-0
        """.trimIndent()
        val p = Pgn.leer(texto)!!
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6"), p.jugadas)
        assertEquals("1-0", p.resultado)
    }

    @Test
    fun `las figurinas no cambian el PGN`() {
        val p = con(Square.E2 to Square.E4, Square.G8 to Square.F6, Square.G1 to Square.F3)
        val pgn = Pgn.construir(p)
        assertTrue(pgn.contains("1. e4 Nf6 2. Nf3"))
        assertEquals("1. e4 ♞f6 2. ♘f3", Notacion.linea(p.camino().map { it.san }))
        assertEquals("e8=♕", Notacion.figurina("e8=Q", true))
        assertEquals("O-O", Notacion.figurina("O-O", true))
    }

    @Test
    fun `mate se detecta y da resultado`() {
        val p = Partida()
        listOf(
            Square.E2 to Square.E4, Square.E7 to Square.E5,
            Square.F1 to Square.C4, Square.B8 to Square.C6,
            Square.D1 to Square.H5, Square.G8 to Square.F6,
            Square.H5 to Square.F7
        ).forEach { (d, h) -> assertNotNull(p.jugarDesdeHasta(d, h)) }
        assertTrue(p.acabada)
        assertEquals("1-0", p.resultado())
    }

    @Test
    fun `se puede coronar a caballo y no siempre sale dama`() {
        // rey blanco, peón a punto de coronar, rey negro lejos
        val p = Partida("8/4P3/8/8/8/8/8/K6k w - - 0 1")
        assertTrue(p.necesitaPromocion(Square.E7, Square.E8))
        val nodo = p.jugarDesdeHasta(Square.E7, Square.E8, Piece.WHITE_KNIGHT)
        assertNotNull(nodo)
        assertEquals("e8=N", nodo!!.san)
        // sin decir la pieza, se corona dama (comportamiento de siempre)
        val p2 = Partida("8/4P3/8/8/8/8/8/K6k w - - 0 1")
        assertEquals("e8=Q", p2.jugarDesdeHasta(Square.E7, Square.E8)!!.san)
    }

    @Test
    fun `un PGN con dos partidas se puede leer por separado`() {
        val texto = """
            [Event "Primera"]
            [White "Ana"]
            [Black "Luis"]

            1. e4 e5 2. Nf3 1-0

            [Event "Segunda"]
            [White "Marta"]
            [Black "Paco"]

            1. d4 d5 1/2-1/2
        """.trimIndent()
        val partidas = Pgn.leerTodas(texto)
        assertEquals(2, partidas.size)
        assertEquals("Ana", partidas[0].cabeceras["White"])
        assertEquals("Marta", partidas[1].cabeceras["White"])
        assertEquals(listOf("e4", "e5", "Nf3"), partidas[0].tokens)
        assertEquals(listOf("d4", "d5"), partidas[1].tokens)
        assertEquals("1/2-1/2", partidas[1].resultado)
    }
}
