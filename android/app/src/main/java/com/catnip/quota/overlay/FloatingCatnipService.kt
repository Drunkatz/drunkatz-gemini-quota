package com.catnip.quota.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.catnip.quota.CatnipQuotaApp
import com.catnip.quota.MainActivity
import com.catnip.quota.R
import com.catnip.quota.advisor.ContentAdvisorEngine
import com.catnip.quota.advisor.VoiceAdvisorResponder
import com.catnip.quota.data.QuotaRepository
import com.catnip.quota.model.QuotaDashboardState
import com.catnip.quota.model.ServiceCategory
import com.catnip.quota.ui.catnip.CatnipCatJarArtwork
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.CatnipQuotaTheme
import com.catnip.quota.ui.theme.healthColor
import com.catnip.quota.ui.theme.ratioColor
import com.catnip.quota.voice.VoiceAssistantController
import com.catnip.quota.voice.VoicePromptActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Foreground WindowManager overlay service hosting the draggable animated Catnip-Drunk Cat
 * holding the Google Quota Jar.
 * - Includes a direct Microphone button right on the floating cat logo so users can talk to
 *   the cat immediately without expanding the panel!
 * - Tapping the expanded panel has ONLY "Home (back to main app)" and "Minimize to floating cat"
 *   (no close/exit button that would accidentally kill the floating overlay).
 */
class FloatingCatnipService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner {

