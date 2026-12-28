package com.catnip.quota

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.catnip.quota.data.QuotaRepository
import com.catnip.quota.model.ServiceCategory
import com.catnip.quota.overlay.FloatingCatnipService
import com.catnip.quota.ui.components.MaewmaoCreditDialog
import com.catnip.quota.ui.screens.AccountSyncScreen
import com.catnip.quota.ui.screens.AdvisorVoiceScreen
import com.catnip.quota.ui.screens.HomeJarScreen
import com.catnip.quota.ui.screens.QuotasDetailScreen
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.CatnipQuotaTheme
import com.catnip.quota.voice.VoiceAssistantController
import com.catnip.quota.widget.CatnipWidgetSize
import com.catnip.quota.widget.CatnipWidgetUpdater
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TRIGGER_VOICE = "com.catnip.quota.EXTRA_TRIGGER_VOICE"
        const val ACTION_VOICE_MIC = "com.catnip.quota.ACTION_VOICE_MIC"
    }

    private lateinit var voiceController: VoiceAssistantController
    private var hasOverlayPerm by mutableStateOf(false)
    private var hasPinnedWidgetState by mutableStateOf(false)
    private var activeTabState by mutableIntStateOf(0)

    private val overlayPermLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissions()
        if (hasOverlayPerm) {
            FloatingCatnipService.start(this)
        }
    }

    private val notificationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val repo = (application as CatnipQuotaApp).repository
            com.catnip.quota.notification.CatnipLockNotificationManager.syncLockScreenNotification(this, repo.state.value)
        }
    }

    private val voiceRecognizerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val transcript = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        } else {
            null
        }
        voiceController.onSpeechResult(transcript)
        if (!transcript.isNullOrBlank()) {
            val repo = (application as CatnipQuotaApp).repository
            lifecycleScope.launch {
                val reply = repo.askAdvisor(transcript)
                if (repo.state.value.voiceReadbackEnabled) {
                    voiceController.speak(reply)
                }
            }
        }
    }

    private val googleAccountPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!email.isNullOrBlank()) {
                (application as CatnipQuotaApp).repository.bindGoogleAccount(email)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as CatnipQuotaApp).repository

        voiceController = VoiceAssistantController(this)
        refreshPermissions()
        requestNotificationIfNeeded()
        // Float is strictly optional — only start automatically if the user explicitly enabled it.
        if (QuotaRepository.isAutoStartEnabledSync(this) && hasOverlayPerm && !repository.state.value.isOverlayRunning) {
            FloatingCatnipService.start(this)
        }
        handleVoiceTriggerIntent(intent)

        setContent {
            CatnipQuotaTheme {
                val state by repository.state.collectAsState()
                val voiceState by voiceController.voiceState.collectAsState()
                var selectedQuotaCategory by remember { mutableStateOf<ServiceCategory?>(null) }
                var showCreditDialog by remember { mutableStateOf(false) }

                Scaffold(
                    containerColor = CatnipColors.BgDeep,
                    bottomBar = {
                        NavigationBar(containerColor = CatnipColors.BgCard) {
                            val navItems = listOf(
                                Triple("โถโควต้า", Icons.Default.Home, 0),
                                Triple("รายละเอียด", Icons.Default.AutoAwesome, 1),
                                Triple("แนะนำ/ไมค์", Icons.Default.Mic, 2),
                                Triple("บัญชี/ซิงค์", Icons.Default.AccountCircle, 3)
                            )
                            navItems.forEach { (label, icon, idx) ->
                                NavigationBarItem(
                                    selected = activeTabState == idx,
                                    onClick = { activeTabState = idx },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, fontSize = 11.sp) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color(0xFF042219),
                                        selectedTextColor = CatnipColors.CatnipMint,
                                        indicatorColor = CatnipColors.CatnipMint,
                                        unselectedIconColor = CatnipColors.TextSecondary,
                                        unselectedTextColor = CatnipColors.TextSecondary
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (activeTabState) {
                            0 -> HomeJarScreen(
                                state = state,
                                hasOverlayPermission = hasOverlayPerm,
                                hasPinnedWidget = hasPinnedWidgetState,
                                onSelectWidgetBgStyle = { style ->
                                    repository.setWidgetBgStyle(style)
                                    Toast.makeText(
                                        this@MainActivity,
                                        "เปลี่ยนพื้นหลัง Widget เป็นแบบ \"${style.labelTh}\" แล้ว!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onPinWidget = { size -> pinHomeWidget(size) },
                                onToggleOverlay = {
                                    if (state.isOverlayRunning) FloatingCatnipService.stop(this@MainActivity)
                                    else FloatingCatnipService.start(this@MainActivity)
                                },
                                onRequestOverlayPermission = { launchOverlayPermissionSettings() },
                                onEnableBoth = { enableBothWidgetAndFloat(state.isOverlayRunning) },
                                onToggleAutoStart = { enabled ->
                                    repository.setAutoStartOverlayOnBoot(enabled)
                                    if (enabled && hasOverlayPerm && !state.isOverlayRunning) {
                                        FloatingCatnipService.start(this@MainActivity)
                                    }
                                },
                                onToggleLockScreenNotification = { enabled ->
                                    if (enabled) requestNotificationIfNeeded()
                                    repository.setLockScreenNotificationEnabled(enabled)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (enabled) "เปิดการ์ดแมวเมา % ค้างบนหน้าจอล็อกแล้ว 🔒🐱" else "ปิดการ์ดแจ้งเตือนหน้าจอล็อกแล้ว",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onRestoreRealStatus = {
                                    repository.restoreRealQuotaStatus()
                                    Toast.makeText(this@MainActivity, "กลับมาแสดงสถานะโควต้าปัจจุบันแล้ว 🐱🌿", Toast.LENGTH_SHORT).show()
                                },
                                onOpenLiveGoogleSync = {
                                    startActivity(com.catnip.quota.sync.LiveGoogleSyncActivity.createIntent(this@MainActivity))
                                },
                                onRefreshRealtimeNow = {
                                    lifecycleScope.launch {
                                        val msg = repository.refreshRealtimeNow()
                                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onOpenCredit = { showCreditDialog = true },
                                onOpenCategory = { cat ->
                                    selectedQuotaCategory = cat
                                    activeTabState = 1
                                },
                                onOpenAdvisor = { activeTabState = 2 }
                            )

                            1 -> QuotasDetailScreen(
                                state = state,
                                selectedCategory = selectedQuotaCategory,
                                onSelectCategory = { selectedQuotaCategory = it },
                                onAdjustUsage = { id, delta -> repository.adjustBucketUsage(id, delta) },
                                onSetPoolWindows = { poolId, primaryPct, secPct ->
                                    repository.setPoolWindowsPercent(poolId, primaryPct, secPct)
                                }
                            )

                            2 -> AdvisorVoiceScreen(
                                state = state,
                                voiceState = voiceState,
                                onToggleMic = { launchSystemVoiceDialog() },
                                onToggleTts = { enabled -> repository.setVoiceReadbackEnabled(enabled) },
                                onAskQuestion = { q ->
                                    lifecycleScope.launch {
                                        val reply = repository.askAdvisor(q)
                                        if (repository.state.value.voiceReadbackEnabled) {
                                            voiceController.speak(reply)
                                        }
                                    }
                                }
                            )

                            3 -> AccountSyncScreen(
                                state = state,
                                onPickDeviceGoogleAccount = { launchGoogleAccountPicker() },
                                onSelectPlanTier = { tier -> repository.selectPlanTier(tier) },
                                onTogglePoolEnabled = { poolId -> repository.togglePoolEnabled(poolId) },
                                onSelectPoolPreset = { coreOnly ->
                                    repository.setEnabledPoolPreset(coreOnly)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (coreOnly) "เลือกเฉพาะชุด Gemini + AGY + Flow แล้ว 🎯" else "เปิดแสดงครบทุก Pool แล้ว ☑️",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onImportUsageText = { text -> repository.importUsageText(text) },
                                onSaveGeminiApiKey = { key ->
                                    repository.updateGeminiApiKey(key)
                                    if (key.isNotBlank()) {
                                        lifecycleScope.launch {
                                            val msg = repository.refreshRealtimeNow()
                                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onOpenUrl = { url ->
                                    startActivity(com.catnip.quota.sync.LiveGoogleSyncActivity.createIntent(this@MainActivity, url))
                                },
                                onOpenLiveGoogleSync = { url ->
                                    startActivity(com.catnip.quota.sync.LiveGoogleSyncActivity.createIntent(this@MainActivity, url))
                                },
                                onRefreshRealtimeNow = {
                                    lifecycleScope.launch {
                                        val msg = repository.refreshRealtimeNow()
                                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onSimulateFull = { repository.simulateFullQuotaMode() },
                                onSimulateLowQuota = { repository.simulateLowQuotaStressMode() },
                                onRestoreRealStatus = {
                                    repository.restoreRealQuotaStatus()
                                    Toast.makeText(this@MainActivity, "กลับมาแสดงสถานะโควต้าปัจจุบันแล้ว 🐱🌿", Toast.LENGTH_SHORT).show()
                                },
                                onResetFresh = { repository.resetAllQuotasFresh() },
                                onOpenCredit = { showCreditDialog = true }
                            )
                        }
                    }

                    if (showCreditDialog) {
                        MaewmaoCreditDialog(
                            onDismiss = { showCreditDialog = false },
                            onOpenPage = { url ->
                                showCreditDialog = false
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleVoiceTriggerIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        val repo = (application as CatnipQuotaApp).repository
        CatnipWidgetUpdater.updateAllWidgets(this, repo.state.value)
        lifecycleScope.launch {
            repo.refreshRealtimeNow()
        }
    }

    override fun onDestroy() {
        voiceController.release()
        super.onDestroy()
    }

    private fun handleVoiceTriggerIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            if (shared.isNotBlank()) {
                val repo = (application as CatnipQuotaApp).repository
                val msg = repo.importUsageText(shared, sourceLabelTh = "🟢 ซิงค์ผ่าน Share Sheet")
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                intent.action = Intent.ACTION_MAIN
                return
            }
        }
        val triggeredByExtra = intent?.getBooleanExtra(EXTRA_TRIGGER_VOICE, false) == true
        val triggeredByAction = intent?.action == ACTION_VOICE_MIC
        if (triggeredByExtra || triggeredByAction) {
            activeTabState = 2
            intent?.removeExtra(EXTRA_TRIGGER_VOICE)
            if (triggeredByAction) intent?.action = Intent.ACTION_MAIN
            launchSystemVoiceDialog()
        }
    }

    private fun launchSystemVoiceDialog() {
        try {
            voiceRecognizerLauncher.launch(voiceController.buildSpeechIntent())
        } catch (_: ActivityNotFoundException) {
            voiceController.onSpeechUnavailable()
        }
    }

    private fun pinHomeWidget(size: CatnipWidgetSize) {
        val label = when (size) {
            CatnipWidgetSize.SIZE_1X1 -> "1×1 (แมว+โถ+% ในโถ)"
            CatnipWidgetSize.SIZE_2X2 -> "2×2 (แมว+% + ไมค์ขวาล่าง)"
            CatnipWidgetSize.SIZE_3X3 -> "3×3 เต็ม (บับเบิ้ลบน + ไมค์กลางล่าง)"
        }
        val requested = CatnipWidgetUpdater.requestPinWidget(this, size)
        if (requested) {
            Toast.makeText(
                this,
                "กำลังเพิ่ม Widget แมวเมา $label ลงหน้าโฮม...",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                this,
                "เครื่องนี้ต้องเพิ่มเอง: กดค้างที่หน้าโฮม → Widgets → Catnip Quota ($label)",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun enableBothWidgetAndFloat(isOverlayRunning: Boolean) {
        if (!hasPinnedWidgetState) {
            pinHomeWidget(CatnipWidgetSize.SIZE_3X3)
        }
        if (hasOverlayPerm) {
            if (!isOverlayRunning) {
                FloatingCatnipService.start(this)
            }
            Toast.makeText(this, "เปิดทั้ง Widget และ Float แมวเมาเรียบร้อย! ✨", Toast.LENGTH_SHORT).show()
        } else {
            launchOverlayPermissionSettings()
        }
    }

    private fun refreshPermissions() {
        hasOverlayPerm = Settings.canDrawOverlays(this)
        hasPinnedWidgetState = CatnipWidgetUpdater.hasAnyPinnedWidget(this)
    }

    private fun launchOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        overlayPermLauncher.launch(intent)
    }

    private fun requestNotificationIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun launchGoogleAccountPicker() {
        val intent = AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null
        )
        googleAccountPickerLauncher.launch(intent)
    }
}
