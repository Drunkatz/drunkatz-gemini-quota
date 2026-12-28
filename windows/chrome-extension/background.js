const BRIDGE_URL = 'http://127.0.0.1:47821';

async function pushToCatnipApp(payload) {
  try {
    const res = await fetch(`${BRIDGE_URL}/sync`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        url: payload.url || '',
        text: payload.text || '',
        sourceLabel: payload.sourceLabel || '🟢 Chrome/Edge Live Extension'
      })
    });
    if (!res.ok) return { ok: false, status: res.status };
    const data = await res.json();
    try {
      chrome.action.setBadgeBackgroundColor({ color: '#10b981' });
      chrome.action.setBadgeText({ text: typeof data.pct === 'number' ? `${data.pct}%` : 'OK' });
    } catch (_) {}
    return { ok: true, data };
  } catch (err) {
    try {
      chrome.action.setBadgeBackgroundColor({ color: '#ef4444' });
      chrome.action.setBadgeText({ text: 'OFF' });
    } catch (_) {}
    return { ok: false, error: 'catnip_app_not_running' };
  }
}

async function checkBridgeHealth() {
  try {
    const res = await fetch(`${BRIDGE_URL}/health`);
    if (!res.ok) return { ok: false };
    const data = await res.json();
    return { ok: true, data };
  } catch (_) {
    return { ok: false };
  }
}

chrome.runtime.onMessage.addListener((msg, _sender, sendResponse) => {
  if (!msg || !msg.type) return;
  if (msg.type === 'CATNIP_SYNC') {
    pushToCatnipApp(msg).then(sendResponse);
    return true;
  }
  if (msg.type === 'CATNIP_HEALTH') {
    checkBridgeHealth().then(sendResponse);
    return true;
  }
});
