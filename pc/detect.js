'use strict';
/*
 * M.A.R.K ROM and cover detection — pure logic (no Electron),
 * so it can be tested outside the app.
 */
const fs = require('fs');
const path = require('path');
const { MARK_CATALOG, markCatalogById } = require('./catalog');

/* ---------------------------------------------------------- folders */
function segmentTokens(segment) {
  return String(segment).toLowerCase().split(/[^a-z0-9]+/).filter(Boolean);
}

/* System indicated by a folder name ("PS2", "snes roms"...), or null. */
function hintFromSegment(segment) {
  const tokens = segmentTokens(segment);
  if (!tokens.length) return null;
  const joined = tokens.join('');
  let best = null; // {id, score}
  for (const sys of MARK_CATALOG) {
    for (const alias of sys.folders) {
      const aliasTokens = segmentTokens(alias);
      const aliasJoined = aliasTokens.join('');
      let matched = false;
      if (aliasTokens.length > 1) {
        matched = aliasTokens.every(t => tokens.includes(t)) || joined === aliasJoined;
      } else if (tokens.includes(aliasJoined)) {
        matched = true;
      } else if (aliasJoined.length >= 3 && joined.includes(aliasJoined)) {
        matched = true; // "ps2roms", "romsps2", "mysnesgames"
      }
      if (matched && (!best || aliasJoined.length > best.score)) {
        best = { id: sys.id, score: aliasJoined.length };
      }
    }
  }
  return best ? best.id : null;
}

/* segments: folder names from the chosen root to the file's folder.
 * The folder closest to the file wins. */
function folderHint(segments) {
  for (let i = segments.length - 1; i >= 0; i--) {
    const hint = hintFromSegment(segments[i]);
    if (hint) return hint;
  }
  return null;
}

/* ---------------------------------------------------------- files */
function candidatesForExt(ext) {
  return MARK_CATALOG.filter(s => s.exts.includes(ext)).map(s => s.id);
}

/* BIOS and companion tracks never enter the grid. */
function isSkippableFile(name) {
  const lower = name.toLowerCase();
  if (/bios/.test(lower)) return true;
  if (/^scph\d/.test(lower)) return true;              // PS1 BIOS
  if (/^dc_(boot|flash)\.bin$/.test(lower)) return true; // Dreamcast BIOS
  if (/^boot\.bin$/.test(lower)) return true;
  if (/\(track\s*\d+\)/i.test(name)) return true;      // .cue/.gdi track
  if (/^track\d+\./i.test(name)) return true;
  return false;
}

function prettyName(fileName) {
  let base = path.basename(fileName);
  base = base.replace(/\.[a-z0-9]{2,4}$/i, '');
  base = base.replace(/[_]+/g, ' ').replace(/\s+/g, ' ').trim();
  base = base.replace(/\s*[\(\[][^\)\]]*[\)\]]\s*/g, ' ').replace(/\s+/g, ' ').trim();
  return base || path.basename(fileName);
}
function rawName(fileName) {
  return path.basename(fileName).replace(/\.[a-z0-9]{2,4}$/i, '');
}

/* PS3 game folder (extracted disc or PSN): has the executable inside. */
function isPs3GameDir(dir) {
  const probes = [
    path.join(dir, 'PS3_GAME', 'USRDIR', 'EBOOT.BIN'),
    path.join(dir, 'USRDIR', 'EBOOT.BIN'),
    path.join(dir, 'PS3_DISC.SFB')
  ];
  return probes.some(p => { try { return fs.existsSync(p); } catch (e) { return false; } });
}

const SKIP_DIRS = new Set(['bios', 'node_modules', '__macosx',
  '$recycle.bin', 'system volume information']);
const MAX_DEPTH = 5;
const MAX_ENTRIES = 5000;

/*
 * Scans the chosen folder (and subfolders) and returns the games found:
 *   { path, name, rawName, ext, isFolder, systemId, candidates, hint }
 * systemId null = ambiguous (extension of several systems, no folder
 * clue): the user chooses the system before adding.
 */
