package com.marianoalda.groundhazard

import android.util.Log
import org.json.JSONObject

data class StageTiming(
    val name: String,
    val durationMs: Long,
)

data class FrameLatencyReport(
    val timestampMs: Long,
    val stages: List<StageTiming>,
    val e2eSoftwareMs: Long,
    val withinBudget: Boolean,
) {
    fun toJson(): String {
        val o = JSONObject()
        o.put("ts", timestampMs)
        o.put("e2e_software_ms", e2eSoftwareMs)
        o.put("within_budget", withinBudget)
        val stagesJson = JSONObject()
        for (s in stages) stagesJson.put(s.name, s.durationMs)
        o.put("stages", stagesJson)
        return o.toString()
    }
}

/**
 * Per-frame stage timer. Logcat tag: GroundHazardLatency
 */
class LatencyTracer(
    private val softwareBudgetMs: Long = LatencyBudget.SOFTWARE_BUDGET_MS,
    private val logEnabled: Boolean = true,
) {
    private val stageStarts = LinkedHashMap<String, Long>()
    private val completed = ArrayList<StageTiming>()
    private val history = ArrayList<Long>()

    fun beginFrame() {
        stageStarts.clear()
        completed.clear()
    }

    fun start(stage: String, nowMs: Long = System.currentTimeMillis()) {
        stageStarts[stage] = nowMs
    }

    fun end(stage: String, nowMs: Long = System.currentTimeMillis()) {
        val start = stageStarts.remove(stage) ?: return
        completed.add(StageTiming(stage, (nowMs - start).coerceAtLeast(0L)))
    }

    fun finish(nowMs: Long = System.currentTimeMillis()): FrameLatencyReport {
        val e2e = completed.sumOf { it.durationMs }
        val report = FrameLatencyReport(
            timestampMs = nowMs,
            stages = completed.toList(),
            e2eSoftwareMs = e2e,
            withinBudget = e2e <= softwareBudgetMs,
        )
        history.add(e2e)
        if (history.size > 600) history.removeAt(0)
        if (logEnabled) {
            Log.i(TAG, report.toJson())
        }
        return report
    }

    fun p95SoftwareMs(): Long? {
        if (history.isEmpty()) return null
        return LatencyBudget.percentile(history.sorted(), 0.95)
    }

    fun historySnapshot(): List<Long> = history.toList()

    companion object {
        const val TAG = "GroundHazardLatency"
    }
}
