(function () {
  let lastSentHash = '';

  function quickHash(str) {
    let h = 0;
    for (let i = 0; i < str.length; i++) {
      h = ((h << 5) - h + str.charCodeAt(i)) | 0;
    }
    return String(h);
  }

  const IGNORED_URL_RE = /\/ai\/credits(?:\?|$|\/)|\/docs\/|\/about\/|\/terms/i;

  function scrapeAndSend(force = false) {
    try {
      if (IGNORED_URL_RE.test(location.href)) return;
      if (!force && document.visibilityState === 'hidden') return;
      const text = (document.body && document.body.innerText ? document.body.innerText : '').trim().slice(0, 16000);
      if (text.length < 20) return;
      const hash = quickHash(location.href + '|' + text);
      if (!force && hash === lastSentHash) return;
      lastSentHash = hash;
      chrome.runtime.sendMessage({
        type: 'CATNIP_SYNC',
        url: location.href,
        text,
        sourceLabel: '🟢 Chrome/Edge Live Sync'
      });
    } catch (_) {}
  }

  // Initial sync after SPA renders, plus gentle live polling every 25s
  setTimeout(() => scrapeAndSend(true), 2200);
  setTimeout(() => scrapeAndSend(false), 6500);
  setInterval(() => scrapeAndSend(false), 25000);

  chrome.runtime.onMessage.addListener((msg, _sender, sendResponse) => {
    if (msg && msg.type === 'CATNIP_FORCE_SCRAPE') {
      const text = (document.body && document.body.innerText ? document.body.innerText : '').trim().slice(0, 16000);
      sendResponse({ url: location.href, text });
    }
  });
})();
