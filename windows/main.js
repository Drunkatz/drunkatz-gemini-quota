const { app, BrowserWindow, ipcMain, screen, shell, Tray, Menu, nativeImage, session, Notification, powerMonitor, clipboard } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const http = require('http');
const https = require('https');
const { exec, execFile } = require('child_process');
const otaUpdater = require('./ota-updater');

const IS_NATIVE_SCR_MODE = process.argv.includes('--native-screensaver');
const OPEN_SS_SETTINGS_ON_START = process.argv.includes('--open-screensaver-settings');
const REAL_USER_DATA_DIR = app.getPath('userData');
if (IS_NATIVE_SCR_MODE) {
  try {
    app.setPath('userData', path.join(os.tmpdir(), 'catnip-quota-scr-runtime'));
  } catch (_) {}
}

let mainWindow = null;
let screensaverWindow = null;
let blackoutWindows = [];
let telemetryWatcher = null;
let idleMonitorTimer = null;
let browserSyncServer = null;
let browserSyncPort = 47821;
let lastExtensionSyncAt = 0;
let lanSyncServer = null;
let lanSyncPort = 47822;
let lastQuotaSnapshotJson = null;
let clipboardTimer = null;
let clipboardWatchUntil = 0;
let lastClipboardText = '';
let isSystemLocked = false;
let lastLiveSnapshot = null;
let tray = null;
let isExpanded = false;
let isQuitting = false;
let activeMicProc = null;
let liveTraySummary = { pct: 76, label: 'กำลังโหลดโควต้า...', syncedLabel: '' };
let savedBubblePos = null;
let bubblePosSaveTimer = null;

const GOOGLE_SYNC_PARTITION = 'persist:google-quota';
const CHROME_DESKTOP_UA =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36';
const BUBBLE_SIZE = { width: 224, height: 266 };
const PANEL_SIZE = { width: 472, height: 760 };

function getStorePath() {
  return path.join(REAL_USER_DATA_DIR, 'catnip-quota-state.json');
}

function getPrefsPath() {
  return path.join(REAL_USER_DATA_DIR, 'catnip-window-prefs.json');
}

function readWindowPrefs() {
  const defaults = {
    autoStart: true,
    skipTaskbar: true,
    lockAlertsEnabled: true,
    screensaverEnabled: true,
    screensaverIdleMinutes: 3,
    bubbleX: null,
    bubbleY: null,
    lanSyncEnabled: false,
    lanSyncToken: '',
    gcpProjectId: '',
    gcpAccessToken: '',
    gcpWindowMinutes: 60,
    ntfyTopic: '',
    ntfyServer: 'https://ntfy.sh',
    ntfyThresholdPct: 80
  };
  try {
    const file = getPrefsPath();
    if (fs.existsSync(file)) {
      const data = JSON.parse(fs.readFileSync(file, 'utf8'));
      return {
        autoStart: typeof data.autoStart === 'boolean' ? data.autoStart : defaults.autoStart,
        skipTaskbar: typeof data.skipTaskbar === 'boolean' ? data.skipTaskbar : defaults.skipTaskbar,
        lockAlertsEnabled: typeof data.lockAlertsEnabled === 'boolean' ? data.lockAlertsEnabled : defaults.lockAlertsEnabled,
        screensaverEnabled: typeof data.screensaverEnabled === 'boolean' ? data.screensaverEnabled : defaults.screensaverEnabled,
        screensaverIdleMinutes:
          typeof data.screensaverIdleMinutes === 'number' && data.screensaverIdleMinutes >= 1
            ? data.screensaverIdleMinutes
            : defaults.screensaverIdleMinutes,
        bubbleX: typeof data.bubbleX === 'number' && Number.isFinite(data.bubbleX) ? Math.round(data.bubbleX) : null,
        bubbleY: typeof data.bubbleY === 'number' && Number.isFinite(data.bubbleY) ? Math.round(data.bubbleY) : null,
        lanSyncEnabled: typeof data.lanSyncEnabled === 'boolean' ? data.lanSyncEnabled : defaults.lanSyncEnabled,
        lanSyncToken: typeof data.lanSyncToken === 'string' ? data.lanSyncToken : defaults.lanSyncToken,
        gcpProjectId: typeof data.gcpProjectId === 'string' ? data.gcpProjectId : defaults.gcpProjectId,
        gcpAccessToken: typeof data.gcpAccessToken === 'string' ? data.gcpAccessToken : defaults.gcpAccessToken,
        gcpWindowMinutes:
          typeof data.gcpWindowMinutes === 'number' && data.gcpWindowMinutes >= 5
            ? data.gcpWindowMinutes
            : defaults.gcpWindowMinutes,
        ntfyTopic: typeof data.ntfyTopic === 'string' ? data.ntfyTopic : defaults.ntfyTopic,
        ntfyServer: typeof data.ntfyServer === 'string' && data.ntfyServer.trim() ? data.ntfyServer.trim() : defaults.ntfyServer,
        ntfyThresholdPct:
          typeof data.ntfyThresholdPct === 'number' && data.ntfyThresholdPct >= 10 && data.ntfyThresholdPct <= 99
            ? data.ntfyThresholdPct
            : defaults.ntfyThresholdPct
      };
    }
    // Migrate legacy autostart config if present
    const legacy = path.join(app.getPath('userData'), 'catnip-autostart.json');
    if (fs.existsSync(legacy)) {
      const data = JSON.parse(fs.readFileSync(legacy, 'utf8'));
      return { ...defaults, autoStart: Boolean(data.enabled) };
    }
  } catch (_) {}
  return defaults;
}

function saveWindowPrefs(partial) {
  const next = { ...readWindowPrefs(), ...partial };
  try {
    fs.writeFileSync(getPrefsPath(), JSON.stringify(next), 'utf8');
  } catch (_) {}
  return next;
}

function schedulePersistBubblePos(x, y) {
  savedBubblePos = { x: Math.round(x), y: Math.round(y) };
  if (bubblePosSaveTimer) clearTimeout(bubblePosSaveTimer);
  bubblePosSaveTimer = setTimeout(() => {
    bubblePosSaveTimer = null;
    if (savedBubblePos) {
      saveWindowPrefs({ bubbleX: savedBubblePos.x, bubbleY: savedBubblePos.y });
    }
  }, 350);
}

function clampPositionToWorkArea(x, y, size) {
  const display = screen.getDisplayNearestPoint({ x: Math.round(x), y: Math.round(y) });
  const area = display.workArea;
  let nx = Math.round(x);
  let ny = Math.round(y);
  if (nx + size.width > area.x + area.width - 8) nx = area.x + area.width - size.width - 12;
  if (ny + size.height > area.y + area.height - 8) ny = area.y + area.height - size.height - 12;
  nx = Math.max(area.x + 8, nx);
  ny = Math.max(area.y + 8, ny);
  return { x: nx, y: ny };
}

function applyLockedWindowBounds(x, y, size) {
  if (!mainWindow || mainWindow.isDestroyed()) return;
  const rx = Math.round(x);
  const ry = Math.round(y);
  // Lock min/max dimensions AND always pass explicit width/height in setBounds()
  // to completely prevent Electron's Windows high-DPI (125%/150%) sideways window-growth bug!
  try {
    mainWindow.setMinimumSize(size.width, size.height);
    mainWindow.setMaximumSize(size.width, size.height);
  } catch (_) {}
  mainWindow.setBounds({
    x: rx,
    y: ry,
    width: size.width,
    height: size.height
  });
}

function applyAutoStart(enabled) {
  const value = Boolean(enabled);
  saveWindowPrefs({ autoStart: value });
  try {
    app.setLoginItemSettings({
      openAtLogin: value,
      path: process.execPath
    });
  } catch (_) {}
  rebuildTrayMenu();
  return value;
}

function applySkipTaskbar(enabled) {
  const value = Boolean(enabled);
  saveWindowPrefs({ skipTaskbar: value });
  if (mainWindow && !mainWindow.isDestroyed()) {
    try {
      mainWindow.setSkipTaskbar(value);
    } catch (_) {}
  }
  rebuildTrayMenu();
  return value;
}

function runPowerShellEncoded(script, timeoutMs = 14000) {
  return new Promise((resolve) => {
    const encoded = Buffer.from(script, 'utf16le').toString('base64');
    const child = execFile(
      'powershell.exe',
      ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-EncodedCommand', encoded],
      { timeout: timeoutMs, windowsHide: true, encoding: 'utf8' },
      (err, stdout, stderr) => {
        if (activeMicProc === child) activeMicProc = null;
        resolve({
          ok: !err,
          stdout: (stdout || '').trim(),
          stderr: (stderr || '').trim(),
          code: err ? err.code : 0
        });
      }
    );
    activeMicProc = child;
  });
}

