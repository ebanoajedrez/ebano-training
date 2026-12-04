package es.ebano.training

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import java.io.File
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.exp
import kotlin.random.Random

/**
 * Maia-3 dentro del móvil (ONNX). Codifica la posición igual que el modelo original:
 * 8 copias de la posición en 96 rasgos (12 por casilla), con el que mueve siempre abajo,
 * y dos números de Elo. Devuelve la jugada elegida por la política, filtrando ilegales.
 */
class MotorMaia(
    archivo: File,
    var elo: Int = 1500,
    var temperatura: Float = 1.0f,
    var topP: Float = 0.92f,
    hilos: Int = 2
) : AutoCloseable {

    private val entorno: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val opciones = OrtSession.SessionOptions().apply {
        setIntraOpNumThreads(hilos)
        setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
    }
    private val sesion: OrtSession = entorno.createSession(archivo.absolutePath, opciones)

    private val tokens = FloatArray(64 * HISTORIAL * 12)
    private var ultimosMs = 0L
    var valorWdl: FloatArray? = null
        private set

    val milisegundosPorJugada: Long get() = ultimosMs

    data class Eleccion(val jugada: Move, val probabilidad: Float, val indice: Int)

    fun elegir(board: Board): Eleccion? {
        val inicio = System.nanoTime()
        codificar(board)
        val legales = ArrayList<Move>()
        val indices = ArrayList<Int>()
        val negras = board.sideToMove == Side.BLACK
        for (m in board.legalMoves()) {
            val i = indiceDe(m, negras)
            if (i >= 0) {
                legales.add(m)
                indices.add(i)
            }
        }
        if (legales.isEmpty()) return null

        val logits: FloatArray
        OnnxTensor.createTensor(entorno, FloatBuffer.wrap(tokens), longArrayOf(1L, 64L, (HISTORIAL * 12).toLong()))
            .use { t ->
                OnnxTensor.createTensor(entorno, IntBuffer.wrap(intArrayOf(elo)), longArrayOf(1)).use { e1 ->
                    OnnxTensor.createTensor(entorno, IntBuffer.wrap(intArrayOf(elo)), longArrayOf(1)).use { e2 ->
                        sesion.run(mapOf("tokens" to t, "self_elo" to e1, "oppo_elo" to e2)).use { r ->
                            @Suppress("UNCHECKED_CAST")
                            logits = (r[0].value as Array<FloatArray>)[0]
                            @Suppress("UNCHECKED_CAST")
                            valorWdl = (r[1].value as Array<FloatArray>)[0]
                        }
                    }
                }
            }
        ultimosMs = (System.nanoTime() - inicio) / 1_000_000

        // softmax sobre las jugadas legales
        val probs = FloatArray(legales.size)
        var maximo = Float.NEGATIVE_INFINITY
        indices.forEach { if (logits[it] > maximo) maximo = logits[it] }
        var suma = 0.0
        val t = if (temperatura <= 0.01f) 0.01f else temperatura
        for (i in indices.indices) {
            val z = exp(((logits[indices[i]] - maximo) / t).toDouble())
            probs[i] = z.toFloat()
            suma += z
        }
        for (i in probs.indices) probs[i] = (probs[i] / suma).toFloat()

        if (temperatura <= 0.01f) {
            var mejor = 0
            for (i in probs.indices) if (probs[i] > probs[mejor]) mejor = i
            return Eleccion(legales[mejor], probs[mejor], indices[mejor])
        }

        // top-p: recorta la cola y vuelve a normalizar
        val orden = probs.indices.sortedByDescending { probs[it] }
        if (topP < 1f) {
            var acumulado = 0f
            var corte = orden.size
            for ((k, idx) in orden.withIndex()) {
                acumulado += probs[idx]
                if (acumulado >= topP) { corte = k + 1; break }
            }
            val permitidos = orden.take(corte)
            var nuevaSuma = 0f
            permitidos.forEach { nuevaSuma += probs[it] }
            val filtradas = FloatArray(probs.size)
            permitidos.forEach { filtradas[it] = probs[it] / nuevaSuma }
            probs.indices.forEach { probs[it] = filtradas[it] }
        }

        var r = Random.nextFloat()
        for (i in probs.indices) {
            r -= probs[i]
            if (r <= 0f) return Eleccion(legales[i], probs[i], indices[i])
        }
        return Eleccion(legales.last(), probs.last(), indices.last())
    }

    /** Rellena los tokens: 12 rasgos por casilla, repitiendo la posición en los 8 huecos de historial. */
    private fun codificar(board: Board) {
        tokens.fill(0f)
        val negras = board.sideToMove == Side.BLACK
        for (sq in Square.values()) {
            if (sq == Square.NONE) continue
            val pieza = board.getPiece(sq) ?: continue
            if (pieza == Piece.NONE) continue
            val relativo = if (pieza.pieceSide == board.sideToMove) 0 else 6
            val rasgo = indiceTipo(pieza.pieceType) + relativo
            val fila = if (negras) 7 - sq.rank.ordinal else sq.rank.ordinal
            val casilla = fila * 8 + sq.file.ordinal
            for (h in 0 until HISTORIAL) {
                tokens[casilla * (HISTORIAL * 12) + h * 12 + rasgo] = 1f
            }
        }
    }

    companion object {
        const val HISTORIAL = 8

        private fun indiceTipo(tipo: PieceType): Int = when (tipo) {
            PieceType.PAWN -> 0
            PieceType.KNIGHT -> 1
            PieceType.BISHOP -> 2
            PieceType.ROOK -> 3
            PieceType.QUEEN -> 4
            PieceType.KING -> 5
            else -> 0
        }

        /**
         * Índice de la jugada en la salida de 4352: 64x64 para las normales y 256 para las
         * promociones (archivo de salida, archivo de llegada, pieza). Si mueven negras, se
         * voltea el tablero, como en el modelo.
         */
        fun indiceDe(m: Move, negras: Boolean): Int {
            val desdeFila = m.from.rank.ordinal
            val hastaFila = m.to.rank.ordinal
            val desdeFile = m.from.file.ordinal
            val hastaFile = m.to.file.ordinal
            val f1 = if (negras) 7 - desdeFila else desdeFila
            val f2 = if (negras) 7 - hastaFila else hastaFila
            val promo = m.promotion
            return if (promo == null || promo == Piece.NONE) {
                (f1 * 8 + desdeFile) * 64 + (f2 * 8 + hastaFile)
            } else {
                val pieza = when (promo) {
                    Piece.WHITE_QUEEN, Piece.BLACK_QUEEN -> 0
                    Piece.WHITE_ROOK, Piece.BLACK_ROOK -> 1
                    Piece.WHITE_BISHOP, Piece.BLACK_BISHOP -> 2
                    else -> 3
                }
                4096 + (desdeFile * 8 + hastaFile) * 4 + pieza
            }
        }
    }

    override fun close() {
        sesion.close()
        opciones.close()
    }
}
