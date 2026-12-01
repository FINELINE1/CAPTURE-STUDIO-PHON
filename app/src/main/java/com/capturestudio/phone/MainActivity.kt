package com.capturestudio.phone

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var address: EditText
    private lateinit var audioGroup: RadioGroup
    private lateinit var dnd: MaterialSwitch
    private lateinit var go: Button
    private lateinit var status: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("cs", Context.MODE_PRIVATE) }

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPermissions()) requestCapture() else say("Please allow the microphone, or choose 'Game / app sound only'.")
    }

    private val capture = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val svc = StreamService.INSTANCE
        val data = r.data
        if (r.resultCode != RESULT_OK || data == null || svc == null) {
            say("Screen sharing was cancelled.")
            running(false)
            return@registerForActivityResult
        }
        try {
            svc.onState = { msg -> ui.post { say(msg) } }
            svc.begin(r.resultCode, data, audioChoice(), address.text.toString().trim())
            if (dnd.isChecked) silencePhone(true)
            running(true)
        } catch (e: Exception) {
            say("Could not start: ${e.message}")
            running(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        address = findViewById(R.id.address)
        audioGroup = findViewById(R.id.audioGroup)
        dnd = findViewById(R.id.dndSwitch)
        go = findViewById(R.id.goButton)
        status = findViewById(R.id.status)
        address.setText(prefs.getString("addr", ""))
        go.setOnClickListener { if (StreamService.INSTANCE?.isStreaming() == true) stopAll() else startAll() }
    }

    private fun audioChoice() = when (audioGroup.checkedRadioButtonId) {
        R.id.audioInternal -> AudioChoice.INTERNAL
        R.id.audioMic -> AudioChoice.MIC
        else -> AudioChoice.MIX
    }

    private fun hasPermissions(): Boolean {
        val mic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val note = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return mic && note
    }

    private fun startAll() {
        val url = address.text.toString().trim()
        if (!(url.startsWith("srt://") || url.startsWith("rtmp://"))) {
            say("Type the address from CaptureStudio first (it starts with srt:// or rtmp://).")
            return
        }
        prefs.edit().putString("addr", url).apply()
        if (dnd.isChecked && !notificationManager().isNotificationPolicyAccessGranted) {
            say("Allow “Do Not Disturb access” for CaptureStudio Phone, then come back and press Start again.")
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        if (!hasPermissions()) {
            permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
            return
        }
        requestCapture()
    }

    private fun requestCapture() {
        startService(Intent(this, StreamService::class.java))
        var tries = 0
        val wait = object : Runnable {
            override fun run() {
                val svc = StreamService.INSTANCE
                when {
                    svc != null && svc.isPrepared() -> capture.launch(svc.captureIntent())
                    tries++ < 20 -> ui.postDelayed(this, 150)
                    else -> say("The encoder could not start on this phone.")
                }
            }
        }
        ui.post(wait)
    }

    private fun stopAll() {
        StreamService.INSTANCE?.end()
        silencePhone(false)
        running(false)
        say("Stopped.")
    }

    private fun running(on: Boolean) {
        go.text = if (on) "■  STOP" else "▶  START SHARING"
        go.backgroundTintList = android.content.res.ColorStateList.valueOf(if (on) 0xFFEF4444.toInt() else 0xFF22C55E.toInt())
    }

    private fun say(t: String) { status.text = t }

    private fun notificationManager() = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

    /**
     * Do Not Disturb that still lets media (the game's sound) through, but silences calls,
     * messages and notifications. Your old settings are put back when you stop.
     */
    private fun silencePhone(on: Boolean) {
        val nm = notificationManager()
        if (!nm.isNotificationPolicyAccessGranted) return
        if (on) {
            prefs.edit().putInt("oldFilter", nm.currentInterruptionFilter).apply()
            nm.notificationPolicy = NotificationManager.Policy(
                NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA or NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS, 0, 0)
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        } else {
            val old = prefs.getInt("oldFilter", NotificationManager.INTERRUPTION_FILTER_ALL)
            nm.setInterruptionFilter(if (old == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) NotificationManager.INTERRUPTION_FILTER_ALL else old)
        }
    }
}
