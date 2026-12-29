package com.catnip.quota.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class OtaUpdateState(
    val currentVersion: String = "2.2.1",
    val currentVersionCode: Long = 20L,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val hasUpdate: Boolean = false,
    val latestVersion: String = "",
    val latestVersionCode: Long = 0L,
    val releaseNotesTh: String = "",
    val apkUrl: String = "",
    val expectedSha256: String = "",
    val releaseUrl: String = GitHubOtaUpdater.RELEASES_PAGE_URL,
    val statusMessage: String = "",
    val downloadedApkPath: String? = null
)

object GitHubOtaUpdater {
    const val REPO_OWNER = "Drunkatz"
    const val REPO_NAME = "drunkatz-gemini-quota"
    const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    private const val MANIFEST_URL =
        "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/main/releases/ota-manifest.json"
    private const val LATEST_API_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    fun getInstalledVersion(context: Context): Pair<String, Long> {
        return try {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            val name = pi.versionName ?: "2.2.1"
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pi.versionCode.toLong()
            }
            name to code
        } catch (_: Exception) {
            "2.2.1" to 20L
        }
    }

    fun compareSemver(a: String, b: String): Int {
        val pa = a.trim().removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.trim().removePrefix("v").removePrefix("V").split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size, 3)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun openFollowingRedirects(urlStr: String, timeoutMs: Int = 15000): HttpURLConnection {
        var current = urlStr
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "CatnipQuotaJar-Android-OTA/1.9")
                setRequestProperty("Accept", "application/json, */*")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect without Location header")
                current = URL(URL(current), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun fetchString(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = openFollowingRedirects(urlStr, 10000)
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun checkForUpdate(context: Context): OtaUpdateState = withContext(Dispatchers.IO) {
        val (curVer, curCode) = getInstalledVersion(context)
        val base = OtaUpdateState(currentVersion = curVer, currentVersionCode = curCode)

        // 1. Primary: CDN-backed ota-manifest.json on GitHub raw (zero API rate limits!)
        val manifestRaw = fetchString("$MANIFEST_URL?t=${System.currentTimeMillis()}")
        if (!manifestRaw.isNullOrBlank()) {
            try {
                val root = JSONObject(manifestRaw)
                val androidObj = root.optJSONObject("android")
                val latestVer = (androidObj?.optString("version").orEmpty().ifBlank { root.optString("version") }).trim()
                val latestCode = androidObj?.optLong("versionCode", 0L)?.takeIf { it > 0L }
                    ?: root.optLong("versionCode", 0L)
                val apkUrl = androidObj?.optString("apkUrl").orEmpty().ifBlank {
                    "https://github.com/$REPO_OWNER/$REPO_NAME/raw/main/releases/Catnip-Quota-Jar-v${latestVer.removePrefix("v")}.apk"
                }
                val sha256 = androidObj?.optString("sha256").orEmpty().trim()
                val notes = root.optString("releaseNotesTh").ifBlank { root.optString("releaseNotes") }
                val relUrl = root.optString("releaseUrl").ifBlank { "$RELEASES_PAGE_URL/tag/v${latestVer.removePrefix("v")}" }

                if (latestVer.isNotBlank()) {
                    val hasNew = compareSemver(latestVer, curVer) > 0 || (latestCode > curCode && compareSemver(latestVer, curVer) >= 0)
                    return@withContext base.copy(
                        hasUpdate = hasNew,
                        latestVersion = latestVer.removePrefix("v"),
                        latestVersionCode = latestCode,
                        releaseNotesTh = notes,
                        apkUrl = apkUrl,
                        expectedSha256 = sha256,
                        releaseUrl = relUrl,
                        statusMessage = if (hasNew) {
                            "🚀 พบเวอร์ชันใหม่ v${latestVer.removePrefix("v")} พร้อมอัปเดตผ่าน GitHub OTA!"
                        } else {
                            "✅ คุณใช้เวอร์ชันล่าสุดแล้ว (v$curVer)"
                        }
                    )
                }
            } catch (_: Exception) {}
        }

        // 2. Fallback: GitHub Releases API (/releases/latest)
        val apiRaw = fetchString(LATEST_API_URL)
        if (!apiRaw.isNullOrBlank()) {
            try {
                val rel = JSONObject(apiRaw)
                val tag = rel.optString("tag_name").trim()
                val ver = tag.removePrefix("v").removePrefix("V")
                if (ver.isNotBlank()) {
                    val hasNew = compareSemver(ver, curVer) > 0
                    val apkUrl = "https://github.com/$REPO_OWNER/$REPO_NAME/raw/main/releases/Catnip-Quota-Jar-v$ver.apk"
                    val notes = rel.optString("body").take(360)
                    val htmlUrl = rel.optString("html_url").ifBlank { RELEASES_PAGE_URL }
                    return@withContext base.copy(
                        hasUpdate = hasNew,
                        latestVersion = ver,
                        releaseNotesTh = notes,
                        apkUrl = apkUrl,
                        releaseUrl = htmlUrl,
                        statusMessage = if (hasNew) {
                            "🚀 พบเวอร์ชันใหม่ v$ver พร้อมอัปเดตผ่าน GitHub!"
                        } else {
                            "✅ คุณใช้เวอร์ชันล่าสุดแล้ว (v$curVer)"
                        }
                    )
                }
            } catch (_: Exception) {}
        }

        base.copy(statusMessage = "⚠️ เช็กอัปเดตจาก GitHub ไม่สำเร็จ (ตรวจสอบอินเทอร์เน็ตแล้วลองใหม่)")
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        expectedSha256: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val otaDir = File(context.cacheDir, "ota").apply { mkdirs() }
            val tmpFile = File(otaDir, "catnip-update.apk.part")
            val finalFile = File(otaDir, "catnip-update.apk")
            if (tmpFile.exists()) tmpFile.delete()

            conn = openFollowingRedirects(apkUrl, 25000)
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("HTTP $code ขณะดาวน์โหลด APK"))
            }

            val totalBytes = conn.contentLengthLong
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            val buf = ByteArray(16 * 1024)

            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { out ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        downloaded += n
                        if (totalBytes > 0) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    out.flush()
                }
            }

            if (downloaded < 200_000L) {
                tmpFile.delete()
                return@withContext Result.failure(IllegalStateException("ไฟล์ APK ไม่สมบูรณ์ (${downloaded} bytes)"))
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (expectedSha256.isNotBlank() && !actualSha.equals(expectedSha256, ignoreCase = true)) {
                tmpFile.delete()
                return@withContext Result.failure(IllegalStateException("ตรวจ SHA-256 ไม่ผ่าน กรุณาลองดาวน์โหลดใหม่"))
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tmpFile.renameTo(finalFile)) {
                tmpFile.copyTo(finalFile, overwrite = true)
                tmpFile.delete()
            }
            onProgress(1f)
            Result.success(finalFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    enum class InstallLaunchResult {
        LAUNCHED,
        NEED_UNKNOWN_SOURCES_PERMISSION,
        FAILED
    }

    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FAILED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            return try {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(permIntent)
                InstallLaunchResult.NEED_UNKNOWN_SOURCES_PERMISSION
            } catch (_: Exception) {
                InstallLaunchResult.FAILED
            }
        }
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        } catch (_: Exception) {
            InstallLaunchResult.FAILED
        }
    }
}
