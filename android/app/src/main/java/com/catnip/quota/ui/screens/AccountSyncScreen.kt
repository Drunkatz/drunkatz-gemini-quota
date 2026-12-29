package com.catnip.quota.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catnip.quota.model.GooglePlanTier
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.update.OtaUpdateState

@Composable
fun AccountSyncScreen(
    state: QuotaDashboardState,
    otaState: OtaUpdateState = OtaUpdateState(),
    onCheckOtaUpdate: () -> Unit = {},
    onStartOtaInstall: () -> Unit = {},
    onOpenOtaReleasePage: (String) -> Unit = {},
    onPickDeviceGoogleAccount: () -> Unit,
    onSelectPlanTier: (GooglePlanTier) -> Unit,
    onTogglePoolEnabled: (String) -> Unit,
    onSelectPoolPreset: (Boolean) -> Unit,
    onImportUsageText: (String) -> String,
    onSaveGeminiApiKey: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenLiveGoogleSync: (String) -> Unit,
    onRefreshRealtimeNow: () -> Unit,
    onSimulateFull: () -> Unit,
    onSimulateLowQuota: () -> Unit,
    onRestoreRealStatus: () -> Unit,
    onResetFresh: () -> Unit,
    onOpenCredit: () -> Unit
) {
    var syncInput by remember { mutableStateOf("") }
    var syncResult by remember { mutableStateOf<String?>(null) }
    var apiKeyInput by remember(state.account.geminiApiKey) { mutableStateOf(state.account.geminiApiKey) }
    var apiSavedHint by remember { mutableStateOf(false) }

    val syncElapsed = com.catnip.quota.data.QuotaRepository.formatElapsedThai(
        state.account.lastSyncedEpochMillis,
        state.liveTickEpochMillis
    )

    val officialDashboards = listOf(
        "✨ Gemini App Usage (UI-Only)" to "https://gemini.google.com/usage",
        "🔑 Google AI Studio Projects (UI-Only)" to "https://aistudio.google.com/projects",
        "💎 Google One AI Activity (Live Sync)" to "https://one.google.com/ai/activity",
        "🚀 Antigravity Usage (Settings > Usage)" to "https://antigravity.google/",
        "🎬 Google Flow Veo Credits (UI-Only)" to "https://flow.google.com/",
        "📓 NotebookLM Gemini Notebook (UI-Only)" to "https://notebooklm.google.com",
        "AI Studio API Rate Limits" to "https://aistudio.google.com/rate-limit",
        "Android Studio Gemini API & Quotas" to "https://developer.android.com/studio/preview/gemini"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CatnipColors.BgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // GitHub OTA Auto-Update Card
        item {
            SectionCard(title = "🚀 อัปเดตแอปอัตโนมัติ (GitHub OTA Auto-Update)") {
                Text(
                    text = "เวอร์ชันปัจจุบัน: v${otaState.currentVersion} (build ${otaState.currentVersionCode})" +
                        if (otaState.latestVersion.isNotBlank()) " • ล่าสุดบน GitHub: v${otaState.latestVersion}" else "",
                    color = if (otaState.hasUpdate) CatnipColors.CatnipCyan else CatnipColors.CatnipMint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                if (otaState.statusMessage.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(otaState.statusMessage, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                }
                if (otaState.hasUpdate && otaState.releaseNotesTh.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(otaState.releaseNotesTh.take(260), color = CatnipColors.TextSecondary, fontSize = 11.sp)
                }
                if (otaState.downloading) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { otaState.downloadProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                        color = CatnipColors.CatnipMint,
                        trackColor = CatnipColors.BgCardElevated
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onCheckOtaUpdate,
                        enabled = !otaState.checking && !otaState.downloading,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            if (otaState.checking) "⏳ กำลังเช็ก..." else "🔄 ตรวจอัปเดต",
                            color = CatnipColors.CatnipCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (otaState.hasUpdate) {
                        Button(
                            onClick = onStartOtaInstall,
                            enabled = !otaState.downloading,
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CatnipColors.CatnipMint,
                                contentColor = Color(0xFF042219)
                            )
                        ) {
                            Text(
                                if (otaState.downloadedApkPath != null) "📦 ติดตั้งทันที" else "⬇️ อัปเดตเลย (OTA)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onOpenOtaReleasePage(otaState.releaseUrl) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("🌐 GitHub Releases", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 0. Live Realtime Google Sync Card
        item {
            SectionCard(title = "⚡ ซิงค์โควต้าจริงแบบ Realtime (Google Live Sync)") {
                Text(
                    text = "${state.syncSourceLabelTh} • อัปเดต: $syncElapsed",
                    color = if (state.isLiveConnected) CatnipColors.CatnipMint else CatnipColors.WarningAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                if (state.lastSyncMessageTh.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(state.lastSyncMessageTh, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "ล็อกอินบัญชี Google ของคุณในหน้าต่าง Live Sync ครั้งเดียว (เก็บคุกกี้ถาวร) แล้วแอปจะสแกนเครดิต/โควต้าและเวลารีเซ็ตจริงอัปเดตทั้งแอป Float และ Widget ทันที!\n\n" +
                        "⚠️ หมายเหตุสำคัญ: ต้องติดตั้ง Antigravity CLI (agy) ในคอมด้วยนะครับ (มีแค่ IDE จะไม่ดึง/ไม่เตือนโควต้า AGY) • แนะนำที่สุดคือลงทั้ง PC Client + Android Client ให้ Sync กันภายใต้ Wi-Fi เดียวกัน • ส่วน Playwright (Gemini/NotebookLM) ให้รันบน PC เท่านั้น ไม่แนะนำบน Termux มือถือ (ใช้ ntfy.sh รับแจ้งเตือนเข้ามือถือฟรีแทนได้เลย!)",
                    color = CatnipColors.TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onOpenLiveGoogleSync("https://one.google.com/ai/activity") },
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CatnipColors.CatnipMint,
                            contentColor = Color(0xFF042219)
                        )
                    ) {
                        Text("🌐 เชื่อม Google จริง", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = onRefreshRealtimeNow,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("🔄 ซิงค์สด", color = CatnipColors.CatnipCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 0.2 Opt-in On-Device Antigravity Mobile Quota Reader (AccessibilityService — No Root, No PC!)
        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            SectionCard(title = "📱 ดึงโควต้าจากแอป Antigravity Mobile โดยตรง (ไม่ต้อง Root / ไม่ต้องใช้ PC!)") {
                Text(
                    text = "เปิดสิทธิ์ \"Catnip Quota Reader\" ในหน้า Accessibility ครั้งเดียว จากนั้นแค่เปิดหน้า Settings > Usage ในแอป Antigravity Mobile, Gemini หรือ NotebookLM (แท็บ การใช้งานและขีดจำกัดของ AI) — แอปจะดูด % และเวลารีเซ็ตเข้าโถให้อัตโนมัติบนเครื่องทันที (ไม่ส่งข้อมูลออกนอกเครื่อง)",
                    color = CatnipColors.TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        runCatching {
                            ctx.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CatnipColors.CatnipCyan,
                        contentColor = Color(0xFF042219)
                    )
                ) {
                    Text("👁️ เปิดสิทธิ์อ่านหน้าจอ Usage (Accessibility)", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // 0.5 Active Pool Checkboxes (Show & Compute ONLY Checked Pools!)
        item {
            SectionCard(title = "✅ เลือก Pool ที่ใช้จริง (แสดง & คำนวณเฉพาะที่ติ๊ก)") {
                Text(
                    text = "ติ๊กเลือกเฉพาะบริการที่คุณใช้ประจำ (เช่น Gemini + AGY + Flow) ที่ไม่ได้ติ๊กจะซ่อนไว้และไม่เอามาคิดรวมใน % แมวเมา / Widget / หน้าจอล็อก",
                    color = CatnipColors.TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onSelectPoolPreset(true) },
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CatnipColors.CatnipViolet,
                            contentColor = Color.White
                        )
                    ) {
                        Text("🎯 Gemini + AGY + Flow", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = { onSelectPoolPreset(false) },
                        modifier = Modifier.weight(0.9f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("☑️ เลือกทั้งหมด", color = CatnipColors.CatnipMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.pools.forEach { pool ->
                        val enabled = state.isPoolEnabled(pool.poolId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (enabled) CatnipColors.BgCardElevated else Color(0xFF0E1526))
                                .border(
                                    1.dp,
                                    if (enabled) CatnipColors.CatnipMint.copy(alpha = 0.45f) else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onTogglePoolEnabled(pool.poolId) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = enabled,
                                onCheckedChange = { onTogglePoolEnabled(pool.poolId) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = CatnipColors.CatnipMint,
                                    checkmarkColor = Color(0xFF042219),
                                    uncheckedColor = CatnipColors.TextSecondary
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pool.titleTh.substringBefore("(").trim() + if (pool.isLockedOnCurrentPlan) " 🔒" else "",
                                    color = if (enabled) CatnipColors.TextPrimary else CatnipColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = pool.windowType.shortLabelTh + if (pool.hasSecondaryWindow) " + ${pool.secondaryLabelTh}" else "",
                                    color = CatnipColors.TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. Primary Google Account on Device
        item {
            SectionCard(title = "👤 บัญชี Google หลักบนเครื่องนี้") {
                Text(
                    text = state.account.email,
                    color = CatnipColors.CatnipMint,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "เลือกบัญชี Google หลักจาก Android Account Manager เพื่อผูกแพ็กเกจและโควต้าของแต่ละเครื่อง",
                    color = CatnipColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onPickDeviceGoogleAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CatnipColors.CatnipMint,
                        contentColor = Color(0xFF042219)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("เลือกบัญชี Google หลักจากมือถือ", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Plan Tier Selector
        item {
            SectionCard(title = "💎 แพ็กเกจ Subscription ของบัญชีนี้") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GooglePlanTier.entries.forEach { tier ->
                        val selected = state.account.planTier == tier
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) CatnipColors.CatnipMint.copy(alpha = 0.16f) else CatnipColors.BgCardElevated)
                                .border(
                                    1.dp,
                                    if (selected) CatnipColors.CatnipMint else Color.Transparent,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectPlanTier(tier) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tier.titleTh, color = CatnipColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(tier.priceHint, color = CatnipColors.TextSecondary, fontSize = 11.sp)
                            }
                            if (selected) {
                                Text("✓ ใช้อยู่", color = CatnipColors.CatnipMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 3. Quick Sync Paste (agy /usage, Flow, Android Studio API)
        item {
            SectionCard(title = "⚡ ซิงค์ตัวเลขโควต้าด่วน (Paste จาก agy /usage หรือหน้าเว็บ)") {
                Text(
                    text = "วางข้อความโควต้าจาก Antigravity CLI (`/usage`), Flow หรือ Android Studio เช่น: `Neon 65%, Opus 40%, Flow 720, Veo 4, Android Studio 180`",
                    color = CatnipColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = syncInput,
                    onValueChange = { syncInput = it },
                    placeholder = { Text("Neon 70%, Helium 85%, Opus 30%, Flow 650, Android Studio 200", fontSize = 12.sp, color = CatnipColors.TextSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CatnipColors.CatnipMint,
                        unfocusedBorderColor = CatnipColors.BorderSubtle,
                        focusedTextColor = CatnipColors.TextPrimary,
                        unfocusedTextColor = CatnipColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        syncResult = onImportUsageText(syncInput)
                        syncInput = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CatnipColors.CatnipViolet)
                ) {
                    Text("นำเข้าและอัปเดตโถโควต้า", color = Color.White, fontWeight = FontWeight.Bold)
                }
                syncResult?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = CatnipColors.CatnipMint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 4. Optional Gemini / Android Studio API Key (BYOK)
        item {
            SectionCard(title = "🔑 Gemini / AI Studio API Key (ไม่บังคับ)") {
                Text(
                    text = "หากใส่คีย์จาก Google AI Studio แมวเมาจะใช้ Gemini API จริงในการตอบคำถามเสียง (ถ้าไม่ใส่จะใช้โหมดสมองออฟไลน์ที่คำนวณโควต้าได้ครบอยู่แล้ว)",
                    color = CatnipColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        apiSavedHint = false
                    },
                    placeholder = { Text("AIza... (เก็บเฉพาะในเครื่องคุณ)", fontSize = 12.sp, color = CatnipColors.TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CatnipColors.CatnipMint,
                        unfocusedBorderColor = CatnipColors.BorderSubtle,
                        focusedTextColor = CatnipColors.TextPrimary,
                        unfocusedTextColor = CatnipColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onSaveGeminiApiKey(apiKeyInput)
                        apiSavedHint = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (apiSavedHint) "✓ บันทึก API Key แล้ว" else "บันทึก API Key", color = CatnipColors.CatnipMint)
                }
            }
        }

        // 5. Official Google Dashboards Quick Links
        item {
            SectionCard(title = "🌐 เปิดหน้าเช็กโควต้าจริงของ Google") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    officialDashboards.forEach { (label, url) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CatnipColors.BgCardElevated)
                                .clickable { onOpenUrl(url) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = CatnipColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text("เปิด ↗", color = CatnipColors.CatnipCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 6. Non-destructive Simulation & Restore Current Status Utilities
        item {
            SectionCard(title = "🧪 จำลองอาการแมวเมา & คืนสถานะปัจจุบัน") {
                Text(
                    text = if (state.isSimulationActive) {
                        "⚠️ กำลังดูโหมดจำลอง (${state.simulationLabelTh}) — กดปุ่ม \"แสดงสถานะปัจจุบัน\" เพื่อกลับมาแสดงโควต้าจริงของคุณ!"
                    } else {
                        "ทดลองดูท่าทางแมวเมาตอนเต็ม/ใกล้หมดได้โดยไม่ทับโควต้าจริง และกดกลับสถานะปัจจุบันได้ตลอด"
                    },
                    color = if (state.isSimulationActive) CatnipColors.WarningAmber else CatnipColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onSimulateFull,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CatnipColors.CatnipMint, contentColor = Color(0xFF042219))
                    ) {
                        Text("🌿 จำลองเต็ม 100%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onSimulateLowQuota,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CatnipColors.DangerCoral, contentColor = Color.White)
                    ) {
                        Text("😵 จำลองใกล้หมด", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onRestoreRealStatus,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isSimulationActive) CatnipColors.CatnipCyan else CatnipColors.BgCardElevated,
                        contentColor = if (state.isSimulationActive) Color(0xFF042219) else CatnipColors.CatnipCyan
                    )
                ) {
                    Text(
                        text = if (state.isSimulationActive) "↩️ แสดงสถานะปัจจุบัน (คืนค่าโควต้าจริง)" else "🔄 แสดงสถานะปัจจุบัน (รีเฟรชโควต้าจริง)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onResetFresh,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("รีเซ็ตโควต้าจริงทั้งหมดเป็น 100% (เริ่มรอบบิลใหม่)", fontSize = 11.sp, color = CatnipColors.TextSecondary)
                }
            }
        }

        // 7. Creator Credit Card
        item {
            SectionCard(title = "🐱 เครดิตผู้สร้าง — แมวเมาเล่าเรื่อง") {
                Text(
                    text = "ไม่ต้องการคำขอบคุณใดๆ ขอแค่ติดตามเพจ “แมวเมาเล่าเรื่อง” ก็เป็นพระคุณยิ่งแล้วครับ",
                    color = CatnipColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onOpenCredit,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF59E0B),
                        contentColor = Color(0xFF1F1300)
                    )
                ) {
                    Text("🐱 เปิดหน้าเครดิตผู้สร้าง", fontWeight = FontWeight.Bold)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CatnipColors.BgCard)
            .border(1.dp, CatnipColors.BorderSubtle, RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Text(title, color = CatnipColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}
