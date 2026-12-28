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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catnip.quota.advisor.ContentAdvisorEngine
import com.catnip.quota.advisor.VoiceAdvisorResponder
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.model.ServiceCategory
import com.catnip.quota.model.WidgetBgStyle
import com.catnip.quota.ui.catnip.CatnipCatJarArtwork
import com.catnip.quota.ui.components.MaewmaoCreditPill
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.ratioColor
import com.catnip.quota.update.OtaUpdateState
import com.catnip.quota.widget.CatnipWidgetSize

@Composable
fun HomeJarScreen(
    state: QuotaDashboardState,
    otaState: OtaUpdateState = OtaUpdateState(),
    hasOverlayPermission: Boolean,
    hasPinnedWidget: Boolean,
    onStartOtaInstall: () -> Unit = {},
    onSelectWidgetBgStyle: (WidgetBgStyle) -> Unit,
    onPinWidget: (CatnipWidgetSize) -> Unit,
    onToggleOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onEnableBoth: () -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onToggleLockScreenNotification: (Boolean) -> Unit,
    onRestoreRealStatus: () -> Unit,
    onOpenLiveGoogleSync: () -> Unit,
    onRefreshRealtimeNow: () -> Unit,
    onOpenCredit: () -> Unit,
    onOpenCategory: (ServiceCategory) -> Unit,
    onOpenAdvisor: () -> Unit
) {
    val report = remember(state) { ContentAdvisorEngine.analyze(state) }
    val nextReset = state.nextResetMillis?.let { VoiceAdvisorResponder.formatResetRemaining(it, state.liveTickEpochMillis) } ?: "-"
    val syncElapsed = com.catnip.quota.data.QuotaRepository.formatElapsedThai(
        state.account.lastSyncedEpochMillis,
        state.liveTickEpochMillis
    )
    val activeModeLabel = when {
        hasPinnedWidget && state.isOverlayRunning -> "เปิดทั้งคู่ (Widget + Float)"
        hasPinnedWidget -> "โหมด Widget หน้าโฮม"
        state.isOverlayRunning -> "โหมด Float ลอยหน้าจอ"
        else -> "โหมดในแอปอย่างเดียว"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CatnipColors.BgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // GitHub OTA Auto-Update Banner (appears automatically when a newer release exists on GitHub!)
        if (otaState.hasUpdate || otaState.downloading) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(CatnipColors.BgCard)
                        .border(1.5.dp, CatnipColors.CatnipCyan, RoundedCornerShape(20.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "🚀 มีเวอร์ชันใหม่ v${otaState.latestVersion} บน GitHub! (ปัจจุบัน v${otaState.currentVersion})",
                        color = CatnipColors.CatnipCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (otaState.releaseNotesTh.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = otaState.releaseNotesTh.take(200),
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp
                        )
                    }
                    if (otaState.downloading) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { otaState.downloadProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                            color = CatnipColors.CatnipMint,
                            trackColor = CatnipColors.BgCardElevated
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(otaState.statusMessage, color = CatnipColors.CatnipMint, fontSize = 11.sp)
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onStartOtaInstall,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CatnipColors.CatnipCyan,
                                contentColor = Color(0xFF042219)
                            )
                        ) {
                            val btnText = if (otaState.downloadedApkPath != null) {
                                "📦 ติดตั้ง v${otaState.latestVersion} ทันที"
                            } else {
                                "⬇️ อัปเดตเป็น v${otaState.latestVersion} อัตโนมัติ (GitHub OTA)"
                            }
                            Text(btnText, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // Realtime Live Sync Status Bar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CatnipColors.BgCard)
                    .border(
                        1.2.dp,
                        if (state.isLiveConnected) CatnipColors.CatnipMint.copy(alpha = 0.65f)
                        else CatnipColors.WarningAmber.copy(alpha = 0.65f),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.syncSourceLabelTh,
                            color = if (state.isLiveConnected) CatnipColors.CatnipMint else CatnipColors.WarningAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "อัปเดตล่าสุด: $syncElapsed • รีเซ็ตถัดไป $nextReset",
                            color = CatnipColors.TextSecondary,
                            fontSize = 10.5.sp
                        )
                        if (state.lastSyncMessageTh.isNotBlank()) {
                            Text(
                                text = state.lastSyncMessageTh,
                                color = Color(0xFFCBD5E1),
                                fontSize = 10.sp
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(CatnipColors.BgCardElevated)
                            .border(1.dp, CatnipColors.CatnipCyan, RoundedCornerShape(10.dp))
                            .clickable { onRefreshRealtimeNow() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("🔄 ซิงค์สด", color = CatnipColors.CatnipCyan, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onOpenLiveGoogleSync,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CatnipColors.CatnipMint,
                        contentColor = Color(0xFF042219)
                    )
                ) {
                    Text(
                        text = if (state.isLiveConnected) "🌐 เปิดหน้า Google Live Sync (เชื่อมแล้ว)" else "🌐 เชื่อมต่อบัญชี Google จริง (Live Sync)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Hero Card: Animated Catnip Cat holding Quota Jar
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF172542), CatnipColors.BgCard)
                        )
                    )
                    .border(
                        1.5.dp,
                        ratioColor(state.overallRemainingRatio).copy(alpha = 0.65f),
                        RoundedCornerShape(26.dp)
                    )
                    .padding(18.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.account.email,
                                color = CatnipColors.TextSecondary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = state.account.planTier.titleTh,
                                color = CatnipColors.CatnipMint,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MaewmaoCreditPill(onClick = onOpenCredit)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(CatnipColors.BgCardElevated)
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "รีเซ็ต $nextReset",
                                    color = CatnipColors.CatnipCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (state.isSimulationActive) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CatnipColors.WarningAmber.copy(alpha = 0.16f))
                                .border(1.dp, CatnipColors.WarningAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🧪 ${state.simulationLabelTh ?: "กำลังแสดงโหมดจำลอง"}",
                                    color = CatnipColors.WarningAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "โควต้าจริงของคุณยังถูกเก็บไว้อย่างปลอดภัย",
                                    color = CatnipColors.TextSecondary,
                                    fontSize = 9.5.sp
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CatnipColors.CatnipCyan)
                                    .clickable { onRestoreRealStatus() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "↩️ สถานะปัจจุบัน",
                                    color = Color(0xFF042219),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    CatnipCatJarArtwork(
                        remainingRatio = state.overallRemainingRatio,
                        size = 172.dp,
                        showPercentPill = true
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = report.catMoodTitleTh,
                        color = CatnipColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = report.catMoodMessageTh,
                        color = CatnipColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        // Display Mode Chooser Card: Home Screen Widget (1x1 / 2x2 / 3x3) OR Float OR Both (Never forced!)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(CatnipColors.BgCard)
                    .border(1.dp, CatnipColors.CatnipMint.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Widgets,
                            contentDescription = null,
                            tint = CatnipColors.CatnipMint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "เลือกรูปแบบแสดงผล",
                            color = CatnipColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CatnipColors.BgCardElevated)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = activeModeLabel,
                            color = CatnipColors.CatnipCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "เลือกใช้แค่ Widget หน้าโฮม, เปิด Float แมวลอย หรือเปิดทั้งคู่ก็ได้ (ไม่บังคับ Float)",
                    color = CatnipColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )

                // Widget Background Theme Picker: ใส / ขาว / ดำ
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CatnipColors.BgCardElevated)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "พื้นหลัง Widget:",
                        color = CatnipColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    WidgetBgStyle.entries.forEach { style ->
                        val selected = state.widgetBgStyle == style
                        val swatchColor = when (style) {
                            WidgetBgStyle.TRANSPARENT -> Color(0xFF475569)
                            WidgetBgStyle.WHITE -> Color(0xFFFFFFFF)
                            WidgetBgStyle.BLACK -> Color(0xFF090E1A)
                        }
                        val emoji = when (style) {
                            WidgetBgStyle.TRANSPARENT -> "🔲"
                            WidgetBgStyle.WHITE -> "⬜"
                            WidgetBgStyle.BLACK -> "⬛"
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) CatnipColors.CatnipMint.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) CatnipColors.CatnipMint else swatchColor.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectWidgetBgStyle(style) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$emoji ${style.labelTh}",
                                color = if (selected) CatnipColors.CatnipMint else CatnipColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 3 Widget Size Pinning Cards (1x1, 2x2, 3x3)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetSizeOptionCard(
                        sizeTitle = "1×1",
                        emoji = "🏺",
                        desc = "แมว+โถ\n% ในโถ",
                        accent = CatnipColors.CatnipCyan,
                        modifier = Modifier.weight(1f),
                        onClick = { onPinWidget(CatnipWidgetSize.SIZE_1X1) }
                    )
                    WidgetSizeOptionCard(
                        sizeTitle = "2×2",
                        emoji = "🐱",
                        desc = "แมว + %\nไมค์ขวาล่าง",
                        accent = CatnipColors.CatnipViolet,
                        modifier = Modifier.weight(1f),
                        onClick = { onPinWidget(CatnipWidgetSize.SIZE_2X2) }
                    )
                    WidgetSizeOptionCard(
                        sizeTitle = "3×3 เต็ม",
                        emoji = "🎤",
                        desc = "บับเบิ้ลบน\nไมค์กลางล่าง",
                        accent = CatnipColors.CatnipMint,
                        modifier = Modifier.weight(1f),
                        onClick = { onPinWidget(CatnipWidgetSize.SIZE_3X3) }
                    )
                }

                Text(
                    text = "💡 แตะ 1 ครั้งเข้าแอป • แตะ 🎤 บน Widget (2×2 ขวาล่าง / 3×3 กลางล่าง) หรือกดค้างแมว Float / ไอคอนแอป เพื่อคุยไมค์ทันที",
                    color = CatnipColors.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )

                // Optional Float Button + Enable Both Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (hasOverlayPermission) onToggleOverlay()
                            else onRequestOverlayPermission()
                        },
                        modifier = Modifier
                            .weight(1.15f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isOverlayRunning) CatnipColors.DangerCoral else CatnipColors.CatnipMint,
                            contentColor = if (state.isOverlayRunning) Color.White else Color(0xFF042219)
                        )
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                !hasOverlayPermission -> "อนุญาต Float"
                                state.isOverlayRunning -> "ปิด Float (เปิดอยู่)"
                                else -> "เปิด Float แมวลอย"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onEnableBoth,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CatnipColors.CatnipCyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = CatnipColors.CatnipCyan
                        )
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "เปิดทั้งคู่ ✨",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }

                // Auto-start Float Toggle (Default OFF, optional)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CatnipColors.BgCardElevated)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "เปิด Float อัตโนมัติตั้งแต่เปิดเครื่อง (ตัวเลือกเสริม)",
                            color = CatnipColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ปิดไว้เป็นค่าเริ่มต้น • ในหน้า Float มีปุ่ม ปิด Float / ซ่อน / กลับหน้าหลัก",
                            color = CatnipColors.TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = state.autoStartOverlayOnBoot,
                        onCheckedChange = onToggleAutoStart,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF042219),
                            checkedTrackColor = CatnipColors.CatnipMint
                        )
                    )
                }

                // Lock-Screen Rich Notification + Lock Screen Widget Info
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CatnipColors.BgCardElevated)
                        .border(
                            1.dp,
                            if (state.lockScreenNotificationEnabled) CatnipColors.CatnipCyan.copy(alpha = 0.55f)
                            else Color.Transparent,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🔒 การ์ดแมวเมา % ค้างบนหน้าจอล็อก (Lock Screen)",
                            color = CatnipColors.CatnipCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "โชว์รูปแมวถือโถ + % + คลิป/AGY + ปุ่มซิงค์/ไมค์บนหน้าจอล็อก (ทำงานแม้ปิด Float!) • Widget ทั้ง 3 ขนาดรองรับปักบนหน้าจอล็อกแล้ว (Samsung One UI / Android 15+)",
                            color = CatnipColors.TextSecondary,
                            fontSize = 9.5.sp,
                            lineHeight = 13.sp
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Switch(
                        checked = state.lockScreenNotificationEnabled,
                        onCheckedChange = onToggleLockScreenNotification,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF042219),
                            checkedTrackColor = CatnipColors.CatnipCyan
                        )
                    )
                }
            }
        }

        // Quick Capacity KPI Strip (Veo 10s, Images, A4 Pages, Tokens, Android Studio API)
        item {
            Text(
                text = "ผลิตงานได้อีกเท่าไหร่ตอนนี้?",
                color = CatnipColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickKpiCard(
                        emoji = "🎬",
                        value = "${report.totalVideo10sClips} คลิป",
                        label = "Veo/Flow 10 วิ",
                        accent = CatnipColors.CatnipMint,
                        onClick = onOpenAdvisor
                    )
                }
                item {
                    QuickKpiCard(
                        emoji = "🎨",
                        value = "${report.totalImagesRemaining} ภาพ",
                        label = "Gemini + Whisk",
                        accent = CatnipColors.CatnipCyan,
                        onClick = onOpenAdvisor
                    )
                }
                item {
                    QuickKpiCard(
                        emoji = "📄",
                        value = "~${ContentAdvisorEngine.formatCompactInt(report.estimatedA4PagesRemaining)} หน้า",
                        label = "สรุปงาน (A4)",
                        accent = CatnipColors.CatnipViolet,
                        onClick = onOpenAdvisor
                    )
                }
                item {
                    QuickKpiCard(
                        emoji = "🧮",
                        value = "~${ContentAdvisorEngine.formatTokens(report.estimatedTokensRemaining)}",
                        label = "Tokens รวม",
                        accent = CatnipColors.WarningAmber,
                        onClick = onOpenAdvisor
                    )
                }
                item {
                    QuickKpiCard(
                        emoji = "🤖",
                        value = "${report.androidStudioCallsRemaining} ครั้ง",
                        label = "Android Studio API",
                        accent = CatnipColors.CatnipMint,
                        onClick = { onOpenCategory(ServiceCategory.OTHERS) }
                    )
                }
            }
        }

        // Unused 100% Quota Alert Strip (Maximizing Subscription Value!)
        if (report.unusedQuotas.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(CatnipColors.WarningAmber.copy(alpha = 0.12f))
                        .border(1.dp, CatnipColors.WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .clickable { onOpenAdvisor() }
                        .padding(14.dp)
                ) {
                    Text(
                        text = "🎁 โควต้าที่ยังไม่เคยแตะ (${report.unusedQuotas.size} รายการ • เหลือเต็ม 100%)",
                        color = CatnipColors.WarningAmber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    report.unusedQuotas.take(4).forEach { item ->
                        Text(
                            text = "• [${item.categoryShort}] ${item.titleTh} (${item.remainingLabel}) — รีเซ็ตใน ${item.resetHint}",
                            color = CatnipColors.TextPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "แตะเพื่อดูแผนกระจายโควต้าให้คุ้มแพ็ก ${state.account.planTier.badgeShort} →",
                        color = CatnipColors.CatnipMint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Google Environment Categories Overview (filtered by user's checked Pools!)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "โควต้าแยกตามบริการที่เลือก (${state.activePools.size}/${state.pools.size} Pool)",
                    color = CatnipColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        items(state.enabledCategories) { category ->
            val ratio = state.categoryRatio(category)
            val pct = state.categoryPercent(category)
            val catPools = state.poolsFor(category).filter { !it.isLockedOnCurrentPlan }
            val unusedInCat = catPools.count { it.isUntouched }
            val accent = ratioColor(ratio)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CatnipColors.BgCard)
                    .border(1.dp, CatnipColors.BorderSubtle, RoundedCornerShape(18.dp))
                    .clickable { onOpenCategory(category) }
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(category.emoji, fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.titleTh,
                            color = CatnipColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${catPools.size} Pool ใช้งานได้" + if (unusedInCat > 0) " • 🟢 Pool ว่าง 100% ($unusedInCat)" else " • แชร์ Pool 2 ชั้น",
                            color = CatnipColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = "$pct%",
                        color = accent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.08f)
                )
                if (catPools.any { it.hasSecondaryWindow }) {
                    Spacer(Modifier.height(8.dp))
                    catPools.take(2).forEach { pool ->
                        if (pool.hasSecondaryWindow) {
                            val secLabel = pool.secondaryLabelTh.ifBlank {
                                pool.secondaryWindowType?.shortLabelTh ?: "รอง"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "⏱️ ${pool.windowType.shortLabelTh}: ${pool.primaryRemainingPercent}%",
                                    color = ratioColor(pool.primaryRemainingRatio),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "📆 $secLabel: ${pool.secondaryRemainingPercent}%",
                                    color = ratioColor(pool.secondaryRemainingRatio),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun QuickKpiCard(
    emoji: String,
    value: String,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(CatnipColors.BgCard)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Text(emoji, fontSize = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, color = CatnipColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun WidgetSizeOptionCard(
    sizeTitle: String,
    emoji: String,
    desc: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CatnipColors.BgCardElevated)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 20.sp)
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.AddBox,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = sizeTitle,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = desc,
            color = CatnipColors.TextSecondary,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}
