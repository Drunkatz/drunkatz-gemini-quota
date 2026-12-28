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
enum class QuotaWindowType(
    val labelTh: String,
    val shortLabelTh: String,
    val durationMillis: Long
) {
    ROLLING_5H("รีเซ็ตทุก 5 ชม.", "รอบ 5 ชม.", 5L * 60L * 60L * 1000L),
    DAILY("รีเซ็ตรายวัน", "รายวัน", 24L * 60L * 60L * 1000L),
    WEEKLY("รีเซ็ตรายสัปดาห์", "รายสัปดาห์", 7L * 24L * 60L * 60L * 1000L),
    MONTHLY_CREDITS("เครดิตรายเดือน", "รายเดือน", 30L * 24L * 60L * 60L * 1000L),
    STORAGE_OR_API("API รายวัน", "รายวัน (API)", 24L * 60L * 60L * 1000L)
}

enum class QuotaHealth {
    ABUNDANT,
    MODERATE,
    LOW,
    DEPLETED,
    LOCKED
}

@Serializable
enum class PoolSourceKind(val badgeTh: String, val shortTag: String) {
    LIVE_CLI("🟢 LIVE CLI", "CLI"),
    LIVE_GCP_API("🟢 LIVE GCP", "GCP"),
    EXTENSION("🧩 EXT SYNC", "EXT"),
    UI_ONLY("📋 UI-ONLY", "UI")
}

/**
 * Represents a TRUE underlying quota pool in Google's ecosystem.
 * Supports DUAL simultaneous rate-limit windows per pool (e.g., 5-hour rolling window + Weekly cap,
 * or Daily limit + Monthly cap) plus strict v2.0.0 source ownership badges!
 */
