const https = require('https');
const http = require('http');
const fs = require('fs');
const path = require('path');
const os = require('os');
const crypto = require('crypto');
const { spawn } = require('child_process');

const REPO_OWNER = 'Drunkatz';
const REPO_NAME = 'drunkatz-gemini-quota';
const RELEASES_PAGE_URL = `https://github.com/${REPO_OWNER}/${REPO_NAME}/releases`;
const MANIFEST_URL = `https://raw.githubusercontent.com/${REPO_OWNER}/${REPO_NAME}/main/releases/ota-manifest.json`;
const LATEST_API_URL = `https://api.github.com/repos/${REPO_OWNER}/${REPO_NAME}/releases/latest`;

function compareSemver(a, b) {
  const parse = (v) =>
    String(v || '0.0.0')
      .trim()
      .replace(/^v/i, '')
      .split('.')
      .map((s) => parseInt(s.replace(/\D.*$/, ''), 10) || 0);
  const pa = parse(a);
  const pb = parse(b);
  const len = Math.max(pa.length, pb.length, 3);
  for (let i = 0; i < len; i++) {
    const va = pa[i] || 0;
    const vb = pb[i] || 0;
    if (va !== vb) return va > vb ? 1 : -1;
  }
  return 0;
}

function requestWithRedirects(urlStr, timeoutMs = 15000, maxRedirects = 6) {
  return new Promise((resolve, reject) => {
    const go = (currentUrl, depth) => {
      if (depth > maxRedirects) {
        reject(new Error('Too many redirects'));
        return;
      }
      const mod = currentUrl.startsWith('http://') ? http : https;
      const req = mod.get(
        currentUrl,
        {
          timeout: timeoutMs,
          headers: {
            'User-Agent': 'CatnipQuotaJar-Windows-OTA/1.9',
            Accept: 'application/json, */*'
          }
        },
        (res) => {
          const code = res.statusCode || 0;
          if ([301, 302, 303, 307, 308].includes(code) && res.headers.location) {
            res.resume();
            const nextUrl = new URL(res.headers.location, currentUrl).toString();
            go(nextUrl, depth + 1);
            return;
          }
          resolve(res);
        }
      );
      req.on('error', reject);
      req.on('timeout', () => {
        req.destroy();
        reject(new Error('Request timeout'));
      });
    };
    go(urlStr, 0);
  });
}

async function fetchJson(urlStr, timeoutMs = 10000) {
  const res = await requestWithRedirects(urlStr, timeoutMs);
  if ((res.statusCode || 0) < 200 || (res.statusCode || 0) >= 300) {
    res.resume();
    throw new Error(`HTTP ${res.statusCode}`);
  }
  const chunks = [];
  for await (const c of res) chunks.push(c);
  return JSON.parse(Buffer.concat(chunks).toString('utf8'));
}

