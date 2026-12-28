'use strict';
const { app, BrowserWindow, ipcMain, dialog, shell, nativeImage } = require('electron');
const fs = require('fs');
const path = require('path');
const { spawn, execFile } = require('child_process');
const { MARK_CATALOG, markCatalogById, markCatalogByName } = require('./catalog');
const detect = require('./detect');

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
    const parsed = JSON.parse(fs.readFileSync(DATA_FILE, 'utf8'));
    if (parsed && Array.isArray(parsed.items)) store = parsed;
    if (!Array.isArray(store.emulators)) store.emulators = [];
  } catch (e) { /* first run */ }
  if (migrateStore()) saveStore();
}
/* Data from earlier versions stays valid: a hand-written system
 * ("PS2") becomes the catalog systemId when it matches; the rest stays. */
function migrateStore() {
  let changed = false;
  for (const emu of store.emulators) {
    if (emu.systemId === undefined) {
      const sys = markCatalogByName(emu.system);
      emu.systemId = sys ? sys.id : null;
      if (sys) emu.system = sys.short;
      changed = true;
    }
  }
  for (const item of store.items) {
    if (item.type === 'rom' && item.systemId === undefined) {
      const sys = markCatalogByName(item.system);
      item.systemId = sys ? sys.id : null;
      if (sys) item.system = sys.short;
      changed = true;
    }
  }
  return changed;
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
function emulatorFor(item) {
  if (item.systemId) {
    const bySystem = store.emulators.find(e => e.systemId === item.systemId);
    if (bySystem) return bySystem.exe;
}
  if (item.emulatorPath) return item.emulatorPath; // ROM from an earlier version
  const legacy = store.emulators.find(e => !e.systemId && e.system === item.system);
  return legacy ? legacy.exe : null;
}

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
    id: newId(), type: 'exe', name: detect.prettyName(filePath), path: filePath,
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
      const emulatorPath = emulatorFor(item);
      const sys = markCatalogById(item.systemId);
      if (!emulatorPath) {
        return { ok: false, needsEmulator: item.systemId || null,
          error: 'Falta escolher o emulador de ' + (sys ? sys.short : item.system || 'emulador') +
            (sys ? ' (sugerido: ' + sys.emulator + ')' : '') + '.' };
      }
      if (!fs.existsSync(emulatorPath)) {
        return { ok: false, needsEmulator: item.systemId || null,
          error: 'Emulador não encontrado: ' + emulatorPath };
      }
      if (!fs.existsSync(item.path)) {
        return { ok: false, error: 'Jogo não encontrado: ' + item.path };
      }
      const child = spawn(emulatorPath, detect.launchArgs(emulatorPath, item.path), {
        detached: true, stdio: 'ignore',
        cwd: path.dirname(emulatorPath)
      });
      child.on('error', () => { /* the toast already reported the launch */ });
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

// ---------------------------------------------------------------- IPC: emulators
/* Choose (once) the emulator .exe for a catalog system. */
ipcMain.handle('emu:choose', async (_e, systemId) => {
  const sys = markCatalogById(systemId);
  if (!sys) return null;
  const res = await dialog.showOpenDialog(win, {
    title: 'Emulador de ' + sys.short + ' (sugerido: ' + sys.emulator + ')',
    properties: ['openFile'],
    filters: [
      { name: 'Executável', extensions: process.platform === 'win32' ? ['exe'] : ['*'] },
      { name: 'Todos os arquivos', extensions: ['*'] }
    ]
  });
  if (res.canceled || !res.filePaths.length) return null;
  const entry = { systemId: sys.id, system: sys.short, exe: res.filePaths[0] };
  store.emulators = store.emulators.filter(e => e.systemId !== sys.id);
  store.emulators.push(entry);
  saveStore();
  return entry;
});

ipcMain.handle('emu:remove', (_e, systemId, system) => {
  store.emulators = store.emulators.filter(e =>
    systemId ? e.systemId !== systemId : !(!e.systemId && e.system === system));
  saveStore();
  return true;
});

// ---------------------------------------------------------------- IPC: ROMs
/* Step 1: pick the folder and detect the systems (saving nothing). */
ipcMain.handle('rom:scanFolder', async () => {
  const res = await dialog.showOpenDialog(win, {
    title: 'Pasta de ROMs (pode ter subpastas por sistema)',
    properties: ['openDirectory']
  });
  if (res.canceled || !res.filePaths.length) return null;
  const folder = res.filePaths[0];
  let entries;
  try { entries = detect.scanRomFolder(folder); }
  catch (e) { return { folder, error: String(e.message || e), entries: [] }; }
  const existing = new Set(store.items.filter(i => i.type === 'rom').map(i => i.path));
  for (const entry of entries) entry.already = existing.has(entry.path);
  return { folder, entries };
});

/* Step 2: save the detected games. choices: {ext: systemId} for the
 * ambiguous ones the user decided; with no choice, ambiguous ones stay out. */
ipcMain.handle('rom:commit', (_e, entries, choices) => {
  const added = [];
  let skippedAmbiguous = 0;
  for (const entry of entries || []) {
    if (!entry || typeof entry.path !== 'string') continue;
    const systemId = entry.systemId || (choices && choices[entry.ext]) || null;
    const sys = markCatalogById(systemId);
    if (!sys) { skippedAmbiguous++; continue; }
    if (entry.candidates && entry.candidates.length &&
        !entry.candidates.includes(systemId)) continue;
    if (detect.isSkippableFile(path.basename(entry.path))) continue;
    if (!entry.isFolder && !sys.exts.includes(entry.ext)) continue;
    if (!fs.existsSync(entry.path)) continue;
    if (store.items.some(i => i.type === 'rom' && i.path === entry.path)) continue;
    const item = {
      id: newId(), type: 'rom', name: entry.name || detect.prettyName(entry.path),
      rawName: entry.rawName || entry.name || '',
      path: entry.path, systemId: sys.id, system: sys.short,
      cover: null, originalCover: null, coverChecked: false,
      favorite: false, lastPlayed: 0
    };
    store.items.push(item); added.push(item);
  }
  saveStore();
  return { added, skippedAmbiguous };
});

/* Fix the system of a game already in the grid (game menu). */
ipcMain.handle('rom:setSystem', (_e, id, systemId) => {
  const item = store.items.find(i => i.id === id);
  const sys = markCatalogById(systemId);
  if (!item || !sys) return null;
  const wasOriginal = !item.cover || item.cover === item.originalCover;
  item.systemId = sys.id;
  item.system = sys.short;
  item.originalCover = null;
  item.coverChecked = false;
  if (wasOriginal) item.cover = null;
  saveStore();
  return item;
});

// ---------------------------------------------------------------- IPC: Libretro covers
const coverIndexCache = new Map(); // systemId -> {at, names}
const COVER_INDEX_TTL = 30 * 24 * 60 * 60 * 1000;

async function libretroIndex(sys) {
  const cached = coverIndexCache.get(sys.id);
  if (cached && Date.now() - cached.at < COVER_INDEX_TTL) return cached.names;
  const cacheFile = path.join(path.dirname(DATA_FILE), 'capas-libretro-' + sys.id + '.json');
  try {
    const saved = JSON.parse(fs.readFileSync(cacheFile, 'utf8'));
    if (saved && Array.isArray(saved.names) && Date.now() - saved.at < COVER_INDEX_TTL) {
      coverIndexCache.set(sys.id, saved);
      return saved.names;
    }
  } catch (e) { /* no disk cache */ }
  const url = 'https://thumbnails.libretro.com/' +
    encodeURIComponent(sys.libretro) + '/Named_Boxarts/';
  const res = await fetch(url, { signal: AbortSignal.timeout(20000) });
  if (!res.ok) throw new Error('Libretro respondeu ' + res.status);
  const html = await res.text();
  const names = [];
  const re = /href="([^"]+\.png)"/gi;
  let m;
  while ((m = re.exec(html)) !== null) {
    try { names.push(decodeURIComponent(m[1])); } catch (e) { names.push(m[1]); }
  }
  const entry = { at: Date.now(), names };
  coverIndexCache.set(sys.id, entry);
  try { fs.writeFileSync(cacheFile, JSON.stringify(entry), 'utf8'); } catch (e) { /* ok */ }
  return names;
}