@Serializable
data class QuotaPool(
    val poolId: String,
    val category: ServiceCategory,
    val titleTh: String,
    val unitNameTh: String, // e.g., "CU", "% Pool", "เครดิต", "คำสั่ง", "req", "ภาพ", "RPM"
    val usedUnits: Double,
    val limitUnits: Double,
    val windowType: QuotaWindowType,
    val resetEpochMillis: Long,
    val secondaryWindowType: QuotaWindowType? = null,
    val secondaryUsedUnits: Double = 0.0,
    val secondaryLimitUnits: Double = 0.0,
    val secondaryResetEpochMillis: Long = 0L,
    val secondaryLabelTh: String = "",
    val secondaryBurnScale: Double = 1.0,
    val isLockedOnCurrentPlan: Boolean = false,
    val isSharedAcrossModels: Boolean = true,
    val notesTh: String = "",
    val sourceKind: PoolSourceKind = PoolSourceKind.UI_ONLY,
    val hasVerifiedData: Boolean = false,
    val gcpDetailLine: String = ""
) {
    val displaySourceBadgeTh: String
        get() = if (hasVerifiedData) sourceKind.badgeTh
        else if (sourceKind == PoolSourceKind.UI_ONLY) "📋 UI-ONLY • N/A"
        else "${sourceKind.shortTag} • N/A"

    val hasSecondaryWindow: Boolean
        get() = secondaryWindowType != null && secondaryLimitUnits > 0.0

    val primaryRemainingUnits: Double
        get() = if (isLockedOnCurrentPlan) 0.0 else max(0.0, limitUnits - usedUnits)

    val primaryRemainingRatio: Float
        get() {
            if (isLockedOnCurrentPlan || limitUnits <= 0.0) return 0f
            return (primaryRemainingUnits / limitUnits).toFloat().coerceIn(0f, 1f)
        }

    val primaryRemainingPercent: Int
        get() = (primaryRemainingRatio * 100f).roundToInt()

    val secondaryRemainingUnits: Double
        get() = if (isLockedOnCurrentPlan || !hasSecondaryWindow) 0.0 else max(0.0, secondaryLimitUnits - secondaryUsedUnits)

    val secondaryRemainingRatio: Float
        get() {
            if (isLockedOnCurrentPlan || !hasSecondaryWindow || secondaryLimitUnits <= 0.0) return 1f
            return (secondaryRemainingUnits / secondaryLimitUnits).toFloat().coerceIn(0f, 1f)
        }

    val secondaryRemainingPercent: Int
        get() = (secondaryRemainingRatio * 100f).roundToInt()

    val isSecondaryBottleneck: Boolean
        get() = hasSecondaryWindow && !isLockedOnCurrentPlan && secondaryRemainingRatio < primaryRemainingRatio

    val primaryHealth: QuotaHealth
        get() = healthForRatio(primaryRemainingRatio)

    val secondaryHealth: QuotaHealth
        get() = healthForRatio(secondaryRemainingRatio)

    private fun healthForRatio(r: Float): QuotaHealth = when {
        isLockedOnCurrentPlan -> QuotaHealth.LOCKED
        r <= 0.001f -> QuotaHealth.DEPLETED
        r < 0.25f -> QuotaHealth.LOW
        r < 0.65f -> QuotaHealth.MODERATE
        else -> QuotaHealth.ABUNDANT
    }

    /** Effective remaining ratio: bounded by the tighter of primary (e.g. 5h/daily) & secondary (e.g. weekly/monthly) */
    val remainingRatio: Float
        get() {
            if (isLockedOnCurrentPlan || limitUnits <= 0.0) return 0f
            return if (hasSecondaryWindow) minOf(primaryRemainingRatio, secondaryRemainingRatio)
            else primaryRemainingRatio
        }

    /** Effective usable units right now: capped by both primary and secondary windows */
    val remainingUnits: Double
        get() {
            if (isLockedOnCurrentPlan || limitUnits <= 0.0) return 0.0
            if (!hasSecondaryWindow) return primaryRemainingUnits
            return if (unitNameTh.contains("%")) {
                limitUnits * remainingRatio.toDouble()
            } else {
                minOf(primaryRemainingUnits, secondaryRemainingUnits)
            }
        }

    val remainingPercent: Int
        get() = (remainingRatio * 100f).roundToInt()

    val isUntouched: Boolean
        get() = !isLockedOnCurrentPlan &&
            limitUnits > 0.0 &&
            usedUnits <= 0.001 &&
            (!hasSecondaryWindow || secondaryUsedUnits <= 0.001)

    val health: QuotaHealth
        get() = healthForRatio(remainingRatio)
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
    val gcpProjectId: String = "",
    val gcpAccessToken: String = "",
    val pcLanSyncUrl: String = "",
    val pcLanSyncToken: String = "",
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
    val widgetBgStyle: WidgetBgStyle = WidgetBgStyle.BLACK,
    val simulationLabelTh: String? = null,
    val realPoolsBackup: List<QuotaPool>? = null,
    val syncSourceLabelTh: String = "🟡 โหมดประมาณการ (ยังไม่เชื่อม Google จริง)",
    val lastSyncMessageTh: String = "",
    val hasSyncedRealData: Boolean = false,
    val liveTickEpochMillis: Long = System.currentTimeMillis(),
    val lockScreenNotificationEnabled: Boolean = true,
    val enabledPoolIds: Set<String> = emptySet()
) {
    val isSimulationActive: Boolean
        get() = simulationLabelTh != null && realPoolsBackup != null

    val isLiveConnected: Boolean
        get() = hasSyncedRealData && syncSourceLabelTh.contains("🟢")

    fun isPoolEnabled(poolId: String): Boolean =
        enabledPoolIds.isEmpty() || poolId in enabledPoolIds

    val activePools: List<QuotaPool>
        get() = pools.filter { !it.isLockedOnCurrentPlan && it.limitUnits > 0.0 && isPoolEnabled(it.poolId) }

    val unlockedBuckets: List<QuotaBucket>
        get() = buckets.filter { !it.isLockedOnCurrentPlan && it.limit > 0.0 && isPoolEnabled(it.poolId) }

    val enabledCategories: List<ServiceCategory>
        get() {
            val enabledSet = pools.filter { isPoolEnabled(it.poolId) }.map { it.category }.toSet()
            return ServiceCategory.entries.filter { it in enabledSet }
        }

    fun poolById(poolId: String): QuotaPool? = pools.find { it.poolId == poolId }

    fun enabledPoolById(poolId: String): QuotaPool? =
        if (isPoolEnabled(poolId)) pools.find { it.poolId == poolId } else null

    /**
     * Overall quota health is averaged across TRUE POOLS the user enabled (not duplicated across
     * sibling models inside the same pool, and excluding unchecked pools!).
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
        pools.filter { it.category == category && isPoolEnabled(it.poolId) }

    fun bucketsFor(category: ServiceCategory): List<QuotaBucket> =
        buckets.filter { it.category == category && isPoolEnabled(it.poolId) }

    val nextResetMillis: Long?
        get() = activePools
            .filter { it.usedUnits > 0.0 }
            .minOfOrNull { it.resetEpochMillis }
            ?: activePools.minOfOrNull { it.resetEpochMillis }
}
