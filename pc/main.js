'use strict';
const { app, BrowserWindow, ipcMain, dialog, shell, nativeImage } = require('electron');
const fs = require('fs');
const path = require('path');
const { spawn, execFile } = require('child_process');

// ---------------------------------------------------------------- data
// Portable: data next to the .exe when possible; otherwise AppData (userData).
function dataDir() {
  const portableDir = process.env.PORTABLE_EXECUTABLE_DIR;
  if (portableDir) {
    const dir = path.join(portableDir, 'M.A.R.K-dados');
    try { fs.mkdirSync(dir, { recursive: true }); return dir; } catch (e) { /* falls back to userData */ }
  }
  return app.getPath('userData');
}
let DATA_FILE = null;
let store = { items: [], emulators: [] }; // emulators: [{system, exe}]

function loadStore() {
  DATA_FILE = path.join(dataDir(), 'mark-dados.json');
  try {
    const raw = fs.readFileSync(DATA_FILE, 'utf8');
    const parsed = JSON.parse(raw);
    if (parsed && Array.isArray(parsed.items)) store = parsed;
    if (!Array.isArray(store.emulators)) store.emulators = [];
  } catch (e) { /* first run */ }
}
function saveStore() {
  try {
    fs.mkdirSync(path.dirname(DATA_FILE), { recursive: true });
    fs.writeFileSync(DATA_FILE, JSON.stringify(store, null, 2), 'utf8');
  } catch (e) { console.error('salvar dados:', e); }
}
function newId() { return Date.now().toString(36) + Math.random().toString(36).slice(2, 8); }

// ---------------------------------------------------------------- window
let win = null;
function createWindow() {
  win = new BrowserWindow({
    width: 1280, height: 800, minWidth: 760, minHeight: 520,
    backgroundColor: '#0b0b0d',
    title: 'M.A.R.K',
    icon: path.join(__dirname, 'assets', 'icon.png'),
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });
  win.removeMenu();
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
}

app.whenReady().then(() => {
  loadStore();
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });

// ---------------------------------------------------------------- helpers
async function fileIconDataUrl(filePath) {
  try {
    const img = await app.getFileIcon(filePath, { size: 'large' });
    if (img && !img.isEmpty()) return img.toDataURL();
  } catch (e) { /* no icon */ }
  return null;
}
function prettyName(filePath) {
  let base = path.basename(filePath);
  base = base.replace(/\.(exe|lnk|bat|cmd|url|iso|cue|bin|chd|rvz|wbfs|nsp|xci|3ds|cia|nds|gba|gbc|gb|sfc|smc|nes|md|gen|z64|n64|v64|pbp|cso|gcm|gcz|wad|elf|dol)$/i, '');
  base = base.replace(/[_]+/g, ' ').replace(/\s+/g, ' ').trim();
  // strips common ROM tags: (USA), [b], etc.
  base = base.replace(/\s*[\(\[][^\)\]]*[\)\]]\s*/g, ' ').replace(/\s+/g, ' ').trim();
  return base || path.basename(filePath);
}
const ROM_EXTS = new Set(['.iso', '.cue', '.bin', '.chd', '.rvz', '.wbfs', '.nsp', '.xci',
  '.3ds', '.cia', '.nds', '.gba', '.gbc', '.gb', '.sfc', '.smc', '.nes', '.md', '.gen',
  '.z64', '.n64', '.v64', '.pbp', '.cso', '.gcm', '.gcz', '.wad', '.elf', '.dol', '.zip', '.7z']);

// ---------------------------------------------------------------- IPC: library
ipcMain.handle('store:get', () => store);

ipcMain.handle('item:addExe', async () => {
  const res = await dialog.showOpenDialog(win, {
    title: 'Adicionar jogo (.exe, atalho ou arquivo)',
    properties: ['openFile'],
    filters: [
      { name: 'Jogos e atalhos', extensions: ['exe', 'lnk', 'bat', 'cmd', 'url'] },
      { name: 'Todos os arquivos', extensions: ['*'] }
    ]
  });
  if (res.canceled || !res.filePaths.length) return null;
  const filePath = res.filePaths[0];
  const icon = await fileIconDataUrl(filePath);
  const item = {
    id: newId(), type: 'exe', name: prettyName(filePath), path: filePath,
    cover: icon, originalCover: icon, favorite: false, lastPlayed: 0
  };
  store.items.push(item); saveStore();
  return item;
});

