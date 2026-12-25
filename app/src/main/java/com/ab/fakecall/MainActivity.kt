package com.ab.fakecall

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 3 && resultCode == RESULT_OK) {
            val picked = data?.data ?: return
            runCatching {
                contentResolver.openInputStream(picked)?.use { input ->
                    java.io.File(filesDir, "photo").outputStream().use { input.copyTo(it) }
                }
                Toast.makeText(this, "Picture saved", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (requestCode != 2 || resultCode != RESULT_OK) return
        @Suppress("DEPRECATION")
        val uri = data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI) ?: return
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putString("tone", uri.toString()).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cfg = getSharedPreferences("cfg", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 120)
        }
        fun field(key: String, hint: String, default: String) = EditText(this).apply {
            this.hint = hint; setText(cfg.getString(key, default)); root.addView(this)
        }
        val name = field("name", "Caller name", "Mom")
        val number = field("number", "Number line, e.g. Home +91 98765 43210", "Mobile")
        val delay = field("delay", "Seconds until call", "10")
        delay.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        fun save() = cfg.edit().putString("name", name.text.toString())
            .putString("number", number.text.toString())
            .putString("delay", delay.text.toString()).apply()
        fun button(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text; setOnClickListener { action() }; root.addView(this)
        }
        fun open(screen: String) =
            startActivity(Intent(screen, Uri.parse("package:$packageName")))
        val service = Intent(this, TriggerService::class.java)

        button("1. Allow display over other apps") { open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION) }
        button("2. Allow full-screen notifications") {
            if (Build.VERSION.SDK_INT >= 34) open(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
        }
        button("3. Battery: set to Unrestricted") { open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }
        button("Choose caller picture") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 3)
        }
        button("Remove picture") { java.io.File(filesDir, "photo").delete() }
        button("Choose ringtone") {
            startActivityForResult(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false), 2)
        }
        button("4. Turn on volume trigger (Accessibility)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        button("Save and start") { save(); startForegroundService(service) }
        button("Test (same as holding volume up)") { save(); startForegroundService(Intent(service).setAction("test")) }
        button("Stop") { stopService(service) }

        setContentView(ScrollView(this).apply { addView(root) })
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }
}