function createWindow() {
  const display = screen.getPrimaryDisplay();
  const area = display.workArea;
  const prefs = readWindowPrefs();
  const defaultX = area.x + area.width - BUBBLE_SIZE.width - 28;
  const defaultY = area.y + area.height - BUBBLE_SIZE.height - 40;
  const initPos =
    typeof prefs.bubbleX === 'number' && typeof prefs.bubbleY === 'number'
      ? clampPositionToWorkArea(prefs.bubbleX, prefs.bubbleY, BUBBLE_SIZE)
      : { x: defaultX, y: defaultY };
  savedBubblePos = { x: initPos.x, y: initPos.y };

  mainWindow = new BrowserWindow({
    width: BUBBLE_SIZE.width,
    height: BUBBLE_SIZE.height,
    minWidth: BUBBLE_SIZE.width,
    maxWidth: BUBBLE_SIZE.width,
    minHeight: BUBBLE_SIZE.height,
    maxHeight: BUBBLE_SIZE.height,
    x: initPos.x,
    y: initPos.y,
    frame: false,
    transparent: true,
    alwaysOnTop: true,
    resizable: false,
    hasShadow: false,
    skipTaskbar: prefs.skipTaskbar, // Default true: lives cleanly in System Tray without cluttering Taskbar!
    backgroundColor: '#00000000',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.setAlwaysOnTop(true, 'screen-saver');
  mainWindow.setVisibleOnAllWorkspaces(true, { visibleOnFullScreen: true });
  mainWindow.setSkipTaskbar(prefs.skipTaskbar);
  mainWindow.on('will-resize', (event) => {
    event.preventDefault();
  });
  mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));

  // Intercept Alt+F4 / close button -> minimize to System Tray cleanly instead of killing app
  mainWindow.on('close', (event) => {
    if (!isQuitting) {
      event.preventDefault();
      mainWindow.hide();
      rebuildTrayMenu();
    }
  });

  mainWindow.on('show', () => rebuildTrayMenu());
  mainWindow.on('hide', () => rebuildTrayMenu());
  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

function showWindowClean() {
  if (!mainWindow) {
    createWindow();
    return;
  }
  if (mainWindow.isMinimized()) mainWindow.restore();
  mainWindow.show();
  mainWindow.focus();
  rebuildTrayMenu();
}

function hideWindowToTray() {
  if (!mainWindow || mainWindow.isDestroyed()) return false;
  mainWindow.hide();
  rebuildTrayMenu();
  return true;
}

function rebuildTrayMenu() {
  if (!tray) return;
  const prefs = readWindowPrefs();
  const visible = Boolean(mainWindow && !mainWindow.isDestroyed() && mainWindow.isVisible());

  const menu = Menu.buildFromTemplate([
    {
      label: `🐱 โควต้าคงเหลือ ${liveTraySummary.pct}%${liveTraySummary.syncedLabel ? ' • ' + liveTraySummary.syncedLabel : ''}`,
      enabled: false
    },
    { type: 'separator' },
    {
      label: visible ? '📌 ซ่อนแมวเมาลง System Tray' : '🐱 แสดงแมวเมาลอยหน้าจอ',
      click: () => {
        if (visible) hideWindowToTray();
        else showWindowClean();
      }
    },
    {
      label: '🏠 เปิดหน้าหลักแอป (โถโควต้าเต็ม)',
      click: () => {
        showWindowClean();
        mainWindow?.webContents.send('catnip:command', 'expand_home');
      }
    },
    {
      label: '🔄 ซิงค์โควต้าจริงเดี๋ยวนี้ (Live Sync)',
      click: () => {
        mainWindow?.webContents.send('catnip:command', 'live_sync_now');
      }
    },
    {
      label: '🌐 ซิงค์จาก Chrome / Edge จริง (ไม่ติดบล็อก Google!)',
      click: () => {
        openRealBrowserSync('https://one.google.com/ai/activity');
      }
    },
    {
      label: '🚀 ตรวจอัปเดตอัตโนมัติ (GitHub OTA)',
      click: async () => {
        const st = await runOtaCheck(false);
        showWindowClean();
        mainWindow?.webContents.send('catnip:command', 'open_screensaver_settings');
        if (st && st.hasUpdate) {
          sendLockScreenAlert({
            title: `🚀 มีเวอร์ชันใหม่ v${st.latestVersion} พร้อมอัปเดต!`,
            body: 'กดปุ่ม "⬇️ อัปเดตอัตโนมัติ (Fast OTA)" ในหน้าตั้งค่าเพื่ออัปเดตใน 3 วินาที!'
          });
        }
      }
    },
    {
      label: '🎤 กดคุยผ่านไมค์กับแมวเมาทันที',
      click: () => {
        showWindowClean();
        mainWindow?.webContents.send('catnip:command', 'voice_mic');
      }
    },
    {
      label: '🎨 ธีมพื้นหลังแมวลอย (ใส / ขาว / ดำ)',
      submenu: [
        {
          label: '🔲 ใส (Transparent)',
          click: () => mainWindow?.webContents.send('catnip:command', 'theme_transparent')
        },
        {
          label: '⬜ ขาว (White)',
          click: () => mainWindow?.webContents.send('catnip:command', 'theme_white')
        },
        {
          label: '⬛ ดำ (Dark)',
          click: () => mainWindow?.webContents.send('catnip:command', 'theme_black')
        }
      ]
    },
    { type: 'separator' },
    {
      label: '🖥️ เปิดโหมดพักหน้าจอแมวเมาเดี๋ยวนี้ (Screen Saver)',
      click: () => openScreensaver(lastLiveSnapshot)
    },
    {
      label: '🪟 ตั้งเป็น Windows Screen Saver จริง (.scr)',
      click: async () => {
        const prefsNow = readWindowPrefs();
        const res = await registerNativeWindowsScr(prefsNow.screensaverIdleMinutes || 3);
        if (res.ok) {
          sendLockScreenAlert({
            title: '🪟 ติดตั้ง Windows Screen Saver สำเร็จ!',
            body: `ตั้ง CatnipQuota.scr เป็น Screen Saver ของ Windows แล้ว (พักจอเมื่อว่าง ${prefsNow.screensaverIdleMinutes || 3} นาที)`
          });
        }
        mainWindow?.webContents.send('catnip:command', 'refresh_scr_status');
      }
    },
    {
      label: '⚙️ เปิดหน้าตั้งค่า Screen Saver ของ Windows',
      click: () => openWindowsScreenSaverSettings()
    },
    {
      label: `🖥️ พักหน้าจอแมวเมาอัตโนมัติ (ว่าง ${prefs.screensaverIdleMinutes} นาที)`,
      type: 'checkbox',
      checked: prefs.screensaverEnabled,
      click: (item) => {
        const next = saveWindowPrefs({ screensaverEnabled: item.checked });
        rebuildTrayMenu();
        mainWindow?.webContents.send('catnip:lockprefs-changed', next);
      }
    },
    {
      label: '🔔 แจ้งเตือนหน้าจอล็อก (โควต้าหมด / รีเซ็ตเต็ม 100%)',
      type: 'checkbox',
      checked: prefs.lockAlertsEnabled,
      click: (item) => {
        const next = saveWindowPrefs({ lockAlertsEnabled: item.checked });
        rebuildTrayMenu();
        mainWindow?.webContents.send('catnip:lockprefs-changed', next);
      }
    },
    {
      label: '🔔 ทดสอบแจ้งเตือนหน้าจอล็อกเดี๋ยวนี้',
      click: () =>
        sendLockScreenAlert({
          title: `🐱 Catnip Quota Jar • เหลือ ${liveTraySummary.pct}%`,
          body: 'ทดสอบแจ้งเตือนบนหน้าจอล็อก Windows เรียบร้อย! เหมียวพร้อมเฝ้าโควต้าให้เจ้านายแล้ว 🌿🔒'
        })
    },
    { type: 'separator' },
    {
      label: '📌 ซ่อนจาก Taskbar (อยู่เฉพาะ System Tray)',
      type: 'checkbox',
      checked: prefs.skipTaskbar,
      click: (item) => {
        applySkipTaskbar(item.checked);
        mainWindow?.webContents.send('catnip:skiptaskbar-changed', item.checked);
      }
    },
    {
      label: '🚀 เปิดแมวเมาลอยอัตโนมัติตั้งแต่เปิดเครื่อง Windows',
      type: 'checkbox',
      checked: prefs.autoStart,
      click: (item) => {
        applyAutoStart(item.checked);
        mainWindow?.webContents.send('catnip:autostart-changed', item.checked);
      }
    },
    { type: 'separator' },
    {
      label: '🔄 แสดงสถานะปัจจุบัน (คืนค่าโควต้าจริง)',
      click: () => {
        showWindowClean();
        mainWindow?.webContents.send('catnip:command', 'demo_current');
      }
    },
    {
      label: '🌿 จำลองโถเต็ม 100% (เมาล้นขวด!)',
      click: () => {
        showWindowClean();
        mainWindow?.webContents.send('catnip:command', 'demo_full');
      }
    },
    {
      label: '😵 จำลองโถหมด (เอื้อๆๆๆ)',
      click: () => {
        showWindowClean();
        mainWindow?.webContents.send('catnip:command', 'demo_empty');
      }
    },
    { type: 'separator' },
    {
      label: '❌ ออกจาก Catnip Quota',
      click: () => {
        isQuitting = true;
        app.quit();
      }
    }
  ]);
  tray.setContextMenu(menu);
}

function createTray() {
  const catImgPath = path.join(__dirname, 'renderer', 'maewmao_credit.png');
  let image = null;
  try {
    if (fs.existsSync(catImgPath)) {
      const loaded = nativeImage.createFromPath(catImgPath);
      if (!loaded.isEmpty()) {
        image = loaded.resize({ width: 32, height: 32, quality: 'best' });
      }
    }
  } catch (_) {}
  if (!image || image.isEmpty()) {
    const fallbackUrl =
      'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAWElEQVQ4T2NkYGD4z0ABYBw1gGE0DBgZGBj+MzAwsDAwMPxH5jMwMDAwMjAw/GfEYjAjIyMjIyMjI7I4AwMDAyMjIyMDNjUwMDD8Z8BiAMNoGAxDAwMDAA81C/3H5s2HAAAAAElFTkSuQmCC';
    image = nativeImage.createFromDataURL(fallbackUrl);
  }
  tray = new Tray(image);
  tray.setToolTip('Catnip Quota Jar — คลิกเพื่อแสดง/ซ่อนแมวเมา (คลิกขวาดูเมนู)');
  rebuildTrayMenu();
  tray.on('click', () => {
    if (!mainWindow || mainWindow.isDestroyed()) {
      createWindow();
      return;
    }
    if (mainWindow.isVisible()) {
      hideWindowToTray();
    } else {
      showWindowClean();
    }
  });
}

ipcMain.handle('catnip:set-expanded', (_event, expand) => {
  if (!mainWindow || mainWindow.isDestroyed()) return false;
  const wasExpanded = isExpanded;
  const nextExpanded = Boolean(expand);
  const [curX, curY] = mainWindow.getPosition();

  if (nextExpanded) {
    // Snapshot exact floating cat coordinates BEFORE expanding & clamping the big panel!
    if (!wasExpanded) {
      savedBubblePos = { x: curX, y: curY };
      saveWindowPrefs({ bubbleX: curX, bubbleY: curY });
    }
    isExpanded = true;
    const clamped = clampPositionToWorkArea(curX, curY, PANEL_SIZE);
    applyLockedWindowBounds(clamped.x, clamped.y, PANEL_SIZE);
  } else {
    isExpanded = false;
    // Restore the floating cat right back to its exact pre-expand position!
    const targetPos = savedBubblePos
      ? clampPositionToWorkArea(savedBubblePos.x, savedBubblePos.y, BUBBLE_SIZE)
      : clampPositionToWorkArea(curX, curY, BUBBLE_SIZE);
    applyLockedWindowBounds(targetPos.x, targetPos.y, BUBBLE_SIZE);
  }
  return isExpanded;
});

ipcMain.handle('catnip:hide-to-tray', () => hideWindowToTray());
ipcMain.handle('catnip:get-skip-taskbar', () => readWindowPrefs().skipTaskbar);
ipcMain.handle('catnip:set-skip-taskbar', (_event, enabled) => applySkipTaskbar(enabled));

ipcMain.handle('catnip:move-by', (_event, dx, dy) => {
  if (!mainWindow || mainWindow.isDestroyed()) return;
  const rdx = Math.round(Number(dx) || 0);
  const rdy = Math.round(Number(dy) || 0);
  if (rdx === 0 && rdy === 0) return;
  const [x, y] = mainWindow.getPosition();
  const nextX = x + rdx;
  const nextY = y + rdy;
  const lockedSize = isExpanded ? PANEL_SIZE : BUBBLE_SIZE;
  applyLockedWindowBounds(nextX, nextY, lockedSize);
  if (!isExpanded) {
    schedulePersistBubblePos(nextX, nextY);
  }
});

ipcMain.handle('catnip:get-auto-start', () => readWindowPrefs().autoStart);
ipcMain.handle('catnip:set-auto-start', (_event, enabled) => applyAutoStart(enabled));

ipcMain.handle('catnip:open-external', (_event, url) => {
  if (typeof url === 'string' && (url.startsWith('https://') || url.startsWith('http://'))) {
    shell.openExternal(url);
  }
});

ipcMain.handle('catnip:load-state', () => {
  try {
    const file = getStorePath();
    if (fs.existsSync(file)) {
      return fs.readFileSync(file, 'utf8');
    }
  } catch (_) {}
  return null;
});

ipcMain.handle('catnip:save-state', (_event, serialized) => {
  try {
    fs.writeFileSync(getStorePath(), String(serialized), 'utf8');
    return true;
  } catch (_) {
    return false;
  }
});

ipcMain.handle('catnip:probe-local-cli', () => {
  return new Promise((resolve) => {
    exec('agy --version && android info', { timeout: 3500 }, (err, stdout, stderr) => {
      resolve({
        ok: !err,
        output: (stdout || stderr || '').trim().slice(0, 600)
      });
    });
  });
});

ipcMain.handle('catnip:stop-windows-mic', () => {
  if (activeMicProc) {
    try { activeMicProc.kill(); } catch (_) {}
    activeMicProc = null;
  }
  return true;
});

ipcMain.handle('catnip:listen-windows-mic', async () => {
  if (process.platform !== 'win32') {
    return { ok: false, reason: 'not_windows' };
  }
  const psScript = `
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Stop'

try {
  Add-Type -AssemblyName System.Speech
  $installed = [System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers()
  if ($installed.Count -gt 0) {
    $recInfo = $installed | Where-Object { $_.Culture.Name -like 'th*' } | Select-Object -First 1
    if (-not $recInfo) { $recInfo = $installed[0] }
    $engine = New-Object System.Speech.Recognition.SpeechRecognitionEngine($recInfo)
    $engine.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
    $engine.SetInputToDefaultAudioDevice()
    $engine.InitialSilenceTimeout = [TimeSpan]::FromSeconds(5)
    $engine.BabbleTimeout = [TimeSpan]::FromSeconds(4)
    $engine.EndSilenceTimeout = [TimeSpan]::FromMilliseconds(900)
    $res = $engine.Recognize([TimeSpan]::FromSeconds(9))
    $engine.Dispose()
    if ($res -and $res.Text) {
      Write-Output ("OK:" + $res.Text.Trim())
      exit 0
    } else {
      Write-Output "EMPTY"
      exit 0
    }
  }
} catch {}
Write-Output "NO_ENGINE"
`;
  const res = await runPowerShellEncoded(psScript, 13000);
  const line = (res.stdout || '').split(/\r?\n/).find((l) => l.startsWith('OK:') || l === 'EMPTY' || l === 'NO_ENGINE') || '';
  if (line.startsWith('OK:')) {
    return { ok: true, transcript: line.slice(3).trim(), engine: 'sapi' };
  }
  if (line === 'EMPTY') {
    return { ok: false, reason: 'no_speech' };
  }
  return { ok: false, reason: 'no_sapi_engine' };
});

ipcMain.handle('catnip:trigger-win-voice-typing', async () => {
  if (process.platform !== 'win32') return false;
  showWindowClean();
  const psScript = `
Add-Type @"
using System;
using System.Runtime.InteropServices;
public class WinVoiceHotkey {
  [DllImport("user32.dll")]
  public static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);
  public const byte VK_LWIN = 0x5B;
  public const byte VK_H = 0x48;
  public const uint KEYEVENTF_KEYUP = 0x0002;
  public static void Trigger() {
    keybd_event(VK_LWIN, 0, 0, UIntPtr.Zero);
    keybd_event(VK_H, 0, 0, UIntPtr.Zero);
    System.Threading.Thread.Sleep(45);
    keybd_event(VK_H, 0, KEYEVENTF_KEYUP, UIntPtr.Zero);
    keybd_event(VK_LWIN, 0, KEYEVENTF_KEYUP, UIntPtr.Zero);
  }
}
"@
[WinVoiceHotkey]::Trigger()
`;
  const res = await runPowerShellEncoded(psScript, 4000);
  return res.ok;
});

ipcMain.handle('catnip:transcribe-audio-gemini', async (_event, payload) => {
  const apiKey = String(payload?.apiKey || '').trim();
  const mimeType = String(payload?.mimeType || 'audio/webm').split(';')[0];
  const base64Audio = String(payload?.base64Audio || '');
  if (!apiKey || !base64Audio) {
    return { ok: false, reason: 'missing_key_or_audio' };
  }

  const body = JSON.stringify({
    contents: [
      {
        parts: [
          {
            text: 'ถอดเสียงคำพูดจากไฟล์เสียงนี้เป็นข้อความภาษาไทยหรืออังกฤษตามที่พูดจริง ตอบเฉพาะข้อความที่ผู้พูดพูดเท่านั้น ห้ามใส่คำอธิบายเพิ่มเติม'
          },
          {
            inline_data: {
              mime_type: mimeType,
              data: base64Audio
            }
          }
        ]
      }
    ]
  });

  return new Promise((resolve) => {
    const req = https.request(
      {
        hostname: 'generativelanguage.googleapis.com',
        path: `/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`,
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Content-Length': Buffer.byteLength(body)
        },
        timeout: 15000
      },
      (res) => {
        let chunks = '';
        res.on('data', (d) => { chunks += d; });
        res.on('end', () => {
          try {
            const parsed = JSON.parse(chunks);
            const text = parsed?.candidates?.[0]?.content?.parts?.[0]?.text?.trim();
            if (text) resolve({ ok: true, transcript: text, engine: 'gemini' });
            else resolve({ ok: false, reason: parsed?.error?.message || 'empty_response' });
          } catch (e) {
            resolve({ ok: false, reason: 'parse_error' });
          }
        });
      }
    );
    req.on('error', (err) => resolve({ ok: false, reason: err.message }));
    req.on('timeout', () => {
      req.destroy();
      resolve({ ok: false, reason: 'timeout' });
    });
    req.write(body);
    req.end();
  });
});

