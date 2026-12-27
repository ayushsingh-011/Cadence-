package com.example.core

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.data.TaskItem

object CalendarSyncHelper {
    fun launchCalendarEvent(context: Context, task: TaskItem): Boolean {
        return try {
            val startMillis = DateKeys.parseScheduledStartMillis(
                dateKey = task.scheduledDate,
                startTime = task.startTime.ifBlank { "09:00" }
            )
            val endMillis = startMillis + task.durationMinutes * 60_000L
            val description = buildString {
                append("Cadence • ")
                append(task.track)
                append(" • ")
                append(task.blockType.replace('_', ' '))
                if (task.description.isNotBlank()) {
                    append("\n\n")
                    append(task.description)
                }
            }
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, task.title)
                putExtra(CalendarContract.Events.DESCRIPTION, description)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                putExtra(CalendarContract.Events.HAS_ALARM, 1)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchShareText(context: Context, subject: String, body: String): Boolean {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(sendIntent, subject).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
