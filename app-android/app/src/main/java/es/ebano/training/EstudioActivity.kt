package es.ebano.training

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.TextView

/**
 * Un capítulo de un estudio: tablero, flechas para ir jugada a jugada y el comentario
 * del autor debajo, igual que en el estudio original.
 */
class EstudioActivity : Activity() {

    private lateinit var tablero: BoardView
    private lateinit var comentario: TextView
    private lateinit var posicion: TextView
    private lateinit var partida: Partida
    private var capitulo: Aprende.Capitulo? = null

    // capítulos interactivos: el alumno juega su bando y la app contesta con la línea del estudio
    private var practicando = false
    private var ladoUsuario = com.github.bhlangonijr.chesslib.Side.WHITE
    private var esperado = 0
    private var aviso: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_estudio)
        tablero = findViewById(R.id.tablero)
        comentario = findViewById(R.id.comentario)
        posicion = findViewById(R.id.posicion)

        val packs = Aprende.packs(this)
        val iP = intent.getIntExtra("pack", 0).coerceIn(0, (packs.size - 1).coerceAtLeast(0))
        val pack = packs.getOrNull(iP) ?: run { finish(); return }
        val indice = intent.getIntExtra("capitulo", 0)
            .coerceIn(0, (pack.capitulos.size - 1).coerceAtLeast(0))
        val cap = pack.capitulos.getOrNull(indice) ?: run { finish(); return }
        capitulo = cap

        findViewById<TextView>(R.id.titulo).text = cap.titulo
        partida = Partida(cap.fen)
        var colocadas = 0
        cap.jugadas.forEach { if (partida.jugarSan(it.san) != null) colocadas++ }
        partida.irARaiz()   // se empieza por el principio del capítulo
        if (colocadas < cap.jugadas.size) {
            posicion.text = "${pack.nombre} · capítulo ${indice + 1} de ${pack.capitulos.size} · " +
                "${cap.jugadas.size - colocadas} jugada(s) no se pudieron leer"
        } else {
            posicion.text = "${pack.nombre} · capítulo ${indice + 1} de ${pack.capitulos.size} · " +
                "${cap.jugadas.size} jugadas"
        }
        tablero.sesion = partida
        tablero.girado = partida.turno == com.github.bhlangonijr.chesslib.Side.BLACK && cap.fen != FEN_INICIAL

        findViewById<Button>(R.id.btnInicio).setOnClickListener { partida.irARaiz(); refrescar() }
        findViewById<Button>(R.id.btnAtras).setOnClickListener { if (partida.atras()) refrescar() }
        findViewById<Button>(R.id.btnAdelante).setOnClickListener { if (partida.adelante()) refrescar() }
        findViewById<Button>(R.id.btnFin).setOnClickListener { partida.irAlFinal(); refrescar() }

        // la práctica no arranca sola: hay un botón «Practicar» para pasar la posición al tablero
        findViewById<Button>(R.id.btnPractica).setOnClickListener { practicarDeNuevo() }

        refrescar()
    }

    /** Pasa la posición a práctica: tú juegas tu bando y la app contesta con la línea del estudio. */
    private fun practicarDeNuevo() {
        val cap = capitulo ?: return
        if (cap.jugadas.isEmpty()) {
            android.widget.Toast.makeText(
                this, "Este capítulo no tiene jugadas: es solo texto", android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (cap.interactivo) {
            // el estudio trae su propia línea interactiva: se juega desde el principio del capítulo
            partida = Partida(cap.fen)
            cap.jugadas.forEach { partida.jugarSan(it.san) }
            partida.irARaiz()
            tablero.sesion = partida
        } else {
            // capítulo normal: se practica desde donde esté el tablero
            partida.irARaiz()
        }
        practicando = true
        esperado = 0
        ladoUsuario = partida.turno
        tablero.alPedirJugada = { d, h -> intentar(d, h) }
        tablero.girado = partida.turno == com.github.bhlangonijr.chesslib.Side.BLACK &&
            cap.fen != FEN_INICIAL
        pasarTurnosDeLaApp()
    }

    private fun leToca(j: Aprende.Jugada): Boolean =
        j.blancas == (ladoUsuario == com.github.bhlangonijr.chesslib.Side.WHITE)

    /** La app juega sus jugadas seguidas hasta que vuelve a tocarle al alumno. */
    private fun pasarTurnosDeLaApp() {
        val cap = capitulo ?: return
        while (esperado < cap.jugadas.size && !leToca(cap.jugadas[esperado])) {
            if (!partida.adelante()) break
            esperado++
        }
        refrescar()
    }

    private fun intentar(desde: com.github.bhlangonijr.chesslib.Square, hasta: com.github.bhlangonijr.chesslib.Square) {
        val cap = capitulo ?: return
        val j = cap.jugadas.getOrNull(esperado) ?: return
        val nodo = partida.jugarDesdeHasta(desde, hasta)
        if (nodo == null) {
            Sonidos.error()
            return
        }
        if (nodo.san != j.san) {
            partida.atras()
            Sonidos.error()
            aviso = "Esa no es la jugada del estudio. Prueba otra."
            refrescar()
            return
        }
        Sonidos.jugada(partida.board, nodo.san, nodo.jugada)
        esperado++
        aviso = null
        pasarTurnosDeLaApp()
        comentario.text = j.comentario.ifBlank { "Bien: es la jugada del estudio." }
    }

    private fun refrescar() {
        tablero.invalidate()
        val cap = capitulo ?: return
        val k = partida.profundidad
        comentario.movementMethod = android.text.method.ScrollingMovementMethod.getInstance()
        comentario.scrollTo(0, 0)
        aviso?.let { mensaje ->
            comentario.text = mensaje + "\n\n" + cap.intro.ifBlank { "" }
            return
        }
        if (practicando && k == 0) {
            comentario.text = "Capítulo interactivo: juega tú las jugadas de tu bando.\n\n" +
                cap.intro.ifBlank { "Empieza cuando quieras: mueve la pieza." }
            return
        }
        comentario.text = when {
            k == 0 -> cap.intro.ifBlank { "Pulsa ▶ para empezar el capítulo." }
            else -> {
                val j = cap.jugadas.getOrNull(k - 1)
                val cabeza = if (j != null) {
                    "${j.numero}${if (j.blancas) "." else "..."} ${j.san}\n\n"
                } else ""
                cabeza + (j?.comentario?.ifBlank { "Sin comentario en esta jugada." } ?: "")
            }
        }
    }
}
