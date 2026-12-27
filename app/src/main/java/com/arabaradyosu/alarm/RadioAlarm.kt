package com.arabaradyosu.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.arabaradyosu.MainActivity
import com.arabaradyosu.data.Prefs
import com.arabaradyosu.data.SettingsStore
import com.arabaradyosu.data.Station
import com.arabaradyosu.player.RadioService
import org.json.JSONObject
import java.util.Calendar

data class AlarmSettings(
    val enabled: Boolean = false,
    val hour: Int = 7,
    val minute: Int = 30,
    val station: Station? = null,
)

/** Her gün belirlenen saatte seçilen istasyonu çalan radyo alarmı. */
object RadioAlarm {
    private const val KEY_ENABLED = "alarm_enabled"
    private const val KEY_HOUR = "alarm_hour"
    private const val KEY_MINUTE = "alarm_minute"
    private const val KEY_STATION = "alarm_station"

    fun settings(context: Context): AlarmSettings {
        val p = context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        return AlarmSettings(
            enabled = p.getBoolean(KEY_ENABLED, false),
            hour = p.getInt(KEY_HOUR, 7),
            minute = p.getInt(KEY_MINUTE, 30),
            station = p.getString(KEY_STATION, null)?.let {
                runCatching { Station.fromJson(JSONObject(it)) }.getOrNull()
            },
        )
    }

    fun save(context: Context, s: AlarmSettings) {
        context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, s.enabled)
            .putInt(KEY_HOUR, s.hour)
            .putInt(KEY_MINUTE, s.minute)
            .putString(KEY_STATION, s.station?.toJson()?.toString())
            .apply()
    }

    fun nextTrigger(hour: Int, minute: Int): Long {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun schedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 7,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val s = settings(context)
        if (!s.enabled || s.station == null) {
            am.cancel(pi)
            return
        }
        val time = nextTrigger(s.hour, s.minute)
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        } else {
            val show = PendingIntent.getActivity(
                context, 8,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(time, show), pi)
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val s = RadioAlarm.settings(context)
        if (s.enabled && s.station != null) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RadioService::class.java).setAction(RadioService.ACTION_ALARM),
            )
        }
        // Ertesi gün için yeniden kur.
        RadioAlarm.schedule(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RadioAlarm.schedule(context)
        // Araç / T-Box açılınca son istasyonu çal (ayarlardan kapatılabilir).
        if (SettingsStore.current(context).autoPlayOnBoot) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, RadioService::class.java).setAction(RadioService.ACTION_PLAY_LAST),
                )
            }
        }
    }
}
