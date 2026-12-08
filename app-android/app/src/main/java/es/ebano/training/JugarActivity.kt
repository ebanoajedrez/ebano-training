package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import java.io.File
import java.util.concurrent.Executors

/** Jugar contra Maia: el humano mueve en el tablero y Maia responde en segundo plano. */
class JugarActivity : Activity() {

    private lateinit var tablero: BoardView
    private lateinit var estado: TextView
    private lateinit var detalle: TextView
    private lateinit var jugadasVista: TextView

    private var fenInicial = FEN_INICIAL
    private var partida = Partida()
    private var titulo: String? = null
    private var ladoHumano = Side.WHITE   // en los finales, el alumno juega el lado que empieza
    private var yaOfrecido = false
    private var motor: MotorMaia? = null
    private var sf: MotorStockfish? = null
    private var oponente = "maia"          // "maia" o "stockfish": se cambia con un botón
    private var modelo: File? = null
    private var elo = 1500
    private var pensando = false
    private var archivoPartida: java.io.File? = null   // la partida se guarda siempre en el mismo fichero
    private var generacion = 0                        // sube al empezar partida: descarta jugadas viejas
    private var retardoMs = 1500L     // pausa "humana" antes de mover
    private val io = Executors.newSingleThreadExecutor()
    private val store by lazy { GameStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_jugar)
        Sonidos.preparar(this)

        tablero = findViewById(R.id.tablero)
        estado = findViewById(R.id.estado)
        detalle = findViewById(R.id.detalle)
        jugadasVista = findViewById(R.id.jugadas)

        tablero.sesion = partida
        tablero.alPedirJugada = { d, h -> jugadaHumana(d, h) }
        tablero.alElegirCorona = { d, h, pieza -> jugarConCorona(d, h, pieza) }

        findViewById<Button>(R.id.btnNueva).setOnClickListener { nuevaPartida() }
        findViewById<Button>(R.id.btnNivel).setOnClickListener { elegirNivel() }
        detalle.setOnClickListener { elegirRetardo() }
        // navegación de verdad: cada botón mueve el árbol de la partida (también contra Maia)
        findViewById<Button>(R.id.btnInicio).setOnClickListener { navegar { partida.irARaiz(); true } }
        findViewById<Button>(R.id.btnAtras).setOnClickListener { navegar { partida.atras() } }
        findViewById<Button>(R.id.btnAdelante).setOnClickListener { navegar { partida.adelante() } }
        findViewById<Button>(R.id.btnFin).setOnClickListener { navegar { partida.irAlFinal(); true } }
        findViewById<Button>(R.id.btnCompartir).setOnClickListener { compartir() }
        findViewById<Button>(R.id.btnAnalizarMaia).setOnClickListener { analizar() }
        findViewById<Button>(R.id.btnOponente).setOnClickListener { elegirOponente() }

        fenInicial = intent.getStringExtra("fen") ?: FEN_INICIAL
        titulo = intent.getStringExtra("titulo")
        partida = Partida(fenInicial)
        tablero.sesion = partida
        ladoHumano = partida.turno
        tablero.girado = ladoHumano == Side.BLACK

        oponente = intent.getStringExtra("oponente") ?: "maia"
        findViewById<Button>(R.id.btnOponente).text = nombreOponente()

        val ruta = intent.getStringExtra("modelo")
        val modelos = Modelos.disponibles(this)
        modelo = modelos.firstOrNull { it.absolutePath == ruta }
            ?: modelos.minByOrNull { it.length() }
        elo = intent.getIntExtra("elo", 1500)
        retardoMs = getSharedPreferences("ajustes", MODE_PRIVATE).getLong("retardo_maia", 1500L)

        if (oponente == "maia" && modelo == null) {
            aviso("No hay ningún modelo de Maia instalado: se juega con Stockfish")
            oponente = "stockfish"
            findViewById<Button>(R.id.btnOponente).text = nombreOponente()
        }
        cargarMotor()
        refrescar()

