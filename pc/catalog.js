'use strict';
/*
 * M.A.R.K universal system catalog (data-driven).
 * Shared between the main process (require) and the interface
 * (<script src="../catalog.js"> -> window.MARK_CATALOG).
 *
 * Each system:
 *   id        stable identifier saved in the local data
 *   name      full name (menus)
 *   short     short name (card badge and filter)
 *   exts      the system's file extensions (no dot, lowercase)
 *   folders   folder names indicating the system (detection)
 *   libretro  Libretro cover folder (Named_Boxarts)
 *   emulator  suggested PC emulator (guidance only; the user chooses)
 *
 * An extension present in several systems is ambiguous: the folder
 * name decides; with no folder clue, the user chooses when adding.
 * Special case: .pkg is PS3 and PS Vita (and PS4, which has no system
 * of its own here) — it stays in both catalogs, so the folder decides
 * (ps3/ -> PS3, psvita/ -> PS Vita) and, with no clue, the user chooses.
 * No ROM/BIOS/key/firmware is provided by the app.
 */
const MARK_CATALOG = [
  { id: 'psp', name: 'PlayStation Portable', short: 'PSP',
    exts: ['iso', 'cso', 'pbp', 'chd'],
    folders: ['psp', 'playstation portable', 'playstationportable'],
    libretro: 'Sony - PlayStation Portable', emulator: 'PPSSPP' },
  { id: 'ps2', name: 'PlayStation 2', short: 'PS2',
    exts: ['iso', 'chd', 'cso', 'zso', 'cue', 'bin', 'gz', 'nrg'],
    folders: ['ps2', 'playstation 2', 'playstation2'],
    libretro: 'Sony - PlayStation 2', emulator: 'PCSX2' },
  { id: 'ps3', name: 'PlayStation 3', short: 'PS3',
    exts: ['iso', 'pkg'],
    folders: ['ps3', 'playstation 3', 'playstation3'],
    libretro: 'Sony - PlayStation 3', emulator: 'RPCS3' },
  { id: 'psvita', name: 'PlayStation Vita', short: 'PS Vita',
    exts: ['vpk', 'pkg', 'psvita'],
    folders: ['psvita', 'vita', 'playstation vita'],
    libretro: 'Sony - PlayStation Vita', emulator: 'Vita3K' },
  { id: 'ps1', name: 'PlayStation 1', short: 'PS1',
    exts: ['cue', 'bin', 'chd', 'iso', 'pbp', 'm3u', 'ccd', 'img'],
    folders: ['ps1', 'psx', 'playstation 1', 'playstation1', 'playstation'],
    libretro: 'Sony - PlayStation', emulator: 'DuckStation' },
  { id: '3ds', name: 'Nintendo 3DS', short: '3DS',
    exts: ['3ds', 'cxi', 'cia', 'app'],
    folders: ['3ds', 'nintendo 3ds', 'n3ds'],
    libretro: 'Nintendo - Nintendo 3DS', emulator: 'Azahar' },
  { id: 'nds', name: 'Nintendo DS', short: 'NDS',
    exts: ['nds', 'dsi', 'srl', 'ids'],
    folders: ['nds', 'nintendo ds', 'ds'],
    libretro: 'Nintendo - Nintendo DS', emulator: 'melonDS' },
  { id: 'n64', name: 'Nintendo 64', short: 'N64',
    exts: ['z64', 'n64', 'v64', 'zip', '7z'],
    folders: ['n64', 'nintendo 64', 'nintendo64'],
    libretro: 'Nintendo - Nintendo 64', emulator: 'RMG' },
  { id: 'snes', name: 'Super Nintendo', short: 'SNES',
    exts: ['sfc', 'smc', 'fig', 'swc', 'zip', '7z'],
    folders: ['snes', 'super nintendo', 'supernintendo', 'super famicom'],
    libretro: 'Nintendo - Super Nintendo Entertainment System', emulator: 'Snes9x' },
  { id: 'nes', name: 'Nintendo (NES)', short: 'NES',
    exts: ['nes', 'fds', 'unf', 'unif', 'zip', '7z'],
    folders: ['nes', 'nintendinho', 'famicom'],
    libretro: 'Nintendo - Nintendo Entertainment System', emulator: 'Mesen' },
  { id: 'gba', name: 'Game Boy Advance', short: 'GBA',
    exts: ['gba', 'zip', '7z'],
    folders: ['gba', 'game boy advance', 'gameboy advance', 'gameboyadvance'],
    libretro: 'Nintendo - Game Boy Advance', emulator: 'mGBA' },
  { id: 'gbc', name: 'Game Boy Color', short: 'GBC',
    exts: ['gbc', 'zip', '7z'],
    folders: ['gbc', 'game boy color', 'gameboy color', 'gameboycolor'],
    libretro: 'Nintendo - Game Boy Color', emulator: 'mGBA' },
  { id: 'gb', name: 'Game Boy', short: 'GB',
    exts: ['gb', 'zip', '7z'],
    folders: ['gb', 'game boy', 'gameboy'],
    libretro: 'Nintendo - Game Boy', emulator: 'mGBA' },
  { id: 'gamecube', name: 'GameCube', short: 'GameCube',
    exts: ['iso', 'gcm', 'gcz', 'rvz', 'ciso'],
    folders: ['gamecube', 'game cube', 'gc', 'ngc', 'gcn'],
    libretro: 'Nintendo - GameCube', emulator: 'Dolphin' },
  { id: 'wii', name: 'Wii', short: 'Wii',
    exts: ['wbfs', 'rvz', 'iso', 'gcz', 'ciso', 'wad'],
    folders: ['wii', 'nintendo wii'],
    libretro: 'Nintendo - Wii', emulator: 'Dolphin' },
  { id: 'switch', name: 'Nintendo Switch', short: 'Switch',
    exts: ['nsp', 'xci', 'nca', 'nro'],
    folders: ['switch', 'nintendo switch'],
    libretro: 'Nintendo - Nintendo Switch', emulator: 'Eden' },
  { id: 'megadrive', name: 'Mega Drive / Genesis', short: 'Mega Drive',
    exts: ['md', 'gen', 'bin', 'smd', 'zip', '7z'],
    folders: ['mega drive', 'megadrive', 'genesis', 'md'],
    libretro: 'Sega - Mega Drive - Genesis', emulator: 'BlastEm' },
  { id: '32x', name: 'Sega 32X', short: '32X',
    exts: ['32x', 'bin', 'zip', '7z'],
    folders: ['32x', 'sega 32x'],
    libretro: 'Sega - 32X', emulator: 'ares' },
  { id: 'mastersystem', name: 'Master System', short: 'Master System',
    exts: ['sms', 'bin', 'zip', '7z'],
    folders: ['master system', 'mastersystem', 'sms'],
    libretro: 'Sega - Master System - Mark III', emulator: 'ares' },
  { id: 'saturn', name: 'Sega Saturn', short: 'Saturn',
    exts: ['cue', 'bin', 'chd', 'iso', 'm3u'],
    folders: ['saturn', 'sega saturn'],
    libretro: 'Sega - Saturn', emulator: 'ares' },
  { id: 'dreamcast', name: 'Dreamcast', short: 'Dreamcast',
    exts: ['cdi', 'gdi', 'chd', 'cue', 'm3u'],
    folders: ['dreamcast', 'sega dreamcast', 'dc'],
    libretro: 'Sega - Dreamcast', emulator: 'Flycast' }
];

function markCatalogById(id) {
  return MARK_CATALOG.find(s => s.id === id) || null;
}
/* Finds the system by a loose name (old data: "PS2", "Switch"...). */
function markCatalogByName(name) {
  if (!name) return null;
  const n = String(name).trim().toLowerCase();
  return MARK_CATALOG.find(s =>
    s.id === n || s.short.toLowerCase() === n || s.name.toLowerCase() === n ||
    s.folders.includes(n)) || null;
}

if (typeof module !== 'undefined' && module.exports) {
  module.exports = { MARK_CATALOG, markCatalogById, markCatalogByName };
}
if (typeof window !== 'undefined') {
  window.MARK_CATALOG = MARK_CATALOG;
  window.markCatalogById = markCatalogById;
  window.markCatalogByName = markCatalogByName;
}
