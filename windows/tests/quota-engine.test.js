const assert = require('assert');
const engine = require('../renderer/quota-engine');

// 1. Shared Pool Test: Antigravity Google models (Neon, Carbon, Helium, Hydrogen) share ONE pool!
const pools = engine.buildPools('AI_PRO', Date.now(), true);
const state = { email: 'test@gmail.com', planId: 'AI_PRO', pools };
const report1 = engine.analyze(state);

const neon = report1.buckets.find((b) => b.id === 'agy_google_neon');
const carbon = report1.buckets.find((b) => b.id === 'agy_google_carbon');
const helium = report1.buckets.find((b) => b.id === 'agy_google_helium');

assert.strictEqual(neon.remaining, carbon.remaining, 'Carbon MUST mirror the exact same shared AGY Google pool as Neon!');
assert.strictEqual(neon.remaining, helium.remaining, 'Helium MUST mirror the exact same shared AGY Google pool!');
assert(carbon.remaining < 100, 'Carbon must NOT falsely show 100% when shared AGY pool is used!');

// 2. Deducting usage on AGY Neon immediately drops Carbon too!
const beforeCarbon = carbon.remaining;
engine.applyAction(state, 'agy_google_neon', 2);
const report2 = engine.analyze(state);
const afterCarbon = report2.buckets.find((b) => b.id === 'agy_google_carbon').remaining;
assert(afterCarbon < beforeCarbon, 'Using AGY Neon MUST reduce Carbon remaining balance in lockstep!');

// 3. Unused quotas MUST ONLY flag truly separate untouched pools (Whisk, AI Studio), NEVER shared used pools!
assert(report2.unusedQuotas.some((u) => u.poolId === engine.POOL_IDS.WHISK));
assert(report2.unusedQuotas.some((u) => u.poolId === engine.POOL_IDS.AI_STUDIO));
assert(!report2.unusedQuotas.some((u) => u.poolId === engine.POOL_IDS.AGY_GEMINI));
assert(!report2.unusedQuotas.some((u) => u.poolId === engine.POOL_IDS.GEMINI_APP));

// 4. Full pools => overflowing catnip mood
const fullPools = engine.buildPools('AI_ULTRA_5X', Date.now(), false);
const fullReport = engine.analyze({ email: 'u@gmail.com', planId: 'AI_ULTRA_5X', pools: fullPools });
assert.strictEqual(fullReport.stage, 'OVERFLOWING');
assert(fullReport.moodTitle.includes('ล้นขวด'));

// 5. Empty pools => hilarious withdrawal mood ("เอื้อๆๆๆ")
const emptyPools = engine.buildPools('AI_PRO', Date.now(), false).map((p) => ({ ...p, usedUnits: p.locked ? 0 : p.limitUnits * 0.96 }));
const emptyReport = engine.analyze({ email: 'u@gmail.com', planId: 'AI_PRO', pools: emptyPools });
assert.strictEqual(emptyReport.stage, 'KO_EMPTY');
assert(emptyReport.moodTitle.includes('เอื้อ'));
assert(emptyReport.shouldSwitch);

// 6. Quick text import writes into true shared pools (both 5h and weekly!)
const res = engine.importUsageText('Gemini 75%, AGY 60%, AGY weekly 82%, Claude 40%, Flow 600, Android Studio 180', state);
assert.strictEqual(res.count, 6);
const report3 = engine.analyze(state);
assert.strictEqual(report3.agyGooglePct, 60);
assert.strictEqual(report3.agyClaudePct, 40);

// 7. Dual-window bottleneck test: tight weekly cap overrides abundant 5h window!
const agyPool = state.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_GEMINI);
assert(engine.hasSecondary(agyPool), 'AGY pool MUST have secondary weekly window');
agyPool.usedUnits = 15; // 85% left on 5h
agyPool.secondaryUsedUnits = 88; // 12% left on weekly!
assert.strictEqual(Math.round(engine.primaryRatio(agyPool) * 100), 85);
assert.strictEqual(Math.round(engine.secondaryRatio(agyPool) * 100), 12);
assert.strictEqual(Math.round(engine.poolRatio(agyPool) * 100), 12);
assert(engine.isSecondaryBottleneck(agyPool), 'Secondary weekly cap MUST be flagged as bottleneck!');

