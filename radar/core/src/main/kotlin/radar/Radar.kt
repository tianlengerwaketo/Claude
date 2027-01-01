package radar

import kotlin.math.*

data class Radar(
    val lat: Double,
    val lon: Double,
    val route: String,
    /** null en las cámaras urbanas, que no tienen kilómetro. */
    val km: Double?,
    val place: String,
    val direction: String,
    /** Rumbo aproximado hacia km crecientes, si se puede estimar. */
    val ascendingBearing: Double? = null,
) {
    val id get() = "$lat,$lon,$direction"
    val urban get() = km == null

    /** Rumbo del tránsito que fiscaliza; null si es ambos sentidos o no se sabe. */
    val trafficBearing: Double?
        get() {
            val asc = ascendingBearing ?: return null
            val up = direction.startsWith("Ascendente")
            val down = direction.startsWith("Descendente")
            return when {
                up && !direction.contains("Descendente") -> asc
                down -> (asc + 180) % 360
                else -> null
            }
        }
}

object Geo {
    private const val R = 6_371_000.0

    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * R * asin(sqrt(a))
    }

    fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    fun angleBetween(a: Double, b: Double): Double {
        val d = abs(a - b) % 360
        return if (d > 180) 360 - d else d
    }
}

object RadarData {
    /** Lee el CSV (separado por ';') y agrupa los equipos de un mismo punto. */
    fun parse(csv: String): List<Radar> {
        val radars = csv.lineSequence().drop(1).filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split(';')
            Radar(
                lat = f[6].toDoubleOrNull() ?: return@mapNotNull null,
                lon = f[7].toDoubleOrNull() ?: return@mapNotNull null,
                route = f[4],
                km = f[5].toDoubleOrNull(),
                place = f[2].ifBlank { f[1] },
                direction = f[3],
            )
        }.distinctBy { it.id }.toList()
        return radars.map { it.copy(ascendingBearing = ascendingBearing(it, radars)) }
    }

    // Usa el punto más cercano de la misma ruta con otro km, entre 0,5 y 20 km.
    // El km debe ser coherente con la distancia para descartar coordenadas erróneas.
    private fun ascendingBearing(r: Radar, all: List<Radar>): Double? {
        val km = r.km ?: return null
        val other = all.asSequence()
            .filter { it.route == r.route && it.km != null && it.km != km }
            .map { it to Geo.distance(r.lat, r.lon, it.lat, it.lon) }
            .filter { (o, d) -> d in 500.0..20_000.0 && abs(d - abs(o.km!! - km) * 1000) < 0.35 * d + 500 }
            .minByOrNull { it.second }?.first ?: return null
        return if (other.km!! > km) Geo.bearing(r.lat, r.lon, other.lat, other.lon)
        else Geo.bearing(other.lat, other.lon, r.lat, r.lon)
    }
}

data class Fix(val lat: Double, val lon: Double, val bearing: Double?, val speedMps: Double)

data class Upcoming(val radar: Radar, val meters: Double, val seconds: Int?)

class AlertEngine(private val radars: List<Radar>, private val rangeMeters: Double = 3000.0) {
    private var heading: Double? = null
    private val announced = mutableMapOf<String, Int>()

    /** El radar más cercano que está por delante, o null. */
    fun next(fix: Fix): Upcoming? {
        // Detenido, el rumbo del GPS no es confiable: se conserva el último.
        if (fix.bearing != null && fix.speedMps >= MIN_SPEED) heading = fix.bearing
        val h = heading ?: return null
        return radars.asSequence()
            .map { it to Geo.distance(fix.lat, fix.lon, it.lat, it.lon) }
            .filter { (r, d) ->
                val off = Geo.angleBetween(h, Geo.bearing(fix.lat, fix.lon, r.lat, r.lon))
                d <= (if (r.urban) URBAN_RANGE else rangeMeters) && off <= 45 &&
                    // En ciudad se descartan cámaras de calles paralelas.
                    (!r.urban || d * sin(Math.toRadians(off)) <= URBAN_LATERAL) &&
                    (r.trafficBearing?.let { Geo.angleBetween(h, it) <= 110 } ?: true)
            }
            .minByOrNull { it.second }
            ?.let { (r, d) ->
                Upcoming(r, d, if (fix.speedMps >= MIN_SPEED) (d / fix.speedMps).toInt() else null)
            }
    }

    /** Texto a decir cuando se cruza un umbral por primera vez; si no, null. */
    fun announcement(up: Upcoming): String? {
        val threshold = THRESHOLDS.lastOrNull { up.meters <= it } ?: return null
        val previous = announced[up.radar.id]
        if (previous != null && previous <= threshold) return null
        announced[up.radar.id] = threshold
        val time = up.seconds?.let { ", en $it segundos" } ?: ""
        return "Radar a ${roundMeters(up.meters)} metros$time"
    }

    /** Permite volver a avisar de un radar después de alejarse. */
    fun forgetFar(fix: Fix) {
        announced.keys.removeAll { id ->
            val r = radars.first { it.id == id }
            Geo.distance(fix.lat, fix.lon, r.lat, r.lon) > rangeMeters * 2
        }
    }

    companion object {
        const val MIN_SPEED = 3.0
        private const val URBAN_RANGE = 600.0
        private const val URBAN_LATERAL = 50.0
        private val THRESHOLDS = listOf(2000, 1000, 500, 200)
        fun roundMeters(m: Double): Int = if (m < 100) m.toInt() / 10 * 10 else (m / 50).roundToInt() * 50
    }
}
