package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CadenceAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class CadenceAiService {

    private val routineSchema = Schema.obj(
        properties = mapOf(
            "agentStrategy" to Schema.string(description = "One sharp sentence explaining energy-matching strategy"),
            "nextActionTitle" to Schema.string(description = "Exact single highest-leverage next action"),
            "nextActionReason" to Schema.string(description = "Concise reason to execute this first"),
            "burnoutRisk" to Schema.enumeration(values = listOf("LOW", "MODERATE", "ELEVATED")),
            "blocks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "description" to Schema.string(),
                        "track" to Schema.string(),
                        "blockType" to Schema.enumeration(
                            values = listOf("DEEP_WORK", "ADMIN", "RECOVERY", "HABIT", "MICRO_TASK")
                        ),
                        "energyLevel" to Schema.enumeration(values = listOf("HIGH", "MEDIUM", "LOW")),
                        "startTime" to Schema.string(description = "24-hour HH:mm format, e.g. 09:00"),
                        "durationMinutes" to Schema.integer(),
                        "priority" to Schema.integer(description = "1 (highest) to 5")
                    )
                ),
                description = "Energy-matched blocks including mandatory recovery breaks (4 to 8 blocks)"
            )
        )
    )

    private val roadmapSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Focused execution blueprint title"),
            "subDomain" to Schema.string(description = "Exact recommended specialization path"),
            "finishLineSummary" to Schema.string(description = "Concrete exit criterion proving mastery"),
            "milestones" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "finishLine" to Schema.string(),
                        "durationDays" to Schema.integer(),
                        "resources" to Schema.array(items = Schema.string()),
                        "microTasks" to Schema.array(items = Schema.string())
                    )
                ),
                description = "3 to 5 ordered milestones from start to finish"
            )
        )
    )

    private val weeklySchema = Schema.obj(
        properties = mapOf(
            "executiveSummary" to Schema.string(description = "Direct executive assessment under 3 sentences"),
            "momentumScore" to Schema.integer(description = "0 to 100"),
            "burnoutScore" to Schema.integer(description = "0 to 100 where higher means more strain"),
            "recommendations" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 crisp next-week adjustments"
            )
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel, schema: Schema, maxTokens: Int): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val routinePrimary by lazy { buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, routineSchema, 4096) }
    private val routineFallback by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, routineSchema, 4096) }

    private val roadmapPrimary by lazy { buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, roadmapSchema, 8192) }
    private val roadmapFallback by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, roadmapSchema, 8192) }

    private val stuckSchema = Schema.obj(
        properties = mapOf(
            "twoMinuteStep" to Schema.string(description = "A ridiculously easy physical action doable in under 120 seconds"),
            "frictionNote" to Schema.string(description = "Short 1-sentence anti-overwhelm reframe")
        )
    )

    private val weeklyPrimary by lazy { buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, weeklySchema, 4096) }
    private val weeklyFallback by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, weeklySchema, 4096) }

    // Ultra-fast model for instant 2-minute micro-step unblocking
    private val stuckModel by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, stuckSchema, 1024) }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamJsonWithFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        val runStream: suspend (GenerativeModel) -> String = { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                }
            }
            buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { runStream(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { runStream(fallback) }
    }

    suspend fun architectDailyRoutine(
        brainDump: String,
        dateKey: String,
        role: String,
        primaryGoal: String,
        availableTracks: List<String>,
        energyMode: String = "Balanced"
    ): Result<RoutineBlueprintDraft> {
        return try {
            val tracksCsv = availableTracks.joinToString(", ")
            val prompt = """
                You are Cadence, a calm, ruthless anti-burnout execution architect.
                Convert the user's unstructured brain dump into a crisp, energy-matched schedule for $dateKey.
                Role: $role. Primary goal: ${primaryGoal.ifBlank { "High-leverage daily execution" }}.
                Expected energy level: $energyMode (Sharp = push deeper early sprints; Balanced = steady pacing; Low Battery = lighter shorter blocks & extra recovery).
                Preferred track names: $tracksCsv.

                Rules:
                - Front-load 1-2 HIGH energy DEEP_WORK blocks (60-90 min max per block) early in the day.
                - Always insert mandatory RECOVERY blocks (15-30 min) after deep work sprints to prevent burnout.
                - Batch low-leverage errands/emails into ADMIN blocks.
                - Respect a clean Hard Stop Time (mention it explicitly in agentStrategy, e.g. "Hard stop at 18:30 to protect recovery.").
                - Start times in 24h HH:mm format, non-overlapping, realistic pacing (5 to 7 total blocks).
                - Tone: understated, direct, zero fluff, zero emojis.

                Raw brain dump:
                $brainDump
            """.trimIndent()

            val jsonText = streamJsonWithFailover(routinePrimary, routineFallback, prompt)
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty routine."))
            }
            val root = JSONObject(jsonText)
            val blocksJson = root.getJSONArray("blocks")
            val blocks = (0 until blocksJson.length()).map { i ->
                val obj = blocksJson.getJSONObject(i)
                RoutineBlockDraft(
                    title = obj.getString("title").take(120),
                    description = obj.optString("description", "").take(500),
                    track = obj.optString("track", "Deep Work").take(40),
                    blockType = BlockType.fromWire(obj.optString("blockType", "DEEP_WORK")),
                    energyLevel = EnergyLevel.fromWire(obj.optString("energyLevel", "MEDIUM")),
                    startTime = obj.optString("startTime", "09:00").take(5),
                    durationMinutes = obj.optInt("durationMinutes", 45).coerceIn(5, 360),
                    priority = obj.optInt("priority", 2).coerceIn(1, 5)
                )
            }
            Result.success(
                RoutineBlueprintDraft(
                    agentStrategy = root.optString("agentStrategy", "").take(500),
                    nextActionTitle = root.optString("nextActionTitle", blocks.firstOrNull()?.title.orEmpty()).take(140),
                    nextActionReason = root.optString("nextActionReason", "").take(300),
                    burnoutRisk = BurnoutRisk.fromWire(root.optString("burnoutRisk", "LOW")),
                    blocks = blocks
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Routine architecture timed out", e)
            Result.failure(Exception("Routine generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to architect daily routine", e)
            Result.failure(e)
        }
    }

    suspend fun generateClarityRoadmap(
        vagueGoal: String,
        currentLevel: String,
        dailyHours: Double,
        endObjective: String,
        role: String
    ): Result<ClarityRoadmapDraft> {
        return try {
            val prompt = """
                You are Cadence's Clarity Agent. Turn an ambiguous ambition into an exact Start-to-Finish Execution Blueprint.
                Vague goal: $vagueGoal
                User role: $role
                Current level: ${currentLevel.ifBlank { "Beginner" }}
                Daily time budget: $dailyHours hours/day
                Desired end objective: ${endObjective.ifBlank { "Ship a tangible proof-of-work outcome" }}

                Output:
                - Pick ONE decisive subDomain (do not overwhelm with options).
                - Define a sharp, measurable finishLineSummary.
                - Produce 4 sequential milestones. Each milestone needs a measurable finishLine, durationDays, 2 curated study/watch/build topic strings in resources, and 3 concrete 30-min microTasks.
                - Tone: crisp, executive, zero hype, zero emojis.
            """.trimIndent()

            val jsonText = streamJsonWithFailover(roadmapPrimary, roadmapFallback, prompt)
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty roadmap."))
            }
            val root = JSONObject(jsonText)
            val msArray = root.getJSONArray("milestones")
            val milestones = (0 until msArray.length()).map { i ->
                val m = msArray.getJSONObject(i)
                val resArr = m.optJSONArray("resources")
                val taskArr = m.optJSONArray("microTasks")
                MilestoneData(
                    title = m.getString("title").take(120),
                    finishLine = m.optString("finishLine", "").take(240),
                    durationDays = m.optLong("durationDays", 7L).coerceIn(1L, 120L),
                    resources = if (resArr == null) emptyList() else (0 until resArr.length()).map {
                        resArr.getString(it).take(120)
                    },
                    microTasks = if (taskArr == null) emptyList() else (0 until taskArr.length()).map {
                        taskArr.getString(it).take(120)
                    },
                    completed = false
                )
            }
            Result.success(
                ClarityRoadmapDraft(
                    title = root.getString("title").take(120),
                    subDomain = root.getString("subDomain").take(120),
                    finishLineSummary = root.getString("finishLineSummary").take(300),
                    milestones = milestones
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Roadmap generation timed out", e)
            Result.failure(Exception("Clarity blueprint timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate clarity roadmap", e)
            Result.failure(e)
        }
    }

    suspend fun generateWeeklyReportInsights(
        completionRate: Int,
        deepWorkHours: Double,
        recoveryMinutes: Int,
        streakDays: Int,
        role: String,
        trackBreakdown: String
    ): Result<WeeklyReportDraft> {
        return try {
            val prompt = """
                You are Cadence's Executive Performance Analyst. Review the user's past 7 days:
                Role: $role
                Completion rate: $completionRate%
                Deep work hours: $deepWorkHours
                Recovery minutes logged: $recoveryMinutes
                Active streak: $streakDays days
                Track breakdown: $trackBreakdown

                Return:
                - executiveSummary: sharp, objective 2-3 sentence briefing.
                - momentumScore: 0..100 integer reflecting consistency & output.
                - burnoutScore: 0..100 integer reflecting strain relative to recovery.
                - recommendations: 3 concrete adjustments for next week. Zero fluff, zero emojis.
            """.trimIndent()

            val jsonText = streamJsonWithFailover(weeklyPrimary, weeklyFallback, prompt)
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty weekly brief."))
            }
            val root = JSONObject(jsonText)
            val recArr = root.optJSONArray("recommendations")
            val recs = if (recArr == null) emptyList() else (0 until recArr.length()).map {
                recArr.getString(it).take(240)
            }
            Result.success(
                WeeklyReportDraft(
                    executiveSummary = root.getString("executiveSummary").take(800),
                    momentumScore = root.optInt("momentumScore", completionRate).coerceIn(0, 100),
                    burnoutScore = root.optInt("burnoutScore", 25).coerceIn(0, 100),
                    recommendations = recs
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Weekly insights timed out", e)
            Result.failure(Exception("Weekly analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate weekly report insights", e)
            Result.failure(e)
        }
    }

    suspend fun rebalanceRemainingDay(
        remainingTasks: List<TaskItem>,
        currentTimeHhMm: String,
        energyMode: String,
        role: String
    ): Result<RoutineBlueprintDraft> {
        return try {
            val taskLines = remainingTasks.joinToString("\n") {
                "- [${it.blockTypeEnum.label} | ${it.durationInt}m | P${it.priority}] ${it.title}"
            }
            val prompt = """
                You are Cadence's Day Rebalancer. The user fell behind and wants a guilt-free salvage plan starting from $currentTimeHhMm.
                Energy level right now: $energyMode. Role: $role.

                Pending tasks:
                $taskLines

                Rules:
                - Keep ONLY the highest-leverage 2 to 4 tasks that realistically fit before a healthy evening hard stop.
                - Drop low-priority fluff cleanly (explain what was trimmed inside agentStrategy without guilt).
                - Insert at least one short 10-20m RECOVERY buffer.
                - Use realistic 24h HH:mm startTimes starting at or after $currentTimeHhMm.
                - Tone: calm, decisive, zero guilt, zero emojis.
            """.trimIndent()

            val jsonText = streamJsonWithFailover(routinePrimary, routineFallback, prompt)
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty rebalance plan."))
            }
            val root = JSONObject(jsonText)
            val blocksJson = root.getJSONArray("blocks")
            val blocks = (0 until blocksJson.length()).map { i ->
                val obj = blocksJson.getJSONObject(i)
                RoutineBlockDraft(
                    title = obj.getString("title").take(120),
                    description = obj.optString("description", "").take(500),
                    track = obj.optString("track", "Deep Work").take(40),
                    blockType = BlockType.fromWire(obj.optString("blockType", "DEEP_WORK")),
                    energyLevel = EnergyLevel.fromWire(obj.optString("energyLevel", "MEDIUM")),
                    startTime = obj.optString("startTime", currentTimeHhMm).take(5),
                    durationMinutes = obj.optInt("durationMinutes", 30).coerceIn(5, 180),
                    priority = obj.optInt("priority", 1).coerceIn(1, 5)
                )
            }
            Result.success(
                RoutineBlueprintDraft(
                    agentStrategy = root.optString("agentStrategy", "").take(500),
                    nextActionTitle = root.optString("nextActionTitle", blocks.firstOrNull()?.title.orEmpty()).take(140),
                    nextActionReason = root.optString("nextActionReason", "").take(300),
                    burnoutRisk = BurnoutRisk.fromWire(root.optString("burnoutRisk", "LOW")),
                    blocks = blocks
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Rebalance timed out", e)
            Result.failure(Exception("Rebalance timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to rebalance day", e)
            Result.failure(e)
        }
    }

    suspend fun generateTwoMinuteStarter(
        taskTitle: String,
        taskDescription: String
    ): Result<Pair<String, String>> {
        return try {
            val prompt = """
                The user feels stuck or overwhelmed by this task: "$taskTitle".
                Extra context: ${taskDescription.ifBlank { "None" }}.
                Give them ONE ridiculously easy physical first action doable in under 2 minutes (e.g. "Open the blank doc and type the 3 section headings") plus a crisp 1-sentence calm reframe. Zero emojis, zero hype.
            """.trimIndent()
            val buffer = StringBuilder()
            withTimeout(PRIMARY_TIMEOUT_MS) {
                stuckModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
            }
            val jsonText = buffer.toString()
            if (jsonText.isBlank()) return Result.failure(IllegalStateException("Empty AI response."))
            val root = JSONObject(jsonText)
            Result.success(
                root.getString("twoMinuteStep") to root.optString("frictionNote", "")
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Unblock helper timed out. Try taking a 2-minute physical first step."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate 2-minute starter", e)
            Result.failure(e)
        }
    }
}