    companion object {
        private const val CHANNEL_ID = "catnip_floating_channel"
        private const val NOTIFICATION_ID = 4209
        const val ACTION_STOP = "com.catnip.quota.ACTION_STOP_OVERLAY"
        const val ACTION_VOICE_REPLY = "com.catnip.quota.ACTION_VOICE_REPLY"
        const val EXTRA_REPLY_TEXT = "extra_reply_text"

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingCatnipService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingCatnipService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun announceVoiceReply(context: Context, replyText: String) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingCatnipService::class.java).apply {
                action = ACTION_VOICE_REPLY
                putExtra(EXTRA_REPLY_TEXT, replyText)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore
        get() = store

    private lateinit var windowManager: WindowManager
    private lateinit var repository: QuotaRepository
    private lateinit var voiceController: VoiceAssistantController
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpandedState = mutableStateOf(false)
    private var floatingReplyBubble = mutableStateOf<String?>(null)
    private var replyHideJob: Job? = null
    private var savedBubbleX: Int = 24
    private var savedBubbleY: Int = 260

    private var screenOnReceiver: android.content.BroadcastReceiver? = null

    private fun overlayPrefs() = getSharedPreferences("catnip_overlay_prefs", Context.MODE_PRIVATE)

    private fun loadSavedBubblePosition() {
        val prefs = overlayPrefs()
        val dm = resources.displayMetrics
        val maxX = (dm.widthPixels - 120).coerceAtLeast(24)
        val maxY = (dm.heightPixels - 180).coerceAtLeast(80)
        savedBubbleX = prefs.getInt("bubble_x", 24).coerceIn(-40, maxX)
        savedBubbleY = prefs.getInt("bubble_y", 260).coerceIn(0, maxY)
    }

    private fun persistBubblePosition(x: Int, y: Int) {
        savedBubbleX = x
        savedBubbleY = y
        overlayPrefs().edit().putInt("bubble_x", x).putInt("bubble_y", y).apply()
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        repository = (application as CatnipQuotaApp).repository
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        voiceController = VoiceAssistantController(this)

        createNotificationChannel()
        startForegroundSafe()
        attachOverlayWindow()
        repository.setOverlayRunning(true)

        // Realtime foreground notification & widget sync whenever state changes!
        lifecycleScope.launch {
            var lastText = ""
            repository.state.collect { st ->
                val elapsed = QuotaRepository.formatElapsedThai(st.account.lastSyncedEpochMillis, st.liveTickEpochMillis)
                val nextReset = st.nextResetMillis?.let { VoiceAdvisorResponder.formatResetRemaining(it) } ?: "-"
                val bodyText = "คงเหลือ ${st.overallRemainingPercent}% • รีเซ็ต $nextReset • อัปเดต $elapsed"
                if (bodyText != lastText) {
                    lastText = bodyText
                    updateNotificationForState(st)
                }
            }
        }

        // Refresh Home Screen Widgets immediately when user wakes/unlocks the screen!
        screenOnReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                com.catnip.quota.widget.CatnipWidgetUpdater.updateAllWidgets(applicationContext, repository.state.value)
            }
        }
        try {
            registerReceiver(
                screenOnReceiver,
                android.content.IntentFilter(Intent.ACTION_SCREEN_ON)
            )
        } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_VOICE_REPLY -> {
                val reply = intent.getStringExtra(EXTRA_REPLY_TEXT)
                if (!reply.isNullOrBlank()) {
                    showFloatingReply(reply)
                    if (repository.state.value.voiceReadbackEnabled) {
                        voiceController.speak(reply)
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun showFloatingReply(reply: String) {
        floatingReplyBubble.value = reply
        replyHideJob?.cancel()
        replyHideJob = lifecycleScope.launch {
            delay(11_000L)
            floatingReplyBubble.value = null
        }
    }

    private fun launchDirectVoicePrompt() {
        val intent = Intent(this, VoicePromptActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun buildNotification(state: QuotaDashboardState): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingCatnipService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return com.catnip.quota.notification.CatnipLockNotificationManager.buildRichQuotaNotification(
            context = this,
            state = state,
            channelId = CHANNEL_ID,
            extraStopFloatPendingIntent = stopIntent
        )
    }

    private fun updateNotificationForState(state: QuotaDashboardState) {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIFICATION_ID, buildNotification(state))
        } catch (_: Exception) {}
    }

    private fun startForegroundSafe() {
        val notification = buildNotification(repository.state.value)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.overlay_channel_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun attachOverlayWindow() {
        loadSavedBubblePosition()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedBubbleX
            y = savedBubbleY
        }
        layoutParams = params

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@FloatingCatnipService)
            setViewTreeViewModelStoreOwner(this@FloatingCatnipService)
            setViewTreeSavedStateRegistryOwner(this@FloatingCatnipService)
            setContent {
                CatnipQuotaTheme {
                    val state by repository.state.collectAsState()
                    val voiceState by voiceController.voiceState.collectAsState()
                    val expanded by isExpandedState
                    val replyBubble by floatingReplyBubble

                    if (!expanded) {
                        FloatingCatBubble(
                            state = state,
                            isListening = voiceState.isListening,
                            replyBubble = replyBubble,
                            onDismissReply = { floatingReplyBubble.value = null },
                            onDrag = { dx, dy ->
                                params.x += dx.roundToInt()
                                params.y += dy.roundToInt()
                                savedBubbleX = params.x
                                savedBubbleY = params.y
                                updateWindowLayout()
                            },
                            onDragEnd = {
                                persistBubblePosition(params.x, params.y)
                            },
                            onExpand = { toggleExpanded(true) },
                            onDirectMicClick = { launchDirectVoicePrompt() }
                        )
                    } else {
                        ExpandedFloatingQuotaPanel(
                            state = state,
                            isListening = voiceState.isListening,
                            partialTranscript = voiceState.partialTranscript,
                            voiceStatus = voiceState.statusMessage,
                            onCollapse = { toggleExpanded(false) },
                            onOpenFullApp = {
                                toggleExpanded(false)
                                val appIntent = Intent(this@FloatingCatnipService, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                startActivity(appIntent)
                            },
                            onCloseOverlay = { stopSelf() },
                            onAdjustBucket = { id, delta -> repository.adjustBucketUsage(id, delta) },
                            onMicClick = { launchDirectVoicePrompt() },
                            onAskText = { question ->
                                lifecycleScope.launch {
                                    val reply = repository.askAdvisor(question)
                                    if (repository.state.value.voiceReadbackEnabled) {
                                        voiceController.speak(reply)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        overlayView = composeView
        windowManager.addView(composeView, params)
    }

    private fun toggleExpanded(expand: Boolean) {
        val wasExpanded = isExpandedState.value
        val params = layoutParams ?: return
        if (expand) {
            if (!wasExpanded) {
                persistBubblePosition(params.x, params.y)
            }
            isExpandedState.value = true
            floatingReplyBubble.value = null
            params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            params.width = (resources.displayMetrics.widthPixels * 0.92f).roundToInt()
            params.x = (resources.displayMetrics.widthPixels * 0.04f).roundToInt()
            params.y = 140
        } else {
            isExpandedState.value = false
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            // Restore the exact floating cat position instead of jumping to top-left!
            params.x = savedBubbleX
            params.y = savedBubbleY
        }
        updateWindowLayout()
    }

    private fun updateWindowLayout() {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (view.isAttachedToWindow) {
            windowManager.updateViewLayout(view, params)
        }
    }

    override fun onDestroy() {
        persistBubblePosition(savedBubbleX, savedBubbleY)
        replyHideJob?.cancel()
        screenOnReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        screenOnReceiver = null
        repository.setOverlayRunning(false)
        voiceController.release()
        overlayView?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }
        overlayView = null
        store.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingCatBubble(
    state: QuotaDashboardState,
    isListening: Boolean,
    replyBubble: String?,
    onDismissReply: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onExpand: () -> Unit,
    onDirectMicClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() }
                ) { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            }
            .padding(4.dp)
    ) {
        // Direct voice reply speech bubble right above the floating cat!
        if (!replyBubble.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .widthIn(max = 240.dp)
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CatnipColors.BgGlassOverlay)
                    .border(1.5.dp, CatnipColors.CatnipViolet, RoundedCornerShape(16.dp))
                    .clickable { onDismissReply() }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "🐱 $replyBubble",
                    color = CatnipColors.TextPrimary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Catnip Cat Jar: tap 1x = expand, long-press = direct voice mic!
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.combinedClickable(
                    onClick = { onExpand() },
                    onLongClick = { onDirectMicClick() }
                )
            ) {
                CatnipCatJarArtwork(
                    remainingRatio = state.overallRemainingRatio,
                    size = 110.dp,
                    showPercentPill = true,
                    showComedyCaption = replyBubble.isNullOrBlank(),
                    isListeningMic = isListening
                )
            }

            // Direct Mic FAB on bottom-end of floating cat logo (talk without expanding!)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp, bottom = 14.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isListening) CatnipColors.DangerCoral else CatnipColors.CatnipViolet)
                    .border(2.dp, CatnipColors.BgDeep, CircleShape)
                    .clickable { onDirectMicClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "กดคุยกับแมวเมาได้เลย",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpandedFloatingQuotaPanel(
    state: QuotaDashboardState,
    isListening: Boolean,
    partialTranscript: String,
    voiceStatus: String?,
    onCollapse: () -> Unit,
    onOpenFullApp: () -> Unit,
    onCloseOverlay: () -> Unit,
    onAdjustBucket: (String, Double) -> Unit,
    onMicClick: () -> Unit,
    onAskText: (String) -> Unit
) {
    val report = remember(state) { ContentAdvisorEngine.analyze(state) }
    var selectedTab by remember { mutableStateOf(0) }
    var inputText by remember { mutableStateOf("") }
    val tabs = listOf("แนะนำ/ไมค์", "Gemini", "AGY", "Flow", "NB-LM", "อื่นๆ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CatnipColors.BgGlassOverlay)
            .border(1.5.dp, ratioColor(state.overallRemainingRatio).copy(alpha = 0.7f), RoundedCornerShape(24.dp))
            .padding(14.dp)
    ) {
        // Header: 3 clear controls — กลับหน้าหลัก / ซ่อน(ย่อ) / ปิด Float
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CatnipCatJarArtwork(
                remainingRatio = state.overallRemainingRatio,
                size = 52.dp,
                showPercentPill = false,
                isListeningMic = isListening
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "โถเหลือ ${state.overallRemainingPercent}% • ${state.account.planTier.badgeShort}",
                    color = CatnipColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "10วิ: ~${report.totalVideo10sClips} • ภาพ: ~${report.totalImagesRemaining} • A4: ~${ContentAdvisorEngine.formatCompactInt(report.estimatedA4PagesRemaining)}",
                    color = CatnipColors.CatnipMint,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // 1. กลับหน้าหลัก
            IconButton(
                onClick = onOpenFullApp,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(CatnipColors.BgCardElevated)
            ) {
                Icon(
                    Icons.Default.Home,
                    contentDescription = "กลับหน้าหลัก",
                    tint = CatnipColors.CatnipCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(5.dp))
            // 2. ซ่อน / ย่อเป็นแมวลอย
            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(CatnipColors.BgCardElevated)
            ) {
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "ซ่อน / ย่อเป็นแมวลอย",
                    tint = CatnipColors.CatnipMint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(5.dp))
            // 3. ปิด Float
            IconButton(
                onClick = onCloseOverlay,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(CatnipColors.DangerCoral.copy(alpha = 0.2f))
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "ปิด Float",
                    tint = CatnipColors.DangerCoral,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Tab strip
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tabs.indices.toList()) { idx ->
                val active = selectedTab == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) CatnipColors.CatnipMint else CatnipColors.BgCardElevated)
                        .clickable { selectedTab = idx }
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = tabs[idx],
                        color = if (active) Color(0xFF042219) else CatnipColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CatnipColors.BgCard)
                            .padding(10.dp)
                    ) {
                        Column {
                            Text(report.catMoodTitleTh, color = CatnipColors.CatnipMint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(report.catMoodMessageTh, color = CatnipColors.TextPrimary, fontSize = 12.sp)
                            if (report.unusedQuotas.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "🟢 ยังไม่ได้ใช้ (${report.unusedQuotas.size}): " +
                                        report.unusedQuotas.take(3).joinToString(", ") { it.titleTh },
                                    color = CatnipColors.WarningAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                val latestReply = state.messages.lastOrNull()
                if (latestReply != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CatnipColors.BgCardElevated)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = (if (latestReply.isUser) "คุณ: " else "🐱 ") + latestReply.text,
                                color = CatnipColors.TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (report.shouldSwitchOutsideGoogle) {
                    val alt = report.alternatives.firstOrNull()
                    if (alt != null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CatnipColors.DangerCoral.copy(alpha = 0.16f))
                                    .border(1.dp, CatnipColors.DangerCoral.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    "🚨 สลับไป AI ค่ายอื่น: ${alt.alternatives.joinToString(", ")}",
                                    color = CatnipColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            if (isListening || !voiceStatus.isNullOrBlank()) {
                Text(
                    text = if (partialTranscript.isNotBlank()) "🎤 \"$partialTranscript\"" else voiceStatus.orEmpty(),
                    color = CatnipColors.CatnipViolet,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (isListening) CatnipColors.DangerCoral else CatnipColors.CatnipViolet)
                        .clickable { onMicClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "ถามด้วยไมค์", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("ถามแมวเมา เช่น ทำคลิปได้อีกกี่คลิป?", fontSize = 11.sp, color = CatnipColors.TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CatnipColors.CatnipMint,
                        unfocusedBorderColor = CatnipColors.BorderSubtle,
                        focusedTextColor = CatnipColors.TextPrimary,
                        unfocusedTextColor = CatnipColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onAskText(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CatnipColors.CatnipMint)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ส่ง", tint = Color(0xFF042219), modifier = Modifier.size(18.dp))
                }
            }
        } else {
            val category = ServiceCategory.entries[selectedTab - 1]
            val catPools = state.poolsFor(category)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 290.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 4.dp)
            ) {
                catPools.forEach { pool ->
                    val members = state.buckets.filter { it.poolId == pool.poolId }
                    item(key = "float_pool_${pool.poolId}") {
                        val pCol = healthColor(pool.health)
                        val p1Col = healthColor(pool.primaryHealth)
                        val p2Col = healthColor(pool.secondaryHealth)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF16243E))
                                .border(1.dp, pCol.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = pool.titleTh,
                                    color = CatnipColors.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (pool.isLockedOnCurrentPlan) "🔒 ล็อก" else "${pool.remainingPercent}%",
                                    color = if (pool.isLockedOnCurrentPlan) CatnipColors.LockedSlate else pCol,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            if (!pool.isLockedOnCurrentPlan) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "⏱️ ${pool.windowType.shortLabelTh}: ${pool.primaryRemainingPercent}%",
                                        color = p1Col,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "รีเซ็ต ${VoiceAdvisorResponder.formatResetRemaining(pool.resetEpochMillis)}",
                                        color = CatnipColors.TextSecondary,
                                        fontSize = 9.5.sp
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { pool.primaryRemainingRatio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = p1Col,
                                    trackColor = Color.White.copy(alpha = 0.1f)
                                )
                                if (pool.hasSecondaryWindow) {
                                    val secLabel = pool.secondaryLabelTh.ifBlank {
                                        pool.secondaryWindowType?.shortLabelTh ?: "เพดานรอง"
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "📆 $secLabel: ${pool.secondaryRemainingPercent}%",
                                            color = p2Col,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "รีเซ็ต ${VoiceAdvisorResponder.formatResetRemaining(pool.secondaryResetEpochMillis)}",
                                            color = CatnipColors.TextSecondary,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { pool.secondaryRemainingRatio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = p2Col,
                                        trackColor = Color.White.copy(alpha = 0.1f)
                                    )
                                }
                            }
                        }
                    }

                    items(members, key = { it.id }) { bucket ->
                        val barColor = healthColor(bucket.health)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (pool.isSharedAcrossModels) 8.dp else 0.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CatnipColors.BgCard)
                                .padding(9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bucket.subGroup} • ${bucket.modelName}",
                                        color = CatnipColors.TextSecondary,
                                        fontSize = 9.5.sp
                                    )
                                    Text(
                                        text = bucket.titleTh,
                                        color = CatnipColors.TextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (bucket.isLockedOnCurrentPlan) {
                                    Text("🔒 ล็อก", color = CatnipColors.LockedSlate, fontSize = 10.sp)
                                } else {
                                    Text(
                                        text = if (bucket.unitTh.contains("%")) "${pool.remainingPercent}%" else "~${bucket.remaining.toInt()}",
                                        color = barColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CatnipColors.BgCardElevated)
                                            .clickable { onAdjustBucket(bucket.id, bucket.quickStep) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("-${bucket.quickStep.toInt()}", color = CatnipColors.CatnipMint, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
