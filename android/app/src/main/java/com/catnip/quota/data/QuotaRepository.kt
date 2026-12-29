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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

private val Context.quotaDataStore by preferencesDataStore(name = "catnip_quota_store")

class QuotaRepository(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val stateKey = stringPreferencesKey("dashboard_state_v2_pools_json")
    private val widgetMirrorPrefs by lazy {
        appContext.getSharedPreferences(WIDGET_MIRROR_PREFS, Context.MODE_PRIVATE)
    }

    private val _state = MutableStateFlow(loadMirrorOrInitialState())
    val state: StateFlow<QuotaDashboardState> = _state.asStateFlow()

    init {
        scope.launch {
            loadPersistedState()
        }
        startRealtimeTicker()
    }

    private fun decodeAndMigrate(raw: String): QuotaDashboardState? {
        return try {
            val decoded = json.decodeFromString<QuotaDashboardState>(raw)
            val presetPools = PlanPresets.buildPoolsForPlan(decoded.account.planTier, seedDemoUsage = true)
                .associateBy { it.poolId }
            val migratedPools = if (decoded.pools.isEmpty()) {
                presetPools.values.toList()
            } else {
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
            applyAutoWindowResets(migrated)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Reads the synchronous SharedPreferences mirror immediately on cold start so Home Screen
     * Widgets NEVER flash stale initial demo percentages after process restart or reboot!
     */
    private fun loadMirrorOrInitialState(): QuotaDashboardState {
        try {
            val mirrorRaw = widgetMirrorPrefs.getString(KEY_MIRROR_JSON, null)
            if (!mirrorRaw.isNullOrBlank()) {
                decodeAndMigrate(mirrorRaw)?.let { return it }
            }
        } catch (_: Exception) {
            // Fall back to fresh initial state
        }
        return createInitialState()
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
                    text = "เหมียวว~ 🌿 ยินดีต้อนรับสู่ Catnip Quota Jar v1.7 (Realtime Live Sync + Shared Pool 2 ชั้น)!\n" +
                        "แตะ \"🌐 เชื่อมต่อบัญชี Google จริง\" ครั้งเดียวเพื่อดึงเครดิตและโควต้าจริงแบบเรียลไทม์ — หรือแตะไมค์คุยได้เลย!"
                )
            )
        )
    }

    private fun startRealtimeTicker() {
        scope.launch {
            var lastWidgetPct = _state.value.overallRemainingPercent
            var lastWidgetMinute = System.currentTimeMillis() / 60_000L
            while (isActive) {
                delay(15_000L)
                val now = System.currentTimeMillis()
                var anyReset = false
                var latest: QuotaDashboardState? = null
                _state.update { current ->
                    val afterReset = applyAutoWindowResets(current, now)
                    if (afterReset.pools != current.pools) {
                        anyReset = true
                    }
                    val ticked = afterReset.copy(liveTickEpochMillis = now)
                    latest = ticked
                    ticked
                }
                latest?.let { st ->
                    if (anyReset) {
                        persist(st)
                    }
                    val curMinute = now / 60_000L
                    if (anyReset || st.overallRemainingPercent != lastWidgetPct || curMinute != lastWidgetMinute) {
                        lastWidgetPct = st.overallRemainingPercent
                        lastWidgetMinute = curMinute
                        com.catnip.quota.widget.CatnipWidgetUpdater.updateAllWidgets(appContext, st)
                        com.catnip.quota.notification.CatnipLockNotificationManager.syncLockScreenNotification(appContext, st)
                    }
                }
            }
        }
    }

    private suspend fun loadPersistedState() {
        try {
            val prefs = appContext.quotaDataStore.data.first()
            val raw = prefs[stateKey]
            if (!raw.isNullOrBlank()) {
                val refreshed = decodeAndMigrate(raw)
                if (refreshed != null) {
                    val synced = refreshed.copy(
                        isOverlayRunning = _state.value.isOverlayRunning,
                        liveTickEpochMillis = System.currentTimeMillis()
                    )
                    _state.value = synced
                    writeMirrorSync(synced)
                    com.catnip.quota.widget.CatnipWidgetUpdater.updateAllWidgets(appContext, synced)
                    com.catnip.quota.notification.CatnipLockNotificationManager.syncLockScreenNotification(appContext, synced)
                }
            } else {
                persist(_state.value)
                com.catnip.quota.notification.CatnipLockNotificationManager.syncLockScreenNotification(appContext, _state.value)
            }
        } catch (_: Exception) {
            persist(_state.value)
        }
    }

    private fun writeMirrorSync(state: QuotaDashboardState) {
        try {
            val serialized = json.encodeToString(state.copy(isOverlayRunning = false))
            widgetMirrorPrefs.edit().putString(KEY_MIRROR_JSON, serialized).apply()
        } catch (_: Exception) {
            // Ignore transient disk write failures
        }
    }

    private fun persist(state: QuotaDashboardState) {
        writeMirrorSync(state)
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
        val now = System.currentTimeMillis()
        _state.update { current ->
            val refreshed = applyAutoWindowResets(current, now)
            val next = transform(refreshed)
            val syncedBuckets = PlanPresets.deriveBucketsFromPools(next.account.planTier, next.pools)
            val flowRem = next.poolById(PlanPresets.POOL_FLOW_CREDITS)?.remainingUnits?.toInt()
                ?: next.account.aiCreditsRemaining
            val finalState = next.copy(
                buckets = syncedBuckets,
                liveTickEpochMillis = now,
                account = next.account.copy(aiCreditsRemaining = flowRem)
            )
            updatedState = finalState
            finalState
        }
        updatedState?.let {
            persist(it)
            com.catnip.quota.widget.CatnipWidgetUpdater.updateAllWidgets(appContext, it)
            com.catnip.quota.notification.CatnipLockNotificationManager.syncLockScreenNotification(appContext, it)
        }
    }

    fun applyAutoWindowResets(
        state: QuotaDashboardState,
        nowMillis: Long = System.currentTimeMillis()
    ): QuotaDashboardState {
        fun resetList(list: List<com.catnip.quota.model.QuotaPool>): List<com.catnip.quota.model.QuotaPool> =
            list.map { p ->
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

        val updatedPools = resetList(state.pools)
        val updatedBackup = state.realPoolsBackup?.let { resetList(it) }
        return state.copy(
            pools = updatedPools,
            realPoolsBackup = updatedBackup,
            buckets = PlanPresets.deriveBucketsFromPools(state.account.planTier, updatedPools)
        )
    }

    companion object {
        private const val BOOT_PREFS = "catnip_boot_prefs"
        private const val KEY_AUTO_START = "auto_start_overlay_on_boot"
        private const val WIDGET_MIRROR_PREFS = "catnip_widget_mirror"
        private const val KEY_MIRROR_JSON = "mirror_state_v2_json"

        fun isAutoStartEnabledSync(context: Context): Boolean {
            val prefs = context.getSharedPreferences(BOOT_PREFS, Context.MODE_PRIVATE)
            return prefs.getBoolean(KEY_AUTO_START, false)
        }

        fun formatElapsedThai(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            if (epochMillis <= 0L) return "ยังไม่เคยซิงค์"
            val diffSec = ((nowMillis - epochMillis) / 1000L).coerceAtLeast(0L)
            return when {
                diffSec < 10L -> "เมื่อสักครู่"
                diffSec < 60L -> "$diffSec วิที่แล้ว"
                diffSec < 3600L -> "${diffSec / 60L} นาทีที่แล้ว"
                diffSec < 86_400L -> "${diffSec / 3600L} ชม.ที่แล้ว"
                else -> "${diffSec / 86_400L} วันที่แล้ว"
            }
        }
    }

    fun setOverlayRunning(running: Boolean) {
        _state.update { it.copy(isOverlayRunning = running) }
        com.catnip.quota.notification.CatnipLockNotificationManager.syncLockScreenNotification(appContext, _state.value)
    }

    fun setLockScreenNotificationEnabled(enabled: Boolean) {
        mutateAndSave { it.copy(lockScreenNotificationEnabled = enabled) }
    }

    fun togglePoolEnabled(poolId: String) {
        mutateAndSave { current ->
            val allIds = current.pools.map { it.poolId }.toSet()
            val cur = if (current.enabledPoolIds.isEmpty()) allIds else current.enabledPoolIds
            val next = if (poolId in cur) {
                if (cur.size <= 1) cur else cur - poolId
            } else {
                cur + poolId
            }
            current.copy(enabledPoolIds = if (next.size >= allIds.size) emptySet() else next)
        }
    }

    fun setEnabledPoolPreset(coreOnly: Boolean) {
        mutateAndSave { current ->
            val next = if (coreOnly) {
                setOf(
                    PlanPresets.POOL_GEMINI_APP,
                    PlanPresets.POOL_AGY_GEMINI,
                    PlanPresets.POOL_AGY_CLAUDE,
                    PlanPresets.POOL_FLOW_CREDITS
                )
            } else {
                emptySet()
            }
            current.copy(enabledPoolIds = next)
        }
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

    fun parseResetDurationMillis(text: String): Long? {
        val m = Regex(
            """(?:resets?\s+in|รีเซ็ต(?:ใน)?)\s*(?:(\d+)\s*(?:d|day|days|วัน))?\s*(?:(\d+)\s*(?:h|hr|hrs|hour|hours|ชม\.?))?\s*(?:(\d+)\s*(?:m|min|mins|minute|minutes|นาที))?""",
            RegexOption.IGNORE_CASE
        ).find(text) ?: return null
        val days = m.groupValues[1].toLongOrNull() ?: 0L
        val hrs = m.groupValues[2].toLongOrNull() ?: 0L
        val mins = m.groupValues[3].toLongOrNull() ?: 0L
        val total = ((days * 24L + hrs) * 60L + mins) * 60_000L
        return if (total > 0L) total else null
    }

    /**
     * Imports usage snapshots pasted by the user OR automatically scraped from Live Google WebView
     * (`one.google.com/ai/credits`, Flow, Antigravity, Gemini, NotebookLM, AI Studio) — supports
     * both primary & weekly/monthly caps, real reset timers, and 429 limit-reached banners!
     */
    fun importUsageText(
        rawInput: String,
        sourceUrl: String = "",
        sourceLabelTh: String = "✏️ ซิงค์จากข้อความ"
    ): String {
        val text = rawInput.trim()
        if (text.isEmpty()) return "ไม่พบข้อมูลสำหรับนำเข้า"

        val urlLow = sourceUrl.lowercase()
        if (Regex("""/ai/credits(?:/|\?|$)|/docs/|/about/|/terms""", RegexOption.IGNORE_CASE).containsMatchIn(urlLow)) {
            return "หน้านี้เป็นหน้าซื้อเครดิต/เอกสาร — กรุณาใช้ one.google.com/ai/activity, flow.google.com หรือ antigravity.google ครับ"
        }

        val now = System.currentTimeMillis()
        var updatedCount = 0
        val updatedSummary = mutableListOf<String>()

        mutateAndSave { current ->
            val pools = (current.realPoolsBackup ?: current.pools).toMutableList()

            fun setPoolPct(poolId: String, pctRemaining: Double, secondary: Boolean = false, label: String = "") {
                val idx = pools.indexOfFirst { it.poolId == poolId }
                if (idx >= 0 && !pools[idx].isLockedOnCurrentPlan) {
                    val p = pools[idx]
                    val clamped = pctRemaining.coerceIn(0.0, 100.0)
                    if (secondary && p.hasSecondaryWindow) {
                        val rem = p.secondaryLimitUnits * (clamped / 100.0)
                        pools[idx] = p.copy(secondaryUsedUnits = (p.secondaryLimitUnits - rem).coerceIn(0.0, p.secondaryLimitUnits))
                        updatedCount++
                        updatedSummary.add("${label.ifEmpty { poolId }} (รอง) ${clamped.toInt()}%")
                    } else if (!secondary) {
                        val rem = p.limitUnits * (clamped / 100.0)
                        pools[idx] = p.copy(usedUnits = (p.limitUnits - rem).coerceIn(0.0, p.limitUnits))
                        updatedCount++
                        updatedSummary.add("${label.ifEmpty { poolId }} ${clamped.toInt()}%")
                    }
                }
            }

            fun setPoolAbs(poolId: String, absRemaining: Double, label: String = "", capOverride: Double? = null) {
                val idx = pools.indexOfFirst { it.poolId == poolId }
                if (idx >= 0 && !pools[idx].isLockedOnCurrentPlan) {
                    var p = pools[idx]
                    if (capOverride != null && capOverride >= absRemaining && capOverride >= 50.0) {
                        p = p.copy(limitUnits = capOverride)
                    }
                    val rem = absRemaining.coerceIn(0.0, p.limitUnits)
                    pools[idx] = p.copy(usedUnits = (p.limitUnits - rem).coerceIn(0.0, p.limitUnits))
                    updatedCount++
                    updatedSummary.add("${label.ifEmpty { poolId }} ${rem.toInt()}/${p.limitUnits.toInt()}")
                }
            }

            fun setReset(poolId: String, msFromNow: Long, secondary: Boolean) {
                val idx = pools.indexOfFirst { it.poolId == poolId }
                if (idx >= 0 && !pools[idx].isLockedOnCurrentPlan) {
                    val p = pools[idx]
                    pools[idx] = if (secondary && p.hasSecondaryWindow) {
                        p.copy(secondaryResetEpochMillis = now + msFromNow)
                    } else {
                        p.copy(resetEpochMillis = now + msFromNow)
                    }
                }
            }

            // 0. Exact NotebookLM EylDcb RPC payload ({ notebooklmWindows: [{type:1|2, remainingPercent, resetAtEpochSec}] })
            if (text.startsWith("{") && text.contains("notebooklmWindows")) {
                runCatching {
                    val rootObj = org.json.JSONObject(text)
                    val arr = rootObj.optJSONArray("notebooklmWindows")
                    if (arr != null && arr.length() > 0) {
                        for (i in 0 until arr.length()) {
                            val w = arr.optJSONObject(i) ?: continue
                            val pct = if (w.has("remainingPercent")) w.optDouble("remainingPercent") else continue
                            val isWeekly = w.optInt("type", 1) == 2
                            setPoolPct(PlanPresets.POOL_NOTEBOOK_LM, pct, secondary = isWeekly, label = "NotebookLM")
                            val rstSec = w.optLong("resetAtEpochSec", 0L)
                            if (rstSec > 0L) {
                                val deltaMs = rstSec * 1000L - now
                                if (deltaMs > 0L) setReset(PlanPresets.POOL_NOTEBOOK_LM, deltaMs, secondary = isWeekly)
                            }
                        }
                        val idxNb = pools.indexOfFirst { it.poolId == PlanPresets.POOL_NOTEBOOK_LM }
                        if (idxNb >= 0) {
                            pools[idxNb] = pools[idxNb].copy(
                                sourceKind = com.catnip.quota.model.PoolSourceKind.EXTENSION,
                                hasVerifiedData = true
                            )
                        }
                    }
                }
            }

            // 1. Real Google One AI Activity / Flow AI Credits patterns (ignore store/marketing text!)
            val marketingRegex = Regex("""buy|purchase|get more|top up|per month|/mo\b|subscribe|upgrade|ซื้อ|เติมเครดิต|ต่อเดือน""", RegexOption.IGNORE_CASE)
            val creditSlash = Regex("""([\d,]+)\s*(?:/|of|จาก)\s*([\d,]+)\s*(?:ai\s*)?(?:credits?|เครดิต)""", RegexOption.IGNORE_CASE).find(text)
            if (creditSlash != null) {
                val ctx = text.substring(maxOf(0, creditSlash.range.first - 30), minOf(text.length, creditSlash.range.last + 40))
                if (!marketingRegex.containsMatchIn(ctx)) {
                    val rem = creditSlash.groupValues[1].replace(",", "").toDoubleOrNull()
                    val cap = creditSlash.groupValues[2].replace(",", "").toDoubleOrNull()
                    if (rem != null && cap != null && cap >= 50.0) {
                        setPoolAbs(PlanPresets.POOL_FLOW_CREDITS, rem, "Flow Credits", cap)
                    }
                }
            } else if (urlLow.contains("one.google.com/ai/activity") || urlLow.contains("flow.google.com") || urlLow.contains("labs.google") || Regex("""(?:remaining|available|left|balance|คงเหลือ|เหลือ)\D{0,20}(?:ai\s*)?(?:credits?|เครดิต)|(?:ai\s*)?(?:credits?|เครดิต)\s*(?:remaining|available|left|balance|คงเหลือ)""", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                val single = Regex("""(?:remaining|left|available|balance|เหลือ|คงเหลือ)\D{0,18}([\d,]+)\s*(?:ai\s*)?(?:credits?|เครดิต)""", RegexOption.IGNORE_CASE).find(text)
                    ?: Regex("""([\d,]+)\s*(?:ai\s*)?(?:credits?|เครดิต)\s*(?:remaining|left|available|คงเหลือ)""", RegexOption.IGNORE_CASE).find(text)
                if (single != null) {
                    val ctx = text.substring(maxOf(0, single.range.first - 25), minOf(text.length, single.range.last + 40))
                    val rem = single.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                    if (!marketingRegex.containsMatchIn(ctx) && rem != null && rem <= 100_000.0) {
                        setPoolAbs(PlanPresets.POOL_FLOW_CREDITS, rem, "Flow Credits")
                    }
                }
            }

            // 1.5 Real Antigravity Quota UI block parser!
            var parsedAgyFromBlock = false
            fun parseDualWindowBlock(blockText: String, poolId: String, label: String): Boolean {
                if (blockText.isBlank()) return false
                var hit = false
                val wkMatch = Regex("""(?:weekly|7-?day|สัปดาห์)\s*(?:limit|cap|quota|เพดาน)?""", RegexOption.IGNORE_CASE).find(blockText)
                val h5Match = Regex("""(?:5-?\s*h(?:our)?s?|รอบ\s*5\s*ชม\.?)\s*(?:limit|cap|quota|window)?""", RegexOption.IGNORE_CASE).find(blockText)
                val idxWk = wkMatch?.range?.first ?: -1
                val idx5h = h5Match?.range?.first ?: -1

                fun sliceBetween(startIdx: Int, otherIdx: Int): String {
                    if (startIdx < 0) return ""
                    val endIdx = if (otherIdx > startIdx) otherIdx else minOf(blockText.length, startIdx + 180)
                    return blockText.substring(startIdx, endIdx)
                }

                val wkSlice = sliceBetween(idxWk, idx5h)
                val h5Slice = sliceBetween(idx5h, idxWk)

                if (wkSlice.isNotEmpty()) {
                    Regex("""(\d+(?:\.\d+)?)\s*%""").find(wkSlice)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let {
                        setPoolPct(poolId, it, secondary = true, label = label)
                        hit = true
                    }
                    parseResetDurationMillis(wkSlice)?.let { setReset(poolId, it, secondary = true) }
                }
                if (h5Slice.isNotEmpty()) {
                    Regex("""(\d+(?:\.\d+)?)\s*%""").find(h5Slice)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let {
                        setPoolPct(poolId, it, secondary = false, label = label)
                        hit = true
                    }
                    parseResetDurationMillis(h5Slice)?.let { setReset(poolId, it, secondary = false) }
                }
                return hit
            }

            val hasAgyDualLabels = Regex("""(?:weekly\s*limit|5-?\s*h(?:our)?s?\s*limit)""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            if (hasAgyDualLabels || urlLow.contains("antigravity")) {
                val gemHdr = Regex("""(?:gemini\s*models?|google\s*models?)""", RegexOption.IGNORE_CASE).find(text)
                val claudeHdr = Regex("""(?:claude\s*models?|anthropic\s*models?|partner\s*models?|third-?party\s*models?)""", RegexOption.IGNORE_CASE).find(text)
                val idxGem = gemHdr?.range?.first ?: -1
                val idxCl = claudeHdr?.range?.first ?: -1

                if (idxGem >= 0) {
                    val endGem = if (idxCl > idxGem) idxCl else minOf(text.length, idxGem + 420)
                    if (parseDualWindowBlock(text.substring(idxGem, endGem), PlanPresets.POOL_AGY_GEMINI, "AGY Google")) {
                        parsedAgyFromBlock = true
                    }
                }
                if (idxCl >= 0) {
                    val endCl = if (idxGem > idxCl) idxGem else minOf(text.length, idxCl + 420)
                    if (parseDualWindowBlock(text.substring(idxCl, endCl), PlanPresets.POOL_AGY_CLAUDE, "AGY Claude")) {
                        parsedAgyFromBlock = true
                    }
                }
                if (!parsedAgyFromBlock && hasAgyDualLabels) {
                    if (parseDualWindowBlock(text, PlanPresets.POOL_AGY_GEMINI, "AGY Google")) {
                        parsedAgyFromBlock = true
                    }
                }
            }

            // 2. Standard & real-world Dashboard / CLI `/usage` patterns
            val rules: List<Pair<Regex, (Double) -> Unit>> = listOf(
                Regex("""(?:agy|antigravity|google\s*models?)\s*(?:week|weekly|7-?day|สัปดาห์)\D{0,14}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> if (!parsedAgyFromBlock) setPoolPct(PlanPresets.POOL_AGY_GEMINI, v, secondary = true, label = "AGY Google") },
                Regex("""(?:claude|opus|sonnet)\s*(?:week|weekly|7-?day|สัปดาห์)\D{0,14}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> if (updatedSummary.none { it.startsWith("AGY Claude (รอง)") }) setPoolPct(PlanPresets.POOL_AGY_CLAUDE, v, secondary = true, label = "AGY Claude") },
                Regex("""gemini(?:\s*app)?\s*(?:week|weekly|7-?day|สัปดาห์)\D{0,14}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> if (!parsedAgyFromBlock) setPoolPct(PlanPresets.POOL_GEMINI_APP, v, secondary = true, label = "Gemini App") },
                Regex("""(?:agy|antigravity|neon|carbon|helium)\D{0,22}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> if (!parsedAgyFromBlock) setPoolPct(PlanPresets.POOL_AGY_GEMINI, v, label = "AGY Google") },
                Regex("""(?:claude|opus|sonnet)(?!\s*models?\s*(?:weekly|5h))\D{0,22}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> if (updatedSummary.none { it.startsWith("AGY Claude ") }) setPoolPct(PlanPresets.POOL_AGY_CLAUDE, v, label = "AGY Claude") },
                Regex("""gemini(?:\s*app)?(?!\s*models?)\D{0,22}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> if (!parsedAgyFromBlock) setPoolPct(PlanPresets.POOL_GEMINI_APP, v, label = "Gemini App") },
                Regex("""notebook(?:\s*lm)?\D{0,22}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE) to { v -> setPoolPct(PlanPresets.POOL_NOTEBOOK_LM, v, label = "NotebookLM") },
                Regex("""flow\D{0,20}([\d,]+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> if (updatedSummary.none { it.startsWith("Flow") }) setPoolAbs(PlanPresets.POOL_FLOW_CREDITS, v, "Flow Credits") },
                Regex("""android\s*studio\D{0,20}([\d,]+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> setPoolAbs(PlanPresets.POOL_ANDROID_STUDIO, v, "Android Studio") },
                Regex("""ai\s*studio\D{0,20}([\d,]+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> setPoolAbs(PlanPresets.POOL_AI_STUDIO, v, "AI Studio") },
                Regex("""whisk\D{0,15}([\d,]+(?:\.\d+)?)""", RegexOption.IGNORE_CASE) to { v -> setPoolAbs(PlanPresets.POOL_WHISK, v, "Whisk") }
            )

            rules.forEach { (regex, applyFn) ->
                regex.find(text)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()?.let(applyFn)
            }

            // 3. Context-aware Antigravity page fallback
            if (urlLow.contains("antigravity") && updatedSummary.none { it.startsWith("AGY") }) {
                Regex("""(?:5-?h|5\s*hour|session|รอบ\s*5)\D{0,20}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE)
                    .find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let {
                        setPoolPct(PlanPresets.POOL_AGY_GEMINI, it, secondary = false, label = "AGY Google")
                    }
                Regex("""(?:weekly|7-?day|สัปดาห์)\D{0,20}(\d+(?:\.\d+)?)\s*%""", RegexOption.IGNORE_CASE)
                    .find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let {
                        setPoolPct(PlanPresets.POOL_AGY_GEMINI, it, secondary = true, label = "AGY Google")
                    }
            }

            // 4. Detect live rate-limit exhaustion messages
            val exhausted = Regex(
                """(?:reached\s+your\s+limit|quota\s+exceeded|rate\s+limit\s+exceeded|resource_exhausted|429\s+too\s+many|ถึงขีดจำกัดแล้ว|โควต้าหมด)""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(text)
            if (exhausted) {
                when {
                    urlLow.contains("gemini.google.com") -> setPoolPct(PlanPresets.POOL_GEMINI_APP, 0.0, false, "Gemini App (ถึงลิมิต)")
                    urlLow.contains("antigravity") -> setPoolPct(PlanPresets.POOL_AGY_GEMINI, 0.0, false, "AGY Google (ถึงลิมิต)")
                    urlLow.contains("notebooklm") -> setPoolPct(PlanPresets.POOL_NOTEBOOK_LM, 0.0, false, "NotebookLM (ถึงลิมิต)")
                    urlLow.contains("aistudio") -> setPoolPct(PlanPresets.POOL_AI_STUDIO, 0.0, false, "AI Studio (429)")
                }
            }

            // 5. Real reset countdown timer extraction ("Resets in 3h 24m")
            if (!parsedAgyFromBlock) {
                val resetMs = parseResetDurationMillis(text)
                if (resetMs != null) {
                    val isLong = resetMs > 24L * 60L * 60L * 1000L
                    if (urlLow.contains("antigravity") || Regex("""agy|antigravity""", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                        setReset(PlanPresets.POOL_AGY_GEMINI, resetMs, isLong)
                    }
                    if (urlLow.contains("gemini.google.com") || Regex("""gemini""", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                        setReset(PlanPresets.POOL_GEMINI_APP, resetMs, isLong)
                    }
                    if (urlLow.contains("notebooklm")) {
                        setReset(PlanPresets.POOL_NOTEBOOK_LM, resetMs, isLong)
                    }
                }
            }

            if (updatedCount > 0) {
                current.copy(
                    pools = pools,
                    simulationLabelTh = null,
                    realPoolsBackup = null,
                    syncSourceLabelTh = sourceLabelTh,
                    lastSyncMessageTh = "✅ อัปเดตสดแล้ว: ${updatedSummary.take(3).joinToString(", ")}",
                    hasSyncedRealData = true,
                    account = current.account.copy(lastSyncedEpochMillis = now)
                )
            } else {
                current
            }
        }

        return if (updatedCount > 0) {
            "ซิงค์ Pool สำเร็จ $updatedCount รายการ (${updatedSummary.take(3).joinToString(", ")})! 🌿"
        } else {
            "ยังจับรูปแบบไม่ได้ ลองเช่น: Gemini 70%, AGY 65%, AGY weekly 80%, Claude 40%, Flow 720"
        }
    }

    /**
     * Real-time lightweight Gemini / AI Studio API probe (0 token cost) + window auto-reset + Widget sync!
     */
    suspend fun refreshRealtimeNow(): String = withContext(Dispatchers.IO) {
        val apiKey = _state.value.account.geminiApiKey.trim()
        var apiSummary = ""
        var apiOk = false
        var apiExhausted = false

        if (apiKey.isNotEmpty()) {
            val started = System.currentTimeMillis()
            try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1&key=${URLEncoder.encode(apiKey, "UTF-8")}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                }
                val code = conn.responseCode
                val body = try {
                    (if (code in 200..299) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText().take(800) }.orEmpty()
                } catch (_: Exception) {
                    ""
                } finally {
                    conn.disconnect()
                }
                val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                apiOk = code in 200..299
                apiExhausted = code == 429 || body.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
                apiSummary = when {
                    apiExhausted -> "⚠️ AI Studio API ติด 429 (โควต้าเต็ม)"
                    apiOk -> "🟢 Gemini API สด OK (${latency}ms)"
                    else -> "⚠️ Gemini API HTTP $code (เช็กคีย์)"
                }
            } catch (_: Exception) {
                apiSummary = "⚠️ เชื่อมต่อ Gemini API ไม่ได้ (เช็กอินเทอร์เน็ต)"
            }
        }

        val now = System.currentTimeMillis()
        mutateAndSave { current ->
            val basePools = (current.realPoolsBackup ?: current.pools).map { p ->
                if (apiExhausted && p.poolId == PlanPresets.POOL_AI_STUDIO && !p.isLockedOnCurrentPlan) {
                    p.copy(usedUnits = p.limitUnits)
                } else {
                    p
                }
            }
            val nextSource = when {
                apiOk || apiExhausted -> "🟢 LIVE • Gemini API + ตัวนับเวลารีเซ็ต"
                current.hasSyncedRealData -> current.syncSourceLabelTh
                else -> "🟡 รีเฟรชตัวนับเวลาแล้ว (กดเชื่อม Google จริงเพื่อดึงเครดิตสด)"
            }
            val msg = if (apiSummary.isNotEmpty()) apiSummary else "🔄 รีเฟรชโควต้า & ตัวนับเวลารีเซ็ตและ Widget แล้ว!"
            current.copy(
                pools = basePools,
                syncSourceLabelTh = nextSource,
                lastSyncMessageTh = msg,
                hasSyncedRealData = current.hasSyncedRealData || apiOk || apiExhausted,
                account = current.account.copy(lastSyncedEpochMillis = now)
            )
        }
        if (apiSummary.isNotEmpty()) apiSummary else "🔄 รีเฟรชสถานะโควต้า + Widget เรียบร้อย!"
    }

    fun saveV2SyncConfig(
        gcpProjectId: String,
        gcpAccessToken: String,
        pcLanSyncUrl: String,
        pcLanSyncToken: String
    ) {
        mutateAndSave { current ->
            current.copy(
                account = current.account.copy(
                    gcpProjectId = gcpProjectId.trim(),
                    gcpAccessToken = gcpAccessToken.trim(),
                    pcLanSyncUrl = pcLanSyncUrl.trim(),
                    pcLanSyncToken = pcLanSyncToken.trim()
                )
            )
        }
    }

    suspend fun syncFromPcLan(): String = withContext(Dispatchers.IO) {
        val acct = _state.value.account
        val res = com.catnip.quota.sync.PcLanSyncClient.fetchSnapshot(acct.pcLanSyncUrl, acct.pcLanSyncToken)
        if (!res.ok) {
            mutateAndSave { it.copy(lastSyncMessageTh = "⚠️ ${res.error}") }
            return@withContext "⚠️ ${res.error}"
        }
        val byId = res.pools.associateBy { it.poolId }
        var applied = 0
        mutateAndSave { current ->
            val updatedPools = (current.realPoolsBackup ?: current.pools).map { p ->
                val snap = byId[p.poolId] ?: return@map p
                if (p.isLockedOnCurrentPlan || !snap.hasVerifiedData) return@map p
                val kind = runCatching { com.catnip.quota.model.PoolSourceKind.valueOf(snap.sourceKind) }
                    .getOrDefault(p.sourceKind)
                val rem1 = p.limitUnits * (snap.primaryPct.coerceIn(0.0, 100.0) / 100.0)
                val secUsed = if (p.hasSecondaryWindow && snap.secondaryPct != null) {
                    val rem2 = p.secondaryLimitUnits * (snap.secondaryPct.coerceIn(0.0, 100.0) / 100.0)
                    (p.secondaryLimitUnits - rem2).coerceIn(0.0, p.secondaryLimitUnits)
                } else {
                    p.secondaryUsedUnits
                }
                applied++
                p.copy(
                    usedUnits = (p.limitUnits - rem1).coerceIn(0.0, p.limitUnits),
                    secondaryUsedUnits = secUsed,
                    resetEpochMillis = if (snap.resetAt > 0L) snap.resetAt else p.resetEpochMillis,
                    secondaryResetEpochMillis = if (snap.secondaryResetAt > 0L) snap.secondaryResetAt else p.secondaryResetEpochMillis,
                    sourceKind = kind,
                    hasVerifiedData = true,
                    gcpDetailLine = snap.gcpDetailLine
                )
            }
            current.copy(
                pools = updatedPools,
                syncSourceLabelTh = "🟢 LIVE PC LAN (${res.version.ifEmpty { "v2" }})",
                lastSyncMessageTh = "✅ ซิงค์จาก PC Windows สำเร็จ $applied Pool!",
                hasSyncedRealData = applied > 0 || current.hasSyncedRealData,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }
        "✅ ซิงค์จาก PC Windows สำเร็จ $applied Pool!"
    }

    suspend fun syncFromGcpMonitoring(): String = withContext(Dispatchers.IO) {
        val acct = _state.value.account
        val res = com.catnip.quota.sync.GcpMonitoringClient.fetchLive(acct.gcpProjectId, acct.gcpAccessToken)
        if (!res.ok) {
            mutateAndSave { it.copy(lastSyncMessageTh = "⚠️ GCP Monitoring: ${res.error}") }
            return@withContext "⚠️ GCP Monitoring: ${res.error}"
        }
        var applied = 0
        mutateAndSave { current ->
            val updatedPools = (current.realPoolsBackup ?: current.pools).map { p ->
                val svc = when (p.poolId) {
                    PlanPresets.POOL_VERTEX_AI -> "aiplatform.googleapis.com"
                    PlanPresets.POOL_AI_STUDIO -> "generativelanguage.googleapis.com"
                    else -> null
                } ?: return@map p
                val top = res.quotas.firstOrNull { it.service == svc } ?: return@map p
                val lim = if (top.limit != null && top.limit > 0.0) top.limit else p.limitUnits
                val used = if (top.limit != null && top.limit > 0.0) {
                    top.peakRpm.coerceIn(0.0, lim)
                } else if (top.pctUsed != null) {
                    (lim * (top.pctUsed / 100.0)).coerceIn(0.0, lim)
                } else p.usedUnits
                applied++
                p.copy(
                    limitUnits = lim,
                    usedUnits = used,
                    sourceKind = com.catnip.quota.model.PoolSourceKind.LIVE_GCP_API,
                    hasVerifiedData = true,
                    gcpDetailLine = "☁️ ${top.metric} (${top.location}) Peak ${top.peakRpm.toInt()}/${top.limit?.toInt() ?: "-"}"
                )
            }
            current.copy(
                pools = updatedPools,
                syncSourceLabelTh = "🟢 LIVE GCP • ${res.projectId}",
                lastSyncMessageTh = "✅ ดึง GCP Monitoring (${res.projectId}) สำเร็จ $applied Pool!",
                hasSyncedRealData = applied > 0 || current.hasSyncedRealData,
                account = current.account.copy(lastSyncedEpochMillis = System.currentTimeMillis())
            )
        }
        "✅ ดึง GCP Monitoring (${res.projectId}) สำเร็จ $applied Pool!"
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
