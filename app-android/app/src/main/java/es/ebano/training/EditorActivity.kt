package es.ebano.training

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/**
 * Tablero virtual para montar una posición: se elige la pieza y se coloca con el dedo.
 * Sale el FEN y se puede jugar contra Maia desde ahí.
 */
class EditorActivity : Activity() {

    private lateinit var tablero: BoardView
    private lateinit var textoFen: TextView
    private lateinit var estado: TextView
    private val piezas = HashMap<Square, Piece>()
    private var elegida: Piece = Piece.WHITE_KING
    private var borrando = false
    private var blancasMueven = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)
        tablero = findViewById(R.id.tablero)
        textoFen = findViewById(R.id.fen)
        estado = findViewById(R.id.estado)

        tablero.modoEdicion = true
        tablero.piezasEdicion = piezas
        tablero.alTocarCasilla = { sq -> colocar(sq) }
        // tocar una pieza cambia su color; arrastrarla la mueve
        tablero.alTocarPieza = { sq -> cambiarColor(sq) }
        tablero.alMoverPieza = { desde, hasta -> mover(desde, hasta) }

        enlazarPaleta()
        findViewById<Button>(R.id.btnBorrar).setOnClickListener {
            borrando = !borrando
            (it as Button).text = if (borrando) "Borrando…" else getString(R.string.borrar_pieza)
        }
        findViewById<Button>(R.id.btnVaciar).setOnClickListener {
            piezas.clear()
            refrescar()
        }
        findViewById<Button>(R.id.btnTurno).setOnClickListener {
            blancasMueven = !blancasMueven
            refrescar()
        }
        findViewById<Button>(R.id.btnPegarFen).setOnClickListener { pedirFen() }
        findViewById<Button>(R.id.btnJugar).setOnClickListener { jugar() }

        // se empieza con la posición inicial, que es lo más cómodo para retocar
        partirDe("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR")
        refrescar()
    }

    private fun enlazarPaleta() {
        val pares = listOf(
            R.id.pRey to Piece.WHITE_KING, R.id.pDama to Piece.WHITE_QUEEN,
            R.id.pTorre to Piece.WHITE_ROOK, R.id.pAlfil to Piece.WHITE_BISHOP,
            R.id.pCaballo to Piece.WHITE_KNIGHT, R.id.pPeon to Piece.WHITE_PAWN,
            R.id.pReyN to Piece.BLACK_KING, R.id.pDamaN to Piece.BLACK_QUEEN,
            R.id.pTorreN to Piece.BLACK_ROOK, R.id.pAlfilN to Piece.BLACK_BISHOP,
            R.id.pCaballoN to Piece.BLACK_KNIGHT, R.id.pPeonN to Piece.BLACK_PAWN
        )
        for ((id, pieza) in pares) {
            findViewById<android.widget.ImageButton>(id).setOnClickListener {
                elegida = pieza
                borrando = false
                findViewById<Button>(R.id.btnBorrar).text = getString(R.string.borrar_pieza)
                val color = if (pieza.pieceSide == Side.WHITE) "blanco" else "negro"
                estado.text = "Colocando ${Explicar.nombre(pieza.pieceType)} $color. Toca una casilla vacía."
            }
        }
    }

    /** Para pegar el FEN de un estudio de Lichess (o de cualquier sitio). */
    private fun pedirFen() {
        val campo = android.widget.EditText(this).apply {
            setText(fenActual())
            setHint("8/8/8/8/8/8/8/8 w - - 0 1")
        }
        android.app.AlertDialog.Builder(this)
            .setTitle(R.string.pegar_fen)
            .setView(campo)
            .setPositiveButton("Cargar") { _, _ -> cargarFen(campo.text.toString()) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun cargarFen(texto: String) {
        val partes = texto.trim().split(Regex("\\s+"))
        if (partes.isEmpty() || partes[0].isBlank()) return
        partirDe(partes[0])
        blancasMueven = partes.getOrNull(1)?.startsWith("w") ?: true
        refrescar()
    }

    private fun cambiarColor(sq: Square) {
        if (borrando) {
            piezas.remove(sq)
            refrescar()
            return
        }
        val p = piezas[sq] ?: return
        if (p.pieceType == PieceType.KING) {
            val otros = piezas.filterValues { it.pieceType == PieceType.KING && it.pieceSide == p.pieceSide.flip() }.keys.toList()
            for (k in otros) piezas.remove(k)
        }
        piezas[sq] = Piece.make(p.pieceSide.flip(), p.pieceType)
        refrescar()
    }

    private fun mover(desde: Square, hasta: Square) {
        val p = piezas.remove(desde) ?: return
        piezas[hasta] = p
        refrescar()
    }

    private fun colocar(sq: Square) {
        if (borrando) {
            piezas.remove(sq)
        } else {
            // un rey de cada color: si se pone otro, se quita el anterior
            if (elegida.pieceType == PieceType.KING) {
                val sobran = piezas.filterValues { it == elegida }.keys.toList()
                for (k in sobran) piezas.remove(k)
            }
            piezas[sq] = elegida
        }
        refrescar()
    }

    private fun refrescar() {
        tablero.piezasEdicion = piezas
        tablero.invalidate()
        val fen = fenActual()
        textoFen.text = fen
        findViewById<Button>(R.id.btnTurno).text =
            if (blancasMueven) getString(R.string.mueven_blancas) else getString(R.string.mueven_negras)
    }

    private fun jugar() {
        val reyes = piezas.values.count { it.pieceType == PieceType.KING }
        if (reyes != 2) {
            Toast.makeText(this, getString(R.string.faltan_reyes), Toast.LENGTH_LONG).show()
            return
        }
        // Stockfish puede colgarse con posiciones imposibles: se comprueban antes de empezar
        problemaDeLaPosicion(fenActual())?.let { motivo ->
            Toast.makeText(this, motivo, Toast.LENGTH_LONG).show()
            return
        }
        val i = Intent(this, JugarActivity::class.java)
        i.putExtra("fen", fenActual())
        i.putExtra("titulo", "Posición propia")
        startActivity(i)
    }

    private fun fenActual(): String {
        val sb = StringBuilder()
        for (fila in 7 downTo 0) {
            var vacias = 0
            for (col in 0..7) {
                val sq = Square.values()[fila * 8 + col]
                val p = piezas[sq]
                if (p == null) {
                    vacias++
                } else {
                    if (vacias > 0) {
                        sb.append(vacias)
                        vacias = 0
                    }
                    sb.append(letra(p))
                }
            }
            if (vacias > 0) sb.append(vacias)
            if (fila > 0) sb.append('/')
        }
        sb.append(if (blancasMueven) " w " else " b ")
        sb.append(enroques()).append(" - 0 1")
        return sb.toString()
    }

    /** Derechos de enroque según dónde estén reyes y torres (antes salía siempre «-»). */
    private fun enroques(): String {
        val sb = StringBuilder()
        val reyBlanco = piezas.entries.firstOrNull {
            it.value == Piece.WHITE_KING
        }?.key
        if (reyBlanco == Square.E1) {
            if (piezas[Square.H1] == Piece.WHITE_ROOK) sb.append('K')
            if (piezas[Square.A1] == Piece.WHITE_ROOK) sb.append('Q')
        }
        val reyNegro = piezas.entries.firstOrNull { it.value == Piece.BLACK_KING }?.key
        if (reyNegro == Square.E8) {
            if (piezas[Square.H8] == Piece.BLACK_ROOK) sb.append('k')
            if (piezas[Square.A8] == Piece.BLACK_ROOK) sb.append('q')
        }
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    /** Null si la posición es válida; si no, el motivo para el aviso. */
    private fun problemaDeLaPosicion(fen: String): String? {
        // peones en la primera o en la última fila
        for ((sq, p) in piezas) {
            if (p.pieceType == PieceType.PAWN && (sq.rank == com.github.bhlangonijr.chesslib.Rank.RANK_1 ||
                    sq.rank == com.github.bhlangonijr.chesslib.Rank.RANK_8)
            ) {
                return getString(R.string.peon_en_ultima_fila)
            }
        }
        // el bando que no mueve no puede estar en jaque
        val campos = fen.split(" ").toMutableList()
        campos[1] = if (campos[1] == "w") "b" else "w"
        val girada = campos.joinToString(" ")
        return try {
            val b = com.github.bhlangonijr.chesslib.Board().apply { loadFromFen(girada) }
            if (b.isKingAttacked) getString(R.string.bando_en_jaque) else null
        } catch (e: Exception) {
            getString(R.string.posicion_ilegal)
        }
    }

    private fun letra(p: Piece): Char {
        val c = when (p.pieceType) {
            PieceType.KING -> 'k'
            PieceType.QUEEN -> 'q'
            PieceType.ROOK -> 'r'
            PieceType.BISHOP -> 'b'
            PieceType.KNIGHT -> 'n'
            else -> 'p'
        }
        return if (p.pieceSide == Side.WHITE) c.uppercaseChar() else c
    }

    private fun partirDe(colocacion: String) {
        piezas.clear()
        val filas = colocacion.split("/")
        for ((indice, fila) in filas.withIndex()) {
            var col = 0
            for (c in fila) {
                if (c.isDigit()) {
                    col += c.digitToInt()
                } else {
                    val sq = Square.values()[(7 - indice) * 8 + col]
                    piezas[sq] = Piece.fromFenSymbol(c.toString())
                    col++
                }
            }
        }
    }
}
