package com.catnip.quota.data

import com.catnip.quota.model.AccountProfile
import com.catnip.quota.model.GooglePlanTier
import com.catnip.quota.model.QuotaBucket
import com.catnip.quota.model.QuotaPool
import com.catnip.quota.model.QuotaWindowType
import com.catnip.quota.model.ServiceCategory
import kotlin.math.floor

/**
 * Accurate Shared-Pool Presets matching Google's real late-2026 quota architecture:
 * - POOL 1 (pool_gemini_app): Gemini App 5-hour rolling compute pool shared across Neon, Carbon,
 *   Helium, Deep Research, Deep Think, Nano Banana 3 images, and Gemini Veo video!
 * - POOL 2 (pool_agy_gemini): Antigravity shared Gemini 5h/weekly pool shared across Neon,
 *   Carbon, Helium, Hydrogen, and Orchestrator (using Neon drains the SAME pool for Carbon!).
 * - POOL 3 (pool_agy_claude): Antigravity shared Claude/Partner pool (Opus 5.5 & Sonnet 5.5).
 * - POOL 4 (pool_flow_credits): Google Flow shared AI Credits wallet (720p/360p/Veo Lite/4K).
 * - POOL 5 (pool_notebooklm): NotebookLM shared 5-hour compute pool (Audio, Video, Chat).
 * - INDEPENDENT POOLS (truly separate!): Android Studio Gemini API, Google AI Studio API,
 *   Whisk, Jules/Gemini CLI, Project Genie.
 */
object PlanPresets {

    const val POOL_GEMINI_APP = "pool_gemini_app"
    const val POOL_AGY_GEMINI = "pool_agy_gemini"
    const val POOL_AGY_CLAUDE = "pool_agy_claude"
    const val POOL_FLOW_CREDITS = "pool_flow_credits"
    const val POOL_NOTEBOOK_LM = "pool_notebooklm"
    const val POOL_ANDROID_STUDIO = "pool_android_studio_api"
    const val POOL_AI_STUDIO = "pool_aistudio_api"
    const val POOL_VERTEX_AI = "pool_vertex_ai_gcp"
    const val POOL_WHISK = "pool_whisk"
    const val POOL_JULES_CLI = "pool_jules_cli"
    const val POOL_PROJECT_GENIE = "pool_project_genie"

    fun defaultProfileFor(
        tier: GooglePlanTier,
        existingEmail: String = "primary.account@gmail.com",
        existingName: String = "Primary Google Account",
        existingApiKey: String = ""
    ): AccountProfile {
        val (creditsCap, storageLimit) = when (tier) {
            GooglePlanTier.FREE -> 50 to 0.015
            GooglePlanTier.AI_PLUS -> 200 to 0.4
            GooglePlanTier.AI_PRO -> 1000 to 5.0
            GooglePlanTier.AI_ULTRA_5X -> 5000 to 20.0
            GooglePlanTier.AI_ULTRA_20X -> 25000 to 30.0
            GooglePlanTier.WORKSPACE_TEAM_STANDARD -> 1000 to 2.0
            GooglePlanTier.WORKSPACE_TEAM_PREMIUM -> 5000 to 5.0
            GooglePlanTier.WORKSPACE_PAYG -> 10000 to 5.0
        }
        return AccountProfile(
            email = existingEmail,
            displayName = existingName,
            planTier = tier,
            aiCreditsRemaining = (creditsCap * 0.72).toInt(),
            aiCreditsMonthlyCap = creditsCap,
            storageUsedTb = (storageLimit * 0.24).coerceAtMost(storageLimit),
            storageLimitTb = storageLimit,
            geminiApiKey = existingApiKey,
            lastSyncedEpochMillis = System.currentTimeMillis()
        )
    }

    fun buildPoolsAndBucketsForPlan(
        tier: GooglePlanTier,
        nowMillis: Long = System.currentTimeMillis(),
        seedDemoUsage: Boolean = true
    ): Pair<List<QuotaPool>, List<QuotaBucket>> {
        val pools = buildPoolsForPlan(tier, nowMillis, seedDemoUsage)
        val buckets = deriveBucketsFromPools(tier, pools)
        return pools to buckets
    }

