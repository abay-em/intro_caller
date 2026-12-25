package com.ab.fakecall

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.*
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.*

class TriggerService : Service() {
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private var holding = false
    private var pending = false
    private val arm = Runnable { schedule() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("service", "Trigger", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "service")
            .setSmallIcon(R.drawable.ic_call)
            .setContentTitle("Fake Call is listening")
            .setContentText("Hold volume up to arm")
            .build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)

        playSilence()
        instance = this
        val volume = object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 100, 50) {
            override fun onAdjustVolume(direction: Int) = key(direction)
        }
        session = MediaSession(this, "FakeCall").apply {
            setPlaybackState(PlaybackState.Builder()
                .setState(PlaybackState.STATE_PLAYING, 0, 1f).build())
            setPlaybackToRemote(volume)
            isActive = true
        }
    }

    private var track: AudioTrack? = null

    private fun playSilence() {
        val data = ShortArray(8000)
        track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(8000)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(data.size * 2)
            .build().apply {
                write(data, 0, data.size)
                setLoopPoints(0, data.size, -1)
                play()
            }
    }

    fun key(direction: Int) {
        when {
            // volume up down: start timing the hold (repeats are ignored)
            direction > 0 -> if (!holding) {
                holding = true
                wake(3000)
                handler.postDelayed(arm, 1500)
            }
            direction < 0 -> adjust(direction)
            // released early: it was a normal volume up press
            holding -> {
                holding = false
                if (handler.hasCallbacks(arm)) {
                    handler.removeCallbacks(arm)
                    adjust(1)
                }
            }
        }
    }

    companion object {
        var instance: TriggerService? = null
    }

    private fun adjust(direction: Int) = getSystemService(AudioManager::class.java)
        .adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)

    // keeps the CPU running while the screen is off
    private fun wake(ms: Long) = getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fakecall:timer").acquire(ms)

    private fun schedule() {
        if (pending) return
        pending = true
        val seconds = getSharedPreferences("cfg", MODE_PRIVATE)
            .getString("delay", "10")?.toLongOrNull()?.coerceIn(1, 3600) ?: 10
        wake(seconds * 1000 + 5000)
        @Suppress("DEPRECATION")
        getSystemService(Vibrator::class.java).vibrate(
            VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        handler.postDelayed({ pending = false; ring() }, seconds * 1000)
    }

    private fun ring() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel("call", "Calls", NotificationManager.IMPORTANCE_HIGH)
        channel.setSound(null, null)
        nm.createNotificationChannel(channel)
        val intent = Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val name = getSharedPreferences("cfg", MODE_PRIVATE).getString("name", "Mom")
        nm.notify(2, Notification.Builder(this, "call")
            .setSmallIcon(R.drawable.ic_call)
            .setContentTitle(name)
            .setContentText("Incoming call")
            .setCategory(Notification.CATEGORY_CALL)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .build())
        // works from the background when "Display over other apps" is allowed
        runCatching { startActivity(intent) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "test") schedule()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        instance = null
        track?.release()
        session?.release()
        super.onDestroy()
    }
}
