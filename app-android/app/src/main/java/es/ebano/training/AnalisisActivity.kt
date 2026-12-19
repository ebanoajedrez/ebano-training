package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.github.bhlangonijr.chesslib.Side
import java.util.concurrent.Executors

/**
 * Análisis con el tablero delante: barra de evaluación, flechas para ir y volver por la partida y,
 * debajo, el comentario de la jugada que estás viendo. Desde aquí se abre el informe completo.
 */
class AnalisisActivity : Activity() {

    private lateinit var progreso: TextView
    private lateinit var comentario: TextView
    private lateinit var tablero: BoardView
    private lateinit var barra: EvalBarView
    private lateinit var valor: TextView
    private lateinit var lista: TextView
    private val io = Executors.newSingleThreadExecutor()

    private var partida = Partida()
    private var resultado: Analisis.Resultado? = null
    private var informe = ""
    private var pgnAnotado = ""
    private val CODIGO_INFORME = 4712
    private var jugador = Side.WHITE
    private var bandoPreguntado = false

    /**
     * El color del alumno mirando las cabeceras: si su nombre está en White o en Black. Null si no se
     * puede saber (entonces se pregunta antes de analizar).
     */
    /** Las marcas del informe, atadas a cada nodo de la línea principal. */
    private fun marcasPorNodo(): Map<Partida.Nodo, String> {
        val r = resultado ?: return emptyMap()
        val salida = LinkedHashMap<Partida.Nodo, String>()
        partida.lineaPrincipal.zip(r.jugadas).forEach { (nodo, eval) ->
            if (eval.esUsuario && eval.marca.isNotEmpty()) salida[nodo] = eval.marca
        }
        return salida
    }

