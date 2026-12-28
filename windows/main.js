const { app, BrowserWindow, ipcMain, screen, shell, Tray, Menu, nativeImage, session, Notification, powerMonitor } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');
const https = require('https');
const { exec, execFile } = require('child_process');

const IS_NATIVE_SCR_MODE = process.argv.includes('--native-screensaver');
const OPEN_SS_SETTINGS_ON_START = process.argv.includes('--open-screensaver-settings');
const REAL_USER_DATA_DIR = app.getPath('userData');
if (IS_NATIVE_SCR_MODE) {
  try {
    app.setPath('userData', path.join(os.tmpdir(), 'catnip-quota-scr-runtime'));
  } catch (_) {}
}

let mainWindow = null;
let googleSyncWindow = null;
let screensaverWindow = null;
let blackoutWindows = [];
let telemetryWatcher = null;
let idleMonitorTimer = null;
let isSystemLocked = false;
let lastLiveSnapshot = null;
let tray = null;
let isExpanded = false;
let isQuitting = false;
let activeMicProc = null;
let liveTraySummary = { pct: 76, label: 'กำลังโหลดโควต้า...', syncedLabel: '' };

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
    screensaverIdleMinutes: 3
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
            : defaults.screensaverIdleMinutes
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
  const { width: sw, height: sh } = display.workAreaSize;
  const prefs = readWindowPrefs();

  mainWindow = new BrowserWindow({
    width: BUBBLE_SIZE.width,
    height: BUBBLE_SIZE.height,
    x: sw - BUBBLE_SIZE.width - 28,
    y: sh - BUBBLE_SIZE.height - 40,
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
      label: '🌐 เชื่อมต่อบัญชี Google จริง (Live Login)',
      click: () => {
        openGoogleSyncWindow('https://one.google.com/ai/credits');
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
  if (!mainWindow) return false;
  isExpanded = Boolean(expand);
  const [curX, curY] = mainWindow.getPosition();
  const display = screen.getDisplayNearestPoint({ x: curX, y: curY });
  const area = display.workArea;

  const target = isExpanded ? PANEL_SIZE : BUBBLE_SIZE;
  let nextX = curX;
  let nextY = curY;

  if (nextX + target.width > area.x + area.width - 12) {
    nextX = area.x + area.width - target.width - 16;
  }
  if (nextY + target.height > area.y + area.height - 12) {
    nextY = area.y + area.height - target.height - 16;
  }
  nextX = Math.max(area.x + 8, nextX);
  nextY = Math.max(area.y + 8, nextY);

  mainWindow.setBounds({
    x: Math.round(nextX),
    y: Math.round(nextY),
    width: target.width,
    height: target.height
  });
  return isExpanded;
});

ipcMain.handle('catnip:hide-to-tray', () => hideWindowToTray());
ipcMain.handle('catnip:get-skip-taskbar', () => readWindowPrefs().skipTaskbar);
ipcMain.handle('catnip:set-skip-taskbar', (_event, enabled) => applySkipTaskbar(enabled));

ipcMain.handle('catnip:move-by', (_event, dx, dy) => {
  if (!mainWindow) return;
  const [x, y] = mainWindow.getPosition();
  mainWindow.setPosition(Math.round(x + dx), Math.round(y + dy));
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
  return path.join(app.getPath('userData'), 'live-telemetry.json');
}

async function hasGoogleSessionCookies() {
  try {
    const ses = session.fromPartition(GOOGLE_SYNC_PARTITION);
    const cookies = await ses.cookies.get({ domain: '.google.com' });
    return cookies.some((c) => ['SID', 'HSID', 'SSID', '__Secure-1PSID', '__Secure-3PSID'].includes(c.name));
  } catch (_) {
    return false;
  }
}

function sendLiveSyncPayload(payload) {
  if (mainWindow && !mainWindow.isDestroyed()) {
    try {
      mainWindow.webContents.send('catnip:live-sync-data', payload);
    } catch (_) {}
  }
}

function injectLiveSyncBarAndRead(win) {
  if (!win || win.isDestroyed()) return;
  const currentUrl = win.webContents.getURL() || '';
  const js = `
    (function() {
      try {
        if (!document.getElementById('catnip-live-sync-bar')) {
          const bar = document.createElement('div');
          bar.id = 'catnip-live-sync-bar';
          bar.style.cssText = 'position:fixed;bottom:10px;left:50%;transform:translateX(-50%);z-index:2147483647;background:#0b1220ee;color:#f1f5f9;border:1.5px solid #34f5b5;border-radius:999px;padding:6px 12px;display:flex;gap:6px;align-items:center;font-family:Segoe UI,sans-serif;font-size:12px;box-shadow:0 8px 28px rgba(0,0,0,0.6);';
          const tabs = [
            ['💎 Credits', 'https://one.google.com/ai/credits'],
            ['🎬 Flow', 'https://labs.google/fx/tools/flow'],
            ['🚀 AGY', 'https://antigravity.google/docs/plans'],
            ['✨ Gemini', 'https://gemini.google.com'],
            ['📓 NB-LM', 'https://notebooklm.google.com'],
            ['🔑 AI Studio', 'https://aistudio.google.com']
          ];
          bar.innerHTML = '<span style="color:#34f5b5;font-weight:800;margin-right:4px">🐱 Live Sync</span>' +
            tabs.map(([lbl, u]) => '<a href="' + u + '" style="color:#e2e8f0;text-decoration:none;background:#1e293b;padding:4px 8px;border-radius:999px;font-weight:700">' + lbl + '</a>').join('');
          document.body.appendChild(bar);
        }
        return (document.body && document.body.innerText ? document.body.innerText : '').slice(0, 16000);
      } catch (e) { return ''; }
    })();
  `;
  win.webContents.executeJavaScript(js, true).then((text) => {
    if (text && text.length > 20) {
      sendLiveSyncPayload({
        source: 'google_session',
        sourceLabel: '🟢 Google Live Sync',
        url: currentUrl,
        text,
        timestamp: Date.now()
      });
    }
  }).catch(() => {});
}

function openGoogleSyncWindow(startUrl) {
  const targetUrl =
    typeof startUrl === 'string' && startUrl.startsWith('https://')
      ? startUrl
      : 'https://one.google.com/ai/credits';

  if (googleSyncWindow && !googleSyncWindow.isDestroyed()) {
    googleSyncWindow.show();
    googleSyncWindow.focus();
    googleSyncWindow.loadURL(targetUrl, { userAgent: CHROME_DESKTOP_UA }).catch(() => {});
    return true;
  }

  googleSyncWindow = new BrowserWindow({
    width: 1020,
    height: 740,
    title: '🐱 Catnip Live Google Sync — ล็อกอินครั้งเดียว ดึงโควต้าจริงอัตโนมัติ',
    autoHideMenuBar: true,
    webPreferences: {
      partition: GOOGLE_SYNC_PARTITION,
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  googleSyncWindow.webContents.setUserAgent(CHROME_DESKTOP_UA);
  let pollTimer = null;

  googleSyncWindow.webContents.on('did-finish-load', () => {
    injectLiveSyncBarAndRead(googleSyncWindow);
  });
  googleSyncWindow.webContents.on('did-navigate-in-page', () => {
    setTimeout(() => injectLiveSyncBarAndRead(googleSyncWindow), 1200);
  });

  pollTimer = setInterval(() => {
    if (!googleSyncWindow || googleSyncWindow.isDestroyed()) {
      clearInterval(pollTimer);
      return;
    }
    injectLiveSyncBarAndRead(googleSyncWindow);
  }, 3500);

  googleSyncWindow.on('closed', () => {
    if (pollTimer) clearInterval(pollTimer);
    googleSyncWindow = null;
  });

  googleSyncWindow.loadURL(targetUrl, { userAgent: CHROME_DESKTOP_UA }).catch(() => {});
  return true;
}

function scrapeHiddenGooglePage(url, timeoutMs = 11000) {
  return new Promise((resolve) => {
    let settled = false;
    let win = null;
    const done = (text) => {
      if (settled) return;
      settled = true;
      try {
        if (win && !win.isDestroyed()) win.destroy();
      } catch (_) {}
      resolve({ url, text: text || '' });
    };

    const timer = setTimeout(() => done(''), timeoutMs);
    try {
      win = new BrowserWindow({
        show: false,
        width: 1024,
        height: 720,
        webPreferences: {
          partition: GOOGLE_SYNC_PARTITION,
          contextIsolation: true,
          nodeIntegration: false
        }
      });
      win.webContents.setUserAgent(CHROME_DESKTOP_UA);
      win.webContents.on('did-finish-load', () => {
        setTimeout(() => {
          if (settled || !win || win.isDestroyed()) return;
          win.webContents
            .executeJavaScript('(document.body && document.body.innerText ? document.body.innerText : "").slice(0, 14000)', true)
            .then((txt) => {
              clearTimeout(timer);
              done(String(txt || ''));
            })
            .catch(() => {
              clearTimeout(timer);
              done('');
            });
        }, 2200);
      });
      win.webContents.on('did-fail-load', () => {
        clearTimeout(timer);
        done('');
      });
      win.loadURL(url, { userAgent: CHROME_DESKTOP_UA }).catch(() => {
        clearTimeout(timer);
        done('');
      });
    } catch (_) {
      clearTimeout(timer);
      done('');
    }
  });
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

ipcMain.handle('catnip:open-google-sync', (_event, url) => openGoogleSyncWindow(url));

ipcMain.handle('catnip:google-session-status', async () => {
  const signedIn = await hasGoogleSessionCookies();
  return { signedIn };
});

ipcMain.handle('catnip:sync-live-now', async (_event, opts) => {
  const apiKey = String(opts?.apiKey || '').trim();
  const includeGoogleWeb = opts?.includeGoogleWeb !== false;
  const local = scanLocalTelemetry();
  const signedIn = await hasGoogleSessionCookies();
  const rawTexts = [...local.rawTexts];
  const sources = [...local.sources];

  // Probe Gemini API live (free metadata check) when key is present
  const apiProbe = apiKey ? await probeGeminiApiLive(apiKey) : null;
  if (apiProbe) {
    sources.push(apiProbe.ok ? `Gemini API (${apiProbe.latencyMs}ms)` : `Gemini API (HTTP ${apiProbe.status || 'ERR'})`);
  }

  // If user signed into Google inside the persistent Electron session, silently refresh official pages!
  if (includeGoogleWeb && signedIn) {
    const pages = await Promise.all([
      scrapeHiddenGooglePage('https://one.google.com/ai/credits', 10000),
      scrapeHiddenGooglePage('https://labs.google/fx/tools/flow', 10000)
    ]);
    for (const pg of pages) {
      if (pg.text && pg.text.length > 30) {
        rawTexts.push(pg);
      }
    }
    sources.push('Google Live Session');
  }

  // Also try local `agy` CLI usage output non-blockingly if installed
  const cliOut = await new Promise((resolve) => {
    exec('agy status 2>&1 || agy --version 2>&1', { timeout: 2500 }, (_err, stdout) => {
      resolve(String(stdout || '').trim());
    });
  });
  if (cliOut && /%|credits?|quota/i.test(cliOut)) {
    rawTexts.push({ url: 'https://antigravity.google/cli', text: cliOut });
    sources.push('agy CLI');
  }

  return {
    ok: true,
    syncedAt: Date.now(),
    signedIn,
    sources,
    rawTexts,
    apiProbe,
    androidStudioCallsToday: local.androidStudioCallsToday,
    androidStudio429: local.androidStudio429
  };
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
  if (idleMonitorTimer) clearInterval(idleMonitorTimer);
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
  startIdleMonitor();
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin' && (isQuitting || IS_NATIVE_SCR_MODE)) app.quit();
});
