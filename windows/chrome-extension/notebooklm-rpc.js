(function () {
  // Runs in MAIN world on notebooklm.google.com / notebook.google.com so window.WIZ_global_data is directly accessible!
  async function fetchNotebookLmQuota() {
    try {
      const wiz = window.WIZ_global_data || {};
      const at = wiz.SNlM0e;
      const fsid = wiz.FdrFJe;
      const bl = wiz.cfb2h;
      if (!at || !fsid || !bl) return;

      const url = `/_/LabsTailwindUi/data/batchexecute?rpcids=EylDcb&source-path=%2F&bl=${encodeURIComponent(bl)}&f.sid=${encodeURIComponent(fsid)}&hl=th&rt=c`;
      const body = new URLSearchParams({
        'f.req': JSON.stringify([[['EylDcb', '[]', null, 'generic']]]),
        at
      });

      const res = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body: body.toString(),
        credentials: 'include'
      });
      if (!res.ok) return;

      const text = await res.text();
      const line = text.split('\n').find((l) => l.includes('"wrb.fr"') && l.includes('"EylDcb"'));
      if (!line) return;

      const outer = JSON.parse(line);
      const payload = JSON.parse(outer[0][2]);
      const rawWindows = Array.isArray(payload && payload[1]) ? payload[1] : [];
      if (!rawWindows.length) return;

      const notebooklmWindows = rawWindows
        .map((w) => ({
          type: w[4], // 1 = 5-hour rolling, 2 = 7-day weekly
          remainingPercent: typeof w[7] === 'number' ? w[7] : null,
          resetAtEpochSec: w[5] && typeof w[5][0] === 'number' ? w[5][0] : null
        }))
        .filter((w) => w.remainingPercent !== null);

      if (notebooklmWindows.length) {
        window.postMessage(
          {
            __catnipNotebookLmQuota: true,
            url: location.href,
            notebooklmWindows
          },
          location.origin
        );
      }
    } catch (_) {
      // Silently fall back to DOM scraper if internal RPC schema changes
    }
  }

  setTimeout(fetchNotebookLmQuota, 2500);
  setInterval(fetchNotebookLmQuota, 60000);
  window.addEventListener('message', (ev) => {
    if (ev && ev.data && ev.data.__catnipRequestNotebookLm) {
      fetchNotebookLmQuota();
    }
  });
})();
