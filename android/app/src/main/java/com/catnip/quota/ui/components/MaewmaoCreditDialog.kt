package com.catnip.quota.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.catnip.quota.R
import com.catnip.quota.ui.theme.CatnipColors

const val MAEWMAO_FACEBOOK_URL = "https://www.facebook.com/maewmaolao"

/**
 * Golden amber pill matching the user's other apps (Maewmao Photo Enhancer / OmniOBD HUD).
 */
@Composable
fun MaewmaoCreditPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x26F59E0B))
            .border(1.dp, Color(0x8CF59E0B), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "🐱 เครดิต",
            color = Color(0xFFFCD34D),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Exact creator credit modal matching Maewmao Photo Enhancer & OmniOBD HUD.
 */
@Composable
fun MaewmaoCreditDialog(
    onDismiss: () -> Unit,
    onOpenPage: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(CatnipColors.BgCard)
                .border(1.5.dp, Color(0x8CF59E0B), RoundedCornerShape(20.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "🐱 เครดิตผู้สร้าง",
                color = CatnipColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Image(
                painter = painterResource(id = R.drawable.maewmao_credit),
                contentDescription = "8-bit tipsy orange cat holding catnip bottle",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(2.dp, CatnipColors.BorderSubtle, RoundedCornerShape(14.dp))
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = buildAnnotatedString {
                    append("ไม่ต้องการคำขอบคุณใดๆ ขอแค่ติดตามเพจ\n")
                    withStyle(
                        SpanStyle(
                            color = Color(0xFFFBBF24),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                    ) {
                        append("“แมวเมาเล่าเรื่อง”")
                    }
                    append("\nก็เป็นพระคุณยิ่งแล้วครับ")
                },
                color = CatnipColors.TextPrimary,
                fontSize = 14.sp,
                lineHeight = 23.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { onOpenPage(MAEWMAO_FACEBOOK_URL) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4F8CFF),
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "👉 ติดตามเพจ แมวเมาเล่าเรื่อง",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("ปิด", color = CatnipColors.TextSecondary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
