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
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catnip.quota.advisor.ContentAdvisorEngine
import com.catnip.quota.advisor.VoiceAdvisorResponder
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.model.ServiceCategory
import com.catnip.quota.ui.catnip.CatnipCatJarArtwork
import com.catnip.quota.ui.components.MaewmaoCreditPill
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.ratioColor

@Composable
fun HomeJarScreen(
    state: QuotaDashboardState,
    hasOverlayPermission: Boolean,
    onToggleOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onOpenCredit: () -> Unit,
    onOpenCategory: (ServiceCategory) -> Unit,
    onOpenAdvisor: () -> Unit
) {
    val report = remember(state) { ContentAdvisorEngine.analyze(state) }
    val nextReset = state.nextResetMillis?.let { VoiceAdvisorResponder.formatResetRemaining(it) } ?: "-"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CatnipColors.BgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = {
                            if (hasOverlayPermission) onToggleOverlay()
                            else onRequestOverlayPermission()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isOverlayRunning) CatnipColors.DangerCoral else CatnipColors.CatnipMint,
                            contentColor = if (state.isOverlayRunning) Color.White else Color(0xFF042219)
                        )
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                !hasOverlayPermission -> "อนุญาตให้แมวเมาลอยทับแอปอื่น"
                                state.isOverlayRunning -> "ปิดแมวเมาลอยหน้าจอชั่วคราว (กำลังทำงาน)"
                                else -> "ปล่อยแมวเมาถือโถลอยบนหน้าจอ! 🐱🌿"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(Modifier.height(10.dp))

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
                                text = "เปิดแมวเมาลอยอัตโนมัติตั้งแต่เปิดเครื่อง",
                                color = CatnipColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Auto-start Floating Cat หลังบูตมือถือ / เปิดแอป",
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

        // 5 Google Environment Categories Overview
        item {
            Text(
                text = "โควต้าแยกตามบริการ Google Environment",
                color = CatnipColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        items(ServiceCategory.entries) { category ->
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
                            text = "${catPools.size} Pool ใช้งานได้" + if (unusedInCat > 0) " • 🟢 Pool ว่าง 100% ($unusedInCat)" else " • แชร์ Pool ร่วมกัน",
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
