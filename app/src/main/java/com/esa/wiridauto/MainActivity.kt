package com.esa.wiridauto

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.TimePicker
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private var activeSlotToPick = "morning"

    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            contentResolver.takePersistableUriPermission(it, flags)

            val key = if (activeSlotToPick == "evening") "audio_evening" else "audio_morning"
            getSharedPreferences("wirid_prefs", Context.MODE_PRIVATE)
                .edit()
                .putString(key, it.toString())
                .apply()

            tvStatus.text = "Status: Audio ${if (activeSlotToPick == "evening") "sore" else "pagi"} tersimpan"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        requestNotificationPermissionIfNeeded()

        val timePicker = findViewById<TimePicker>(R.id.timePicker)
        val btnPickMorning = findViewById<Button>(R.id.btnPickMorning)
        val btnPickEvening = findViewById<Button>(R.id.btnPickEvening)
        val btnSetAlarm = findViewById<Button>(R.id.btnSetAlarm)
        val btnTestPlay = findViewById<Button>(R.id.btnTestPlay)
        val btnStop = findViewById<Button>(R.id.btnStop)
        tvStatus = findViewById(R.id.tvStatus)

        btnPickMorning.setOnClickListener {
            activeSlotToPick = "morning"
            pickAudioLauncher.launch(arrayOf("audio/*"))
        }

        btnPickEvening.setOnClickListener {
            activeSlotToPick = "evening"
            pickAudioLauncher.launch(arrayOf("audio/*"))
        }

        btnSetAlarm.setOnClickListener {
            val hour = timePicker.hour
            val minute = timePicker.minute
            val slot = if (hour < 12) "morning" else "evening"
            scheduleDailyAlarm(hour, minute, slot)
        }

        btnTestPlay.setOnClickListener {
            val prefs = getSharedPreferences("wirid_prefs", Context.MODE_PRIVATE)
            val uri = prefs.getString("audio_morning", null) ?: prefs.getString("audio_evening", null)
            if (uri.isNullOrBlank()) {
                tvStatus.text = "Status: Pilih audio pagi atau sore dulu"
                return@setOnClickListener
            }
            val intent = Intent(this, WiridAudioService::class.java).apply {
                putExtra(WiridAudioService.EXTRA_AUDIO_URI, uri)
            }
            ContextCompat.startForegroundService(this, intent)
            tvStatus.text = "Status: Memutar tes audio..."
        }

        btnStop.setOnClickListener {
            stopService(Intent(this, WiridAudioService::class.java))
            tvStatus.text = "Status: Dihentikan"
        }
    }

    private fun scheduleDailyAlarm(hour: Int, minute: Int, slot: String) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            tvStatus.text = "Status: Aktifkan izin Alarms & Reminders dulu"
            return
        }

        val intent = Intent(this, WiridReceiver::class.java).apply {
            putExtra("hour", hour)
            putExtra("minute", minute)
            putExtra("slot", slot)
        }

        val reqCode = if (slot == "evening") 1002 else 1001
        val pendingIntent = PendingIntent.getBroadcast(
            this, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pendingIntent)
        tvStatus.text = String.format("Status: Aktif tiap hari %02d:%02d (%s)", hour, minute, slot)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
            }
        }
    }
}
