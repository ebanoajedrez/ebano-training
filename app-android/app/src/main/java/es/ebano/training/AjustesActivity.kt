package es.ebano.training

import android.app.Activity
import android.content.Intent
import android.app.AlertDialog
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors

/**
 * Ajustes: quién juega (nombre, FIDE ID y sus Elo), sonidos y la descarga inicial de todo
 * —modelos de Maia, red de análisis y biblioteca de ejercicios— para poder entrenar sin conexión.
 */
class AjustesActivity : Activity() {

    companion object {
        /** El paquete de ejercicios del club, en Drive. */
        const val BIBLIOTECA_URL = Preparacion.BIBLIOTECA_URL
    }

    private lateinit var nombre: EditText
    private lateinit var fide: EditText
    private lateinit var clasico: EditText
    private lateinit var rapido: EditText
    private lateinit var blitz: EditText
    private lateinit var estadoFide: TextView
    private lateinit var estadoDescargas: TextView
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes)

        nombre = findViewById(R.id.nombre)
        fide = findViewById(R.id.fide)
        clasico = findViewById(R.id.eloClasico)
        rapido = findViewById(R.id.eloRapido)
        blitz = findViewById(R.id.eloBlitz)
        estadoFide = findViewById(R.id.estadoFide)
        estadoDescargas = findViewById(R.id.estadoDescargas)
        findViewById<Button>(R.id.btnExportar).setOnClickListener { exportar() }
        findViewById<Button>(R.id.btnImportar).setOnClickListener { importar() }
        findViewById<CheckBox>(R.id.clubAuto).isChecked =
            getSharedPreferences("ajustes", MODE_PRIVATE).getBoolean("club_auto", true)
        findViewById<CheckBox>(R.id.sonidos).isChecked =
            getSharedPreferences("ajustes", MODE_PRIVATE).getBoolean("sonidos", true)

        val p = Perfil.leer(this)
        nombre.setText(p.nombre)
        fide.setText(p.fide)
        clasico.setText(if (p.clasico > 0) p.clasico.toString() else "")
        rapido.setText(if (p.rapido > 0) p.rapido.toString() else "")
        blitz.setText(if (p.blitz > 0) p.blitz.toString() else "")

        findViewById<Button>(R.id.btnBuscarFide).setOnClickListener { buscarFide() }
        findViewById<Button>(R.id.btnBuscarNombre).setOnClickListener { buscarPorNombre() }
        findViewById<Button>(R.id.btnGuardar).setOnClickListener { guardar() }
        findViewById<Button>(R.id.btnDescargarTodo).setOnClickListener { descargarTodo() }
        mirarQueFalta()
    }

    private fun buscarFide() {
        val id = fide.text.toString().trim()
        if (id.isEmpty()) {
            Toast.makeText(this, "Escribe antes el FIDE ID", Toast.LENGTH_SHORT).show()
            return
        }
        estadoFide.text = "Buscando $id en la lista de la FIDE…"
        io.execute {
            val ficha = Fide.buscar(id)
            runOnUiThread {
                if (ficha == null) {
                    estadoFide.text = "No se pudo consultar (sin conexión o el ID no existe). " +
                        "Escribe los datos a mano."
                    return@runOnUiThread
                }
                if (ficha.nombre.isNotBlank()) nombre.setText(ficha.nombre)
                if (ficha.clasico > 0) clasico.setText(ficha.clasico.toString())
                if (ficha.rapido > 0) rapido.setText(ficha.rapido.toString())
                if (ficha.blitz > 0) blitz.setText(ficha.blitz.toString())
                estadoFide.text = "${ficha.nombre} · clásico ${ficha.clasico} · " +
                    "rápido ${ficha.rapido} · blitz ${ficha.blitz}"
            }
        }
    }

    /** Busca en la lista de la FIDE por apellidos y nombre y deja elegir el jugador. */
    private fun buscarPorNombre() {
        // busca con lo que haya escrito en el campo del nombre
        val texto = nombre.text.toString().trim()
        if (texto.length < 3) {
            Toast.makeText(this, "Escribe al menos los apellidos", Toast.LENGTH_SHORT).show()
            return
        }
        estadoFide.text = "Buscando «$texto» en la FIDE…"
        io.execute {
            val lista = Fide.buscarPorNombre(texto)
            runOnUiThread {
                if (lista.isEmpty()) {
                    estadoFide.text = "No se encontró nadie. Prueba con los apellidos solos " +
                        "(sin tildes) o con el FIDE ID."
                    return@runOnUiThread
                }
                estadoFide.text = "${lista.size} posibles. Elige el tuyo."
                AlertDialog.Builder(this)
                    .setTitle("¿Quién eres?")
                    .setItems(lista.map { it.etiqueta }.toTypedArray()) { _, i ->
                        val c = lista[i]
                        fide.setText(c.id)
                        nombre.setText(c.nombre)
                        if (c.clasico > 0) clasico.setText(c.clasico.toString())
                        if (c.rapido > 0) rapido.setText(c.rapido.toString())
                        if (c.blitz > 0) blitz.setText(c.blitz.toString())
                        estadoFide.text = "${c.nombre} · FIDE ${c.id} · ${c.federacion} · " +
                            "clásico ${c.clasico} · rápido ${c.rapido} · blitz ${c.blitz}"
                    }
                    .setNegativeButton("Ninguno", null)
                    .show()
            }
        }
    }

    /** Copia de seguridad: el usuario elige dónde guardar el .zip. */
    private val CODIGO_CREAR = 41
    private val CODIGO_ABRIR = 42

    private fun exportar() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(Intent.EXTRA_TITLE, "ebanotraining-datos.zip")
        }
        startActivityForResult(i, CODIGO_CREAR)
    }

    private fun importar() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
        }
        startActivityForResult(i, CODIGO_ABRIR)
    }

    @Deprecated("API antigua a propósito: sin AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            if (requestCode == CODIGO_CREAR) {
                val n = contentResolver.openOutputStream(uri)?.use { Copia.exportar(this, it) } ?: 0
                Toast.makeText(this, "Copia guardada ($n archivos)", Toast.LENGTH_LONG).show()
            } else if (requestCode == CODIGO_ABRIR) {
                val n = contentResolver.openInputStream(uri)?.use { Copia.importar(this, it) } ?: 0
                Toast.makeText(
                    this, "Datos importados ($n archivos). Cierra y abre la app.", Toast.LENGTH_LONG
                ).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun guardar() {
        val datos = Perfil.Datos(
            nombre = nombre.text.toString(),
            fide = fide.text.toString(),
            clasico = clasico.text.toString().toIntOrNull() ?: 0,
            rapido = rapido.text.toString().toIntOrNull() ?: 0,
            blitz = blitz.text.toString().toIntOrNull() ?: 0
        )
        Perfil.guardar(this, datos)
        getSharedPreferences("ajustes", MODE_PRIVATE).edit()
            .putBoolean("sonidos", findViewById<CheckBox>(R.id.sonidos).isChecked)
            .putBoolean("club_auto", findViewById<CheckBox>(R.id.clubAuto).isChecked)
            .apply()

        // el EBANELO se apoya en el Elo FIDE: se ajusta al vincular la ficha
        val base = Progreso.baseDesdeFide(datos.clasico, datos.rapido, datos.blitz)
        val actual = Progreso.ebanelo(this)
        if (base != actual && datos.fide.isNotBlank()) {
            if (!Progreso.tieneActividad(this)) {
                // todavía no ha hecho nada: se pone sin preguntar
                Progreso.ponerEbanelo(this, base)
                Toast.makeText(this, "EBANELO inicial: $base", Toast.LENGTH_LONG).show()
                finish()
                return
            }
            AlertDialog.Builder(this)
                .setTitle("Tu Elo FIDE")
                .setMessage("Tu Elo FIDE es $base. ¿Quieres actualizar tu EBANELO actual a $base?")
                .setPositiveButton("Sí") { _, _ ->
                    Progreso.ponerEbanelo(this, base)
                    Toast.makeText(this, "EBANELO: $base", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .setNegativeButton("No") { _, _ -> finish() }
                .setCancelable(false)
                .show()
            return
        }
        Toast.makeText(this, "Guardado", Toast.LENGTH_SHORT).show()
        finish()
    }

    /** Qué hay ya descargado y qué falta. */
    private fun mirarQueFalta() {
        val maia = Modelos.disponibles(this).isNotEmpty()
        val red = Modelos.red(this) != null
        val biblioteca = Biblioteca.existe(this)
        estadoDescargas.text = buildString {
            append(if (maia) "✓ Maia" else "✗ Maia")
            append("   ")
            append(if (red) "✓ Análisis" else "✗ Análisis")
            append("   ")
            append(if (biblioteca) "✓ Ejercicios" else "✗ Ejercicios")
            append("\n")
            append(
                if (maia && red && biblioteca) "Ya está todo: se puede entrenar sin conexión."
                else "Descarga lo que falta ahora (unos 270 MB) y después ya no hace falta internet."
            )
        }
    }

    /** Descarga seguida de lo que falte: Maia 23M, red de Stockfish y la biblioteca del club. */
    private fun descargarTodo() {
        val faltantes = ArrayList<String>()
        if (Modelos.disponibles(this).isEmpty()) faltantes.add("Maia 23M")
        if (Modelos.red(this) == null) faltantes.add("análisis")
        if (!Biblioteca.existe(this)) faltantes.add("ejercicios")
        if (faltantes.isEmpty()) {
            Toast.makeText(this, "No falta nada por descargar", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Descargar todo")
            .setMessage("Se van a descargar: ${faltantes.joinToString(", ")}.\n\n" +
                "Son unos 270 MB en total y solo se hace una vez.")
            .setPositiveButton("Descargar") { _, _ -> lanzarDescargas() }
            .setNegativeButton("Ahora no", null)
            .show()
    }

    private fun lanzarDescargas() {
        findViewById<Button>(R.id.btnDescargarTodo).isEnabled = false
        io.execute {
            Preparacion.ejecutar(
                this,
                progreso = { texto, hecho, total ->
                    runOnUiThread { estadoDescargas.text = "$texto: " + porcentaje(hecho, total) }
                },
                fin = { fallos ->
                    runOnUiThread {
                        findViewById<Button>(R.id.btnDescargarTodo).isEnabled = true
                        mirarQueFalta()
                        if (fallos > 0) {
                            Toast.makeText(
                                this,
                                "Alguna descarga no terminó. Revisa la conexión y vuelve a intentarlo.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        }
    }

    private fun porcentaje(hecho: Long, total: Long): String =
        if (total > 0) "%.0f %% (%d de %d MB)".format(
            100.0 * hecho / total, hecho / 1048576, total / 1048576
        ) else "%d MB".format(hecho / 1048576)

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }
}