        // al entrar a jugar se pregunta el color: blancas o negras (si no venimos de una posición montada)
        if (intent.getStringExtra("fen") == null) {
            window.decorView.postDelayed({ if (!isFinishing) pedirColorAlEntrar() }, 350)
        }
    }

    /** El recuadro de blancas o negras al empezar. */
    private fun pedirColorAlEntrar() {
        if (partida.profundidad > 0 || pensando) return
        elegirColor { color ->
            ladoHumano = color
            tablero.girado = color == Side.BLACK
            refrescar()
            if (partida.turno != ladoHumano) responder()
        }
    }

    private fun cargarMotor() {
        detalle.text = "cargando…"
        if (oponente == "stockfish") {
            io.execute {
                try {
                    val ruta = MotorStockfish.rutaEnAndroid(applicationInfo.nativeLibraryDir)
                        ?: throw IllegalStateException("Este APK no trae Stockfish")
                    val m = MotorStockfish(ruta, profundidadDe(elo), Modelos.red(this)?.absolutePath)
                    runOnUiThread {
                        sf = m
                        refrescar()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        aviso("Stockfish no arranca (${e.message}): se juega con Maia")
                        if (modelo != null) {
                            oponente = "maia"
                            findViewById<Button>(R.id.btnOponente).text = nombreOponente()
                            cargarMotor()
                        } else {
                            finish()
                        }
                    }
                }
            }
            return
        }
        val f = modelo ?: return
        io.execute {
            try {
                val m = MotorMaia(f, elo)
                runOnUiThread {
                    motor = m
                    refrescar()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    aviso("No se pudo cargar el modelo: ${e.message}")
                    finish()
                }
            }
        }
    }

    /** Fuerza del motor según el nivel: a menos Elo, menos profundidad. */
    private fun profundidadDe(elo: Int): Int = when {
        elo <= 600 -> 1
        elo <= 900 -> 2
        elo <= 1200 -> 3
        elo <= 1500 -> 5
        elo <= 1800 -> 7
        elo <= 2100 -> 9
        else -> 14
    }

    private fun nombreOponente(): String =
        if (oponente == "stockfish") "Stockfish" else "Maia"

    /** Cambiar de rival a mitad de partida (Maia ⇄ Stockfish). */
    private fun elegirOponente() {
        val opciones = arrayOf("Maia (ritmo humano)", "Stockfish (juego exacto)")
        val actual = if (oponente == "stockfish") 1 else 0
        AlertDialog.Builder(this)
            .setTitle(R.string.oponente)
            .setSingleChoiceItems(opciones, actual) { dialogo, i ->
                dialogo.dismiss()
                if ((i == 1) == (oponente == "stockfish")) return@setSingleChoiceItems
                oponente = if (i == 1) "stockfish" else "maia"
                if (oponente == "maia" && modelo == null) {
                    oponente = "stockfish"
                    aviso("No hay modelo de Maia instalado")
                    return@setSingleChoiceItems
                }
                findViewById<Button>(R.id.btnOponente).text = nombreOponente()
                try { sf?.close() } catch (e: Exception) { }
                sf = null
                try { motor?.close() } catch (e: Exception) { }
                motor = null
                cargarMotor()
                refrescar()
            }
            .show()
    }

    private fun jugadaHumana(desde: Square, hasta: Square) {
        if (pensando) return
        if (partida.turno != ladoHumano) return
        if (partida.necesitaPromocion(desde, hasta)) {
            tablero.promocion = BoardView.Promocion(desde, hasta, partida.turno)
            return
        }
        jugarConCorona(desde, hasta, null)
    }

    private fun jugarConCorona(desde: Square, hasta: Square, corona: com.github.bhlangonijr.chesslib.Piece?) {
        val nodo = partida.jugarDesdeHasta(desde, hasta, corona) ?: return
        Sonidos.jugada(partida.board, nodo.san, nodo.jugada)
        refrescar()
        responder()
    }

    private fun responder() {
        if (partida.acabada) return
        val esSF = oponente == "stockfish"
        val m = motor
        val exacto = sf
        if (esSF && exacto == null) return
        if (!esSF && m == null) return
        pensando = true
        val miGeneracion = generacion
        val tableroDeEsta = partida
        estado.text = if (esSF) "Stockfish piensa…" else "Maia piensa…"
        val inicio = System.currentTimeMillis()
        // Maia espera como un humano; Stockfish, solo un instante
        val espera = if (esSF) 250L else if (retardoMs <= 0) 0L else retardoMs + (Math.random() * 700).toLong()
        val fen = partida.board.fen
        io.execute {
            val movida = try {
                if (esSF) {
                    exacto!!.evaluar(fen).mejor?.let { uci ->
                        partida.board.legalMoves().firstOrNull { it.toString() == uci }
                    }
                } else {
                    m!!.elegir(partida.board)?.jugada
                }
            } catch (e: Exception) {
                null
            }
            // la espera es lo que tarda un humano en decidir: no menos de lo calculado
            val transcurrido = System.currentTimeMillis() - inicio
            val falta = espera - transcurrido
            if (falta > 0) Thread.sleep(falta)
            runOnUiThread {
                // si mientras pensaba se ha empezado otra partida o cambiado de rival, se tira
                if (miGeneracion != generacion || tableroDeEsta !== partida) return@runOnUiThread
                pensando = false
                if (movida != null) {
                    // el SAN hay que calcularlo ANTES de mover, o el sonido sale mal
                    val san = sanDe(partida.board, movida)
                    partida.jugar(movida)
                    Sonidos.jugada(partida.board, san)
                    detalle.text = if (esSF) "Stockfish · prof. ${profundidadDe(elo)}"
                    else "Maia $elo · ${m?.milisegundosPorJugada} ms"
                } else {
                    aviso("El rival no ha encontrado jugada")
                }
                refrescar()
            }
        }
    }

    /** SAN de una jugada en la posición actual, para el sonido. */
    private fun sanDe(board: com.github.bhlangonijr.chesslib.Board, movida: com.github.bhlangonijr.chesslib.move.Move): String =
        try {
            com.github.bhlangonijr.chesslib.move.MoveList(board.fen).apply { add(movida) }
                .toSanArray().lastOrNull() ?: ""
        } catch (e: Exception) {
            ""
        }

    private fun nuevaPartida() {
        // primera jugada: se elige color; si ya hay jugadas, se pregunta antes de empezar otra
        elegirColor { color ->
            if (partida.profundidad > 0) guardar()
            generacion++                 // lo que estuviera pensando el motor ya no vale
            pensando = false
            archivoPartida = null
            partida = Partida(fenInicial)
            tablero.sesion = partida
            yaOfrecido = false
            ladoHumano = color
            tablero.girado = color == Side.BLACK
            refrescar()
            if (partida.turno != ladoHumano) responder()
        }
    }

    /**
     * El color, como en Lichess: una tira pequeña y translúcida con tres reyes en horizontal
     * (blanco, mitad y mitad, negro). El del medio echa una moneda al aire.
     */
    private fun elegirColor(alElegir: (Side) -> Unit) {
        // fondo redondeado, oscuro y translúcido
        val fondo = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(0xAA17171C.toInt())
            setStroke(dp(1), 0x55C8A24A.toInt())
        }
        val tira = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = fondo
        }

        var dialogo: android.app.Dialog? = null

        fun celda(vista: android.view.View, accion: () -> Unit) {
            vista.isClickable = true
            vista.setOnClickListener {
                dialogo?.dismiss()
                accion()
            }
            val params = LinearLayout.LayoutParams(dp(46), dp(46))
            params.marginStart = dp(3)
            params.marginEnd = dp(3)
            tira.addView(vista, params)
        }

        celda(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.piece_white_king)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }) { alElegir(Side.WHITE) }

        celda(ReyMitadView(this)) {
            alElegir(if (Math.random() < 0.5) Side.WHITE else Side.BLACK)
        }

        celda(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.piece_black_king)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }) { alElegir(Side.BLACK) }

        // un Dialog pelado (no AlertDialog): así el ancho se ajusta a la tira
        tira.layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialogo = android.app.Dialog(this).apply {
            requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
            setContentView(tira)
            setCanceledOnTouchOutside(true)
        }
        dialogo?.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0x00000000))
        dialogo?.show()
        dialogo?.window?.setLayout(
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
        // se mide ANTES de enseñarlo y se coloca de una vez sobre el centro del tablero:
        // así no aparece arriba y luego baja
        tira.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED),
            android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED)
        )
        val ancho = tira.measuredWidth
        val alto = tira.measuredHeight
        val sitio = IntArray(2)
        tablero.getLocationOnScreen(sitio)
        val ventana = dialogo?.window
        ventana?.setGravity(android.view.Gravity.TOP or android.view.Gravity.START)
        val atributos = ventana?.attributes
        if (atributos != null) {
            atributos.x = sitio[0] + (tablero.width - ancho) / 2
            // entre las filas 4 y 5, un poco más arriba del centro exacto
            atributos.y = sitio[1] + (tablero.height * 40 / 100) - alto / 2
            ventana.attributes = atributos
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /** El material capturado, como en Lichess: arriba el del rival, abajo el tuyo. */
    private fun pintarMaterial() {
        val b = Material.calcular(partida.inicio, partida.board)
        val blancasArriba = tablero.girado   // con el tablero girado, las blancas quedan arriba
        val arriba = findViewById<android.widget.TextView>(R.id.materialArriba)
        val abajo = findViewById<android.widget.TextView>(R.id.materialAbajo)
        val deArriba = if (blancasArriba) b.comidasPorBlancas else b.comidasPorNegras
        val deAbajo = if (blancasArriba) b.comidasPorNegras else b.comidasPorBlancas
        val ventajaArriba = if (blancasArriba) b.ventaja else -b.ventaja
        arriba.text = deArriba + if (ventajaArriba > 0) "  +$ventajaArriba" else ""
        abajo.text = deAbajo + if (ventajaArriba < 0) "  +${-ventajaArriba}" else ""
    }

    /** Los cuatro botones de navegación: principio, atrás, adelante y final. */
    /** Mueve por el árbol de la partida con los botones ⏮ ◀ ▶ ⏭ (no mientras el motor piensa). */
    private fun navegar(accion: () -> Boolean) {
        if (pensando) return
        if (accion()) refrescar()
    }

    /** Pausa antes de que Maia mueva: la diferencia entre un motor y un rival. */
    private fun elegirRetardo() {
        val opciones = arrayOf("Sin pausa (instantáneo)", "1 segundo", "2 segundos", "3 segundos")
        val valores = longArrayOf(0, 1000, 2000, 3000)
        val actual = valores.indexOfFirst { it == retardoMs }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(R.string.pausa_maia)
            .setSingleChoiceItems(opciones, actual) { dialogo, i ->
                retardoMs = valores[i]
                guardarRetardo()
                dialogo.dismiss()
                refrescar()
            }
            .show()
    }

    private fun guardarRetardo() {
        getSharedPreferences("ajustes", MODE_PRIVATE).edit().putLong("retardo_maia", retardoMs).apply()
    }

    private fun elegirNivel() {
        val niveles = arrayOf("600", "900", "1200", "1500", "1800", "2100", "2400")
        AlertDialog.Builder(this)
            .setTitle(R.string.nivel)
            .setItems(niveles) { _, i ->
                elo = niveles[i].toInt()
                motor?.elo = elo
                sf?.profundidad = profundidadDe(elo)
                refrescar()
            }
            .show()
    }

    private fun refrescar() {
        tablero.invalidate()
        // al terminar, se ofrece el análisis (con el tablero y la barra)
        if (partida.acabada && partida.profundidad > 0 && !yaOfrecido) {
            yaOfrecido = true
            // la partida cuenta para el EBANELO y para el peón del día
            val premio = Progreso.partidaTerminada(
                this, partida.resultado(), elo, intent.getStringExtra("fen") != null, ladoHumano
            )
            Premios.mostrar(this, premio)
            AlertDialog.Builder(this)
                .setTitle("${getString(R.string.partida_terminada)} · ${partida.estadoTexto()}")
                .setMessage(R.string.ver_analisis)
                .setPositiveButton(R.string.analizar) { _, _ -> analizar() }
                .setNegativeButton("Ahora no", null)
                .show()
        }
        pintarMaterial()
        estado.text = when {
            partida.acabada -> partida.estadoTexto()
            pensando -> if (oponente == "stockfish") "Stockfish piensa…" else "Maia piensa…"
            else -> partida.estadoTexto()
        }
        if (!pensando) {
            detalle.text = if (oponente == "stockfish") {
                if (sf != null) "Stockfish · prof. ${profundidadDe(elo)}" else "cargando…"
            } else {
                "Maia $elo" + motor?.let { " · ${it.milisegundosPorJugada} ms" }.orEmpty()
            }
        }
        jugadasVista.text = if (partida.lineaPrincipal.isEmpty()) {
            getString(R.string.sin_jugadas)
        } else {
            ListaJugadas.construir(partida)
        }
        jugadasVista.movementMethod = android.text.method.ScrollingMovementMethod.getInstance()
        title = titulo ?: "${nombreOponente()} $elo"
    }

    /** Cabeceras del PGN con el alumno en el color que le toca. */
    private fun cabeceras(): LinkedHashMap<String, String> {
        val yo = Perfil.nombreOAlumno(this)
        val rival = "${nombreOponente()} $elo"
        // el EBANELO del alumno, que es su fuerza real en la app
        val miElo = Progreso.ebanelo(this).toString()
        return linkedMapOf(
            "White" to (if (ladoHumano == Side.WHITE) yo else rival),
            "Black" to (if (ladoHumano == Side.WHITE) rival else yo),
            // quién es quién y con cuánto, para que el informe y la lista no se líen
            "WhiteElo" to (if (ladoHumano == Side.WHITE) miElo else "$elo"),
            "BlackElo" to (if (ladoHumano == Side.WHITE) "$elo" else miElo),
            "Event" to "Entrenamiento",
            "Result" to partida.resultado()
        )
    }

    /** Guarda la partida. Siempre en el mismo archivo: antes, cada vez que la pantalla pasaba a
     *  segundo plano se creaba un fichero nuevo y «Mis partidas» se llenaba de copias. */
    private fun guardar() {
        val pgn = Pgn.construir(partida, cabeceras())
        val fichero = archivoPartida
        if (fichero != null && fichero.exists()) fichero.writeText(pgn)
        else archivoPartida = store.guardar(
            store.nombreNuevo(Perfil.nombreOAlumno(this), "${nombreOponente()} $elo"), pgn
        )
    }

    private fun analizar() {
        if (partida.lineaPrincipal.isEmpty()) {
            aviso("Todavía no hay jugadas")
            return
        }
        // medalla «Autocrítica»: analizar una partida que has perdido
        val perdi = (partida.resultado().startsWith("0-1") && ladoHumano == Side.WHITE) ||
            (partida.resultado().startsWith("1-0") && ladoHumano == Side.BLACK)
        if (perdi && Progreso.medalla(this, "autocritica")) {
            Toast.makeText(this, "Medalla: Autocrítica", Toast.LENGTH_LONG).show()
        }
        val i = Intent(this, AnalisisActivity::class.java)
        i.putExtra("pgn", Pgn.construir(partida, cabeceras()))
        // el informe tiene que saber con qué color jugaste, o te atribuye las jugadas del rival
        i.putExtra("jugador", if (ladoHumano == Side.BLACK) "black" else "white")
        startActivity(i)
    }

    private fun compartir() {
        if (partida.lineaPrincipal.isEmpty()) return
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, Pgn.construir(partida, cabeceras()))
        }
        startActivity(Intent.createChooser(i, "Compartir PGN con…"))
    }

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    override fun onPause() {
        super.onPause()
        if (partida.lineaPrincipal.isNotEmpty()) guardar()
    }

    override fun onDestroy() {
        super.onDestroy()
        try { motor?.close() } catch (e: Exception) { }
        try { sf?.close() } catch (e: Exception) { }
        io.shutdown()
    }
}
