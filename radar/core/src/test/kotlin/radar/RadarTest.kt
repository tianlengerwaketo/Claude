package radar

import java.io.File
import kotlin.test.*

class RadarTest {
    // Ruta recta hacia el norte: km crece con la latitud.
    private val csv = """
        serie;provincia;municipio;sentido;ruta;km;latitud;longitud
        1;P;A;Ascendente;RN 1;10;-34.000;-60.0
        2;P;A;Descendente;RN 1;12.2;-33.980;-60.0
    """.trimIndent()
    private val radars = RadarData.parse(csv)
    private fun northbound(lat: Double, speed: Double = 27.78) = Fix(lat, -60.0, 0.0, speed)

    @Test fun distanceAndTimeAhead() {
        val up = assertNotNull(AlertEngine(radars).next(northbound(-34.009)))
        assertEquals(10.0, up.radar.km)
        assertEquals(1000.0, up.meters, 5.0)
        assertEquals(36, up.seconds)
    }

    @Test fun ignoresPassedAndOppositeDirection() {
        // Ya pasó el km 10 y el de km 12,2 es de la mano contraria.
        assertNull(AlertEngine(radars).next(northbound(-33.995)))
        val south = AlertEngine(radars).next(Fix(-33.971, -60.0, 180.0, 27.78))
        assertEquals(12.2, south?.radar?.km)
    }

    @Test fun announcesEachThresholdOnce() {
        val engine = AlertEngine(radars)
        val first = engine.next(northbound(-34.009))!!
        assertEquals("Radar a 1000 metros, en 36 segundos", engine.announcement(first.copy(meters = 999.0, seconds = 36)))
        assertNull(engine.announcement(first.copy(meters = 900.0)))
        assertNotNull(engine.announcement(first.copy(meters = 480.0)))
    }

    @Test fun stoppedKeepsHeadingAndHidesTime() {
        val engine = AlertEngine(radars)
        assertNull(engine.next(northbound(-34.009, speed = 0.0)))
        engine.next(northbound(-34.009))
        assertNull(assertNotNull(engine.next(Fix(-34.005, -60.0, 180.0, 0.0))).seconds)
    }

    @Test fun cityCameraIgnoresParallelStreet() {
        val city = RadarData.parse("h\n1;CABA;CABA;;AV. X 100;;-34.600;-58.40")
        fun at(lon: Double) = AlertEngine(city).next(Fix(-34.603, lon, 0.0, 11.0))
        assertNotNull(at(-58.40))
        assertNull(at(-58.4012)) // unos 110 m al costado
    }

    @Test fun cityDataLoads() {
        val city = RadarData.parse(File("../app/src/main/assets/radares_caba.csv").readText())
        assertTrue(city.size > 100 && city.all { it.urban }, "cámaras: ${city.size}")
    }

    @Test fun uruguayDataLoads() {
        val uy = RadarData.parse(File("../app/src/main/assets/radares_uy.csv").readText())
        assertTrue(uy.size > 125, "puntos: ${uy.size}")
        assertTrue(uy.any { it.route == "Ruta 1" && it.km == 174.21 }, "falta Colonia")
        assertTrue(uy.all { !it.urban && it.lat in -35.1..-30.0 && it.lon in -58.5..-53.0 })
    }

    @Test fun officialDataLoads() {
        val all = RadarData.parse(File("../app/src/main/assets/radares_ar.csv").readText())
        assertTrue(all.size > 200, "puntos: ${all.size}")
        assertTrue(all.all { it.lat in -56.0..-21.0 && it.lon in -74.0..-53.0 })
        println("puntos=${all.size} conSentidoEstimado=${all.count { it.trafficBearing != null }}")
    }
}
