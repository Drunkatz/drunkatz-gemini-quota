package com.catnip.quota.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.catnip.quota.CatnipQuotaApp
import com.catnip.quota.MainActivity
import com.catnip.quota.R
import com.catnip.quota.advisor.ContentAdvisorEngine
import com.catnip.quota.advisor.VoiceAdvisorResponder
import com.catnip.quota.data.QuotaRepository
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.voice.VoicePromptActivity
import com.catnip.quota.widget.CatnipWidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Manages the Rich Lock-Screen Notification (VISIBILITY_PUBLIC) showing the live Catnip-Drunk Cat
 * bitmap, remaining % inside the jar, capacity KPIs, AGY/Gemini breakdown, next reset timer, and
 * one-tap Sync / Mic actions directly on the Android Lock Screen — even when Float overlay is OFF!
 */
object CatnipLockNotificationManager {

    const val LOCK_CHANNEL_ID = "catnip_lockscreen_quota_channel"
    const val LOCK_NOTIFICATION_ID = 4210
    const val ACTION_SYNC_NOW = "com.catnip.quota.ACTION_LOCK_SYNC_NOW"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            LOCK_CHANNEL_ID,
            "สถานะโควต้าบนหน้าจอล็อก (Lock Screen)",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "แสดงรูปแมวเมา % โควต้า และเวลารีเซ็ตค้างไว้บนหน้าจอล็อก Android แบบเรียลไทม์"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Builds the rich VISIBILITY_PUBLIC notification shared by both the standalone Lock-Screen
     * Notification and the FloatingCatnipService foreground notification (zero duplicate cards!).
     */
    fun buildRichQuotaNotification(
        context: Context,
        state: QuotaDashboardState,
        channelId: String = LOCK_CHANNEL_ID,
        extraStopFloatPendingIntent: PendingIntent? = null
    ): Notification {
        val report = ContentAdvisorEngine.analyze(state)
        val pct = state.overallRemainingPercent
        val ratio = state.overallRemainingRatio
        val nextReset = state.nextResetMillis?.let {
            VoiceAdvisorResponder.formatResetRemaining(it, state.liveTickEpochMillis)
        } ?: "-"
        val elapsed = QuotaRepository.formatElapsedThai(
            state.account.lastSyncedEpochMillis,
            state.liveTickEpochMillis
        )

        val moodShort = when {
            ratio >= 0.85f -> "เมาล้นขวด!! 🌿🤪"
            ratio >= 0.35f -> "เคลิ้มกำลังดี~ 😸"
            ratio >= 0.10f -> "ของเริ่มขาด! 😿💦"
            else -> "catnip หมด... เอื้อๆๆๆ 😵💀"
        }

        val catBmp = CatnipWidgetRenderer.renderCatJarBitmap(
            remainingRatio = ratio,
            sizePx = 220,
            drawPercentInsideJar = true
        )

        val openAppIntent = PendingIntent.getActivity(
            context,
            401,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val syncIntent = PendingIntent.getBroadcast(
            context,
            402,
            Intent(context, CatnipLockActionReceiver::class.java).apply {
                action = ACTION_SYNC_NOW
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val voiceIntent = PendingIntent.getActivity(
            context,
            403,
            Intent(context, VoicePromptActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val compactLine = "🎬 ~${report.totalVideo10sClips} คลิป 10วิ • 🎨 ~${report.totalImagesRemaining} ภาพ • AGY ${report.agyGooglePoolPercent}% • รีเซ็ต $nextReset"
        val bigText = buildString {
            appendLine("🎬 คลิป 10วิ: ~${report.totalVideo10sClips} คลิป • 🎨 ภาพ: ~${report.totalImagesRemaining} • 📄 ~${ContentAdvisorEngine.formatCompactInt(report.estimatedA4PagesRemaining)} หน้า A4")
            appendLine("🚀 AGY Google: ${report.agyGooglePoolPercent}% • ✨ Gemini: ${report.geminiPoolPercent}% • 🤖 Studio API: ${report.androidStudioCallsRemaining}")
            append("⏱️ รีเซ็ตถัดไป: $nextReset • อัปเดต: $elapsed (${state.account.planTier.badgeShort})")
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_catnip_launcher)
            .setLargeIcon(catBmp)
            .setContentTitle("🐱 โถโควต้าเหลือ $pct% • $moodShort")
            .setContentText(compactLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(0, "🔄 ซิงค์สด", syncIntent)
            .addAction(0, "🎤 คุยไมค์", voiceIntent)

        if (extraStopFloatPendingIntent != null) {
            builder.addAction(0, "ปิด Float", extraStopFloatPendingIntent)
        }

        return builder.build()
    }

    /**
     * Keeps the standalone Lock-Screen Notification synchronized with [state].
     * When FloatingCatnipService is running, the service's own foreground notification already
     * renders the identical Rich Lock-Screen card, so we cancel the duplicate standalone card.
     */
    fun syncLockScreenNotification(context: Context, state: QuotaDashboardState) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (!state.lockScreenNotificationEnabled || state.isOverlayRunning || !hasNotificationPermission(context)) {
            nm.cancel(LOCK_NOTIFICATION_ID)
            return
        }
        ensureChannel(context)
        try {
            nm.notify(LOCK_NOTIFICATION_ID, buildRichQuotaNotification(context, state, LOCK_CHANNEL_ID))
        } catch (_: Exception) {
            // Ignore notification manager restrictions
        }
    }
}

class CatnipLockActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == CatnipLockNotificationManager.ACTION_SYNC_NOW) {
            val pending = goAsync()
            val app = context.applicationContext as? CatnipQuotaApp
            if (app == null) {
                pending.finish()
                return
            }
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    app.repository.refreshRealtimeNow()
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
