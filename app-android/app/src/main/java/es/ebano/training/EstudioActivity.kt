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

        refrescar()
    }

    private fun refrescar() {
        tablero.invalidate()
        val cap = capitulo ?: return
        val k = partida.profundidad
        comentario.movementMethod = android.text.method.ScrollingMovementMethod.getInstance()
        comentario.scrollTo(0, 0)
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