ipcMain.handle('item:update', (_e, id, patch) => {
  const item = store.items.find(i => i.id === id);
  if (!item) return null;
  Object.assign(item, patch);
  saveStore();
  return item;
});

ipcMain.handle('item:remove', (_e, id) => {
  store.items = store.items.filter(i => i.id !== id);
  saveStore();
  return true;
});

ipcMain.handle('item:changeCover', async (_e, id) => {
  const item = store.items.find(i => i.id === id);
  if (!item) return null;
  const res = await dialog.showOpenDialog(win, {
    title: 'Escolher capa',
    properties: ['openFile'],
    filters: [{ name: 'Imagens', extensions: ['png', 'jpg', 'jpeg', 'webp', 'bmp', 'gif'] }]
  });
  if (res.canceled || !res.filePaths.length) return null;
  try {
    let img = nativeImage.createFromPath(res.filePaths[0]);
    if (img.isEmpty()) return null;
    const size = img.getSize();
    const maxW = 600;
    if (size.width > maxW) img = img.resize({ width: maxW });
    item.cover = img.toDataURL();
    saveStore();
    return item;
  } catch (e) { return null; }
});

ipcMain.handle('item:launch', async (_e, id) => {
  const item = store.items.find(i => i.id === id);
  if (!item) return { ok: false, error: 'Jogo não encontrado.' };
  try {
    if (item.type === 'steam') {
      await shell.openExternal('steam://rungameid/' + item.steamAppId);
    } else if (item.type === 'rom') {
      if (!item.emulatorPath || !fs.existsSync(item.emulatorPath)) {
        return { ok: false, error: 'Emulador não encontrado: ' + (item.emulatorPath || '(nenhum)') };
      }
      const child = spawn(item.emulatorPath, [item.path], {
        detached: true, stdio: 'ignore',
        cwd: path.dirname(item.emulatorPath)
      });
      child.unref();
    } else {
      const err = await shell.openPath(item.path);
      if (err) return { ok: false, error: err };
    }
    item.lastPlayed = Date.now();
    saveStore();
    return { ok: true };
  } catch (e) {
    return { ok: false, error: String(e && e.message || e) };
  }
});

// ---------------------------------------------------------------- IPC: Steam
function steamRootCandidates() {
  const roots = [];
  if (process.platform === 'win32') {
    roots.push('C:\\Program Files (x86)\\Steam', 'C:\\Program Files\\Steam');
  } else {
    const home = require('os').homedir();
    roots.push(path.join(home, '.steam', 'steam'),
      path.join(home, '.local', 'share', 'Steam'));
  }
  return roots;
}
function steamPathFromRegistry() {
  return new Promise(resolve => {
    if (process.platform !== 'win32') return resolve(null);
    execFile('reg', ['query', 'HKCU\\Software\\Valve\\Steam', '/v', 'SteamPath'],
      { windowsHide: true }, (err, stdout) => {
        if (err || !stdout) return resolve(null);
        const m = stdout.match(/SteamPath\s+REG_SZ\s+(.+)/i);
        resolve(m ? m[1].trim().replace(/\//g, '\\') : null);
      });
  });
}
function parseVdfLibraries(vdfText) {
  const libs = [];
  const re = /"path"\s+"([^"]+)"/g;
  let m;
  while ((m = re.exec(vdfText)) !== null) libs.push(m[1].replace(/\\\\/g, '\\'));
  return libs;
}
function parseAcf(text) {
  const appid = (text.match(/"appid"\s+"(\d+)"/) || [])[1];
  const name = (text.match(/"name"\s+"([^"]+)"/) || [])[1];
  return appid && name ? { appid, name } : null;
}

