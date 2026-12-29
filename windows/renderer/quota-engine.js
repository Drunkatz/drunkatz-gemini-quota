(function (root, factory) {
  if (typeof module === 'object' && module.exports) {
    module.exports = factory();
  } else {
    root.CatnipEngine = factory();
  }
})(typeof self !== 'undefined' ? self : this, function () {
  const PLANS = {
    FREE: { id: 'FREE', titleTh: 'Free (ไม่มีแพ็กเกจ AI)', badgeShort: 'FREE', priceHint: 'ฟรี • Auto model • 32K ctx', mult: 1, flow: 50, hasNeon: false, hasCarbon: false, hasClaude: false, hasUltra: false, isWorkspace: false },
    AI_PLUS: { id: 'AI_PLUS', titleTh: 'Google AI Plus', badgeShort: 'AI PLUS', priceHint: '$4.99/เดือน • 2x ฟรี • 400 GB', mult: 2, flow: 200, hasNeon: false, hasCarbon: false, hasClaude: false, hasUltra: false, isWorkspace: false },
    AI_PRO: { id: 'AI_PRO', titleTh: 'Google AI Pro', badgeShort: 'AI PRO', priceHint: '$19.99/เดือน • 4x ฟรี • 1M ctx • 5 TB', mult: 4, flow: 1000, hasNeon: true, hasCarbon: false, hasClaude: true, hasUltra: false, isWorkspace: false },
    AI_ULTRA_5X: { id: 'AI_ULTRA_5X', titleTh: 'Google AI Ultra (5x)', badgeShort: 'ULTRA 5X', priceHint: '$99.99/เดือน • 5x Pro • 20 TB', mult: 20, flow: 5000, hasNeon: true, hasCarbon: true, hasClaude: true, hasUltra: true, isWorkspace: false },
    AI_ULTRA_20X: { id: 'AI_ULTRA_20X', titleTh: 'Google AI Ultra (20x)', badgeShort: 'ULTRA 20X', priceHint: '$199.99/เดือน • 20x Pro • 30 TB', mult: 80, flow: 25000, hasNeon: true, hasCarbon: true, hasClaude: true, hasUltra: true, isWorkspace: false },
    WORKSPACE_TEAM_STANDARD: { id: 'WORKSPACE_TEAM_STANDARD', titleTh: 'Workspace Team Standard', badgeShort: 'TEAM STD', priceHint: 'Gemini for Business (~1x Pro)', mult: 4, flow: 1000, hasNeon: true, hasCarbon: false, hasClaude: true, hasUltra: false, isWorkspace: true },
    WORKSPACE_TEAM_PREMIUM: { id: 'WORKSPACE_TEAM_PREMIUM', titleTh: 'Workspace Team Premium', badgeShort: 'TEAM PRO', priceHint: 'Gemini for Business (5x Std)', mult: 20, flow: 5000, hasNeon: true, hasCarbon: true, hasClaude: true, hasUltra: false, isWorkspace: true },
    WORKSPACE_PAYG: { id: 'WORKSPACE_PAYG', titleTh: 'Workspace Pay-As-You-Go', badgeShort: 'WS PAYG', priceHint: 'คิดตามโทเค็นผ่านเครดิตองค์กร', mult: 40, flow: 10000, hasNeon: true, hasCarbon: true, hasClaude: true, hasUltra: false, isWorkspace: true }
  };

  const POOL_IDS = {
    GEMINI_APP: 'pool_gemini_app',
    AGY_GEMINI: 'pool_agy_gemini',
    AGY_CLAUDE: 'pool_agy_claude',
    FLOW_CREDITS: 'pool_flow_credits',
    NOTEBOOK_LM: 'pool_notebooklm',
    ANDROID_STUDIO: 'pool_android_studio_api',
    AI_STUDIO: 'pool_aistudio_api',
    VERTEX_AI: 'pool_vertex_ai_gcp',
    WHISK: 'pool_whisk',
    JULES_CLI: 'pool_jules_cli',
    PROJECT_GENIE: 'pool_project_genie'
  };

  const SOURCE_KINDS = {
    LIVE_CLI: 'LIVE_CLI',
    LIVE_GCP_API: 'LIVE_GCP_API',
    EXTENSION: 'EXTENSION',
    UI_ONLY: 'UI_ONLY'
  };

  const SOURCE_BADGES = {
    LIVE_CLI: { label: '🟢 LIVE CLI', short: 'CLI', color: '#34f5b5' },
    LIVE_GCP_API: { label: '🟢 LIVE GCP', short: 'GCP', color: '#22d3ee' },
    EXTENSION: { label: '🧩 EXT SYNC', short: 'EXT', color: '#a78bfa' },
    UI_ONLY: { label: '📋 UI-ONLY', short: 'UI', color: '#ffb84d' }
  };

  const DUR_5H = 5 * 60 * 60 * 1000;
  const DUR_DAY = 24 * 60 * 60 * 1000;
  const DUR_WEEK = 7 * 24 * 60 * 60 * 1000;
  const DUR_MONTH = 30 * 24 * 60 * 60 * 1000;

  function buildPools(planId, now = Date.now(), seedDemo = true) {
    const p = PLANS[planId] || PLANS.AI_PRO;
    const reset5h = now + (3 * 60 + 42) * 60 * 1000;
    const resetDaily = now + 14 * 60 * 60 * 1000;
    const resetWeekly = now + 4 * 24 * 60 * 60 * 1000;
    const resetMonthly = now + 18 * 24 * 60 * 60 * 1000;
    const demo = (lim, r, lock = false) => (!seedDemo || lock || lim <= 0) ? 0 : Math.min(lim, Math.max(0, Math.floor(lim * r)));

    const geminiLimit = 250 * p.mult;
    const geminiWeekly = geminiLimit * 6;
    const nblmLimit = 100 * p.mult;
    const nblmWeekly = nblmLimit * 5;
    const asDaily = p.hasNeon ? 240 : 60;
    const asMonthly = p.hasNeon ? 4500 : 1200;
    const aiDaily = p.hasNeon ? 1000 : 500;
    const aiMonthly = p.hasNeon ? 25000 : 12000;
    const whiskDaily = 30 * Math.max(1, p.mult / 2);
    const whiskWeekly = whiskDaily * 5;
    const julesDaily = p.hasNeon ? 60 : 15;
    const julesWeekly = julesDaily * 5;
    const flowDailyBurst = Math.max(50, Math.round(p.flow * 0.25));

    return [
      {
        poolId: POOL_IDS.GEMINI_APP,
        category: 'GEMINI',
        titleTh: 'Pool รวม Gemini App (แชต + ภาพ + Task + Veo)',
        unitNameTh: 'CU',
        limitUnits: geminiLimit,
        usedUnits: demo(geminiLimit, 0.34),
        windowLabel: 'รอบ 5 ชม.',
        resetAt: reset5h,
        primaryDurationMs: DUR_5H,
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: geminiWeekly,
        secondaryUsedUnits: demo(geminiWeekly, 0.22),
        secondaryResetAt: resetWeekly,
        secondaryDurationMs: DUR_WEEK,
        secondaryBurnScale: 1,
        locked: false,
        shared: true,
        notesTh: 'แชร์ compute ก้อนเดียวกันทั้ง Neon, Carbon, Helium, Deep Research, Nano Banana 3 และ Veo — นับควบคู่ทั้งรอบ 5 ชม. และเพดานรายสัปดาห์!'
      },
      {
        poolId: POOL_IDS.AGY_GEMINI,
        category: 'ANTIGRAVITY',
        titleTh: 'Pool รวม AGY Google Models (Neon/Carbon/Helium/Hydrogen)',
        unitNameTh: '% Pool',
        limitUnits: 100,
        usedUnits: demo(100, 0.36),
        windowLabel: p.hasNeon ? 'รอบ 5 ชม.' : 'รายวัน',
        resetAt: p.hasNeon ? reset5h : resetDaily,
        primaryDurationMs: p.hasNeon ? DUR_5H : DUR_DAY,
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: 100,
        secondaryUsedUnits: demo(100, 0.24),
        secondaryResetAt: resetWeekly,
        secondaryDurationMs: DUR_WEEK,
        secondaryBurnScale: 0.25,
        locked: false,
        shared: true,
        notesTh: 'โมเดล Google ใน Antigravity แชร์ Pool เดียวกัน ครบทั้งรอบ 5 ชม. และเพดานรายสัปดาห์ (Carbon ~2.2x, Neon 1x, Helium ~0.25x)'
      },
      {
        poolId: POOL_IDS.AGY_CLAUDE,
        category: 'ANTIGRAVITY',
        titleTh: 'Pool รวม AGY Claude (Opus 5.5 + Sonnet 5.5)',
        unitNameTh: '% Pool',
        limitUnits: p.hasClaude ? 100 : 0,
        usedUnits: demo(100, 0.52, !p.hasClaude),
        windowLabel: 'รอบ 5 ชม.',
        resetAt: reset5h,
        primaryDurationMs: DUR_5H,
        secondaryWindowLabel: p.hasClaude ? 'เพดานรายสัปดาห์' : '',
        secondaryLimitUnits: p.hasClaude ? 100 : 0,
        secondaryUsedUnits: demo(100, 0.31, !p.hasClaude),
        secondaryResetAt: resetWeekly,
        secondaryDurationMs: DUR_WEEK,
        secondaryBurnScale: 0.25,
        locked: !p.hasClaude,
        shared: true,
        notesTh: p.isWorkspace ? 'Workspace ใช้ผ่าน Org PAYG Credits ร่วมกันทั้ง Opus & Sonnet' : 'Opus 5.5 และ Sonnet 5.5 แชร์ Pool เดียวกันทั้งรอบ 5 ชม. และรายสัปดาห์ (Opus ~2.5x)'
      },
      {
        poolId: POOL_IDS.FLOW_CREDITS,
        category: 'FLOW',
        titleTh: 'กระเป๋าเครดิตรวม Google Flow (AI Credits)',
        unitNameTh: 'เครดิต',
        limitUnits: p.flow,
        usedUnits: demo(p.flow, 0.28),
        windowLabel: p.id === 'FREE' ? 'รายวัน' : 'เครดิตรายเดือน',
        resetAt: p.id === 'FREE' ? resetDaily : resetMonthly,
        primaryDurationMs: p.id === 'FREE' ? DUR_DAY : DUR_MONTH,
        secondaryWindowLabel: p.id === 'FREE' ? 'เพดานรายเดือน' : 'ลิมิตเร่งด่วนรายวัน',
        secondaryLimitUnits: p.id === 'FREE' ? 500 : flowDailyBurst,
        secondaryUsedUnits: p.id === 'FREE' ? demo(500, 0.22) : demo(flowDailyBurst, 0.20),
        secondaryResetAt: p.id === 'FREE' ? resetMonthly : resetDaily,
        secondaryDurationMs: p.id === 'FREE' ? DUR_MONTH : DUR_DAY,
        secondaryBurnScale: 1,
        locked: false,
        shared: true,
        notesTh: `กระเป๋าเดียวใช้ร่วมกัน: 10วิ 720p = 30 cr | 360p = 10 cr | Veo Lite = ${p.hasUltra ? 5 : 10} cr`
      },
      {
        poolId: POOL_IDS.NOTEBOOK_LM,
        category: 'NOTEBOOK_LM',
        titleTh: 'Pool รวม NotebookLM (Audio + Video + Chat)',
        unitNameTh: 'CU',
        limitUnits: nblmLimit,
        usedUnits: demo(nblmLimit, 0.24),
        windowLabel: 'รอบ 5 ชม.',
        resetAt: reset5h,
        primaryDurationMs: DUR_5H,
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: nblmWeekly,
        secondaryUsedUnits: demo(nblmWeekly, 0.18),
        secondaryResetAt: resetWeekly,
        secondaryDurationMs: DUR_WEEK,
        secondaryBurnScale: 1,
        locked: false,
        shared: true,
        notesTh: 'Audio Overview, Video Overview และ Chat หักจาก compute pool เดียวกันทั้งรอบ 5 ชม. และรายสัปดาห์!'
      },
      {
        poolId: POOL_IDS.ANDROID_STUDIO,
        category: 'OTHERS',
        titleTh: 'Android Studio Gemini API (Pool แยกอิสระ)',
        unitNameTh: 'คำสั่ง',
        limitUnits: asDaily,
        usedUnits: demo(asDaily, 0.12),
        windowLabel: 'รายวัน',
        resetAt: resetDaily,
        primaryDurationMs: DUR_DAY,
        secondaryWindowLabel: 'เพดานรายเดือน',
        secondaryLimitUnits: asMonthly,
        secondaryUsedUnits: demo(asMonthly, 0.16),
        secondaryResetAt: resetMonthly,
        secondaryDurationMs: DUR_MONTH,
        secondaryBurnScale: 1,
        locked: false,
        shared: false,
        notesTh: 'Pool แยกจาก Antigravity! ใช้ช่วยเขียนโค้ด/Compose UI ใน Android Studio'
      },
      {
        poolId: POOL_IDS.AI_STUDIO,
        category: 'OTHERS',
        titleTh: 'Google AI Studio API (Pool แยกอิสระ 100%)',
        unitNameTh: 'req',
        limitUnits: aiDaily,
        usedUnits: 0,
        windowLabel: 'รายวัน (API)',
        resetAt: resetDaily,
        primaryDurationMs: DUR_DAY,
        secondaryWindowLabel: 'เพดานรายเดือน',
        secondaryLimitUnits: aiMonthly,
        secondaryUsedUnits: 0,
        secondaryResetAt: resetMonthly,
        secondaryDurationMs: DUR_MONTH,
        secondaryBurnScale: 1,
        locked: false,
        shared: false,
        notesTh: 'Pool แยก 100% จากแอป Gemini & AGY — ใช้รันสคริปต์/สรุปเอกสารผ่าน API ได้เลย!'
      },
      {
        poolId: POOL_IDS.WHISK,
        category: 'OTHERS',
        titleTh: 'Whisk Image Remix (Pool แยกอิสระ)',
        unitNameTh: 'ภาพ',
        limitUnits: whiskDaily,
        usedUnits: 0,
        windowLabel: 'รายวัน',
        resetAt: resetDaily,
        primaryDurationMs: DUR_DAY,
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: whiskWeekly,
        secondaryUsedUnits: 0,
        secondaryResetAt: resetWeekly,
        secondaryDurationMs: DUR_WEEK,
        secondaryBurnScale: 1,
        locked: false,
        shared: false,
        notesTh: 'Pool แยกจากแอป Gemini! รีมิกซ์ภาพปกได้โดยไม่กินรอบ 5 ชม. Gemini'
      },
      {
        poolId: POOL_IDS.JULES_CLI,
        category: 'OTHERS',
        titleTh: 'Jules & Gemini CLI (Pool แยกอิสระ)',
        unitNameTh: 'งาน',
        limitUnits: julesDaily,
        usedUnits: demo(julesDaily, 0.2),
        windowLabel: 'รายวัน',
        resetAt: resetDaily,
        primaryDurationMs: DUR_DAY,
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: julesWeekly,
        secondaryUsedUnits: demo(julesWeekly, 0.24),
        secondaryResetAt: resetWeekly,
        secondaryDurationMs: DUR_WEEK,
        secondaryBurnScale: 1,
        locked: false,
        shared: false,
        notesTh: 'งานโค้ดอัตโนมัติใน GitHub & CLI แยกจาก Antigravity'
      },
      {
        poolId: POOL_IDS.PROJECT_GENIE,
        category: 'OTHERS',
        titleTh: 'Project Genie (World Model — เฉพาะ Ultra)',
        unitNameTh: 'เซสชัน',
        limitUnits: p.hasUltra ? 10 : 0,
        usedUnits: 0,
        windowLabel: 'รายวัน',
        resetAt: resetDaily,
        primaryDurationMs: DUR_DAY,
        secondaryWindowLabel: p.hasUltra ? 'เพดานรายเดือน' : '',
        secondaryLimitUnits: p.hasUltra ? 150 : 0,
        secondaryUsedUnits: 0,
        secondaryResetAt: resetMonthly,
        secondaryDurationMs: DUR_MONTH,
        secondaryBurnScale: 1,
        locked: !p.hasUltra,
        shared: false,
        sourceKind: SOURCE_KINDS.UI_ONLY,
        hasVerifiedData: false,
        notesTh: 'สร้างโลก 3D โต้ตอบได้ (เฉพาะ Ultra — UI-Only)'
      },
      {
        poolId: POOL_IDS.VERTEX_AI,
        category: 'OTHERS',
        titleTh: 'Vertex AI (GCP Cloud Monitoring)',
        unitNameTh: 'RPM',
        limitUnits: 300,
        usedUnits: 0,
        windowLabel: 'Peak 60 นาที (GCP)',
        resetAt: resetDaily,
        primaryDurationMs: DUR_DAY,
        secondaryWindowLabel: '',
        secondaryLimitUnits: 0,
        secondaryUsedUnits: 0,
        secondaryResetAt: 0,
        secondaryDurationMs: 0,
        secondaryBurnScale: 1,
        locked: false,
        shared: false,
        sourceKind: SOURCE_KINDS.LIVE_GCP_API,
        hasVerifiedData: false,
        gcpMeta: null,
        notesTh: 'ดึง Peak/Limit และ Token Count จริงจาก Google Cloud Monitoring API (aiplatform.googleapis.com)'
      }
    ].map((pool) => {
      if (!pool.sourceKind) {
        if (pool.poolId === POOL_IDS.AGY_GEMINI || pool.poolId === POOL_IDS.AGY_CLAUDE) {
          pool.sourceKind = SOURCE_KINDS.LIVE_CLI;
        } else if (pool.poolId === POOL_IDS.VERTEX_AI || pool.poolId === POOL_IDS.AI_STUDIO) {
          pool.sourceKind = SOURCE_KINDS.LIVE_GCP_API;
        } else {
          pool.sourceKind = SOURCE_KINDS.UI_ONLY;
        }
      }
      if (typeof pool.hasVerifiedData !== 'boolean') {
        pool.hasVerifiedData = false;
      }
      return pool;
    });
  }

  function hasSecondary(pool) {
    return !!(pool && !pool.locked && pool.secondaryWindowLabel && pool.secondaryLimitUnits > 0);
  }

  function primaryRemaining(pool) {
    if (!pool || pool.locked || pool.limitUnits <= 0) return 0;
    return Math.max(0, pool.limitUnits - (pool.usedUnits || 0));
  }

  function primaryRatio(pool) {
    if (!pool || pool.locked || pool.limitUnits <= 0) return 0;
    return Math.min(1, Math.max(0, primaryRemaining(pool) / pool.limitUnits));
  }

  function secondaryRemaining(pool) {
    if (!hasSecondary(pool)) return 0;
    return Math.max(0, pool.secondaryLimitUnits - (pool.secondaryUsedUnits || 0));
  }

  function secondaryRatio(pool) {
    if (!hasSecondary(pool)) return 1;
    return Math.min(1, Math.max(0, secondaryRemaining(pool) / pool.secondaryLimitUnits));
  }

  function isSecondaryBottleneck(pool) {
    return hasSecondary(pool) && secondaryRatio(pool) < primaryRatio(pool);
  }

  function poolRatio(pool) {
    if (!pool || pool.locked || pool.limitUnits <= 0) return 0;
    return hasSecondary(pool) ? Math.min(primaryRatio(pool), secondaryRatio(pool)) : primaryRatio(pool);
  }

  function poolRemaining(pool) {
    if (!pool || pool.locked || pool.limitUnits <= 0) return 0;
    if (!hasSecondary(pool)) return primaryRemaining(pool);
    if (String(pool.unitNameTh || '').includes('%')) {
      return pool.limitUnits * poolRatio(pool);
    }
    return Math.min(primaryRemaining(pool), secondaryRemaining(pool));
  }

  function deriveBuckets(planId, pools) {
    const p = PLANS[planId] || PLANS.AI_PRO;
    const map = Object.fromEntries(pools.map((x) => [x.poolId, x]));
    const hasAgyCarbon = p.hasNeon;

    const mk = (id, poolId, subGroup, modelName, titleTh, unitTh, cost, modelLocked = false, step = 1, notesTh = '') => {
      const pool = map[poolId];
      const locked = modelLocked || !pool || pool.locked || pool.limitUnits <= 0;
      const isPct = unitTh.includes('%');
      const limit = locked ? 0 : (isPct ? pool.limitUnits : Math.floor(pool.limitUnits / cost));
      const rem = locked ? 0 : (isPct ? Math.round(poolRemaining(pool)) : Math.floor(poolRemaining(pool) / cost));
      return {
        id, poolId, category: pool ? pool.category : 'OTHERS',
        subGroup, modelName, titleTh, unitTh, costPerAction: cost,
        limit, remaining: rem, used: Math.max(0, limit - rem),
        ratio: locked ? 0 : poolRatio(pool),
        windowLabel: pool ? pool.windowLabel : '',
        resetAt: pool ? pool.resetAt : Date.now(),
        locked, shared: pool ? pool.shared : false, step, notesTh
      };
    };

    return [
      // 1. GEMINI APP (SHARED)
      mk('gemini_qa_neon', POOL_IDS.GEMINI_APP, 'ถามตอบ (แชร์ Pool Gemini)', 'Gemini 4 Neon', 'ถามตอบ Reasoning (Neon)', 'ข้อความสูงสุด*', 8, !p.hasNeon, 1, 'กิน ~8 CU/ข้อความ จาก Pool รวม Gemini'),
      mk('gemini_qa_carbon', POOL_IDS.GEMINI_APP, 'ถามตอบ (แชร์ Pool Gemini)', 'Gemini 4 Carbon', 'ถามตอบ Frontier (Carbon)', 'ข้อความสูงสุด*', 20, !p.hasCarbon, 1, 'กิน ~20 CU/ข้อความ (เฉพาะ Ultra/Team Pro)'),
      mk('gemini_qa_helium', POOL_IDS.GEMINI_APP, 'ถามตอบ (แชร์ Pool Gemini)', 'Gemini Helium', 'ถามตอบเร็ว (Helium Fast)', 'ข้อความสูงสุด*', 2, false, 1, 'ประหยัดสุด ~2 CU/ข้อความ (ถูกกว่า Neon 4 เท่า)'),
      mk('gemini_task_deep_research', POOL_IDS.GEMINI_APP, 'Task (แชร์ Pool Gemini)', 'Deep Research', 'Deep Research รายงานเจาะลึก', 'รายงานสูงสุด*', 45, false, 1, 'กิน ~45 CU/รายงาน จาก Pool รวม Gemini'),
      mk('gemini_task_deep_think', POOL_IDS.GEMINI_APP, 'Task (แชร์ Pool Gemini)', 'Deep Think & Scheduled', 'Deep Think & Scheduled Tasks', 'งานสูงสุด*', 35, !p.hasNeon, 1, 'กิน ~35 CU/งาน จาก Pool รวม Gemini'),
      mk('gemini_image_nanobanana', POOL_IDS.GEMINI_APP, 'เจนภาพ (แชร์ Pool Gemini)', 'Nano Banana 3 / Imagen 4', 'เจนภาพนิ่ง & ปกคอนเทนต์', 'ภาพสูงสุด*', 10, false, 1, 'กิน ~10 CU/ภาพ (โยกไป Whisk เพื่อเซฟ Pool นี้!)'),
      mk('gemini_video_veo10s', POOL_IDS.GEMINI_APP, 'เจนวีดิโอ 10 วิ (แชร์ Pool Gemini)', 'Veo 3.1 / Omni Flash 1.2', 'เจนวิดีโอ ~10 วิ ในแอป Gemini', 'คลิปสูงสุด*', 80, false, 1, 'กิน compute หนักสุด (~80 CU/คลิป) จาก Pool Gemini'),

      // 2. ANTIGRAVITY (2 SHARED POOLS: GOOGLE + CLAUDE)
      mk('agy_google_neon', POOL_IDS.AGY_GEMINI, 'Google Models (แชร์ Pool AGY Google)', 'Gemini Neon (AGY)', 'AGY Gemini Neon (1x burn)', '% Pool รวม', 5, !p.hasNeon, 1, 'แชร์ Pool เดียวกับ Carbon/Helium/Hydrogen — ใช้ลดลงพร้อมกัน!'),
      mk('agy_google_carbon', POOL_IDS.AGY_GEMINI, 'Google Models (แชร์ Pool AGY Google)', 'Gemini Carbon (AGY)', 'AGY Gemini Carbon (2.2x burn)', '% Pool รวม', 11, !hasAgyCarbon, 1, 'แชร์ Pool เดียวกับ Neon — ไม่ใช้ Carbon เลย โควต้าก็ลดตาม Pool รวม!'),
      mk('agy_google_helium', POOL_IDS.AGY_GEMINI, 'Google Models (แชร์ Pool AGY Google)', 'Gemini Helium (AGY)', 'AGY Gemini Helium (0.25x ประหยัดสุด)', '% Pool รวม', 1.5, false, 1, 'เผาช้ากว่า Neon ~4 เท่า เหมาะเป็น Executor หลัก'),
      mk('agy_google_hydrogen', POOL_IDS.AGY_GEMINI, 'Google Models (แชร์ Pool AGY Google)', 'Hydrogen / Orchestrator', 'AGY Hydrogen / Orchestrator', '% Pool รวม', 3, false, 1, 'แชร์ Pool AGY Google — จับคู่ Planner + Helium Executor'),
      mk('agy_claude_opus', POOL_IDS.AGY_CLAUDE, 'Claude Models (แชร์ Pool AGY Claude)', 'Claude Opus 5.5 (AGY)', 'AGY Claude Opus 5.5 (2.5x burn)', '% Pool รวม', 10, !p.hasClaude, 1, 'แชร์ Pool เดียวกับ Sonnet 5.5 แต่เผาเร็วกว่า ~2.5x'),
      mk('agy_claude_sonnet', POOL_IDS.AGY_CLAUDE, 'Claude Models (แชร์ Pool AGY Claude)', 'Claude Sonnet 5.5 (AGY)', 'AGY Claude Sonnet 5.5 (1x burn)', '% Pool รวม', 4, !p.hasClaude, 1, 'แชร์ Pool เดียวกับ Opus 5.5 แต่ประหยัดกว่า ~2.5 เท่า'),

      // 3. FLOW (SHARED CREDIT WALLET)
      mk('flow_10s_720p', POOL_IDS.FLOW_CREDITS, 'กระเป๋าเครดิต Flow', 'Omni Flash 1.2 (720p)', 'Flow คลิป 10 วิ 720p (30 cr)', 'คลิปสูงสุด*', 30, false, 1, 'หัก 30 เครดิต/คลิป จากกระเป๋ารวม Flow'),
      mk('flow_10s_360p', POOL_IDS.FLOW_CREDITS, 'กระเป๋าเครดิต Flow', 'Omni Flash 1.2 (360p)', 'Flow ดราฟต์ 10 วิ 360p (10 cr)', 'คลิปสูงสุด*', 10, false, 1, 'ประหยัดกว่า 720p 3 เท่า ใช้เทสต์มุมกล้องก่อน'),
      mk('flow_veo_lite', POOL_IDS.FLOW_CREDITS, 'กระเป๋าเครดิต Flow', 'Veo 3.1 Lite (4-8 วิ)', `Flow Veo 3.1 Lite (${p.hasUltra ? 5 : 10} cr)`, 'คลิปสูงสุด*', p.hasUltra ? 5 : 10, false, 1, 'หักจากกระเป๋าเครดิตรวม Flow'),
      mk('flow_upscale_4k', POOL_IDS.FLOW_CREDITS, 'กระเป๋าเครดิต Flow (Ultra)', 'Flow 4K Upscale', 'อัปสเกล 4K (20 cr)', 'คลิปสูงสุด*', 20, !p.hasUltra, 1, 'รองรับเฉพาะ Google AI Ultra'),

      // 4. NOTEBOOKLM (SHARED)
      mk('nblm_audio_overview', POOL_IDS.NOTEBOOK_LM, 'แชร์ Pool NotebookLM', 'Audio Overview', 'พอดแคสต์ Audio Overview', 'ตอนสูงสุด*', 25, false, 1, 'กิน ~25 CU/ตอน จาก Pool NotebookLM'),
      mk('nblm_video_overview', POOL_IDS.NOTEBOOK_LM, 'แชร์ Pool NotebookLM', 'Video / Cinematic', 'Video Overview / สไลด์สรุป', 'คลิปสูงสุด*', 45, false, 1, 'กิน ~45 CU/คลิป จาก Pool NotebookLM'),
      mk('nblm_chat_queries', POOL_IDS.NOTEBOOK_LM, 'แชร์ Pool NotebookLM', 'Gemini Notebook Chat', 'ถามตอบ & สรุปเอกสาร', 'คำถามสูงสุด*', 2, false, 5, 'กิน ~2 CU/คำถาม จาก Pool NotebookLM'),

      // 5. INDEPENDENT POOLS
      mk('other_android_studio_api', POOL_IDS.ANDROID_STUDIO, 'Android Studio API (แยก Pool)', 'Gemini in Android Studio', 'Android Studio Gemini API & Agent', 'คำสั่ง/วัน', 1, false, 10, 'แยกจาก Antigravity! (~25K token/คำสั่ง)'),
      mk('other_aistudio_api', POOL_IDS.AI_STUDIO, 'Developer API (แยก Pool)', 'Google AI Studio API', 'AI Studio API RPD & Token', 'req/วัน', 1, false, 25, 'แยก 100% จากแอป Gemini & AGY! (~1M TPM)'),
      mk('other_whisk', POOL_IDS.WHISK, 'Google Labs (แยก Pool)', 'Whisk Image Remix', 'Whisk ผสมสไตล์ภาพ', 'ภาพ/วัน', 1, false, 1, 'แยกจากแอป Gemini! ใช้ทำปกแทนได้ไม่กินรอบ 5 ชม.'),
      mk('other_jules_cli', POOL_IDS.JULES_CLI, 'Coding Agents (แยก Pool)', 'Jules & Gemini CLI', 'Jules / Gemini CLI Tasks', 'งาน/วัน', 1, false, 1, 'แยกจาก Antigravity สำหรับงาน GitHub/CLI'),
      mk('other_project_genie', POOL_IDS.PROJECT_GENIE, 'Interactive World (แยก Pool)', 'Project Genie', 'Project Genie (World Model)', 'เซสชัน/วัน', 1, !p.hasUltra, 1, 'เฉพาะ Google AI Ultra')
    ];
  }

  function applyAction(state, bucketId, deltaActions) {
    const buckets = deriveBuckets(state.planId, state.pools);
    const b = buckets.find((x) => x.id === bucketId);
    if (!b || b.locked) return;
    const pool = state.pools.find((x) => x.poolId === b.poolId);
    if (!pool || pool.locked) return;
    const deltaUnits = deltaActions * b.costPerAction;
    pool.usedUnits = Math.min(pool.limitUnits, Math.max(0, pool.usedUnits + deltaUnits));
    if (hasSecondary(pool)) {
      const scale = typeof pool.secondaryBurnScale === 'number' ? pool.secondaryBurnScale : 1;
      pool.secondaryUsedUnits = Math.min(
        pool.secondaryLimitUnits,
        Math.max(0, (pool.secondaryUsedUnits || 0) + deltaUnits * scale)
      );
    }
  }

  function moodStageFor(ratio) {
    if (ratio >= 0.85) return 'OVERFLOWING';
    if (ratio >= 0.35) return 'CHILL';
    if (ratio >= 0.10) return 'WITHDRAWAL';
    return 'KO_EMPTY';
  }

  function formatTokens(n) {
    if (n >= 1000000) return (n / 1000000).toFixed(1) + 'M';
    if (n >= 1000) return Math.round(n / 1000) + 'K';
    return String(n);
  }

  function formatReset(resetAt, now = Date.now()) {
    const diff = resetAt - now;
    if (diff <= 0) return 'พร้อมรีเซ็ตแล้ว';
    const mins = Math.floor(diff / 60000);
    const hrs = Math.floor(mins / 60);
    const days = Math.floor(hrs / 24);
    if (days > 0) return `${days} วัน ${hrs % 24} ชม.`;
    if (hrs > 0) return `${hrs} ชม. ${mins % 60} นาที`;
    return `${Math.max(1, mins)} นาที`;
  }

  function isPoolEnabled(state, poolId) {
    const enabled = state && Array.isArray(state.enabledPoolIds) ? state.enabledPoolIds : null;
    if (!enabled || enabled.length === 0) return true;
    return enabled.includes(poolId);
  }

  function analyze(state) {
    const plan = PLANS[state.planId] || PLANS.AI_PRO;
    const allPools = state.pools || buildPools(state.planId);
    const enabledPools = allPools.filter((x) => isPoolEnabled(state, x.poolId));
    const pools = enabledPools.length ? enabledPools : allPools;
    const buckets = deriveBuckets(state.planId, pools);
    const activePools = pools.filter((x) => !x.locked && x.limitUnits > 0);
    const livePools = activePools.filter((x) => x.sourceKind === SOURCE_KINDS.LIVE_CLI || x.sourceKind === SOURCE_KINDS.LIVE_GCP_API || x.sourceKind === SOURCE_KINDS.EXTENSION);
    const uiOnlyPools = activePools.filter((x) => !x.sourceKind || x.sourceKind === SOURCE_KINDS.UI_ONLY);
    const verifiedPools = activePools.filter((x) => x.hasVerifiedData === true);
    const basisPools = verifiedPools.length > 0 ? verifiedPools : activePools;
    const overallRatio = basisPools.length ? basisPools.reduce((s, x) => s + poolRatio(x), 0) / basisPools.length : 0;
    const overallPct = Math.round(overallRatio * 100);
    const stage = moodStageFor(overallRatio);

    const byPool = (id) => activePools.find((x) => x.poolId === id);
    const pGem = byPool(POOL_IDS.GEMINI_APP);
    const pAgyG = byPool(POOL_IDS.AGY_GEMINI);
    const pAgyC = byPool(POOL_IDS.AGY_CLAUDE);
    const pFlow = byPool(POOL_IDS.FLOW_CREDITS);
    const pNb = byPool(POOL_IDS.NOTEBOOK_LM);
    const pAs = byPool(POOL_IDS.ANDROID_STUDIO);
    const pAi = byPool(POOL_IDS.AI_STUDIO);
    const pVertex = byPool(POOL_IDS.VERTEX_AI);
    const pWhisk = byPool(POOL_IDS.WHISK);

    const gemCu = poolRemaining(pGem);
    const geminiPct = pGem ? Math.round(poolRatio(pGem) * 100) : 0;
    const agyGooglePct = pAgyG ? Math.round(poolRatio(pAgyG) * 100) : 0;
    const agyClaudePct = pAgyC && !pAgyC.locked ? Math.round(poolRatio(pAgyC) * 100) : 0;
    const flowCr = Math.floor(poolRemaining(pFlow));
    const nbCu = poolRemaining(pNb);
    const androidStudioCalls = Math.floor(poolRemaining(pAs));
    const aiStudioCalls = Math.floor(poolRemaining(pAi));
    const whiskImg = Math.floor(poolRemaining(pWhisk));

    // Non-overlapping balanced split of shared Gemini Pool (40% Text/A4 + 35% Image + 25% Veo)
    const gemBalancedNeon = Math.floor((gemCu * 0.40) / 8);
    const gemBalancedImg = Math.floor((gemCu * 0.35) / 10);
    const gemBalancedVeo = Math.floor((gemCu * 0.25) / 80);

    const flow10s720p = Math.floor(flowCr / 30);
    const flow10s360p = Math.floor(flowCr / 10);
    const flowVeoLite = Math.floor(flowCr / (plan.hasUltra ? 5 : 10));
    const total10sVideos = flow10s720p + gemBalancedVeo;
    const totalImages = whiskImg + gemBalancedImg;

    // Non-overlapping NotebookLM split (55% Studio + 45% Chat)
    const nblmBalancedAudio = Math.floor((nbCu * 0.55) / 25);
    const nblmMaxAudio = Math.floor(nbCu / 25);
    const nblmBalancedChat = Math.floor((nbCu * 0.45) / 2);

    // True Pool-Based Token Budget (NO sibling double-counting!)
    const agyGTokPerPct = plan.hasUltra ? 160000 : 35000;
    const agyCTokPerPct = plan.hasUltra ? 100000 : 22000;
    const estimatedTokens = Math.round(
      gemCu * 3800 +
      nbCu * 9000 +
      agyGooglePct * agyGTokPerPct +
      agyClaudePct * agyCTokPerPct +
      androidStudioCalls * 25000 +
      aiStudioCalls * 20000
    );

    const estimatedA4Pages = gemBalancedNeon * 16 + nblmBalancedChat * 12 + Math.min(3500, (aiStudioCalls + androidStudioCalls) * 5);

    // ONLY truly untouched independent pools that the user enabled!
    const unusedQuotas = activePools
      .filter((x) => x.usedUnits <= 0.001 && (!hasSecondary(x) || (x.secondaryUsedUnits || 0) <= 0.001))
      .map((x) => ({
        poolId: x.poolId,
        category: x.category,
        titleTh: x.titleTh,
        remainingLabel: `${Math.floor(poolRemaining(x))} ${x.unitNameTh} (100%)`,
        resetHint: formatReset(x.resetAt)
      }));

    const allocationTips = [];
    if (unusedQuotas.length) {
      allocationTips.push({
        badge: 'Pool แยกว่าง 100%',
        titleTh: `มี ${unusedQuotas.length} Pool ที่เลือกไว้ยังไม่เคยแตะเลย!`,
        detailTh: `${unusedQuotas.slice(0, 3).map((u) => u.titleTh).join(', ')} — แยกจาก Pool หลัก รีบใช้ก่อนรีเซ็ต!`
      });
    }
    if (pWhisk && whiskImg > 0 && pGem && geminiPct < 75) {
      allocationTips.push({
        badge: 'เซฟ Pool Gemini',
        titleTh: 'โยกงานเจนภาพไป Whisk เพื่อไม่กิน Pool รวม Gemini App',
        detailTh: `Whisk เหลือเต็ม ${whiskImg} ภาพ (Pool แยก) ใช้ทำปกแทนจะไม่ลด compute ของแชต Neon และ Deep Research!`
      });
    }
    if (pAgyG) {
      allocationTips.push({
        badge: 'คุมอัตราเผา Pool AGY',
        titleTh: `AGY Google แชร์ Pool เดียวกัน (${agyGooglePct}%) — ใช้ Helium งานย่อย!`,
        detailTh: `Neon/Carbon/Helium/Hydrogen ใช้ Pool เดียวกัน! สั่งงานย่อยด้วย Helium (เผาช้ากว่า Neon 4 เท่า / Carbon 9 เท่า)${pAs ? ` + โยนงาน IDE ไป Android Studio API (${androidStudioCalls} คำสั่งแยก Pool)` : ''}!`
      });
    }
    if (pFlow && flowCr >= 30) {
      allocationTips.push({
        badge: 'ประหยัดเครดิต 3x',
        titleTh: `กระเป๋า Flow (${flowCr} cr): ดราฟต์ 360p ก่อนเรนเดอร์ 720p`,
        detailTh: `เทสต์มุมกล้อง 360p (10 cr = สูงสุด ${flow10s360p} คลิป) ค่อยเจน 720p (${flow10s720p} คลิป) คุ้มกว่าเผา Pool Gemini (80 CU/คลิป)!`
      });
    }

    const alternatives = [];
    if ((pFlow || pGem) && total10sVideos <= 2) {
      alternatives.push({ areaTh: 'เจนวิดีโอ 10 วิ (Flow+Gemini Pool ตึง)', reasonTh: `เหลือ ~${total10sVideos} คลิป 720p`, tools: ['Kling 2.1', 'Runway Gen-4', 'Hailuo / MiniMax', 'Seedance'], urgent: total10sVideos === 0 });
    }
    if ((pWhisk || pGem) && totalImages <= 8) {
      alternatives.push({ areaTh: 'เจนภาพ (Whisk+Gemini Pool เหลือน้อย)', reasonTh: `เหลือ ~${totalImages} ภาพ`, tools: ['Midjourney v7', 'Flux Schnell/Pro', 'Ideogram'], urgent: totalImages === 0 });
    }
    if ((pAgyG && agyGooglePct < 25) || (pAgyC && (!plan.hasClaude || agyClaudePct < 20))) {
      alternatives.push({ areaTh: 'งานโค้ด & Agent (Pool AGY ตึง/Claude ล็อก)', reasonTh: `AGY Google Pool ${agyGooglePct}% • Claude ${plan.hasClaude ? agyClaudePct + '%' : 'ล็อก'}`, tools: ['Claude.ai / Claude Code', 'ChatGPT / Codex', 'DeepSeek V3/R1', 'Cursor'], urgent: Boolean(pAgyG && agyGooglePct < 15) });
    }
    if (!alternatives.length) {
      alternatives.push({ areaTh: 'ยังไม่ต้องหนีไปค่ายอื่นเหมียว! 🌿', reasonTh: `เฉลี่ย ${activePools.length} Pool ที่เลือกยังเหลือ ${overallPct}% (~${formatTokens(estimatedTokens)} tokens)`, tools: ['สำรองวิดีโอ: Kling/Runway', 'สำรองโค้ด: Claude.ai/DeepSeek'], urgent: false });
    }

    const moods = {
      OVERFLOWING: {
        title: 'เมาแคทนิปล้นขวดแล้วเหมียว!! 🌿🤪✨',
        bubble: 'เมาล้นขวดแล้วเหมียว!! 🌿🤪',
        msg: `โควต้าเต็มล้นทุก Pool ที่เลือก (${overallPct}%) แบ่งทำคลิป 10 วิ ~${total10sVideos} คลิป • สรุปงาน ~${estimatedA4Pages.toLocaleString()} หน้า A4 • ~${formatTokens(estimatedTokens)} tokens!`
      },
      CHILL: {
        title: 'เหมียวกำลังเคลิ้มกำลังดี 😸🌿',
        bubble: 'เคลิ้มกำลังดี~ ปั่นงานต่อ! 😸',
        msg: `เฉลี่ย ${activePools.length} Pool ที่เลือกเหลือ ${overallPct}% (~${formatTokens(estimatedTokens)} tokens) กระจายใช้งานให้คุ้มแพ็ก ${plan.badgeShort}!`
      },
      WITHDRAWAL: {
        title: 'ของเริ่มขาด!! มือสั่นแล้วเจ้านาย 😿💦',
        bubble: 'ของเริ่มขาด! มือสั่นแล้ว! 😿💦',
        msg: `Pool ที่เลือกเหลือแค่ ${overallPct}% แคทนิปจะแห้งก้นขวดแล้ว! รีบวางแผนงานหรือสลับไป AI ค่ายอื่นช่วยก่อนรอรีเซ็ต!`
      },
      KO_EMPTY: {
        title: 'ของขาด! แมวไม่ไหวแล้ว catnip หมด... เอื้อๆๆๆ 😵💀',
        bubble: 'รอ refill quota ก่อนนะครับ เอื้อๆๆๆ 😵💀',
        msg: `รอ refill quota ก่อนนะครับ เอื้อๆๆๆ (เหลือ ${overallPct}%) ตอนนี้หนีไปใช้ Kling / Midjourney / Claude.ai / ChatGPT ชั่วคราวก่อนเถอะเจ้านาย!`
      }
    };

    const mood = moods[stage];
    return {
      plan, pools, allPools, activePools, buckets, overallRatio, overallPct,
      utilizationPct: Math.max(0, Math.min(100, 100 - overallPct)),
      stage, moodTitle: mood.title, moodBubble: mood.bubble, moodMsg: mood.msg,
      shouldSwitch: overallPct < 20 || alternatives.some((a) => a.urgent),
      livePools, uiOnlyPools, verifiedCount: verifiedPools.length, hasAnyVerified: verifiedPools.length > 0,
      vertexPct: pVertex ? Math.round(poolRatio(pVertex) * 100) : 0,
      total10sVideos, flow10s720p, flow10s360p, flowVeoLite, gemBalancedVeo,
      totalImages, gemBalancedImg, whiskImg,
      audioOverviews: nblmBalancedAudio, nblmMaxAudio,
      estimatedA4Pages, estimatedTokens,
      androidStudioCalls, aiStudioCalls,
      agyGooglePct, agyClaudePct, geminiPct,
      unusedQuotas, allocationTips, alternatives
    };
  }

  function inferDurationMs(label, fallbackMs) {
    const s = String(label || '');
    if (s.includes('5 ชม')) return DUR_5H;
    if (s.includes('เดือน')) return DUR_MONTH;
    if (s.includes('สัปดาห์')) return DUR_WEEK;
    if (s.includes('วัน')) return DUR_DAY;
    return fallbackMs;
  }

  function advanceWindow(resetAt, durationMs, now) {
    const step = durationMs > 0 ? durationMs : DUR_DAY;
    let next = resetAt || now;
    if (next <= now) {
      const cycles = Math.floor((now - next) / step) + 1;
      next += cycles * step;
    }
    return next;
  }

  function applyAutoWindowResetsToList(list, now) {
    if (!Array.isArray(list)) return false;
    let changed = false;
    for (const p of list) {
      if (!p || p.locked) continue;
      if (typeof p.resetAt === 'number' && p.resetAt <= now) {
        const dur1 = p.primaryDurationMs || inferDurationMs(p.windowLabel, DUR_DAY);
        p.usedUnits = 0;
        p.resetAt = advanceWindow(p.resetAt, dur1, now);
        changed = true;
      }
      if (hasSecondary(p) && typeof p.secondaryResetAt === 'number' && p.secondaryResetAt <= now) {
        const dur2 = p.secondaryDurationMs || inferDurationMs(p.secondaryWindowLabel, DUR_WEEK);
        p.secondaryUsedUnits = 0;
        p.secondaryResetAt = advanceWindow(p.secondaryResetAt, dur2, now);
        changed = true;
      }
    }
    return changed;
  }

  function applyAutoWindowResets(state, now = Date.now()) {
    if (!state) return false;
    const c1 = applyAutoWindowResetsToList(state.pools, now);
    const c2 = applyAutoWindowResetsToList(state.realPoolsBackup, now);
    return c1 || c2;
  }

  function setPoolWindowsPercent(state, poolId, primaryPct, secondaryPct) {
    if (!state || !Array.isArray(state.pools)) return false;
    const p = state.pools.find((x) => x.poolId === poolId);
    if (!p || p.locked) return false;
    const p1 = Math.min(100, Math.max(0, Number(primaryPct)));
    if (!Number.isNaN(p1)) {
      p.usedUnits = Math.max(0, p.limitUnits * (1 - p1 / 100));
    }
    if (hasSecondary(p) && secondaryPct !== undefined && secondaryPct !== null) {
      const p2 = Math.min(100, Math.max(0, Number(secondaryPct)));
      if (!Number.isNaN(p2)) {
        p.secondaryUsedUnits = Math.max(0, p.secondaryLimitUnits * (1 - p2 / 100));
      }
    }
    return true;
  }

  function resetAllPoolsToFull(state, now = Date.now()) {
    if (!state) return;
    state.pools = buildPools(state.planId, now, false);
    state.realPoolsBackup = null;
    state.simulationLabel = null;
  }

  function dualSummary(pool) {
    if (!pool || pool.locked) return '🔒 ล็อกตามแพ็ก';
    const p1 = `${pool.windowLabel} ${Math.round(primaryRatio(pool) * 100)}% (รีเซ็ต ${formatReset(pool.resetAt)})`;
    if (!hasSecondary(pool)) return p1;
    const p2 = `${pool.secondaryWindowLabel} ${Math.round(secondaryRatio(pool) * 100)}% (รีเซ็ต ${formatReset(pool.secondaryResetAt)})`;
    const bottle = isSecondaryBottleneck(pool) ? ' ⚠️ติดเพดานรอง' : '';
    return `${p1} | ${p2}${bottle}`;
  }

  function answerQuestion(question, state) {
    const q = (question || '').toLowerCase();
    const r = analyze(state);
    const has = (...words) => words.some((w) => q.includes(w));
    const byId = (id) => r.pools.find((x) => x.poolId === id);

    if (has('รีเซ็ต', 'เมื่อไหร่', 'กี่โมง', 'สัปดาห์', 'รายเดือน', '2 ชั้น', 'reset', 'weekly', 'monthly')) {
      const lines = r.pools
        .filter((p) => !p.locked)
        .slice(0, 6)
        .map((p) => `• ${p.titleTh.split('(')[0].trim()}: ${dualSummary(p)}`)
        .join('\n');
      return `เช็กตารางโควต้า 2 รอบเวลาควบคู่ (รอบสั้น + เพดานสัปดาห์/เดือน) ⏱️📆\n${lines}`;
    }
    if (has('ยังไม่ได้ใช้', 'ยังไม่ใช้', 'unused', 'คุ้ม', 'กระจาย', 'แพ็ก', 'pool')) {
      const list = r.unusedQuotas.length
        ? r.unusedQuotas.map((u) => `• 🟢 ${u.titleTh}: ${u.remainingLabel} (รีเซ็ตใน ${u.resetHint})`).join('\n')
        : '• แตะใช้งานครบทุก Pool แยกแล้ว เก่งมากเหมียว!';
      const tips = r.allocationTips.slice(0, 3).map((t) => `💡 ${t.titleTh}: ${t.detailTh}`).join('\n');
      return `เช็ก Pool แยกที่ยังไม่เคยแตะ (ไม่นับซ้ำโมเดลใน Pool เดียวกัน!) 🌿\n\n${list}\n\n${tips}`;
    }
    if (has('notebook', 'โน้ตบุ๊ก', 'โน๊ตบุ๊ค', 'พอดแคสต์', 'podcast', 'audio')) {
      const pNb = byId(POOL_IDS.NOTEBOOK_LM);
      return `สถานะ NotebookLM (2 รอบควบคู่) 📓\n• ${dualSummary(pNb)}\n• ทำ Audio Overview ได้อีก ~${r.audioOverviews} ตอน (สูงสุด ${r.nblmMaxAudio} ตอนหากทุ่มทั้ง Pool)\n💡 โยนเอกสาร PDF หลายสิบหน้าไปสรุปใน NotebookLM เพื่อไม่กินรอบ 5 ชม. ของ Gemini App!`;
    }
    if (has('a4', 'สรุปงาน', 'เอกสาร', 'token', 'โทเค็น', 'โทเคน', 'หน้า')) {
      return `คำนวณแบบไม่นับซ้ำ Pool ให้แล้ว! 📄🧮\n• สรุปเอกสารได้อีก ~${r.estimatedA4Pages.toLocaleString()} หน้า A4\n• ปริมาณ Token จริงรวมทุก Pool: ~${formatTokens(r.estimatedTokens)} tokens\n💡 โยน PDF ยาวๆ เข้า NotebookLM หรือ AI Studio API (Pool แยก) เพื่อไม่กิน Pool แชต Gemini!`;
    }
    if (has('android studio', 'แอนดรอยด์', 'ai studio', 'api')) {
      const pAs = byId(POOL_IDS.ANDROID_STUDIO);
      const pAi = byId(POOL_IDS.AI_STUDIO);
      return `สถานะ Android Studio & Developer API (Pool แยกจาก AGY!) 🤖\n• Android Studio API: เหลือ ${r.androidStudioCalls} คำสั่ง (${dualSummary(pAs)})\n• Google AI Studio API: เหลือ ${r.aiStudioCalls} req (${dualSummary(pAi)})\n💡 กระจายงาน Refactor/Compose UI มาทางนี้เพื่อเซฟ Pool รวม Antigravity!`;
    }
    if (has('veo', 'วิดีโอ', 'วีดิโอ', 'คลิป', 'flow', '10 วิ', 'tiktok', 'reels')) {
      const pFlow = byId(POOL_IDS.FLOW_CREDITS);
      return `โถวิดีโอ 10 วิ (แบบแชร์ Pool จริง 2 ชั้น) 🎬\n• Flow Wallet: ${dualSummary(pFlow)}\n• ทำคลิป 10 วิ 720p ได้ ${r.flow10s720p} คลิป หรือ 360p ดราฟต์ ${r.flow10s360p} คลิป หรือ Veo Lite ${r.flowVeoLite} คลิป\n• รวมส่วนแบ่ง Gemini Pool → แนะนำ ~${r.total10sVideos} คลิป 720p โดยไม่เบียดแชตหลัก!` +
        (r.total10sVideos <= 2 ? '\n😵 เอื้อๆๆๆ คลิปใกล้หมดแล้ว สลับไป Kling 2.1 หรือ Runway Gen-4 เลย!' : '');
    }
    if (has('antigravity', 'agy', 'claude', 'คลาด', 'โค้ด', 'opus', 'neon', 'helium', 'carbon')) {
      const pG = byId(POOL_IDS.AGY_GEMINI);
      const pC = byId(POOL_IDS.AGY_CLAUDE);
      return `สถานะ Antigravity (Shared Pool 2 ชั้น) 🚀\n• Pool รวม Google Models (Neon/Carbon/Helium/Hydrogen): ${dualSummary(pG)}\n• Pool รวม Claude Models (Opus 5.5 + Sonnet 5.5): ${dualSummary(pC)}\n💡 ใช้ Helium งานย่อย (เผาช้ากว่า Carbon 9 เท่า / Neon 4 เท่า) และโยนงาน IDE ไป Android Studio API (${r.androidStudioCalls} คำสั่ง)!`;
    }
    if (has('ค่ายอื่น', 'ย้าย', 'switch', 'alternative', 'หมด')) {
      return `เหมียวเช็กให้แล้วว่าควรย้ายค่ายไหม 🐾\n` +
        r.alternatives.map((a) => `🔸 ${a.areaTh} (${a.reasonTh})\n👉 ${a.tools.join(', ')}`).join('\n\n');
    }
    return `${r.moodTitle}\n• คลิป 10 วิ (ไม่นับซ้ำ Pool): ~${r.total10sVideos} คลิป\n• เจนภาพ: ~${r.totalImages} ภาพ (Whisk แยก ${r.whiskImg})\n• สรุปเอกสาร: ~${r.estimatedA4Pages.toLocaleString()} หน้า A4 (~${formatTokens(r.estimatedTokens)} tokens)\n• Pool AGY Google: ${r.agyGooglePct}% • Gemini Pool: ${r.geminiPct}% • Android Studio API: ${r.androidStudioCalls} คำสั่ง\n• Pool แยกที่ยังไม่เคยแตะ: ${r.unusedQuotas.length} Pool!`;
  }

  function formatElapsedThai(epochMs, now = Date.now()) {
    if (!epochMs || epochMs <= 0) return 'ยังไม่เคยซิงค์';
    const diffSec = Math.max(0, Math.floor((now - epochMs) / 1000));
    if (diffSec < 10) return 'เมื่อสักครู่';
    if (diffSec < 60) return `${diffSec} วิที่แล้ว`;
    const mins = Math.floor(diffSec / 60);
    if (mins < 60) return `${mins} นาทีที่แล้ว`;
    const hrs = Math.floor(mins / 60);
    if (hrs < 24) return `${hrs} ชม.ที่แล้ว`;
    return `${Math.floor(hrs / 24)} วันที่แล้ว`;
  }

  function parseResetDurationMs(text) {
    if (!text) return null;
    const s = String(text);
    const m = s.match(/(?:resets?\s+in|รีเซ็ต(?:ใน)?)\s*(?:(\d+)\s*(?:d|day|days|วัน))?\s*(?:(\d+)\s*(?:h|hr|hrs|hour|hours|ชม\.?))?\s*(?:(\d+)\s*(?:m|min|mins|minute|minutes|นาที))?/i);
    if (!m) return null;
    const d = parseInt(m[1] || '0', 10);
    const h = parseInt(m[2] || '0', 10);
    const min = parseInt(m[3] || '0', 10);
    const totalMs = ((d * 24 + h) * 60 + min) * 60 * 1000;
    return totalMs > 0 ? totalMs : null;
  }

  function importUsageText(raw, state, opts = {}) {
    const text = String(raw || '').trim();
    if (!text) return { count: 0, updates: [], msg: 'ยังไม่มีข้อความสำหรับนำเข้า' };
    const now = opts.now || Date.now();
    const sourceUrl = String(opts.sourceUrl || '').toLowerCase();

    // Never parse store/top-up pages (e.g. one.google.com/ai/credits) or static docs pages (/docs/, /about/) as live quota!
    if (/\/ai\/credits(?:\/|\?|$)|\/docs\/|\/about\/|\/terms/i.test(sourceUrl)) {
      return {
        count: 0,
        updates: [],
        msg: 'หน้านี้เป็นหน้าซื้อเครดิต/เอกสาร (ไม่ใช่หน้าตรวจโควต้า) — กรุณาใช้ one.google.com/ai/activity, flow.google.com หรือ antigravity.google (Settings > Usage) ครับ'
      };
    }

    let count = 0;
    const updates = [];

    const setPct = (poolId, pct, secondary = false, label = '') => {
      const p = state.pools.find((x) => x.poolId === poolId);
      if (!p || p.locked) return;
      const clamped = Math.min(100, Math.max(0, pct));
      if (secondary && hasSecondary(p)) {
        const rem = p.secondaryLimitUnits * (clamped / 100);
        p.secondaryUsedUnits = Math.max(0, p.secondaryLimitUnits - rem);
        count++;
        updates.push(`${label || poolId} (รอง) ${Math.round(clamped)}%`);
      } else if (!secondary) {
        const rem = p.limitUnits * (clamped / 100);
        p.usedUnits = Math.max(0, p.limitUnits - rem);
        count++;
        updates.push(`${label || poolId} ${Math.round(clamped)}%`);
      }
    };

    const setAbs = (poolId, val, label = '', maxOverride = null) => {
      const p = state.pools.find((x) => x.poolId === poolId);
      if (p && !p.locked) {
        if (typeof maxOverride === 'number' && maxOverride > 0 && maxOverride >= val) {
          p.limitUnits = maxOverride;
        }
        const rem = Math.min(p.limitUnits, Math.max(0, val));
        p.usedUnits = Math.max(0, p.limitUnits - rem);
        count++;
        updates.push(`${label || poolId} ${Math.round(rem)}/${Math.round(p.limitUnits)}`);
      }
    };

    const setReset = (poolId, msFromNow, secondary = false) => {
      const p = state.pools.find((x) => x.poolId === poolId);
      if (!p || p.locked || !msFromNow) return;
      if (secondary && hasSecondary(p)) p.secondaryResetAt = now + msFromNow;
      else p.resetAt = now + msFromNow;
    };

    const setResetEpoch = (poolId, epochMs, secondary = false) => {
      if (typeof epochMs === 'number' && epochMs > now) {
        setReset(poolId, epochMs - now, secondary);
      }
    };

    // 0. Structured JSON parser for official `agy usage --json` & live-telemetry.json!
    let parsedStructuredJson = false;
    if ((text.startsWith('{') && text.endsWith('}')) || (text.startsWith('[') && text.endsWith(']'))) {
      try {
        const doc = JSON.parse(text);
        const parseResetVal = (val) => {
          if (typeof val === 'number' && Number.isFinite(val)) {
            return val > 1e12 ? val : (val > 1e9 ? val * 1000 : now + val * 1000);
          }
          if (typeof val === 'string') {
            const dur = parseResetDurationMs(val.startsWith('Resets') ? val : `Resets in ${val}`);
            if (dur) return now + dur;
            const parsedDate = Date.parse(val);
            if (!Number.isNaN(parsedDate) && parsedDate > now) return parsedDate;
          }
          return null;
        };

        // 0a. Exact NotebookLM EylDcb batchexecute RPC payload ({ notebooklmWindows: [{type:1|2, remainingPercent, resetAtEpochSec}] })
        if (doc && Array.isArray(doc.notebooklmWindows) && doc.notebooklmWindows.length > 0) {
          for (const w of doc.notebooklmWindows) {
            if (!w || typeof w.remainingPercent !== 'number') continue;
            const isWeekly = w.type === 2;
            setPct(POOL_IDS.NOTEBOOK_LM, w.remainingPercent, isWeekly, 'NotebookLM');
            if (typeof w.resetAtEpochSec === 'number' && w.resetAtEpochSec > 0) {
              setResetEpoch(POOL_IDS.NOTEBOOK_LM, w.resetAtEpochSec * 1000, isWeekly);
            }
            parsedStructuredJson = true;
          }
          if (parsedStructuredJson && count > 0) {
            const pNb = state.pools.find((x) => x.poolId === POOL_IDS.NOTEBOOK_LM);
            if (pNb) {
              pNb.hasVerifiedData = true;
              pNb.sourceKind = SOURCE_KINDS.EXTENSION;
            }
            state.lastSyncedAt = now;
            if (opts.sourceLabel) state.syncSource = opts.sourceLabel;
            return {
              count,
              updates,
              msg: `ซิงค์ NotebookLM (EylDcb RPC) สำเร็จ ${count} รอบเวลา (${updates.join(', ')})! 🌿`
            };
          }
        }

        const seenAgySlots = new Set();
        const walk = (node, groupHint = '', keyName = '') => {
          if (!node || typeof node !== 'object') return;
          if (Array.isArray(node)) {
            for (const item of node) walk(item, groupHint, keyName);
            return;
          }

          // Check AI credits balance fields (including nested aiCredits: { available: 850 })
          for (const k of ['availableCredits', 'remainingCredits', 'aiCredits', 'creditsRemaining', 'credits_remaining', 'available_ai_credits']) {
            if (typeof node[k] === 'number' && node[k] >= 0 && node[k] <= 200000) {
              setAbs(POOL_IDS.FLOW_CREDITS, node[k], 'AI Credits');
              parsedStructuredJson = true;
            }
          }
          if (typeof node.available === 'number' && node.available >= 0 && node.available <= 200000 && /credit/i.test(groupHint)) {
            setAbs(POOL_IDS.FLOW_CREDITS, node.available, 'AI Credits');
            parsedStructuredJson = true;
          }

          const gText = `${groupHint} ${node.group || ''} ${node.modelGroup || ''} ${node.model_group || ''} ${node.model || ''} ${node.name || ''} ${node.label || ''} ${node.id || ''}`.toLowerCase();
          const wText = `${keyName} ${node.window || ''} ${node.limitType || ''} ${node.limit_type || ''} ${node.period || ''} ${node.windowLabel || ''} ${node.name || ''} ${node.label || ''}`.toLowerCase();

          let pctVal = null;
          for (const k of ['remainingPercent', 'remaining_percent', 'percentRemaining', 'percent_remaining', 'leftPercent', 'left_percent', 'remainingPct']) {
            if (typeof node[k] === 'number' && Number.isFinite(node[k])) {
              pctVal = node[k] <= 1 && node[k] > 0 && k.includes('Ratio') ? node[k] * 100 : node[k];
              break;
            }
          }
          if (pctVal === null) {
            for (const k of ['remainingFraction', 'remaining_fraction', 'remainingRatio', 'remaining_ratio']) {
              if (typeof node[k] === 'number' && Number.isFinite(node[k])) {
                pctVal = node[k] <= 1 ? node[k] * 100 : node[k];
                break;
              }
            }
          }
          if (pctVal === null) {
            for (const k of ['usedPercent', 'used_percent', 'percentUsed', 'used_percentage']) {
              if (typeof node[k] === 'number' && Number.isFinite(node[k])) {
                pctVal = 100 - node[k];
                break;
              }
            }
          }
          if (pctVal === null && typeof node.used === 'number' && typeof (node.limit ?? node.total) === 'number' && (node.limit ?? node.total) > 0) {
            pctVal = 100 - (node.used / (node.limit ?? node.total)) * 100;
          }

          if (typeof node.service === 'string' && typeof node.pct_used === 'number' && Number.isFinite(node.pct_used)) {
            const svcLow = node.service.toLowerCase();
            const remPct = Math.max(0, Math.min(100, 100 - node.pct_used));
            if (svcLow.includes('gemini')) {
              setPct(POOL_IDS.GEMINI_APP, remPct, false, 'Gemini App');
              parsedStructuredJson = true;
              if (node.reset_at && node.reset_at !== '-') {
                const dur = parseResetDurationMs(String(node.reset_at));
                if (dur) setReset(POOL_IDS.GEMINI_APP, dur, dur > DUR_DAY);
              }
            } else if (svcLow.includes('notebook')) {
              setPct(POOL_IDS.NOTEBOOK_LM, remPct, false, 'NotebookLM');
              parsedStructuredJson = true;
              if (node.reset_at && node.reset_at !== '-') {
                const dur = parseResetDurationMs(String(node.reset_at));
                if (dur) setReset(POOL_IDS.NOTEBOOK_LM, dur, dur > DUR_DAY);
              }
            }
          }

          if (pctVal !== null) {
            const isWeekly = /(week|weekly|7d|7_day|7-day)/i.test(wText);
            const winKey = isWeekly ? 'w' : 'p';
            let isClaude = /(claude|anthropic|opus|sonnet|third[_ -]?party|partner|external|non[_ -]?google|3p|gpt|openai)/i.test(gText);
            const hasGeminiWord = /(gemini|google|neon|carbon|helium|hydrogen)/i.test(gText);
            // Fix real-world `agy usage --json` double-write: if AGY_GEMINI for this window was already set
            // and the second model group doesn't explicitly say "gemini", route it to AGY_CLAUDE!
            if (!isClaude && seenAgySlots.has(`G:${winKey}`) && (!hasGeminiWord || seenAgySlots.has(`G:${winKey}`))) {
              if (!seenAgySlots.has(`C:${winKey}`)) isClaude = true;
            }
            const poolId = isClaude ? POOL_IDS.AGY_CLAUDE : POOL_IDS.AGY_GEMINI;
            if (poolId) {
              seenAgySlots.add(`${isClaude ? 'C' : 'G'}:${winKey}`);
              setPct(poolId, pctVal, isWeekly, isClaude ? 'AGY Claude' : 'AGY Google');
              parsedStructuredJson = true;
              const rst = parseResetVal(node.resetAt ?? node.reset_at ?? node.resetsAt ?? node.resets_at ?? node.resetTime ?? node.resetIn ?? node.resetsIn ?? node.resets_in);
              if (rst) setResetEpoch(poolId, rst, isWeekly);
            }
          }

          for (const [k, v] of Object.entries(node)) {
            if (v && typeof v === 'object') {
              walk(v, `${groupHint} ${k}`, k);
            }
          }
        };

        walk(doc, '', '');
        if (parsedStructuredJson && count > 0) {
          state.lastSyncedAt = now;
          if (opts.sourceLabel) state.syncSource = opts.sourceLabel;
          const isCli = sourceUrl.startsWith('cli://');
          for (const u of updates) {
            const targetId = /^AGY Google/i.test(u) ? POOL_IDS.AGY_GEMINI
              : /^AGY Claude/i.test(u) ? POOL_IDS.AGY_CLAUDE
              : /^AI Credits/i.test(u) ? POOL_IDS.FLOW_CREDITS
              : /^Gemini App/i.test(u) ? POOL_IDS.GEMINI_APP
              : /^NotebookLM/i.test(u) ? POOL_IDS.NOTEBOOK_LM : null;
            if (!targetId) continue;
            const p = state.pools.find((x) => x.poolId === targetId);
            if (p) {
              p.hasVerifiedData = true;
              if (isCli && (targetId === POOL_IDS.AGY_GEMINI || targetId === POOL_IDS.AGY_CLAUDE)) {
                p.sourceKind = SOURCE_KINDS.LIVE_CLI;
              } else if (targetId === POOL_IDS.GEMINI_APP || targetId === POOL_IDS.NOTEBOOK_LM) {
                p.sourceKind = SOURCE_KINDS.EXTENSION;
              }
            }
          }
          return {
            count,
            updates,
            msg: `ซิงค์ข้อมูล JSON สดสำเร็จ ${count} รายการ (${updates.slice(0, 4).join(', ')})! 🌿`
          };
        }
      } catch (_) {}
    }

    // 0b. Exact Gemini App Usage DOM parser (`https://gemini.google.com/usage`, Thai & English UI)
    // Handles: "การใช้งานปัจจุบัน ใช้ไปแล้ว 22% รีเซ็ตเวลา 17:28" + "ขีดจำกัดรายสัปดาห์ ใช้ไปแล้ว 7% รีเซ็ตวันที่ 4 ม.ค. เวลา 7:28"
    const isGeminiUsagePage = sourceUrl.includes('gemini.google.com/usage')
      || /การใช้งานปัจจุบัน|ขีดจำกัดรายสัปดาห์|ขีดจำกัดการใช้งาน/.test(text)
      || (/current\s+usage/i.test(text) && /weekly\s+limit/i.test(text));
    if (isGeminiUsagePage) {
      const TH_MONTHS = {
        'ม.ค.': 0, 'ก.พ.': 1, 'มี.ค.': 2, 'เม.ย.': 3, 'พ.ค.': 4, 'มิ.ย.': 5,
        'ก.ค.': 6, 'ส.ค.': 7, 'ก.ย.': 8, 'ต.ค.': 9, 'พ.ย.': 10, 'ธ.ค.': 11,
        'มกราคม': 0, 'กุมภาพันธ์': 1, 'มีนาคม': 2, 'เมษายน': 3, 'พฤษภาคม': 4, 'มิถุนายน': 5,
        'กรกฎาคม': 6, 'สิงหาคม': 7, 'กันยายน': 8, 'ตุลาคม': 9, 'พฤศจิกายน': 10, 'ธันวาคม': 11
      };
      const EN_MONTHS = { jan: 0, feb: 1, mar: 2, apr: 3, may: 4, jun: 5, jul: 6, aug: 7, sep: 8, oct: 9, nov: 10, dec: 11 };

      const parseGeminiResetEpoch = (slice) => {
        const thDate = slice.match(/รีเซ็ต(?:ใน)?วันที่\s*(\d{1,2})\s*(ม\.ค\.|ก\.พ\.|มี\.ค\.|เม\.ย\.|พ\.ค\.|มิ\.ย\.|ก\.ค\.|ส\.ค\.|ก\.ย\.|ต\.ค\.|พ\.ย\.|ธ\.ค\.|มกราคม|กุมภาพันธ์|มีนาคม|เมษายน|พฤษภาคม|มิถุนายน|กรกฎาคม|สิงหาคม|กันยายน|ตุลาคม|พฤศจิกายน|ธันวาคม)(?:\s*เวลา)?\s*(\d{1,2}):(\d{2})/);
        if (thDate) {
          const day = parseInt(thDate[1], 10);
          const mon = TH_MONTHS[thDate[2]];
          const hr = parseInt(thDate[3], 10);
          const min = parseInt(thDate[4], 10);
          if (mon !== undefined) {
            const base = new Date(now);
            let candidate = new Date(base.getFullYear(), mon, day, hr, min, 0, 0).getTime();
            if (candidate <= now) candidate = new Date(base.getFullYear() + 1, mon, day, hr, min, 0, 0).getTime();
            return candidate;
          }
        }
        const enDate = slice.match(/resets?\s+(?:on\s+)?(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+(\d{1,2})(?:[,\s]+at)?\s+(\d{1,2}):(\d{2})(?:\s*(am|pm))?/i);
        if (enDate) {
          const mon = EN_MONTHS[enDate[1].toLowerCase().slice(0, 3)];
          const day = parseInt(enDate[2], 10);
          let hr = parseInt(enDate[3], 10);
          const min = parseInt(enDate[4], 10);
          const ampm = (enDate[5] || '').toLowerCase();
          if (ampm === 'pm' && hr < 12) hr += 12;
          if (ampm === 'am' && hr === 12) hr = 0;
          if (mon !== undefined) {
            const base = new Date(now);
            let candidate = new Date(base.getFullYear(), mon, day, hr, min, 0, 0).getTime();
            if (candidate <= now) candidate = new Date(base.getFullYear() + 1, mon, day, hr, min, 0, 0).getTime();
            return candidate;
          }
        }
        const clock = slice.match(/(?:รีเซ็ต(?:เวลา|ตอน)?|resets?\s+(?:at\s+)?)\s*(\d{1,2}):(\d{2})(?:\s*(am|pm))?/i);
        if (clock) {
          let hr = parseInt(clock[1], 10);
          const min = parseInt(clock[2], 10);
          const ampm = (clock[3] || '').toLowerCase();
          if (ampm === 'pm' && hr < 12) hr += 12;
          if (ampm === 'am' && hr === 12) hr = 0;
          const base = new Date(now);
          let candidate = new Date(base.getFullYear(), base.getMonth(), base.getDate(), hr, min, 0, 0).getTime();
          if (candidate <= now) candidate += 24 * 60 * 60 * 1000;
          return candidate;
        }
        const dur = parseResetDurationMs(slice);
        return dur ? now + dur : null;
      };

      const parseUsagePercentSlice = (slice) => {
        const usedMatch = slice.match(/(?:ใช้ไปแล้ว|ใช้งานแล้ว)\s*(\d+(?:\.\d+)?)\s*%/)
          || slice.match(/(\d+(?:\.\d+)?)\s*%\s*(?:used)/i);
        if (usedMatch) return Math.max(0, Math.min(100, 100 - parseFloat(usedMatch[1])));
        const remMatch = slice.match(/(?:คงเหลือ|เหลือ)\s*(\d+(?:\.\d+)?)\s*%/)
          || slice.match(/(\d+(?:\.\d+)?)\s*%\s*(?:remaining|left)/i);
        if (remMatch) return Math.max(0, Math.min(100, parseFloat(remMatch[1])));
        const anyPct = slice.match(/(\d+(?:\.\d+)?)\s*%/);
        if (anyPct) return Math.max(0, Math.min(100, 100 - parseFloat(anyPct[1])));
        return null;
      };

      const curMatch = text.match(/การใช้งานปัจจุบัน|current\s+usage/i);
      const wkMatch = text.match(/ขีดจำกัดรายสัปดาห์|weekly\s+limit/i);
      const idxCur = curMatch ? curMatch.index : -1;
      const idxWk = wkMatch ? wkMatch.index : -1;

      const sliceFrom = (start, other) => {
        if (start < 0) return '';
        const end = other > start ? other : Math.min(text.length, start + 220);
        return text.slice(start, end);
      };

      let gemHit = false;
      const curSlice = sliceFrom(idxCur, idxWk);
      const wkSlice = sliceFrom(idxWk, idxCur);

      if (curSlice) {
        const remPct = parseUsagePercentSlice(curSlice);
        if (remPct !== null) {
          setPct(POOL_IDS.GEMINI_APP, remPct, false, 'Gemini App');
          const rst = parseGeminiResetEpoch(curSlice);
          if (rst) setResetEpoch(POOL_IDS.GEMINI_APP, rst, false);
          gemHit = true;
        }
      }
      if (wkSlice) {
        const remPct = parseUsagePercentSlice(wkSlice);
        if (remPct !== null) {
          setPct(POOL_IDS.GEMINI_APP, remPct, true, 'Gemini App');
          const rst = parseGeminiResetEpoch(wkSlice);
          if (rst) setResetEpoch(POOL_IDS.GEMINI_APP, rst, true);
          gemHit = true;
        }
      }

      if (gemHit) {
        const pGem = state.pools.find((x) => x.poolId === POOL_IDS.GEMINI_APP);
        if (pGem) {
          pGem.hasVerifiedData = true;
          pGem.sourceKind = SOURCE_KINDS.EXTENSION;
        }
        state.lastSyncedAt = now;
        if (opts.sourceLabel) state.syncSource = opts.sourceLabel;
        return {
          count,
          updates,
          msg: `ซิงค์ Gemini App Usage สำเร็จ ${count} รอบเวลา (${updates.join(', ')})! 🌿`
        };
      }
    }

    // 1. Real Google One AI Activity / Flow AI Credits patterns (skip store/marketing copy!)
    const isMarketingLine = (str) => /(?:buy|purchase|get more|top up|per month|\/mo\b|subscribe|upgrade|ซื้อ|เติมเครดิต|ต่อเดือน)/i.test(str);
    const creditSlash = text.match(/([\d,]+)\s*(?:\/|of|จาก)\s*([\d,]+)\s*(?:ai\s*)?(?:credits?|เครดิต)/i);
    if (creditSlash && !isMarketingLine(text.slice(Math.max(0, (creditSlash.index || 0) - 30), (creditSlash.index || 0) + 60))) {
      const rem = parseFloat(creditSlash[1].replace(/,/g, ''));
      const cap = parseFloat(creditSlash[2].replace(/,/g, ''));
      if (!Number.isNaN(rem) && !Number.isNaN(cap) && cap >= 50) {
        setAbs(POOL_IDS.FLOW_CREDITS, rem, 'Flow Credits', cap);
      }
    } else if (sourceUrl.includes('one.google.com/ai/activity') || sourceUrl.includes('flow.google.com') || sourceUrl.includes('labs.google') || /(?:remaining|available|left|balance|คงเหลือ|เหลือ)\D{0,20}(?:ai\s*)?(?:credits?|เครดิต)|(?:ai\s*)?(?:credits?|เครดิต)\s*(?:remaining|available|left|balance|คงเหลือ)/i.test(text)) {
      const creditSingle =
        text.match(/(?:remaining|left|available|balance|เหลือ|คงเหลือ)\D{0,18}([\d,]+)\s*(?:ai\s*)?(?:credits?|เครดิต)/i) ||
        text.match(/([\d,]+)\s*(?:ai\s*)?(?:credits?|เครดิต)\s*(?:remaining|left|available|คงเหลือ)/i);
      if (creditSingle && creditSingle[1]) {
        const ctx = text.slice(Math.max(0, (creditSingle.index || 0) - 25), (creditSingle.index || 0) + 65);
        if (!isMarketingLine(ctx)) {
          const rem = parseFloat(creditSingle[1].replace(/,/g, ''));
          if (!Number.isNaN(rem) && rem <= 100000) {
            setAbs(POOL_IDS.FLOW_CREDITS, rem, 'Flow Credits');
          }
        }
      }
    }

    // 1.5 Real Antigravity Quota UI block parser!
    // Matches exact Antigravity layout:
    //   Gemini Models
    //   Weekly limit   20% left   Resets in 9h 40m
    //   5h limit       50% left   Resets in 1h 52m
    // (works regardless of whether "% left" appears before or after "Resets in ...")
    let parsedAgyFromBlock = false;
    const parseDualWindowBlock = (blockText, poolId, label) => {
      if (!blockText) return false;
      let hit = false;
      const idxWk = blockText.search(/(?:weekly|7-?day|สัปดาห์)\s*(?:limit|cap|quota|เพดาน)?/i);
      const idx5h = blockText.search(/(?:5-?\s*h(?:our)?s?|รอบ\s*5\s*ชม\.?)\s*(?:limit|cap|quota|window)?/i);

      const sliceBetween = (startIdx, otherIdx) => {
        if (startIdx < 0) return '';
        const endIdx = otherIdx > startIdx ? otherIdx : Math.min(blockText.length, startIdx + 180);
        return blockText.slice(startIdx, endIdx);
      };

      const wkSlice = sliceBetween(idxWk, idx5h);
      const h5Slice = sliceBetween(idx5h, idxWk);

      if (wkSlice) {
        const pctM = wkSlice.match(/(\d+(?:\.\d+)?)\s*%/i);
        if (pctM) {
          setPct(poolId, parseFloat(pctM[1]), true, label);
          hit = true;
        }
        const rstMs = parseResetDurationMs(wkSlice);
        if (rstMs) setReset(poolId, rstMs, true);
      }
      if (h5Slice) {
        const pctM = h5Slice.match(/(\d+(?:\.\d+)?)\s*%/i);
        if (pctM) {
          setPct(poolId, parseFloat(pctM[1]), false, label);
          hit = true;
        }
        const rstMs = parseResetDurationMs(h5Slice);
        if (rstMs) setReset(poolId, rstMs, false);
      }
      return hit;
    };

    const hasAgyDualLabels = /(?:weekly\s*limit|5-?\s*h(?:our)?s?\s*limit)/i.test(text);
    if (hasAgyDualLabels || sourceUrl.includes('antigravity')) {
      const idxGemModels = text.search(/(?:gemini\s*models?|google\s*models?)/i);
      const idxClaudeModels = text.search(/(?:claude\s*models?|anthropic\s*models?|partner\s*models?|third-?party\s*models?)/i);

      if (idxGemModels >= 0) {
        const endGem = idxClaudeModels > idxGemModels ? idxClaudeModels : Math.min(text.length, idxGemModels + 420);
        if (parseDualWindowBlock(text.slice(idxGemModels, endGem), POOL_IDS.AGY_GEMINI, 'AGY Google')) {
          parsedAgyFromBlock = true;
        }
      }
      if (idxClaudeModels >= 0) {
        const endCl = idxGemModels > idxClaudeModels ? idxGemModels : Math.min(text.length, idxClaudeModels + 420);
        if (parseDualWindowBlock(text.slice(idxClaudeModels, endCl), POOL_IDS.AGY_CLAUDE, 'AGY Claude')) {
          parsedAgyFromBlock = true;
        }
      }
      // Fallback: user copied just "Weekly limit ... 20% left ... 5h limit ... 50% left" without heading
      if (!parsedAgyFromBlock && hasAgyDualLabels) {
        if (parseDualWindowBlock(text, POOL_IDS.AGY_GEMINI, 'AGY Google')) {
          parsedAgyFromBlock = true;
        }
      }
    }

    // 2. Standard & Real-world Dashboard / CLI `/usage` patterns
    const rules = [
      [/(?:agy|antigravity|google\s*models?)\s*(?:week|weekly|7-?day|สัปดาห์)\D{0,14}(\d+(?:\.\d+)?)\s*%/i, (v) => { if (!parsedAgyFromBlock) setPct(POOL_IDS.AGY_GEMINI, v, true, 'AGY Google'); }],
      [/(?:claude|opus|sonnet)\s*(?:week|weekly|7-?day|สัปดาห์)\D{0,14}(\d+(?:\.\d+)?)\s*%/i, (v) => { if (!updates.some((u) => u.startsWith('AGY Claude (รอง)'))) setPct(POOL_IDS.AGY_CLAUDE, v, true, 'AGY Claude'); }],
      [/gemini(?:\s*app)?\s*(?:week|weekly|7-?day|สัปดาห์)\D{0,14}(\d+(?:\.\d+)?)\s*%/i, (v) => { if (!parsedAgyFromBlock) setPct(POOL_IDS.GEMINI_APP, v, true, 'Gemini App'); }],
      [/(?:agy|antigravity|neon|carbon|helium)\D{0,22}(\d+(?:\.\d+)?)\s*%/i, (v) => { if (!parsedAgyFromBlock) setPct(POOL_IDS.AGY_GEMINI, v, false, 'AGY Google'); }],
      [/(?:claude|opus|sonnet)(?!\s*models?\s*(?:weekly|5h))\D{0,22}(\d+(?:\.\d+)?)\s*%/i, (v) => { if (!updates.some((u) => u.startsWith('AGY Claude '))) setPct(POOL_IDS.AGY_CLAUDE, v, false, 'AGY Claude'); }],
      [/gemini(?:\s*app)?(?!\s*models?)\D{0,22}(\d+(?:\.\d+)?)\s*%/i, (v) => { if (!parsedAgyFromBlock) setPct(POOL_IDS.GEMINI_APP, v, false, 'Gemini App'); }],
      [/notebook(?:\s*lm)?\D{0,22}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.NOTEBOOK_LM, v, false, 'NotebookLM')],
      [/flow\D{0,20}([\d,]+(?:\.\d+)?)/i, (v) => { if (!updates.some((u) => u.startsWith('Flow'))) setAbs(POOL_IDS.FLOW_CREDITS, v, 'Flow Credits'); }],
      [/android\s*studio\D{0,20}([\d,]+(?:\.\d+)?)/i, (v) => setAbs(POOL_IDS.ANDROID_STUDIO, v, 'Android Studio')],
      [/ai\s*studio\D{0,20}([\d,]+(?:\.\d+)?)/i, (v) => setAbs(POOL_IDS.AI_STUDIO, v, 'AI Studio')],
      [/whisk\D{0,15}([\d,]+(?:\.\d+)?)/i, (v) => setAbs(POOL_IDS.WHISK, v, 'Whisk')]
    ];
    for (const [re, fn] of rules) {
      const m = text.match(re);
      if (m && m[1]) fn(parseFloat(String(m[1]).replace(/,/g, '')));
    }

    // 3. Context-aware page-specific fallback when scraping live Google pages directly
    if (sourceUrl.includes('antigravity') && !updates.some((u) => u.startsWith('AGY'))) {
      const m5h = text.match(/(?:5-?h|5\s*hour|session|รอบ\s*5)\D{0,20}(\d+(?:\.\d+)?)\s*%/i);
      if (m5h) setPct(POOL_IDS.AGY_GEMINI, parseFloat(m5h[1]), false, 'AGY Google');
      const mWk = text.match(/(?:weekly|7-?day|สัปดาห์)\D{0,20}(\d+(?:\.\d+)?)\s*%/i);
      if (mWk) setPct(POOL_IDS.AGY_GEMINI, parseFloat(mWk[1]), true, 'AGY Google');
    }

    // 4. Detect live rate-limit exhaustion messages on official pages
    const exhausted = /(?:reached\s+your\s+limit|quota\s+exceeded|rate\s+limit\s+exceeded|resource_exhausted|429\s+too\s+many|ถึงขีดจำกัดแล้ว|โควต้าหมด)/i.test(text);
    if (exhausted) {
      if (sourceUrl.includes('gemini.google.com')) setPct(POOL_IDS.GEMINI_APP, 0, false, 'Gemini App (ถึงลิมิต)');
      else if (sourceUrl.includes('antigravity')) setPct(POOL_IDS.AGY_GEMINI, 0, false, 'AGY Google (ถึงลิมิต)');
      else if (sourceUrl.includes('notebooklm')) setPct(POOL_IDS.NOTEBOOK_LM, 0, false, 'NotebookLM (ถึงลิมิต)');
      else if (sourceUrl.includes('aistudio')) setPct(POOL_IDS.AI_STUDIO, 0, false, 'AI Studio (429)');
    }

    // 5. Real reset timer extraction (e.g. "Resets in 3h 24m") — skipped for AGY if already parsed per-window above!
    if (!parsedAgyFromBlock) {
      const resetMs = parseResetDurationMs(text);
      if (resetMs) {
        if (sourceUrl.includes('antigravity') || /agy|antigravity/i.test(text)) setReset(POOL_IDS.AGY_GEMINI, resetMs, resetMs > DUR_DAY);
        if (sourceUrl.includes('gemini.google.com') || /gemini/i.test(text)) setReset(POOL_IDS.GEMINI_APP, resetMs, resetMs > DUR_DAY);
        if (sourceUrl.includes('notebooklm')) setReset(POOL_IDS.NOTEBOOK_LM, resetMs, resetMs > DUR_DAY);
      }
    }

    if (count > 0) {
      state.lastSyncedAt = now;
      if (opts.sourceLabel) state.syncSource = opts.sourceLabel;
      const inferredKind =
        sourceUrl.startsWith('cli://') ? SOURCE_KINDS.LIVE_CLI
          : /chrome\/edge|extension/i.test(String(opts.sourceLabel || '')) ? SOURCE_KINDS.EXTENSION
          : null;
      if (inferredKind) {
        const touchedIds = new Set();
        for (const u of updates) {
          if (/^AGY Google/i.test(u)) touchedIds.add(POOL_IDS.AGY_GEMINI);
          if (/^AGY Claude/i.test(u)) touchedIds.add(POOL_IDS.AGY_CLAUDE);
          if (/^(AI Credits|Flow)/i.test(u)) touchedIds.add(POOL_IDS.FLOW_CREDITS);
          if (/^Gemini App/i.test(u)) touchedIds.add(POOL_IDS.GEMINI_APP);
          if (/^NotebookLM/i.test(u)) touchedIds.add(POOL_IDS.NOTEBOOK_LM);
          if (/^Android Studio/i.test(u)) touchedIds.add(POOL_IDS.ANDROID_STUDIO);
          if (/^AI Studio/i.test(u)) touchedIds.add(POOL_IDS.AI_STUDIO);
          if (/^Whisk/i.test(u)) touchedIds.add(POOL_IDS.WHISK);
        }
        for (const p of state.pools) {
          if (touchedIds.has(p.poolId)) {
            p.hasVerifiedData = true;
            if (inferredKind === SOURCE_KINDS.LIVE_CLI && (p.poolId === POOL_IDS.AGY_GEMINI || p.poolId === POOL_IDS.AGY_CLAUDE)) {
              p.sourceKind = SOURCE_KINDS.LIVE_CLI;
            } else if (inferredKind === SOURCE_KINDS.EXTENSION && p.sourceKind === SOURCE_KINDS.UI_ONLY) {
              p.sourceKind = SOURCE_KINDS.EXTENSION;
            }
          }
        }
      }
    }

    return {
      count,
      updates,
      msg: count > 0
        ? `ซิงค์ Pool สำเร็จ ${count} รายการ (${updates.slice(0, 4).join(', ')})! 🌿`
        : 'จับรูปแบบไม่ได้ ลองเช่น: Gemini Models (Weekly limit 20% left / 5h limit 50% left), AGY 50%, AGY weekly 20%, Flow 720'
    };
  }

  function applyGcpMonitoring(state, gcpData, now = Date.now()) {
    if (!gcpData || gcpData.status !== 'ok' || !state || !Array.isArray(state.pools)) {
      return { count: 0, updates: [] };
    }
    const updates = [];
    let count = 0;
    const quotas = Array.isArray(gcpData.quotas) ? gcpData.quotas : [];
    const tokens = Array.isArray(gcpData.tokens) ? gcpData.tokens : [];

    const applyForService = (poolId, serviceName, label) => {
      const pool = state.pools.find((p) => p.poolId === poolId);
      if (!pool || pool.locked) return;
      const rows = quotas.filter((q) => q.service === serviceName);
      if (!rows.length) return;
      // Pick the tightest (highest pctUsed) metric as the pool utilization indicator
      const top = rows[0];
      if (typeof top.limit === 'number' && top.limit > 0) {
        pool.limitUnits = top.limit;
        pool.usedUnits = Math.min(top.limit, Math.max(0, top.peakRpm || 0));
      } else if (typeof top.pctUsed === 'number') {
        pool.usedUnits = Math.min(pool.limitUnits, Math.max(0, pool.limitUnits * (top.pctUsed / 100)));
      }
      pool.sourceKind = SOURCE_KINDS.LIVE_GCP_API;
      pool.hasVerifiedData = true;
      pool.gcpMeta = {
        projectId: gcpData.projectId || '',
        metric: top.metric || '',
        location: top.location || 'global',
        peakRpm: top.peakRpm || 0,
        limit: top.limit || null,
        pctUsed: top.pctUsed ?? null,
        tokens: poolId === POOL_IDS.VERTEX_AI ? tokens.slice(0, 5) : []
      };
      count++;
      updates.push(`${label} ${top.pctUsed !== null ? `${Math.round(100 - top.pctUsed)}% เหลือ` : `Peak ${top.peakRpm}`}`);
    };

    applyForService(POOL_IDS.VERTEX_AI, 'aiplatform.googleapis.com', 'Vertex AI');
    applyForService(POOL_IDS.AI_STUDIO, 'generativelanguage.googleapis.com', 'Gemini API');

    if (count > 0) {
      state.lastSyncedAt = now;
      state.syncSource = `🟢 LIVE GCP • ${gcpData.projectId || 'Monitoring'}`;
    }
    return { count, updates };
  }

  function sourceBadgeFor(pool) {
    if (!pool) return SOURCE_BADGES.UI_ONLY;
    const base = SOURCE_BADGES[pool.sourceKind] || SOURCE_BADGES.UI_ONLY;
    if (!pool.hasVerifiedData) {
      return {
        label: pool.sourceKind === SOURCE_KINDS.UI_ONLY ? '📋 UI-ONLY • N/A' : `${base.short} • N/A`,
        short: 'N/A',
        color: '#94a3b8',
        verified: false
      };
    }
    return { ...base, verified: true };
  }

  return {
    PLANS, POOL_IDS, SOURCE_KINDS, SOURCE_BADGES, buildPools, deriveBuckets, applyAction, isPoolEnabled,
    hasSecondary, primaryRemaining, primaryRatio, secondaryRemaining, secondaryRatio, isSecondaryBottleneck,
    applyAutoWindowResets, setPoolWindowsPercent, resetAllPoolsToFull,
    poolRemaining, poolRatio, moodStageFor, formatTokens, formatReset, formatElapsedThai, parseResetDurationMs,
    analyze, answerQuestion, importUsageText, applyGcpMonitoring, sourceBadgeFor
  };
});