    fun buildPoolsForPlan(
        tier: GooglePlanTier,
        nowMillis: Long = System.currentTimeMillis(),
        seedDemoUsage: Boolean = true
    ): List<QuotaPool> {
        val reset5h = nowMillis + (3L * 60L + 42L) * 60L * 1000L
        val resetDaily = nowMillis + 14L * 60L * 60L * 1000L
        val resetWeekly = nowMillis + 4L * 24L * 60L * 60L * 1000L
        val resetMonthly = nowMillis + 18L * 24L * 60L * 60L * 1000L

        val hasNeon = tier != GooglePlanTier.FREE && tier != GooglePlanTier.AI_PLUS
        val hasClaudeInAgy = tier == GooglePlanTier.AI_PRO ||
            tier == GooglePlanTier.AI_ULTRA_5X ||
            tier == GooglePlanTier.AI_ULTRA_20X ||
            tier == GooglePlanTier.WORKSPACE_TEAM_STANDARD ||
            tier == GooglePlanTier.WORKSPACE_TEAM_PREMIUM ||
            tier == GooglePlanTier.WORKSPACE_PAYG
        val hasUltra = tier == GooglePlanTier.AI_ULTRA_5X || tier == GooglePlanTier.AI_ULTRA_20X

        // Official multipliers: Free=1x, Plus=2x, Pro=4x, Ultra 5x=20x, Ultra 20x=80x
        val mult = when (tier) {
            GooglePlanTier.FREE -> 1.0
            GooglePlanTier.AI_PLUS -> 2.0
            GooglePlanTier.AI_PRO -> 4.0
            GooglePlanTier.AI_ULTRA_5X -> 20.0
            GooglePlanTier.AI_ULTRA_20X -> 80.0
            GooglePlanTier.WORKSPACE_TEAM_STANDARD -> 4.0
            GooglePlanTier.WORKSPACE_TEAM_PREMIUM -> 20.0
            GooglePlanTier.WORKSPACE_PAYG -> 40.0
        }

        val flowCredits = when (tier) {
            GooglePlanTier.FREE -> 50.0
            GooglePlanTier.AI_PLUS -> 200.0
            GooglePlanTier.AI_PRO -> 1000.0
            GooglePlanTier.AI_ULTRA_5X -> 5000.0
            GooglePlanTier.AI_ULTRA_20X -> 25000.0
            GooglePlanTier.WORKSPACE_TEAM_STANDARD -> 1000.0
            GooglePlanTier.WORKSPACE_TEAM_PREMIUM -> 5000.0
            GooglePlanTier.WORKSPACE_PAYG -> 10000.0
        }

        fun demo(limit: Double, ratio: Double, locked: Boolean = false): Double {
            if (!seedDemoUsage || locked || limit <= 0.0) return 0.0
            return floor(limit * ratio).coerceIn(0.0, limit)
        }

        val geminiPoolLimit = 250.0 * mult // Free=250 CU, Plus=500 CU, Pro=1,000 CU, Ultra5x=5,000 CU, Ultra20x=20,000 CU
        val geminiWeeklyLimit = geminiPoolLimit * 6.0
        val nblmPoolLimit = 100.0 * mult   // Shared NotebookLM 5h compute pool
        val nblmWeeklyLimit = nblmPoolLimit * 5.0
        val androidStudioDaily = if (hasNeon) 240.0 else 60.0
        val androidStudioMonthly = if (hasNeon) 4500.0 else 1200.0
        val aiStudioDaily = if (hasNeon) 1000.0 else 500.0
        val aiStudioMonthly = if (hasNeon) 25000.0 else 12000.0
        val whiskDaily = 30.0 * (mult / 2.0).coerceAtLeast(1.0)
        val whiskWeekly = whiskDaily * 5.0
        val julesDaily = if (hasNeon) 60.0 else 15.0
        val julesWeekly = julesDaily * 5.0
        val flowDailyBurst = (flowCredits * 0.25).coerceAtLeast(50.0)

        return listOf(
            // 1. SHARED Gemini App Compute Pool (5h Rolling + Weekly Cap)
            QuotaPool(
                poolId = POOL_GEMINI_APP,
                category = ServiceCategory.GEMINI,
                titleTh = "Pool รวม Gemini App (แชต + ภาพ + Task + Veo)",
                unitNameTh = "CU",
                usedUnits = demo(geminiPoolLimit, 0.34),
                limitUnits = geminiPoolLimit,
                windowType = QuotaWindowType.ROLLING_5H,
                resetEpochMillis = reset5h,
                secondaryWindowType = QuotaWindowType.WEEKLY,
                secondaryUsedUnits = demo(geminiWeeklyLimit, 0.22),
                secondaryLimitUnits = geminiWeeklyLimit,
                secondaryResetEpochMillis = resetWeekly,
                secondaryLabelTh = "เพดานรายสัปดาห์",
                secondaryBurnScale = 1.0,
                isSharedAcrossModels = true,
                notesTh = "แชร์ compute ก้อนเดียวกันทั้ง Neon, Carbon, Helium, Deep Research, Nano Banana 3 และ Veo — นับควบคู่ทั้งรอบ 5 ชม. และเพดานรายสัปดาห์!"
            ),
            // 2. SHARED Antigravity Gemini Pool (5h Rolling + Weekly Cap)
            QuotaPool(
                poolId = POOL_AGY_GEMINI,
                category = ServiceCategory.ANTIGRAVITY,
                titleTh = "Pool รวม AGY Google Models (Neon/Carbon/Helium/Hydrogen)",
                unitNameTh = "% Pool",
                usedUnits = demo(100.0, 0.36),
                limitUnits = 100.0,
                windowType = if (hasNeon) QuotaWindowType.ROLLING_5H else QuotaWindowType.DAILY,
                resetEpochMillis = if (hasNeon) reset5h else resetDaily,
                secondaryWindowType = QuotaWindowType.WEEKLY,
                secondaryUsedUnits = demo(100.0, 0.24),
                secondaryLimitUnits = 100.0,
                secondaryResetEpochMillis = resetWeekly,
                secondaryLabelTh = "เพดานรายสัปดาห์",
                secondaryBurnScale = 0.25,
                isSharedAcrossModels = true,
                notesTh = "โมเดล Google ใน Antigravity ทุกตัวแชร์ Pool เดียวกัน ครบทั้งโควต้ารอบ 5 ชม. และเพดานรายสัปดาห์ (Carbon ~2.2x, Neon 1x, Helium ~0.25x)"
            ),
            // 3. SHARED Antigravity Claude / Partner Pool (5h Rolling + Weekly Cap)
            QuotaPool(
                poolId = POOL_AGY_CLAUDE,
                category = ServiceCategory.ANTIGRAVITY,
                titleTh = "Pool รวม AGY Claude (Opus 5.5 + Sonnet 5.5)",
                unitNameTh = "% Pool",
                usedUnits = demo(100.0, 0.52, !hasClaudeInAgy),
                limitUnits = if (hasClaudeInAgy) 100.0 else 0.0,
                windowType = QuotaWindowType.ROLLING_5H,
                resetEpochMillis = reset5h,
                secondaryWindowType = if (hasClaudeInAgy) QuotaWindowType.WEEKLY else null,
                secondaryUsedUnits = demo(100.0, 0.31, !hasClaudeInAgy),
                secondaryLimitUnits = if (hasClaudeInAgy) 100.0 else 0.0,
                secondaryResetEpochMillis = resetWeekly,
                secondaryLabelTh = "เพดานรายสัปดาห์",
                secondaryBurnScale = 0.25,
                isLockedOnCurrentPlan = !hasClaudeInAgy,
                isSharedAcrossModels = true,
                notesTh = if (tier.isWorkspace) "Workspace ใช้ผ่าน Organization PAYG Credits ร่วมกันทั้ง Opus & Sonnet" else "Opus 5.5 และ Sonnet 5.5 แชร์ Pool Claude ร่วมกันทั้งรอบ 5 ชม. และรายสัปดาห์ (Opus เผาเร็วกว่า ~2.5x)"
            ),
            // 4. SHARED Google Flow AI Credits Wallet (Monthly Credits + Daily Burst / Free Daily + Monthly Cap)
            QuotaPool(
                poolId = POOL_FLOW_CREDITS,
                category = ServiceCategory.FLOW,
                titleTh = "กระเป๋าเครดิตรวม Google Flow (AI Credits)",
                unitNameTh = "เครดิต",
                usedUnits = demo(flowCredits, 0.28),
                limitUnits = flowCredits,
                windowType = if (tier == GooglePlanTier.FREE) QuotaWindowType.DAILY else QuotaWindowType.MONTHLY_CREDITS,
                resetEpochMillis = if (tier == GooglePlanTier.FREE) resetDaily else resetMonthly,
                secondaryWindowType = if (tier == GooglePlanTier.FREE) QuotaWindowType.MONTHLY_CREDITS else QuotaWindowType.DAILY,
                secondaryUsedUnits = if (tier == GooglePlanTier.FREE) demo(500.0, 0.22) else demo(flowDailyBurst, 0.20),
                secondaryLimitUnits = if (tier == GooglePlanTier.FREE) 500.0 else flowDailyBurst,
                secondaryResetEpochMillis = if (tier == GooglePlanTier.FREE) resetMonthly else resetDaily,
                secondaryLabelTh = if (tier == GooglePlanTier.FREE) "เพดานรายเดือน" else "ลิมิตเร่งด่วนรายวัน",
                secondaryBurnScale = 1.0,
                isSharedAcrossModels = true,
                notesTh = "กระเป๋าเครดิตเดียวใช้ร่วมกันทั้ง Omni Flash 1.2 (10วิ 720p=30cr / 360p=10cr), Veo 3.1 Lite (${if (hasUltra) 5 else 10}cr), 4K Upscale และ AGY Overage"
            ),
            // 5. SHARED NotebookLM Compute Pool (5h Rolling + Weekly Cap)
            QuotaPool(
                poolId = POOL_NOTEBOOK_LM,
                category = ServiceCategory.NOTEBOOK_LM,
                titleTh = "Pool รวม NotebookLM (Audio + Video + Chat)",
                unitNameTh = "CU",
                usedUnits = demo(nblmPoolLimit, 0.24),
                limitUnits = nblmPoolLimit,
                windowType = QuotaWindowType.ROLLING_5H,
                resetEpochMillis = reset5h,
                secondaryWindowType = QuotaWindowType.WEEKLY,
                secondaryUsedUnits = demo(nblmWeeklyLimit, 0.18),
                secondaryLimitUnits = nblmWeeklyLimit,
                secondaryResetEpochMillis = resetWeekly,
                secondaryLabelTh = "เพดานรายสัปดาห์",
                secondaryBurnScale = 1.0,
                isSharedAcrossModels = true,
                notesTh = "แชตถามตอบ, Audio Overview และ Video Overview หักจาก compute pool เดียวกันทั้งรอบ 5 ชม. และเพดานรายสัปดาห์"
            ),
            // 6. INDEPENDENT POOLS (Daily + Monthly/Weekly Cap)
            QuotaPool(
                poolId = POOL_ANDROID_STUDIO,
                category = ServiceCategory.OTHERS,
                titleTh = "Android Studio Gemini API (Pool แยกอิสระ)",
                unitNameTh = "คำสั่ง",
                usedUnits = demo(androidStudioDaily, 0.12),
                limitUnits = androidStudioDaily,
                windowType = QuotaWindowType.DAILY,
                resetEpochMillis = resetDaily,
                secondaryWindowType = QuotaWindowType.MONTHLY_CREDITS,
                secondaryUsedUnits = demo(androidStudioMonthly, 0.16),
                secondaryLimitUnits = androidStudioMonthly,
                secondaryResetEpochMillis = resetMonthly,
                secondaryLabelTh = "เพดานรายเดือน",
                secondaryBurnScale = 1.0,
                isSharedAcrossModels = false,
                notesTh = "แยกโควต้าจาก Antigravity และแอป Gemini! ใช้ช่วยเขียนโค้ด/Compose UI ใน Android Studio"
            ),
            QuotaPool(
                poolId = POOL_AI_STUDIO,
                category = ServiceCategory.OTHERS,
                titleTh = "Google AI Studio API (Pool แยกอิสระ 100%)",
                unitNameTh = "req",
                usedUnits = 0.0, // Truly separate unused pool in demo!
                limitUnits = aiStudioDaily,
                windowType = QuotaWindowType.STORAGE_OR_API,
                resetEpochMillis = resetDaily,
                secondaryWindowType = QuotaWindowType.MONTHLY_CREDITS,
                secondaryUsedUnits = 0.0,
                secondaryLimitUnits = aiStudioMonthly,
                secondaryResetEpochMillis = resetMonthly,
                secondaryLabelTh = "เพดานรายเดือน",
                secondaryBurnScale = 1.0,
                isSharedAcrossModels = false,
                notesTh = "แยกโควต้าจากแอป Gemini & Antigravity 100% — ใช้ยิงสคริปต์/สรุปเอกสารผ่าน API ได้เลย"
            ),
            QuotaPool(
                poolId = POOL_WHISK,
                category = ServiceCategory.OTHERS,
                titleTh = "Whisk Image Remix (Pool แยกอิสระ)",
                unitNameTh = "ภาพ",
                usedUnits = 0.0, // Truly separate unused pool in demo!
                limitUnits = whiskDaily,
                windowType = QuotaWindowType.DAILY,
                resetEpochMillis = resetDaily,
                secondaryWindowType = QuotaWindowType.WEEKLY,
                secondaryUsedUnits = 0.0,
                secondaryLimitUnits = whiskWeekly,
                secondaryResetEpochMillis = resetWeekly,
                secondaryLabelTh = "เพดานรายสัปดาห์",
                secondaryBurnScale = 1.0,
                isSharedAcrossModels = false,
                notesTh = "แยกโควต้าจาก Gemini App! รีมิกซ์ภาพปกได้โดยไม่กินรอบ 5 ชม. ของ Gemini"
            ),
            QuotaPool(
                poolId = POOL_JULES_CLI,
                category = ServiceCategory.OTHERS,
                titleTh = "Jules & Gemini CLI (Pool แยกอิสระ)",
                unitNameTh = "งาน",
                usedUnits = demo(julesDaily, 0.20),
                limitUnits = julesDaily,
                windowType = QuotaWindowType.DAILY,
                resetEpochMillis = resetDaily,
                secondaryWindowType = QuotaWindowType.WEEKLY,
                secondaryUsedUnits = demo(julesWeekly, 0.24),
                secondaryLimitUnits = julesWeekly,
                secondaryResetEpochMillis = resetWeekly,
                secondaryLabelTh = "เพดานรายสัปดาห์",
                secondaryBurnScale = 1.0,
                isSharedAcrossModels = false,
                notesTh = "งานโค้ดอัตโนมัติใน GitHub & CLI แยกจาก Antigravity"
            ),
            QuotaPool(
                poolId = POOL_PROJECT_GENIE,
                category = ServiceCategory.OTHERS,
                titleTh = "Project Genie (World Model — เฉพาะ Ultra)",
                unitNameTh = "เซสชัน",
                usedUnits = 0.0,
                limitUnits = if (hasUltra) 10.0 else 0.0,
                windowType = QuotaWindowType.DAILY,
                resetEpochMillis = resetDaily,
                secondaryWindowType = if (hasUltra) QuotaWindowType.MONTHLY_CREDITS else null,
                secondaryUsedUnits = 0.0,
                secondaryLimitUnits = if (hasUltra) 150.0 else 0.0,
                secondaryResetEpochMillis = resetMonthly,
                secondaryLabelTh = "เพดานรายเดือน",
                secondaryBurnScale = 1.0,
                isLockedOnCurrentPlan = !hasUltra,
                isSharedAcrossModels = false,
                notesTh = "สร้างโลก 3D โต้ตอบได้ (เฉพาะแพ็กเกจ Google AI Ultra • UI-Only)"
            ),
            QuotaPool(
                poolId = POOL_VERTEX_AI,
                category = ServiceCategory.OTHERS,
                titleTh = "Vertex AI (GCP Cloud Monitoring)",
                unitNameTh = "RPM",
                usedUnits = 0.0,
                limitUnits = 300.0,
                windowType = QuotaWindowType.DAILY,
                resetEpochMillis = resetDaily,
                isSharedAcrossModels = false,
                notesTh = "ดึง Peak/Limit และ Token Count จริงจาก Google Cloud Monitoring API (aiplatform.googleapis.com)",
                sourceKind = com.catnip.quota.model.PoolSourceKind.LIVE_GCP_API,
                hasVerifiedData = false
            )
        ).map { pool ->
            val kind = when (pool.poolId) {
                POOL_AGY_GEMINI, POOL_AGY_CLAUDE -> com.catnip.quota.model.PoolSourceKind.LIVE_CLI
                POOL_VERTEX_AI, POOL_AI_STUDIO -> com.catnip.quota.model.PoolSourceKind.LIVE_GCP_API
                else -> com.catnip.quota.model.PoolSourceKind.UI_ONLY
            }
            pool.copy(sourceKind = kind)
        }
    }

