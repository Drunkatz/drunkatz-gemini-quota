package com.catnip.quota.sync

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.catnip.quota.CatnipQuotaApp
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.CatnipQuotaTheme
import kotlinx.coroutines.delay
import org.json.JSONTokener

/**
 * Built-in persistent-cookie Live Google Quota Sync browser.
 * Users sign into their Google Account once; cookies persist across launches and the page DOM
 * is scanned automatically every 2.5s to sync real credits, percentages, and reset timers into
 * Catnip Quota Jar (App + Floating Cat + all 3 Home Screen Widgets) in real time!
 */
class LiveGoogleSyncActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_URL = "extra_start_url"

        fun createIntent(context: Context, startUrl: String = "https://one.google.com/ai/activity"): Intent {
            return Intent(context, LiveGoogleSyncActivity::class.java).apply {
                putExtra(EXTRA_URL, startUrl)
            }
        }
    }

    private var webViewRef: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as CatnipQuotaApp).repository
        val initialUrl = intent.getStringExtra(EXTRA_URL)
            ?.takeIf { it.startsWith("https://") }
            ?: "https://one.google.com/ai/activity"

        val quickTabs = listOf(
            "✨ Gemini Usage" to "https://gemini.google.com/usage",
            "🔑 AI Studio" to "https://aistudio.google.com/projects",
            "💎 AI Activity" to "https://one.google.com/ai/activity",
            "🎬 Flow" to "https://flow.google.com/",
            "🚀 AGY" to "https://antigravity.google/",
            "📓 NB-LM" to "https://notebooklm.google.com"
        )

        setContent {
            CatnipQuotaTheme {
                var currentUrl by remember { mutableStateOf(initialUrl) }
                var loadProgress by remember { mutableIntStateOf(0) }
                var statusBanner by remember {
                    mutableStateOf("🌐 ล็อกอิน Google ครั้งเดียว แล้วแตะแท็บด้านล่าง แมวเมาจะอ่านโควต้าจริงให้อัตโนมัติ!")
                }
                var syncedHit by remember { mutableStateOf(false) }

                fun scanCurrentPage(manual: Boolean) {
                    val wv = webViewRef ?: return
                    val activeUrl = wv.url ?: currentUrl
                    if (activeUrl.contains("notebooklm.google.com") || activeUrl.contains("notebook.google.com")) {
                        val rpcJs = """
                            (function(){
                              try {
                                if (window.__catnipNblmResult) {
                                  var r = window.__catnipNblmResult;
                                  window.__catnipNblmResult = null;
                                  return r;
                                }
                                var wiz = window.WIZ_global_data || {};
                                if (!wiz.SNlM0e || !wiz.FdrFJe || !wiz.cfb2h) return '';
                                if (!window.__catnipNblmFetching) {
                                  window.__catnipNblmFetching = true;
                                  var u = '/_/LabsTailwindUi/data/batchexecute?rpcids=EylDcb&source-path=%2F&bl=' + encodeURIComponent(wiz.cfb2h) + '&f.sid=' + encodeURIComponent(wiz.FdrFJe) + '&hl=th&rt=c';
                                  var b = new URLSearchParams({'f.req': JSON.stringify([[['EylDcb','[]',null,'generic']]]), 'at': wiz.SNlM0e});
                                  fetch(u, {method:'POST', headers:{'Content-Type':'application/x-www-form-urlencoded;charset=UTF-8'}, body:b.toString(), credentials:'include'})
                                    .then(function(res){return res.text();})
                                    .then(function(txt){
                                      window.__catnipNblmFetching = false;
                                      var line = txt.split('\n').find(function(l){return l.indexOf('"wrb.fr"')>=0 && l.indexOf('"EylDcb"')>=0;});
                                      if (!line) return;
                                      var outer = JSON.parse(line);
                                      var payload = JSON.parse(outer[0][2]);
                                      var wins = (payload[1] || []).map(function(w){
                                        return {type: w[4], remainingPercent: typeof w[7]==='number' ? w[7] : null, resetAtEpochSec: (w[5] && typeof w[5][0]==='number') ? w[5][0] : null};
                                      }).filter(function(w){return w.remainingPercent !== null;});
                                      if (wins.length) window.__catnipNblmResult = JSON.stringify({notebooklmWindows: wins});
                                    })
                                    .catch(function(){window.__catnipNblmFetching = false;});
                                }
                              } catch(e) {}
                              return '';
                            })()
                        """.trimIndent()
                        wv.evaluateJavascript(rpcJs) { rpcRaw ->
                            val rpcDecoded = try {
                                if (rpcRaw.isNullOrBlank() || rpcRaw == "null") ""
                                else JSONTokener(rpcRaw).nextValue()?.toString().orEmpty()
                            } catch (_: Exception) { "" }
                            if (rpcDecoded.contains("notebooklmWindows")) {
                                val res = repository.importUsageText(
                                    rawInput = rpcDecoded,
                                    sourceUrl = activeUrl,
                                    sourceLabelTh = "🟢 LIVE • NotebookLM RPC (EylDcb)"
                                )
                                if (res.startsWith("ซิงค์ Pool สำเร็จ")) {
                                    syncedHit = true
                                    statusBanner = "✅ $res"
                                    return@evaluateJavascript
                                }
                            }
                        }
                    }
                    wv.evaluateJavascript(
                        "(function(){try{return (document.body && document.body.innerText ? document.body.innerText : '').slice(0,16000);}catch(e){return '';}})()"
                    ) { rawJsResult ->
                        val decoded = try {
                            if (rawJsResult.isNullOrBlank() || rawJsResult == "null") ""
                            else JSONTokener(rawJsResult).nextValue()?.toString().orEmpty()
                        } catch (_: Exception) {
                            ""
                        }
                        if (decoded.length > 20) {
                            val res = repository.importUsageText(
                                rawInput = decoded,
                                sourceUrl = activeUrl,
                                sourceLabelTh = "🟢 LIVE • Google Session"
                            )
                            if (res.startsWith("ซิงค์ Pool สำเร็จ")) {
                                syncedHit = true
                                statusBanner = "✅ $res"
                            } else if (manual) {
                                statusBanner = "🔍 ยังไม่เจอตัวเลขโควต้าบนหน้านี้ ลองสลับแท็บหรือเลื่อนไปหน้าแสดงเครดิต"
                            }
                        } else if (manual) {
                            statusBanner = "⏳ หน้าเว็บยังโหลดไม่เสร็จ รอสักครู่แล้วกดอีกครั้ง"
                        }
                    }
                }

                // Auto-scan DOM every 2.5s while user views/signs in to Google dashboards
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(2500L)
                        scanCurrentPage(manual = false)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CatnipColors.BgDeep)
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CatnipColors.BgCard)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🐱 Catnip Live Google Sync",
                                color = CatnipColors.CatnipMint,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = currentUrl.removePrefix("https://"),
                                color = CatnipColors.TextSecondary,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { scanCurrentPage(manual = true) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CatnipColors.CatnipMint,
                                contentColor = Color(0xFF042219)
                            )
                        ) {
                            Text("📥 ดึงค่าหน้านี้", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(CatnipColors.BgCardElevated)
                                .clickable { finish() }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text("ปิด", color = CatnipColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Live sync feedback bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (syncedHit) Color(0xFF064E3B) else Color(0xFF172542))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = statusBanner,
                            color = if (syncedHit) CatnipColors.CatnipMint else Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Quick dashboard switcher chips
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CatnipColors.BgCard)
                            .padding(vertical = 6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(quickTabs) { (label, url) ->
                            val active = currentUrl.startsWith(url.substringBefore("/docs"))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) CatnipColors.CatnipMint else CatnipColors.BgCardElevated)
                                    .clickable {
                                        currentUrl = url
                                        webViewRef?.loadUrl(url)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color(0xFF042219) else CatnipColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (loadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = CatnipColors.CatnipMint,
                            trackColor = CatnipColors.BgCardElevated
                        )
                    }

                    // Persistent-cookie WebView with clean Chrome Mobile User-Agent (avoids disallowed_useragent)
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                cm.setAcceptThirdPartyCookies(this, true)

                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                // Remove "; wv" token so Google Sign-In works cleanly inside WebView
                                val cleanUa = settings.userAgentString
                                    .replace("; wv", "")
                                    .replace(Regex("""Version/\d+\.\d+\s*"""), "")
                                settings.userAgentString = cleanUa

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val next = request?.url?.toString() ?: return false
                                        if (next.startsWith("http://") || next.startsWith("https://")) {
                                            currentUrl = next
                                            return false
                                        }
                                        return true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (!url.isNullOrBlank()) currentUrl = url
                                        CookieManager.getInstance().flush()
                                        scanCurrentPage(manual = false)
                                    }
                                }
                                webViewRef = this
                                loadUrl(initialUrl)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        CookieManager.getInstance().flush()
        webViewRef?.destroy()
        webViewRef = null
        super.onDestroy()
    }
}
