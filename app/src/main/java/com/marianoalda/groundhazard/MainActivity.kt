package com.marianoalda.groundhazard

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity(), SensorEventListener {

    private val tracer = LatencyTracer()
    private val pipeline = HazardPipeline(tracer)
    private val gaitGate = ImuGaitGate()
    private var arSession: ArDepthSession? = null
    private var haptics: AlertHaptics? = null
    private var sensorManager: SensorManager? = null
    private var latestGait: GaitState? = null
    private val accel = FloatArray(3)
    private val gyro = FloatArray(3)

    private val running = AtomicBoolean(false)
    private val executor = Executors.newSingleThreadExecutor()

    private var ui by mutableStateOf(UiState())

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        ui = ui.copy(cameraGranted = granted, status = if (granted) "Camera OK" else "Camera permission denied")
        if (granted) startSession()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        haptics = AlertHaptics(this)
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    GroundHazardScreen(
                        state = ui,
                        onStart = { ensureCameraAndStart() },
                        onStop = { stopSession() },
                        onSynthetic = { runSyntheticDemo() },
                    )
                }
            }
        }

        if (hasCameraPermission()) {
            ui = ui.copy(cameraGranted = true)
        }
    }

    override fun onResume() {
        super.onResume()
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.also {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.also {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        arSession?.session?.resume()
    }

    override fun onPause() {
        arSession?.pause()
        sensorManager?.unregisterListener(this)
        super.onPause()
    }

    override fun onDestroy() {
        stopSession()
        arSession?.close()
        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                accel[0] = event.values[0]
                accel[1] = event.values[1]
                accel[2] = event.values[2]
            }
            Sensor.TYPE_GYROSCOPE -> {
                gyro[0] = event.values[0]
                gyro[1] = event.values[1]
                gyro[2] = event.values[2]
            }
        }
        latestGait = gaitGate.update(
            ImuSample(
                timestampNs = event.timestamp,
                ax = accel[0],
                ay = accel[1],
                az = accel[2],
                gx = gyro[0],
                gy = gyro[1],
                gz = gyro[2],
            ),
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureCameraAndStart() {
        if (hasCameraPermission()) {
            startSession()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startSession() {
        if (running.get()) return
        val ar = ArDepthSession(this)
        if (!ar.start()) {
            ui = ui.copy(
                status = "ARCore failed: ${ar.lastError}. Use Synthetic demo.",
                arReady = false,
            )
            return
        }
        arSession = ar
        running.set(true)
        ui = ui.copy(status = "ARCore depth session running", arReady = true, mode = "arcore")
        executor.execute { loopAr() }
    }

    private fun stopSession() {
        running.set(false)
        arSession?.pause()
        ui = ui.copy(status = "Stopped", mode = "idle")
    }

    private fun loopAr() {
        while (running.get()) {
            val ar = arSession ?: break
            tracer.beginFrame()
            tracer.start("capture")
            val frame = ar.update()
            val depth = frame?.let { ar.acquireDepth(it) }
            tracer.end("capture")

            if (depth == null) {
                runOnUiThread {
                    ui = ui.copy(
                        status = "Waiting for ARCore depth (move device)…",
                        lastLatencyMs = tracer.p95SoftwareMs(),
                    )
                }
                try {
                    Thread.sleep(33)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }

            val out = pipeline.process(
                HazardPipeline.Input(
                    depthMeters = depth.depthMeters,
                    width = depth.width,
                    height = depth.height,
                    intrinsics = depth.intrinsics,
                    confidence = depth.confidence,
                    pitchRad = 0f,
                    stride = 4,
                ),
                gait = latestGait,
            )
            publishAndFinish(out)
            try {
                Thread.sleep(10)
            } catch (_: InterruptedException) {
                break
            }
        }
    }

    private fun runSyntheticDemo() {
        executor.execute {
            runOnUiThread {
                ui = ui.copy(mode = "synthetic", status = "Running synthetic step @ 0.9 m")
            }
            tracer.beginFrame()
            tracer.start("capture")
            val input = SyntheticDepth.flatWithStep()
            tracer.end("capture")
            val gait = latestGait ?: GaitState(0.45f, 0f, 9.81f, false)
            val out = pipeline.process(input, gait)
            publishAndFinish(out)
        }
    }

    private fun publishAndFinish(out: HazardPipeline.Output) {
        val nearest = out.detection.hazards.firstOrNull()
        tracer.start("alert")
        if (nearest != null) {
            haptics?.pulseIfNeeded()
        }
        tracer.end("alert")
        val report = tracer.finish()
        val p95 = tracer.p95SoftwareMs()
        val margin = LatencyBudget.marginMs(fromRangeM = nearest?.forwardM ?: 1.0f)
        runOnUiThread {
            ui = ui.copy(
                status = when {
                    out.skipped -> "Skipped frame (${out.skipReason})"
                    nearest == null -> "Clear — points=${out.pointCount} ground=${out.ground?.inlierCount ?: 0}"
                    else -> "HAZARD ${nearest.kind} h=${"%.0f".format(nearest.heightM * 100)}cm @ ${"%.2f".format(nearest.forwardM)}m"
                },
                hazardText = nearest?.let {
                    "${it.kind} height=${"%.1f".format(it.heightM * 100)}cm forward=${"%.2f".format(it.forwardM)}m pts=${it.pointCount}"
                } ?: "—",
                lastLatencyMs = report.e2eSoftwareMs,
                p95LatencyMs = p95,
                withinBudget = p95?.let { LatencyBudget.passesSoftwareP95(it) },
                marginMs = margin,
                pointCount = out.pointCount,
                threatSummary = "in-scope ≥${(ThreatScope.MIN_HAZARD_HEIGHT_M * 100).toInt()}cm @ ${ThreatScope.MIN_RANGE_M}–${ThreatScope.MAX_RANGE_M}m",
            )
        }
    }
}

data class UiState(
    val status: String = "Idle — start ARCore or run synthetic demo",
    val hazardText: String = "—",
    val cameraGranted: Boolean = false,
    val arReady: Boolean = false,
    val mode: String = "idle",
    val lastLatencyMs: Long? = null,
    val p95LatencyMs: Long? = null,
    val withinBudget: Boolean? = null,
    val marginMs: Long? = null,
    val pointCount: Int = 0,
    val threatSummary: String = "in-scope ≥8cm @ 0.4–1.5m",
)

@Composable
fun GroundHazardScreen(
    state: UiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSynthetic: () -> Unit,
) {
    val alert = state.hazardText != "—"
    Column(
        Modifier
            .fillMaxSize()
            .background(if (alert) Color(0xFF3E2723) else Color(0xFF102027))
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("groundhazard PoC", color = Color.White, style = MaterialTheme.typography.headlineSmall)
        Text(
            "ARCore Depth + IMU ground model — not homemade 2-frame stereo",
            color = Color(0xFFB0BEC5),
            fontSize = 13.sp,
        )
        Text(state.threatSummary, color = Color(0xFF80CBC4), fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Text(state.status, color = Color.White, fontSize = 16.sp)
        Text("Hazard: ${state.hazardText}", color = if (alert) Color(0xFFFFAB91) else Color(0xFFCFD8DC))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onStart) { Text("Start ARCore") }
            Button(onClick = onStop) { Text("Stop") }
            Button(onClick = onSynthetic) { Text("Synthetic") }
        }

        Text("Latency", color = Color(0xFF4DD0E1), style = MaterialTheme.typography.titleMedium)
        val budgetPass = state.withinBudget
        Text(
            buildString {
                append("last e2e_software: ${state.lastLatencyMs ?: "—"} ms\n")
                append("p95 e2e_software: ${state.p95LatencyMs ?: "—"} ms ")
                append("(budget ≤${LatencyBudget.SOFTWARE_BUDGET_MS} ms) ")
                append(
                    when (budgetPass) {
                        true -> "PASS"
                        false -> "FAIL"
                        null -> ""
                    },
                )
                append("\n")
                append("margin @ hazard→0.4m − SW − human: ${state.marginMs ?: LatencyBudget.marginMs()} ms\n")
                append("step period: ${LatencyBudget.STEP_PERIOD_MS} ms | points: ${state.pointCount}")
            },
            color = Color(0xFFE0F7FA),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
        )
        Text(
            "Logcat tag: ${LatencyTracer.TAG} — see doc/latency-budget.md & doc/threat-scope.md",
            color = Color(0xFF90A4AE),
            fontSize = 11.sp,
        )
    }
}