function getLiveTelemetryPath() {
  return path.join(REAL_USER_DATA_DIR, 'live-telemetry.json');
}

function findExtensionFolder() {
  const candidates = [
    path.join(path.dirname(process.execPath), 'chrome-extension'),
    path.join(process.resourcesPath || '', 'chrome-extension'),
    path.join(__dirname, 'chrome-extension')
  ];
  for (const p of candidates) {
    try {
      if (p && fs.existsSync(p) && fs.statSync(p).isDirectory()) return p;
    } catch (_) {}
  }
  return null;
}

function sendLiveSyncPayload(payload) {
  if (mainWindow && !mainWindow.isDestroyed()) {
    try {
      mainWindow.webContents.send('catnip:live-sync-data', payload);
    } catch (_) {}
  }
}

function looksLikeGoogleQuotaText(txt) {
  if (!txt || txt.length < 15 || txt.length > 40000) return false;
  return /(ai credits|credits remaining|credit|quota|weekly limit|5h limit|5-hour limit|%\s*left|gemini|antigravity|notebooklm|flow|whisk|veo|resets in|reached your limit|429|resource_exhausted|เหลือ|โควต้า|รีเซ็ต)/i.test(txt);
}

function armClipboardSync(durationMs = 300000) {
  clipboardWatchUntil = Date.now() + durationMs;
  try {
    lastClipboardText = clipboard.readText() || '';
  } catch (_) {
    lastClipboardText = '';
  }
  if (!clipboardTimer) {
    clipboardTimer = setInterval(() => {
      if (Date.now() > clipboardWatchUntil) {
        clearInterval(clipboardTimer);
        clipboardTimer = null;
        return;
      }
      try {
        const txt = (clipboard.readText() || '').trim();
        if (txt && txt !== lastClipboardText) {
          lastClipboardText = txt;
          if (looksLikeGoogleQuotaText(txt)) {
            sendLiveSyncPayload({
              source: 'clipboard_browser',
              sourceLabel: '🟢 Real Browser Clipboard Sync',
              url: 'https://one.google.com/ai/activity',
              text: txt.slice(0, 18000),
              timestamp: Date.now()
            });
          }
        }
      } catch (_) {}
    }, 1200);
  }
  return { armedUntil: clipboardWatchUntil };
}

