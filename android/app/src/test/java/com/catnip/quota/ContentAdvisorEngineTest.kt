package com.catnip.quota

import com.catnip.quota.advisor.ContentAdvisorEngine
import com.catnip.quota.advisor.VoiceAdvisorResponder
import com.catnip.quota.data.PlanPresets
import com.catnip.quota.model.GooglePlanTier
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.model.ServiceCategory
import com.catnip.quota.ui.catnip.CatnipMoodStage
import com.catnip.quota.ui.catnip.moodStageFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentAdvisorEngineTest {

    @Test
    fun antigravityModelsShareOneGooglePoolWithoutFake100PercentOnCarbon() {
        val (pools, buckets) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.AI_PRO, seedDemoUsage = true)
        val agyGooglePool = pools.first { it.poolId == PlanPresets.POOL_AGY_GEMINI }
        val neon = buckets.first { it.id == "agy_google_neon" }
        val carbon = buckets.first { it.id == "agy_google_carbon" }
        val helium = buckets.first { it.id == "agy_google_helium" }

        // All Google models in Antigravity MUST show the exact same remaining % as their shared pool!
        assertEquals(agyGooglePool.remainingPercent, neon.remainingPercent)
        assertEquals(agyGooglePool.remainingPercent, carbon.remainingPercent)
        assertEquals(agyGooglePool.remainingPercent, helium.remainingPercent)
        assertTrue("Carbon must NOT falsely report 100% when Neon used the shared AGY pool", carbon.remainingPercent < 100)
    }

    @Test
    fun unusedQuotasOnlyListsTrulyIndependentUntouchedPools() {
        val (pools, buckets) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.AI_PRO, seedDemoUsage = true)
        val state = QuotaDashboardState(
            account = PlanPresets.defaultProfileFor(GooglePlanTier.AI_PRO),
            pools = pools,
            buckets = buckets
        )
        val report = ContentAdvisorEngine.analyze(state)

        // Whisk and AI Studio API are genuinely separate untouched pools
        assertTrue(report.unusedQuotas.any { it.poolId == PlanPresets.POOL_WHISK })
        assertTrue(report.unusedQuotas.any { it.poolId == PlanPresets.POOL_AI_STUDIO })
        // Shared AGY Google pool was used, so it must NOT appear in unusedQuotas
        assertFalse(report.unusedQuotas.any { it.poolId == PlanPresets.POOL_AGY_GEMINI })
        assertFalse(report.unusedQuotas.any { it.poolId == PlanPresets.POOL_GEMINI_APP })
    }

    @Test
    fun freePlanLocksCarbonAndAntigravityClaudePool() {
        val (pools, buckets) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.FREE, seedDemoUsage = false)
        assertTrue(pools.first { it.poolId == PlanPresets.POOL_AGY_CLAUDE }.isLockedOnCurrentPlan)
        assertTrue(buckets.first { it.id == "gemini_qa_carbon" }.isLockedOnCurrentPlan)
        assertTrue(buckets.first { it.id == "agy_claude_opus" }.isLockedOnCurrentPlan)
        assertFalse(buckets.first { it.id == "gemini_qa_helium" }.isLockedOnCurrentPlan)
    }

    @Test
    fun advisorCalculatesNonOverlappingA4PagesTokensVeoAndAndroidStudioApi() {
        val (pools, buckets) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.AI_PRO, seedDemoUsage = true)
        val state = QuotaDashboardState(
            account = PlanPresets.defaultProfileFor(GooglePlanTier.AI_PRO),
            pools = pools,
            buckets = buckets
        )

        val report = ContentAdvisorEngine.analyze(state)
        assertTrue(report.totalVideo10sClips > 0)
        assertTrue(report.estimatedA4PagesRemaining > 100)
        assertTrue(report.estimatedTokensRemaining > 1_000_000L)
        assertTrue(report.androidStudioCallsRemaining > 0)
        assertTrue(report.allocationTips.isNotEmpty())
    }

    @Test
    fun depletedPoolsTriggerHilariousWithdrawalMoodAndSwitchAdvice() {
        val (rawPools, _) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.AI_PRO, seedDemoUsage = false)
        val depletedPools = rawPools.map { if (it.isLockedOnCurrentPlan) it else it.copy(usedUnits = it.limitUnits * 0.96) }
        val buckets = PlanPresets.deriveBucketsFromPools(GooglePlanTier.AI_PRO, depletedPools)
        val state = QuotaDashboardState(
            account = PlanPresets.defaultProfileFor(GooglePlanTier.AI_PRO),
            pools = depletedPools,
            buckets = buckets
        )

        val report = ContentAdvisorEngine.analyze(state)
        assertTrue(report.shouldSwitchOutsideGoogle)
        assertTrue(report.catMoodTitleTh.contains("เอื้อ"))
        assertEquals(CatnipMoodStage.KO_EMPTY, moodStageFor(state.overallRemainingRatio))
    }

    @Test
    fun fullPoolsTriggerOverflowingCatnipMood() {
        val (pools, buckets) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.AI_ULTRA_5X, seedDemoUsage = false)
        val state = QuotaDashboardState(
            account = PlanPresets.defaultProfileFor(GooglePlanTier.AI_ULTRA_5X),
            pools = pools,
            buckets = buckets
        )

        val report = ContentAdvisorEngine.analyze(state)
        assertEquals(CatnipMoodStage.OVERFLOWING, moodStageFor(state.overallRemainingRatio))
        assertTrue(report.catMoodTitleTh.contains("ล้นขวด"))
    }

    @Test
    fun voiceResponderExplainsSharedPoolsAccurately() {
        val (pools, buckets) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.AI_PRO, seedDemoUsage = true)
        val state = QuotaDashboardState(
            account = PlanPresets.defaultProfileFor(GooglePlanTier.AI_PRO),
            pools = pools,
            buckets = buckets
        )

        val agyAns = VoiceAdvisorResponder.answerLocally("Antigravity Carbon เหลือเท่าไหร่?", state)
        assertTrue(agyAns.contains("แชร์ Pool"))

        val unusedAns = VoiceAdvisorResponder.answerLocally("มีอะไรยังไม่ได้ใช้บ้าง?", state)
        assertTrue(unusedAns.contains("100%"))

        val a4Ans = VoiceAdvisorResponder.answerLocally("สรุปงานได้อีกกี่หน้า A4 / กี่ token?", state)
        assertTrue(a4Ans.contains("A4") && a4Ans.contains("tokens"))
    }

    @Test
    fun dualWindowPoolsTrackBothPrimaryAndSecondaryBottleneck() {
        val (pools, _) = PlanPresets.buildPoolsAndBucketsForPlan(GooglePlanTier.AI_PRO, seedDemoUsage = true)
        val agy = pools.first { it.poolId == PlanPresets.POOL_AGY_GEMINI }
        assertTrue("AGY Google pool should have both 5h and weekly windows", agy.hasSecondaryWindow)
        assertTrue(agy.primaryRemainingPercent in 1..99)
        assertTrue(agy.secondaryRemainingPercent in 1..99)

        // When secondary weekly cap drops below 5h window, effective remaining MUST be capped by weekly!
        val tightWeekly = agy.copy(usedUnits = 15.0, secondaryUsedUnits = 88.0)
        assertEquals(85, tightWeekly.primaryRemainingPercent)
        assertEquals(12, tightWeekly.secondaryRemainingPercent)
        assertEquals(12, tightWeekly.remainingPercent)
        assertTrue(tightWeekly.isSecondaryBottleneck)
    }
}