    private fun detectarBando(cab: Map<String, String>): Side? {
        val yo = Perfil.leer(this).nombre.trim().lowercase()
        if (yo.isBlank()) return null
        val blancas = cab["White"].orEmpty().lowercase()
        val negras = cab["Black"].orEmpty().lowercase()
        val enBlancas = blancas.contains(yo)
        val enNegras = negras.contains(yo)
        return when {
            enBlancas && !enNegras -> Side.WHITE
            enNegras && !enBlancas -> Side.BLACK
            else -> null
        }
    }
    private var cabeceras = LinkedHashMap<String, String>()
    private var rutaMotor = ""
    private var mostrarMotor = false
    private var motorLibre: MotorStockfish? = null   // para evaluar las variantes que muevas tú
    private var cpLibre: Int? = null
    private var cpAntesVariante: Int? = null
    private var mejorAntesVariante: String? = null
    /** Marca propuesta para la jugada de la variante que acabas de hacer. */
    private var insigniaVariante: Pair<com.github.bhlangonijr.chesslib.Square, String>? = null
    private var juicioPendiente: com.github.bhlangonijr.chesslib.Square? = null
    private var ladoJuicio = Side.WHITE
    private var numeroJuicio = 0
    private var mejorLibre: String? = null
    private var pensandoLibre = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_analisis)
        progreso = findViewById(R.id.progreso)
        comentario = findViewById(R.id.comentario)
        tablero = findViewById(R.id.tablero)
        barra = findViewById(R.id.barra)
        valor = findViewById(R.id.valor)
        lista = findViewById(R.id.lista)
        prepararLista()
        barra.sinDatos = true
        // puedes mover las piezas: se crea una variante y el motor la evalúa al momento
        tablero.alPedirJugada = { d, h -> jugarLibre(d, h) }
        tablero.alElegirCorona = { d, h, pieza -> jugarLibreCon(d, h, pieza) }

        val pgn = intent.getStringExtra("pgn") ?: run {
            Toast.makeText(this, "No hay partida que analizar", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        jugador = if (intent.getStringExtra("jugador") == "black") Side.BLACK else Side.WHITE
        rutaMotor = MotorStockfish.rutaEnAndroid(applicationInfo.nativeLibraryDir) ?: run {
            progreso.text = getString(R.string.falta_stockfish)
            return
        }

        findViewById<Button>(R.id.btnInforme).setOnClickListener { verInforme() }
        findViewById<Button>(R.id.btnInicio).setOnClickListener { partida.irARaiz(); refrescar() }
        findViewById<Button>(R.id.btnAtras).setOnClickListener { if (partida.atras()) refrescar() }
        findViewById<Button>(R.id.btnAdelante).setOnClickListener { if (partida.adelante()) refrescar() }
        findViewById<Button>(R.id.btnFin).setOnClickListener { partida.irAlFinal(); refrescar() }
        findViewById<Button>(R.id.btnMotor).setOnClickListener {
            mostrarMotor = !mostrarMotor
            (it as Button).text = getString(if (mostrarMotor) R.string.motor_si else R.string.motor_no)
            refrescar()
        }
        findViewById<Button>(R.id.btnMomentoAtras).setOnClickListener { irAMomento(false) }
        findViewById<Button>(R.id.btnMomentoAdelante).setOnClickListener { irAMomento(true) }

        if (Modelos.red(this) == null) {
            AlertDialog.Builder(this)
                .setTitle(R.string.falta_red)
                .setMessage(R.string.falta_red_msg)
                .setPositiveButton(R.string.descargar_red) { _, _ ->
                    DescargaUI.descargar(this, Modelos.RED) { f ->
                        if (f == null) progreso.text = getString(R.string.sin_red)
                        else analizar(pgn)
                    }
                }
                .setNegativeButton("Cancelar") { _, _ -> progreso.text = getString(R.string.sin_red) }
                .show()
            return
        }
        analizar(pgn)
    }

    private fun analizar(pgn: String) {
        progreso.text = "Preparando…"
        comentario.text = "La app está mirando la partida con Stockfish. Tarda un poco; después podrás " +
            "ir y volver jugada a jugada."
        io.execute {
            try {
                val leido = Pgn.leer(pgn)
                val nueva = Partida(leido?.cabeceras?.get("FEN") ?: FEN_INICIAL)
                leido?.let {
                    cabeceras.putAll(it.cabeceras)
                    nueva.cargar(it.tokens)
                }
                if (nueva.lineaPrincipal.isEmpty()) {
                    runOnUiThread { progreso.text = "La partida no tiene jugadas" }
                    return@execute
                }
                // sin pista del intent, el bando sale de las cabeceras; si no, se pregunta
                if (intent.getStringExtra("jugador") == null && !bandoPreguntado) {
                    val detectado = detectarBando(cabeceras)
                    if (detectado == null) {
                        runOnUiThread {
                            progreso.text = "¿Con qué color jugaste?"
                            android.app.AlertDialog.Builder(this)
                                .setTitle("¿Con qué color jugaste?")
                                .setPositiveButton("Blancas") { _, _ ->
                                    jugador = Side.WHITE
                                    analizar(pgn)
                                }
                                .setNegativeButton("Negras") { _, _ ->
                                    jugador = Side.BLACK
                                    analizar(pgn)
                                }
                                .setCancelable(false)
                                .show()
                            bandoPreguntado = true
                        }
                        return@execute
                    }
                    jugador = detectado
                }
                MotorStockfish(rutaMotor, 12, Modelos.red(this)?.absolutePath).use { motor ->
                    val r = Analisis(nueva, motor, jugador).ejecutar { hechas, total ->
                        runOnUiThread { progreso.text = "Analizando $hechas de $total…" }
                    }
                    val texto = Informe.markdown(r, cabeceras, jugador)
                    // el mismo PGN, pero con las marcas (!!, !, ?, ??) y el comentario de cada
                    // jugada: así se puede exportar a Lichess o a ChessBase y se ve lo mismo
                    val marcas = HashMap<Partida.Nodo, String>()
                    val comentarios = HashMap<Partida.Nodo, String>()
                    nueva.irAlFinal()
                    val nodosDelAnalisis = nueva.camino()
                    r.jugadas.forEachIndexed { i, j ->
                        val nodo = nodosDelAnalisis.getOrNull(i) ?: return@forEachIndexed
                        if (j.esUsuario && j.marca.isNotEmpty()) marcas[nodo] = j.marca
                        if (j.esUsuario && j.clasificacion.isNotEmpty()) {
                            comentarios[nodo] = "${j.clasificacion} (${j.detalle.ifBlank { j.fase }})"
                        }
                    }
                    pgnAnotado = Pgn.construir(nueva, cabeceras, marcas, comentarios)
                    // copia para poder revisar el fichero exacto que se comparte
                    try {
                        java.io.File(cacheDir, "pgn-ultimo.pgn").writeText(pgnAnotado)
                    } catch (e: Exception) {
                        android.util.Log.e("EbanoAnalisis", "no se pudo volcar el pgn", e)
                    }
                    nueva.irARaiz()
                    runOnUiThread {
                        partida = nueva
                        resultado = r
                        informe = texto
                        Premios.mostrar(this, Progreso.analisisTerminado(this))
                        // analizar una partida propia da el escudo de torneo y, si no hubo ni un
                        // error grave del alumno, la medalla «Cero colgadas»
                        Progreso.darEscudo(this)
                        val graves = r.jugadas.count {
                            it.color == jugador && it.clasificacion == "error grave"
                        }
                        if (r.jugadas.size >= 10 && graves == 0 && Progreso.medalla(this, "cero_colgadas")) {
                            Toast.makeText(this, "Medalla: Cero colgadas", Toast.LENGTH_LONG).show()
                        }
                        tablero.sesion = partida
                        // con negras se mira desde abajo: el tablero va girado, como en la partida
                        tablero.girado = jugador == Side.BLACK
                        partida.irARaiz()
                        barra.sinDatos = false
                        refrescar()
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("EbanoAnalisis", "fallo al analizar", e)
                val motivo = e.message ?: "error desconocido"
                runOnUiThread { progreso.text = "No se pudo analizar: $motivo" }
            }
        }
    }

    /** El alumno mueve en el tablero: se crea una variante y se evalúa. */
    private fun jugarLibre(desde: com.github.bhlangonijr.chesslib.Square, hasta: com.github.bhlangonijr.chesslib.Square) {
        if (partida.necesitaPromocion(desde, hasta)) {
            tablero.promocion = BoardView.Promocion(desde, hasta, partida.turno)
            return
        }
        jugarLibreCon(desde, hasta, null)
    }

    private fun jugarLibreCon(
        desde: com.github.bhlangonijr.chesslib.Square,
        hasta: com.github.bhlangonijr.chesslib.Square,
        corona: com.github.bhlangonijr.chesslib.Piece?
    ) {
        // lo que valía la posición y lo que pedía el motor, antes de mover
        cpAntesVariante = cpLibre
        mejorAntesVariante = mejorLibre
        insigniaVariante = null
        juicioPendiente = null
        val nodo = partida.jugarDesdeHasta(desde, hasta, corona) ?: return
        juicioPendiente = nodo.jugada!!.to
        ladoJuicio = nodo.color
        numeroJuicio = nodo.numero
        Sonidos.jugada(partida.board, nodo.san, nodo.jugada)
        cpLibre = null
        mejorLibre = null
        refrescar()
        evaluarLibre()
    }

    private fun evaluarLibre() {
        val ruta = rutaMotor.ifEmpty {
            MotorStockfish.rutaEnAndroid(applicationInfo.nativeLibraryDir) ?: return
        }
        val fen = partida.fen
        pensandoLibre = true
        io.execute {
            try {
                val m = motorLibre
                    ?: MotorStockfish(ruta, 14, Modelos.red(this)?.absolutePath).also { motorLibre = it }
                val ev = m.evaluar(fen)
                runOnUiThread {
                    pensandoLibre = false
                    if (partida.fen == fen) {       // si no te has movido entretanto
                        // el motor da la nota desde el lado que mueve: con negras hay que girarla
                        cpLibre = if (partida.turno == Side.WHITE) ev.cp else ev.cp?.let { -it }
                        mejorLibre = ev.mejor
                        juzgarVariante()
                        refrescar()
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("EbanoAnalisis", "no se pudo evaluar la variante", e)
                runOnUiThread {
                    pensandoLibre = false
                    refrescar()
                }
            }
        }
    }

    /**
     * Juzga la jugada que acabas de hacer en la variante con las mismas reglas que el análisis y, si
     * merece marca, la deja puesta sobre la casilla.
     */
    private fun juzgarVariante() {
        val casilla = juicioPendiente ?: return
        juicioPendiente = null
        val antesBlancas = cpAntesVariante ?: return
        val despuesBlancas = cpLibre ?: return
        fun delLado(v: Int) = if (ladoJuicio == Side.WHITE) v else -v
        val antes = delLado(antesBlancas)
        val despues = delLado(despuesBlancas)
        val juicio = Analisis.juzgar(
            cpPv1 = antes, cpPv2 = null, cpDespues = despues, numero = numeroJuicio,
            unicaLegal = false, recaptura = false, capturaColgada = false, sacrificio = false
        )
        if (juicio.marca.isEmpty()) return
        insigniaVariante = casilla to juicio.marca
        val perdida = (antes - despues).coerceAtLeast(0) / 100.0
        comentario.text = "En tu variante: ${juicio.marca} ${juicio.clasificacion} · " +
            String.format(java.util.Locale("es"), "se pierden %.1f peones.", perdida)
    }

    /** e2e4 → jugada legal de verdad. */
    private fun movimientoUci(
        board: com.github.bhlangonijr.chesslib.Board,
        uci: String
    ): com.github.bhlangonijr.chesslib.move.Move? =
        board.legalMoves().firstOrNull { it.toString() == uci }

    private fun refrescar() {
        // si se sale de la variante, la marca de la variante se va con ella
        if (!partida.enVariante) insigniaVariante = null
        // la insignia (!!, !, ??...) va sobre la casilla de la jugada, y solo en las del alumno
        val jugadasHechas = partida.profundidad
        val enVariante = partida.enVariante
        val ultimaJugada = partida.camino().lastOrNull()?.san
        val actual = if (enVariante) null else resultado?.jugadas?.getOrNull(jugadasHechas - 1)
        // la insignia solo vale si el tablero está justo en esa jugada del análisis
        tablero.insigniaJugada = insigniaVariante ?: (
            if (actual != null && actual.esUsuario && actual.marca.isNotEmpty() &&
                actual.destino != null && actual.san == ultimaJugada
            ) actual.destino to actual.marca else null
            )
        tablero.invalidate()
        // si estás en una variante tuya, manda la evaluación del motor de esa posición
        if (partida.enVariante) {
            tablero.limpiarFlechas()
            val mejor = mejorLibre?.let { movimientoUci(partida.board, it) }
            if (mejor != null) tablero.mostrarFlecha(mejor.from, mejor.to)
            // la barra se mira desde el lado del alumno: si juega negras, el tablero va girado
            val paraMi = cpLibre?.let { if (jugador == Side.WHITE) it else -it }
            barra.cp = paraMi ?: 0
            valor.text = paraMi?.let { evalTexto(it) } ?: "…"
            lista.text = ListaJugadas.construir(partida, marcasPorNodo())
            progreso.text = "Variante · jugada ${partida.profundidad}" +
                if (pensandoLibre) " · Stockfish mirando…" else ""
            comentario.text = buildString {
                append("Estás probando una variante: mueve las piezas que quieras y el motor " +
                    "evalúa cada posición (la barra y la flecha se actualizan).\n\n")
                val cp = cpLibre
                if (cp != null) {
                    append("Stockfish: ${evalTexto(cp)}")
                    mejor?.let {
                        val san = partida.sanDe(it)
                        append(" · recomienda ${Simbolos.san(san, partida.turno == Side.BLACK)}")
                    }
                }
                append("\n\nCon ⏮ ◀ vuelves por la partida; al llegar a una jugada de la partida " +
                    "vuelve el comentario normal.")
            }
            return
        }
        val r = resultado ?: return
        val total = partida.lineaPrincipal.size
        val k = partida.profundidad

        // flechas con la jugada del motor en la posición que se está viendo
        tablero.limpiarFlechas()
        if (mostrarMotor) {
            val mejor = r.jugadas.getOrNull(k)?.mejor
            val movida = mejor?.let { movimiento(partida.board, it) }
            if (movida != null) tablero.mostrarFlecha(movida.from, movida.to)
        }

        val cpBlancas = if (k == 0) r.evalInicial else r.evaluaciones.getOrElse(k - 1) { r.evalInicial }
        // se mira desde el lado del alumno: con negras, la barra y el número van al revés
        val cp = if (jugador == Side.WHITE) cpBlancas else -cpBlancas
        // el «#-3» del mate, si esa jugada termina en mate forzado
        val mate = r.jugadas.getOrNull(k - 1)?.mate
        barra.cp = cp
        valor.text = evalTexto(cp, mate)
        lista.text = ListaJugadas.construir(partida, marcasPorNodo())
        progreso.text = "Jugada $k de $total · usa los momentos para ir a lo importante"

        comentario.text = when {
            k == 0 -> "Posición de salida de la partida.\n\nPulsa ▶ para ir viendo jugada a jugada: " +
                "la barra de la izquierda dice quién está mejor y aquí debajo se explica qué pasó."
            else -> comentarioDe(r.jugadas[k - 1])
        }
    }

    /** La jugada con su marca (?!, ?, ??, !, !!) en su color, y la explicación debajo. */
    private fun comentarioDe(j: Analisis.Eval): android.text.SpannableStringBuilder {
        val sb = android.text.SpannableStringBuilder()
        val cabeza = buildString {
            append("${j.numero}${if (j.color == Side.WHITE) "." else "..."} ")
            append(Simbolos.san(j.san, j.color == Side.BLACK))
            if (j.marca.isNotEmpty()) append(" ${j.marca}")
        }
        val desde = sb.length
        sb.append(cabeza)
        val color = when (j.marca) {
            "??" -> 0xFFE5484D.toInt()
            "?" -> 0xFFFF6B5E.toInt()
            "?!" -> 0xFFE8A33D.toInt()
            "!", "!!" -> 0xFF4CAF50.toInt()
            else -> 0xFFEDEDF2.toInt()
        }
        sb.setSpan(
            android.text.style.ForegroundColorSpan(color), desde, sb.length,
            android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        sb.setSpan(
            android.text.style.StyleSpan(android.graphics.Typeface.BOLD), desde, sb.length,
            android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        sb.append(" · ${j.clasificacion}\n\n")
        sb.append("Ventaja: ${peones(j.cpAntes)} → ${peones(j.cpDespues)} ")
        sb.append(if (j.color == jugador) "(tu jugada)." else "(jugada del rival).")
        if (j.detalle.isNotEmpty()) sb.append("\n\n" + j.detalle)
        if (j.clasificacion != "buena") {
            sb.append("\n\n")
            if (j.mejor != null && j.mejor != j.san && j.detalle.isEmpty()) {
                sb.append("Lo que pedía la posición era ")
                sb.append(Simbolos.san(j.mejor, j.color == Side.BLACK))
                sb.append(".")
            }
            j.motivo?.let { sb.append("\n" + it.replaceFirstChar { c -> c.uppercase() } + ".") }
        }
        sb.append("\n\nFase: ${j.fase}.")
        return sb
    }

    /** El número exacto que va con la barra: +5.3, −4.5 o el mate. */
    /** Centipeones en peones, con coma: +3,2 / −1,5. */
    private fun peones(cp: Int): String = when {
        cp >= 9000 -> "#"
        cp <= -9000 -> "#"
        else -> (if (cp > 0) "+" else "") +
            String.format(java.util.Locale("es"), "%.1f", cp / 100.0)
    }

    private fun evalTexto(cp: Int, mate: Int? = null): String = when {
        // siempre en negativo: lo que le falta para el mate (#-2, #-1) y # cuando ya es mate
        mate != null -> "#-${Math.abs(mate)}"
        cp >= 9000 || cp <= -9000 -> "#"
        else -> {
            val p = cp / 100.0
            val signo = if (p > 0) "+" else if (p < 0) "-" else ""
            signo + String.format(java.util.Locale.US, "%.1f", Math.abs(p))
        }
    }

    /** Salta al siguiente (o anterior) momento: solo las jugadas marcadas. */
    private fun irAMomento(adelante: Boolean) {
        val r = resultado ?: return
        val marcadas = r.jugadas.indices.filter { r.jugadas[it].marca.isNotEmpty() }
        if (marcadas.isEmpty()) {
            Toast.makeText(this, "Esta partida no tiene jugadas marcadas", Toast.LENGTH_SHORT).show()
            return
        }
        val k = partida.profundidad
        val objetivo = if (adelante) marcadas.firstOrNull { it + 1 > k } else marcadas.lastOrNull { it + 1 < k }
        if (objetivo == null) {
            Toast.makeText(
                this,
                if (adelante) "No hay más momentos" else "No hay momentos antes de esta jugada",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        irAPly(objetivo + 1)
    }

    /** La lista de jugadas es tocable: se salta a esa jugada (como en la partida). */
    private fun prepararLista() {
        lista.movementMethod = android.text.method.ScrollingMovementMethod.getInstance()
        lista.setOnClickListener { vista ->
            val tv = vista as TextView
            val nodo = nodoEn(tv, tv.x, tv.y) ?: return@setOnClickListener
            partida.irA(nodo)
            refrescar()
        }
    }

    private fun nodoEn(vista: TextView, x: Float, y: Float): Partida.Nodo? {
        val texto = vista.text as? android.text.Spanned ?: return null
        val layout = vista.layout ?: return null
        val yy = (y - vista.totalPaddingTop + vista.scrollY).toInt()
        if (yy < 0 || yy > layout.height) return null
        val linea = layout.getLineForVertical(yy)
        val xx = (x - vista.totalPaddingLeft).toInt()
        val offset = layout.getOffsetForHorizontal(linea, xx.toFloat())
        val todos = texto.getSpans(0, texto.length, SpanJugada::class.java)
        val encontrado = todos.firstOrNull {
            offset in texto.getSpanStart(it)..texto.getSpanEnd(it)
        }
        return encontrado?.nodo
    }

    /** SAN → jugada legal en esa posición. */
    private fun movimiento(board: com.github.bhlangonijr.chesslib.Board, san: String): com.github.bhlangonijr.chesslib.move.Move? {
        val prueba = com.github.bhlangonijr.chesslib.Board().apply { loadFromFen(board.fen) }
        for (m in prueba.legalMoves()) {
            val texto = try {
                com.github.bhlangonijr.chesslib.move.MoveList(board.fen).apply { add(m) }
                    .toSanArray().lastOrNull()
            } catch (e: Exception) {
                null
            }
            if (texto == san) return m
        }
        return null
    }

    private fun irAPly(k: Int) {
        var nodo: Partida.Nodo = partida.raiz
        repeat(k) {
            nodo = nodo.hijos.firstOrNull() ?: return
        }
        partida.irA(nodo)
        refrescar()
    }

    private fun verInforme() {
        if (informe.isEmpty()) {
            Toast.makeText(this, "Todavía se está analizando", Toast.LENGTH_SHORT).show()
            return
        }
        val nombre = (cabeceras["White"] ?: "partida") + "-" + (cabeceras["Date"] ?: "informe")
        val i = Intent(this, InformeActivity::class.java)
            .putExtra("informe", informe)
            .putExtra("pgn", pgnAnotado)
            .putExtra("nombre", nombre)
        val r = resultado
        if (r != null) {
            // datos de la gráfica: probabilidad de ganar de las blancas en cada posición
            val cps = ArrayList<Int>()
            cps.add(r.evalInicial)
            cps.addAll(r.evaluaciones.take(r.jugadas.size))
            while (cps.size < r.jugadas.size + 1) cps.add(cps.lastOrNull() ?: 0)
            i.putExtra("ganancias", DoubleArray(cps.size) { Analisis.ganancia(cps[it]) })
            i.putExtra("medio", r.faseMedio ?: 0)
            i.putExtra("final", r.faseFinal ?: 0)
            i.putExtra("yoBlancas", jugador == Side.WHITE)
            // los errores del alumno, del peor al menos, en plies (1..n)
            val errores = r.jugadas.mapIndexedNotNull { k, j ->
                if (j.color == jugador && (j.clasificacion == "error" || j.clasificacion == "error grave")) {
                    (k + 1) to j.pierde
                } else null
            }.sortedByDescending { it.second }.map { it.first }
            i.putExtra("errores", errores.toIntArray())
        }
        startActivityForResult(i, CODIGO_INFORME)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == CODIGO_INFORME && resultCode == RESULT_OK) {
            val ply = data?.getIntExtra("irAPly", -1) ?: -1
            if (ply >= 0) irAPly(ply)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try { motorLibre?.close() } catch (e: Exception) { }
        io.shutdown()
    }
}
