package es.ebano.training

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList

/**
 * Practicar mates y táctica: se resuelve jugando en el tablero, jugada a jugada.
 * La app contesta con la defensa de la línea; si te equivocas, vuelve esa jugada atrás.
 */
class PracticaActivity : Activity() {

    private lateinit var tablero: BoardView
    private lateinit var estado: TextView
    private lateinit var detalle: TextView
    private lateinit var pista: TextView

    private var puzzles: List<Ejercicios.Puzzle> = emptyList()
    private var indice = 0
    private var partida = Partida()
    private var bloqueado = false
    private var resueltos = 0
    private var linea: List<String> = emptyList()
    private var paso = 0            // índice dentro de la línea (0 = te toca a ti)
    private var pistas = 0
    private var resuelto = false
    private var flechas = false
    private var dbTema: String? = null        // si viene de la biblioteca, se piden más tandas
    private var dbDif: String? = null
    private var cargando = false
    private var desde = 0            // por dónde va la página de la biblioteca
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_practica)
        Sonidos.preparar(this)
        tablero = findViewById(R.id.tablero)
        estado = findViewById(R.id.estado)
        detalle = findViewById(R.id.detalle)
        pista = findViewById(R.id.pista)

        dbTema = intent.getStringExtra("dbTema")
        dbDif = intent.getStringExtra("dbDif")
        val paquete = intent.getStringExtra("paquete") ?: ""
        puzzles = when {
            dbTema != null -> {
                // se empieza por donde lo dejaste la última vez
                desde = Recorrido.hechas(this, dbTema!!, dbDif)
                Biblioteca.ejercicios(this, dbTema!!, dbDif, TANDA, desde)
            }
            paquete.isNotEmpty() -> Ejercicios.puzzles(this, paquete)
            else -> emptyList()
        }
        if (puzzles.isEmpty()) {
            estado.text = "No hay ejercicios cargados"
            return
        }
        tablero.alPedirJugada = { d, h -> jugadaHumana(d, h) }
        tablero.alElegirCorona = { d, h, pieza -> jugarConCorona(d, h, pieza) }
        findViewById<Button>(R.id.btnPista).setOnClickListener { darPista() }
        findViewById<Button>(R.id.btnFlechas).setOnClickListener {
            flechas = !flechas
            (it as Button).text = getString(if (flechas) R.string.flechas_si else R.string.flechas_no)
            refrescarFlechas()
        }
        findViewById<Button>(R.id.btnAnalizarEjercicio).setOnClickListener { analizar() }
        findViewById<Button>(R.id.btnSolucion).setOnClickListener { verSolucion() }
        findViewById<Button>(R.id.btnSiguiente).setOnClickListener { siguiente() }
        mostrar(0)
    }

    /**
     * Mezcla equilibrada: un poco de cada —mates cortos, mates largos, patrones y táctica—,
     * todo barajado para que no se sepa lo que viene.
     */
    private fun mostrar(i: Int) {
        handler.removeCallbacksAndMessages(null)
        indice = ((i % puzzles.size) + puzzles.size) % puzzles.size
        val p = puzzles[indice]
        partida = partidaDe(p)
        tablero.sesion = partida
        // si resuelven las negras, el tablero se gira: juegas desde tu lado
        tablero.girado = partida.turno == Side.BLACK
        tablero.pista = null
        tablero.limpiarFlechas()
        bloqueado = false
        resuelto = false
        linea = p.soluciones.firstOrNull().orEmpty()
        paso = 0
        pistas = 0
        estado.text = if (p.distancia > 0) "Mate en ${p.distancia}" else "Encuentra la mejor jugada"
        detalle.text = "${indice + 1} de ${puzzles.size} · $resueltos bien"
        pista.text = textoInicial(p)
        tablero.invalidate()
        refrescarFlechas()
    }

    /**
     * Apunta el avance solo si el ejercicio estaba resuelto: pasar con «Siguiente» uno sin resolver no
     * cuenta para la barra (igual que fallar no cuenta para el peón del día).
     */
    private fun apuntarAvance() {
        if (dbTema != null && resuelto) {
            Recorrido.guardarHechas(this, dbTema!!, dbDif, desde + indice + 1)
        }
    }

    private fun textoInicial(p: Ejercicios.Puzzle): String = buildString {
        append(if (partida.turno == Side.WHITE) "Juegas con blancas." else "Juegas con negras.")
        if (p.distancia == 1) append(" Da mate en una.")
        else if (p.distancia > 1) append(" Da mate en ${p.distancia}: la app contesta y sigues tú.")
        else append(" Hay una jugada que gana: búscala.")
        // si se ha entrado por un tipo concreto, se dice ese (el de la fila que has tocado)
        val etiqueta = dbTema?.let { Biblioteca.nombre(it) } ?: p.tipo
        if (etiqueta.isNotEmpty()) append("\n${if (p.distancia > 0) "Patrón" else "Tema"}: $etiqueta.")
        val tuyas = (linea.size + 1) / 2
        if (tuyas > 1) append("\nTe toca a ti ${paso / 2 + 1} de $tuyas.")
    }

    private fun jugadaHumana(desde: Square, hasta: Square) {
        if (bloqueado || resuelto) return
        if (partida.necesitaPromocion(desde, hasta)) {
            // como en Lichess: las cuatro piezas salen en el tablero
            tablero.promocion = BoardView.Promocion(desde, hasta, partida.turno)
            return
        }
        jugarConCorona(desde, hasta, null)
    }

    private fun jugarConCorona(desde: Square, hasta: Square, corona: com.github.bhlangonijr.chesslib.Piece?) {
        if (bloqueado || resuelto) return
        val antes = partida.fen
        val nodo = partida.jugarDesdeHasta(desde, hasta, corona) ?: return
        tablero.limpiarFlechas()
        tablero.pista = null
        tablero.invalidate()

        val esperado = linea.getOrNull(paso)
        if (esperado == null || nodo.san != esperado) {
            pista.text = if (puzzles[indice].distancia > 0)
                "Esa no da mate. Prueba otra: jaques primero."
            else "Esa no gana. Prueba otra."
            Sonidos.error()
            Progreso.ejercicioFallado(this)
            bloqueado = true
            handler.postDelayed({
                partida = Partida(antes)
                tablero.sesion = partida
                tablero.invalidate()
                bloqueado = false
                refrescarFlechas()
            }, 450)
            return
        }

        Sonidos.jugada(partida.board, nodo.san, nodo.jugada)
        paso++
        if (paso >= linea.size) {
            terminar()
            return
        }
        // contesta la defensa de la línea, y vuelve a ser tu turno
        bloqueado = true
        handler.postDelayed({
            val defensa = linea[paso]
            val movida = movimiento(partida.board, defensa)
            if (movida != null) {
                partida.jugar(movida)
                Sonidos.jugada(partida.board, defensa, movida)
                tablero.invalidate()
                paso++
            }
            bloqueado = false
            if (paso >= linea.size) terminar() else actualizarPista()
            refrescarFlechas()
        }, 650)
    }

    private fun actualizarPista() {
        val p = puzzles[indice]
        val tuyas = (linea.size + 1) / 2
        pista.text = buildString {
            append("Sigue: te toca ${paso / 2 + 1} de $tuyas.")
            val etiqueta = dbTema?.let { Biblioteca.nombre(it) } ?: p.tipo
            if (etiqueta.isNotEmpty()) append("\n${if (p.distancia > 0) "Patrón" else "Tema"}: $etiqueta.")
        }
    }

    private fun terminar() {
        resuelto = true
        apuntarAvance()
        bloqueado = false
        resueltos++
        Premios.mostrar(
            this,
            Progreso.ejercicioResuelto(
                this, pistas > 0, puzzles[indice].distancia, puzzles[indice].rating
            )
        )
        detalle.text = "${indice + 1} de ${puzzles.size} · $resueltos bien"
        pista.text = if (puzzles[indice].distancia > 0) "¡Mate! Pulsa «Siguiente»."
        else "¡Ganado! Pulsa «Siguiente»."
        tablero.pista = null
        tablero.invalidate()
    }

    /** La bombilla: primero señala la pieza, después la jugada entera. */
    private fun darPista() {
        if (bloqueado || resuelto) return
        val esperado = linea.getOrNull(paso) ?: return
        val movida = movimiento(partida.board, esperado) ?: return
        pistas++
        tablero.pista = movida.from
        if (pistas == 1) {
            pista.text = "Mueve la pieza marcada. Pulsa otra vez si quieres ver la jugada."
        } else {
            tablero.limpiarFlechas()
            tablero.mostrarFlecha(movida.from, movida.to)
            pista.text = "Es ${Simbolos.san(esperado, partida.turno == Side.BLACK)}. Prueba tú."
        }
    }

    /** Enseña la línea entera, con pausas. */
    private fun verSolucion() {
        handler.removeCallbacksAndMessages(null)
        val p = puzzles[indice]
        partida = partidaDe(p)
        tablero.sesion = partida
        tablero.girado = partida.turno == Side.BLACK
        tablero.pista = null
        tablero.limpiarFlechas()
        bloqueado = true
        resuelto = true
        pista.text = "La solución:"
        var i = 0
        fun siguienteJugada() {
            if (i >= linea.size) {
                bloqueado = false
                pista.text = "Esa es la línea. Pulsa «Siguiente»."
                tablero.invalidate()
                return
            }
            val movida = movimiento(partida.board, linea[i]) ?: run { bloqueado = false; return }
            partida.jugar(movida)
            Sonidos.jugada(partida.board, linea[i], movida)
            tablero.limpiarFlechas()
            tablero.invalidate()
            i++
            handler.postDelayed({ siguienteJugada() }, 700)
        }
        siguienteJugada()
    }

    /** La flecha con la jugada buena, si está activado. */
    private fun refrescarFlechas() {
        if (!flechas || resuelto) {
            tablero.limpiarFlechas()
            return
        }
        val esperado = linea.getOrNull(paso)
        val movida = esperado?.let { movimiento(partida.board, it) }
        if (movida == null) tablero.limpiarFlechas() else tablero.mostrarFlecha(movida.from, movida.to)
    }

    /** Lleva la línea que llevas hecha al análisis (barra, lista de jugadas y flechas). */
    private fun analizar() {
        if (partida.lineaPrincipal.isEmpty()) {
            pista.text = "Todavía no hay jugadas que analizar."
            return
        }
        val cab = linkedMapOf(
            "White" to "Ejercicio", "Black" to "Práctica", "Event" to "ÉbanoTraining",
            "Date" to android.text.format.DateFormat.format("yyyy.MM.dd", System.currentTimeMillis()).toString()
        )
        startActivity(
            Intent(this, AnalisisActivity::class.java).putExtra("pgn", Pgn.construir(partida, cab))
        )
    }

    private fun siguiente() {
        handler.removeCallbacksAndMessages(null)
        apuntarAvance()
        // de la biblioteca se piden tandas nuevas: no se acaba nunca
        if (indice + 1 >= puzzles.size && dbTema != null) {
            pedirMas(despuesAvanzar = true)
            return
        }
        mostrar(indice + 1)
    }

    /**
     * Pide otra tanda de la biblioteca y la añade a la lista. Los ejercicios ya vistos no se
     * repiten mientras queden nuevos.
     */
    private fun pedirMas(despuesAvanzar: Boolean = false) {
        val tema = dbTema ?: return
        if (cargando) return
        cargando = true
        pista.text = "Buscando más ejercicios…"
        io.execute {
            val siguiente = desde + puzzles.size
            var nuevos = Biblioteca.ejercicios(this, tema, dbDif, TANDA, siguiente)
            var vuelta = false
            if (nuevos.isEmpty()) {
                // se han visto todos los del tipo: se empieza otra vez (×2, ×3…)
                vuelta = true
                nuevos = Biblioteca.ejercicios(this, tema, dbDif, TANDA, 0)
            }
            runOnUiThread {
                cargando = false
                if (nuevos.isEmpty()) {
                    pista.text = "No hay más ejercicios de este tipo."
                    return@runOnUiThread
                }
                if (vuelta) {
                    Recorrido.sumarVuelta(this, tema, dbDif)
                    desde = 0
                    puzzles = nuevos
                    indice = -1
                    val v = Recorrido.vueltas(this, tema, dbDif)
                    pista.text = "¡Has terminado todos! Empiezas otra vez (×${v + 1})."
                } else {
                    puzzles = puzzles + nuevos
                    pista.text = textoInicial(puzzles[indice])
                }
                if (despuesAvanzar) mostrar(indice + 1)
            }
        }
    }

    /**
     * La partida del ejercicio: si se guardó, se juega antes la jugada del rival, para que quede
     * sombreada como en Lichess (y explica de dónde sale la posición).
     */
    private fun partidaDe(p: Ejercicios.Puzzle): Partida {
        if (p.fenAntes.isEmpty() || p.previa.length < 4) return Partida(p.fen)
        return try {
            val previa = Partida(p.fenAntes)
            val desde = Square.fromValue(p.previa.substring(0, 2).uppercase())
            val hasta = Square.fromValue(p.previa.substring(2, 4).uppercase())
            // se juega la del rival para dejar la posición del ejercicio y su sombreado
            if (previa.jugarDesdeHasta(desde, hasta) != null) previa else Partida(p.fen)
        } catch (e: Exception) {
            Partida(p.fen)
        }
    }

    private fun movimiento(board: Board, san: String): Move? {
        val prueba = Board().apply { loadFromFen(board.fen) }
        for (m in prueba.legalMoves()) {
            if (sanDe(prueba, m) == san) return m
        }
        return null
    }

    private fun sanDe(board: Board, movida: Move): String? = try {
        MoveList(board.fen).apply { add(movida) }.toSanArray().lastOrNull()
    } catch (e: Exception) {
        null
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        io.shutdown()
    }

    companion object {
        /** Cuántos ejercicios se piden de golpe a la biblioteca. */
        private const val TANDA = 40
    }
}