ipcMain.handle('steam:detect', async () => {
  const roots = [];
  const reg = await steamPathFromRegistry();
  if (reg) roots.push(reg);
  roots.push(...steamRootCandidates());

  const steamappsDirs = new Set();
  for (const root of roots) {
    const main = path.join(root, 'steamapps');
    if (fs.existsSync(main)) steamappsDirs.add(main);
    const vdf = path.join(main, 'libraryfolders.vdf');
    try {
      if (fs.existsSync(vdf)) {
        for (const lib of parseVdfLibraries(fs.readFileSync(vdf, 'utf8'))) {
          const dir = path.join(lib, 'steamapps');
          if (fs.existsSync(dir)) steamappsDirs.add(dir);
        }
      }
    } catch (e) { /* ignore unreadable library */ }
  }

  const found = new Map();
  for (const dir of steamappsDirs) {
    let files = [];
    try { files = fs.readdirSync(dir); } catch (e) { continue; }
    for (const f of files) {
      if (!/^appmanifest_\d+\.acf$/i.test(f)) continue;
      try {
        const info = parseAcf(fs.readFileSync(path.join(dir, f), 'utf8'));
        // 228980 = Steamworks Common Redistributables, not a game
        if (info && info.appid !== '228980') found.set(info.appid, info.name);
      } catch (e) { /* ignore */ }
    }
  }
  const existing = new Set(store.items.filter(i => i.type === 'steam').map(i => String(i.steamAppId)));
  return [...found.entries()]
    .map(([appid, name]) => ({ appid, name, already: existing.has(appid) }))
    .sort((a, b) => a.name.localeCompare(b.name));
});

ipcMain.handle('steam:add', (_e, games) => {
  const added = [];
  for (const g of games || []) {
    if (store.items.some(i => i.type === 'steam' && String(i.steamAppId) === String(g.appid))) continue;
    const cover = 'https://cdn.cloudflare.steamstatic.com/steam/apps/' + g.appid + '/library_600x900.jpg';
    const item = {
      id: newId(), type: 'steam', name: g.name, steamAppId: String(g.appid),
      cover, originalCover: cover, favorite: false, lastPlayed: 0
    };
    store.items.push(item); added.push(item);
  }
  saveStore();
  return added;
});

// ---------------------------------------------------------------- IPC: emulators / ROMs
ipcMain.handle('emu:add', async (_e, system) => {
  const res = await dialog.showOpenDialog(win, {
    title: 'Escolher o emulador' + (system ? ' de ' + system : ''),
    properties: ['openFile'],
    filters: [
      { name: 'Executável', extensions: process.platform === 'win32' ? ['exe'] : ['*'] },
      { name: 'Todos os arquivos', extensions: ['*'] }
    ]
  });
  if (res.canceled || !res.filePaths.length) return null;
  const exe = res.filePaths[0];
  const entry = { system: system || prettyName(exe), exe };
  store.emulators = store.emulators.filter(e => e.system !== entry.system);
  store.emulators.push(entry);
  saveStore();
  return entry;
});

ipcMain.handle('emu:remove', (_e, system) => {
  store.emulators = store.emulators.filter(e => e.system !== system);
  saveStore();
  return true;
});

ipcMain.handle('rom:addFolder', async (_e, system, emulatorPath) => {
  const res = await dialog.showOpenDialog(win, {
    title: 'Pasta de ROMs' + (system ? ' (' + system + ')' : ''),
    properties: ['openDirectory']
  });
  if (res.canceled || !res.filePaths.length) return null;
  const folder = res.filePaths[0];
  const added = [];
  let files = [];
  try { files = fs.readdirSync(folder, { withFileTypes: true }); } catch (e) { return { added: 0, error: String(e.message || e) }; }
  for (const f of files) {
    if (!f.isFile()) continue;
    const ext = path.extname(f.name).toLowerCase();
    if (!ROM_EXTS.has(ext)) continue;
    if (/bios/i.test(f.name)) continue;
    const full = path.join(folder, f.name);
    if (store.items.some(i => i.type === 'rom' && i.path === full)) continue;
    const item = {
      id: newId(), type: 'rom', name: prettyName(f.name), path: full,
      system: system || 'Emulador', emulatorPath: emulatorPath || '',
      cover: null, originalCover: null, favorite: false, lastPlayed: 0
    };
    store.items.push(item); added.push(item);
  }
  saveStore();
  return { added: added.length, folder };
});
