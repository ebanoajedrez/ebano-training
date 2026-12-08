package es.ebano.training

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors

/** Menú del inicio: primero jugar, después ejercicios y registrar partidas. */
class MainActivity : Activity() {

    private val io = Executors.newSingleThreadExecutor()
    private var descargando = false

    override fun onResume() {
        super.onResume()
        Sesion.registrar(application)
        Progreso.empezarDia(this)
        pintarProgreso()
        // primera vez: se baja sola todo lo que hace falta para entrenar
        val hecha = getSharedPreferences("ajustes", MODE_PRIVATE)
            .getBoolean("preparacion_hecha", false)
        if (!hecha && !Preparacion.estado(this).completa) {
            startActivity(android.content.Intent(this, PreparacionActivity::class.java))
            return
        }
        // segunda ventana de la primera vez: quién va a entrenar
        preguntarQuienEs()
    }

    /**
     * Al empezar, si no hay perfil, se abre la pantalla de configuración para que el alumno busque su
     * ficha por apellidos (o escriba su FIDE) en vez de rellenar campos a ciegas.
     */
    private fun preguntarQuienEs() {
        if (Perfil.leer(this).nombre.isNotBlank()) return
        val ajustes = getSharedPreferences("ajustes", MODE_PRIVATE)
        if (ajustes.getBoolean("perfil_preguntado", false)) return
        ajustes.edit().putBoolean("perfil_preguntado", true).apply()
        android.widget.Toast.makeText(
            this, "Antes de empezar: busca tu ficha en Configuración", android.widget.Toast.LENGTH_LONG
        ).show()
        startActivity(android.content.Intent(this, AjustesActivity::class.java))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        runCatching {
            val v = packageManager.getPackageInfo(packageName, 0).versionName
            findViewById<TextView>(R.id.pie).text = "v$v · todo en el teléfono · AGPL-3.0"
        }

        findViewById<Button>(R.id.btnJugar).setOnClickListener { jugarMaia() }
        // Ejercicios = la biblioteca de Lichess directamente
        findViewById<android.view.View>(R.id.tarjetaProgreso).setOnClickListener {
            startActivity(Intent(this, ProgresoActivity::class.java))
        }
        findViewById<Button>(R.id.btnAjustes).setOnClickListener {
            startActivity(Intent(this, AjustesActivity::class.java))
        }
        findViewById<Button>(R.id.btnEjercicios).setOnClickListener {
            startActivity(Intent(this, EjerciciosActivity::class.java))
        }
        findViewById<Button>(R.id.btnAprende).setOnClickListener {
            startActivity(Intent(this, AprendeActivity::class.java))
        }
        findViewById<Button>(R.id.btnPosiciones).setOnClickListener {
            startActivity(Intent(this, FinalesActivity::class.java))
        }
        findViewById<Button>(R.id.btnRegistrar).setOnClickListener {
            startActivity(Intent(this, RegistroActivity::class.java))
        }
    }

