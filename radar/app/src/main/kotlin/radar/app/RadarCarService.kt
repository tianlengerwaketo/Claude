package radar.app

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class RadarCarService : CarAppService() {
    // TODO antes de publicar: limitar a los hosts oficiales de Android Auto.
    override fun createHostValidator() = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession() = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = RadarScreen(carContext)
    }
}

class RadarScreen(context: CarContext) : Screen(context), DefaultLifecycleObserver {
    private val refresh: () -> Unit = { invalidate() }

    init { lifecycle.addObserver(this) }

    override fun onStart(owner: LifecycleOwner) = RadarState.listen(refresh)
    override fun onStop(owner: LifecycleOwner) = RadarState.unlisten(refresh)

    override fun onGetTemplate(): Template {
        // Los títulos de fila no cambian para que el auto lo trate como actualización.
        val status = if (RadarState.running) RadarState.title() else "Tocá Iniciar en el teléfono"
        val pane = Pane.Builder()
            .addRow(row("Distancia", if (RadarState.upcoming != null) RadarState.distance() else status))
            .addRow(row("Tiempo de llegada", RadarState.time()))
            .addRow(row("Ubicación", RadarState.place()))
            .addRow(row("Velocidad", if (RadarState.hasFix) "${RadarState.speedKmh} km/h" else "—"))
            .build()
        return PaneTemplate.Builder(pane)
            .setTitle("Aviso de Radares")
            .setHeaderAction(Action.APP_ICON)
            .build()
    }

    private fun row(title: String, text: String) = Row.Builder().setTitle(title).addText(text).build()
}
