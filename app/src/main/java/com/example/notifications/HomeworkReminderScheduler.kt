package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.model.HomeworkTask
import java.util.Calendar
import kotlin.math.abs

object HomeworkReminderScheduler {

    fun scheduleHomeworkReminder(context: Context, task: HomeworkTask) {
        HomeworkReminderReceiver.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = abs(task.id.ifBlank { task.title }.hashCode())

        val intent = Intent(context, HomeworkReminderReceiver::class.java).apply {
            putExtra(HomeworkReminderReceiver.EXTRA_TITLE, "Nhắc bài tập ${task.subject}")
            putExtra(
                HomeworkReminderReceiver.EXTRA_BODY,
                "${task.title} (${task.dueDateLabel}). Mở Gia Sư Lớp 6 nếu cần gợi ý giải bài nhé!"
            )
            putExtra(HomeworkReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!task.reminderScheduled || task.completed) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val now = System.currentTimeMillis()
        // Trigger 2 hours before due time, or in 15 seconds if due soon, for reliable local reminder
        val twoHoursBefore = task.dueEpochMs - 2 * 60 * 60 * 1000L
        val triggerAt = when {
            task.dueEpochMs <= 0L -> now + 60 * 60 * 1000L
            twoHoursBefore > now -> twoHoursBefore
            task.dueEpochMs > now -> now + 15_000L
            else -> return
        }

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent
        )
    }

    fun scheduleDailyStudyReminder(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        HomeworkReminderReceiver.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = 7776

        val intent = Intent(context, HomeworkReminderReceiver::class.java).apply {
            putExtra(HomeworkReminderReceiver.EXTRA_TITLE, "Đến giờ tự học Lớp 6 rồi!")
            putExtra(
                HomeworkReminderReceiver.EXTRA_BODY,
                "Cùng Gia Sư AI ôn bài theo thời khoá biểu ngày mai và kiểm tra bài tập về nhà nhé."
            )
            putExtra(HomeworkReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun sendInstantTestReminder(context: Context, pendingCount: Int) {
        val message = if (pendingCount > 0) {
            "Bạn còn $pendingCount bài tập về nhà cần hoàn thành. Hãy xem gợi ý ôn tập từ Gia Sư AI ngay!"
        } else {
            "Tuyệt vời! Bạn đã hoàn thành hết bài tập. Thử làm 1 đề ôn luyện nhanh để tăng điểm năng lực nhé!"
        }
        HomeworkReminderReceiver.showReminderNotification(
            context = context,
            notificationId = 8886,
            title = "Gia Sư Lớp 6 nhắc lịch học",
            body = message
        )
    }
}
