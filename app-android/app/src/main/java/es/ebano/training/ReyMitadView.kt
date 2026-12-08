package es.ebano.training

import android.content.Context
import android.graphics.Canvas
import android.view.View

/**
 * El rey «mitad y mitad» del selector de color: la mitad izquierda blanca y la derecha negra,
 * como el icono de Lichess para el color al azar.
 */
class ReyMitadView(context: Context) : View(context) {

    private val blanca = context.getDrawable(R.drawable.piece_white_king)
    private val negra = context.getDrawable(R.drawable.piece_black_king)

    override fun onDraw(canvas: Canvas) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return
        blanca?.let {
            it.setBounds(0, 0, w, h)
            canvas.save()
            canvas.clipRect(0, 0, w / 2, h)
            it.draw(canvas)
            canvas.restore()
        }
        negra?.let {
            it.setBounds(0, 0, w, h)
            canvas.save()
            canvas.clipRect(w / 2, 0, w, h)
            it.draw(canvas)
            canvas.restore()
        }
    }
}
