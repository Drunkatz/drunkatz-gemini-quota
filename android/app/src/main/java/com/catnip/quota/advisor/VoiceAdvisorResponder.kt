package com.catnip.quota.advisor

import com.catnip.quota.data.PlanPresets
import com.catnip.quota.model.QuotaDashboardState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.math.floor

object VoiceAdvisorResponder {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun answerQuestion(
        question: String,
        state: QuotaDashboardState
    ): String {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) {
            return "เหมียวไม่ได้ยินเลย ลองกดไมค์แล้วถามใหม่นะ เช่น 'มี Pool ไหนยังไม่ได้ใช้บ้าง?' หรือ 'ทำคลิป 10 วิได้อีกกี่คลิป?'"
        }

        val apiKey = state.account.geminiApiKey.trim()
        if (apiKey.isNotBlank()) {
            val remote = tryCallGeminiApi(apiKey, trimmed, state)
            if (!remote.isNullOrBlank()) return remote
        }

        return answerLocally(trimmed, state)
    }

    fun answerLocally(question: String, state: QuotaDashboardState): String {
        val q = question.lowercase()
        val report = ContentAdvisorEngine.analyze(state)

        return when {
            containsAny(q, "ยังไม่ได้ใช้", "ยังไม่ใช้", "unused", "คุ้ม", "กระจาย", "แพ็กเกจ", "optimize", "pool") -> {
                val unusedLines = if (report.unusedQuotas.isEmpty()) {
                    "• ตอนนี้คุณแตะใช้งานครบทุก Pool แยกแล้ว เก่งมากเหมียว!"
                } else {
                    report.unusedQuotas.joinToString("\n") {
                        "• 🟢 [${it.categoryShort}] ${it.titleTh}: เหลือเต็ม ${it.remainingLabel} (รีเซ็ตใน ${it.resetHint}) — ${it.tipTh}"
                    }
                }
                val tips = report.allocationTips.take(3).joinToString("\n") { "💡 ${it.titleTh}: ${it.detailTh}" }
                "เช็ก Pool แยกที่ยังไม่เคยแตะ & แผนกระจายแพ็ก ${state.account.planTier.badgeShort}! 🌿\n" +
                    "(หมายเหตุ: โมเดลใน Pool เดียวกัน เช่น AGY Neon/Carbon/Helium แชร์โควต้าร่วมกัน จึงไม่นับ Carbon เป็น 100% แยกนะเหมียว!)\n\n" +
                    "📌 Pool อิสระที่ยังเหลือ 100%:\n$unusedLines\n\n" +
                    "🎯 วิธีกระจายให้คุ้มที่สุด:\n$tips"
            }

            containsAny(q, "a4", "สรุปงาน", "เอกสาร", "token", "โทเค็น", "โทเคน", "หน้า") -> {
                "เหมียวคำนวณแบบไม่นับซ้ำ Pool ให้แล้ว! 📄🧮\n" +
                    "• สรุป/วิเคราะห์เอกสารได้อีก ~${ContentAdvisorEngine.formatCompactInt(report.estimatedA4PagesRemaining)} หน้า A4\n" +
                    "• ปริมาณ Token จริงรวมทุก Pool: ~${ContentAdvisorEngine.formatTokens(report.estimatedTokensRemaining)} tokens\n" +
                    "💡 ทริค: เอกสารยาวๆ โยนเข้า NotebookLM หรือ AI Studio API (Pool แยก) ก่อน จะไม่เปลือง Pool 5 ชม. ของแชต Gemini!"
            }

            containsAny(q, "android studio", "แอนดรอยด์สตูดิโอ", "ai studio", "api") -> {
                val pAs = state.poolById(PlanPresets.POOL_ANDROID_STUDIO)
                val pAi = state.poolById(PlanPresets.POOL_AI_STUDIO)
                "สถานะ Android Studio & Developer API (Pool แยกอิสระจาก AGY!) 🤖\n" +
                    "• Android Studio API: รายวันเหลือ ${pAs?.primaryRemainingUnits?.toInt() ?: 0}/${pAs?.limitUnits?.toInt() ?: 0} (${pAs?.primaryRemainingPercent ?: 0}%) • รายเดือนเหลือ ${pAs?.secondaryRemainingPercent ?: 100}%\n" +
                    "• Google AI Studio API: รายวันเหลือ ${pAi?.primaryRemainingUnits?.toInt() ?: 0}/${pAi?.limitUnits?.toInt() ?: 0} (${pAi?.primaryRemainingPercent ?: 0}%) • รายเดือนเหลือ ${pAi?.secondaryRemainingPercent ?: 100}%\n" +
                    "💡 แนะนำ: กระจายงาน Refactor/Compose UI มาทำใน Android Studio API จะช่วยเซฟ Pool รวม Antigravity ได้เยอะมาก!"
            }

            containsAny(q, "วีดิโอ", "วิดีโอ", "คลิป", "veo", "flow", "10 วิ", "tiktok", "reels", "shorts", "video") -> {
                val pFlow = state.poolById(PlanPresets.POOL_FLOW_CREDITS)
                val flowCr = pFlow?.remainingUnits?.toInt() ?: 0
                val flowDual = if (pFlow != null && pFlow.hasSecondaryWindow) {
                    " (${pFlow.windowType.shortLabelTh} ${pFlow.primaryRemainingPercent}% • ${pFlow.secondaryLabelTh} ${pFlow.secondaryRemainingPercent}%)"
                } else ""
                val altTip = if (report.totalVideo10sClips <= 2) {
                    "\n😵 เอื้อๆๆๆ โควต้าวิดีโอตึงแล้ว! แนะนำสลับไปใช้ Kling 2.1, Runway Gen-4 หรือ Hailuo แทนเลย"
                } else {
                    "\n💡 ทริคเหมียว: เทสต์มุมกล้องใน Flow 360p (10 cr = สูงสุด ${report.flow10s360pClips} คลิป) ค่อยเจน 720p ตัวจริง จะคุ้มกว่าเผา Pool Gemini App (80 CU/คลิป)!"
                }
                "เหมียวเช็กโถวิดีโอ 10 วิ (แบบแชร์ Pool จริง) ให้แล้ว! 🎬\n" +
                    "• กระเป๋าเครดิต Flow เหลือ $flowCr เครดิต$flowDual → เลือกทำ 10 วิ 720p ได้ ${report.flow10s720pClips} คลิป หรือ 360p ได้ ${report.flow10s360pClips} คลิป หรือ Veo Lite ได้ ${report.flowVeoLiteClips} คลิป\n" +
                    "• รวมกับส่วนแบ่งจาก Gemini Pool → ทำคลิป 10 วิ 720p ได้ประมาณ ~${report.totalVideo10sClips} คลิปโดยไม่เบียดแชตหลัก!$altTip"
            }

            containsAny(q, "antigravity", "แอนตี้กราวิตี้", "agy", "claude", "คลาด", "คลอด", "โค้ด", "code", "neon", "helium", "carbon", "opus", "sonnet") -> {
                val pG = state.poolById(PlanPresets.POOL_AGY_GEMINI)
                val pC = state.poolById(PlanPresets.POOL_AGY_CLAUDE)
                val gReset = pG?.let { formatResetRemaining(it.resetEpochMillis) } ?: "-"
                val gSecReset = pG?.takeIf { it.hasSecondaryWindow }?.let { formatResetRemaining(it.secondaryResetEpochMillis) } ?: "-"
                val gLine = if (pG != null && pG.hasSecondaryWindow) {
                    "${pG.windowType.shortLabelTh} เหลือ ${pG.primaryRemainingPercent}% (รีเซ็ต $gReset) • ${pG.secondaryLabelTh} เหลือ ${pG.secondaryRemainingPercent}% (รีเซ็ต $gSecReset)"
                } else {
                    "เหลือ ${report.agyGooglePoolPercent}% (รีเซ็ตใน $gReset)"
                }
                val cText = if (pC == null || pC.isLockedOnCurrentPlan) {
                    "🔒 ล็อกตามแพ็ก ${state.account.planTier.badgeShort}"
                } else if (pC.hasSecondaryWindow) {
                    "${pC.windowType.shortLabelTh} ${pC.primaryRemainingPercent}% • ${pC.secondaryLabelTh} ${pC.secondaryRemainingPercent}% (Opus เผา ~2.5x, Sonnet 1x)"
                } else {
                    "เหลือ ${pC.remainingPercent}% (Opus เผา ~2.5x, Sonnet 1x)"
                }
                val advice = if (report.agyGooglePoolPercent < 25) {
                    "\n🚨 Pool AGY Google เหลือน้อยแล้ว! โยกไป Android Studio API (${report.androidStudioCallsRemaining} คำสั่งแยก Pool) หรือ Claude.ai / DeepSeek ชั่วคราวก่อน"
                } else {
                    "\n🌿 จำไว้นะเหมียว: Neon, Carbon, Helium และ Hydrogen แชร์ Pool เดียวกัน! สั่งงานย่อยด้วย Helium (เผาช้ากว่า Neon 4 เท่า / Carbon 9 เท่า) จะยืดอายุ Pool ได้ยาวสุด!"
                }
                "สถานะ Antigravity (Shared Pool 2 ชั้น) ของ ${state.account.email} 🚀\n" +
                    "• Pool รวม Google Models (Neon/Carbon/Helium/Hydrogen): $gLine\n" +
                    "• Pool รวม Claude Models (Opus 5.5 / Sonnet 5.5): $cText$advice"
            }

            containsAny(q, "ภาพ", "รูป", "image", "nano banana", "imagen", "whisk", "ปก", "thumbnail") -> {
                val whisk = state.poolById(PlanPresets.POOL_WHISK)?.remainingUnits?.toInt() ?: 0
                "โควต้าเจนภาพตอนนี้ 🖼️\n" +
                    "• Whisk (Pool แยกอิสระ): เหลือ $whisk ภาพ (ใช้ตรงนี้ก่อน จะไม่กิน Pool Gemini!)\n" +
                    "• Gemini Pool (${report.geminiPoolPercent}%): แบ่งเจนภาพได้อีก ~${(report.totalImagesRemaining - whisk).coerceAtLeast(0)} ภาพแบบไม่เบียดแชตหลัก\n" +
                    "• รวมแนะนำตอนนี้ ~${report.totalImagesRemaining} ภาพ!"
            }

            containsAny(q, "notebook", "โน้ตบุ๊ก", "พอดแคสต์", "podcast", "audio") -> {
                val pNb = state.poolById(PlanPresets.POOL_NOTEBOOK_LM)
                val maxAudio = floor((pNb?.remainingUnits ?: 0.0) / 25.0).toInt()
                val maxVideo = floor((pNb?.remainingUnits ?: 0.0) / 45.0).toInt()
                "Pool รวม NotebookLM เหลือ ${pNb?.remainingPercent ?: 0}% 📓\n" +
                    "• แชร์ compute ก้อนเดียวกันทั้ง Audio, Video และ Chat!\n" +
                    "• เลือกทำ Audio Overview ได้สูงสุด $maxAudio ตอน หรือ Video Overview สูงสุด $maxVideo คลิป (หรือแบ่งผสมกับแชตสรุปเอกสาร)\n" +
                    "💡 ถ้า Pool เต็มแล้วรีบใช้พอดแคสต์ แนะนำ ElevenLabs GenFM หรือ Perplexity ชั่วคราวได้นะเหมียว!"
            }

            containsAny(q, "ค่ายอื่น", "ai ตัวอื่น", "ย้าย", "switch", "alternative", "แนะนำเครื่องมือ", "chatgpt", "midjourney", "kling") -> {
                val altLines = report.alternatives.joinToString("\n\n") { alt ->
                    "🔸 ${alt.areaTh}\nเหตุผล: ${alt.reasonTh}\nทางเลือกแนะนำ: ${alt.alternatives.joinToString(", ")}"
                }
                "เหมียววิเคราะห์เรื่องสลับไป AI ค่ายอื่นให้แล้ว! 🐾\n\n$altLines"
            }

            containsAny(q, "รีเซ็ต", "reset", "เมื่อไหร่", "อีกกี่ชั่วโมง", "รอ") -> {
                val next = state.nextResetMillis
                val countdown = if (next != null) formatResetRemaining(next) else "ไม่มีรายการที่ถูกใช้"
                "โควต้า Pool ที่ใกล้ที่สุดจะรีเซ็ตในอีก $countdown เหมียว! ⏰\n" +
                    "• Gemini App / NotebookLM / Antigravity: แชร์ Pool รีเซ็ตแบบ Rolling 5 ชม. ภายใต้เพดานรายสัปดาห์\n" +
                    "• Android Studio API / AI Studio / Whisk / Jules: Pool แยกรีเซ็ตรายวัน\n" +
                    "• Google Flow: Free รายวัน / แพ็กเกจเสียเงินรีเซ็ตเครดิตรายเดือน"
            }

            else -> {
                val capLines = report.capacities.joinToString("\n") { "• ${it.icon} ${it.titleTh}: ${it.countSummary}" }
                val unusedBanner = if (report.unusedQuotas.isNotEmpty()) {
                    "\n\n🟢 Pool แยกที่ยังไม่เคยแตะ (${report.unusedQuotas.size}): ${report.unusedQuotas.take(3).joinToString(", ") { it.titleTh }}"
                } else ""
                val switchLine = if (report.shouldSwitchOutsideGoogle) {
                    "\n\n🚨 คำเตือนเหมียว: มี Pool หลักใกล้หมดแล้ว แนะนำย้ายบางงานไป AI ค่ายอื่นเสริมด้วย!"
                } else {
                    "\n\n🌿 เฉลี่ยทุก Pool ยังเหลือ ${state.overallRemainingPercent}% กระจายใช้ข้าม Pool แยกให้คุ้มแพ็ก ${state.account.planTier.badgeShort} ได้เลย!"
                }
                "${report.catMoodTitleTh}\n\n$capLines$unusedBanner$switchLine"
            }
        }
    }

    fun formatResetRemaining(resetEpochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = resetEpochMillis - nowMillis
        if (diff <= 0L) return "พร้อมรีเซ็ตแล้ว"
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff) % 24
        val mins = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
        return when {
            days > 0 -> "${days} วัน ${hours} ชม."
            hours > 0 -> "${hours} ชม. ${mins} นาที"
            else -> "${mins.coerceAtLeast(1)} นาที"
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it, ignoreCase = true) }

    private suspend fun tryCallGeminiApi(
        apiKey: String,
        question: String,
        state: QuotaDashboardState
    ): String? = withContext(Dispatchers.IO) {
        try {
            val report = ContentAdvisorEngine.analyze(state)
            val contextSummary = buildString {
                appendLine("Account: ${state.account.email}, Plan: ${state.account.planTier.titleTh}")
                appendLine("Overall pool avg remaining: ${state.overallRemainingPercent}%")
                appendLine("Pools (true shared pools, no double counting):")
                state.pools.forEach { p ->
                    val status = if (p.isLockedOnCurrentPlan) "LOCKED" else "${p.remainingUnits.toInt()}/${p.limitUnits.toInt()} ${p.unitNameTh} (${p.remainingPercent}%)"
                    appendLine("- ${p.titleTh}: $status")
                }
                appendLine("Balanced non-overlapping capacities: 10s videos=${report.totalVideo10sClips}, images=${report.totalImagesRemaining}, A4 pages=~${report.estimatedA4PagesRemaining}, tokens=~${ContentAdvisorEngine.formatTokens(report.estimatedTokensRemaining)}")
            }

            val prompt = """
                คุณคือ "แมวเมาแคทนิปถือโถโควต้า" ผู้ช่วยสายครีเอเตอร์และนักพัฒนาในแอป Catnip Quota
                ตอบเป็นภาษาไทยแบบฮาๆ น่ารัก กวนนิดๆ กระชับ ใช้งานได้จริง โดยอ้างอิงระบบ Shared Pool จริงด้านล่างนี้ (ห้ามนับซ้ำโมเดลใน Pool เดียวกัน!):

                === LIVE SHARED POOL QUOTAS ===
                $contextSummary
                ===============================

                คำถามผู้ใช้: $question
            """.trimIndent()

            val body = buildJsonObject {
                put(
                    "contents",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put(
                                    "parts",
                                    buildJsonArray {
                                        add(buildJsonObject { put("text", JsonPrimitive(prompt)) })
                                    }
                                )
                            }
                        )
                    }
                )
            }

            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 12000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@withContext null
            }

            val responseText = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val root = json.parseToJsonElement(responseText).jsonObject
            val candidates = root["candidates"] as? JsonArray ?: return@withContext null
            val first = candidates.firstOrNull()?.jsonObject ?: return@withContext null
            val content = first["content"] as? JsonObject ?: return@withContext null
            val parts = content["parts"]?.jsonArray ?: return@withContext null
            parts.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.content
        } catch (_: Exception) {
            null
        }
    }
}
