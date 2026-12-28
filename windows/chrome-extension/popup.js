const statusEl = document.getElementById('status');
const syncBtn = document.getElementById('btn-sync-tab');

function refreshHealth() {
  chrome.runtime.sendMessage({ type: 'CATNIP_HEALTH' }, (res) => {
    if (res && res.ok) {
      statusEl.innerHTML = `🟢 เชื่อมต่อแอป Windows สำเร็จ!<br/>โควต้ารวมตอนนี้: <b style="color:#34f5b5">${res.data?.pct ?? '-'}%</b> (ซิงค์อัตโนมัติทุก 25 วิ)`;
    } else {
      statusEl.innerHTML = '🔴 ยังไม่พบแอป Catnip Quota Jar<br/>กรุณาเปิดแอป <b>Catnip Quota Jar</b> บน Windows ก่อนครับ';
    }
  });
}

syncBtn.addEventListener('click', async () => {
  statusEl.textContent = '⏳ กำลังอ่านข้อมูลโควต้าจากแท็บปัจจุบัน...';
  try {
    const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
    if (!tab || !tab.id) {
      statusEl.textContent = '⚠️ ไม่พบแท็บที่เปิดอยู่';
      return;
    }
    const [{ result }] = await chrome.scripting.executeScript({
      target: { tabId: tab.id },
      func: () => ({
        url: location.href,
        text: (document.body && document.body.innerText ? document.body.innerText : '').trim().slice(0, 16000)
      })
    });
    if (!result || !result.text) {
      statusEl.textContent = '⚠️ ไม่พบข้อความโควต้าบนหน้านี้';
      return;
    }
    if (/\/ai\/credits(?:\?|$|\/)|\/docs\/|\/about\/|\/terms/i.test(result.url || '')) {
      statusEl.textContent = '⚠️ หน้านี้คือหน้าซื้อเครดิต/เอกสาร ไม่ใช่หน้าโควต้า — กดปุ่ม 💎 AI Activity หรือ 🚀 Antigravity ด้านล่างแทนครับ';
      return;
    }
    chrome.runtime.sendMessage(
      {
        type: 'CATNIP_SYNC',
        url: result.url,
        text: result.text,
        sourceLabel: '🟢 Chrome/Edge Live Sync'
      },
      (resp) => {
        if (resp && resp.ok) {
          statusEl.innerHTML = `✅ ส่งข้อมูลโควต้าเข้าแอป Catnip เรียบร้อย!<br/>โควต้ารวม: <b style="color:#34f5b5">${resp.data?.pct ?? '-'}%</b>`;
        } else {
          statusEl.textContent = '🔴 ส่งไม่สำเร็จ — กรุณาเปิดแอป Catnip Quota Jar บน Windows ก่อนครับ';
        }
      }
    );
  } catch (e) {
    statusEl.textContent = '⚠️ หน้านี้ไม่รองรับการอ่านข้อความ (ให้เปิดหน้า Google AI Credits / Flow / Gemini ก่อนครับ)';
  }
});

refreshHealth();
