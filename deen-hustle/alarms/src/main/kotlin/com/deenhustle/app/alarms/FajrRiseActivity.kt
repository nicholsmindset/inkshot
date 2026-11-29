package com.deenhustle.app.alarms

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.deenhustle.app.core.fajrrise.DismissMission
import com.deenhustle.app.core.fajrrise.FajrRiseQr
import com.deenhustle.app.core.fajrrise.StepMission
import com.deenhustle.app.core.fajrrise.effectiveMission
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * Full-screen Fajr Rise over the lock screen (FR-08). Plain Views + CameraX's PreviewView, so
 * :alarms needs no Compose. With a mission, there is no way to dismiss without completing it
 * (Back is blocked; the notification has no Dismiss action).
 */
class FajrRiseActivity : ComponentActivity() {

    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private var stepListener: SensorEventListener? = null
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private lateinit var column: LinearLayout
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        val state = FajrRiseService.state.value
        if (state == null) {
            finish()
            return
        }
        val stepsAvailable = sensors?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null && hasPermission(activityRecognitionPermission())
        val qrAvailable = state.settings.qrToken != null && hasPermission(Manifest.permission.CAMERA) && packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        val mission = effectiveMission(state.settings.mission, stepsAvailable, qrAvailable)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(mission != DismissMission.NONE) {
            override fun handleOnBackPressed() = Unit // can't escape the mission
        })

        val pad = dp(24)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad, pad * 2, pad, pad)
        }
        column.addView(text(getString(R.string.rise_title), 30f).apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true })
        column.addView(text(AlarmNotifier.clock(state.request.prayerTime, state.request.timeZone), 56f).apply {
            contentDescription = getString(R.string.rise_text, state.request.name, text)
        })
        status = text("", 20f)
        column.addView(status)

        if (state.snoozesLeft > 0) {
            column.addView(button(resources.getQuantityString(R.plurals.action_snooze, state.snoozesLeft, state.snoozesLeft)) {
                FajrRiseService.snooze(this)
                finish()
            })
        }
        when (mission) {
            DismissMission.NONE -> column.addView(button(getString(R.string.action_dismiss)) { dismiss() })
            DismissMission.STEPS -> startSteps(state.settings.steps)
            DismissMission.QR -> startQr(state.settings.qrToken!!)
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(column) })

        lifecycleScope.launch {
            FajrRiseService.state.filter { it == null }.first()
            finish()
        }
    }

    private fun startSteps(target: Int) {
        val m = StepMission(target)
        status.text = resources.getQuantityString(R.plurals.mission_steps, target, target)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                m.onCounter(event.values[0])
                status.text = resources.getQuantityString(R.plurals.mission_steps_progress, target, m.walked.coerceAtMost(target), target)
                if (m.done) dismiss()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        stepListener = listener
        sensors?.registerListener(listener, sensors?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER), SensorManager.SENSOR_DELAY_UI)
    }

    private fun startQr(token: String) {
        status.text = getString(R.string.mission_qr)
        val preview = PreviewView(this).apply { contentDescription = getString(R.string.mission_qr_camera) }
        column.addView(preview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(320)).apply { topMargin = dp(16) })
        val reader = MultiFormatReader().apply { setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))) }
        ProcessCameraProvider.getInstance(this).addListener({
            val provider = ProcessCameraProvider.getInstance(this).get()
            val p = Preview.Builder().build().also { it.surfaceProvider = preview.surfaceProvider }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(analysisExecutor) { image ->
                val text = decode(reader, image)
                image.close()
                if (text != null) runOnUiThread {
                    if (FajrRiseQr.matches(text, token)) dismiss() else status.text = getString(R.string.mission_qr_wrong)
                }
            }
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, p, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    /** ZXing on the camera's luminance (Y) plane — fully on-device. */
    private fun decode(reader: MultiFormatReader, image: ImageProxy): String? {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val data = ByteArray(buffer.remaining()).also { buffer.get(it) }
        val source = PlanarYUVLuminanceSource(data, plane.rowStride, image.height, 0, 0, image.width, image.height, false)
        return try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: NotFoundException) {
            null
        } finally {
            reader.reset()
        }
    }

    private fun dismiss() {
        FajrRiseService.dismiss(this, missionDone = true)
        finish()
    }

    override fun onDestroy() {
        stepListener?.let { sensors?.unregisterListener(it) }
        analysisExecutor.shutdown()
        super.onDestroy()
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun text(s: String, sp: Float) = TextView(this).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        gravity = Gravity.CENTER
        setPadding(0, dp(8), 0, dp(8))
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        minHeight = dp(64)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) }
    }

    private fun hasPermission(p: String?) = p == null || ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun activityRecognitionPermission(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Manifest.permission.ACTIVITY_RECOGNITION else null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        fun pendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 3,
            Intent(context, FajrRiseActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
