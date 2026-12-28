package com.catnip.quota.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class GcpQuotaEntry(
    val service: String,
    val metric: String,
    val location: String,
    val peakRpm: Double,
    val limit: Double?,
    val pctUsed: Double?
)

data class GcpMonitoringResult(
    val ok: Boolean,
    val projectId: String,
    val quotas: List<GcpQuotaEntry> = emptyList(),
    val tokenSummary: String = "",
    val error: String = ""
)

data class PcLanPoolSnapshot(
    val poolId: String,
    val sourceKind: String,
    val hasVerifiedData: Boolean,
    val primaryPct: Double,
    val secondaryPct: Double?,
    val resetAt: Long,
    val secondaryResetAt: Long,
    val gcpDetailLine: String
)

data class PcLanSyncResult(
    val ok: Boolean,
    val version: String = "",
    val pools: List<PcLanPoolSnapshot> = emptyList(),
    val error: String = ""
)

/**
 * v2.0.0 Native Android client for Google Cloud Monitoring API v3
 * (Vertex AI `aiplatform.googleapis.com` & Gemini API `generativelanguage.googleapis.com`).
 */
object GcpMonitoringClient {
    private const val BASE_URL = "https://monitoring.googleapis.com/v3"

    private fun isoUtc(ms: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(ms))
    }

    private fun httpGetJson(urlStr: String, bearerToken: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $bearerToken")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: ${body.take(120)}")
            }
            JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun pointValue(pt: JSONObject?): Double? {
        val v = pt?.optJSONObject("value") ?: return null
        return when {
            v.has("doubleValue") -> v.optDouble("doubleValue")
            v.has("int64Value") -> v.optString("int64Value").toDoubleOrNull()
            else -> null
        }
    }

    private fun querySeries(
        projectId: String,
        token: String,
        filter: String,
        minutes: Int,
        alignPeriod: String,
        aligner: String
    ): List<JSONObject> {
        val now = System.currentTimeMillis()
        val start = now - minutes * 60_000L
        val q = buildString {
            append("filter=").append(URLEncoder.encode(filter, "UTF-8"))
            append("&interval.startTime=").append(URLEncoder.encode(isoUtc(start), "UTF-8"))
            append("&interval.endTime=").append(URLEncoder.encode(isoUtc(now), "UTF-8"))
            append("&aggregation.alignmentPeriod=").append(alignPeriod)
            append("&aggregation.perSeriesAligner=").append(aligner)
            append("&pageSize=200")
        }
        val url = "$BASE_URL/projects/${URLEncoder.encode(projectId, "UTF-8")}/timeSeries?$q"
        val json = httpGetJson(url, token)
        val arr = json.optJSONArray("timeSeries") ?: return emptyList()
        return List(arr.length()) { arr.getJSONObject(it) }
    }

    suspend fun fetchLive(
        projectId: String,
        accessToken: String,
        windowMinutes: Int = 60
    ): GcpMonitoringResult = withContext(Dispatchers.IO) {
        val proj = projectId.trim()
        val tok = accessToken.trim()
        if (proj.isEmpty() || tok.isEmpty()) {
            return@withContext GcpMonitoringResult(
                ok = false,
                projectId = proj,
                error = "กรุณาใส่ GCP Project ID และ OAuth2 Access Token"
            )
        }
        val entries = mutableListOf<GcpQuotaEntry>()
        val errors = mutableListOf<String>()
        val services = listOf(
            "Vertex AI" to "aiplatform.googleapis.com",
            "Gemini API" to "generativelanguage.googleapis.com"
        )
        for ((label, svc) in services) {
            try {
                val usageFilter =
                    "metric.type=\"serviceruntime.googleapis.com/quota/rate/net_usage\" AND resource.type=\"consumer_quota\" AND resource.labels.service=\"$svc\""
                val limitFilter =
                    "metric.type=\"serviceruntime.googleapis.com/quota/limit\" AND resource.type=\"consumer_quota\" AND resource.labels.service=\"$svc\""
                val usageSeries = querySeries(proj, tok, usageFilter, windowMinutes, "60s", "ALIGN_SUM")
                val limitSeries = querySeries(proj, tok, limitFilter, maxOf(windowMinutes, 1440), "3600s", "ALIGN_MAX")

                val limitMap = mutableMapOf<String, Double>()
                for (ts in limitSeries) {
                    val m = ts.optJSONObject("metric")?.optJSONObject("labels")?.optString("quota_metric").orEmpty()
                    val loc = ts.optJSONObject("resource")?.optJSONObject("labels")?.optString("location", "global") ?: "global"
                    val key = "$m|$loc"
                    val valNum = pointValue(ts.optJSONArray("points")?.optJSONObject(0))
                    if (valNum != null && valNum > 0.0) {
                        val existing = limitMap[key]
                        if (existing == null || valNum < existing) limitMap[key] = valNum
                    }
                }
                for (ts in usageSeries) {
                    val qm = ts.optJSONObject("metric")?.optJSONObject("labels")?.optString("quota_metric", "unknown") ?: "unknown"
                    val loc = ts.optJSONObject("resource")?.optJSONObject("labels")?.optString("location", "global") ?: "global"
                    val pts = ts.optJSONArray("points") ?: JSONArray()
                    var peak = 0.0
                    for (i in 0 until pts.length()) {
                        val pv = pointValue(pts.optJSONObject(i)) ?: 0.0
                        if (pv > peak) peak = pv
                    }
                    val lim = limitMap["$qm|$loc"]
                    val pctUsed = if (lim != null && lim > 0.0) (peak / lim) * 100.0 else null
                    entries.add(
                        GcpQuotaEntry(
                            service = svc,
                            metric = qm.removePrefix("$svc/"),
                            location = loc,
                            peakRpm = peak,
                            limit = lim,
                            pctUsed = pctUsed
                        )
                    )
                }
            } catch (e: Exception) {
                errors.add("$label: ${e.message}")
            }
        }
        val sorted = entries.sortedWith(compareByDescending<GcpQuotaEntry> { it.pctUsed ?: -1.0 }.thenByDescending { it.peakRpm })
        if (sorted.isEmpty() && errors.isNotEmpty()) {
            GcpMonitoringResult(ok = false, projectId = proj, error = errors.joinToString("; "))
        } else {
            GcpMonitoringResult(ok = true, projectId = proj, quotas = sorted, error = errors.joinToString("; "))
        }
    }
}