function startBrowserSyncBridge() {
  if (browserSyncServer) return;
  try {
    browserSyncServer = http.createServer((req, res) => {
      res.setHeader('Access-Control-Allow-Origin', '*');
      res.setHeader('Access-Control-Allow-Methods', 'GET, POST, OPTIONS');
      res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
      res.setHeader('Access-Control-Allow-Private-Network', 'true');

      if (req.method === 'OPTIONS') {
        res.writeHead(204);
        res.end();
        return;
      }

      if (req.method === 'GET' && (req.url === '/health' || req.url === '/')) {
        res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
        res.end(
          JSON.stringify({
            ok: true,
            app: 'catnip-quota-jar',
            version: '1.8.2',
            pct: liveTraySummary.pct,
            lastExtensionSyncAt
          })
        );
        return;
      }

      if (req.method === 'POST' && req.url === '/sync') {
        let body = '';
        let tooLarge = false;
        req.on('data', (chunk) => {
          body += chunk;
          if (body.length > 65536) {
            tooLarge = true;
            req.destroy();
          }
        });
        req.on('end', () => {
          if (tooLarge) return;
          try {
            const parsed = JSON.parse(body || '{}');
            const text = String(parsed.text || '').trim().slice(0, 18000);
            const url = String(parsed.url || 'https://one.google.com/ai/activity').slice(0, 500);
            const sourceLabel = String(parsed.sourceLabel || '🟢 Chrome/Edge Live Extension').slice(0, 80);
            if (text.length >= 10) {
              lastExtensionSyncAt = Date.now();
              sendLiveSyncPayload({
                source: 'chrome_extension',
                sourceLabel,
                url,
                text,
                timestamp: lastExtensionSyncAt
              });
            }
            res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
            res.end(JSON.stringify({ ok: true, receivedAt: lastExtensionSyncAt || Date.now(), pct: liveTraySummary.pct }));
          } catch (_) {
            res.writeHead(400, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ ok: false, error: 'invalid_json' }));
          }
        });
        return;
      }

      res.writeHead(404, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ ok: false, error: 'not_found' }));
    });

    browserSyncServer.on('error', () => {
      // If port 47821 is busy, fail silently without crashing the app
      browserSyncServer = null;
    });

    // Strictly loopback 127.0.0.1 only — never exposed on LAN and avoids Windows Firewall prompts
    browserSyncServer.listen(browserSyncPort, '127.0.0.1');
  } catch (_) {
    browserSyncServer = null;
  }
}

function openRealBrowserSync(startUrl) {
  const targetUrl =
    typeof startUrl === 'string' && startUrl.startsWith('https://')
      ? startUrl
      : 'https://one.google.com/ai/activity';
  armClipboardSync(300000);
  try {
    shell.openExternal(targetUrl);
  } catch (_) {}
  return { ok: true, targetUrl, clipboardArmed: true, bridgePort: browserSyncPort };
}

function openGoogleSyncWindow(startUrl) {
  // Google blocks sign-in inside embedded Electron WebViews ("This browser or app may not be secure").
  // Always open in the user's real Chrome / Edge browser with Smart Clipboard + Extension Live Bridge!
  return openRealBrowserSync(startUrl);
}

function getBrowserSyncStatus() {
  const extensionDir = findExtensionFolder();
  const extensionConnected = lastExtensionSyncAt > 0 && Date.now() - lastExtensionSyncAt < 30 * 60 * 1000;
  return {
    bridgeRunning: Boolean(browserSyncServer),
    bridgePort: browserSyncPort,
    extensionConnected,
    lastExtensionSyncAt,
    clipboardWatchActive: Date.now() < clipboardWatchUntil,
    extensionDir: extensionDir || ''
  };
}

function probeGeminiApiLive(apiKey) {
  const key = String(apiKey || '').trim();
  if (!key) return Promise.resolve(null);
  const started = Date.now();
  return new Promise((resolve) => {
    const req = https.request(
      {
        hostname: 'generativelanguage.googleapis.com',
        path: `/v1beta/models?pageSize=1&key=${encodeURIComponent(key)}`,
        method: 'GET',
        timeout: 8000
      },
      (res) => {
        let chunks = '';
        res.on('data', (d) => { chunks += d; });
        res.on('end', () => {
          const latencyMs = Date.now() - started;
          const status = res.statusCode || 0;
          resolve({
            ok: status >= 200 && status < 300,
            status,
            exhausted: status === 429 || /RESOURCE_EXHAUSTED/i.test(chunks),
            latencyMs
          });
        });
      }
    );
    req.on('error', (err) => resolve({ ok: false, status: 0, exhausted: false, error: err.message }));
    req.on('timeout', () => {
      req.destroy();
      resolve({ ok: false, status: 0, exhausted: false, error: 'timeout' });
    });
    req.end();
  });
}

function readTailSafe(filePath, maxBytes = 65536) {
  try {
    const st = fs.statSync(filePath);
    const size = st.size;
    const start = Math.max(0, size - maxBytes);
    const fd = fs.openSync(filePath, 'r');
    const buf = Buffer.alloc(size - start);
    fs.readSync(fd, buf, 0, buf.length, start);
    fs.closeSync(fd);
    return buf.toString('utf8');
  } catch (_) {
    return '';
  }
}

function scanLocalTelemetry() {
  const result = {
    rawTexts: [],
    androidStudioCallsToday: null,
    androidStudio429: false,
    sources: []
  };

  // 1. Live Telemetry JSON bridge file (%APPDATA%/catnip-quota-windows/live-telemetry.json)
  try {
    const bridgePath = getLiveTelemetryPath();
    if (fs.existsSync(bridgePath)) {
      const raw = fs.readFileSync(bridgePath, 'utf8').trim();
      if (raw) {
        result.rawTexts.push({ url: 'local://telemetry', text: raw });
        result.sources.push('Live Bridge JSON');
      }
    }
  } catch (_) {}

  // 2. Android Studio Gemini log scan (%LOCALAPPDATA%/Google/AndroidStudio*/log/idea.log)
  try {
    const localAppData = process.env.LOCALAPPDATA || '';
    const googleDir = path.join(localAppData, 'Google');
    if (localAppData && fs.existsSync(googleDir)) {
      const dirs = fs.readdirSync(googleDir).filter((d) => d.startsWith('AndroidStudio'));
      let bestLog = null;
      let bestMtime = 0;
      for (const d of dirs) {
        const logPath = path.join(googleDir, d, 'log', 'idea.log');
        if (fs.existsSync(logPath)) {
          const mt = fs.statSync(logPath).mtimeMs;
          if (mt > bestMtime) {
            bestMtime = mt;
            bestLog = logPath;
          }
        }
      }
      if (bestLog) {
        const tail = readTailSafe(bestLog, 96 * 1024);
        const todayStr = new Date().toISOString().slice(0, 10);
        const lines = tail.split(/\r?\n/).filter((l) => l.includes(todayStr));
        const geminiHits = lines.filter((l) => /studiobot|aida|gemini|mlkit\.llm/i.test(l)).length;
        const hit429 = lines.some((l) => /studiobot|aida|gemini/i.test(l) && /429|RESOURCE_EXHAUSTED|quota/i.test(l));
        if (geminiHits > 0 || hit429) {
          result.androidStudioCallsToday = geminiHits;
          result.androidStudio429 = hit429;
          result.sources.push('Android Studio Log');
        }
      }
    }
  } catch (_) {}

  // 3. Local Antigravity / Gemini CLI recent status files in ~/.gemini
  try {
    const gemDir = path.join(os.homedir(), '.gemini');
    if (fs.existsSync(gemDir)) {
      const candidates = ['quota.json', 'usage.json', 'telemetry.json', 'antigravity-usage.json'];
      for (const name of candidates) {
        const p = path.join(gemDir, name);
        if (fs.existsSync(p)) {
          const raw = fs.readFileSync(p, 'utf8').slice(0, 8000);
          if (raw) {
            result.rawTexts.push({ url: 'https://antigravity.google/local', text: raw });
            result.sources.push('Local ~/.gemini/' + name);
          }
        }
      }
    }
  } catch (_) {}

  return result;
}

function startTelemetryFileWatcher() {
  try {
    const dir = app.getPath('userData');
    if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
    telemetryWatcher = fs.watch(dir, { persistent: false }, (_eventType, filename) => {
      if (filename === 'live-telemetry.json') {
        try {
          const raw = fs.readFileSync(getLiveTelemetryPath(), 'utf8').trim();
          if (raw) {
            sendLiveSyncPayload({
              source: 'local_file',
              sourceLabel: '🟢 Live Telemetry File',
              url: 'local://telemetry',
              text: raw,
              timestamp: Date.now()
            });
          }
        } catch (_) {}
      }
    });
  } catch (_) {}
}

ipcMain.handle('catnip:update-tray-status', (_event, info) => {
  const pct = typeof info?.pct === 'number' ? Math.round(info.pct) : liveTraySummary.pct;
  const label = String(info?.label || '');
  const syncedLabel = String(info?.syncedLabel || '');
  liveTraySummary = { pct, label, syncedLabel };
  if (tray && !tray.isDestroyed()) {
    const tip = `Catnip Quota: ${pct}%${label ? ' • ' + label : ''}${syncedLabel ? ' (' + syncedLabel + ')' : ''}`;
    tray.setToolTip(tip.slice(0, 127));
    rebuildTrayMenu();
  }
  return true;
});

ipcMain.handle('catnip:open-google-sync', (_event, url) => openRealBrowserSync(url));

ipcMain.handle('catnip:get-browser-sync-status', () => getBrowserSyncStatus());

ipcMain.handle('catnip:open-extension-folder', async () => {
  const dir = findExtensionFolder();
  if (!dir) return { ok: false, error: 'ไม่พบโฟลเดอร์ chrome-extension' };
  const errMsg = await shell.openPath(dir);
  return { ok: !errMsg, path: dir, error: errMsg || '' };
});