// 8. Auto-window reset test: expired 5h window resets cleanly while active weekly cap stays untouched!
const t0 = 1_750_000_000_000;
const resetPools = engine.buildPools('AI_PRO', t0, true);
const resetState = { email: 't@gmail.com', planId: 'AI_PRO', pools: resetPools };
const gem = resetState.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP);
gem.usedUnits = 600;
gem.secondaryUsedUnits = 1500;
const after6h = t0 + 6 * 60 * 60 * 1000; // past 5h reset, BEFORE 4-day weekly reset
const changed1 = engine.applyAutoWindowResets(resetState, after6h);
assert.strictEqual(changed1, true);
assert.strictEqual(gem.usedUnits, 0, 'Primary 5h window MUST auto-reset to 0 when expired');
assert.strictEqual(gem.secondaryUsedUnits, 1500, 'Secondary weekly window MUST NOT reset early!');
assert(gem.resetAt > after6h, 'Next primary reset timestamp must advance into the future');

// 9. Dual-slider calibration helper sets both windows accurately
const okCal = engine.setPoolWindowsPercent(resetState, engine.POOL_IDS.AGY_GEMINI, 72, 44);
assert.strictEqual(okCal, true);
const agyCal = resetState.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_GEMINI);
assert.strictEqual(Math.round(engine.primaryRatio(agyCal) * 100), 72);
assert.strictEqual(Math.round(engine.secondaryRatio(agyCal) * 100), 44);
assert(engine.isSecondaryBottleneck(agyCal));

// 10. Dual-window voice advisor reset-schedule & NotebookLM Q&A
const resetAns = engine.answerQuestion('โควต้ารีเซ็ตเมื่อไหร่ สัปดาห์เหลือเท่าไหร่?', resetState);
assert(resetAns.includes('2 รอบเวลาควบคู่'));
const nbAns = engine.answerQuestion('NotebookLM เหลือกี่ตอน?', resetState);
assert(nbAns.includes('NotebookLM'));

// 11. Real-world Google One AI Activity & Flow DOM scraper parsing
const liveState = { email: 't@gmail.com', planId: 'AI_PRO', pools: engine.buildPools('AI_PRO', t0, true) };
const rCredits = engine.importUsageText('Google AI Pro • 640 / 1,000 AI credits remaining', liveState, {
  now: t0,
  sourceUrl: 'https://one.google.com/ai/activity',
  sourceLabel: '🟢 Google Live Sync'
});
assert(rCredits.count >= 1, 'Must parse real Google One credits slash format');
const flowP = liveState.pools.find((p) => p.poolId === engine.POOL_IDS.FLOW_CREDITS);
assert.strictEqual(Math.round(engine.primaryRemaining(flowP)), 640);
assert.strictEqual(liveState.syncSource, '🟢 Google Live Sync');

// 12. Real reset countdown parser + 429 rate-limit exhaustion detection
const resetMs = engine.parseResetDurationMs('Resets in 2h 15m');
assert.strictEqual(resetMs, (2 * 60 + 15) * 60 * 1000);
const rExhaust = engine.importUsageText("You've reached your limit. Resets in 2h 15m", liveState, {
  now: t0,
  sourceUrl: 'https://gemini.google.com/app'
});
assert(rExhaust.count >= 1);
const gemP = liveState.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP);
assert.strictEqual(Math.round(engine.primaryRatio(gemP) * 100), 0);
assert.strictEqual(gemP.resetAt, t0 + resetMs);

