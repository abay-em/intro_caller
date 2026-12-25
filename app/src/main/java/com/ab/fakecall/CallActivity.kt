package com.ab.fakecall

import android.app.Activity
import android.app.NotificationManager
import android.content.*
import android.graphics.ImageDecoder
import android.text.format.DateUtils
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.*
import android.os.*
import android.util.TypedValue
import android.view.*
import android.widget.*

class CallActivity : Activity() {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private var u = 1f // one pixel of the 1158 px wide reference screenshot

    private fun px(v: Int) = (v * u).toInt()

    private fun pill(color: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = 1000f
    }

    private fun label(value: String?, size: Int, color: String = "#C4C7C9") = TextView(this).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u)
        setTextColor(Color.parseColor(color))
        typeface = resources.getFont(R.font.google_sans)
        gravity = Gravity.CENTER
        includeFontPadding = false
    }

    private fun FrameLayout.put(v: View, w: Int, h: Int, gravity: Int, top: Int = 0, bottom: Int = 0) {
        addView(v, FrameLayout.LayoutParams(w, h, gravity or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = px(top); bottomMargin = px(bottom)
        })
    }

    private fun TextView.icon(res: Int, size: Int, gap: Int) {
        val d = context.getDrawable(res)!!
        d.setBounds(0, 0, px(size), px(size))
        setCompoundDrawablesRelative(d, null, null, null)
        compoundDrawablePadding = px(gap)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        u = resources.displayMetrics.widthPixels / 1158f
        val cfg = getSharedPreferences("cfg", MODE_PRIVATE)
        val wrap = -2
        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#1E2025")) }

        val status = label("Wi-Fi call from", 54).apply { icon(R.drawable.ic_wifi, 64, 30) }
        root.put(status, wrap, wrap, Gravity.TOP, top = 226)
        val name = label(cfg.getString("name", "Mom"), 124, "#E3E4E8").apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        root.put(name, -1, wrap, Gravity.TOP, top = 330)
        root.put(label(cfg.getString("number", "Mobile"), 54), wrap, wrap, Gravity.TOP, top = 508)

        val message = label("Message", 46, "#D6E3FF").apply { icon(R.drawable.ic_msg, 44, 28); setPadding(px(40), 0, px(34), 0); maxLines = 1; background = pill(Color.parseColor("#37393F")) }
        root.put(message, px(350), px(150), Gravity.BOTTOM, bottom = 783)

        val slider = FrameLayout(this).apply { background = pill(Color.parseColor("#34353A")) }
        fun side(value: String, g: Int) = slider.addView(label(value, 46, "#FFFFFF"),
            FrameLayout.LayoutParams(px(310), -1, g))
        side("Decline", Gravity.START)
        side("Answer", Gravity.END)
        val handle = ImageView(this).apply {
            setImageResource(R.drawable.ic_call)
            setPadding(px(90), px(57), px(90), px(57))
            background = pill(Color.WHITE)
        }
        slider.addView(handle, FrameLayout.LayoutParams(px(260), px(195), Gravity.CENTER))
        root.put(slider, px(933), px(260), Gravity.BOTTOM, bottom = 413)

        val photo = java.io.File(filesDir, "photo")
        fun avatar(): View {
            val round = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.parseColor("#8B1A16"))
            }
            val view: View = if (photo.exists()) ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                runCatching {
                    setImageDrawable(ImageDecoder.decodeDrawable(ImageDecoder.createSource(photo)) { d, info, _ ->
                        d.setTargetSampleSize(maxOf(1, info.size.width / 900))
                    })
                }
            } else label(cfg.getString("name", "Mom")!!.trim().take(1).uppercase(), 290, "#FFF8F8")
            view.background = round
            view.clipToOutline = true
            return view
        }
        val picture = avatar()
        picture.visibility = if (photo.exists()) View.VISIBLE else View.GONE
        root.put(picture, px(434), px(434), Gravity.TOP, top = 754)

        // accepted call controls
        val panel = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#292A2F"))
                val r = 80 * u
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            visibility = View.GONE
        }
        fun place(v: View, x: Int, y: Int, w: Int, h: Int) = panel.addView(v,
            FrameLayout.LayoutParams(px(w), px(h)).apply { leftMargin = px(x); topMargin = px(y) })
        listOf(
            "Keypad" to R.drawable.ic_dialpad, "Mute" to R.drawable.ic_mic,
            "Speaker" to R.drawable.ic_speaker, "More" to R.drawable.ic_more
        ).forEachIndexed { i, (title, icon) ->
            val x = 66 + i * 262
            val key = ImageView(this).apply {
                setImageResource(icon)
                setPadding(px(72), px(48), px(72), px(48))
                background = pill(Color.parseColor("#131418"))
                if (title == "Mute" || title == "Speaker") setOnClickListener {
                    isSelected = !isSelected
                    background = pill(Color.parseColor(if (isSelected) "#C4C7CF" else "#131418"))
                    setColorFilter(if (isSelected) Color.parseColor("#131418") else Color.parseColor("#E3E4E8"))
                }
            }
            place(key, x, 44, 240, 191)
            place(label(title, 46), x, 244, 240, 60)
        }
        val end = ImageView(this).apply {
            setImageResource(R.drawable.ic_end)
            setPadding(px(215), px(55), px(215), px(55))
            background = pill(Color.parseColor("#EE675C"))
            setOnClickListener { finish() }
        }
        place(end, 328, 368, 502, 196)
        root.put(panel, -1, px(694), Gravity.BOTTOM)

        fun answer() {
            stopRinging()
            ringing = false
            handler.removeCallbacksAndMessages(null)
            slider.visibility = View.GONE
            message.visibility = View.GONE
            panel.visibility = View.VISIBLE
            picture.visibility = View.VISIBLE
            status.setCompoundDrawablesRelative(null, null, null, null)
            status.letterSpacing = 0.08f
            val start = SystemClock.elapsedRealtime()
            handler.post(object : Runnable {
                override fun run() {
                    status.text = DateUtils.formatElapsedTime((SystemClock.elapsedRealtime() - start) / 1000)
                    handler.postDelayed(this, 1000)
                }
            })
        }

        var downX = 0f
        val limit = px(320).toFloat()
        handle.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> downX = e.rawX
                MotionEvent.ACTION_MOVE -> v.translationX = (e.rawX - downX).coerceIn(-limit, limit)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val x = v.translationX
                    v.translationX = 0f
                    if (e.actionMasked == MotionEvent.ACTION_UP) {
                        if (x > limit * 0.7f) answer() else if (x < -limit * 0.7f) finish()
                    }
                }
            }
            true
        }
        window.isNavigationBarContrastEnforced = false
        setContentView(root)
        ringing = true
        registerReceiver(powerButton, IntentFilter(Intent.ACTION_SCREEN_OFF))

        ringtone = RingtoneManager.getRingtone(this, ringtoneUri())?.apply {
            isLooping = true; play()
        }
        if (getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_SILENT) {
            vibrator = getSystemService(Vibrator::class.java)
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0))
        }
        handler.postDelayed({ finish() }, 30000)
    }

    // picked tone, else the phone's "Attentive", else the default
    private fun ringtoneUri(): android.net.Uri {
        getSharedPreferences("cfg", MODE_PRIVATE).getString("tone", null)
            ?.let { return android.net.Uri.parse(it) }
        runCatching {
            val manager = RingtoneManager(this)
            manager.setType(RingtoneManager.TYPE_RINGTONE)
            val c = manager.cursor
            while (c.moveToNext()) {
                if (c.getString(RingtoneManager.TITLE_COLUMN_INDEX).equals("Attentive", true))
                    return manager.getRingtoneUri(c.position)
            }
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
    }

    private fun stopRinging() {
        ringtone?.stop()
        vibrator?.cancel()
        getSystemService(NotificationManager::class.java).cancel(2)
    }

    // while ringing, volume or power aborts the call
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val volume = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (ringing && volume && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            finish()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private val powerButton = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (ringing) finish()
        }
    }

    companion object {
        var ringing = false
    }

    override fun onDestroy() {
        ringing = false
        runCatching { unregisterReceiver(powerButton) }
        stopRinging()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
