const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('catnipDesktop', {
  isElectron: true,
  setExpanded: (expand) => ipcRenderer.invoke('catnip:set-expanded', expand),
  moveBy: (dx, dy) => ipcRenderer.invoke('catnip:move-by', dx, dy),
  getAutoStart: () => ipcRenderer.invoke('catnip:get-auto-start'),
  setAutoStart: (enabled) => ipcRenderer.invoke('catnip:set-auto-start', enabled),
  openExternal: (url) => ipcRenderer.invoke('catnip:open-external', url),
  loadState: () => ipcRenderer.invoke('catnip:load-state'),
  saveState: (jsonStr) => ipcRenderer.invoke('catnip:save-state', jsonStr),
  probeLocalCli: () => ipcRenderer.invoke('catnip:probe-local-cli'),
  onCommand: (cb) => ipcRenderer.on('catnip:command', (_e, cmd) => cb(cmd)),
  onAutoStartChanged: (cb) => ipcRenderer.on('catnip:autostart-changed', (_e, val) => cb(val))
});