ipcMain.handle('catnip:arm-clipboard-sync', (_event, durationMs) => {
  return armClipboardSync(typeof durationMs === 'number' && durationMs > 0 ? durationMs : 300000);
});

ipcMain.handle('catnip:sync-clipboard-now', () => {
  try {
    const txt = (clipboard.readText() || '').trim();
    if (!txt) return { ok: false, reason: 'empty' };
    lastClipboardText = txt;
    return { ok: true, text: txt.slice(0, 18000) };
  } catch (e) {
    return { ok: false, reason: e.message || 'clipboard_error' };
  }
});

ipcMain.handle('catnip:google-session-status', async () => {
  const st = getBrowserSyncStatus();
  return { signedIn: st.extensionConnected, ...st };
});

function findAgyBinary() {
  const candidates = [];
  if (process.platform === 'win32') {
    const localApp = process.env.LOCALAPPDATA || '';
    const userProf = process.env.USERPROFILE || os.homedir();
    if (localApp) {
      candidates.push(
        path.join(localApp, 'Programs', 'antigravity', 'agy.exe'),
        path.join(localApp, 'Antigravity', 'agy.exe'),
        path.join(localApp, 'Google', 'Antigravity', 'agy.exe')
      );
    }
    if (userProf) {
      candidates.push(
        path.join(userProf, '.local', 'bin', 'agy.exe'),
        path.join(userProf, '.antigravity', 'bin', 'agy.exe'),
        path.join(userProf, '.gemini', 'bin', 'agy.exe')
      );
    }
  }
  for (const p of candidates) {
    try {
      if (p && fs.existsSync(p) && fs.statSync(p).isFile()) return p;
    } catch (_) {}
  }
  return 'agy';
}

function runAgyUsageLive() {
  const bin = findAgyBinary();
  const runCmd = (args) =>
    new Promise((resolve) => {
      execFile(
        bin,
        args,
        { timeout: 15000, windowsHide: true, encoding: 'utf8', maxBuffer: 512 * 1024 },
        (err, stdout, stderr) => {
          const out = String(stdout || '').trim();
          const errOut = String(stderr || '').trim();
          resolve({ ok: !err && out.length > 0, stdout: out, stderr: errOut });
        }
      );
    });

  return (async () => {
    // Official Antigravity CLI command: `agy usage --json` (emits 5h + weekly Gemini & Claude/GPT quotas + reset timers!)
    const rJson = await runCmd(['usage', '--json']);
    if (rJson.ok && rJson.stdout.length > 5) {
      return { ok: true, format: 'json', text: rJson.stdout };
    }
    // Fallback to human-readable table `agy usage`
    const rText = await runCmd(['usage']);
    if (rText.ok && rText.stdout.length > 5) {
      return { ok: true, format: 'text', text: rText.stdout };
    }
    // Fallback to `agy -p "/usage" --output-format json`
    const rPrint = await runCmd(['-p', '/usage', '--output-format', 'json']);
    if (rPrint.ok && rPrint.stdout.length > 5) {
      return { ok: true, format: 'json', text: rPrint.stdout };
    }
    return { ok: false, format: 'none', text: '' };
  })();
}

function getLocalLanIps() {
  const ips = [];
  try {
    const ifaces = os.networkInterfaces();
    for (const list of Object.values(ifaces)) {
      for (const info of list || []) {
        if (info && info.family === 'IPv4' && !info.internal && info.address) {
          ips.push(info.address);
        }
      }
    }
  } catch (_) {}
  return ips;
}

function stopLanSyncServer() {
  if (lanSyncServer) {
    try { lanSyncServer.close(); } catch (_) {}
    lanSyncServer = null;
  }
}

function startLanSyncServer() {
  stopLanSyncServer();
  const prefs = readWindowPrefs();
  if (!prefs.lanSyncEnabled) return false;
  try {
    lanSyncServer = http.createServer((req, res) => {
      res.setHeader('Access-Control-Allow-Origin', '*');
      res.setHeader('Content-Type', 'application/json; charset=utf-8');
      const reqUrl = String(req.url || '/');
      if (prefs.lanSyncToken) {
        const authHdr = String(req.headers.authorization || '');
        const tokenOk = authHdr === `Bearer ${prefs.lanSyncToken}` || reqUrl.includes(`token=${encodeURIComponent(prefs.lanSyncToken)}`);
        if (!tokenOk) {
          res.writeHead(401);
          res.end(JSON.stringify({ ok: false, error: 'unauthorized' }));
          return;
        }
      }
      if (req.method === 'GET' && (reqUrl.startsWith('/quota.json') || reqUrl === '/health')) {
        if (reqUrl === '/health') {
          res.writeHead(200);
          res.end(JSON.stringify({ ok: true, service: 'catnip-lan-bridge', version: app.getVersion(), updatedAt: Date.now() }));
          return;
        }
        const payload = lastQuotaSnapshotJson || {
          ok: true,
          version: app.getVersion(),
          generatedAt: new Date().toISOString(),
          agy: null,
          gcp: null,
          note: 'No snapshot pushed yet from renderer'
        };
        res.writeHead(200);
        res.end(JSON.stringify(payload, null, 2));
        return;
      }
      res.writeHead(404);
      res.end(JSON.stringify({ ok: false, error: 'not_found' }));
    });
    lanSyncServer.on('error', () => { lanSyncServer = null; });
    lanSyncServer.listen(lanSyncPort, '0.0.0.0');
    return true;
  } catch (_) {
    lanSyncServer = null;
    return false;
  }
}

function getLanSyncStatus() {
  const prefs = readWindowPrefs();
  const ips = getLocalLanIps();
  return {
    enabled: Boolean(prefs.lanSyncEnabled),
    running: Boolean(lanSyncServer),
    port: lanSyncPort,
    hasToken: Boolean(prefs.lanSyncToken),
    token: prefs.lanSyncToken || '',
    urls: ips.map((ip) => `http://${ip}:${lanSyncPort}/quota.json`)
  };
}

function runExecCmd(cmd, args, timeoutMs = 15000) {
  return new Promise((resolve) => {
    execFile(cmd, args, { timeout: timeoutMs, windowsHide: true, encoding: 'utf8', maxBuffer: 1024 * 1024 }, (err, stdout, stderr) => {
      resolve({ ok: !err, stdout: String(stdout || '').trim(), stderr: String(stderr || '').trim() });
    });
  });
}

async function detectGcpProject(explicitProject) {
  if (explicitProject && String(explicitProject).trim()) return String(explicitProject).trim();
  for (const k of ['GOOGLE_CLOUD_PROJECT', 'GCLOUD_PROJECT', 'GCP_PROJECT', 'GCP_PROJECT_ID']) {
    if (process.env[k] && process.env[k].trim()) return process.env[k].trim();
  }
  const r = await runExecCmd(process.platform === 'win32' ? 'gcloud.cmd' : 'gcloud', ['config', 'get-value', 'project'], 10000);
  if (r.ok && r.stdout && r.stdout !== '(unset)') return r.stdout.split(/\r?\n/)[0].trim();
  return '';
}

async function getGcpAccessToken(explicitToken) {
  if (explicitToken && String(explicitToken).trim()) return String(explicitToken).trim();
  const gBin = process.platform === 'win32' ? 'gcloud.cmd' : 'gcloud';
  for (const args of [['auth', 'application-default', 'print-access-token'], ['auth', 'print-access-token']]) {
    const r = await runExecCmd(gBin, args, 15000);
    if (r.ok && r.stdout) return r.stdout.split(/\r?\n/)[0].trim();
  }
  return '';
}

function httpsGetJson(fullUrl, bearerToken, timeoutMs = 20000) {
  return new Promise((resolve, reject) => {
    const parsed = new URL(fullUrl);
    const req = https.request(
      {
        hostname: parsed.hostname,
        path: parsed.pathname + parsed.search,
        method: 'GET',
        timeout: timeoutMs,
        headers: {
          Authorization: `Bearer ${bearerToken}`,
          Accept: 'application/json'
        }
      },
      (res) => {
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => {
          const text = Buffer.concat(chunks).toString('utf8');
          if ((res.statusCode || 0) >= 200 && (res.statusCode || 0) < 300) {
            try { resolve(JSON.parse(text)); } catch (e) { reject(e); }
          } else {
            reject(new Error(`HTTP ${res.statusCode}: ${text.slice(0, 140)}`));
          }
        });
      }
    );
    req.on('error', reject);
    req.on('timeout', () => { req.destroy(); reject(new Error('timeout')); });
    req.end();
  });
}

async function queryMonitoringSeries(projectId, token, metricFilter, minutes, alignmentPeriod = '60s', aligner = 'ALIGN_SUM') {
  const end = new Date();
  const start = new Date(end.getTime() - minutes * 60 * 1000);
  const params = new URLSearchParams({
    filter: metricFilter,
    'interval.startTime': start.toISOString(),
    'interval.endTime': end.toISOString(),
    'aggregation.alignmentPeriod': alignmentPeriod,
    'aggregation.perSeriesAligner': aligner,
    pageSize: '200'
  });
  const baseUrl = `https://monitoring.googleapis.com/v3/projects/${encodeURIComponent(projectId)}/timeSeries?${params.toString()}`;
  const out = [];
  let nextToken = '';
  for (let page = 0; page < 4; page++) {
    const url = nextToken ? `${baseUrl}&pageToken=${encodeURIComponent(nextToken)}` : baseUrl;
    const payload = await httpsGetJson(url, token);
    if (Array.isArray(payload.timeSeries)) out.push(...payload.timeSeries);
    nextToken = payload.nextPageToken || '';
    if (!nextToken) break;
  }
  return out;
}

function pointValue(pt) {
  const v = pt && pt.value ? pt.value : {};
  if (typeof v.doubleValue === 'number') return v.doubleValue;
  if (v.int64Value !== undefined) return Number(v.int64Value) || 0;
  return null;
}

