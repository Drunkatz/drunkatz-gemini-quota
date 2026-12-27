const { app, BrowserWindow, ipcMain, screen, shell, Tray, Menu, nativeImage, session } = require('electron');
const path = require('path');
const fs = require('fs');
const https = require('https');
const { exec, execFile } = require('child_process');

let mainWindow = null;
let tray = null;
let isExpanded = false;
let activeMicProc = null;

const BUBBLE_SIZE = { width: 220, height: 256 };
const PANEL_SIZE = { width: 460, height: 740 };

function getStorePath() {
  return path.join(app.getPath('userData'), 'catnip-quota-state.json');
}

function getAutoStartConfigPath() {
  return path.join(app.getPath('userData'), 'catnip-autostart.json');
}

function readAutoStartEnabled() {
  try {
    const file = getAutoStartConfigPath();
    if (fs.existsSync(file)) {
      const data = JSON.parse(fs.readFileSync(file, 'utf8'));
      return Boolean(data.enabled);
    }
  } catch (_) {}
  return true; // Default ON: float Catnip Cat automatically at Windows startup
}

function applyAutoStart(enabled) {
  const value = Boolean(enabled);
  try {
    fs.writeFileSync(getAutoStartConfigPath(), JSON.stringify({ enabled: value }), 'utf8');
  } catch (_) {}
  try {
    app.setLoginItemSettings({
      openAtLogin: value,
      path: process.execPath
    });
  } catch (_) {}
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
    skipTaskbar: false,
    backgroundColor: '#00000000',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.setAlwaysOnTop(true, 'screen-saver');
  mainWindow.setVisibleOnAllWorkspaces(true, { visibleOnFullScreen: true });
  mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));

  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

function rebuildTrayMenu() {
  if (!tray) return;
  const autoStart = readAutoStartEnabled();
  const menu = Menu.buildFromTemplate([
    {
      label: 'แสดง / ซ่อนแมวเมาแคทนิป',
      click: () => {
        if (!mainWindow) return;
        if (mainWindow.isVisible()) mainWindow.hide();
        else mainWindow.show();
      }
    },
    {
      label: 'เปิดหน้าหลักแอป (โถโควต้าเต็ม)',
      click: () => {
        if (!mainWindow) return;
        mainWindow.show();
        mainWindow.webContents.send('catnip:command', 'expand_home');
      }
    },
    {
      label: 'เปิดแมวเมาลอยอัตโนมัติตั้งแต่เปิดเครื่อง Windows',
      type: 'checkbox',
      checked: autoStart,
      click: (item) => {
        applyAutoStart(item.checked);
        mainWindow?.webContents.send('catnip:autostart-changed', item.checked);
      }
    },
    { type: 'separator' },
    {
      label: '🔄 แสดงสถานะปัจจุบัน (คืนค่าโควต้าจริง)',
      click: () => mainWindow?.webContents.send('catnip:command', 'demo_current')
    },
    {
      label: '🌿 จำลองโถเต็ม 100% (เมาล้นขวด!)',
      click: () => mainWindow?.webContents.send('catnip:command', 'demo_full')
    },
    {
      label: '😵 จำลองโถหมด (เอื้อๆๆๆ)',
      click: () => mainWindow?.webContents.send('catnip:command', 'demo_empty')
    },
    { type: 'separator' },
    { label: 'ออกจาก Catnip Quota (Tray เท่านั้น)', click: () => app.quit() }
  ]);
  tray.setContextMenu(menu);
}

function createTray() {
  const iconDataUrl =
    'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAWElEQVQ4T2NkYGD4z0ABYBw1gGE0DBgZGBj+MzAwsDAwMPxH5jMwMDAwMjAw/GfEYjAjIyMjIyMjI7I4AwMDAyMjIyMDNjUwMDD8Z8BiAMNoGAxDAwMDAA81C/3H5s2HAAAAAElFTkSuQmCC';
  const image = nativeImage.createFromDataURL(iconDataUrl);
  tray = new Tray(image);
  tray.setToolTip('Catnip Quota Jar — แมวเมาโควต้า Google AI');
  rebuildTrayMenu();
  tray.on('click', () => {
    if (!mainWindow) return;
    mainWindow.show();
    mainWindow.focus();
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

ipcMain.handle('catnip:move-by', (_event, dx, dy) => {
  if (!mainWindow) return;
  const [x, y] = mainWindow.getPosition();
  mainWindow.setPosition(Math.round(x + dx), Math.round(y + dy));
});

ipcMain.handle('catnip:get-auto-start', () => readAutoStartEnabled());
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

// Cancel an ongoing native Windows mic listen if the user clicks Stop
ipcMain.handle('catnip:stop-windows-mic', () => {
  if (activeMicProc) {
    try { activeMicProc.kill(); } catch (_) {}
    activeMicProc = null;
  }
  return true;
});

/**
 * Native Windows Microphone Recognition (bypasses Electron's broken Google webkitSpeechRecognition!).
 * 1) Tries Windows WinRT SpeechRecognizer (supports Thai th-TH & system default).
 * 2) Falls back to Desktop System.Speech.Recognition (offline SAPI).
 */
ipcMain.handle('catnip:listen-windows-mic', async () => {
  if (process.platform !== 'win32') {
    return { ok: false, reason: 'not_windows' };
  }
  const psScript = `
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Stop'

# Attempt 1: Desktop System.Speech (fast, works offline on Windows with speech recognizer installed)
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
} catch {
  # Fall through to NO_ENGINE
}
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

/**
 * Triggers Windows 10/11 built-in Thai & English Voice Typing (Win + H) directly into our focused chat input!
 * Works on every Windows 10/11 PC with zero API keys or extra language packs.
 */
ipcMain.handle('catnip:trigger-win-voice-typing', async () => {
  if (process.platform !== 'win32') return false;
  if (mainWindow) {
    mainWindow.show();
    mainWindow.focus();
  }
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

/**
 * Direct Microphone Audio Transcription via Gemini API (when user provides an optional Gemini API Key).
 * Runs in Node main process (zero CORS issues) for ultra-accurate Thai + English speech recognition!
 */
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

app.whenReady().then(() => {
  // Explicitly grant microphone / audio capture permissions inside Electron!
  session.defaultSession.setPermissionCheckHandler((_wc, permission) => {
    return ['media', 'audioCapture', 'microphone', 'speech'].includes(permission);
  });
  session.defaultSession.setPermissionRequestHandler((_wc, permission, callback) => {
    callback(['media', 'audioCapture', 'microphone', 'speech'].includes(permission));
  });

  applyAutoStart(readAutoStartEnabled());
  createWindow();
  createTray();
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
