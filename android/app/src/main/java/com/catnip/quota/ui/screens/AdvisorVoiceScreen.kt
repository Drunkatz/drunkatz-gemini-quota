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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.catnip.quota.advisor.ContentAdvisorEngine
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.healthColor
import com.catnip.quota.voice.VoiceUiState

@Composable
fun AdvisorVoiceScreen(
    state: QuotaDashboardState,
    voiceState: VoiceUiState,
    onToggleMic: () -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onAskQuestion: (String) -> Unit
) {
    val report = remember(state) { ContentAdvisorEngine.analyze(state) }
    var draftQuestion by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "มีโควต้าไหนที่ยังไม่ได้ใช้บ้าง?",
        "ทำคลิป 10 วิ Veo ได้อีกกี่คลิป?",
        "สรุปงานได้อีกกี่หน้า A4 / กี่ token?",
        "เช็ก Android Studio API",
        "Antigravity Google & Claude เหลือเท่าไหร่?",
        "ควรสลับไป AI ค่ายอื่นไหม?"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CatnipColors.BgDeep)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Unused Quotas + Subscription Allocation Strategy
            item {
                Text(
                    text = "🎯 แผนกระจายโควต้าให้คุ้มแพ็ก ${state.account.planTier.badgeShort}",
                    color = CatnipColors.CatnipMint,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "ใช้งานไปแล้ว ${report.subscriptionUtilizationPercent}% • เหลืออีก ~${ContentAdvisorEngine.formatTokens(report.estimatedTokensRemaining)} tokens • สรุปงานได้ ~${ContentAdvisorEngine.formatCompactInt(report.estimatedA4PagesRemaining)} หน้า A4",
                    color = CatnipColors.TextSecondary,
                    fontSize = 12.sp
                )
            }

            items(report.allocationTips) { tip ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CatnipColors.BgCard)
                        .border(1.dp, CatnipColors.CatnipMint.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(CatnipColors.CatnipMint.copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(tip.impactBadge, color = CatnipColors.CatnipMint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(tip.titleTh, color = CatnipColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(tip.detailTh, color = CatnipColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }

            // 2. Concrete Remaining Capacities (Veo, Images, A4, Tokens, Podcasts, Dev)
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "📦 ผลิต Content อะไรได้อีกเท่าไหร่ตอนนี้?",
                    color = CatnipColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            items(report.capacities) { cap ->
                val accent = healthColor(cap.health)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CatnipColors.BgCard)
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(cap.icon, fontSize = 22.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cap.titleTh, color = CatnipColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(cap.countSummary, color = accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(cap.detailTh, color = CatnipColors.TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }

            // 3. Alternative AI Recommendations ("ไปใช้ AI ตัวอื่นดีไหม?")
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (report.shouldSwitchOutsideGoogle) "🚨 แนะนำสลับไป AI ค่ายอื่นชั่วคราว" else "🧭 เทียบทางเลือก AI ค่ายอื่น",
                    color = if (report.shouldSwitchOutsideGoogle) CatnipColors.DangerCoral else CatnipColors.CatnipCyan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            items(report.alternatives) { alt ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (alt.urgencyHigh) CatnipColors.DangerCoral.copy(alpha = 0.14f)
                            else CatnipColors.BgCard
                        )
                        .border(
                            1.dp,
                            if (alt.urgencyHigh) CatnipColors.DangerCoral.copy(alpha = 0.6f)
                            else CatnipColors.BorderSubtle,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(alt.areaTh, color = CatnipColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(alt.reasonTh, color = CatnipColors.TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "👉 ทางเลือก: ${alt.alternatives.joinToString(" • ")}",
                        color = if (alt.urgencyHigh) CatnipColors.WarningAmber else CatnipColors.CatnipCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // 4. Interactive Catnip Voice & Chat History
            item {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🎤 คุยกับแมวเมาแคทนิป (ไมค์ / พิมพ์)",
                        color = CatnipColors.CatnipViolet,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { onToggleTts(!state.voiceReadbackEnabled) }) {
                        Icon(
                            imageVector = if (state.voiceReadbackEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "เสียงอ่านตอบกลับ",
                            tint = if (state.voiceReadbackEnabled) CatnipColors.CatnipMint else CatnipColors.TextSecondary
                        )
                    }
                }
            }

            items(state.messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (msg.isUser) CatnipColors.CatnipViolet.copy(alpha = 0.28f)
                                else CatnipColors.BgCardElevated
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = (if (msg.isUser) "" else "🐱 ") + msg.text,
                            color = CatnipColors.TextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }

        // Bottom Voice + Quick Prompts Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CatnipColors.BgCard)
                .border(1.dp, CatnipColors.BorderSubtle)
                .padding(10.dp)
        ) {
            if (voiceState.isListening || !voiceState.statusMessage.isNullOrBlank()) {
                Text(
                    text = if (voiceState.partialTranscript.isNotBlank()) "🎤 \"${voiceState.partialTranscript}\"" else voiceState.statusMessage.orEmpty(),
                    color = CatnipColors.CatnipViolet,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                items(quickPrompts) { prompt ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CatnipColors.BgCardElevated)
                            .clickable { onAskQuestion(prompt) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(prompt, color = CatnipColors.TextPrimary, fontSize = 11.sp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (voiceState.isListening) CatnipColors.DangerCoral else CatnipColors.CatnipViolet)
                        .clickable { onToggleMic() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "กดพูดผ่านไมค์", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = draftQuestion,
                    onValueChange = { draftQuestion = it },
                    placeholder = { Text("ถามแมวเมา หรือกดปุ่มไมค์...", fontSize = 13.sp, color = CatnipColors.TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CatnipColors.CatnipMint,
                        unfocusedBorderColor = CatnipColors.BorderSubtle,
                        focusedTextColor = CatnipColors.TextPrimary,
                        unfocusedTextColor = CatnipColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (draftQuestion.isNotBlank()) {
                            onAskQuestion(draftQuestion)
                            draftQuestion = ""
                        }
                    },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(CatnipColors.CatnipMint)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ส่งคำถาม", tint = Color(0xFF042219))
                }
            }
        }
    }
}
