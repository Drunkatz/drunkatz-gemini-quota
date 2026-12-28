package com.catnip.quota.advisor

import com.catnip.quota.data.PlanPresets
import com.catnip.quota.model.GooglePlanTier
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.model.QuotaHealth
import com.catnip.quota.model.QuotaPool
import kotlin.math.floor

data class ContentCapacityItem(
    val titleTh: String,
    val countSummary: String,
    val detailTh: String,
    val icon: String,
    val health: QuotaHealth
)

data class UnusedQuotaItem(
    val poolId: String,
    val categoryShort: String,
    val titleTh: String,
    val remainingLabel: String,
    val resetHint: String,
    val tipTh: String
)

data class QuotaAllocationTip(
    val titleTh: String,
    val detailTh: String,
    val impactBadge: String
)

data class ContentBundleSuggestion(
    val titleTh: String,
    val subtitleTh: String,
    val feasibilityBadge: String,
    val isRecommended: Boolean
)

data class AlternativeAiRecommendation(
    val areaTh: String,
    val reasonTh: String,
    val alternatives: List<String>,
    val urgencyHigh: Boolean
)

data class AdvisorReport(
    val catMoodTitleTh: String,
    val catMoodMessageTh: String,
    val shouldSwitchOutsideGoogle: Boolean,
    val subscriptionUtilizationPercent: Int,
    val capacities: List<ContentCapacityItem>,
    val unusedQuotas: List<UnusedQuotaItem>,
    val allocationTips: List<QuotaAllocationTip>,
    val bundles: List<ContentBundleSuggestion>,
    val alternatives: List<AlternativeAiRecommendation>,
    val flow10s720pClips: Int,
    val flow10s360pClips: Int,
    val flowVeoLiteClips: Int,
    val totalVideo10sClips: Int,
    val totalImagesRemaining: Int,
    val audioOverviewsRemaining: Int,
    val estimatedA4PagesRemaining: Int,
    val estimatedTokensRemaining: Long,
    val androidStudioCallsRemaining: Int,
    val agyGooglePoolPercent: Int,
    val agyClaudePoolPercent: Int,
    val geminiPoolPercent: Int
)

/**
 * True Shared-Pool Quota Advisor (Zero Double-Counting!).
 * - Never sums sibling models that share the same compute pool (e.g., AGY Neon + Carbon + Helium
 *   all come from ONE shared pool_agy_gemini; Gemini Neon + Images + Deep Research + Veo all
 *   share pool_gemini_app).
 * - Highlights ONLY genuinely independent/untouched pools under "ยังไม่ได้ใช้ 100%".
 * - Calculates realistic non-overlapping balanced production splits PLUS single-focus maxes!
 */
object ContentAdvisorEngine {

