package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * «Registra tus partidas»: importar un PGN o escribir la partida en el tablero.
 * Lo registrado se abre en el tablero, donde ya está el botón Analizar (igual que con Maia).
 */
class RegistroActivity : Activity() {

    private lateinit var store: GameStore
    private lateinit var lista: ListView
    private lateinit var vacio: TextView
    private var partidas: List<File> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro)
        store = GameStore(this)
        lista = findViewById(R.id.lista)
        vacio = findViewById(R.id.vacio)

        findViewById<Button>(R.id.btnImportar).setOnClickListener { elegirPgn() }
        findViewById<Button>(R.id.btnEscribir).setOnClickListener { escribirPartida() }

        lista.setOnItemClickListener { _, _, pos, _ -> abrir(partidas[pos]) }
        lista.setOnItemLongClickListener { _, _, pos, _ ->
            confirmarBorrado(partidas[pos]); true
        }
    }

    override fun onResume() {
        super.onResume()
        refrescar()
    }

    private fun refrescar() {
        partidas = store.lista()
        val filas = partidas.map { f ->
            "${store.titulo(f)}\n${store.resultado(f)} · " +
                DateFormat.format("dd/MM/yyyy HH:mm", f.lastModified())
        }
        lista.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, filas)
        lista.visibility = if (filas.isEmpty()) View.GONE else View.VISIBLE
        vacio.visibility = if (filas.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Escribir una partida nueva jugada en un tablero físico. */
    private fun escribirPartida() {
        val blancas = android.widget.EditText(this).apply { hint = getString(R.string.blancas) }
        val negras = android.widget.EditText(this).apply { hint = getString(R.string.negras) }
        val evento = android.widget.EditText(this).apply {
            hint = getString(R.string.evento); setText("Entrenamiento")
        }
        val caja = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
            addView(blancas)
            addView(negras)
            addView(evento)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.escribir_tablero)
            .setView(caja)
            .setPositiveButton("Empezar") { _, _ ->
                val i = Intent(this, BoardActivity::class.java)
                i.putExtra("blancas", blancas.text.toString().ifBlank { "Blancas" })
                i.putExtra("negras", negras.text.toString().ifBlank { "Negras" })
                i.putExtra("evento", evento.text.toString().ifBlank { "Entrenamiento" })
                i.putExtra("registrar", true)
                startActivity(i)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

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
        val uri = data?.data ?: return
        try {
            val texto = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (texto.isNullOrBlank()) {
                Toast.makeText(this, "El archivo está vacío", Toast.LENGTH_LONG).show()
                return
            }
            val i = Intent(this, BoardActivity::class.java)
            i.putExtra("pgn", texto)
            i.putExtra("registrar", true)
            startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo leer: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun abrir(f: File) {
        val i = Intent(this, BoardActivity::class.java)
        i.putExtra("archivo", f.absolutePath)
        startActivity(i)
    }

    private fun confirmarBorrado(f: File) {
        AlertDialog.Builder(this)
            .setTitle("Borrar partida")
            .setMessage(store.titulo(f))
            .setPositiveButton("Borrar") { _, _ -> store.borrar(f); refrescar() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    companion object {
        private const val CODIGO_ABRIR = 1001
    }
}