async function fetchGcpMonitoringLive(opts = {}) {
  const prefs = readWindowPrefs();
  const projectId = await detectGcpProject(opts.gcpProjectId || prefs.gcpProjectId);
  if (!projectId) {
    return { status: 'unavailable', projectId: '', error: 'ยังไม่ได้ตั้งค่า GCP Project ID', quotas: [], tokens: [] };
  }
  const token = await getGcpAccessToken(opts.gcpAccessToken || prefs.gcpAccessToken);
  if (!token) {
    return { status: 'unavailable', projectId, error: 'ไม่พบ GCP Access Token (ใส่ Token หรือรัน gcloud auth application-default login)', quotas: [], tokens: [] };
  }
  const minutes = Math.max(5, Number(opts.gcpWindowMinutes || prefs.gcpWindowMinutes || 60));
  const services = [
    { label: 'Vertex AI', service: 'aiplatform.googleapis.com' },
    { label: 'Gemini API (GCP)', service: 'generativelanguage.googleapis.com' }
  ];
  const quotas = [];
  const tokens = [];
  const errors = [];

  for (const { label, service } of services) {
    try {
      const usageFilter = `metric.type="serviceruntime.googleapis.com/quota/rate/net_usage" AND resource.type="consumer_quota" AND resource.labels.service="${service}"`;
      const limitFilter = `metric.type="serviceruntime.googleapis.com/quota/limit" AND resource.type="consumer_quota" AND resource.labels.service="${service}"`;
      const usageSeries = await queryMonitoringSeries(projectId, token, usageFilter, minutes, '60s', 'ALIGN_SUM');
      const limitSeries = await queryMonitoringSeries(projectId, token, limitFilter, Math.max(minutes, 1440), '3600s', 'ALIGN_MAX');

      const limitMap = new Map();
      for (const ts of limitSeries) {
        const key = `${ts.metric?.labels?.quota_metric || ''}|${ts.resource?.labels?.location || 'global'}`;
        const val = ts.points?.[0] ? pointValue(ts.points[0]) : null;
        if (val !== null && val > 0) {
          if (!limitMap.has(key) || val < limitMap.get(key)) limitMap.set(key, val);
        }
      }

      for (const ts of usageSeries) {
        const qm = ts.metric?.labels?.quota_metric || 'unknown';
        const loc = ts.resource?.labels?.location || 'global';
        const pts = Array.isArray(ts.points) ? ts.points : [];
        const latest = pts[0] ? (pointValue(pts[0]) || 0) : 0;
        let peak = 0;
        for (const p of pts) {
          const pv = pointValue(p) || 0;
          if (pv > peak) peak = pv;
        }
        const limitVal = limitMap.get(`${qm}|${loc}`) ?? null;
        const pctUsed = limitVal && limitVal > 0 ? Math.round((peak / limitVal) * 1000) / 10 : null;
        quotas.push({
          serviceLabel: label,
          service,
          metric: qm.replace(`${service}/`, ''),
          location: loc,
          latestRpm: latest,
          peakRpm: peak,
          limit: limitVal,
          pctUsed
        });
      }
    } catch (e) {
      errors.push(`${label}: ${e.message || 'error'}`);
    }
  }

  try {
    const tokenSeries = await queryMonitoringSeries(
      projectId,
      token,
      'metric.type="aiplatform.googleapis.com/publisher/online_serving/token_count"',
      minutes,
      '60s',
      'ALIGN_SUM'
    );
    const agg = new Map();
    for (const ts of tokenSeries) {
      const model = ts.resource?.labels?.model_user_id || ts.metric?.labels?.model_id || 'unknown';
      const loc = ts.resource?.labels?.location || 'global';
      const tType = ts.metric?.labels?.type || 'total';
      const key = `${model}|${loc}|${tType}`;
      let sum = 0;
      for (const p of ts.points || []) sum += pointValue(p) || 0;
      agg.set(key, (agg.get(key) || 0) + sum);
    }
    for (const [k, total] of agg.entries()) {
      const [model, location, type] = k.split('|');
      tokens.push({ model, location, type, tokens: Math.round(total) });
    }
    tokens.sort((a, b) => b.tokens - a.tokens);
  } catch (e) {
    if (!String(e.message || '').includes('HTTP 404')) {
      errors.push(`Vertex tokens: ${e.message || 'error'}`);
    }
  }

  quotas.sort((a, b) => ((b.pctUsed ?? -1) - (a.pctUsed ?? -1)) || (b.peakRpm - a.peakRpm));
  return {
    status: errors.length === 0 || quotas.length > 0 || tokens.length > 0 ? 'ok' : 'error',
    projectId,
    windowMinutes: minutes,
    error: errors.length ? errors.join('; ') : null,
    quotas,
    tokens
  };
}

ipcMain.handle('catnip:sync-live-now', async (_event, opts) => {
  const apiKey = String(opts?.apiKey || '').trim();
  const local = scanLocalTelemetry();
  const bridgeSt = getBrowserSyncStatus();
  const rawTexts = [...local.rawTexts];
  const sources = [...local.sources];

  if (bridgeSt.extensionConnected) {
    sources.push('Chrome/Edge Live Extension');
  }

  // Probe Gemini API live (free metadata check) when key is present
  const apiProbe = apiKey ? await probeGeminiApiLive(apiKey) : null;
  if (apiProbe) {
    sources.push(apiProbe.ok ? `Gemini API (${apiProbe.latencyMs}ms)` : `Gemini API (HTTP ${apiProbe.status || 'ERR'})`);
  }

  // Official Antigravity CLI live quota sync (`agy usage --json`)!
  const agyLive = await runAgyUsageLive();
  if (agyLive.ok && agyLive.text) {
    rawTexts.push({ url: 'cli://agy-usage-json', text: agyLive.text });
    sources.push('agy usage (Live CLI)');
  }

  // Official Google Cloud Monitoring API v3 (Vertex AI & Gemini API real RPM/TPM + Tokens)!
  let gcpMonitoring = null;
  try {
    const gcp = await fetchGcpMonitoringLive({
      gcpProjectId: opts?.gcpProjectId,
      gcpAccessToken: opts?.gcpAccessToken,
      gcpWindowMinutes: opts?.gcpWindowMinutes
    });
    if (gcp && gcp.status === 'ok') {
      gcpMonitoring = gcp;
      sources.push(`GCP Monitoring (${gcp.projectId})`);
    } else if (opts?.gcpProjectId) {
      gcpMonitoring = gcp;
    }
  } catch (_) {}

  return {
    ok: true,
    syncedAt: Date.now(),
    signedIn: bridgeSt.extensionConnected || agyLive.ok || (gcpMonitoring && gcpMonitoring.status === 'ok'),
    agyCliSynced: agyLive.ok,
    bridgeStatus: bridgeSt,
    lanStatus: getLanSyncStatus(),
    sources,
    rawTexts,
    apiProbe,
    gcpMonitoring,
    androidStudioCallsToday: local.androidStudioCallsToday,
    androidStudio429: local.androidStudio429
  };
});

ipcMain.handle('catnip:get-lan-sync-status', () => getLanSyncStatus());
ipcMain.handle('catnip:set-lan-sync', (_event, opts) => {
  const patch = {};
  if (typeof opts?.enabled === 'boolean') patch.lanSyncEnabled = opts.enabled;
  if (typeof opts?.token === 'string') patch.lanSyncToken = opts.token.trim();
  saveWindowPrefs(patch);
  if (patch.lanSyncEnabled === false) stopLanSyncServer();
  else startLanSyncServer();
  return getLanSyncStatus();
});
ipcMain.handle('catnip:push-lan-snapshot', (_event, snapshot) => {
  if (snapshot && typeof snapshot === 'object') {
    lastQuotaSnapshotJson = {
      ...snapshot,
      version: app.getVersion(),
      generatedAt: new Date().toISOString()
    };
  }
  return true;
});
ipcMain.handle('catnip:get-gcp-prefs', () => {
  const p = readWindowPrefs();
  return {
    gcpProjectId: p.gcpProjectId || '',
    gcpAccessToken: p.gcpAccessToken || '',
    gcpWindowMinutes: p.gcpWindowMinutes || 60
  };
});
ipcMain.handle('catnip:set-gcp-prefs', (_event, partial) => {
  const patch = {};
  if (typeof partial?.gcpProjectId === 'string') patch.gcpProjectId = partial.gcpProjectId.trim();
  if (typeof partial?.gcpAccessToken === 'string') patch.gcpAccessToken = partial.gcpAccessToken.trim();
  if (typeof partial?.gcpWindowMinutes === 'number' && partial.gcpWindowMinutes >= 5) {
    patch.gcpWindowMinutes = Math.round(partial.gcpWindowMinutes);
  }
  const next = saveWindowPrefs(patch);
  return {
    gcpProjectId: next.gcpProjectId,
    gcpAccessToken: next.gcpAccessToken,
    gcpWindowMinutes: next.gcpWindowMinutes
  };
});
ipcMain.handle('catnip:fetch-gcp-monitoring', (_event, opts) => fetchGcpMonitoringLive(opts || {}));

function findCompanionFolder() {
  const candidates = [
    path.join(path.dirname(process.execPath), 'companion'),
    path.join(process.resourcesPath || '', 'companion'),
    path.join(__dirname, 'companion')
  ];
  for (const p of candidates) {
    try {
      if (p && fs.existsSync(p) && fs.statSync(p).isDirectory()) return p;
    } catch (_) {}
  }
  return null;
}

ipcMain.handle('catnip:open-companion-folder', async () => {
  const dir = findCompanionFolder();
  if (!dir) return { ok: false, error: 'ไม่พบโฟลเดอร์ companion (Playwright script)' };
  const errMsg = await shell.openPath(dir);
  return { ok: !errMsg, path: dir, error: errMsg || '' };
});