// 13. Active Pool Selection (enabledPoolIds): selecting ONLY Gemini + AGY + Flow hides & excludes Whisk/AI Studio/NotebookLM!
const selState = {
  email: 't@gmail.com',
  planId: 'AI_PRO',
  pools: engine.buildPools('AI_PRO', t0, true),
  enabledPoolIds: [engine.POOL_IDS.GEMINI_APP, engine.POOL_IDS.AGY_GEMINI, engine.POOL_IDS.FLOW_CREDITS]
};
const selReport = engine.analyze(selState);
assert.strictEqual(selReport.activePools.length, 3, 'Must ONLY compute 3 selected pools');
assert.strictEqual(selReport.whiskImg, 0, 'Unchecked Whisk must NOT be counted');
assert.strictEqual(selReport.aiStudioCalls, 0, 'Unchecked AI Studio must NOT be counted');
assert(!selReport.unusedQuotas.some((u) => u.poolId === engine.POOL_IDS.WHISK), 'Unchecked Whisk must NOT appear in unusedQuotas');

// 14. Exact Antigravity Gemini Models dual-window UI block (Weekly limit 20% left / Resets in 9h 40m + 5h limit 50% left / Resets in 1h 52m)
const agyState = {
  email: 't@gmail.com',
  planId: 'AI_PRO',
  pools: engine.buildPools('AI_PRO', t0, true)
};
const gemBefore = engine.primaryRatio(agyState.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP));
const agyText = `Gemini Models
Weekly limit
Resets in 9h 40m
20% left
5h limit
Resets in 1h 52m
50% left`;
const rAgy = engine.importUsageText(agyText, agyState, { now: t0, sourceLabel: '🟢 Clipboard Sync' });
assert(rAgy.count >= 2, 'Must parse both Weekly & 5h percentages from Antigravity Gemini Models block');
const agyG = agyState.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_GEMINI);
assert.strictEqual(Math.round(engine.primaryRatio(agyG) * 100), 50, '5h limit must be 50%');
assert.strictEqual(Math.round(engine.secondaryRatio(agyG) * 100), 20, 'Weekly limit must be 20%');
assert.strictEqual(Math.round(engine.poolRatio(agyG) * 100), 20, 'Effective AGY pool must reflect 20% weekly bottleneck');
assert.strictEqual(agyG.resetAt, t0 + (1 * 60 + 52) * 60 * 1000, '5h reset must be 1h 52m');
assert.strictEqual(agyG.secondaryResetAt, t0 + (9 * 60 + 40) * 60 * 1000, 'Weekly reset must be 9h 40m');
const gemAfter = engine.primaryRatio(agyState.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP));
assert.strictEqual(gemAfter, gemBefore, 'Antigravity Gemini Models block must NOT overwrite Gemini App pool');

// 15. GitHub OTA semver comparison verification
const ota = require('../ota-updater.js');
assert.strictEqual(ota.compareSemver('1.9.1', '1.9.0'), 1);
assert.strictEqual(ota.compareSemver('v2.0.0', '1.9.9'), 1);
assert.strictEqual(ota.compareSemver('1.9.0', 'v1.9.0'), 0);
assert.strictEqual(ota.compareSemver('1.8.3', '1.9.0'), -1);