/**
 * v2.0.0 PC → Android LAN Sync Client: pulls real `agy usage --json` + GCP Monitoring snapshots
 * served by Catnip Quota Jar on Windows (port 47822), solving Android's lack of a local `agy` binary!
 */
object PcLanSyncClient {
    suspend fun fetchSnapshot(rawUrl: String, bearerToken: String = ""): PcLanSyncResult = withContext(Dispatchers.IO) {
        val base = rawUrl.trim()
        if (base.isEmpty()) {
            return@withContext PcLanSyncResult(ok = false, error = "กรุณาใส่ URL ของ PC เช่น http://192.168.1.10:47822/quota.json")
        }
        val target = if (base.endsWith("/quota.json") || base.contains("?")) base else base.trimEnd('/') + "/quota.json"
        val conn = (URL(target).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            if (bearerToken.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${bearerToken.trim()}")
            }
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return@withContext PcLanSyncResult(ok = false, error = "เชื่อมต่อ PC ไม่ได้ (HTTP $code)")
            }
            val root = JSONObject(body)
            val arr = root.optJSONArray("pools") ?: JSONArray()
            val list = mutableListOf<PcLanPoolSnapshot>()
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val meta = p.optJSONObject("gcpMeta")
                val gcpLine = if (meta != null) {
                    "☁️ ${meta.optString("metric")} (${meta.optString("location")}) Peak ${meta.optDouble("peakRpm", 0.0).toInt()}"
                } else ""
                list.add(
                    PcLanPoolSnapshot(
                        poolId = p.optString("poolId"),
                        sourceKind = p.optString("sourceKind", "UI_ONLY"),
                        hasVerifiedData = p.optBoolean("hasVerifiedData", false),
                        primaryPct = p.optDouble("primaryPct", 0.0),
                        secondaryPct = if (p.isNull("secondaryPct")) null else p.optDouble("secondaryPct"),
                        resetAt = p.optLong("resetAt", 0L),
                        secondaryResetAt = p.optLong("secondaryResetAt", 0L),
                        gcpDetailLine = gcpLine
                    )
                )
            }
            PcLanSyncResult(ok = true, version = root.optString("version"), pools = list)
        } catch (e: Exception) {
            PcLanSyncResult(ok = false, error = "เชื่อมต่อ PC ล้มเหลว: ${e.message}")
        } finally {
            conn.disconnect()
        }
    }
}
