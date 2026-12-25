const { app, BrowserWindow, ipcMain, screen, shell, Tray, Menu, nativeImage } = require('electron');
const path = require('path');
const fs = require('fs');
const { exec } = require('child_process');

let mainWindow = null;
let tray = null;
let isExpanded = false;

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
      label: '🌿 เติมโถเต็ม 100% (เมาล้นขวด!)',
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

app.whenReady().then(() => {
  applyAutoStart(readAutoStartEnabled());
  createWindow();
  createTray();
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
