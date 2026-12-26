package com.catnip.quota.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import com.catnip.quota.CatnipQuotaApp
import com.catnip.quota.MainActivity
import com.catnip.quota.R
import com.catnip.quota.advisor.ContentAdvisorEngine
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.model.WidgetBgStyle
import com.catnip.quota.voice.VoicePromptActivity

enum class CatnipWidgetSize {
    SIZE_1X1,
    SIZE_2X2,
    SIZE_3X3
}

/**
 * 1x1 Home Screen Widget: แมว + โถ + % อยู่ในตัวโถ (พื้นหลัง ใส/ขาว/ดำ • แตะ 1 ครั้งเข้าแอป)
 */
class CatnipWidget1x1Provider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        CatnipWidgetUpdater.updateProviderWidgets(context, appWidgetManager, appWidgetIds, CatnipWidgetSize.SIZE_1X1)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        CatnipWidgetUpdater.updateSingleWidget(context, appWidgetManager, appWidgetId, CatnipWidgetSize.SIZE_1X1, newOptions)
    }
}

/**
 * 2x2 Home Screen Widget: แมวถือโถ + % โควต้า + มุมไมค์ขวาล่าง (พื้นหลัง ใส/ขาว/ดำ)
 */
class CatnipWidget2x2Provider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        CatnipWidgetUpdater.updateProviderWidgets(context, appWidgetManager, appWidgetIds, CatnipWidgetSize.SIZE_2X2)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        CatnipWidgetUpdater.updateSingleWidget(context, appWidgetManager, appWidgetId, CatnipWidgetSize.SIZE_2X2, newOptions)
    }
}

/**
 * 3x3 Home Screen Widget (ขนาดเต็ม): แถวบนบับเบิ้ลคำพูดแมว + แถวกลางแมว/% + มุมไมค์ตรงกลางล่าง
 */
class CatnipWidget3x3Provider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        CatnipWidgetUpdater.updateProviderWidgets(context, appWidgetManager, appWidgetIds, CatnipWidgetSize.SIZE_3X3)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        CatnipWidgetUpdater.updateSingleWidget(context, appWidgetManager, appWidgetId, CatnipWidgetSize.SIZE_3X3, newOptions)
    }
}

object CatnipWidgetUpdater {