    /** Abre la partida contra Maia; si no hay modelo, ofrece descargarlo o importarlo. */
    private fun jugarMaia() {
        if (descargando) return
        val modelos = Modelos.disponibles(this)
        if (modelos.isEmpty()) {
            dialogoSinModelo()
            return
        }
        if (modelos.size == 1) {
            abrirJugar(modelos.first())
            return
        }
        val ordenados = modelos.sortedByDescending { it.length() }   // primero el 23M
        val etiquetas = ordenados.map { Modelos.etiqueta(it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.elegir_modelo)
            .setItems(etiquetas) { _, i -> abrirJugar(ordenados[i]) }
            .show()
    }

    private fun dialogoSinModelo() {
        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 0)
        }
        caja.addView(TextView(this).apply {
            text = getString(R.string.descargar_modelo_msg)
            setTextColor(Color.parseColor("#FF9A9AA6"))
            textSize = 13f
            setPadding(0, 8, 0, 16)
        })
        lateinit var dialogo: AlertDialog
        for (remoto in Modelos.CATALOGO) {
            caja.addView(opcion("${remoto.nombre} · ${remoto.etiqueta}") {
                dialogo.dismiss()
                descargarModelo(remoto)
            })
        }
        caja.addView(opcion(getString(R.string.importar_modelo) + " (archivo .onnx que ya tengas)") {
            dialogo.dismiss()
            elegirModelo()
        })
        dialogo = AlertDialog.Builder(this)
            .setTitle(R.string.falta_modelo)
            .setView(caja)
            .setNegativeButton("Cancelar", null)
            .create()
        dialogo.show()
    }

    /** Una fila pulsable del diálogo, como si fuera un elemento de lista. */
    private fun opcion(texto: String, accion: () -> Unit): TextView =
        TextView(this).apply {
            text = texto
            setTextColor(Color.parseColor("#FFEDEDF2"))
            textSize = 16f
            setPadding(0, 30, 0, 30)
            isClickable = true
            setOnClickListener { accion() }
        }

    /** Descarga con barra de progreso; al terminar comprueba la huella y arranca la partida. */
    private fun descargarModelo(remoto: Modelos.Remoto) {
        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 8)
        }
        val texto = TextView(this).apply {
            text = "0 %"
            setTextColor(Color.parseColor("#FFEDEDF2"))
            textSize = 13f
        }
        val barra = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        caja.addView(texto)
        caja.addView(barra)

        var cancelar = false
        descargando = true
        val dialogo = AlertDialog.Builder(this)
            .setTitle("Descargando ${remoto.nombre}")
            .setMessage("Se baja una sola vez; después todo funciona sin conexión.")
            .setView(caja)
            .setCancelable(false)
            .setNegativeButton("Cancelar") { _, _ -> cancelar = true }
            .create()
        dialogo.show()

        val destino = File(Modelos.carpeta(this), remoto.archivo)
        io.execute {
            val fichero = Descargas.descargar(
                remoto.url, destino, remoto.bytes,
                progreso = { hecho, total ->
                    val pct = if (total > 0) ((hecho * 100) / total).toInt() else 0
                    runOnUiThread {
                        barra.progress = pct
                        texto.text = "$pct % · ${hecho / (1024 * 1024)} de ${total / (1024 * 1024)} MB"
                    }
                },
                cancelado = { cancelar },
                sha256Esperado = remoto.sha256
            )
            // la comprobación de la huella la hace Descargas, en este mismo hilo de fondo
            runOnUiThread {
                descargando = false
                dialogo.dismiss()
                if (fichero == null) {
                    android.widget.Toast.makeText(
                        this, "No se pudo descargar. Comprueba la conexión.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    return@runOnUiThread
                }
                android.widget.Toast.makeText(
                    this, getString(R.string.modelo_importado), android.widget.Toast.LENGTH_SHORT
                ).show()
                abrirJugar(fichero)
            }
        }
    }

    private fun abrirJugar(archivo: File) {
        startActivity(Intent(this, JugarActivity::class.java).putExtra("modelo", archivo.absolutePath))
    }

    private fun elegirModelo() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(i, CODIGO_MODELO)
    }

    @Deprecated("API antigua a propósito: sin AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || requestCode != CODIGO_MODELO) return
        val uri = data?.data ?: return
        val archivo = Modelos.importar(this, uri)
        if (archivo == null) {
            android.widget.Toast.makeText(this, "No se pudo importar el modelo", android.widget.Toast.LENGTH_LONG).show()
        } else {
            android.widget.Toast.makeText(this, getString(R.string.modelo_importado), android.widget.Toast.LENGTH_SHORT).show()
            abrirJugar(archivo)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    companion object {
        private const val CODIGO_MODELO = 1002
    }
    /** La tarjeta de arriba: EBANELO y lo que llevas hoy. */
    private fun pintarProgreso() {
        val hoy = Progreso.hoy(this)
        findViewById<android.widget.TextView>(R.id.ebaneloPortada).text =
            "${Progreso.ebanelo(this)} EBANELO"
        val peones = buildString { repeat(3) { i -> append(if (i < hoy.peones) "♟" else "◦") } }
        findViewById<android.widget.TextView>(R.id.diaPortada).text =
            "hoy $peones" + (if (hoy.caballo) "  🐴" else "") +
                "  ·  racha ${Progreso.racha(this)}"
    }
}
