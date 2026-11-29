package com.deenhustle.app.alarms

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.deenhustle.app.alarms.AlarmNotifier.toRequest
import com.deenhustle.app.alarms.AlarmNotifier.withRequest
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Full-screen Fajr adhan over the lock screen (FR-05). Plain Views so :alarms needs no Compose.
 * Text uses sp and the layout scrolls, so it works at 200% font scale.
 */
class AdhanAlarmActivity : Activity() {

    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        val request = intent.toRequest()
        if (request == null) {
            finish()
            return
        }
        val name = AlarmNotifier.prayerName(this, request.prayer)
        val pad = dp(24)

        val title = TextView(this).apply {
            text = getString(R.string.adhan_title, name)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            gravity = Gravity.CENTER
            isFocusable = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
        }
        val time = TextView(this).apply {
            text = AlarmNotifier.clock(request.prayerTime, request.timeZone)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 56f)
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.adhan_text, text)
        }
        val stop = Button(this).apply {
            text = getString(R.string.action_stop)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            minHeight = dp(64)
            contentDescription = getString(R.string.action_stop_description, name)
            setOnClickListener {
                AdhanPlaybackService.stop(this@AdhanAlarmActivity)
                finish()
            }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad * 2, pad, pad)
            addView(title)
            addView(time)
            addView(stop, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = pad * 2 })
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(column) })

        // Close when playback ends or is stopped elsewhere (notification, volume key).
        scope.launch {
            AdhanPlaybackService.playing.drop(1).filter { it == null }.first()
            finish()
        }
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

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        fun pendingIntent(context: Context, request: AdhanRequest): PendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, AdhanAlarmActivity::class.java)
                .withRequest(request)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