function scanRomFolder(root) {
  const entries = [];
  const rootName = path.basename(root.replace(/[\\/]+$/, '')) || root;

  function addFile(full, fileName, segments, cueStems, hasGdi) {
    const ext = path.extname(fileName).slice(1).toLowerCase();
    if (!ext || isSkippableFile(fileName)) return;
    const stem = fileName.slice(0, fileName.length - ext.length - 1).toLowerCase();
    // A .bin/.img accompanying a same-named .cue is a track, not a game.
    if ((ext === 'bin' || ext === 'img') && cueStems.has(stem)) return;
    if (ext === 'bin' && hasGdi && /track/i.test(fileName)) return;
    const candidates = candidatesForExt(ext);
    if (!candidates.length) return;
    const hint = folderHint(segments);
    let systemId = null;
    if (candidates.length === 1) systemId = candidates[0];
    else if (hint && candidates.includes(hint)) systemId = hint;
    entries.push({
      path: full, name: prettyName(fileName), rawName: rawName(fileName),
      ext, isFolder: false, systemId, candidates, hint
    });
  }

  function walk(dir, depth, segments) {
    if (entries.length >= MAX_ENTRIES) return;
    if (isPs3GameDir(dir)) {
      entries.push({
        path: dir, name: prettyName(path.basename(dir)),
        rawName: path.basename(dir), ext: '', isFolder: true,
        systemId: 'ps3', candidates: ['ps3'], hint: 'ps3'
      });
      return; // do not descend into the game
    }
    let items = [];
    try { items = fs.readdirSync(dir, { withFileTypes: true }); } catch (e) { return; }
    const cueStems = new Set(items
      .filter(f => f.isFile() && /\.cue$/i.test(f.name))
      .map(f => f.name.replace(/\.cue$/i, '').toLowerCase()));
    const hasGdi = items.some(f => f.isFile() && /\.gdi$/i.test(f.name));
    for (const f of items) {
      if (entries.length >= MAX_ENTRIES) return;
      const full = path.join(dir, f.name);
      if (f.isDirectory()) {
        const lower = f.name.toLowerCase();
        if (depth >= MAX_DEPTH || lower.startsWith('.') || SKIP_DIRS.has(lower)) continue;
        walk(full, depth + 1, segments.concat(f.name));
      } else if (f.isFile()) {
        addFile(full, f.name, segments, cueStems, hasGdi);
      }
    }
  }

  walk(root, 0, [rootName]);
  entries.sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'));
  return entries;
}

/* ---------------------------------------------------------- launching */
/* Arguments to open the game in the emulator the user chose.
 * Only known, reliable flags: Dolphin takes -b -e <file>.
 * RPCS3 gets the game folder / EBOOT.BIN / .iso as a plain argument. */
function launchArgs(emulatorPath, gamePath) {
  const exe = path.basename(emulatorPath || '').toLowerCase();
  if (exe.includes('dolphin')) return ['-b', '-e', gamePath];
  return [gamePath];
}

/* ---------------------------------------------------------- Libretro covers */
function normalizeTitle(s) {
  let t = String(s || '').replace(/\.png$/i, '');
  t = t.replace(/\s*[\(\[][^\)\]]*[\)\]]/g, ' '); // drop (USA), [b], (Disc 1)...
  t = t.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  const article = t.trim().match(/^(.+?),\s*(the|a|an)\b(.*)$/);
  if (article) t = article[2] + ' ' + article[1] + article[3];
  t = t.replace(/&/g, ' and ').replace(/[^a-z0-9]+/g, ' ').trim();
  return t.replace(/\s+/g, ' ');
}

function coverScore(fileName) {
  const n = fileName.toLowerCase();
  let score = 0;
  if (/\(usa\)|\(world\)/.test(n)) score += 40;
  else if (/\(europe\)|\(brazil\)/.test(n)) score += 30;
  else if (/\(japan\)/.test(n)) score += 5;
  if (/\(disc 1\)|\(disc a\)/.test(n)) score += 10;
  if (/\(disc [2-9]\)/.test(n)) score -= 25;
  if (/beta|proto|demo|sample|unl/.test(n)) score -= 60;
  return score;
}

/* indexNames: file names from the system's Named_Boxarts folder.
 * Returns the cover file name matching the game, or null. */
function matchCover(indexNames, gameRawName, gameName) {
  const queries = [normalizeTitle(gameRawName), normalizeTitle(gameName)]
    .filter((q, i, a) => q && a.indexOf(q) === i);
  if (!queries.length || !indexNames || !indexNames.length) return null;

  const exact = [];
  let fuzzy = null; // {file, score}
  for (const file of indexNames) {
    const norm = normalizeTitle(file);
    if (!norm) continue;
    if (queries.includes(norm)) { exact.push(file); continue; }
    for (const q of queries) {
      const qTokens = new Set(q.split(' '));
      const fTokens = new Set(norm.split(' '));
      let common = 0;
      qTokens.forEach(t => { if (fTokens.has(t)) common++; });
      const jaccard = common / (qTokens.size + fTokens.size - common);
      const prefix = norm.startsWith(q) || q.startsWith(norm);
      const score = jaccard + (prefix ? 0.15 : 0);
      if (score >= 0.85 && (!fuzzy || score > fuzzy.score ||
          (score === fuzzy.score && coverScore(file) > coverScore(fuzzy.file)))) {
        fuzzy = { file, score };
      }
    }
  }
  if (exact.length) {
    exact.sort((a, b) => coverScore(b) - coverScore(a));
    return exact[0];
  }
  return fuzzy ? fuzzy.file : null;
}

module.exports = {
  hintFromSegment, folderHint, candidatesForExt, isSkippableFile,
  prettyName, rawName, isPs3GameDir, scanRomFolder, launchArgs,
  normalizeTitle, matchCover, markCatalogById
};
