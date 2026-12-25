package com.catnip.quota.model

import kotlinx.serialization.Serializable
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
enum class GooglePlanTier(
    val titleTh: String,
    val badgeShort: String,
    val priceHint: String,
    val isWorkspace: Boolean = false
) {
    FREE(
        titleTh = "Free (ไม่มีแพ็กเกจ Google AI)",
        badgeShort = "FREE",
        priceHint = "ฟรี • Auto model • 32K context"
    ),
    AI_PLUS(
        titleTh = "Google AI Plus",
        badgeShort = "AI PLUS",
        priceHint = "$4.99/เดือน • 2x ฟรี • 400 GB"
    ),
    AI_PRO(
        titleTh = "Google AI Pro",
        badgeShort = "AI PRO",
        priceHint = "$19.99/เดือน • 4x ฟรี • 1M ctx • 5 TB"
    ),
    AI_ULTRA_5X(
        titleTh = "Google AI Ultra (5x)",
        badgeShort = "ULTRA 5X",
        priceHint = "$99.99/เดือน • 5x Pro • 20 TB"
    ),
    AI_ULTRA_20X(
        titleTh = "Google AI Ultra (20x)",
        badgeShort = "ULTRA 20X",
        priceHint = "$199.99/เดือน • 20x Pro • 30 TB"
    ),
    WORKSPACE_TEAM_STANDARD(
        titleTh = "Workspace Team Standard",
        badgeShort = "TEAM STD",
        priceHint = "Gemini for Business (~1x Pro)",
        isWorkspace = true
    ),
    WORKSPACE_TEAM_PREMIUM(
        titleTh = "Workspace Team Premium",
        badgeShort = "TEAM PRO",
        priceHint = "Gemini for Business (5x Std)",
        isWorkspace = true
    ),
    WORKSPACE_PAYG(
        titleTh = "Workspace Pay-As-You-Go",
        badgeShort = "WS PAYG",
        priceHint = "คิดตามโทเค็นผ่านเครดิตองค์กร",
        isWorkspace = true
    )
}

@Serializable
enum class ServiceCategory(
    val titleTh: String,
    val shortLabel: String,
    val emoji: String
) {
    GEMINI("Gemini App", "Gemini", "✨"),
    ANTIGRAVITY("Antigravity", "AGY", "🚀"),
    FLOW("Google Flow", "Flow", "🎬"),
    NOTEBOOK_LM("NotebookLM", "NB-LM", "📓"),
    OTHERS("อื่นๆ & Android Studio API", "อื่นๆ/API", "🤖")
}

@Serializable
enum class QuotaWindowType(val labelTh: String, val durationMillis: Long) {
    ROLLING_5H("รีเซ็ตทุก 5 ชม. (ในเพดานรายสัปดาห์)", 5L * 60L * 60L * 1000L),
    DAILY("รีเซ็ตรายวัน", 24L * 60L * 60L * 1000L),
    WEEKLY("รีเซ็ตรายสัปดาห์", 7L * 24L * 60L * 60L * 1000L),
    MONTHLY_CREDITS("เครดิตรายเดือน", 30L * 24L * 60L * 60L * 1000L),
    STORAGE_OR_API("API / พื้นที่ (รายวัน)", 24L * 60L * 60L * 1000L)
}

enum class QuotaHealth {
    ABUNDANT,
    MODERATE,
    LOW,
    DEPLETED,
    LOCKED
}

/**
 * Represents a TRUE underlying quota pool in Google's ecosystem.
 * Multiple models/features inside the same pool (e.g., Antigravity Neon/Carbon/Helium/Hydrogen,
 * or Gemini App Neon/Helium/Images/Deep Research/Veo) share the EXACT SAME used/limit balance!
 */
@Serializable
data class QuotaPool(
    val poolId: String,
    val category: ServiceCategory,
    val titleTh: String,
    val unitNameTh: String, // e.g., "CU", "% Pool", "เครดิต", "คำสั่ง", "req", "ภาพ"
    val usedUnits: Double,
    val limitUnits: Double,
    val windowType: QuotaWindowType,
    val resetEpochMillis: Long,
    val isLockedOnCurrentPlan: Boolean = false,
    val isSharedAcrossModels: Boolean = true,
    val notesTh: String = ""
) {
    val remainingUnits: Double
        get() = if (isLockedOnCurrentPlan) 0.0 else max(0.0, limitUnits - usedUnits)

    val remainingRatio: Float
        get() {
            if (isLockedOnCurrentPlan || limitUnits <= 0.0) return 0f
            return (remainingUnits / limitUnits).toFloat().coerceIn(0f, 1f)
        }

    val remainingPercent: Int
        get() = (remainingRatio * 100f).roundToInt()

    val isUntouched: Boolean
        get() = !isLockedOnCurrentPlan && limitUnits > 0.0 && usedUnits <= 0.001

    val health: QuotaHealth
        get() = when {
            isLockedOnCurrentPlan -> QuotaHealth.LOCKED
            remainingRatio <= 0.001f -> QuotaHealth.DEPLETED
            remainingRatio < 0.25f -> QuotaHealth.LOW
            remainingRatio < 0.65f -> QuotaHealth.MODERATE
            else -> QuotaHealth.ABUNDANT
        }
}

