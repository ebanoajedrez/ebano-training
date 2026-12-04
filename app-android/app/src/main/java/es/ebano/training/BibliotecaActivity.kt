package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * La biblioteca grande: un árbol con todos los temas de Lichess (mates, táctica, finales…) y su
 * número de posiciones. Se elige tema y nivel, y a resolver.
 */
class BibliotecaActivity : Activity() {

    private data class Fila(val texto: String, val tema: String?, val cabecera: Boolean)

    private lateinit var lista: ListView
    private lateinit var estado: TextView
    private lateinit var btnImportar: Button
    private var filas: List<Fila> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_biblioteca)
        lista = findViewById(R.id.lista)
        estado = findViewById(R.id.estado)
        btnImportar = findViewById(R.id.btnImportar)
        btnImportar.setOnClickListener { elegirArchivo() }
        findViewById<Button>(R.id.btnIncluidos).setOnClickListener {
            startActivity(Intent(this, EjerciciosActivity::class.java))
        }

        lista.setOnItemClickListener { _, _, pos, _ ->
            val fila = filas.getOrNull(pos) ?: return@setOnItemClickListener
            if (!fila.cabecera && fila.tema != null) elegirNivel(fila.tema)
        }
    }

    override fun onResume() {
        super.onResume()
        refrescar()
    }

    private fun refrescar() {
        if (!Biblioteca.existe(this)) {
            btnImportar.visibility = View.VISIBLE
            findViewById<Button>(R.id.btnIncluidos).visibility = View.VISIBLE
            lista.visibility = View.GONE
            estado.text = getString(R.string.biblioteca_falta)
            return
        }
        btnImportar.visibility = View.GONE
        findViewById<Button>(R.id.btnIncluidos).visibility = View.GONE
        lista.visibility = View.VISIBLE
        val temas = Biblioteca.temas(this)
        val total = Biblioteca.cuantas(this)

        val agrupados = temas.groupBy { Biblioteca.grupo(it.first) }
        val orden = listOf("Mates", "Táctica", "Finales", "Aperturas", "Otros")
        val nuevas = ArrayList<Fila>()
        for (grupo in orden) {
            val lista2 = agrupados[grupo] ?: continue
            nuevas.add(Fila("$grupo (${lista2.size})", null, true))
            for ((tema, cuantos) in lista2) {
                nuevas.add(Fila("   ${Biblioteca.nombre(tema)} · $cuantos", tema, false))
            }
        }
        filas = nuevas
        lista.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, nuevas.map { it.texto }) {
            override fun getView(posicion: Int, convertida: View?, padre: android.view.ViewGroup): View {
                val vista = super.getView(posicion, convertida, padre)
                val t = vista as TextView
                val cabecera = filas.getOrNull(posicion)?.cabecera == true
                t.setTextColor(if (cabecera) android.graphics.Color.parseColor("#FFC8A24A") else android.graphics.Color.parseColor("#FFEDEDF2"))
                t.setTypeface(null, if (cabecera) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                return vista
            }
        }
        val mb = Biblioteca.ruta(this).length() / (1024.0 * 1024.0)
        estado.text = "$total posiciones · %.0f MB · base de Lichess (CC0). Elige un tema.".format(mb)
    }

    private fun elegirNivel(tema: String) {
        val opciones = arrayOf("Todas las dificultades", "Fácil (menos de 1200)", "Medio (1200-1900)", "Difícil (más de 1900)")
        val valores = arrayOf("todas", "facil", "medio", "dificil")
        AlertDialog.Builder(this)
            .setTitle(Biblioteca.nombre(tema))
            .setItems(opciones) { _, i ->
                startActivity(
                    Intent(this, PracticaActivity::class.java)
                        .putExtra("dbTema", tema)
                        .putExtra("dbDif", valores[i])
                )
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun elegirArchivo() {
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
            val temporal = java.io.File(cacheDir, "biblioteca.entrada")
            contentResolver.openInputStream(uri)?.use { entrada ->
                temporal.outputStream().use { salida -> entrada.copyTo(salida) }
            }
            if (Biblioteca.instalar(this, temporal)) {
                Toast.makeText(this, "Biblioteca instalada", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Ese archivo no parece la biblioteca", Toast.LENGTH_LONG).show()
            }
            temporal.delete()
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo copiar: ${e.message}", Toast.LENGTH_LONG).show()
        }
        refrescar()
    }

    companion object {
        private const val CODIGO_ABRIR = 2001
    }
}