async function checkForUpdate(currentVersion) {
  const cur = String(currentVersion || '2.2.3').replace(/^v/i, '');
  const base = {
    ok: true,
    currentVersion: cur,
    latestVersion: cur,
    hasUpdate: false,
    releaseNotesTh: '',
    asarUrl: '',
    asarSha256: '',
    scrUrl: '',
    scrSha256: '',
    installerUrl: RELEASES_PAGE_URL,
    releaseUrl: RELEASES_PAGE_URL,
    message: ''
  };

  // 1. Primary: CDN-backed ota-manifest.json on GitHub raw (zero API rate limit!)
  try {
    const manifest = await fetchJson(`${MANIFEST_URL}?t=${Date.now()}`, 10000);
    const win = manifest.windows || {};
    const latest = String(win.version || manifest.version || '').trim().replace(/^v/i, '');
    if (latest) {
      const hasUpdate = compareSemver(latest, cur) > 0;
      return {
        ...base,
        latestVersion: latest,
        hasUpdate,
        releaseNotesTh: String(manifest.releaseNotesTh || manifest.releaseNotes || ''),
        asarUrl: String(win.asarUrl || `https://github.com/${REPO_OWNER}/${REPO_NAME}/raw/main/releases/windows-ota/app.asar`),
        asarSha256: String(win.asarSha256 || '').trim(),
        scrUrl: String(win.scrUrl || `https://github.com/${REPO_OWNER}/${REPO_NAME}/raw/main/releases/CatnipQuota.scr`),
        scrSha256: String(win.scrSha256 || '').trim(),
        installerUrl: String(win.installerUrl || manifest.releaseUrl || RELEASES_PAGE_URL),
        releaseUrl: String(win.releaseUrl || manifest.releaseUrl || `${RELEASES_PAGE_URL}/tag/v${latest}`),
        message: hasUpdate
          ? `🚀 พบเวอร์ชันใหม่ v${latest} พร้อมอัปเดตอัตโนมัติ (Fast OTA ~150 KB)!`
          : `✅ คุณใช้เวอร์ชันล่าสุดแล้ว (v${cur})`
      };
    }
  } catch (_) {}

  // 2. Fallback: GitHub Releases API
  try {
    const rel = await fetchJson(LATEST_API_URL, 10000);
    const latest = String(rel.tag_name || '').trim().replace(/^v/i, '');
    if (latest) {
      const hasUpdate = compareSemver(latest, cur) > 0;
      return {
        ...base,
        latestVersion: latest,
        hasUpdate,
        releaseNotesTh: String(rel.body || '').slice(0, 320),
        asarUrl: `https://github.com/${REPO_OWNER}/${REPO_NAME}/raw/main/releases/windows-ota/app.asar`,
        scrUrl: `https://github.com/${REPO_OWNER}/${REPO_NAME}/raw/main/releases/CatnipQuota.scr`,
        installerUrl: String(rel.html_url || RELEASES_PAGE_URL),
        releaseUrl: String(rel.html_url || RELEASES_PAGE_URL),
        message: hasUpdate
          ? `🚀 พบเวอร์ชันใหม่ v${latest} บน GitHub!`
          : `✅ คุณใช้เวอร์ชันล่าสุดแล้ว (v${cur})`
      };
    }
  } catch (_) {}

  return {
    ...base,
    ok: false,
    message: '⚠️ เช็กอัปเดตจาก GitHub ไม่สำเร็จ (กรุณาเช็กอินเทอร์เน็ตแล้วลองใหม่)'
  };
}

async function downloadFileWithSha256(urlStr, destPath, expectedSha256, onProgress) {
  const res = await requestWithRedirects(urlStr, 25000);
  if ((res.statusCode || 0) < 200 || (res.statusCode || 0) >= 300) {
    res.resume();
    throw new Error(`HTTP ${res.statusCode}`);
  }
  const totalBytes = parseInt(res.headers['content-length'] || '0', 10) || 0;
  const hash = crypto.createHash('sha256');
  const out = fs.createWriteStream(destPath);
  let received = 0;

  await new Promise((resolve, reject) => {
    res.on('data', (chunk) => {
      received += chunk.length;
      hash.update(chunk);
      if (totalBytes > 0 && typeof onProgress === 'function') {
        onProgress(Math.min(1, received / totalBytes));
      }
    });
    res.on('error', reject);
    out.on('error', reject);
    out.on('finish', resolve);
    res.pipe(out);
  });

  if (received < 2048) {
    try { fs.unlinkSync(destPath); } catch (_) {}
    throw new Error(`Downloaded file too small (${received} bytes)`);
  }

  const actualSha = hash.digest('hex');
  if (expectedSha256 && actualSha.toLowerCase() !== expectedSha256.toLowerCase()) {
    try { fs.unlinkSync(destPath); } catch (_) {}
    throw new Error('SHA-256 verification failed');
  }
  if (typeof onProgress === 'function') onProgress(1);
  return { destPath, bytes: received, sha256: actualSha };
}

