package es.ebano.training

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.move.Move

/**
 * Los sonidos de Lichess (mover, comer, jaque, mate…). Van dentro del APK, en res/raw,
 * y suenan en el tablero: juegos, partidas y ejercicios.
 */
object Sonidos {

    private var pool: SoundPool? = null
    private val cargados = HashMap<String, Int>()

    /** Si en los ajustes se han desactivado los sonidos, no suena nada. */
    fun activados(contexto: Context): Boolean =
        contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE).getBoolean("sonidos", true)

    private var silenciado = false

    fun preparar(contexto: Context) {
        silenciado = !activados(contexto)
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        cargados["move"] = p.load(contexto, R.raw.move, 1)
        cargados["capture"] = p.load(contexto, R.raw.capture, 1)
        cargados["check"] = p.load(contexto, R.raw.check, 1)
        cargados["checkmate"] = p.load(contexto, R.raw.checkmate, 1)
        cargados["error"] = p.load(contexto, R.raw.error, 1)
        cargados["victory"] = p.load(contexto, R.raw.victory, 1)
        cargados["draw"] = p.load(contexto, R.raw.draw, 1)
        cargados["select"] = p.load(contexto, R.raw.select, 1)
        pool = p
    }

    fun tocar(nombre: String, volumen: Float = 0.9f) {
        if (silenciado) return
        val id = cargados[nombre] ?: return
        pool?.play(id, volumen, volumen, 1, 0, 1f)
    }

    /** Suena lo que toca: mate, jaque, captura o jugada normal. */
    fun jugada(despues: Board, san: String, movida: Move? = null) {
        when {
            despues.isMated || despues.isStaleMate -> tocar("checkmate")
            despues.isKingAttacked -> tocar("check")
            san.contains('x') -> tocar("capture")
            else -> tocar("move")
        }
    }

    fun error() = tocar("error")
}