    /**
     * Derives per-model / per-feature buckets directly from the authoritative [pools].
     * Every model inside a shared pool ALWAYS mirrors its parent pool's exact remaining %!
     */
    fun deriveBucketsFromPools(
        tier: GooglePlanTier,
        pools: List<QuotaPool>
    ): List<QuotaBucket> {
        val byId = pools.associateBy { it.poolId }
        val hasNeon = tier != GooglePlanTier.FREE && tier != GooglePlanTier.AI_PLUS
        val hasCarbon = tier == GooglePlanTier.AI_ULTRA_5X ||
            tier == GooglePlanTier.AI_ULTRA_20X ||
            tier == GooglePlanTier.WORKSPACE_TEAM_PREMIUM ||
            tier == GooglePlanTier.WORKSPACE_PAYG
        val hasAgyCarbon = hasNeon // Paid AI Pro & Ultra & Team have Carbon in Antigravity!
        val hasUltra = tier == GooglePlanTier.AI_ULTRA_5X || tier == GooglePlanTier.AI_ULTRA_20X

        fun poolBucket(
            id: String,
            poolId: String,
            subGroup: String,
            modelName: String,
            titleTh: String,
            unitTh: String,
            costPerAction: Double,
            modelLocked: Boolean = false,
            quickStep: Double = 1.0,
            notesTh: String = ""
        ): QuotaBucket {
            val pool = byId[poolId]
            val locked = modelLocked || pool == null || pool.isLockedOnCurrentPlan || pool.limitUnits <= 0.0
            val maxActions = if (locked || costPerAction <= 0.0) 0.0 else floor(pool!!.limitUnits / costPerAction)
            val remActions = if (locked || costPerAction <= 0.0) 0.0 else floor(pool!!.remainingUnits / costPerAction)
            val usedActions = (maxActions - remActions).coerceAtLeast(0.0)
            return QuotaBucket(
                id = id,
                poolId = poolId,
                category = pool?.category ?: ServiceCategory.OTHERS,
                subGroup = subGroup,
                modelName = modelName,
                titleTh = titleTh,
                unitTh = unitTh,
                costPerAction = costPerAction,
                used = usedActions,
                limit = maxActions,
                windowType = pool?.windowType ?: QuotaWindowType.DAILY,
                resetEpochMillis = pool?.resetEpochMillis ?: System.currentTimeMillis(),
                isLockedOnCurrentPlan = locked,
                isSharedPoolMember = pool?.isSharedAcrossModels ?: false,
                quickStep = quickStep,
                notesTh = notesTh
            )
        }

        fun percentPoolBucket(
            id: String,
            poolId: String,
            subGroup: String,
            modelName: String,
            titleTh: String,
            costPerAction: Double,
            modelLocked: Boolean = false,
            quickStep: Double = 1.0,
            notesTh: String = ""
        ): QuotaBucket {
            val pool = byId[poolId]
            val locked = modelLocked || pool == null || pool.isLockedOnCurrentPlan || pool.limitUnits <= 0.0
            return QuotaBucket(
                id = id,
                poolId = poolId,
                category = pool?.category ?: ServiceCategory.ANTIGRAVITY,
                subGroup = subGroup,
                modelName = modelName,
                titleTh = titleTh,
                unitTh = "% Pool รวม",
                costPerAction = costPerAction,
                used = if (locked) 0.0 else (pool!!.limitUnits - pool.remainingUnits).coerceIn(0.0, pool.limitUnits),
                limit = if (locked) 0.0 else pool!!.limitUnits,
                windowType = pool?.windowType ?: QuotaWindowType.ROLLING_5H,
                resetEpochMillis = pool?.resetEpochMillis ?: System.currentTimeMillis(),
                isLockedOnCurrentPlan = locked,
                isSharedPoolMember = true,
                quickStep = quickStep,
                notesTh = notesTh
            )
        }

        return listOf(
            // ================= 1. GEMINI APP (SHARED POOL_GEMINI_APP) =================
            poolBucket(
                id = "gemini_qa_neon",
                poolId = POOL_GEMINI_APP,
                subGroup = "ถามตอบ (แชร์ Pool Gemini)",
                modelName = "Gemini 4 Neon",
                titleTh = "ถามตอบ Reasoning (Neon)",
                unitTh = "ข้อความสูงสุด*",
                costPerAction = 8.0,
                modelLocked = !hasNeon,
                notesTh = "กิน ~8 CU/ข้อความ จาก Pool รวม Gemini App (ถ้าใช้โมเดลอื่นด้วย จำนวนนี้จะลดตาม Pool รวม)"
            ),
            poolBucket(
                id = "gemini_qa_carbon",
                poolId = POOL_GEMINI_APP,
                subGroup = "ถามตอบ (แชร์ Pool Gemini)",
                modelName = "Gemini 4 Carbon",
                titleTh = "ถามตอบ Frontier (Carbon)",
                unitTh = "ข้อความสูงสุด*",
                costPerAction = 20.0,
                modelLocked = !hasCarbon,
                notesTh = "เฉพาะ Ultra/Team Pro — กิน ~20 CU/ข้อความ จาก Pool รวม Gemini App (เผาเร็วกว่า Neon ~2.5x)"
            ),
            poolBucket(
                id = "gemini_qa_helium",
                poolId = POOL_GEMINI_APP,
                subGroup = "ถามตอบ (แชร์ Pool Gemini)",
                modelName = "Gemini Helium",
                titleTh = "ถามตอบเร็ว (Helium Fast)",
                unitTh = "ข้อความสูงสุด*",
                costPerAction = 2.0,
                notesTh = "ประหยัดสุด! กินแค่ ~2 CU/ข้อความ จาก Pool รวม Gemini App (ถูกกว่า Neon 4 เท่า)"
            ),
            poolBucket(
                id = "gemini_task_deep_research",
                poolId = POOL_GEMINI_APP,
                subGroup = "Task (แชร์ Pool Gemini)",
                modelName = "Deep Research",
                titleTh = "Deep Research รายงานเจาะลึก",
                unitTh = "รายงานสูงสุด*",
                costPerAction = 45.0,
                notesTh = "กิน ~45 CU/รายงาน จาก Pool รวม Gemini App (1 รายงาน ≈ สรุปงาน ~20 หน้า A4)"
            ),
            poolBucket(
                id = "gemini_task_deep_think",
                poolId = POOL_GEMINI_APP,
                subGroup = "Task (แชร์ Pool Gemini)",
                modelName = "Deep Think & Scheduled",
                titleTh = "Deep Think & Scheduled Tasks",
                unitTh = "งานสูงสุด*",
                costPerAction = 35.0,
                modelLocked = !hasNeon,
                notesTh = "กิน ~35 CU/งาน จาก Pool รวม Gemini App"
            ),
            poolBucket(
                id = "gemini_image_nanobanana",
                poolId = POOL_GEMINI_APP,
                subGroup = "เจนภาพ (แชร์ Pool Gemini)",
                modelName = "Nano Banana 3 / Imagen 4",
                titleTh = "เจนภาพนิ่ง & ปกคอนเทนต์",
                unitTh = "ภาพสูงสุด*",
                costPerAction = 10.0,
                notesTh = "กิน ~10 CU/ภาพ จาก Pool รวม Gemini App (ถ้าอยากประหยัด Pool นี้ ให้โยกไป Whisk!)"
            ),
            poolBucket(
                id = "gemini_video_veo10s",
                poolId = POOL_GEMINI_APP,
                subGroup = "เจนวีดิโอ 10 วิ (แชร์ Pool Gemini)",
                modelName = "Veo 3.1 / Omni Flash 1.2",
                titleTh = "เจนวิดีโอสั้น ~10 วิ ในแอป Gemini",
                unitTh = "คลิปสูงสุด*",
                costPerAction = 80.0,
                notesTh = "กิน compute หนักสุด (~80 CU/คลิป) จาก Pool รวม Gemini App!"
            ),

            // ================= 2. ANTIGRAVITY (2 SHARED POOLS: GOOGLE + CLAUDE) =================
            percentPoolBucket(
                id = "agy_google_neon",
                poolId = POOL_AGY_GEMINI,
                subGroup = "Google Models (แชร์ Pool AGY Google ร่วมกัน!)",
                modelName = "Gemini Neon (AGY)",
                titleTh = "AGY Gemini Neon (1x burn)",
                costPerAction = 5.0, // 1 prompt session step ~5% pool
                modelLocked = !hasNeon,
                quickStep = 1.0,
                notesTh = "แชร์ Pool รวม AGY Google เดียวกับ Carbon/Helium/Hydrogen — ใช้ตัวนี้ลด ตัวอื่นลดตามทันที!"
            ),
            percentPoolBucket(
                id = "agy_google_carbon",
                poolId = POOL_AGY_GEMINI,
                subGroup = "Google Models (แชร์ Pool AGY Google ร่วมกัน!)",
                modelName = "Gemini Carbon (AGY)",
                titleTh = "AGY Gemini Carbon (2.2x burn)",
                costPerAction = 11.0, // ~2.2x heavier than Neon!
                modelLocked = !hasAgyCarbon,
                quickStep = 1.0,
                notesTh = "แชร์ Pool รวม AGY Google เดียวกับ Neon (ถึงไม่เคยแตะ Carbon เลย โควต้าก็ลดตาม Pool รวม!)"
            ),
            percentPoolBucket(
                id = "agy_google_helium",
                poolId = POOL_AGY_GEMINI,
                subGroup = "Google Models (แชร์ Pool AGY Google ร่วมกัน!)",
                modelName = "Gemini Helium (AGY Executor)",
                titleTh = "AGY Gemini Helium (0.25x ประหยัดสุด)",
                costPerAction = 1.5, // ~4x lighter than Neon!
                quickStep = 1.0,
                notesTh = "ใช้ Pool รวม AGY Google แต่เผาช้ากว่า Neon ~4 เท่า! เหมาะเป็น Executor หลัก"
            ),
            percentPoolBucket(
                id = "agy_google_hydrogen",
                poolId = POOL_AGY_GEMINI,
                subGroup = "Google Models (แชร์ Pool AGY Google ร่วมกัน!)",
                modelName = "Gemini Hydrogen & Orchestrator",
                titleTh = "AGY Hydrogen / Orchestrator",
                costPerAction = 3.0,
                quickStep = 1.0,
                notesTh = "แชร์ Pool รวม AGY Google — Orchestrator จับคู่ Planner + Helium Executor เพื่อประหยัด Pool"
            ),
            percentPoolBucket(
                id = "agy_claude_opus",
                poolId = POOL_AGY_CLAUDE,
                subGroup = "Claude Models (แชร์ Pool AGY Claude ร่วมกัน!)",
                modelName = "Claude Opus 5.5 (in AGY)",
                titleTh = "AGY Claude Opus 5.5 (2.5x burn)",
                costPerAction = 10.0,
                quickStep = 1.0,
                notesTh = "แชร์ Pool Claude ร่วมกับ Sonnet 5.5 — เผาเร็วกว่า Sonnet ~2.5x!"
            ),
            percentPoolBucket(
                id = "agy_claude_sonnet",
                poolId = POOL_AGY_CLAUDE,
                subGroup = "Claude Models (แชร์ Pool AGY Claude ร่วมกัน!)",
                modelName = "Claude Sonnet 5.5 (in AGY)",
                titleTh = "AGY Claude Sonnet 5.5 (1x burn)",
                costPerAction = 4.0,
                quickStep = 1.0,
                notesTh = "แชร์ Pool Claude เดียวกับ Opus 5.5 แต่ประหยัดกว่า ~2.5 เท่า"
            ),

            // ================= 3. GOOGLE FLOW (SHARED CREDITS WALLET) =================
            poolBucket(
                id = "flow_10s_720p",
                poolId = POOL_FLOW_CREDITS,
                subGroup = "กระเป๋าเครดิต Flow (ใช้เครดิตร่วมกัน)",
                modelName = "Omni Flash 1.2 (10 วิ 720p)",
                titleTh = "Flow คลิป 10 วิ 720p (30 เครดิต)",
                unitTh = "คลิปสูงสุด*",
                costPerAction = 30.0,
                notesTh = "หัก 30 เครดิต/คลิป จากกระเป๋าเครดิตรวม Flow"
            ),
            poolBucket(
                id = "flow_10s_360p",
                poolId = POOL_FLOW_CREDITS,
                subGroup = "กระเป๋าเครดิต Flow (ใช้เครดิตร่วมกัน)",
                modelName = "Omni Flash 1.2 (10 วิ 360p ดราฟต์)",
                titleTh = "Flow ดราฟต์ 10 วิ 360p (10 เครดิต)",
                unitTh = "คลิปสูงสุด*",
                costPerAction = 10.0,
                notesTh = "ประหยัดกว่า 720p 3 เท่า! ใช้เทสต์มุมกล้องก่อนเรนเดอร์จริง"
            ),
            poolBucket(
                id = "flow_veo_lite",
                poolId = POOL_FLOW_CREDITS,
                subGroup = "กระเป๋าเครดิต Flow (ใช้เครดิตร่วมกัน)",
                modelName = "Veo 3.1 Lite (4-8 วิ 720p)",
                titleTh = "Flow Veo 3.1 Lite (${if (hasUltra) 5 else 10} เครดิต)",
                unitTh = "คลิปสูงสุด*",
                costPerAction = if (hasUltra) 5.0 else 10.0,
                notesTh = "หัก ${if (hasUltra) 5 else 10} เครดิต/คลิป จากกระเป๋าเครดิตรวม Flow"
            ),
            poolBucket(
                id = "flow_upscale_4k",
                poolId = POOL_FLOW_CREDITS,
                subGroup = "กระเป๋าเครดิต Flow (เฉพาะ Ultra)",
                modelName = "Flow 4K Studio Upscale",
                titleTh = "อัปสเกล 4K (20 เครดิต)",
                unitTh = "คลิปสูงสุด*",
                costPerAction = 20.0,
                modelLocked = !hasUltra,
                notesTh = "รองรับเฉพาะ Google AI Ultra (หัก 20 เครดิต/คลิป)"
            ),

            // ================= 4. NOTEBOOKLM (SHARED POOL_NOTEBOOK_LM) =================
            poolBucket(
                id = "nblm_audio_overview",
                poolId = POOL_NOTEBOOK_LM,
                subGroup = "แชร์ Pool NotebookLM (5 ชม.)",
                modelName = "NotebookLM Audio Overview",
                titleTh = "พอดแคสต์ Audio Overview",
                unitTh = "ตอนสูงสุด*",
                costPerAction = 25.0,
                notesTh = "กิน ~25 CU/ตอน จาก Pool รวม NotebookLM"
            ),
            poolBucket(
                id = "nblm_video_overview",
                poolId = POOL_NOTEBOOK_LM,
                subGroup = "แชร์ Pool NotebookLM (5 ชม.)",
                modelName = "NotebookLM Video / Cinematic",
                titleTh = "Video Overview / สไลด์สรุป",
                unitTh = "คลิปสูงสุด*",
                costPerAction = 45.0,
                notesTh = "กิน ~45 CU/คลิป จาก Pool รวม NotebookLM (Cinematic เฉพาะ Ultra)"
            ),
            poolBucket(
                id = "nblm_chat_queries",
                poolId = POOL_NOTEBOOK_LM,
                subGroup = "แชร์ Pool NotebookLM (5 ชม.)",
                modelName = "Gemini Notebook Chat",
                titleTh = "ถามตอบ & สรุปเอกสาร (NotebookLM)",
                unitTh = "คำถามสูงสุด*",
                costPerAction = 2.0,
                quickStep = 5.0,
                notesTh = "กิน ~2 CU/คำถาม จาก Pool รวม NotebookLM (สรุปเอกสารได้หลายร้อยหน้า A4)"
            ),

            // ================= 5. INDEPENDENT POOLS (ANDROID STUDIO API & OTHERS) =================
            poolBucket(
                id = "other_android_studio_api",
                poolId = POOL_ANDROID_STUDIO,
                subGroup = "Android Studio API (Pool แยกอิสระ)",
                modelName = "Gemini in Android Studio",
                titleTh = "Android Studio Gemini API & Agent",
                unitTh = "คำสั่ง/วัน",
                costPerAction = 1.0,
                quickStep = 10.0,
                notesTh = "Pool แยกจาก Antigravity! (~25K token/คำสั่ง)"
            ),
            poolBucket(
                id = "other_aistudio_api",
                poolId = POOL_AI_STUDIO,
                subGroup = "Developer API (Pool แยกอิสระ)",
                modelName = "Google AI Studio (Gemini API)",
                titleTh = "AI Studio API RPD & Token",
                unitTh = "req/วัน",
                costPerAction = 1.0,
                quickStep = 25.0,
                notesTh = "Pool แยก 100% จากแอป Gemini & AGY! (~1M TPM)"
            ),
            poolBucket(
                id = "other_whisk",
                poolId = POOL_WHISK,
                subGroup = "Google Labs (Pool แยกอิสระ)",
                modelName = "Whisk (Image Remix)",
                titleTh = "Whisk ผสมสไตล์ภาพ",
                unitTh = "ภาพ/วัน",
                costPerAction = 1.0,
                notesTh = "Pool แยกจาก Gemini App — ใช้ทำปกแทนได้โดยไม่ลดรอบ 5 ชม. ของ Gemini!"
            ),
            poolBucket(
                id = "other_jules_cli",
                poolId = POOL_JULES_CLI,
                subGroup = "Coding Agents (Pool แยกอิสระ)",
                modelName = "Jules & Gemini CLI",
                titleTh = "Jules / Gemini CLI Tasks",
                unitTh = "งาน/วัน",
                costPerAction = 1.0,
                notesTh = "Pool แยกจาก Antigravity สำหรับงาน GitHub/CLI"
            ),
            poolBucket(
                id = "other_project_genie",
                poolId = POOL_PROJECT_GENIE,
                subGroup = "Interactive World (Pool แยกอิสระ)",
                modelName = "Project Genie",
                titleTh = "Project Genie (World Model)",
                unitTh = "เซสชัน/วัน",
                costPerAction = 1.0,
                modelLocked = !hasUltra,
                notesTh = "สร้างโลก 3D โต้ตอบได้ (เฉพาะแพ็กเกจ Google AI Ultra)"
            )
        )
    }
}
