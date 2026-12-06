package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import java.io.File

class BoardActivity : Activity() {

    private lateinit var tablero: BoardView
    private lateinit var estado: TextView
    private lateinit var contador: TextView
    private lateinit var jugadasVista: TextView
    private lateinit var store: GameStore

    private var partida = Partida()
    private val cabeceras = LinkedHashMap<String, String>()
    private var archivo: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_board)
        Sonidos.preparar(this)
        store = GameStore(this)

        tablero = findViewById(R.id.tablero)
        estado = findViewById(R.id.estado)
        contador = findViewById(R.id.contador)
        jugadasVista = findViewById(R.id.jugadas)

        cabeceras["White"] = intent.getStringExtra("blancas") ?: "Blancas"
        cabeceras["Black"] = intent.getStringExtra("negras") ?: "Negras"
        cabeceras["Event"] = intent.getStringExtra("evento") ?: "Entrenamiento"

        intent.getStringExtra("archivo")?.let { ruta ->
            val f = File(ruta)
            if (f.exists()) {
                archivo = f
                importarTexto(store.leer(f))
            }
        }
        intent.getStringExtra("pgn")?.let { importarTexto(it) }
        // venimos de «Registra tus partidas»: se guarda sin preguntar
        if (intent.getBooleanExtra("registrar", false) && partida.lineaPrincipal.isNotEmpty()) {
            guardar(false)
        }

        tablero.sesion = partida
        tablero.alPedirJugada = { desde, hasta -> pedirJugada(desde, hasta) }

        findViewById<Button>(R.id.btnInicio).setOnClickListener { partida.irARaiz(); refrescar() }
        findViewById<Button>(R.id.btnAtras).setOnClickListener {
            if (!partida.atras()) aviso(getString(R.string.en_el_inicio)) else refrescar()
        }
        findViewById<Button>(R.id.btnAdelante).setOnClickListener {
            if (!partida.adelante()) aviso(getString(R.string.en_el_final)) else refrescar()
        }
        findViewById<Button>(R.id.btnFin).setOnClickListener { partida.irAlFinal(); refrescar() }
        findViewById<Button>(R.id.btnGirar).setOnClickListener { tablero.girado = !tablero.girado }
        findViewById<Button>(R.id.btnGuardar).setOnClickListener { guardar(true) }
        findViewById<Button>(R.id.btnAnalizar).setOnClickListener { analizar() }
        findViewById<Button>(R.id.btnCompartir).setOnClickListener { compartir() }
        findViewById<Button>(R.id.btnCopiar).setOnClickListener { copiar() }

        prepararLista()
        refrescar()
    }

    /** La lista de jugadas es tocable: un toque va a esa jugada, una pulsación larga abre su menú. */
    private fun prepararLista() {
        jugadasVista.movementMethod = android.text.method.ScrollingMovementMethod.getInstance()
        val detector = android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: android.view.MotionEvent): Boolean {
                val nodo = nodoEn(e.x, e.y) ?: return false
                partida.irA(nodo)
                refrescar()
                return true
            }

            override fun onLongPress(e: android.view.MotionEvent) {
                nodoEn(e.x, e.y)?.let { menuJugada(it) }
            }
        })
        jugadasVista.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            false
        }
    }

    private fun nodoEn(x: Float, y: Float): Partida.Nodo? {
        val texto = jugadasVista.text as? android.text.Spanned ?: return null
        val layout = jugadasVista.layout ?: return null
        val yy = (y - jugadasVista.totalPaddingTop + jugadasVista.scrollY).toInt()
        if (yy < 0 || yy > layout.height) return null
        val linea = layout.getLineForVertical(yy)
        val xx = (x - jugadasVista.totalPaddingLeft).toInt()
        val offset = layout.getOffsetForHorizontal(linea, xx.toFloat())
        val todos = texto.getSpans(0, texto.length, SpanJugada::class.java)
        val encontrado = todos.firstOrNull {
            val a = texto.getSpanStart(it)
            val z = texto.getSpanEnd(it)
            offset in a..z
        }
        return encontrado?.nodo
    }

    private fun menuJugada(nodo: Partida.Nodo) {
        val opciones = ArrayList<String>()
        if (nodo !== partida.actual) opciones.add(getString(R.string.ir_a_jugada))
        if (nodo.padre != null && nodo.padre!!.hijos.firstOrNull() !== nodo) {
            opciones.add(getString(R.string.subir_principal))
        }
        opciones.add(getString(R.string.borrar_desde_aqui))

        AlertDialog.Builder(this)
            .setTitle("${nodo.numero}${if (nodo.color == Side.WHITE) "." else "..."} ${nodo.san}")
            .setItems(opciones.toTypedArray()) { _, i ->
                when (opciones[i]) {
                    getString(R.string.ir_a_jugada) -> {
                        partida.irA(nodo); refrescar()
                    }
                    getString(R.string.subir_principal) -> {
                        partida.irA(nodo)
                        partida.subirALaPrincipal()
                        refrescar()
                        aviso(getString(R.string.hecha_principal))
                    }
                    else -> confirmarBorradoEn(nodo)
                }
            }
            .show()
    }

    private fun importarTexto(texto: String) {
        val partidas = Pgn.leerTodas(texto)
        if (partidas.isEmpty()) {
            aviso("Ese archivo no parece un PGN")
            return
        }
        if (partidas.size == 1) {
            abrir(partidas[0])
            return
        }
        // varias partidas en el mismo archivo: se elige una (antes se mezclaban todas)
        val titulos = partidas.mapIndexed { i, p ->
            val b = p.cabeceras["White"].orEmpty().ifBlank { "?" }
            val n = p.cabeceras["Black"].orEmpty().ifBlank { "?" }
            "${i + 1}. $b – $n"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.elegir_partida, partidas.size))
            .setItems(titulos) { _, i -> abrir(partidas[i]) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun abrir(leido: Pgn.Leido) {
        cabeceras.putAll(leido.cabeceras)
        // si el PGN empieza en una posición montada (FEN), se respeta
        leido.cabeceras["FEN"]?.let { fen ->
            if (fen != FEN_INICIAL) {
                partida = Partida(fen)
                tablero.sesion = partida
            }
        }
        val n = partida.cargar(leido.tokens)
        if (n == 0) aviso("No se ha podido leer ninguna jugada")
    }

    private fun pedirJugada(desde: Square, hasta: Square) {
        if (partida.necesitaPromocion(desde, hasta)) {
            val piezas = arrayOf("Dama", "Torre", "Alfil", "Caballo")
            val valores = arrayOf(Piece.WHITE_QUEEN, Piece.WHITE_ROOK, Piece.WHITE_BISHOP, Piece.WHITE_KNIGHT)
            AlertDialog.Builder(this)
                .setTitle(R.string.promocion)
                .setItems(piezas) { _, i ->
                    val corona = if (partida.turno == Side.WHITE) valores[i]
                    else when (valores[i]) {
                        Piece.WHITE_QUEEN -> Piece.BLACK_QUEEN
                        Piece.WHITE_ROOK -> Piece.BLACK_ROOK
                        Piece.WHITE_BISHOP -> Piece.BLACK_BISHOP
                        else -> Piece.BLACK_KNIGHT
                    }
                    aplicar(desde, hasta, corona)
                }
                .show()
            return
        }
        aplicar(desde, hasta, null)
    }

    private fun aplicar(desde: Square, hasta: Square, corona: Piece?) {
        val nodo = partida.jugarDesdeHasta(desde, hasta, corona)
        if (nodo == null) {
            aviso("Jugada ilegal")
            Sonidos.error()
            return
        }
        Sonidos.jugada(partida.board, nodo.san, nodo.jugada)
        refrescar()
        if (nodo.hermanos().isNotEmpty()) aviso(getString(R.string.variante_anadida))
    }

    private fun confirmarBorradoEn(nodo: Partida.Nodo) {
        AlertDialog.Builder(this)
            .setTitle(R.string.borrar_titulo)
            .setMessage(getString(R.string.borrar_msg2, nodo.san))
            .setPositiveButton(R.string.borrar) { _, _ ->
                partida.irA(nodo)
                val n = partida.borrarActual()
                refrescar()
                aviso(getString(R.string.borradas, n))
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun refrescar() {
        tablero.invalidate()
        estado.text = partida.estadoTexto()
        val total = partida.lineaPrincipal.size
        contador.text = when {
            total == 0 && partida.profundidad == 0 -> ""
            partida.enVariante -> getString(R.string.contador_var, partida.profundidad)
            else -> getString(R.string.contador, partida.profundidad, total)
        }
        jugadasVista.text = if (partida.lineaPrincipal.isEmpty()) {
            getString(R.string.sin_jugadas)
        } else {
            ListaJugadas.construir(partida)
        }
        tablero.limpiarFlechas()
        title = "${cabeceras["White"]} – ${cabeceras["Black"]}"
    }

    private fun pgnActual(): String = Pgn.construir(partida, cabeceras)

    private fun guardar(avisar: Boolean) {
        if (partida.lineaPrincipal.isEmpty()) {
            if (avisar) aviso("Todavía no hay jugadas")
            return
        }
        val nombre = archivo?.name ?: store.nombreNuevo(
            cabeceras["White"] ?: "Blancas",
            cabeceras["Black"] ?: "Negras"
        )
        archivo = store.guardar(nombre, pgnActual())
        if (avisar) aviso(getString(R.string.guardada))
    }

    private fun analizar() {
        if (partida.lineaPrincipal.isEmpty()) {
            aviso("Todavía no hay jugadas")
            return
        }
        val i = Intent(this, AnalisisActivity::class.java)
        i.putExtra("pgn", pgnActual())
        startActivity(i)
    }

    private fun compartir() {
        if (partida.lineaPrincipal.isEmpty()) {
            aviso("Todavía no hay jugadas")
            return
        }
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Partida ÉbanoTraining")
            putExtra(Intent.EXTRA_TEXT, pgnActual())
        }
        startActivity(Intent.createChooser(i, "Compartir PGN con…"))
    }

    private fun copiar() {
        val c = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        c.setPrimaryClip(ClipData.newPlainText("PGN", pgnActual()))
        aviso(getString(R.string.pgn_copiado))
    }

    private fun aviso(texto: String) {
        Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()
    }

    override fun onPause() {
        super.onPause()
        if (partida.lineaPrincipal.isNotEmpty()) guardar(false)
    }
}
