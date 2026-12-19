package es.ebano.training

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.io.File

/** El informe completo, con guardar y compartir. */
class InformeActivity : Activity() {

    private var pgnPendiente = ""
    private val CODIGO_PGN = 4711

    private var informe = ""
    private var cabeceras = LinkedHashMap<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_informe)

        informe = intent.getStringExtra("informe") ?: ""
        val progreso = findViewById<TextView>(R.id.progreso)
        val vista = findViewById<TextView>(R.id.informe)
        if (informe.isEmpty()) {
            progreso.text = "No hay informe"
            finish()
            return
        }
        progreso.text = getString(R.string.informe_completo)
        vista.text = Markdown.bonito(informe)
        findViewById<android.widget.ScrollView>(R.id.scrollInforme).post {
            findViewById<android.widget.ScrollView>(R.id.scrollInforme)
                .fullScroll(android.view.View.FOCUS_UP)
        }

        val grafica = findViewById<GraficaEvalView>(R.id.grafica)
        val btnRevisar = findViewById<Button>(R.id.btnRevisar)
        val ganancias = intent.getDoubleArrayExtra("ganancias")
        if (ganancias != null && ganancias.size >= 2) {
            grafica.puntos = ganancias.toList()
            grafica.medio = intent.getIntExtra("medio", 0)
            grafica.final = intent.getIntExtra("final", 0)
            grafica.visibility = android.view.View.VISIBLE
            // tocar la gráfica lleva a esa jugada del análisis
            grafica.alTocar = { ply -> volverAPly(ply) }

            val errores = intent.getIntArrayExtra("errores") ?: intArrayOf()
            val yoBlancas = intent.getBooleanExtra("yoBlancas", true)
            btnRevisar.text = if (yoBlancas) "Revisar mis errores (blancas)" else "Revisar mis errores (negras)"
            btnRevisar.visibility = android.view.View.VISIBLE
            btnRevisar.setOnClickListener {
                if (errores.isEmpty()) {
                    Toast.makeText(this, "No hay errores que revisar", Toast.LENGTH_SHORT).show()
                } else volverAPly(errores.first())
            }
        }

        findViewById<Button>(R.id.btnGuardarInforme).setOnClickListener { guardar() }
        findViewById<Button>(R.id.btnCompartirInforme).setOnClickListener { compartir() }
        findViewById<Button>(R.id.btnCompartirPgn).setOnClickListener { pgnConMarcas() }
    }

    /** Cierra el informe y deja el análisis situado en esa jugada. */
    private fun volverAPly(ply: Int) {
        setResult(RESULT_OK, Intent().putExtra("irAPly", ply))
        finish()
    }

    private fun guardar() {
        val nombre = intent.getStringExtra("nombre") ?: "informe"
        val f = File(getExternalFilesDir(null) ?: filesDir, nombre.replace(' ', '_') + ".md")
        f.writeText(informe)
        Toast.makeText(this, "Guardado en ${f.absolutePath}", Toast.LENGTH_LONG).show()
    }

    /**
     * El PGN con las marcas y los comentarios. Se puede guardar como fichero .pgn (lo que abren
     * Lichess, ChessBase y compañía) o compartirlo como texto.
     */
    private fun pgnConMarcas() {
        val pgn = intent.getStringExtra("pgn").orEmpty()
        if (pgn.isBlank()) {
            Toast.makeText(this, "Primero analiza la partida", Toast.LENGTH_SHORT).show()
            return
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("PGN con las marcas")
            .setItems(arrayOf("Guardar como .pgn", "Compartir como texto")) { _, cual ->
                if (cual == 0) guardarPgn(pgn) else compartirPgnTexto(pgn)
            }
            .show()
    }

    private fun guardarPgn(pgn: String) {
        val nombre = intent.getStringExtra("nombre").orEmpty()
            .replace(Regex("[^A-Za-z0-9._-]"), "-").ifBlank { "partida" }
        pgnPendiente = pgn
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/x-chess-pgn"
            putExtra(Intent.EXTRA_TITLE, "$nombre.pgn")
        }
        startActivityForResult(i, CODIGO_PGN)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != CODIGO_PGN || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(pgnPendiente.toByteArray()) }
            Toast.makeText(this, "PGN guardado", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo guardar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun compartirPgnTexto(pgn: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Partida analizada")
            putExtra(Intent.EXTRA_TEXT, pgn)
        }
        startActivity(Intent.createChooser(i, "Compartir PGN con…"))
    }

    private fun compartir() {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Informe de partida")
            putExtra(Intent.EXTRA_TEXT, informe)
        }
        startActivity(Intent.createChooser(i, "Compartir informe con…"))
    }
}
