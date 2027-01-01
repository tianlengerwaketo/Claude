package radar.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var title: TextView
    private lateinit var detail: TextView
    private lateinit var button: Button

    private val render: () -> Unit = {
        title.text = RadarState.title()
        detail.text = if (RadarState.upcoming != null) {
            "Llegás en ${RadarState.time()}\n${RadarState.speedKmh} km/h\n${RadarState.place()}"
        } else if (RadarState.hasFix) {
            "${RadarState.speedKmh} km/h"
        } else ""
        button.text = if (RadarState.running) "Detener" else "Iniciar"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        title = TextView(this).apply { textSize = 40f; gravity = Gravity.CENTER }
        detail = TextView(this).apply { textSize = 24f; gravity = Gravity.CENTER; setPadding(0, 32, 0, 48) }
        button = Button(this).apply { setOnClickListener { toggle() } }
        val note = TextView(this).apply {
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 48, 0, 0)
            text = "Radares fijos de rutas nacionales de Argentina (ANSV), la Ciudad de Buenos Aires (BA Data) y Uruguay (MTOP). " +
                "La lista puede estar incompleta o tener errores: respetá siempre la velocidad máxima."
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            listOf(title, detail, button, note).forEach { addView(it) }
        })
    }

    override fun onStart() { super.onStart(); RadarState.listen(render) }
    override fun onStop() { RadarState.unlisten(render); super.onStop() }

    private fun toggle() {
        val service = Intent(this, LocationService::class.java)
        if (RadarState.running) {
            stopService(service)
        } else if (hasLocation()) {
            startForegroundService(service)
        } else {
            val wanted = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
            )
            if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS)
            requestPermissions(wanted.toTypedArray(), 1)
        }
    }

    private fun hasLocation() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        if (hasLocation()) toggle()
    }
}