    fun analyze(state: QuotaDashboardState): AdvisorReport {
        val tier = state.account.planTier
        val isUltra = tier == GooglePlanTier.AI_ULTRA_5X || tier == GooglePlanTier.AI_ULTRA_20X

        val pGemini = state.enabledPoolById(PlanPresets.POOL_GEMINI_APP)
        val pAgyGoogle = state.enabledPoolById(PlanPresets.POOL_AGY_GEMINI)
        val pAgyClaude = state.enabledPoolById(PlanPresets.POOL_AGY_CLAUDE)
        val pFlow = state.enabledPoolById(PlanPresets.POOL_FLOW_CREDITS)
        val pNblm = state.enabledPoolById(PlanPresets.POOL_NOTEBOOK_LM)
        val pAndroidStudio = state.enabledPoolById(PlanPresets.POOL_ANDROID_STUDIO)
        val pAiStudio = state.enabledPoolById(PlanPresets.POOL_AI_STUDIO)
        val pWhisk = state.enabledPoolById(PlanPresets.POOL_WHISK)
        val pJules = state.enabledPoolById(PlanPresets.POOL_JULES_CLI)

        val geminiRemCu = pGemini?.remainingUnits ?: 0.0
        val geminiPct = pGemini?.remainingPercent ?: 0
        val agyGooglePct = pAgyGoogle?.remainingPercent ?: 0
        val agyClaudeLocked = pAgyClaude?.isLockedOnCurrentPlan ?: true
        val agyClaudePct = if (agyClaudeLocked) 0 else (pAgyClaude?.remainingPercent ?: 0)
        val flowCredits = pFlow?.remainingUnits ?: 0.0
        val nblmRemCu = pNblm?.remainingUnits ?: 0.0

        val androidStudioCalls = floor(pAndroidStudio?.remainingUnits ?: 0.0).toInt()
        val aiStudioCalls = floor(pAiStudio?.remainingUnits ?: 0.0).toInt()
        val whiskImages = floor(pWhisk?.remainingUnits ?: 0.0).toInt()
        val julesTasks = floor(pJules?.remainingUnits ?: 0.0).toInt()

        // --- ZERO DOUBLE-COUNTING BALANCED ALLOCATION FOR SHARED POOLS ---
        // 1. Gemini App Shared Pool (100% = 40% Text/A4 + 35% Images + 25% Veo/Research)
        val gemBalancedTextCu = geminiRemCu * 0.40
        val gemBalancedImgCu = geminiRemCu * 0.35
        val gemBalancedMediaCu = geminiRemCu * 0.25

        val gemBalancedNeonMsgs = floor(gemBalancedTextCu / 8.0).toInt()
        val gemMaxNeonMsgs = floor(geminiRemCu / 8.0).toInt()
        val gemMaxHeliumMsgs = floor(geminiRemCu / 2.0).toInt()
        val gemBalancedImages = floor(gemBalancedImgCu / 10.0).toInt()
        val gemMaxImages = floor(geminiRemCu / 10.0).toInt()
        val gemBalancedVeo10s = floor(gemBalancedMediaCu / 80.0).toInt()
        val gemMaxVeo10s = floor(geminiRemCu / 80.0).toInt()
        val gemMaxDeepResearch = floor(geminiRemCu / 45.0).toInt()

        // 2. Flow Shared AI Credits Wallet (choices from SAME wallet, not summed!)
        val flow10s720p = floor(flowCredits / 30.0).toInt()
        val flow10s360p = floor(flowCredits / 10.0).toInt()
        val veoLiteCost = if (isUltra) 5.0 else 10.0
        val flowVeoLite = floor(flowCredits / veoLiteCost).toInt()

        // Realistic non-overlapping 10s video capacity: Flow 720p + Gemini balanced Veo share
        val total10sVideos = flow10s720p + gemBalancedVeo10s
        // Realistic non-overlapping image capacity: Whisk (independent) + Gemini balanced Image share
        val totalImages = whiskImages + gemBalancedImages

        // 3. NotebookLM Shared Pool (100% = 55% Audio/Video Studio + 45% Document Q&A A4)
        val nblmBalancedAudio = floor((nblmRemCu * 0.55) / 25.0).toInt()
        val nblmMaxAudio = floor(nblmRemCu / 25.0).toInt()
        val nblmMaxVideo = floor(nblmRemCu / 45.0).toInt()
        val nblmBalancedChat = floor((nblmRemCu * 0.45) / 2.0).toInt()

        // 4. Token Budget (STRICTLY BY POOL — NO SIBLING MODEL DOUBLE-COUNTING!)
        // - Gemini Pool: ~3,800 tokens per CU average
        // - NotebookLM Pool: ~9,000 tokens per CU (source-grounded)
        // - AGY Google Pool (ONE pool shared by Neon/Carbon/Helium/Hydrogen): ~35K tok/% on Pro, ~160K tok/% on Ultra
        // - AGY Claude Pool (ONE pool shared by Opus/Sonnet): ~22K tok/% on Pro, ~100K tok/% on Ultra
        // - Independent APIs: Android Studio (~25K/call) + AI Studio (~20K/req)
        val agyGoogleTokPerPct = if (isUltra) 160_000L else 35_000L
        val agyClaudeTokPerPct = if (isUltra) 100_000L else 22_000L
        val estimatedTokens: Long =
            (geminiRemCu * 3_800.0).toLong() +
                (nblmRemCu * 9_000.0).toLong() +
                (agyGooglePct * agyGoogleTokPerPct) +
                (agyClaudePct * agyClaudeTokPerPct) +
                (androidStudioCalls * 25_000L) +
                (aiStudioCalls * 20_000L)

        // 5. A4 Document Summary Capacity (STRICTLY NON-OVERLAPPING POOLS!)
        // ~1,300 tokens to read + summarize 1 Thai/English A4 page
        val a4FromGeminiBalanced = gemBalancedNeonMsgs * 16
        val a4FromNotebookLmBalanced = nblmBalancedChat * 12
        val a4FromIndependentApi = ((aiStudioCalls + androidStudioCalls) * 5).coerceAtMost(3_500)
        val estimatedA4Pages = a4FromGeminiBalanced + a4FromNotebookLmBalanced + a4FromIndependentApi

        val overallPct = state.overallRemainingPercent
        val utilizationPct = (100 - overallPct).coerceIn(0, 100)

        // --- TRULY UNUSED POOLS ONLY (Never flags Carbon/Sonnet if their shared pool was used!) ---
        val unusedQuotas = state.activePools
            .filter { it.isUntouched }
            .map { p ->
                UnusedQuotaItem(
                    poolId = p.poolId,
                    categoryShort = p.category.shortLabel,
                    titleTh = p.titleTh,
                    remainingLabel = "${p.remainingUnits.toInt()} ${p.unitNameTh} (100%)",
                    resetHint = VoiceAdvisorResponder.formatResetRemaining(p.resetEpochMillis),
                    tipTh = unusedPoolTip(p)
                )
            }

        // --- SMART POOL-AWARE SUBSCRIPTION ALLOCATION STRATEGY ---
        val allocationTips = buildList {
            if (unusedQuotas.isNotEmpty()) {
                val names = unusedQuotas.take(3).joinToString(", ") { it.titleTh }
                add(
                    QuotaAllocationTip(
                        titleTh = "มี ${unusedQuotas.size} Pool แยกอิสระที่ยังไม่เคยแตะเลย (100%)",
                        detailTh = "ได้แก่ $names — พวกนี้เป็นโควต้าแยกจาก Pool หลัก รีบใช้ก่อนรีเซ็ตไม่งั้นเสียสิทธิ์ฟรี!",
                        impactBadge = "Pool ว่าง 100%"
                    )
                )
            }
            if (whiskImages > 0 && geminiPct < 75) {
                add(
                    QuotaAllocationTip(
                        titleTh = "โยกงานเจนภาพไป Whisk (Pool แยก) เพื่อเซฟ Pool รวม Gemini App",
                        detailTh = "ในแอป Gemini การเจนภาพ 1 ภาพกิน ~10 CU จาก Pool เดียวกับแชต Neon และ Deep Research — ย้ายไปใช้ Whisk ที่เหลือเต็มอีก $whiskImages ภาพจะไม่กิน Pool Gemini เลย!",
                        impactBadge = "เซฟ Pool Gemini"
                    )
                )
            }
            add(
                QuotaAllocationTip(
                    titleTh = "วิธีประหยัด Pool รวม AGY Google ($agyGooglePct%) & Claude (${if (agyClaudeLocked) "ล็อก" else "$agyClaudePct%"})",
                    detailTh = "AGY Neon / Carbon / Helium / Hydrogen แชร์ Pool เดียวกัน! สั่งงานย่อยด้วย Helium (เผาช้ากว่า Neon ~4 เท่า / Carbon ~9 เท่า) และโยน Refactor ใน IDE ไป Android Studio API ($androidStudioCalls คำสั่ง) ที่เป็น Pool แยก!",
                    impactBadge = "คุมอัตราเผา Pool"
                )
            )
            if (flowCredits >= 30.0) {
                add(
                    QuotaAllocationTip(
                        titleTh = "กระเป๋าเครดิต Flow (${flowCredits.toInt()} cr): ดราฟต์ 360p ก่อนเรนเดอร์ 720p",
                        detailTh = "เครดิต Flow แชร์กระเป๋าเดียวกัน — เทสต์มุมกล้องด้วย Omni Flash 360p (10 cr = สูงสุด $flow10s360p คลิป) ค่อยเรนเดอร์ตัวจริง 720p (30 cr = สูงสุด $flow10s720p คลิป) ดีกว่าเผา Pool Gemini App (80 CU/คลิป)!",
                        impactBadge = "ประหยัดเครดิต 3x"
                    )
                )
            }
            if (aiStudioCalls > 100) {
                add(
                    QuotaAllocationTip(
                        titleTh = "โยนงานสรุปเอกสารยาวเข้า NotebookLM หรือ AI Studio API (Pool แยก)",
                        detailTh = "NotebookLM เหลือ ${pNblm?.remainingPercent ?: 0}% และ AI Studio เหลือ $aiStudioCalls req/วัน — แยก Pool จากแอป Gemini 100% ช่วยสรุปงานได้อีกหลายพันหน้า A4 โดยไม่แตะแชตหลัก!",
                        impactBadge = "ไม่แย่ง Pool หลัก"
                    )
                )
            }
        }

        val capacities = listOf(
            ContentCapacityItem(
                titleTh = "คลิปสั้น 10 วิ (แบบไม่นับซ้ำ Pool)",
                countSummary = "แนะนำ ~$total10sVideos คลิป (720p)",
                detailTh = "Flow Wallet ${flowCredits.toInt()} cr (ทุ่ม 720p ได้ $flow10s720p หรือ 360p ดราฟต์ $flow10s360p หรือ Veo Lite $flowVeoLite) + โควต้าแบ่งจาก Gemini Pool $gemBalancedVeo10s คลิป (สูงสุด $gemMaxVeo10s หากทุ่มทั้ง Pool)",
                icon = "🎬",
                health = healthFromCount(total10sVideos, low = 3, good = 10)
            ),
            ContentCapacityItem(
                titleTh = "ภาพปก / Thumbnail (Whisk แยก + แบ่งจาก Gemini)",
                countSummary = "แนะนำ ~$totalImages ภาพ",
                detailTh = "Whisk Pool แยก $whiskImages ภาพ + แบ่ง 35% ของ Gemini Pool ได้ $gemBalancedImages ภาพ (หรือทุ่มทั้ง Gemini Pool ได้สูงสุด $gemMaxImages ภาพ)",
                icon = "🎨",
                health = healthFromCount(totalImages, low = 10, good = 35)
            ),
            ContentCapacityItem(
                titleTh = "สรุปงาน & เอกสาร (หน้า A4 — ไม่นับซ้ำ)",
                countSummary = "ประมาณ ~${formatCompactInt(estimatedA4Pages)} หน้า A4",
                detailTh = "แบ่งจาก Gemini Pool ~$a4FromGeminiBalanced หน้า (Deep Research สูงสุด $gemMaxDeepResearch ชิ้น) + NotebookLM ~$a4FromNotebookLmBalanced หน้า + API แยก ~$a4FromIndependentApi หน้า",
                icon = "📄",
                health = healthFromCount(estimatedA4Pages, low = 120, good = 600)
            ),
            ContentCapacityItem(
                titleTh = "ปริมาณ Token จริงรวมทุก Pool (ไม่เบิ้ลโมเดล)",
                countSummary = "~${formatTokens(estimatedTokens)} tokens",
                detailTh = "คำนวณจาก Pool จริง: Gemini Pool ($geminiPct%, Neon สูงสุด $gemMaxNeonMsgs / Helium $gemMaxHeliumMsgs) + AGY Google ($agyGooglePct%) + Claude (${if (agyClaudeLocked) "ล็อก" else "$agyClaudePct%"}) + NB-LM + APIs",
                icon = "🧮",
                health = if (estimatedTokens < 500_000L) QuotaHealth.LOW else if (estimatedTokens < 3_000_000L) QuotaHealth.MODERATE else QuotaHealth.ABUNDANT
            ),
            ContentCapacityItem(
                titleTh = "พอดแคสต์ & สไลด์สรุป (Pool NotebookLM)",
                countSummary = "แนะนำ Audio $nblmBalancedAudio ตอน (สูงสุด $nblmMaxAudio)",
                detailTh = "แชร์ Pool NotebookLM (${pNblm?.remainingPercent ?: 0}%) — เลือกทำ Audio สูงสุด $nblmMaxAudio ตอน หรือ Video สูงสุด $nblmMaxVideo คลิป หรือเก็บไว้ถามตอบ $nblmBalancedChat คำถาม",
                icon = "🎙️",
                health = healthFromCount(nblmMaxAudio, low = 2, good = 6)
            ),
            ContentCapacityItem(
                titleTh = "โค้ด & Agent (AGY Pool + Android Studio API แยก)",
                countSummary = "AGY Google $agyGooglePct% • Studio API $androidStudioCalls ครั้ง",
                detailTh = "AGY Google แชร์ร่วมกันทุกโมเดล (Neon/Carbon/Helium/Hydrogen) • AGY Claude ${if (agyClaudeLocked) "ล็อก" else "$agyClaudePct%"} • Jules/CLI $julesTasks งาน",
                icon = "🤖",
                health = when {
                    agyGooglePct <= 5 && androidStudioCalls <= 5 -> QuotaHealth.DEPLETED
                    agyGooglePct < 25 -> QuotaHealth.LOW
                    agyGooglePct < 60 -> QuotaHealth.MODERATE
                    else -> QuotaHealth.ABUNDANT
                }
            )
        )

        val bundles = buildList {
            if (total10sVideos >= 3 && totalImages >= 6) {
                val maxReels = (total10sVideos / 3).coerceAtLeast(1)
                add(
                    ContentBundleSuggestion(
                        titleTh = "แพ็กเกจวิดีโอสั้น 30 วิ (3 คลิป 10 วิ) + ภาพปก (ไม่แย่ง Pool กัน)",
                        subtitleTh = "เจนวิดีโอใน Flow ($flow10s720p คลิป) + ทำปกใน Whisk ($whiskImages ภาพ) + เขียนสคริปต์ด้วย Gemini Helium — ทำ Reels เต็มได้อีก ~$maxReels คลิป!",
                        feasibilityBadge = "คุ้ม Pool ที่สุด",
                        isRecommended = true
                    )
                )
            }
            if (nblmBalancedAudio >= 1 && gemMaxDeepResearch >= 1) {
                add(
                    ContentBundleSuggestion(
                        titleTh = "แพ็กเกจวิจัย + พอดแคสต์ (แยก 2 Pool ทำงานคู่กัน)",
                        subtitleTh = "ใช้ Gemini Pool ทำ Deep Research 1 ชิ้น (45 CU) → โยนผลลัพธ์เข้า NotebookLM Pool ทำพอดแคสต์อีก $nblmBalancedAudio ตอน!",
                        feasibilityBadge = "ไม่ชนเพดาน",
                        isRecommended = true
                    )
                )
            }
            if (agyGooglePct >= 30 || androidStudioCalls >= 40) {
                add(
                    ContentBundleSuggestion(
                        titleTh = "แพ็กเกจ Dev Sprint (คุมอัตราเผา Pool AGY + แยกงานไป IDE)",
                        subtitleTh = "วางแผนด้วย AGY Neon (1x) + รันงานย่อยด้วย Helium (0.25x) + Refactor ใน Android Studio API ($androidStudioCalls คำสั่งแยก Pool)!",
                        feasibilityBadge = "ยืดอายุ Pool 3x",
                        isRecommended = true
                    )
                )
            }
            if (total10sVideos < 2 && totalImages < 10) {
                add(
                    ContentBundleSuggestion(
                        titleTh = "โหมดประหยัด Pool (Text Only + สลับค่ายช่วย)",
                        subtitleTh = "Pool สื่อใกล้เกลี้ยง แนะนำใช้ Gemini Helium (2 CU/ข้อความ) ร่างสคริปต์ แล้วสลับไปเรนเดอร์วิดีโอ/ภาพที่ค่ายอื่น",
                        feasibilityBadge = "ควรสลับค่าย",
                        isRecommended = false
                    )
                )
            }
        }

        val alternatives = buildList {
            if (total10sVideos <= 2) {
                add(
                    AlternativeAiRecommendation(
                        areaTh = "เจนวิดีโอ 10 วิ (Flow + Gemini Pool ตึงแล้ว)",
                        reasonTh = "เหลือทำคลิป 10 วิ 720p ได้แค่ ~$total10sVideos คลิป — สลับไปค่ายอื่นจะไม่กระทบ Pool แชตหลัก",
                        alternatives = listOf("Kling 2.1 (งานสมจริง 5-10 วิ)", "Runway Gen-4", "Hailuo / MiniMax", "Seedance / Sora"),
                        urgencyHigh = total10sVideos == 0
                    )
                )
            }
            if (totalImages <= 8) {
                add(
                    AlternativeAiRecommendation(
                        areaTh = "เจนภาพ (Whisk + Gemini Pool เหลือน้อย)",
                        reasonTh = "เหลือเจนภาพแบบไม่เบียดงานอื่นแค่ ~$totalImages ภาพ",
                        alternatives = listOf("Midjourney v7", "Flux Pro / Schnell", "Ideogram (เก่งข้อความบนปก)"),
                        urgencyHigh = totalImages == 0
                    )
                )
            }
            if (agyGooglePct < 25 || agyClaudeLocked || agyClaudePct < 20) {
                add(
                    AlternativeAiRecommendation(
                        areaTh = "งานโค้ด & Agent (Pool Antigravity ตึง/Claude ล็อก)",
                        reasonTh = if (agyClaudeLocked) {
                            "แพ็กเกจนี้ไม่รวม Claude Pool ใน AGY (AGY Google Pool เหลือ $agyGooglePct%) — แบ่งงานไป Android Studio API ($androidStudioCalls ครั้ง) หรือใช้ค่ายอื่นเสริม"
                        } else {
                            "Pool AGY Google เหลือ $agyGooglePct% และ Pool AGY Claude เหลือ $agyClaudePct%"
                        },
                        alternatives = listOf("Claude.ai / Claude Code", "ChatGPT / Codex", "DeepSeek V3/R1", "Cursor / Windsurf"),
                        urgencyHigh = agyGooglePct < 15
                    )
                )
            }
            if (nblmMaxAudio <= 1) {
                add(
                    AlternativeAiRecommendation(
                        areaTh = "พอดแคสต์ & สรุปเอกสาร (Pool NotebookLM ใกล้เต็ม)",
                        reasonTh = "Pool NotebookLM เหลือ ${pNblm?.remainingPercent ?: 0}%",
                        alternatives = listOf("ElevenLabs GenFM", "Perplexity Pro", "ChatGPT Deep Research"),
                        urgencyHigh = nblmMaxAudio == 0
                    )
                )
            }
            if (isEmpty()) {
                add(
                    AlternativeAiRecommendation(
                        areaTh = "ยังไม่ต้องย้ายค่ายเหมียว! 🌿",
                        reasonTh = "โควต้าเฉลี่ยทุก Pool ยังเหลือเฟือ ($overallPct% • ~${formatTokens(estimatedTokens)} tokens) กระจายใช้ Pool แยกให้คุ้มก่อน!",
                        alternatives = listOf("สำรองวิดีโอ: Kling / Runway", "สำรองโค้ด: Claude.ai / DeepSeek"),
                        urgencyHigh = false
                    )
                )
            }
        }

        val shouldSwitch = overallPct < 20 || alternatives.any { it.urgencyHigh }

        val (moodTitle, moodMsg) = when {
            overallPct >= 85 -> "เมาแคทนิปล้นขวดแล้วเหมียว!! 🌿🤪✨" to
                "โควต้าเต็มล้นทุก Pool ($overallPct%) แบ่งทำคลิป 10 วิ ~$total10sVideos คลิป • สรุปงาน ~${formatCompactInt(estimatedA4Pages)} หน้า A4 • ~${formatTokens(estimatedTokens)} tokens! (มี ${unusedQuotas.size} Pool แยกที่ยังไม่เคยแตะ)"
            overallPct >= 35 -> "เหมียวกำลังเคลิ้มกำลังดี 😸🌿" to
                "Pool เฉลี่ยเหลือ $overallPct% (AGY Google $agyGooglePct% • Gemini $geminiPct% • ~${formatTokens(estimatedTokens)} tokens) กระจายงานข้าม Pool แยกให้คุ้มแพ็ก ${tier.badgeShort}!"
            overallPct >= 10 -> "ของเริ่มขาด!! มือสั่นแล้วเจ้านาย 😿💦" to
                "Pool รวมเหลือแค่ $overallPct% แคทนิปจะแห้งก้นขวดแล้ว! รีบโยกงานไป Pool แยกหรือสลับไป AI ค่ายอื่นช่วยก่อนรอรีเซ็ต!"
            else -> "ของขาด! แมวไม่ไหวแล้ว catnip หมด... เอื้อๆๆๆ 😵💀" to
                "รอ refill quota ก่อนนะครับ เอื้อๆๆๆ (เหลือ $overallPct%) ตอนนี้หนีไปใช้ Kling / Midjourney / Claude.ai / ChatGPT ชั่วคราวก่อนเถอะเจ้านาย!"
        }

        return AdvisorReport(
            catMoodTitleTh = moodTitle,
            catMoodMessageTh = moodMsg,
            shouldSwitchOutsideGoogle = shouldSwitch,
            subscriptionUtilizationPercent = utilizationPct,
            capacities = capacities,
            unusedQuotas = unusedQuotas,
            allocationTips = allocationTips,
            bundles = bundles,
            alternatives = alternatives,
            flow10s720pClips = flow10s720p,
            flow10s360pClips = flow10s360p,
            flowVeoLiteClips = flowVeoLite,
            totalVideo10sClips = total10sVideos,
            totalImagesRemaining = totalImages,
            audioOverviewsRemaining = nblmBalancedAudio,
            estimatedA4PagesRemaining = estimatedA4Pages,
            estimatedTokensRemaining = estimatedTokens,
            androidStudioCallsRemaining = androidStudioCalls,
            agyGooglePoolPercent = agyGooglePct,
            agyClaudePoolPercent = agyClaudePct,
            geminiPoolPercent = geminiPct
        )
    }

