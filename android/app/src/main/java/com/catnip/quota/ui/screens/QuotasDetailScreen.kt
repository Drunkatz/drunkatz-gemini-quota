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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.catnip.quota.advisor.VoiceAdvisorResponder
import com.catnip.quota.model.QuotaBucket
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.model.QuotaPool
import com.catnip.quota.model.ServiceCategory
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.healthColor
import kotlin.math.roundToInt

@Composable
fun QuotasDetailScreen(
    state: QuotaDashboardState,
    selectedCategory: ServiceCategory?,
    onSelectCategory: (ServiceCategory?) -> Unit,
    onAdjustUsage: (String, Double) -> Unit,
    onSetRemaining: (String, Double) -> Unit
) {
    var editingPool by remember { mutableStateOf<QuotaPool?>(null) }

    val filteredPools = remember(state.pools, selectedCategory) {
        if (selectedCategory == null) state.pools
        else state.pools.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CatnipColors.BgDeep)
    ) {
        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChipPill(
                    label = "ทุก Pool (${state.activePools.size})",
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) }
                )
            }
            items(ServiceCategory.entries) { cat ->
                FilterChipPill(
                    label = "${cat.emoji} ${cat.shortLabel} ${state.categoryPercent(cat)}%",
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            filteredPools.forEach { pool ->
                val members = state.buckets.filter { it.poolId == pool.poolId }

                // Authoritative Shared-Pool Master Card
                item(key = "pool_${pool.poolId}") {
                    SharedPoolHeaderCard(
                        pool = pool,
                        onCalibratePool = { if (!pool.isLockedOnCurrentPlan) editingPool = pool }
                    )
                }

                // Derived Model / Action Rows backed by this Shared Pool
                items(members, key = { it.id }) { bucket ->
                    QuotaBucketCard(
                        bucket = bucket,
                        pool = pool,
                        onUseStep = { onAdjustUsage(bucket.id, bucket.quickStep) },
                        onRefundStep = { onAdjustUsage(bucket.id, -bucket.quickStep) },
                        onEditPool = { if (!pool.isLockedOnCurrentPlan) editingPool = pool }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    editingPool?.let { targetPool ->
        var sliderPct by remember(targetPool.poolId) { mutableFloatStateOf(targetPool.remainingPercent.toFloat()) }
        val firstMember = state.buckets.firstOrNull { it.poolId == targetPool.poolId && !it.isLockedOnCurrentPlan }
        AlertDialog(
            onDismissRequest = { editingPool = null },
            containerColor = CatnipColors.BgCard,
            title = {
                Text(
                    "ปรับโควต้า Pool: ${targetPool.titleTh}",
                    color = CatnipColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        if (targetPool.isSharedAcrossModels) {
                            "ทุกโมเดล/ฟีเจอร์ใน Pool นี้จะอัปเดตตามสัดส่วนเดียวกันทันที!"
                        } else {
                            "Pool แยกอิสระ (${targetPool.windowType.labelTh})"
                        },
                        color = CatnipColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    val previewUnits = (targetPool.limitUnits * (sliderPct / 100f)).roundToInt()
                    Text(
                        "คงเหลือ: ${sliderPct.roundToInt()}% ($previewUnits / ${targetPool.limitUnits.roundToInt()} ${targetPool.unitNameTh})",
                        color = CatnipColors.CatnipMint,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Slider(
                        value = sliderPct,
                        onValueChange = { sliderPct = it },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = CatnipColors.CatnipMint,
                            activeTrackColor = CatnipColors.CatnipMint
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (firstMember != null) {
                            val targetVal = if (firstMember.unitTh.contains("%")) {
                                sliderPct.toDouble()
                            } else {
                                (targetPool.limitUnits * (sliderPct / 100.0)) / firstMember.costPerAction
                            }
                            onSetRemaining(firstMember.id, targetVal)
                        }
                        editingPool = null
                    }
                ) {
                    Text("บันทึก Pool", color = CatnipColors.CatnipMint, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPool = null }) {
                    Text("ยกเลิก", color = CatnipColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SharedPoolHeaderCard(
    pool: QuotaPool,
    onCalibratePool: () -> Unit
) {
    val barColor = healthColor(pool.health)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (pool.isSharedAcrossModels) Color(0xFF16243E) else CatnipColors.BgCardElevated
            )
            .border(
                1.5.dp,
                if (pool.isUntouched) CatnipColors.WarningAmber.copy(alpha = 0.7f) else barColor.copy(alpha = 0.5f),
                RoundedCornerShape(18.dp)
            )
            .clickable(enabled = !pool.isLockedOnCurrentPlan) { onCalibratePool() }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (pool.isSharedAcrossModels) "🔗 SHARED POOL" else "🟢 POOL แยกอิสระ",
                        color = if (pool.isSharedAcrossModels) CatnipColors.CatnipCyan else CatnipColors.CatnipMint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (pool.isUntouched) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(CatnipColors.WarningAmber.copy(alpha = 0.22f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text("ยังไม่เคยแตะ 100%", color = CatnipColors.WarningAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${pool.category.emoji} ${pool.titleTh}",
                    color = CatnipColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            if (pool.isLockedOnCurrentPlan) {
                Text("🔒 ล็อก", color = CatnipColors.LockedSlate, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${pool.remainingPercent}%",
                        color = barColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${pool.remainingUnits.toInt()}/${pool.limitUnits.toInt()} ${pool.unitNameTh}",
                        color = CatnipColors.TextSecondary,
                        fontSize = 10.sp
                    )
                }
            }
        }
        if (!pool.isLockedOnCurrentPlan) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { pool.remainingRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = barColor,
                trackColor = Color.White.copy(alpha = 0.1f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${pool.windowType.labelTh} • รีเซ็ตใน ${VoiceAdvisorResponder.formatResetRemaining(pool.resetEpochMillis)} • แตะเพื่อปรับ % Pool",
                color = CatnipColors.TextSecondary,
                fontSize = 10.sp
            )
        }
        if (pool.notesTh.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(pool.notesTh, color = CatnipColors.TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun QuotaBucketCard(
    bucket: QuotaBucket,
    pool: QuotaPool,
    onUseStep: () -> Unit,
    onRefundStep: () -> Unit,
    onEditPool: () -> Unit
) {
    val barColor = healthColor(bucket.health)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (pool.isSharedAcrossModels) 10.dp else 0.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(CatnipColors.BgCard)
            .border(1.dp, CatnipColors.BorderSubtle, RoundedCornerShape(15.dp))
            .clickable(enabled = !bucket.isLockedOnCurrentPlan) { onEditPool() }
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${bucket.subGroup} • ${bucket.modelName}",
                    color = CatnipColors.TextSecondary,
                    fontSize = 10.sp
                )
                Text(
                    text = bucket.titleTh,
                    color = CatnipColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (bucket.isLockedOnCurrentPlan) {
                Text("🔒 ล็อกตามแพ็ก", color = CatnipColors.LockedSlate, fontSize = 11.sp)
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (bucket.unitTh.contains("%")) {
                            "${pool.remainingPercent}% Pool"
                        } else {
                            "~${bucket.remaining.toInt()} ${bucket.unitTh}"
                        },
                        color = barColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (pool.isSharedAcrossModels) {
                        Text(
                            text = "กิน ${bucket.costPerAction.toInt()} ${pool.unitNameTh}/ครั้ง",
                            color = CatnipColors.TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        if (!bucket.isLockedOnCurrentPlan) {
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bucket.notesTh,
                    color = CatnipColors.TextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SmallStepButton(label = "+คืน", onClick = onRefundStep, color = CatnipColors.TextSecondary)
                    SmallStepButton(label = "-ใช้ ${bucket.quickStep.toInt()}", onClick = onUseStep, color = CatnipColors.CatnipMint)
                }
            }
        }
    }
}

@Composable
private fun SmallStepButton(label: String, onClick: () -> Unit, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(CatnipColors.BgCardElevated)
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) CatnipColors.CatnipMint else CatnipColors.BgCard)
            .border(
                1.dp,
                if (selected) CatnipColors.CatnipMint else CatnipColors.BorderSubtle,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF042219) else CatnipColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
