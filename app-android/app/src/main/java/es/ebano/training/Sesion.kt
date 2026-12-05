package es.ebano.training

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * Cuenta el tiempo que se pasa con la app abierta y, al llegar a la hora, avisa para parar.
 * Se registra una sola vez desde la pantalla de inicio.
 */
object Sesion : Application.ActivityLifecycleCallbacks {

    private var registrado = false
    private var abiertas = 0
    private var segundos = 0
    private var actual: Activity? = null
    private var avisado = false

    private val handler = Handler(Looper.getMainLooper())
    private val tic = object : Runnable {
        override fun run() {
            if (abiertas > 0) {
                segundos += 20
                val contexto = actual?.applicationContext
                if (contexto != null) {
                    if (segundos >= 60) {
                        segundos = 0
                        Progreso.sumarMinuto(contexto)
                        comprobarLimite(contexto)
                    }
                }
            }
            handler.postDelayed(this, 20_000)
        }
    }

    fun registrar(app: Application) {
        if (registrado) return
        registrado = true
        app.registerActivityLifecycleCallbacks(this)
        Progreso.empezarDia(app)
        handler.postDelayed(tic, 20_000)
    }

    /** Se llama al volver de la pantalla de descanso: se da otra oportunidad. */
    fun reiniciarAviso() {
        avisado = false
    }

    private fun comprobarLimite(contexto: android.content.Context) {
        if (avisado || Progreso.puedeSeguir(contexto)) return
        val actividad = actual ?: return
        avisado = true
        actividad.startActivity(Intent(actividad, LimiteActivity::class.java))
    }

    override fun onActivityResumed(activity: Activity) {
        abiertas++
        actual = activity
        Progreso.empezarDia(activity)
        if (Progreso.puedeSeguir(activity)) avisado = false
    }

    override fun onActivityPaused(activity: Activity) {
        abiertas = (abiertas - 1).coerceAtLeast(0)
        if (abiertas == 0 && ultimaActividad() === activity) actual = null
    }

    private fun ultimaActividad(): Activity? = actual

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {
        if (actual === activity) actual = null
    }
}