/**
 * A specific model or action view backed by a [QuotaPool] with a defined compute weight
 * ([costPerAction]). Spending 1 action deducts [costPerAction] from its parent [poolId],
 * immediately updating every sibling model sharing that same pool!
 */
@Serializable
data class QuotaBucket(
    val id: String,
    val poolId: String,
    val category: ServiceCategory,
    val subGroup: String,
    val modelName: String,
    val titleTh: String,
    val unitTh: String,
    val costPerAction: Double = 1.0,
    val used: Double,
    val limit: Double,
    val windowType: QuotaWindowType,
    val resetEpochMillis: Long,
    val isLockedOnCurrentPlan: Boolean = false,
    val isSharedPoolMember: Boolean = true,
    val quickStep: Double = 1.0,
    val notesTh: String = ""
) {
    val remaining: Double
        get() = if (isLockedOnCurrentPlan) 0.0 else max(0.0, limit - used)

    val remainingRatio: Float
        get() {
            if (isLockedOnCurrentPlan || limit <= 0.0) return 0f
            return (remaining / limit).toFloat().coerceIn(0f, 1f)
        }

    val remainingPercent: Int
        get() = (remainingRatio * 100f).roundToInt()

    val health: QuotaHealth
        get() = when {
            isLockedOnCurrentPlan -> QuotaHealth.LOCKED
            remainingRatio <= 0.001f -> QuotaHealth.DEPLETED
            remainingRatio < 0.25f -> QuotaHealth.LOW
            remainingRatio < 0.65f -> QuotaHealth.MODERATE
            else -> QuotaHealth.ABUNDANT
        }

    /** Max actions possible if dedicating 100% of the parent pool's remaining balance to this action */
    fun maxActionsFromPool(pool: QuotaPool?): Int {
        if (isLockedOnCurrentPlan || pool == null || pool.isLockedOnCurrentPlan || costPerAction <= 0.0) return 0
        return floor(pool.remainingUnits / costPerAction).toInt().coerceAtLeast(0)
    }
}

@Serializable
data class AccountProfile(
    val email: String = "primary.account@gmail.com",
    val displayName: String = "Primary Google Account",
    val planTier: GooglePlanTier = GooglePlanTier.AI_PRO,
    val aiCreditsRemaining: Int = 1000,
    val aiCreditsMonthlyCap: Int = 1000,
    val storageUsedTb: Double = 1.2,
    val storageLimitTb: Double = 5.0,
    val geminiApiKey: String = "",
    val lastSyncedEpochMillis: Long = System.currentTimeMillis()
)

@Serializable
data class AdvisorMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Serializable
enum class WidgetBgStyle(val labelTh: String) {
    TRANSPARENT("ใส"),
    WHITE("ขาว"),
    BLACK("ดำ")
}

@Serializable
data class QuotaDashboardState(
    val account: AccountProfile = AccountProfile(),
    val pools: List<QuotaPool> = emptyList(),
    val buckets: List<QuotaBucket> = emptyList(),
    val messages: List<AdvisorMessage> = emptyList(),
    val isOverlayRunning: Boolean = false,
    val voiceReadbackEnabled: Boolean = true,
    val autoStartOverlayOnBoot: Boolean = false,
    val widgetBgStyle: WidgetBgStyle = WidgetBgStyle.BLACK
) {
    val activePools: List<QuotaPool>
        get() = pools.filter { !it.isLockedOnCurrentPlan && it.limitUnits > 0.0 }

    val unlockedBuckets: List<QuotaBucket>
        get() = buckets.filter { !it.isLockedOnCurrentPlan && it.limit > 0.0 }

    fun poolById(poolId: String): QuotaPool? = pools.find { it.poolId == poolId }

    /**
     * Overall quota health is averaged across TRUE POOLS (not duplicated across sibling models
     * inside the same pool!).
     */
    val overallRemainingRatio: Float
        get() {
            val active = activePools
            if (active.isEmpty()) return 0f
            return active.map { it.remainingRatio }.average().toFloat().coerceIn(0f, 1f)
        }

    val overallRemainingPercent: Int
        get() = (overallRemainingRatio * 100f).roundToInt()

    fun categoryRatio(category: ServiceCategory): Float {
        val catPools = activePools.filter { it.category == category }
        if (catPools.isEmpty()) return 0f
        return catPools.map { it.remainingRatio }.average().toFloat().coerceIn(0f, 1f)
    }

    fun categoryPercent(category: ServiceCategory): Int =
        (categoryRatio(category) * 100f).roundToInt()

    fun poolsFor(category: ServiceCategory): List<QuotaPool> =
        pools.filter { it.category == category }

    fun bucketsFor(category: ServiceCategory): List<QuotaBucket> =
        buckets.filter { it.category == category }

    val nextResetMillis: Long?
        get() = activePools
            .filter { it.usedUnits > 0.0 }
            .minOfOrNull { it.resetEpochMillis }
            ?: activePools.minOfOrNull { it.resetEpochMillis }
}