    private fun unusedPoolTip(p: QuotaPool): String = when (p.poolId) {
        PlanPresets.POOL_WHISK -> "แยกจาก Gemini Pool 100%! เอาไว้รีมิกซ์ภาพปกแทนจะได้ไม่เปลืองรอบ 5 ชม."
        PlanPresets.POOL_AI_STUDIO -> "แยกจาก Gemini & AGY 100%! ใช้รันสคริปต์/สรุปไฟล์ยาวผ่าน API ได้ฟรี"
        PlanPresets.POOL_ANDROID_STUDIO -> "แยกจาก AGY! ใช้ช่วยเจน Compose UI / Refactor ใน Android Studio ได้เลย"
        PlanPresets.POOL_FLOW_CREDITS -> "กระเป๋าเครดิต Flow ยังเต็ม 100% รีบเจนคลิปก่อนหมดรอบเดือน!"
        PlanPresets.POOL_NOTEBOOK_LM -> "โยน PDF/เอกสารไปทำพอดแคสต์ Audio Overview ได้โดยไม่แตะแชตหลัก!"
        PlanPresets.POOL_JULES_CLI -> "สั่ง Jules/CLI ทำงานแก้บั๊กใน GitHub แยกจาก Antigravity ได้เลย"
        else -> "Pool แยกอิสระยังเหลือ 100% รีบใช้งานก่อนรีเซ็ตเพื่อความคุ้มค่า!"
    }

    fun formatTokens(tokens: Long): String = when {
        tokens >= 1_000_000L -> String.format("%.1fM", tokens / 1_000_000.0)
        tokens >= 1_000L -> "${tokens / 1_000L}K"
        else -> tokens.toString()
    }

    fun formatCompactInt(n: Int): String = when {
        n >= 10_000 -> String.format("%.1fK", n / 1000.0)
        else -> "%,d".format(n)
    }

    private fun healthFromCount(count: Int, low: Int, good: Int): QuotaHealth = when {
        count <= 0 -> QuotaHealth.DEPLETED
        count <= low -> QuotaHealth.LOW
        count < good -> QuotaHealth.MODERATE
        else -> QuotaHealth.ABUNDANT
    }
}
