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
  addEmulator: (system) => ipcRenderer.invoke('emu:add', system),
  removeEmulator: (system) => ipcRenderer.invoke('emu:remove', system),
  addRomFolder: (system, emulatorPath) => ipcRenderer.invoke('rom:addFolder', system, emulatorPath)
});
