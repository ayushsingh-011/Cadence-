package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.ActivityLog
import com.example.data.TaskItem
import com.example.data.WeeklyReport
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object ReportShareCardHelper {

    fun shareWeeklyCardPng(
        context: Context,
        weekKey: String,
        completionRate: Int,
        deepWorkHours: Double,
        momentumScore: Int,
        burnoutScore: Int,
        streakDays: Int,
        activityLogs: List<ActivityLog>,
        weeklyReport: WeeklyReport?
    ): Boolean {
        return try {
            val bitmap = renderWeeklyCardBitmap(
                weekKey = weekKey,
                completionRate = completionRate,
                deepWorkHours = deepWorkHours,
                momentumScore = momentumScore,
                burnoutScore = burnoutScore,
                streakDays = streakDays,
                activityLogs = activityLogs,
                weeklyReport = weeklyReport
            )
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "cadence_weekly_${weekKey}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, fos)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Cadence Weekly Brief — $weekKey")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share Weekly Card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun renderWeeklyCardBitmap(
        weekKey: String,
        completionRate: Int,
        deepWorkHours: Double,
        momentumScore: Int,
        burnoutScore: Int,
        streakDays: Int,
        activityLogs: List<ActivityLog>,
        weeklyReport: WeeklyReport?
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)

        // Obsidian background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                Color.parseColor("#0A0A0F"),
                Color.parseColor("#030406"),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle ambient monochrome radial glow behind glass panel
        val ambientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, 16, 185, 129)
        }
        c.drawCircle(920f, 180f, 360f, ambientPaint)
        ambientPaint.color = Color.argb(12, 255, 255, 255)
        c.drawCircle(160f, 1080f, 400f, ambientPaint)

        // Outer glass slab
        val slabRect = RectF(64f, 64f, w - 64f, h - 64f)
        val slabFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(14, 255, 255, 255) }
        val slabBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(36, 255, 255, 255)
        }
        c.drawRoundRect(slabRect, 56f, 56f, slabFill)
        c.drawRoundRect(slabRect, 56f, 56f, slabBorder)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        c.drawText("CADENCE  •  $weekKey", 124f, 164f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F7FA")
            textSize = 68f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        c.drawText("Weekly Execution", 124f, 258f, titlePaint)
        c.drawText("Brief", 124f, 336f, titlePaint)

        // KPI Row
        val kpis = listOf(
            "COMPLETION" to "$completionRate%",
            "DEEP WORK" to "${deepWorkHours}h",
            "MOMENTUM" to "$momentumScore",
            "STREAK" to "${streakDays}d"
        )
        val kpiTop = 412f
        val kpiBoxW = (w - 248f - 48f) / 2f
        val kpiBoxH = 152f
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F7FA")
            textSize = 54f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 255, 255, 255)
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            letterSpacing = 0.1f
        }
        kpis.forEachIndexed { idx, (label, value) ->
            val col = idx % 2
            val row = idx / 2
            val left = 124f + col * (kpiBoxW + 48f)
            val top = kpiTop + row * (kpiBoxH + 28f)
            val r = RectF(left, top, left + kpiBoxW, top + kpiBoxH)
            c.drawRoundRect(r, 32f, 32f, slabFill)
            c.drawRoundRect(r, 32f, 32f, slabBorder)
            valuePaint.color = if (idx == 0 || idx == 2) Color.parseColor("#10B981") else Color.parseColor("#F5F7FA")
            c.drawText(value, left + 34f, top + 84f, valuePaint)
            c.drawText(label, left + 34f, top + 124f, subPaint)
        }

        // Mini 12-week heatmap
        c.drawText("12-WEEK CONSISTENCY", 124f, 822f, subPaint)
        val logsByDate = activityLogs.associateBy { it.dateKey }
        val keys = DateKeys.lastNDaysKeys(84)
        val cell = 56f
        val gap = 12f
        val startX = 124f
        val startY = 852f
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (col in 0 until 12) {
            for (row in 0 until 5) {
                val idx = (col * 5 + row).coerceAtMost(keys.lastIndex)
                val xp = logsByDate[keys[idx]]?.xpEarned?.toInt() ?: 0
                cellPaint.color = when {
                    xp <= 0 -> Color.argb(24, 255, 255, 255)
                    xp < 40 -> Color.argb(72, 16, 185, 129)
                    xp < 100 -> Color.argb(140, 16, 185, 129)
                    else -> Color.parseColor("#10B981")
                }
                val r = RectF(
                    startX + col * (cell + gap),
                    startY + row * (cell + gap),
                    startX + col * (cell + gap) + cell,
                    startY + row * (cell + gap) + cell
                )
                c.drawRoundRect(r, 12f, 12f, cellPaint)
            }
        }

        // Verdict footer
        val summary = weeklyReport?.executiveSummary?.takeIf { it.isNotBlank() }
            ?: "Steady momentum maintained with balanced recovery. Strain index: $burnoutScore/100."
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 245, 247, 250)
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val words = summary.split(" ")
        var line = ""
        var y = 1230f
        for (word in words.take(24)) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (bodyPaint.measureText(test) > w - 248f) {
                c.drawText(line, 124f, y, bodyPaint)
                y += 38f
                line = word
                if (y > 1270f) break
            } else {
                line = test
            }
        }
        if (line.isNotEmpty() && y <= 1270f) {
            c.drawText(line, 124f, y, bodyPaint)
        }

        return bitmap
    }

    fun exportScheduleAsIcs(context: Context, dateKey: String, tasks: List<TaskItem>): Boolean {
        if (tasks.isEmpty()) return false
        return try {
            val utcFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val ics = buildString {
                appendLine("BEGIN:VCALENDAR")
                appendLine("VERSION:2.0")
                appendLine("PRODID:-//Cadence//Execution OS//EN")
                tasks.forEachIndexed { idx, task ->
                    val startMs = DateKeys.parseScheduledStartMillis(
                        task.scheduledDate.ifBlank { dateKey },
                        task.startTime.ifBlank { "09:00" }
                    )
                    val endMs = startMs + task.durationInt * 60_000L
                    appendLine("BEGIN:VEVENT")
                    appendLine("UID:cadence-${task.id.ifBlank { "$idx" }}@cadence.app")
                    appendLine("DTSTAMP:${utcFmt.format(Date())}")
                    appendLine("DTSTART:${utcFmt.format(Date(startMs))}")
                    appendLine("DTEND:${utcFmt.format(Date(endMs))}")
                    appendLine("SUMMARY:${task.title.replace("\n", " ")}")
                    appendLine("DESCRIPTION:Cadence • ${task.track} • ${task.blockTypeEnum.label}")
                    appendLine("BEGIN:VALARM")
                    appendLine("TRIGGER:-PT10M")
                    appendLine("ACTION:DISPLAY")
                    appendLine("DESCRIPTION:Starting in 10 minutes")
                    appendLine("END:VALARM")
                    appendLine("END:VEVENT")
                }
                appendLine("END:VCALENDAR")
            }

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "cadence_schedule_$dateKey.ics")
            outFile.writeText(ics)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Cadence Schedule — $dateKey")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Export .ics Schedule").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
