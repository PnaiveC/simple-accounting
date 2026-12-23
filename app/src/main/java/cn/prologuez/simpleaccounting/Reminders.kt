package cn.prologuez.simpleaccounting

import android.app.*
import android.content.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

const val ADD_ENTRY = "cn.prologuez.simpleaccounting.ADD_ENTRY"
private const val CHANNEL = "daily"
private const val DUE = "daily.due"

internal fun nextAlarm(now: ZonedDateTime, minute: Int): ZonedDateTime {
    val time = LocalTime.of(minute / 60, minute % 60)
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (today > now) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

internal fun suggest(today: Long, latest: Long?, previous: Long, until: Long, count: Int) =
    latest != null && today - latest >= 3 && latest > previous && today >= until && count < 3

internal fun shouldNotify(day: Long, due: Long, last: Long, latest: Long?, skip: Boolean) =
    day == due && day != last && (!skip || latest != day)

internal class Reminders(private val context: Context) {
    val prefs = context.getSharedPreferences("daily", Context.MODE_PRIVATE)
    val enabled get() = prefs.getBoolean("enabled", false)
    val minute get() = prefs.getInt("minute", 1260)
    val skip get() = prefs.getBoolean("skip", true)
    val dao get() = (context.applicationContext as SimpleAccountingApp).container.planDao
    private val notifications = context.getSystemService(NotificationManager::class.java)!!

    fun allowed() = notifications.areNotificationsEnabled() &&
        notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun schedule() {
        val manager = context.getSystemService(AlarmManager::class.java)!!
        val target = nextAlarm(ZonedDateTime.now(), minute)
        val intent = Intent(context, ReminderReceiver::class.java).setAction(DUE)
            .putExtra("day", target.toLocalDate().toEpochDay()).putExtra("minute", minute)
        val alarm = PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (enabled) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.toInstant().toEpochMilli(), alarm)
        } else {
            manager.cancel(alarm)
            notifications.cancel(1)
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    suspend fun deliver(intent: Intent) {
        val day = LocalDate.now().toEpochDay()
        val latest = dao.latestDay(day).first()
        if (!enabled || !allowed() || LocalDate.now().toEpochDay() != day ||
            minute != intent.getIntExtra("minute", -1) ||
            !shouldNotify(day, intent.getLongExtra("day", -1), prefs.getLong("sent", -1), latest, skip)
        ) return
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "记账提醒", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 1,
            Intent(context, MainActivity::class.java).setAction(ADD_ENTRY), PendingIntent.FLAG_IMMUTABLE)
        val notice = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("节流记账")
            .setContentText("今天的收支记下来了吗？花一分钟整理一下吧。")
            .setContentIntent(open).setAutoCancel(true).build()
        notifications.notify(1, notice)
        prefs.edit().putLong("sent", day).apply()
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminders = Reminders(context)
        reminders.schedule()
        if (intent.action != DUE || !reminders.enabled) return
        val result = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                withTimeoutOrNull(8000) { reminders.deliver(intent) }
            } finally {
                result.finish()
            }
        }
    }
}
