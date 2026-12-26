package com.esa.wiridauto

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import java.util.Calendar

class WiridReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val hour = intent.getIntExtra("hour", 5)
        val minute = intent.getIntExtra("minute", 0)
        val slot = intent.getStringExtra("slot") ?: "morning"

        val prefs = context.getSharedPreferences("wirid_prefs", Context.MODE_PRIVATE)
        val uriString = if (slot == "evening") {
            prefs.getString("audio_evening", null)
        } else {
            prefs.getString("audio_morning", null)
        }

        val serviceIntent = Intent(context, WiridAudioService::class.java).apply {
            putExtra(WiridAudioService.EXTRA_AUDIO_URI, uriString)
        }
        ContextCompat.startForegroundService(context, serviceIntent)

        scheduleNextDay(context, hour, minute, slot)
    }

    private fun scheduleNextDay(context: Context, hour: Int, minute: Int, slot: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextIntent = Intent(context, WiridReceiver::class.java).apply {
            putExtra("hour", hour)
            putExtra("minute", minute)
            putExtra("slot", slot)
        }
        val reqCode = if (slot == "evening") 1002 else 1001
        val pendingIntent = PendingIntent.getBroadcast(
            context, reqCode, nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextCal.timeInMillis, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextCal.timeInMillis, pendingIntent)
        }
    }
}
