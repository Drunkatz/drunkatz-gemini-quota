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
    WHISK: 'pool_whisk',
    JULES_CLI: 'pool_jules_cli',
    PROJECT_GENIE: 'pool_project_genie'
  };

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
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: geminiWeekly,
        secondaryUsedUnits: demo(geminiWeekly, 0.22),
        secondaryResetAt: resetWeekly,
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
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: 100,
        secondaryUsedUnits: demo(100, 0.24),
        secondaryResetAt: resetWeekly,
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
        secondaryWindowLabel: p.hasClaude ? 'เพดานรายสัปดาห์' : '',
        secondaryLimitUnits: p.hasClaude ? 100 : 0,
        secondaryUsedUnits: demo(100, 0.31, !p.hasClaude),
        secondaryResetAt: resetWeekly,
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
        secondaryWindowLabel: p.id === 'FREE' ? 'เพดานรายเดือน' : 'ลิมิตเร่งด่วนรายวัน',
        secondaryLimitUnits: p.id === 'FREE' ? 500 : flowDailyBurst,
        secondaryUsedUnits: p.id === 'FREE' ? demo(500, 0.22) : demo(flowDailyBurst, 0.20),
        secondaryResetAt: p.id === 'FREE' ? resetMonthly : resetDaily,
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
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: nblmWeekly,
        secondaryUsedUnits: demo(nblmWeekly, 0.18),
        secondaryResetAt: resetWeekly,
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
        secondaryWindowLabel: 'เพดานรายเดือน',
        secondaryLimitUnits: asMonthly,
        secondaryUsedUnits: demo(asMonthly, 0.16),
        secondaryResetAt: resetMonthly,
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
        secondaryWindowLabel: 'เพดานรายเดือน',
        secondaryLimitUnits: aiMonthly,
        secondaryUsedUnits: 0,
        secondaryResetAt: resetMonthly,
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
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: whiskWeekly,
        secondaryUsedUnits: 0,
        secondaryResetAt: resetWeekly,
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
        secondaryWindowLabel: 'เพดานรายสัปดาห์',
        secondaryLimitUnits: julesWeekly,
        secondaryUsedUnits: demo(julesWeekly, 0.24),
        secondaryResetAt: resetWeekly,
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
        secondaryWindowLabel: p.hasUltra ? 'เพดานรายเดือน' : '',
        secondaryLimitUnits: p.hasUltra ? 150 : 0,
        secondaryUsedUnits: 0,
        secondaryResetAt: resetMonthly,
        secondaryBurnScale: 1,
        locked: !p.hasUltra,
        shared: false,
        notesTh: 'สร้างโลก 3D โต้ตอบได้ (เฉพาะ Ultra)'
      }
    ];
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

  function analyze(state) {
    const plan = PLANS[state.planId] || PLANS.AI_PRO;
    const pools = state.pools || buildPools(state.planId);
    const buckets = deriveBuckets(state.planId, pools);
    const activePools = pools.filter((x) => !x.locked && x.limitUnits > 0);
    const overallRatio = activePools.length ? activePools.reduce((s, x) => s + poolRatio(x), 0) / activePools.length : 0;
    const overallPct = Math.round(overallRatio * 100);
    const stage = moodStageFor(overallRatio);

    const byPool = (id) => pools.find((x) => x.poolId === id);
    const pGem = byPool(POOL_IDS.GEMINI_APP);
    const pAgyG = byPool(POOL_IDS.AGY_GEMINI);
    const pAgyC = byPool(POOL_IDS.AGY_CLAUDE);
    const pFlow = byPool(POOL_IDS.FLOW_CREDITS);
    const pNb = byPool(POOL_IDS.NOTEBOOK_LM);
    const pAs = byPool(POOL_IDS.ANDROID_STUDIO);
    const pAi = byPool(POOL_IDS.AI_STUDIO);
    const pWhisk = byPool(POOL_IDS.WHISK);

    const gemCu = poolRemaining(pGem);
    const geminiPct = Math.round(poolRatio(pGem) * 100);
    const agyGooglePct = Math.round(poolRatio(pAgyG) * 100);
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

    // ONLY truly untouched independent pools! Never falsely flags Carbon/Sonnet!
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
        titleTh: `มี ${unusedQuotas.length} Pool แยกอิสระที่ยังไม่เคยแตะเลย!`,
        detailTh: `${unusedQuotas.slice(0, 3).map((u) => u.titleTh).join(', ')} — แยกจาก Pool หลัก รีบใช้ก่อนรีเซ็ต!`
      });
    }
    if (whiskImg > 0 && geminiPct < 75) {
      allocationTips.push({
        badge: 'เซฟ Pool Gemini',
        titleTh: 'โยกงานเจนภาพไป Whisk เพื่อไม่กิน Pool รวม Gemini App',
        detailTh: `Whisk เหลือเต็ม ${whiskImg} ภาพ (Pool แยก) ใช้ทำปกแทนจะไม่ลด compute ของแชต Neon และ Deep Research!`
      });
    }
    allocationTips.push({
      badge: 'คุมอัตราเผา Pool AGY',
      titleTh: `AGY Google แชร์ Pool เดียวกัน (${agyGooglePct}%) — ใช้ Helium งานย่อย!`,
      detailTh: `Neon/Carbon/Helium/Hydrogen ใช้ Pool เดียวกัน! สั่งงานย่อยด้วย Helium (เผาช้ากว่า Neon 4 เท่า / Carbon 9 เท่า) + โยนงาน IDE ไป Android Studio API (${androidStudioCalls} คำสั่งแยก Pool)!`
    });
    if (flowCr >= 30) {
      allocationTips.push({
        badge: 'ประหยัดเครดิต 3x',
        titleTh: `กระเป๋า Flow (${flowCr} cr): ดราฟต์ 360p ก่อนเรนเดอร์ 720p`,
        detailTh: `เทสต์มุมกล้อง 360p (10 cr = สูงสุด ${flow10s360p} คลิป) ค่อยเจน 720p (${flow10s720p} คลิป) คุ้มกว่าเผา Pool Gemini (80 CU/คลิป)!`
      });
    }

    const alternatives = [];
    if (total10sVideos <= 2) {
      alternatives.push({ areaTh: 'เจนวิดีโอ 10 วิ (Flow+Gemini Pool ตึง)', reasonTh: `เหลือ ~${total10sVideos} คลิป 720p`, tools: ['Kling 2.1', 'Runway Gen-4', 'Hailuo / MiniMax', 'Seedance'], urgent: total10sVideos === 0 });
    }
    if (totalImages <= 8) {
      alternatives.push({ areaTh: 'เจนภาพ (Whisk+Gemini Pool เหลือน้อย)', reasonTh: `เหลือ ~${totalImages} ภาพ`, tools: ['Midjourney v7', 'Flux Schnell/Pro', 'Ideogram'], urgent: totalImages === 0 });
    }
    if (agyGooglePct < 25 || !plan.hasClaude || agyClaudePct < 20) {
      alternatives.push({ areaTh: 'งานโค้ด & Agent (Pool AGY ตึง/Claude ล็อก)', reasonTh: `AGY Google Pool ${agyGooglePct}% • Claude ${plan.hasClaude ? agyClaudePct + '%' : 'ล็อก'}`, tools: ['Claude.ai / Claude Code', 'ChatGPT / Codex', 'DeepSeek V3/R1', 'Cursor'], urgent: agyGooglePct < 15 });
    }
    if (!alternatives.length) {
      alternatives.push({ areaTh: 'ยังไม่ต้องหนีไปค่ายอื่นเหมียว! 🌿', reasonTh: `เฉลี่ยทุก Pool ยังเหลือ ${overallPct}% (~${formatTokens(estimatedTokens)} tokens)`, tools: ['สำรองวิดีโอ: Kling/Runway', 'สำรองโค้ด: Claude.ai/DeepSeek'], urgent: false });
    }

    const moods = {
      OVERFLOWING: {
        title: 'เมาแคทนิปล้นขวดแล้วเหมียว!! 🌿🤪✨',
        bubble: 'เมาล้นขวดแล้วเหมียว!! 🌿🤪',
        msg: `โควต้าเต็มล้นทุก Pool (${overallPct}%) แบ่งทำคลิป 10 วิ ~${total10sVideos} คลิป • สรุปงาน ~${estimatedA4Pages.toLocaleString()} หน้า A4 • ~${formatTokens(estimatedTokens)} tokens!`
      },
      CHILL: {
        title: 'เหมียวกำลังเคลิ้มกำลังดี 😸🌿',
        bubble: 'เคลิ้มกำลังดี~ ปั่นงานต่อ! 😸',
        msg: `Pool เฉลี่ยเหลือ ${overallPct}% (AGY Google ${agyGooglePct}% • Gemini ${geminiPct}% • ~${formatTokens(estimatedTokens)} tokens) กระจายข้าม Pool แยกให้คุ้มแพ็ก ${plan.badgeShort}!`
      },
      WITHDRAWAL: {
        title: 'ของเริ่มขาด!! มือสั่นแล้วเจ้านาย 😿💦',
        bubble: 'ของเริ่มขาด! มือสั่นแล้ว! 😿💦',
        msg: `Pool รวมเหลือแค่ ${overallPct}% แคทนิปจะแห้งก้นขวดแล้ว! รีบโยกงานไป Pool แยกหรือสลับไป AI ค่ายอื่นช่วยก่อนรอรีเซ็ต!`
      },
      KO_EMPTY: {
        title: 'ของขาด! แมวไม่ไหวแล้ว catnip หมด... เอื้อๆๆๆ 😵💀',
        bubble: 'รอ refill quota ก่อนนะครับ เอื้อๆๆๆ 😵💀',
        msg: `รอ refill quota ก่อนนะครับ เอื้อๆๆๆ (เหลือ ${overallPct}%) ตอนนี้หนีไปใช้ Kling / Midjourney / Claude.ai / ChatGPT ชั่วคราวก่อนเถอะเจ้านาย!`
      }
    };

    const mood = moods[stage];
    return {
      plan, pools, buckets, overallRatio, overallPct,
      utilizationPct: Math.max(0, Math.min(100, 100 - overallPct)),
      stage, moodTitle: mood.title, moodBubble: mood.bubble, moodMsg: mood.msg,
      shouldSwitch: overallPct < 20 || alternatives.some((a) => a.urgent),
      total10sVideos, flow10s720p, flow10s360p, flowVeoLite, gemBalancedVeo,
      totalImages, gemBalancedImg, whiskImg,
      audioOverviews: nblmBalancedAudio, nblmMaxAudio,
      estimatedA4Pages, estimatedTokens,
      androidStudioCalls, aiStudioCalls,
      agyGooglePct, agyClaudePct, geminiPct,
      unusedQuotas, allocationTips, alternatives
    };
  }

  function answerQuestion(question, state) {
    const q = (question || '').toLowerCase();
    const r = analyze(state);
    const has = (...words) => words.some((w) => q.includes(w));

    if (has('ยังไม่ได้ใช้', 'ยังไม่ใช้', 'unused', 'คุ้ม', 'กระจาย', 'แพ็ก', 'pool')) {
      const list = r.unusedQuotas.length
        ? r.unusedQuotas.map((u) => `• 🟢 ${u.titleTh}: ${u.remainingLabel} (รีเซ็ตใน ${u.resetHint})`).join('\n')
        : '• แตะใช้งานครบทุก Pool แยกแล้ว เก่งมากเหมียว!';
      const tips = r.allocationTips.slice(0, 3).map((t) => `💡 ${t.titleTh}: ${t.detailTh}`).join('\n');
      return `เช็ก Pool แยกที่ยังไม่เคยแตะ (ไม่นับซ้ำโมเดลใน Pool เดียวกัน!) 🌿\n\n${list}\n\n${tips}`;
    }
    if (has('a4', 'สรุปงาน', 'เอกสาร', 'token', 'โทเค็น', 'โทเคน', 'หน้า')) {
      return `คำนวณแบบไม่นับซ้ำ Pool ให้แล้ว! 📄🧮\n• สรุปเอกสารได้อีก ~${r.estimatedA4Pages.toLocaleString()} หน้า A4\n• ปริมาณ Token จริงรวมทุก Pool: ~${formatTokens(r.estimatedTokens)} tokens\n💡 โยน PDF ยาวๆ เข้า NotebookLM หรือ AI Studio API (Pool แยก) เพื่อไม่กิน Pool แชต Gemini!`;
    }
    if (has('android studio', 'แอนดรอยด์', 'ai studio', 'api')) {
      return `สถานะ Android Studio & Developer API (Pool แยกจาก AGY!) 🤖\n• Android Studio Gemini API: เหลือ ${r.androidStudioCalls} คำสั่ง/วัน\n• Google AI Studio API: เหลือ ${r.aiStudioCalls} req/วัน\n💡 กระจายงาน Refactor/Compose UI มาทางนี้เพื่อเซฟ Pool รวม Antigravity!`;
    }
    if (has('veo', 'วิดีโอ', 'วีดิโอ', 'คลิป', 'flow', '10 วิ', 'tiktok', 'reels')) {
      return `โถวิดีโอ 10 วิ (แบบแชร์ Pool จริง) 🎬\n• Flow Wallet: เลือกทำ 10 วิ 720p ได้ ${r.flow10s720p} คลิป หรือ 360p ดราฟต์ ${r.flow10s360p} คลิป หรือ Veo Lite ${r.flowVeoLite} คลิป\n• รวมส่วนแบ่ง Gemini Pool → แนะนำ ~${r.total10sVideos} คลิป 720p โดยไม่เบียดแชตหลัก!` +
        (r.total10sVideos <= 2 ? '\n😵 เอื้อๆๆๆ คลิปใกล้หมดแล้ว สลับไป Kling 2.1 หรือ Runway Gen-4 เลย!' : '');
    }
    if (has('antigravity', 'agy', 'claude', 'คลาด', 'โค้ด', 'opus', 'neon', 'helium', 'carbon')) {
      const pG = r.pools.find((x) => x.poolId === POOL_IDS.AGY_GEMINI);
      const pC = r.pools.find((x) => x.poolId === POOL_IDS.AGY_CLAUDE);
      const gLine = hasSecondary(pG)
        ? `${pG.windowLabel} ${Math.round(primaryRatio(pG) * 100)}% • ${pG.secondaryWindowLabel} ${Math.round(secondaryRatio(pG) * 100)}%`
        : `${r.agyGooglePct}%`;
      const cLine = !r.plan.hasClaude
        ? '🔒 ล็อกตามแพ็ก'
        : hasSecondary(pC)
          ? `${pC.windowLabel} ${Math.round(primaryRatio(pC) * 100)}% • ${pC.secondaryWindowLabel} ${Math.round(secondaryRatio(pC) * 100)}%`
          : `${r.agyClaudePct}%`;
      return `สถานะ Antigravity (Shared Pool 2 ชั้น) 🚀\n• Pool รวม Google Models (Neon/Carbon/Helium/Hydrogen): ${gLine}\n• Pool รวม Claude Models (Opus 5.5 + Sonnet 5.5): ${cLine}\n💡 ใช้ Helium งานย่อย (เผาช้ากว่า Carbon 9 เท่า / Neon 4 เท่า) และโยนงาน IDE ไป Android Studio API (${r.androidStudioCalls} คำสั่ง)!`;
    }
    if (has('ค่ายอื่น', 'ย้าย', 'switch', 'alternative', 'หมด')) {
      return `เหมียวเช็กให้แล้วว่าควรย้ายค่ายไหม 🐾\n` +
        r.alternatives.map((a) => `🔸 ${a.areaTh} (${a.reasonTh})\n👉 ${a.tools.join(', ')}`).join('\n\n');
    }
    return `${r.moodTitle}\n• คลิป 10 วิ (ไม่นับซ้ำ Pool): ~${r.total10sVideos} คลิป\n• เจนภาพ: ~${r.totalImages} ภาพ (Whisk แยก ${r.whiskImg})\n• สรุปเอกสาร: ~${r.estimatedA4Pages.toLocaleString()} หน้า A4 (~${formatTokens(r.estimatedTokens)} tokens)\n• Pool AGY Google: ${r.agyGooglePct}% • Gemini Pool: ${r.geminiPct}% • Android Studio API: ${r.androidStudioCalls} คำสั่ง\n• Pool แยกที่ยังไม่เคยแตะ: ${r.unusedQuotas.length} Pool!`;
  }

  function importUsageText(raw, state) {
    const text = String(raw || '').trim();
    if (!text) return { count: 0, msg: 'ยังไม่มีข้อความสำหรับนำเข้า' };
    let count = 0;
    const setPct = (poolId, pct, secondary = false) => {
      const p = state.pools.find((x) => x.poolId === poolId);
      if (!p || p.locked) return;
      if (secondary && hasSecondary(p)) {
        const rem = p.secondaryLimitUnits * (Math.min(100, Math.max(0, pct)) / 100);
        p.secondaryUsedUnits = Math.max(0, p.secondaryLimitUnits - rem);
        count++;
      } else if (!secondary) {
        const rem = p.limitUnits * (Math.min(100, Math.max(0, pct)) / 100);
        p.usedUnits = Math.max(0, p.limitUnits - rem);
        count++;
      }
    };
    const setAbs = (poolId, val) => {
      const p = state.pools.find((x) => x.poolId === poolId);
      if (p && !p.locked) {
        const rem = Math.min(p.limitUnits, Math.max(0, val));
        p.usedUnits = Math.max(0, p.limitUnits - rem);
        count++;
      }
    };
    const rules = [
      [/(?:agy|antigravity)\s*(?:week|weekly|สัปดาห์)\D{0,10}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.AGY_GEMINI, v, true)],
      [/(?:claude|opus|sonnet)\s*(?:week|weekly|สัปดาห์)\D{0,10}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.AGY_CLAUDE, v, true)],
      [/gemini(?:\s*app)?\s*(?:week|weekly|สัปดาห์)\D{0,10}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.GEMINI_APP, v, true)],
      [/(?:agy|antigravity|neon|carbon|helium)\D{0,18}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.AGY_GEMINI, v)],
      [/(?:claude|opus|sonnet)\D{0,18}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.AGY_CLAUDE, v)],
      [/gemini(?:\s*app)?\D{0,18}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.GEMINI_APP, v)],
      [/notebook\D{0,20}(\d+(?:\.\d+)?)\s*%/i, (v) => setPct(POOL_IDS.NOTEBOOK_LM, v)],
      [/flow\D{0,20}(\d+(?:\.\d+)?)/i, (v) => setAbs(POOL_IDS.FLOW_CREDITS, v)],
      [/android\s*studio\D{0,20}(\d+(?:\.\d+)?)/i, (v) => setAbs(POOL_IDS.ANDROID_STUDIO, v)],
      [/ai\s*studio\D{0,20}(\d+(?:\.\d+)?)/i, (v) => setAbs(POOL_IDS.AI_STUDIO, v)],
      [/whisk\D{0,15}(\d+(?:\.\d+)?)/i, (v) => setAbs(POOL_IDS.WHISK, v)]
    ];
    for (const [re, fn] of rules) {
      const m = text.match(re);
      if (m && m[1]) fn(parseFloat(m[1]));
    }
    return {
      count,
      msg: count > 0 ? `ซิงค์ Pool สำเร็จ ${count} รายการ! ทุกโมเดลใน Pool เดียวกันอัปเดตพร้อมกันทันที 🌿` : 'จับรูปแบบไม่ได้ ลองเช่น: Gemini 70%, AGY 65%, AGY weekly 80%, Claude 40%, Flow 720'
    };
  }

  return {
    PLANS, POOL_IDS, buildPools, deriveBuckets, applyAction,
    hasSecondary, primaryRemaining, primaryRatio, secondaryRemaining, secondaryRatio, isSecondaryBottleneck,
    poolRemaining, poolRatio, moodStageFor, formatTokens, formatReset, analyze, answerQuestion, importUsageText
  };
});
