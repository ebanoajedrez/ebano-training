package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Aprende: los packs de PGN (un archivo = un pack) y, dentro de cada pack, sus capítulos.
 * Se despliegan como el árbol de finales y cada capítulo se abre en el tablero.
 */
class AprendeActivity : Activity() {

    private lateinit var contenedor: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_aprende)
        contenedor = findViewById(R.id.lista)
        findViewById<Button>(R.id.btnAnadir).setOnClickListener { elegirPgn() }
        findViewById<Button>(R.id.btnClub).setOnClickListener { buscarDelClub() }
        pintar()
        // si está activado en Ajustes, se mira el catálogo al abrir, con 3 s de tope
        if (getSharedPreferences("ajustes", MODE_PRIVATE).getBoolean("club_auto", true)) {
            Thread {
                val packs = Club.catalogo(3000) ?: return@Thread
                val nuevos = Club.actualizar(this, packs)
                if (nuevos > 0) runOnUiThread {
                    pintar()
                    Toast.makeText(this, "$nuevos pack(s) nuevos del club", Toast.LENGTH_SHORT).show()
                }
            }.start()
        }
    }

    /** Mira el catálogo del repositorio y se baja lo que falte o haya cambiado. */
    private fun buscarDelClub() {
        val boton = findViewById<Button>(R.id.btnClub)
        boton.isEnabled = false
        boton.text = "Mirando el catálogo del club…"
        Thread {
            val packs = Club.catalogo()
            val nuevos = if (packs != null) Club.actualizar(this, packs) else 0
            runOnUiThread {
                boton.isEnabled = true
                boton.text = getString(R.string.buscar_club)
                when {
                    packs == null -> Toast.makeText(
                        this, "No hay conexión (o el catálogo no responde)", Toast.LENGTH_LONG
                    ).show()
                    nuevos == 0 -> Toast.makeText(
                        this, "No hay nada nuevo del club", Toast.LENGTH_SHORT
                    ).show()
                    else -> {
                        Toast.makeText(this, "$nuevos pack(s) nuevos del club", Toast.LENGTH_SHORT).show()
                        pintar()
                    }
                }
            }
        }.start()
    }

    private fun pintar() {
        contenedor.removeAllViews()
        val packs = Aprende.packs(this)
        if (packs.isEmpty()) {
            contenedor.addView(TextView(this).apply {
                text = "No hay packs todavía: pulsa «Añadir un PGN propio»."
                setTextColor(getColor(R.color.texto_suave))
                textSize = 13f
            })
            return
        }
        packs.forEachIndexed { iP, pack -> añadirPack(iP, pack) }
    }

    /** Meter un PGN propio: se copia a la carpeta de la app y sale como un pack más. */
    private fun elegirPgn() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(i, CODIGO_ABRIR)
    }

    @Deprecated("API antigua a propósito: sin AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || requestCode != CODIGO_ABRIR) return
        val uri: Uri = data?.data ?: return
        try {
            val carpeta = File(filesDir, "aprende").apply { mkdirs() }
            val nombre = (data.data?.lastPathSegment ?: "propio.pgn")
                .substringAfterLast('/').substringAfterLast(':')
                .let { if (it.endsWith(".pgn", true)) it else "$it.pgn" }
            val destino = File(carpeta, nombre)
            contentResolver.openInputStream(uri)?.use { entrada ->
                destino.outputStream().use { salida -> entrada.copyTo(salida) }
            }
            if (Aprende.leer(destino.readText()).isEmpty()) {
                destino.delete()
                Toast.makeText(this, "Ese archivo no tiene capítulos que leer", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Añadido: $nombre", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo añadir: ${e.message}", Toast.LENGTH_LONG).show()
        }
        pintar()
    }

    private fun añadirPack(indice: Int, pack: Aprende.Pack) {
        val cabecera = LinearLayout(this)
        cabecera.orientation = LinearLayout.HORIZONTAL
        cabecera.gravity = Gravity.CENTER_VERTICAL
        cabecera.setPadding(dp(10), dp(12), dp(10), dp(12))
        cabecera.setBackgroundColor(getColor(R.color.superficie))

        val textos = LinearLayout(this)
        textos.orientation = LinearLayout.VERTICAL
        textos.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

        textos.addView(TextView(this).apply {
            text = pack.nombre
            setTextColor(getColor(R.color.texto))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        })
        textos.addView(TextView(this).apply {
            text = "${pack.archivo} · ${pack.capitulos.size} capítulos"
            setTextColor(getColor(R.color.texto_suave))
            textSize = 11f
        })
        cabecera.addView(textos)

        val cuerpo = LinearLayout(this)
        cuerpo.orientation = LinearLayout.VERTICAL
        cuerpo.visibility = View.GONE

        pack.capitulos.forEachIndexed { iC, cap ->
            cuerpo.addView(TextView(this).apply {
                text = "   ${iC + 1}. ${cap.titulo}"
                setTextColor(getColor(R.color.texto))
                textSize = 13f
                setPadding(dp(10), dp(11), dp(10), dp(11))
                setOnClickListener {
                    startActivity(
                        Intent(this@AprendeActivity, EstudioActivity::class.java)
                            .putExtra("pack", indice)
                            .putExtra("capitulo", iC)
                    )
                }
            })
            cuerpo.addView(View(this).apply {
                setBackgroundColor(getColor(R.color.borde))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
            })
        }

        val cuenta = TextView(this)
        cuenta.text = "▾"
        cuenta.setTextColor(getColor(R.color.acento))
        cuenta.textSize = 13f
        cabecera.addView(cuenta)

        cabecera.setOnClickListener {
            val abrir = cuerpo.visibility != View.VISIBLE
            cuerpo.visibility = if (abrir) View.VISIBLE else View.GONE
            cuenta.text = if (abrir) "▴" else "▾"
        }

        // mantener pulsado: quitar el pack (solo los que se han añadido)
        cabecera.setOnLongClickListener {
            if (!pack.importado) {
                Toast.makeText(
                    this, "Este pack viene con la app y no se puede quitar", Toast.LENGTH_SHORT
                ).show()
                return@setOnLongClickListener true
            }
            AlertDialog.Builder(this)
                .setTitle("Quitar el pack")
                .setMessage("¿Seguro que quieres quitar «${pack.nombre}»?")
                .setPositiveButton("Quitar") { _, _ ->
                    File(File(filesDir, "aprende"), pack.archivo).delete()
                    pintar()
                }
                .setNegativeButton("Cancelar", null)
                .show()
            true
        }

        contenedor.addView(cabecera)
        contenedor.addView(cuerpo)
        contenedor.addView(View(this).apply {
            setBackgroundColor(getColor(R.color.borde))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
        })
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val CODIGO_ABRIR = 2101
    }
}
