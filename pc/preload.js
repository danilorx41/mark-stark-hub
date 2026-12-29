'use strict';
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('mark', {
  getStore: () => ipcRenderer.invoke('store:get'),
  addExe: () => ipcRenderer.invoke('item:addExe'),
  updateItem: (id, patch) => ipcRenderer.invoke('item:update', id, patch),
  removeItem: (id) => ipcRenderer.invoke('item:remove', id),
  changeCover: (id) => ipcRenderer.invoke('item:changeCover', id),
  launch: (id) => ipcRenderer.invoke('item:launch', id),
  detectSteam: () => ipcRenderer.invoke('steam:detect'),
  addSteam: (games) => ipcRenderer.invoke('steam:add', games),
  chooseEmulator: (systemId) => ipcRenderer.invoke('emu:choose', systemId),
  removeEmulator: (systemId, system) => ipcRenderer.invoke('emu:remove', systemId, system),
  scanRomFolder: () => ipcRenderer.invoke('rom:scanFolder'),
  commitRoms: (entries, choices) => ipcRenderer.invoke('rom:commit', entries, choices),
  setRomSystem: (id, systemId) => ipcRenderer.invoke('rom:setSystem', id, systemId),
  fetchCovers: (ids) => ipcRenderer.invoke('cover:fetchLibretro', ids),
  getConsoleState: () => ipcRenderer.invoke('console:get'),
  setConsoleMode: (enabled) => ipcRenderer.invoke('console:set', enabled),
  closeApp: () => ipcRenderer.invoke('app:close'),
  onConsoleState: (cb) => ipcRenderer.on('console:state', (_e, state) => cb(state))
});