ipcMain.handle('catnip:run-unified-json', async (_event, opts) => {
  const dir = findCompanionFolder();
  const scriptPath = dir ? path.join(dir, 'google_ai_quota_dashboard.py') : '';
  if (!scriptPath || !fs.existsSync(scriptPath)) {
    return { ok: false, error: 'ไม่พบไฟล์ google_ai_quota_dashboard.py ในโฟลเดอร์ companion' };
  }
  const pyBin = process.platform === 'win32' ? 'python' : 'python3';
  const args = [scriptPath, '--with-web', '--json', '--skip-agy', '--skip-gcp'];
  if (opts && opts.webLogin) {
    args.length = 0;
    args.push(scriptPath, '--web-login');
  }
  const res = await runExecCmd(pyBin, args, opts && opts.webLogin ? 180000 : 90000);
  if (!res.ok) {
    return {
      ok: false,
      error: res.stderr || res.stdout || 'รัน Python ไม่สำเร็จ (ตรวจว่าติดตั้ง python และ pip install playwright แล้วหรือยัง)'
    };
  }
  if (opts && opts.webLogin) {
    return { ok: true, mode: 'login', message: 'บันทึก Chrome Session เรียบร้อยแล้ว!' };
  }
  return { ok: true, mode: 'json', text: res.stdout };
});

ipcMain.handle('catnip:get-ntfy-prefs', () => {
  const p = readWindowPrefs();
  return {
    ntfyTopic: p.ntfyTopic || '',
    ntfyServer: p.ntfyServer || 'https://ntfy.sh',
    ntfyThresholdPct: p.ntfyThresholdPct || 80
  };
});

ipcMain.handle('catnip:set-ntfy-prefs', (_event, partial) => {
  const patch = {};
  if (typeof partial?.ntfyTopic === 'string') patch.ntfyTopic = partial.ntfyTopic.trim();
  if (typeof partial?.ntfyServer === 'string' && partial.ntfyServer.trim()) patch.ntfyServer = partial.ntfyServer.trim();
  if (typeof partial?.ntfyThresholdPct === 'number') patch.ntfyThresholdPct = Math.min(99, Math.max(10, Math.round(partial.ntfyThresholdPct)));
  const next = saveWindowPrefs(patch);
  return { ntfyTopic: next.ntfyTopic, ntfyServer: next.ntfyServer, ntfyThresholdPct: next.ntfyThresholdPct };
});

ipcMain.handle('catnip:send-ntfy-alert', (_event, payload) => {
  const prefs = readWindowPrefs();
  const topic = String(payload?.topic || prefs.ntfyTopic || '').trim();
  const server = String(payload?.server || prefs.ntfyServer || 'https://ntfy.sh').trim().replace(/\/+$/, '');
  if (!topic) return Promise.resolve({ ok: false, error: 'ยังไม่ได้ตั้งชื่อ ntfy Topic' });
  const title = String(payload?.title || 'Catnip Quota Alert').slice(0, 120);
  const body = String(payload?.body || 'ทดสอบแจ้งเตือนจาก Catnip Quota Jar v2.1.0').slice(0, 2000);
  return new Promise((resolve) => {
    try {
      const target = new URL(`${server}/${encodeURIComponent(topic)}`);
      const mod = target.protocol === 'http:' ? http : https;
      const buf = Buffer.from(body, 'utf8');
      const req = mod.request(
        {
          hostname: target.hostname,
          port: target.port || (target.protocol === 'http:' ? 80 : 443),
          path: target.pathname,
          method: 'POST',
          timeout: 12000,
          headers: {
            Title: title,
            Priority: 'high',
            Tags: 'warning,cat',
            'Content-Length': buf.length
          }
        },
        (res) => {
          res.resume();
          const ok = (res.statusCode || 0) >= 200 && (res.statusCode || 0) < 300;
          resolve({ ok, status: res.statusCode || 0, error: ok ? '' : `HTTP ${res.statusCode}` });
        }
      );
      req.on('error', (e) => resolve({ ok: false, error: e.message }));
      req.on('timeout', () => { req.destroy(); resolve({ ok: false, error: 'timeout' }); });
      req.write(buf);
      req.end();
    } catch (e) {
      resolve({ ok: false, error: e.message || 'invalid_url' });
    }
  });
});

function sendLockScreenAlert(payload) {
  try {
    if (!Notification.isSupported()) return false;
    const iconPath = path.join(__dirname, 'renderer', 'maewmao_credit.png');
    const n = new Notification({
      title: String(payload?.title || '🐱 Catnip Quota Jar'),
      body: String(payload?.body || 'อัปเดตสถานะโควต้า Google AI'),
      icon: fs.existsSync(iconPath) ? iconPath : undefined,
      silent: Boolean(payload?.silent)
    });
    n.on('click', () => {
      showWindowClean();
      mainWindow?.webContents.send('catnip:command', 'expand_home');
    });
    n.show();
    return true;
  } catch (_) {
    return false;
  }
}

function findBundledScrPath() {
  const candidates = [
    path.join(path.dirname(process.execPath), 'CatnipQuota.scr'),
    path.join(process.resourcesPath || '', 'CatnipQuota.scr'),
    path.join(__dirname, 'dist', 'CatnipQuota.scr'),
    path.join(__dirname, 'CatnipQuota.scr'),
    path.join(process.env.LOCALAPPDATA || '', 'CatnipQuota', 'CatnipQuota.scr')
  ];
  for (const p of candidates) {
    try {
      if (p && fs.existsSync(p) && fs.statSync(p).isFile()) return p;
    } catch (_) {}
  }
  return null;
}

function getWindowsScrStatus() {
  if (process.platform !== 'win32') {
    return Promise.resolve({ supported: false, registered: false, activePath: '', bundledPath: findBundledScrPath() });
  }
  return new Promise((resolve) => {
    exec('reg query "HKCU\\Control Panel\\Desktop" /v SCRNSAVE.EXE', { timeout: 3000, windowsHide: true }, (_err, stdout) => {
      const out = String(stdout || '');
      const m = out.match(/SCRNSAVE\.EXE\s+REG_SZ\s+(.+)/i);
      const activePath = m ? m[1].trim() : '';
      const registered = /CatnipQuota\.scr$/i.test(activePath) && (!activePath || fs.existsSync(activePath));
      resolve({
        supported: true,
        registered,
        activePath,
        bundledPath: findBundledScrPath()
      });
    });
  });
}

function registerNativeWindowsScr(timeoutMinutes = 3) {
  const scrPath = findBundledScrPath();
  if (!scrPath) {
    return Promise.resolve({ ok: false, error: 'ไม่พบไฟล์ CatnipQuota.scr ในโฟลเดอร์ติดตั้ง' });
  }
  const timeoutSec = Math.max(60, Math.round((Number(timeoutMinutes) || 3) * 60));
  if (process.platform !== 'win32') {
    return Promise.resolve({ ok: false, error: 'ฟีเจอร์ลงทะเบียน .scr รองรับเฉพาะ Windows' });
  }
  return new Promise((resolve) => {
    execFile(scrPath, ['/install', `/timeout:${timeoutSec}`], { timeout: 8000, windowsHide: true }, (err) => {
      if (err) {
        resolve({ ok: false, error: err.message || 'install_failed', scrPath });
      } else {
        resolve({
          ok: true,
          scrPath,
          installedPath: path.join(process.env.LOCALAPPDATA || '', 'CatnipQuota', 'CatnipQuota.scr'),
          timeoutSec
        });
      }
    });
  });
}

function openWindowsScreenSaverSettings() {
  if (process.platform !== 'win32') return false;
  try {
    exec('control.exe desk.cpl,,@screensaver', { windowsHide: true });
    return true;
  } catch (_) {
    return false;
  }
}

function closeScreensaver() {
  if (screensaverWindow && !screensaverWindow.isDestroyed()) {
    try { screensaverWindow.destroy(); } catch (_) {}
  }
  screensaverWindow = null;
  for (const bw of blackoutWindows) {
    if (bw && !bw.isDestroyed()) {
      try { bw.destroy(); } catch (_) {}
    }
  }
  blackoutWindows = [];
  if (IS_NATIVE_SCR_MODE) {
    app.exit(0);
  }
  return true;
}