// 16. Official `agy usage --json` structured JSON parser + strict rejection of store/docs pages (one.google.com/ai/credits)
const jsonState = { email: 't@gmail.com', planId: 'AI_PRO', pools: engine.buildPools('AI_PRO', t0, true) };
const storeFalsePos = engine.importUsageText('Top up AI credits — Buy 1,000 AI credits for $9.99', jsonState, {
  now: t0,
  sourceUrl: 'https://one.google.com/ai/credits',
  sourceLabel: '🟢 Chrome/Edge Live Sync'
});
assert.strictEqual(storeFalsePos.count, 0, 'Store top-up page one.google.com/ai/credits must NEVER produce false-positive sync');
const docsFalsePos = engine.importUsageText('Google AI Pro gets 1,000 AI credits per month', jsonState, {
  now: t0,
  sourceUrl: 'https://antigravity.google/docs/plans',
  sourceLabel: '🟢 Chrome/Edge Live Sync'
});
assert.strictEqual(docsFalsePos.count, 0, 'Static docs page /docs/plans must NEVER produce false-positive sync');
const agyJsonPayload = JSON.stringify({
  availableCredits: 420,
  geminiModels: {
    fiveHourLimit: { remainingPercent: 50, resetIn: '1h 52m' },
    weeklyLimit: { remainingPercent: 20, resetIn: '9h 40m' }
  },
  claudeModels: {
    fiveHourLimit: { remainingPercent: 75, resetIn: '3h 10m' },
    weeklyLimit: { remainingPercent: 60, resetIn: '2d 4h' }
  }
});
const rJson = engine.importUsageText(agyJsonPayload, jsonState, {
  now: t0,
  sourceUrl: 'cli://agy-usage-json',
  sourceLabel: '🟢 LIVE • agy usage --json'
});
assert(rJson.count >= 4, 'Must parse Gemini 5h/weekly, Claude 5h/weekly, and AI credits from agy usage --json');
const agyGJson = jsonState.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_GEMINI);
const agyCJson = jsonState.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_CLAUDE);
const flowJson = jsonState.pools.find((p) => p.poolId === engine.POOL_IDS.FLOW_CREDITS);
assert.strictEqual(Math.round(engine.primaryRatio(agyGJson) * 100), 50);
assert.strictEqual(Math.round(engine.secondaryRatio(agyGJson) * 100), 20);
assert.strictEqual(Math.round(engine.primaryRatio(agyCJson) * 100), 75);
assert.strictEqual(Math.round(engine.secondaryRatio(agyCJson) * 100), 60);
assert.strictEqual(Math.round(engine.primaryRemaining(flowJson)), 420);

// 17. v2.0.0 Strict Source-to-Pool Ownership, modelGroups + aiCredits.available JSON & UI-Only separation
const v2State = { email: 't@gmail.com', planId: 'AI_PRO', pools: engine.buildPools('AI_PRO', t0, false) };
assert(v2State.pools.every((p) => p.hasVerifiedData === false), 'Unsynced pools must default to hasVerifiedData=false (N/A, no fake 100%)');
assert.strictEqual(engine.sourceBadgeFor(v2State.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP)).verified, false);
const v2AgyJson = JSON.stringify({
  modelGroups: [
    { name: 'Gemini Models (Flash/Pro)', remainingFraction: 0.58, resetAt: '14:15' },
    { name: 'Partner Models (Claude/GPT)', remainingFraction: 0.22, resetAt: '14:15' }
  ],
  aiCredits: { available: 850 }
});
const rV2Agy = engine.importUsageText(v2AgyJson, v2State, {
  now: t0,
  sourceUrl: 'cli://agy-usage-json',
  sourceLabel: '🟢 LIVE CLI • agy'
});
assert(rV2Agy.count >= 3, 'Must parse modelGroups + aiCredits.available');
const v2G = v2State.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_GEMINI);
const v2C = v2State.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_CLAUDE);
const v2Gem = v2State.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP);
assert.strictEqual(Math.round(engine.primaryRatio(v2G) * 100), 58);
assert.strictEqual(Math.round(engine.primaryRatio(v2C) * 100), 22);
assert.strictEqual(v2G.hasVerifiedData, true);
assert.strictEqual(v2G.sourceKind, engine.SOURCE_KINDS.LIVE_CLI);
assert.strictEqual(v2Gem.hasVerifiedData, false, 'agy usage --json must NEVER mark Gemini App as verified');

