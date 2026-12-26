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

console.log('ALL DUAL-WINDOW SHARED-POOL WINDOWS ENGINE TESTS PASSED! 🌿🐱');