/* Fetches the Libretro cover for the given games (or all without one).
 * The found cover becomes the original cover: "restore original" still works. */
ipcMain.handle('cover:fetchLibretro', async (_e, ids) => {
  const targets = store.items.filter(i =>
    i.type === 'rom' && i.systemId &&
    (!ids || !ids.length || ids.includes(i.id)) &&
    (!i.originalCover || (ids && ids.includes(i.id))));
  let found = 0, checked = 0;
  const bySystem = new Map();
  for (const item of targets) {
    if (!bySystem.has(item.systemId)) bySystem.set(item.systemId, []);
    bySystem.get(item.systemId).push(item);
  }
  for (const [systemId, items] of bySystem) {
    const sys = markCatalogById(systemId);
    let names = null;
    try { names = await libretroIndex(sys); } catch (e) { names = null; }
    if (!names) continue; // no network: try again another time
    for (const item of items) {
      checked++;
      const file = detect.matchCover(names, item.rawName || item.name, item.name);
      item.coverChecked = true;
      if (file) {
        const url = 'https://thumbnails.libretro.com/' +
          encodeURIComponent(sys.libretro) + '/Named_Boxarts/' + encodeURIComponent(file);
        const wasOriginal = !item.cover || item.cover === item.originalCover;
        item.originalCover = url;
        if (wasOriginal) item.cover = url;
        found++;
      }
    }
  }
  if (checked) saveStore();
  return { found, checked };
});