// 18. v2.0.0 Google Cloud Monitoring API v3 (Vertex AI & Gemini API RPM/Limit + Tokens)
const rGcp = engine.applyGcpMonitoring(v2State, {
  status: 'ok',
  projectId: 'demo-ai-project',
  quotas: [
    { service: 'aiplatform.googleapis.com', metric: 'online_prediction_requests_per_base_model', location: 'us-central1', peakRpm: 210, limit: 300, pctUsed: 70 },
    { service: 'generativelanguage.googleapis.com', metric: 'generate_content_paid_tier_input_token_count', location: 'global', peakRpm: 240000, limit: 1000000, pctUsed: 24 }
  ],
  tokens: [{ model: 'gemini-3.1-pro', location: 'us-central1', type: 'input', tokens: 482100 }]
}, t0);
assert.strictEqual(rGcp.count, 2, 'Must update both VERTEX_AI and AI_STUDIO from GCP Monitoring');
const v2Vertex = v2State.pools.find((p) => p.poolId === engine.POOL_IDS.VERTEX_AI);
assert.strictEqual(v2Vertex.hasVerifiedData, true);
assert.strictEqual(v2Vertex.sourceKind, engine.SOURCE_KINDS.LIVE_GCP_API);
assert.strictEqual(Math.round(engine.primaryRatio(v2Vertex) * 100), 30, '210/300 used = 30% remaining');
assert.strictEqual(v2Vertex.gcpMeta.tokens[0].tokens, 482100);
const v2Report = engine.analyze(v2State);
assert(v2Report.livePools.length >= 3 && v2Report.uiOnlyPools.length >= 3, 'Must separate livePools vs uiOnlyPools');
assert.strictEqual(v2Report.verifiedCount, 5, 'Should count exactly 5 verified pools (AGY G, AGY C, Credits, Vertex, Gemini API)');

// 19. v2.1.0 Fix real-world AGY double-write (2nd unnamed/partner group must route to AGY_CLAUDE, never overwrite AGY_GEMINI!)
const dblState = { email: 't@gmail.com', planId: 'AI_PRO', pools: engine.buildPools('AI_PRO', t0, false) };
const dblJson = JSON.stringify([
  { group: 'model-group-a', weekly: { remainingPercent: 97 }, fiveHour: { remainingPercent: 90 } },
  { group: 'model-group-b', weekly: { remainingPercent: 100 }, fiveHour: { remainingPercent: 100 } }
]);
engine.importUsageText(dblJson, dblState, { now: t0, sourceUrl: 'cli://agy-usage-json', sourceLabel: '🟢 LIVE CLI' });
const dblG = dblState.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_GEMINI);
const dblC = dblState.pools.find((p) => p.poolId === engine.POOL_IDS.AGY_CLAUDE);
assert.strictEqual(Math.round(engine.primaryRatio(dblG) * 100), 90, 'AGY Google 5h must stay 90%, NOT be overwritten by 100%!');
assert.strictEqual(Math.round(engine.secondaryRatio(dblG) * 100), 97, 'AGY Google weekly must stay 97%!');
assert.strictEqual(Math.round(engine.primaryRatio(dblC) * 100), 100, '2nd model group 5h must route to AGY Claude!');
assert.strictEqual(Math.round(engine.secondaryRatio(dblC) * 100), 100, '2nd model group weekly must route to AGY Claude!');

// 20. v2.2.0 Unified JSON Reader: parse web[] (Gemini App & NotebookLM Thai tab output) cleanly in 1 shot!
const webJsonState = { email: 't@gmail.com', planId: 'AI_PRO', pools: engine.buildPools('AI_PRO', t0, false) };
const webUnifiedJson = JSON.stringify({
  web: {
    status: 'ok',
    items: [
      { service: 'Gemini App', pct_used: 64, reset_at: 'Resets in 2h 15m', note: 'active' },
      { service: 'NotebookLM', pct_used: 88, reset_at: 'Resets in 1h 30m', note: 'limit' }
    ]
  }
});
const rWebJson = engine.importUsageText(webUnifiedJson, webJsonState, {
  now: t0,
  sourceUrl: 'local://unified-json',
  sourceLabel: '🟢 Unified JSON'
});
assert(rWebJson.count >= 2, 'Must parse both Gemini App & NotebookLM from unified web[] JSON');
const wGem = webJsonState.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP);
const wNb = webJsonState.pools.find((p) => p.poolId === engine.POOL_IDS.NOTEBOOK_LM);
assert.strictEqual(Math.round(engine.primaryRatio(wGem) * 100), 36, 'Gemini 64% used = 36% left');
assert.strictEqual(Math.round(engine.primaryRatio(wNb) * 100), 12, 'NotebookLM 88% used = 12% left');
assert.strictEqual(wGem.hasVerifiedData, true);
assert.strictEqual(wNb.hasVerifiedData, true);

