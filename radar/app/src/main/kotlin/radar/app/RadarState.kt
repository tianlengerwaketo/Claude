package radar.app

import radar.Upcoming

/** Estado compartido entre el servicio, el teléfono y el auto. */
object RadarState {
    var running = false
        private set
    var hasFix = false
        private set
    var speedKmh = 0
        private set
    var upcoming: Upcoming? = null
        private set
    private val listeners = mutableSetOf<() -> Unit>()

    fun listen(l: () -> Unit) { listeners.add(l); l() }
    fun unlisten(l: () -> Unit) { listeners.remove(l) }

    fun update(running: Boolean, speedKmh: Int? = null, upcoming: Upcoming? = null) {
        this.running = running
        hasFix = running && speedKmh != null
        this.speedKmh = speedKmh ?: 0
        this.upcoming = upcoming
        listeners.toList().forEach { it() }
    }

    fun title(): String = when {
        !running -> "Detenido"
        !hasFix -> "Buscando GPS…"
        upcoming == null -> "Sin radares cargados adelante"
        else -> "Radar a ${distance()}"
    }

    fun distance(): String {
        val m = upcoming?.meters ?: return "—"
        return if (m >= 1000) "%.1f km".format(m / 1000) else "${radar.AlertEngine.roundMeters(m)} m"
    }

    fun time(): String {
        val s = upcoming?.seconds ?: return "—"
        return if (s >= 60) "${s / 60} min ${s % 60} s" else "$s s"
    }

    fun place(): String = upcoming?.radar?.let { r ->
        if (r.urban) "${r.route} · ${r.place}" else "${r.route} km ${r.km} · ${r.place}"
    } ?: "—"
}
