package com.catnip.quota.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.catnip.quota.advisor.VoiceAdvisorResponder
import com.catnip.quota.model.AdvisorMessage
import com.catnip.quota.model.GooglePlanTier
import com.catnip.quota.model.QuotaDashboardState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.quotaDataStore by preferencesDataStore(name = "catnip_quota_store")

class QuotaRepository(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val stateKey = stringPreferencesKey("dashboard_state_v2_pools_json")

    private val _state = MutableStateFlow(createInitialState())
    val state: StateFlow<QuotaDashboardState> = _state.asStateFlow()

    init {
        scope.launch {
            loadPersistedState()
        }
    }

    private fun createInitialState(): QuotaDashboardState {
        val profile = PlanPresets.defaultProfileFor(GooglePlanTier.AI_PRO)
        val (pools, buckets) = PlanPresets.buildPoolsAndBucketsForPlan(profile.planTier, seedDemoUsage = true)
        return QuotaDashboardState(
            account = profile,
            pools = pools,
            buckets = buckets,
            messages = listOf(
                AdvisorMessage(
                    id = "welcome",
                    isUser = false,
                    text = "เหมียวว~ 🌿 ยินดีต้อนรับสู่ Catnip Quota Jar (ระบบคำนวณแบบ Shared Pool แท้)!\n" +
                        "โมเดลใน Pool เดียวกัน (เช่น AGY Neon/Carbon/Helium หรือ Gemini แชต/ภาพ/Veo) จะแชร์โควต้าร่วมกันไม่นับซ้ำ — แตะไมค์ถามได้เลย!"
                )
            )
        )
    }

    private suspend fun loadPersistedState() {
        try {
            val prefs = appContext.quotaDataStore.data.first()
            val raw = prefs[stateKey]
            if (!raw.isNullOrBlank()) {
                val decoded = json.decodeFromString<QuotaDashboardState>(raw)
                val presetPools = PlanPresets.buildPoolsForPlan(decoded.account.planTier, seedDemoUsage = true)
                    .associateBy { it.poolId }
                val migratedPools = if (decoded.pools.isEmpty()) {
                    presetPools.values.toList()
                } else {
                    // Seamlessly attach dual-window secondary caps onto persisted pre-v1.6 pools!
                    decoded.pools.map { p ->
                        val ref = presetPools[p.poolId]
                        if (ref != null && !p.hasSecondaryWindow && ref.hasSecondaryWindow && !p.isLockedOnCurrentPlan) {
                            p.copy(
                                secondaryWindowType = ref.secondaryWindowType,
                                secondaryUsedUnits = ref.secondaryUsedUnits,
                                secondaryLimitUnits = ref.secondaryLimitUnits,
                                secondaryResetEpochMillis = ref.secondaryResetEpochMillis,
                                secondaryLabelTh = ref.secondaryLabelTh,
                                secondaryBurnScale = ref.secondaryBurnScale
                            )
                        } else {
                            p
                        }
                    }
                }
                val migrated = decoded.copy(
                    pools = migratedPools,
                    buckets = PlanPresets.deriveBucketsFromPools(decoded.account.planTier, migratedPools)
                )
                val refreshed = applyAutoWindowResets(migrated)
                _state.value = refreshed.copy(isOverlayRunning = _state.value.isOverlayRunning)
            } else {
                persist(_state.value)
            }
        } catch (_: Exception) {
            persist(_state.value)
        }
    }

    private fun persist(state: QuotaDashboardState) {
        scope.launch {
            try {
                val serialized = json.encodeToString(state.copy(isOverlayRunning = false))
                appContext.quotaDataStore.edit { it[stateKey] = serialized }
            } catch (_: Exception) {
                // Ignore transient disk write failures
            }
        }
    }

    private fun mutateAndSave(transform: (QuotaDashboardState) -> QuotaDashboardState) {
        var updatedState: QuotaDashboardState? = null
        _state.update { current ->
            val refreshed = applyAutoWindowResets(current)
            val next = transform(refreshed)
            val syncedBuckets = PlanPresets.deriveBucketsFromPools(next.account.planTier, next.pools)
            val flowRem = next.poolById(PlanPresets.POOL_FLOW_CREDITS)?.remainingUnits?.toInt()
                ?: next.account.aiCreditsRemaining
            val finalState = next.copy(
                buckets = syncedBuckets,
                account = next.account.copy(aiCreditsRemaining = flowRem)
            )
            updatedState = finalState
            finalState
        }
        updatedState?.let {
            persist(it)
            com.catnip.quota.widget.CatnipWidgetUpdater.updateAllWidgets(appContext, it)
        }
    }

    fun applyAutoWindowResets(
        state: QuotaDashboardState,
        nowMillis: Long = System.currentTimeMillis()
    ): QuotaDashboardState {
        val updatedPools = state.pools.map { p ->
            if (p.isLockedOnCurrentPlan) {
                p
            } else {
                var next = p
                if (next.resetEpochMillis <= nowMillis) {
                    next = next.copy(
                        usedUnits = 0.0,
                        resetEpochMillis = nowMillis + next.windowType.durationMillis
                    )
                }
                if (next.hasSecondaryWindow && next.secondaryResetEpochMillis in 1L..nowMillis) {
                    val secDur = next.secondaryWindowType?.durationMillis ?: (7L * 24L * 60L * 60L * 1000L)
                    next = next.copy(
                        secondaryUsedUnits = 0.0,
                        secondaryResetEpochMillis = nowMillis + secDur
                    )
                }
                next
            }
        }
        return state.copy(
            pools = updatedPools,
            buckets = PlanPresets.deriveBucketsFromPools(state.account.planTier, updatedPools)
        )
    }

    companion object {
        private const val BOOT_PREFS = "catnip_boot_prefs"
        private const val KEY_AUTO_START = "auto_start_overlay_on_boot"

        fun isAutoStartEnabledSync(context: Context): Boolean {
            val prefs = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
            return prefs.getBoolean(KEY_AUTO_START, false)
        }
    }

    fun setOverlayRunning(running: Boolean) {
        _state.update { it.copy(isOverlayRunning = running) }
    }

    fun setVoiceReadbackEnabled(enabled: Boolean) {
        mutateAndSave { it.copy(voiceReadbackEnabled = enabled) }
    }

    fun setAutoStartOverlayOnBoot(enabled: Boolean) {
        appContext.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_START, enabled)
            .apply()
        mutateAndSave { it.copy(autoStartOverlayOnBoot = enabled) }
    }

    fun setWidgetBgStyle(style: com.catnip.quota.model.WidgetBgStyle) {
        mutateAndSave { it.copy(widgetBgStyle = style) }
    }

    fun bindGoogleAccount(email: String, displayName: String = email.substringBefore("@")) {
        mutateAndSave { current ->
            current.copy(
                account = current.account.copy(
                    email = email.trim(),
                    displayName = displayName.trim().ifEmpty { "Primary Account" },
                    lastSyncedEpochMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun selectPlanTier(tier: GooglePlanTier) {
        mutateAndSave { current ->
            val newProfile = PlanPresets.defaultProfileFor(
                tier = tier,
                existingEmail = current.account.email,
                existingName = current.account.displayName,
                existingApiKey = current.account.geminiApiKey
            )
            val (newPools, newBuckets) = PlanPresets.buildPoolsAndBucketsForPlan(tier, seedDemoUsage = true)
            current.copy(
                account = newProfile,
                pools = newPools,
                buckets = newBuckets,
                simulationLabelTh = null,
                realPoolsBackup = null
            )
        }
    }

    fun updateGeminiApiKey(apiKey: String) {
        mutateAndSave { current ->
            current.copy(account = current.account.copy(geminiApiKey = apiKey.trim()))
        }
    }

    /**
     * Deducts usage from the bucket's PARENT SHARED POOL (both primary short window AND
     * secondary weekly/monthly cap when present!), so every sibling model immediately updates together!
     */
    fun adjustBucketUsage(bucketId: String, deltaActions: Double) {
        mutateAndSave { current ->
            val bucket = current.buckets.find { it.id == bucketId } ?: return@mutateAndSave current
            if (bucket.isLockedOnCurrentPlan) return@mutateAndSave current
            val basePools = current.realPoolsBackup ?: current.pools
            val deltaPoolUnits = deltaActions * bucket.costPerAction
            val updatedPools = basePools.map { p ->
                if (p.poolId == bucket.poolId && !p.isLockedOnCurrentPlan) {
                    val nextPrimary = (p.usedUnits + deltaPoolUnits).coerceIn(0.0, p.limitUnits)
                    val nextSecondary = if (p.hasSecondaryWindow) {
                        (p.secondaryUsedUnits + deltaPoolUnits * p.secondaryBurnScale)
                            .coerceIn(0.0, p.secondaryLimitUnits)
                    } else {
                        p.secondaryUsedUnits
                    }
                    p.copy(usedUnits = nextPrimary, secondaryUsedUnits = nextSecondary)
                } else {
                    p
                }
            }
            current.copy(
                pools = updatedPools,
                simulationLabelTh = null,
                realPoolsBackup = null,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }
    }

    fun setBucketRemaining(bucketId: String, remainingActions: Double) {
        mutateAndSave { current ->
            val bucket = current.buckets.find { it.id == bucketId } ?: return@mutateAndSave current
            if (bucket.isLockedOnCurrentPlan) return@mutateAndSave current
            val basePools = current.realPoolsBackup ?: current.pools
            val targetRemainingUnits = if (bucket.unitTh.contains("%")) {
                remainingActions // already a pool percentage (0..100)
            } else {
                remainingActions * bucket.costPerAction
            }
            val updatedPools = basePools.map { p ->
                if (p.poolId == bucket.poolId && !p.isLockedOnCurrentPlan) {
                    val clampedRem = targetRemainingUnits.coerceIn(0.0, p.limitUnits)
                    p.copy(usedUnits = (p.limitUnits - clampedRem).coerceIn(0.0, p.limitUnits))
                } else {
                    p
                }
            }
            current.copy(
                pools = updatedPools,
                simulationLabelTh = null,
                realPoolsBackup = null,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }
    }

    fun setPoolWindowsPercent(
        poolId: String,
        primaryRemainingPercent: Double,
        secondaryRemainingPercent: Double? = null
    ) {
        mutateAndSave { current ->
            val basePools = current.realPoolsBackup ?: current.pools
            val updatedPools = basePools.map { p ->
                if (p.poolId == poolId && !p.isLockedOnCurrentPlan) {
                    val remPrimary = p.limitUnits * (primaryRemainingPercent.coerceIn(0.0, 100.0) / 100.0)
                    val nextPrimaryUsed = (p.limitUnits - remPrimary).coerceIn(0.0, p.limitUnits)
                    val nextSecondaryUsed = if (p.hasSecondaryWindow && secondaryRemainingPercent != null) {
                        val remSec = p.secondaryLimitUnits * (secondaryRemainingPercent.coerceIn(0.0, 100.0) / 100.0)
                        (p.secondaryLimitUnits - remSec).coerceIn(0.0, p.secondaryLimitUnits)
                    } else {
                        p.secondaryUsedUnits
                    }
                    p.copy(usedUnits = nextPrimaryUsed, secondaryUsedUnits = nextSecondaryUsed)
                } else {
                    p
                }
            }
            current.copy(
                pools = updatedPools,
                simulationLabelTh = null,
                realPoolsBackup = null,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }
    }

    fun setPoolRemainingPercent(poolId: String, remainingPercent: Double) {
        setPoolWindowsPercent(poolId, remainingPercent, null)
    }

    /** Non-destructive preview: simulate 100% overflowing catnip without wiping real user quotas! */
    fun simulateFullQuotaMode() {
        mutateAndSave { current ->
            val backup = current.realPoolsBackup ?: current.pools
            val fullPools = backup.map { p ->
                if (p.isLockedOnCurrentPlan) p
                else p.copy(usedUnits = 0.0, secondaryUsedUnits = 0.0)
            }
            current.copy(
                pools = fullPools,
                simulationLabelTh = "จำลองโถเต็ม 100% (เมาล้นขวด 🌿)",
                realPoolsBackup = backup
            )
        }
    }

    /** Non-destructive preview: simulate depleted withdrawal catnip without wiping real user quotas! */
    fun simulateLowQuotaStressMode() {
        mutateAndSave { current ->
            val backup = current.realPoolsBackup ?: current.pools
            val stressedPools = backup.map { p ->
                if (p.isLockedOnCurrentPlan) p
                else {
                    val ratio = when (p.poolId) {
                        PlanPresets.POOL_FLOW_CREDITS, PlanPresets.POOL_AGY_CLAUDE, PlanPresets.POOL_GEMINI_APP -> 0.96
                        else -> 0.93
                    }
                    val secRatio = if (p.poolId == PlanPresets.POOL_AGY_GEMINI) 0.95 else 0.88
                    p.copy(
                        usedUnits = (p.limitUnits * ratio).coerceIn(0.0, p.limitUnits),
                        secondaryUsedUnits = if (p.hasSecondaryWindow) (p.secondaryLimitUnits * secRatio).coerceIn(0.0, p.secondaryLimitUnits) else p.secondaryUsedUnits
                    )
                }
            }
            current.copy(
                pools = stressedPools,
                simulationLabelTh = "จำลองโถใกล้หมด (ของขาด เอื้อๆๆๆ 😵)",
                realPoolsBackup = backup
            )
        }
    }

    /** Immediately restores the user's real live quota status from backup and refreshes windows/widgets! */
    fun restoreRealQuotaStatus() {
        mutateAndSave { current ->
            val restored = current.realPoolsBackup ?: current.pools
            current.copy(
                pools = restored,
                simulationLabelTh = null,
                realPoolsBackup = null,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }
    }

    /** Actually resets real user quotas to fresh 100% (used when a billing cycle truly resets). */
    fun resetAllQuotasFresh() {
        mutateAndSave { current ->
            val (freshPools, freshBuckets) = PlanPresets.buildPoolsAndBucketsForPlan(
                tier = current.account.planTier,
                seedDemoUsage = false
            )
            current.copy(
                pools = freshPools,
                buckets = freshBuckets,
                simulationLabelTh = null,
                realPoolsBackup = null,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }
    }

    /**
     * Imports usage snapshots pasted by the user from Antigravity `/usage`, Gemini Settings > Usage Limits,
     * Flow Credits, NotebookLM, or Android Studio API — supports both primary & weekly/monthly caps!
     */
    fun importUsageText(rawInput: String): String {
        val text = rawInput.trim()
        if (text.isEmpty()) return "ไม่พบข้อมูลสำหรับนำเข้า"

        var updatedCount = 0
        mutateAndSave { current ->
            val pools = (current.realPoolsBackup ?: current.pools).toMutableList()

            fun setPoolPct(poolId: String, pctRemaining: Double, secondary: Boolean = false) {
                val idx = pools.indexOfFirst { it.poolId == poolId }
                if (idx >= 0 && !pools[idx].isLockedOnCurrentPlan) {
                    val p = pools[idx]
                    if (secondary && p.hasSecondaryWindow) {
                        val rem = p.secondaryLimitUnits * (pctRemaining.coerceIn(0.0, 100.0) / 100.0)
                        pools[idx] = p.copy(secondaryUsedUnits = (p.secondaryLimitUnits - rem).coerceIn(0.0, p.secondaryLimitUnits))
                        updatedCount++
                    } else if (!secondary) {
                        val rem = p.limitUnits * (pctRemaining.coerceIn(0.0, 100.0) / 100.0)
                        pools[idx] = p.copy(usedUnits = (p.limitUnits - rem).coerceIn(0.0, p.limitUnits))
                        updatedCount++
                    }
                }
            }

            fun setPoolAbs(poolId: String, absRemaining: Double) {
                val idx = pools.indexOfFirst { it.poolId == poolId }
                if (idx >= 0 && !pools[idx].isLockedOnCurrentPlan) {
                    val p = pools[idx]
                    val rem = absRemaining.coerceIn(0.0, p.limitUnits)
                    pools[idx] = p.copy(usedUnits = (p.limitUnits - rem).coerceIn(0.0, p.limitUnits))
                    updatedCount++
                }
            }

            val rules: List<Pair<Regex, (Double) -> Unit>> = listOf(
                Regex("""(?:agy|antigravity)\s*(?:week|weekly|สัปดาห์)\D{0,10}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_AGY_GEMINI, v, secondary = true) },
                Regex("""(?:claude|opus|sonnet)\s*(?:week|weekly|สัปดาห์)\D{0,10}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_AGY_CLAUDE, v, secondary = true) },
                Regex("""gemini(?:\s*app)?\s*(?:week|weekly|สัปดาห์)\D{0,10}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_GEMINI_APP, v, secondary = true) },
                Regex("""(?:agy|antigravity|neon|carbon|helium)\D{0,18}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_AGY_GEMINI, v) },
                Regex("""(?:claude|opus|sonnet)\D{0,18}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_AGY_CLAUDE, v) },
                Regex("""gemini(?:\s*app)?\D{0,18}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_GEMINI_APP, v) },
                Regex("""notebook\D{0,20}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_NOTEBOOK_LM, v) },
                Regex("""flow\D{0,20}(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> setPoolAbs(PlanPresets.POOL_FLOW_CREDITS, v) },
                Regex("""android\s*studio\D{0,20}(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> setPoolAbs(PlanPresets.POOL_ANDROID_STUDIO, v) },
                Regex("""ai\s*studio\D{0,20}(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> setPoolAbs(PlanPresets.POOL_AI_STUDIO, v) },
                Regex("""whisk\D{0,15}(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> setPoolAbs(PlanPresets.POOL_WHISK, v) }
            )

            rules.forEach { (regex, applyFn) ->
                regex.find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let(applyFn)
            }

            current.copy(
                pools = pools,
                simulationLabelTh = null,
                realPoolsBackup = null,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }

        return if (updatedCount > 0) {
            "ซิงค์ Pool สำเร็จ $updatedCount รายการ! ทุกโมเดลใน Pool เดียวกันอัปเดตตามทันที 🌿"
        } else {
            "ยังจับรูปแบบไม่ได้ ลองเช่น: Gemini 70%, AGY 65%, AGY weekly 80%, Claude 40%, Flow 720"
        }
    }

    suspend fun askAdvisor(question: String): String {
        val userMsg = AdvisorMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = question.trim()
        )
        mutateAndSave { it.copy(messages = (it.messages + userMsg).takeLast(30)) }

        val reply = VoiceAdvisorResponder.answerQuestion(question, _state.value)
        val botMsg = AdvisorMessage(
            id = UUID.randomUUID().toString(),
            isUser = false,
            text = reply
        )
        mutateAndSave { it.copy(messages = (it.messages + botMsg).takeLast(30)) }
        return reply
    }
}
