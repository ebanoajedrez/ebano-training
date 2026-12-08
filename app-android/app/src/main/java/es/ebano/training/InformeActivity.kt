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

        findViewById<Button>(R.id.btnGuardarInforme).setOnClickListener { guardar() }
        findViewById<Button>(R.id.btnCompartirInforme).setOnClickListener { compartir() }
        findViewById<Button>(R.id.btnCompartirPgn).setOnClickListener { compartirPgn() }
    }

    private fun guardar() {
        val nombre = intent.getStringExtra("nombre") ?: "informe"
        val f = File(getExternalFilesDir(null) ?: filesDir, nombre.replace(' ', '_') + ".md")
        f.writeText(informe)
        Toast.makeText(this, "Guardado en ${f.absolutePath}", Toast.LENGTH_LONG).show()
    }

    /** El PGN con las marcas y los comentarios, para abrirlo en Lichess o en cualquier programa. */
    private fun compartirPgn() {
        val pgn = intent.getStringExtra("pgn").orEmpty()
        if (pgn.isBlank()) {
            Toast.makeText(this, "Primero analiza la partida", Toast.LENGTH_SHORT).show()
            return
        }
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "application/x-chess-pgn"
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