async function applyWindowsFastOtaUpdate({
  asarUrl,
  asarSha256,
  scrUrl,
  scrSha256,
  appExecPath,
  resourcesPath,
  releaseUrl,
  onProgress
}) {
  if (process.platform !== 'win32') {
    return { ok: false, error: 'Fast OTA รองรับเฉพาะ Windows', fallbackUrl: releaseUrl || RELEASES_PAGE_URL };
  }
  const targetAsar = path.join(resourcesPath || '', 'app.asar');
  if (!resourcesPath || !fs.existsSync(targetAsar)) {
    return {
      ok: false,
      error: 'กำลังรันในโหมดพัฒนา (ไม่พบ resources/app.asar) — เปิดหน้า GitHub Release เพื่อโหลดตัวติดตั้งแทน',
      fallbackUrl: releaseUrl || RELEASES_PAGE_URL
    };
  }
  if (!asarUrl) {
    return { ok: false, error: 'ไม่พบลิงก์แพ็กเกจ OTA', fallbackUrl: releaseUrl || RELEASES_PAGE_URL };
  }

  const tmpDir = path.join(os.tmpdir(), 'catnip-quota-ota');
  fs.mkdirSync(tmpDir, { recursive: true });
  const newAsarPath = path.join(tmpDir, 'app.asar.new');
  const newScrPath = path.join(tmpDir, 'CatnipQuota.scr.new');

  if (typeof onProgress === 'function') onProgress(0.05, '⬇️ กำลังโหลดแพ็กเกจอัปเดตหลัก (app.asar)...');
  await downloadFileWithSha256(asarUrl, newAsarPath, asarSha256, (p) => {
    if (typeof onProgress === 'function') onProgress(0.05 + p * 0.65, `⬇️ กำลังโหลดแอปใหม่ (${Math.round(p * 100)}%)...`);
  });

  let hasNewScr = false;
  if (scrUrl) {
    try {
      if (typeof onProgress === 'function') onProgress(0.72, '⬇️ กำลังอัปเดต Windows Screen Saver (.scr)...');
      await downloadFileWithSha256(scrUrl, newScrPath, scrSha256, (p) => {
        if (typeof onProgress === 'function') onProgress(0.72 + p * 0.25, `⬇️ กำลังโหลด Screen Saver (${Math.round(p * 100)}%)...`);
      });
      hasNewScr = true;
    } catch (_) {
      hasNewScr = false;
    }
  }

  const appDir = path.dirname(appExecPath);
  const cmdPath = path.join(tmpDir, 'apply-catnip-ota.cmd');
  const scriptLines = [
    '@echo off',
    'setlocal',
    'timeout /t 2 /nobreak >nul',
    `set "ASAR_DST=${targetAsar}"`,
    `set "ASAR_BAK=${targetAsar}.bak"`,
    'copy /Y "%ASAR_DST%" "%ASAR_BAK%" >nul 2>&1',
    `move /Y "${newAsarPath}" "%ASAR_DST%" >nul 2>&1`,
    'if errorlevel 1 (',
    '  timeout /t 2 /nobreak >nul',
    `  move /Y "${newAsarPath}" "%ASAR_DST%" >nul 2>&1`,
    ')',
    'if not exist "%ASAR_DST%" (',
    '  copy /Y "%ASAR_BAK%" "%ASAR_DST%" >nul 2>&1',
    ')'
  ];
  if (hasNewScr) {
    scriptLines.push(
      `if exist "${newScrPath}" (`,
      `  copy /Y "${newScrPath}" "${path.join(appDir, 'CatnipQuota.scr')}" >nul 2>&1`,
      `  if exist "%LOCALAPPDATA%\\CatnipQuota\\CatnipQuota.scr" copy /Y "${newScrPath}" "%LOCALAPPDATA%\\CatnipQuota\\CatnipQuota.scr" >nul 2>&1`,
      `  del /F /Q "${newScrPath}" >nul 2>&1`,
      ')'
    );
  }
  scriptLines.push(`start "" "${appExecPath}"`, 'exit');

  fs.writeFileSync(cmdPath, scriptLines.join('\r\n'), 'utf8');
  if (typeof onProgress === 'function') onProgress(1, '🔄 อัปเดตเสร็จแล้ว กำลังรีสตาร์ทแอปอัตโนมัติ...');

  const child = spawn('cmd.exe', ['/c', cmdPath], {
    detached: true,
    stdio: 'ignore',
    windowsHide: true
  });
  child.unref();

  return { ok: true, restarting: true };
}

module.exports = {
  REPO_OWNER,
  REPO_NAME,
  RELEASES_PAGE_URL,
  MANIFEST_URL,
  compareSemver,
  checkForUpdate,
  downloadFileWithSha256,
  applyWindowsFastOtaUpdate
};