function openScreensaver(snapshot) {
  if (snapshot) lastLiveSnapshot = snapshot;
  if (screensaverWindow && !screensaverWindow.isDestroyed()) {
    if (lastLiveSnapshot) {
      try { screensaverWindow.webContents.send('catnip:screensaver-data', lastLiveSnapshot); } catch (_) {}
    }
    screensaverWindow.show();
    screensaverWindow.focus();
    return true;
  }

  const primary = screen.getPrimaryDisplay();
  const bounds = primary.bounds;

  // Cover secondary displays with clean dark blackout windows that also dismiss on input
  try {
    const allDisplays = screen.getAllDisplays();
    for (const disp of allDisplays) {
      if (disp.id === primary.id) continue;
      const bw = new BrowserWindow({
        x: disp.bounds.x,
        y: disp.bounds.y,
        width: disp.bounds.width,
        height: disp.bounds.height,
        fullscreen: true,
        frame: false,
        alwaysOnTop: true,
        skipTaskbar: true,
        resizable: false,
        movable: false,
        backgroundColor: '#03050b',
        webPreferences: {
          preload: path.join(__dirname, 'preload.js'),
          contextIsolation: true,
          nodeIntegration: false
        }
      });
      bw.setAlwaysOnTop(true, 'screen-saver');
      bw.loadURL(
        'data:text/html;charset=utf-8,' +
          encodeURIComponent(
            '<!doctype html><html><body style="margin:0;width:100vw;height:100vh;background:#03050b;cursor:none"></body><script>const t=Date.now();const d=()=>{if(Date.now()-t>700&&window.catnipDesktop)window.catnipDesktop.dismissScreensaver()};addEventListener("keydown",d);addEventListener("mousedown",d);addEventListener("mousemove",d);</script></html>'
          )
      );
      blackoutWindows.push(bw);
    }
  } catch (_) {}

  screensaverWindow = new BrowserWindow({
    x: bounds.x,
    y: bounds.y,
    width: bounds.width,
    height: bounds.height,
    fullscreen: true,
    frame: false,
    alwaysOnTop: true,
    skipTaskbar: true,
    resizable: false,
    movable: false,
    backgroundColor: '#050814',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  screensaverWindow.setAlwaysOnTop(true, 'screen-saver');
  screensaverWindow.webContents.on('did-finish-load', () => {
    if (lastLiveSnapshot && screensaverWindow && !screensaverWindow.isDestroyed()) {
      try { screensaverWindow.webContents.send('catnip:screensaver-data', lastLiveSnapshot); } catch (_) {}
    }
  });
  screensaverWindow.on('closed', () => {
    screensaverWindow = null;
    for (const bw of blackoutWindows) {
      if (bw && !bw.isDestroyed()) {
        try { bw.destroy(); } catch (_) {}
      }
    }
    blackoutWindows = [];
    if (IS_NATIVE_SCR_MODE) {
      app.exit(0);
    }
  });
  screensaverWindow.loadFile(path.join(__dirname, 'renderer', 'screensaver.html')).catch(() => {});
  return true;
}

function startIdleMonitor() {
  try {
    powerMonitor.on('lock-screen', () => {
      isSystemLocked = true;
      closeScreensaver();
    });
    powerMonitor.on('unlock-screen', () => {
      isSystemLocked = false;
    });
    powerMonitor.on('suspend', () => {
      closeScreensaver();
    });
  } catch (_) {}

  if (idleMonitorTimer) clearInterval(idleMonitorTimer);
  idleMonitorTimer = setInterval(() => {
    try {
      const prefs = readWindowPrefs();
      if (!prefs.screensaverEnabled || isSystemLocked || screensaverWindow) return;
      const idleSec = powerMonitor.getSystemIdleTime();
      const thresholdSec = Math.max(60, Math.round((prefs.screensaverIdleMinutes || 3) * 60));
      if (idleSec >= thresholdSec) {
        openScreensaver(lastLiveSnapshot);
      }
    } catch (_) {}
  }, 5000);
}

ipcMain.handle('catnip:get-lock-prefs', () => {
  const p = readWindowPrefs();
  return {
    lockAlertsEnabled: p.lockAlertsEnabled,
    screensaverEnabled: p.screensaverEnabled,
    screensaverIdleMinutes: p.screensaverIdleMinutes
  };
});

ipcMain.handle('catnip:set-lock-prefs', (_event, partial) => {
  const patch = {};
  if (typeof partial?.lockAlertsEnabled === 'boolean') patch.lockAlertsEnabled = partial.lockAlertsEnabled;
  if (typeof partial?.screensaverEnabled === 'boolean') patch.screensaverEnabled = partial.screensaverEnabled;
  if (typeof partial?.screensaverIdleMinutes === 'number' && partial.screensaverIdleMinutes >= 1) {
    patch.screensaverIdleMinutes = partial.screensaverIdleMinutes;
  }
  const next = saveWindowPrefs(patch);
  rebuildTrayMenu();
  return next;
});

ipcMain.handle('catnip:send-lock-alert', (_event, payload) => {
  const prefs = readWindowPrefs();
  if (!payload?.force && !prefs.lockAlertsEnabled) return false;
  return sendLockScreenAlert(payload);
});

ipcMain.handle('catnip:launch-screensaver', (_event, snapshot) => openScreensaver(snapshot));
ipcMain.handle('catnip:dismiss-screensaver', () => closeScreensaver());
ipcMain.handle('catnip:push-screensaver-snapshot', (_event, snapshot) => {
  if (snapshot) lastLiveSnapshot = snapshot;
  if (screensaverWindow && !screensaverWindow.isDestroyed() && lastLiveSnapshot) {
    try { screensaverWindow.webContents.send('catnip:screensaver-data', lastLiveSnapshot); } catch (_) {}
  }
  return true;
});
ipcMain.handle('catnip:get-windows-scr-status', () => getWindowsScrStatus());
ipcMain.handle('catnip:register-windows-scr', (_event, timeoutMinutes) => registerNativeWindowsScr(timeoutMinutes));
ipcMain.handle('catnip:open-windows-scr-settings', () => openWindowsScreenSaverSettings());

let otaState = {
  currentVersion: app.getVersion(),
  latestVersion: app.getVersion(),
  hasUpdate: false,
  checking: false,
  downloading: false,
  progress: 0,
  releaseNotesTh: '',
  asarUrl: '',
  asarSha256: '',
  scrUrl: '',
  scrSha256: '',
  installerUrl: otaUpdater.RELEASES_PAGE_URL,
  releaseUrl: otaUpdater.RELEASES_PAGE_URL,
  message: ''
};

function emitOtaState() {
  if (mainWindow && !mainWindow.isDestroyed()) {
    try {
      mainWindow.webContents.send('catnip:ota-status', otaState);
    } catch (_) {}
  }
}

async function runOtaCheck(silent = false) {
  if (otaState.checking || otaState.downloading) return otaState;
  otaState = {
    ...otaState,
    currentVersion: app.getVersion(),
    checking: true,
    message: silent ? otaState.message : '⏳ กำลังเช็กเวอร์ชันล่าสุดจาก GitHub...'
  };
  emitOtaState();
  try {
    const res = await otaUpdater.checkForUpdate(app.getVersion());
    otaState = {
      ...otaState,
      ...res,
      checking: false,
      downloading: false
    };
    emitOtaState();
    if (silent && otaState.hasUpdate) {
      sendLockScreenAlert({
        title: `🚀 Catnip Quota Jar v${otaState.latestVersion} พร้อมอัปเดต!`,
        body: 'พบเวอร์ชันใหม่บน GitHub — กดปุ่ม "⬇️ อัปเดตอัตโนมัติ (Fast OTA)" ในแอปเพื่ออัปเดตได้ทันที!'
      });
    }
  } catch (e) {
    otaState = {
      ...otaState,
      checking: false,
      message: '⚠️ เช็กอัปเดตจาก GitHub ไม่สำเร็จ'
    };
    emitOtaState();
  }
  return otaState;
}

async function runOtaInstall() {
  if (otaState.downloading) return { ok: false, error: 'already_downloading' };
  if (!otaState.hasUpdate || !otaState.asarUrl) {
    await runOtaCheck(false);
    if (!otaState.hasUpdate) return { ok: false, error: 'up_to_date' };
  }
  otaState = {
    ...otaState,
    downloading: true,
    progress: 0.05,
    message: `⬇️ กำลังดาวน์โหลดอัปเดต v${otaState.latestVersion} จาก GitHub...`
  };
  emitOtaState();
  try {
    const res = await otaUpdater.applyWindowsFastOtaUpdate({
      asarUrl: otaState.asarUrl,
      asarSha256: otaState.asarSha256,
      scrUrl: otaState.scrUrl,
      scrSha256: otaState.scrSha256,
      appExecPath: process.execPath,
      resourcesPath: process.resourcesPath,
      releaseUrl: otaState.releaseUrl,
      onProgress: (p, msg) => {
        otaState = { ...otaState, progress: p, message: msg || otaState.message };
        emitOtaState();
      }
    });
    if (res && res.ok && res.restarting) {
      setTimeout(() => {
        isQuitting = true;
        app.quit();
      }, 600);
      return res;
    }
    otaState = {
      ...otaState,
      downloading: false,
      message: res?.error || '⚠️ ไม่สามารถติดตั้ง Fast OTA ได้ ลองเปิดหน้า GitHub Release แทน'
    };
    emitOtaState();
    return res;
  } catch (e) {
    otaState = {
      ...otaState,
      downloading: false,
      message: `⚠️ โหลดอัปเดตไม่สำเร็จ: ${e.message || 'ลองใหม่อีกครั้ง'}`
    };
    emitOtaState();
    return { ok: false, error: e.message || 'ota_error' };
  }
}

ipcMain.handle('catnip:ota-get-state', () => otaState);
ipcMain.handle('catnip:ota-check', (_event, silent) => runOtaCheck(Boolean(silent)));
ipcMain.handle('catnip:ota-install', () => runOtaInstall());

if (!IS_NATIVE_SCR_MODE) {
  const gotLock = app.requestSingleInstanceLock();
  if (!gotLock) {
    app.quit();
  } else {
    app.on('second-instance', (_event, argv) => {
      showWindowClean();
      if (Array.isArray(argv) && argv.includes('--open-screensaver-settings')) {
        mainWindow?.webContents.send('catnip:command', 'open_screensaver_settings');
      } else {
        mainWindow?.webContents.send('catnip:command', 'expand_home');
      }
    });
  }
}

app.on('before-quit', () => {
  isQuitting = true;
  closeScreensaver();
  stopLanSyncServer();
  if (idleMonitorTimer) clearInterval(idleMonitorTimer);
  if (clipboardTimer) clearInterval(clipboardTimer);
  if (browserSyncServer) {
    try { browserSyncServer.close(); } catch (_) {}
  }
  if (telemetryWatcher) {
    try { telemetryWatcher.close(); } catch (_) {}
  }
});

app.whenReady().then(() => {
  if (process.platform === 'win32') {
    app.setAppUserModelId('com.catnip.quota.windows');
  }

  // Launched directly by Windows CatnipQuota.scr (/s): pure multi-monitor fullscreen Screen Saver mode!
  if (IS_NATIVE_SCR_MODE) {
    openScreensaver(null);
    return;
  }

  session.defaultSession.setPermissionCheckHandler((_wc, permission) => {
    return ['media', 'audioCapture', 'microphone', 'speech'].includes(permission);
  });
  session.defaultSession.setPermissionRequestHandler((_wc, permission, callback) => {
    callback(['media', 'audioCapture', 'microphone', 'speech'].includes(permission));
  });

  applyAutoStart(readWindowPrefs().autoStart);
  createWindow();
  if (OPEN_SS_SETTINGS_ON_START && mainWindow) {
    mainWindow.webContents.once('did-finish-load', () => {
      showWindowClean();
      mainWindow?.webContents.send('catnip:command', 'open_screensaver_settings');
    });
  }
  createTray();
  startTelemetryFileWatcher();
  startBrowserSyncBridge();
  startLanSyncServer();
  startIdleMonitor();
  // Quiet automatic GitHub OTA check 10 seconds after startup
  setTimeout(() => runOtaCheck(true), 10000);
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin' && (isQuitting || IS_NATIVE_SCR_MODE)) app.quit();
});