    fun requestPinWidget(context: Context, size: CatnipWidgetSize): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val cls = when (size) {
            CatnipWidgetSize.SIZE_1X1 -> CatnipWidget1x1Provider::class.java
            CatnipWidgetSize.SIZE_2X2 -> CatnipWidget2x2Provider::class.java
            CatnipWidgetSize.SIZE_3X3 -> CatnipWidget3x3Provider::class.java
        }
        return manager.requestPinAppWidget(ComponentName(context, cls), null, null)
    }

    fun hasAnyPinnedWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            CatnipWidget1x1Provider::class.java,
            CatnipWidget2x2Provider::class.java,
            CatnipWidget3x3Provider::class.java
        )
        return providers.any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }

    fun updateAllWidgets(context: Context, state: QuotaDashboardState? = null) {
        val manager = AppWidgetManager.getInstance(context)
        val currentState = state ?: (context.applicationContext as? CatnipQuotaApp)?.repository?.state?.value ?: return

        listOf(
            CatnipWidget1x1Provider::class.java to CatnipWidgetSize.SIZE_1X1,
            CatnipWidget2x2Provider::class.java to CatnipWidgetSize.SIZE_2X2,
            CatnipWidget3x3Provider::class.java to CatnipWidgetSize.SIZE_3X3
        ).forEach { (cls, defaultSize) ->
            val ids = manager.getAppWidgetIds(ComponentName(context, cls))
            ids.forEach { id ->
                val opts = manager.getAppWidgetOptions(id)
                updateSingleWidget(context, manager, id, defaultSize, opts, currentState)
            }
        }
    }

    fun updateProviderWidgets(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
        defaultSize: CatnipWidgetSize
    ) {
        val state = (context.applicationContext as? CatnipQuotaApp)?.repository?.state?.value ?: return
        widgetIds.forEach { id ->
            val opts = manager.getAppWidgetOptions(id)
            updateSingleWidget(context, manager, id, defaultSize, opts, state)
        }
    }

    fun updateSingleWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        defaultSize: CatnipWidgetSize,
        options: Bundle? = null,
        explicitState: QuotaDashboardState? = null
    ) {
        val state = explicitState ?: (context.applicationContext as? CatnipQuotaApp)?.repository?.state?.value ?: return
        val resolvedSize = resolveEffectiveSize(defaultSize, options)
        val views = buildRemoteViews(context, state, resolvedSize)
        manager.updateAppWidget(widgetId, views)
    }

    /**
     * Adapts automatically when a user resizes the widget on their launcher.
     * Note: On Android launchers, OPTION_APPWIDGET_MIN_WIDTH is portrait width,
     * while OPTION_APPWIDGET_MAX_HEIGHT is portrait height (MIN_HEIGHT is landscape height!).
     */
    private fun resolveEffectiveSize(defaultSize: CatnipWidgetSize, options: Bundle?): CatnipWidgetSize {
        if (options == null) return defaultSize
        val portraitW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val portraitH = maxOf(maxH, minH)
        if (portraitW <= 0 || portraitH <= 0) return defaultSize

        return when (defaultSize) {
            CatnipWidgetSize.SIZE_3X3 -> when {
                portraitW < 95 || portraitH < 95 -> CatnipWidgetSize.SIZE_1X1
                portraitW < 155 || portraitH < 155 -> CatnipWidgetSize.SIZE_2X2
                else -> CatnipWidgetSize.SIZE_3X3
            }

            CatnipWidgetSize.SIZE_2X2 -> when {
                portraitW >= 195 && portraitH >= 195 -> CatnipWidgetSize.SIZE_3X3
                portraitW < 95 || portraitH < 95 -> CatnipWidgetSize.SIZE_1X1
                else -> CatnipWidgetSize.SIZE_2X2
            }

            CatnipWidgetSize.SIZE_1X1 -> when {
                portraitW >= 195 && portraitH >= 195 -> CatnipWidgetSize.SIZE_3X3
                portraitW >= 115 && portraitH >= 115 -> CatnipWidgetSize.SIZE_2X2
                else -> CatnipWidgetSize.SIZE_1X1
            }
        }
    }

    private data class WidgetThemeTokens(
        val cardBgRes: Int,
        val speechBgRes: Int,
        val micBgRes: Int,
        val accentColor: Int,
        val subTextColor: Int,
        val kpiTextColor: Int,
        val speechTextColor: Int
    )

    private fun resolveThemeTokens(bgStyle: WidgetBgStyle, ratio: Float): WidgetThemeTokens {
        return when (bgStyle) {
            WidgetBgStyle.WHITE -> WidgetThemeTokens(
                cardBgRes = R.drawable.widget_bg_white,
                speechBgRes = R.drawable.widget_speech_bg_white,
                micBgRes = R.drawable.widget_mic_circle_light,
                accentColor = when {
                    ratio >= 0.65f -> Color.parseColor("#059669")
                    ratio >= 0.30f -> Color.parseColor("#D97706")
                    ratio > 0.08f -> Color.parseColor("#EA580C")
                    else -> Color.parseColor("#E11D48")
                },
                subTextColor = Color.parseColor("#475569"),
                kpiTextColor = Color.parseColor("#334155"),
                speechTextColor = Color.parseColor("#0F172A")
            )

            WidgetBgStyle.TRANSPARENT -> WidgetThemeTokens(
                cardBgRes = R.drawable.widget_bg_transparent,
                speechBgRes = R.drawable.widget_speech_bg_transparent,
                micBgRes = R.drawable.widget_mic_circle_light,
                accentColor = when {
                    ratio >= 0.65f -> Color.parseColor("#34F5B5")
                    ratio >= 0.30f -> Color.parseColor("#FFC145")
                    ratio > 0.08f -> Color.parseColor("#FF9248")
                    else -> Color.parseColor("#FF6482")
                },
                subTextColor = Color.parseColor("#F8FAFC"),
                kpiTextColor = Color.parseColor("#FFFFFF"),
                speechTextColor = Color.parseColor("#FFFFFF")
            )

            WidgetBgStyle.BLACK -> WidgetThemeTokens(
                cardBgRes = R.drawable.widget_bg_black,
                speechBgRes = R.drawable.widget_speech_bg_black,
                micBgRes = R.drawable.widget_mic_circle,
                accentColor = when {
                    ratio >= 0.65f -> Color.parseColor("#34F5B5")
                    ratio >= 0.30f -> Color.parseColor("#FFB84D")
                    ratio > 0.08f -> Color.parseColor("#FF8A4C")
                    else -> Color.parseColor("#FF5E7E")
                },
                subTextColor = Color.parseColor("#94A3B8"),
                kpiTextColor = Color.parseColor("#E2E8F0"),
                speechTextColor = Color.parseColor("#F4F8FF")
            )
        }
    }

    private fun buildRemoteViews(
        context: Context,
        state: QuotaDashboardState,
        size: CatnipWidgetSize
    ): RemoteViews {
        val report = ContentAdvisorEngine.analyze(state)
        val ratio = state.overallRemainingRatio
        val pct = state.overallRemainingPercent
        val theme = resolveThemeTokens(state.widgetBgStyle, ratio)

        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val voicePendingIntent = PendingIntent.getActivity(
            context,
            202,
            Intent(context, VoicePromptActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return when (size) {
            CatnipWidgetSize.SIZE_1X1 -> {
                RemoteViews(context.packageName, R.layout.widget_catnip_1x1).apply {
                    setInt(R.id.widget_root, "setBackgroundResource", theme.cardBgRes)
                    val bmp = CatnipWidgetRenderer.renderCatJarBitmap(
                        remainingRatio = ratio,
                        sizePx = 260,
                        drawPercentInsideJar = true
                    )
                    setImageViewBitmap(R.id.widget_cat_image, bmp)
                    setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
                }
            }

            CatnipWidgetSize.SIZE_2X2 -> {
                RemoteViews(context.packageName, R.layout.widget_catnip_2x2).apply {
                    setInt(R.id.widget_root, "setBackgroundResource", theme.cardBgRes)
                    setInt(R.id.widget_mic_button, "setBackgroundResource", theme.micBgRes)
                    val bmp = CatnipWidgetRenderer.renderCatJarBitmap(
                        remainingRatio = ratio,
                        sizePx = 300,
                        drawPercentInsideJar = false
                    )
                    setImageViewBitmap(R.id.widget_cat_image, bmp)
                    setTextViewText(R.id.widget_percent_text, "$pct%")
                    setTextColor(R.id.widget_percent_text, theme.accentColor)
                    setTextViewText(R.id.widget_plan_sub, state.account.planTier.badgeShort)
                    setTextColor(R.id.widget_plan_sub, theme.subTextColor)
                    setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
                    setOnClickPendingIntent(R.id.widget_mic_button, voicePendingIntent)
                }
            }

            CatnipWidgetSize.SIZE_3X3 -> {
                RemoteViews(context.packageName, R.layout.widget_catnip_3x3).apply {
                    setInt(R.id.widget_root, "setBackgroundResource", theme.cardBgRes)
                    setInt(R.id.widget_cat_speech, "setBackgroundResource", theme.speechBgRes)
                    setInt(R.id.widget_mic_button, "setBackgroundResource", theme.micBgRes)
                    val bmp = CatnipWidgetRenderer.renderCatJarBitmap(
                        remainingRatio = ratio,
                        sizePx = 300,
                        drawPercentInsideJar = false
                    )
                    setImageViewBitmap(R.id.widget_cat_image, bmp)
                    setTextViewText(R.id.widget_percent_text, "$pct%")
                    setTextColor(R.id.widget_percent_text, theme.accentColor)
                    setTextViewText(R.id.widget_plan_sub, "${state.account.planTier.badgeShort} • Shared Pool")
                    setTextColor(R.id.widget_plan_sub, theme.subTextColor)
                    setTextViewText(
                        R.id.widget_kpi_line,
                        "🎬 ~${report.totalVideo10sClips} คลิป • 🎨 ~${report.totalImagesRemaining} ภาพ • 📄 ~${ContentAdvisorEngine.formatCompactInt(report.estimatedA4PagesRemaining)} A4"
                    )
                    setTextColor(R.id.widget_kpi_line, theme.kpiTextColor)
                    val latestBotMsg = state.messages.lastOrNull { !it.isUser && it.id != "welcome" }
                    val isFreshVoiceReply = latestBotMsg != null &&
                        (System.currentTimeMillis() - latestBotMsg.timestampMillis) <= 25_000L
                    val isKoStage = ratio < 0.10f
                    val floatComedyCaption = when {
                        ratio >= 0.85f -> "เมาล้นขวดแล้วเหมียว!! 🌿🤪✨"
                        ratio >= 0.35f -> "เคลิ้มกำลังดี~ ปั่นงานต่อ! 😸"
                        ratio >= 0.10f -> "ของเริ่มขาด!! มือสั่นแล้ว! 😿💦"
                        else -> "ไม่ไหวแล้ว catnip หมด... เอื้อๆๆๆ 😵💀"
                    }
                    val speechText = if (isFreshVoiceReply && !latestBotMsg?.text.isNullOrBlank()) {
                        "🐱 ${latestBotMsg!!.text}"
                    } else {
                        floatComedyCaption
                    }
                    val speechColor = if (!isFreshVoiceReply && isKoStage) {
                        if (state.widgetBgStyle == WidgetBgStyle.WHITE) Color.parseColor("#E11D48")
                        else Color.parseColor("#FF5E7E")
                    } else {
                        theme.speechTextColor
                    }
                    setTextViewText(R.id.widget_cat_speech, speechText)
                    setTextColor(R.id.widget_cat_speech, speechColor)
                    setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
                    setOnClickPendingIntent(R.id.widget_mic_button, voicePendingIntent)
                }
            }
        }
    }
}