// 21. v2.2.1 Exact NotebookLM EylDcb batchexecute RPC dual-window (5h rolling + 7d weekly + exact epoch reset)
const nblmState = { email: 't@gmail.com', planId: 'AI_PRO', pools: engine.buildPools('AI_PRO', t0, false) };
const r5h = Math.floor((t0 + 2 * 3600 * 1000) / 1000);
const r7d = Math.floor((t0 + 3 * 24 * 3600 * 1000) / 1000);
const nblmRpcJson = JSON.stringify({
  notebooklmWindows: [
    { type: 1, remainingPercent: 62, resetAtEpochSec: r5h },
    { type: 2, remainingPercent: 45, resetAtEpochSec: r7d }
  ]
});
const rNblm = engine.importUsageText(nblmRpcJson, nblmState, {
  now: t0,
  sourceUrl: 'https://notebooklm.google.com/',
  sourceLabel: '🟢 NotebookLM RPC (EylDcb)'
});
assert.strictEqual(rNblm.count, 2, 'Must parse both 5h rolling & 7d weekly windows from EylDcb RPC');
const nblmPool = nblmState.pools.find((p) => p.poolId === engine.POOL_IDS.NOTEBOOK_LM);
assert.strictEqual(Math.round(engine.primaryRatio(nblmPool) * 100), 62);
assert.strictEqual(Math.round(engine.secondaryRatio(nblmPool) * 100), 45);
assert.strictEqual(nblmPool.hasVerifiedData, true);
assert.strictEqual(nblmPool.resetAt, r5h * 1000);
assert.strictEqual(nblmPool.secondaryResetAt, r7d * 1000);

// 22. v2.2.2 Exact Gemini App Usage Thai DOM parser (`https://gemini.google.com/usage`: "ใช้ไปแล้ว X%" -> invert to remaining)
const gemUsageState = { email: 't@gmail.com', planId: 'AI_PRO', pools: engine.buildPools('AI_PRO', t0, false) };
const gemUsageThai = `ขีดจำกัดการใช้งาน PRO
ขีดจำกัดของแพ็กเกจจะเป็นตัวกำหนดว่าคุณจะใช้ Gemini ได้มากน้อยแค่ไหนเมื่อเวลาผ่านไป
เพิ่งอัปเดตเมื่อครู่นี้
การใช้งานปัจจุบัน
ใช้ไปแล้ว 22%
รีเซ็ตเวลา 17:28
ขีดจำกัดรายสัปดาห์
ใช้ไปแล้ว 7%
รีเซ็ตวันที่ 4 ม.ค. เวลา 7:28
รับการใช้งานเพิ่มขึ้น 5 เท่าด้วย AI Ultra`;
const rGemUsage = engine.importUsageText(gemUsageThai, gemUsageState, {
  now: new Date(2026, 11, 29, 10, 0, 0).getTime(),
  sourceUrl: 'https://gemini.google.com/usage',
  sourceLabel: '🟢 Chrome/Edge Live Sync'
});
assert.strictEqual(rGemUsage.count, 2, 'Must parse both current & weekly windows from Thai Gemini usage DOM');
const gUsagePool = gemUsageState.pools.find((p) => p.poolId === engine.POOL_IDS.GEMINI_APP);
assert.strictEqual(Math.round(engine.primaryRatio(gUsagePool) * 100), 78, '22% used MUST invert to 78% remaining!');
assert.strictEqual(Math.round(engine.secondaryRatio(gUsagePool) * 100), 93, '7% used MUST invert to 93% remaining!');
assert.strictEqual(gUsagePool.hasVerifiedData, true);
assert.strictEqual(gUsagePool.resetAt, new Date(2026, 11, 29, 17, 28, 0).getTime());
assert.strictEqual(gUsagePool.secondaryResetAt, new Date(2027, 0, 4, 7, 28, 0).getTime());

console.log('ALL 22 V2.2.2 TESTS PASSED (GEMINI THAI USAGE DOM, NOTEBOOKLM EYLDCB RPC HARDENED, UNIFIED JSON, AGY & OTA)! 🌿🐱');


