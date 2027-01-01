package radar.app

import android.annotation.SuppressLint
import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.notification.CarNotificationManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import radar.AlertEngine
import radar.Fix
import radar.RadarData
import java.util.Locale

class LocationService : Service(), LocationListener {
    private lateinit var engine: AlertEngine
    private lateinit var tts: TextToSpeech
    private var ttsReady = false

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    // Baja el volumen de la música mientras habla.
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(audioAttributes)
        .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        engine = AlertEngine(
            listOf("radares_ar.csv", "radares_caba.csv", "radares_uy.csv").flatMap { name ->
                RadarData.parse(assets.open(name).bufferedReader().use { it.readText() })
            },
        )
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts.language = Locale("es", "AR")
                tts.setAudioAttributes(audioAttributes)
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) = release()
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) = release()
                })
                ttsReady = true
            }
        }
        val manager = CarNotificationManager.from(this)
        manager.createNotificationChannel(channel("estado", NotificationManager.IMPORTANCE_LOW, "Estado"))
        manager.createNotificationChannel(channel("alerta", NotificationManager.IMPORTANCE_HIGH, "Alertas de radar"))
    }

    private fun channel(id: String, importance: Int, name: String) =
        NotificationChannelCompat.Builder(id, importance).setName(name).build()

    private fun release() {
        getSystemService(AudioManager::class.java).abandonAudioFocusRequest(focus)
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val stop = PendingIntent.getService(
            this, 0, Intent(this, LocationService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, "estado")
            .setSmallIcon(R.drawable.ic_radar)
            .setContentTitle("Buscando radares")
            .addAction(0, "Detener", stop)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        val locations = getSystemService(LocationManager::class.java)
        locations.removeUpdates(this)
        locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
        RadarState.update(running = true)
        return START_NOT_STICKY
    }

    override fun onLocationChanged(location: Location) {
        val fix = Fix(
            location.latitude,
            location.longitude,
            if (location.hasBearing()) location.bearing.toDouble() else null,
            if (location.hasSpeed()) location.speed.toDouble() else 0.0,
        )
        engine.forgetFar(fix)
        val next = engine.next(fix)
        RadarState.update(running = true, speedKmh = (fix.speedMps * 3.6).toInt(), upcoming = next)
        next?.let { up -> engine.announcement(up)?.let { announce(it) } }
    }

    private fun announce(text: String) {
        if (ttsReady) {
            getSystemService(AudioManager::class.java).requestAudioFocus(focus)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "radar")
        }
        val builder = NotificationCompat.Builder(this, "alerta")
            .setSmallIcon(R.drawable.ic_radar)
            .setContentTitle(text)
            .setContentText(RadarState.place())
            .setTimeoutAfter(15_000)
            .extend(CarAppExtender.Builder().setImportance(NotificationManager.IMPORTANCE_HIGH).build())
        try {
            CarNotificationManager.from(this).notify(2, builder)
        } catch (_: SecurityException) {
            // Sin permiso de notificaciones: queda el aviso por voz.
        }
    }

    // Necesarios en Android 9 y anteriores.
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    override fun onDestroy() {
        getSystemService(LocationManager::class.java).removeUpdates(this)
        tts.shutdown()
        release()
        RadarState.update(running = false)
        super.onDestroy()
    }

    companion object { const val STOP = "radar.app.STOP" }
}
