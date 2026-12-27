const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('catnipDesktop', {
  isElectron: true,
  setExpanded: (expand) => ipcRenderer.invoke('catnip:set-expanded', expand),
  hideToTray: () => ipcRenderer.invoke('catnip:hide-to-tray'),
  getSkipTaskbar: () => ipcRenderer.invoke('catnip:get-skip-taskbar'),
  setSkipTaskbar: (enabled) => ipcRenderer.invoke('catnip:set-skip-taskbar', enabled),
  moveBy: (dx, dy) => ipcRenderer.invoke('catnip:move-by', dx, dy),
  getAutoStart: () => ipcRenderer.invoke('catnip:get-auto-start'),
  setAutoStart: (enabled) => ipcRenderer.invoke('catnip:set-auto-start', enabled),
  openExternal: (url) => ipcRenderer.invoke('catnip:open-external', url),
  loadState: () => ipcRenderer.invoke('catnip:load-state'),
  saveState: (jsonStr) => ipcRenderer.invoke('catnip:save-state', jsonStr),
  probeLocalCli: () => ipcRenderer.invoke('catnip:probe-local-cli'),
  listenWindowsMic: () => ipcRenderer.invoke('catnip:listen-windows-mic'),
  stopWindowsMic: () => ipcRenderer.invoke('catnip:stop-windows-mic'),
  triggerWinVoiceTyping: () => ipcRenderer.invoke('catnip:trigger-win-voice-typing'),
  transcribeAudioGemini: (apiKey, mimeType, base64Audio) =>
    ipcRenderer.invoke('catnip:transcribe-audio-gemini', { apiKey, mimeType, base64Audio }),
  updateTrayStatus: (info) => ipcRenderer.invoke('catnip:update-tray-status', info),
  openGoogleSyncWindow: (url) => ipcRenderer.invoke('catnip:open-google-sync', url),
  syncLiveNow: (opts) => ipcRenderer.invoke('catnip:sync-live-now', opts),
  getGoogleSessionStatus: () => ipcRenderer.invoke('catnip:google-session-status'),
  onLiveSyncData: (cb) => ipcRenderer.on('catnip:live-sync-data', (_e, payload) => cb(payload)),
  onCommand: (cb) => ipcRenderer.on('catnip:command', (_e, cmd) => cb(cmd)),
  onAutoStartChanged: (cb) => ipcRenderer.on('catnip:autostart-changed', (_e, val) => cb(val)),
  onSkipTaskbarChanged: (cb) => ipcRenderer.on('catnip:skiptaskbar-changed', (_e, val) => cb(val))
});
