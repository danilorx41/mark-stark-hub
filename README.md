# M.A.R.K — Stark Hub

**A personal game hub for Android and PC: all your games in a single grid of cover art, and one tap (or click) launches the game directly.**

No ads, no account, no telemetry. Your data stays on your device.

<p align="center">
  <img src="docs/images/splash.png" alt="M.A.R.K splash screen: diagonal doors opening over a black-and-white Superior Iron Man, with STARK HUB at the top" width="300">
  <img src="docs/images/library.png" alt="M.A.R.K cover art grid" width="420">
</p>

## What it is

M.A.R.K started out as a game hub for the phone — originally called *Stark Game Hub* — and later gained a PC version. The idea is simple: instead of hunting for a game across emulators, launchers and the home screen, you open M.A.R.K, see the grid of cover art and tap the game. It launches. Directly.

- 📱 **Android** (`android/`, Mark 41) — a native Java app with no external libraries. It brings together installed apps, emulator games for **20 systems** (PSP, PS Vita, PS2, PS1, 3DS, DS, GBA, GBC, GB, SNES, NES, N64, GameCube, Wii, Nintendo Switch, Mega Drive/Genesis, 32X, Master System, Saturn and Dreamcast) and PC games from GameHub.
- 🖥️ **PC / Windows** (`pc/`, v1.4.0) — an Electron app with a proper Windows installer (recommended) and a portable build. It brings together Steam games, any `.exe`/shortcut and emulator games for **21 systems** — the same 20, plus **PS3** (via RPCS3).

Updates are named **Mark + number** (Mark 25, Mark 26, Mark 27, Mark 28, Mark 29, Mark 30, Mark 31, Mark 32, Mark 33, Mark 34, Mark 35, Mark 36, Mark 37, Mark 38, Mark 39, Mark 40, Mark 41, …).

Both look the same: a dark gray theme, a cover art grid filling the screen, a **small round button in the bottom corner** that opens every setting, short menus and the same animated splash screen.

## The splash screen

Every time M.A.R.K opens, two diagonal graphite panels — split by a slanted seam with a small arc reactor in the center — slide apart like a **door opening**, revealing Superior Iron Man in **black and white** with a slow zoom and **STARK HUB** coming in at the top. It lasts about 3 seconds; tapping/clicking makes the animation **fade out** for anyone in a hurry to play. On Android, it doesn't appear when you return from a game — only when you actually open the app.

The icon is a **white arc reactor on black**, matching the splash screen.

## How it came to be (the story)

M.A.R.K was built in a single day, iterating version after version based on real use on the phone:

1. **The initial problem:** PC games played through GameHub showed up on the phone's home screen as shortcuts, but **didn't show up** when trying to add them to the hub — because they aren't regular apps, they're shortcuts created by another app, and the official GameHub doesn't hand its shortcuts over to other apps.
2. **Emulators first:** the games inside PPSSPP, the PS2 emulators and Azahar/Citra joined the grid and started launching directly in the emulator, without opening the emulator first. Broad emulator recognition (including ARMSX2 and Azahar), cover art downloaded from the internet and no BIOS file pretending to be a game.
3. **Attempts to open GameHub from the inside:** registering the game by name alone (cover art and ID fetched automatically from Steam), accessibility automation searching for the game in the GameHub library, a "teach" mode where you tap the path once, speed-ups… It worked "20% of the time".
4. **The discovery:** the shortcut GameHub itself creates on the home screen already launches the game — the launcher is what executes the shortcut, just like a manual tap. So M.A.R.K started going to the home screen, tapping the game's shortcut and, when GameHub opens on the game's page, **tapping Play by itself**. The full chain: **shortcut → GameHub → Play → game running**. That's when it worked.
5. **Trimming down:** the menus were cut back to what actually works — long-pressing a PC game shows only 7 options, and the round button went from 17 down to 9 grouped options.
6. **Identity:** the app became **M.A.R.K**, gained the diagonal-doors splash screen with Superior Iron Man in black and white and the arc reactor icon.
7. **PC:** the same experience was brought to Windows, detecting installed Steam games with their official cover art.
8. **Universal emulator catalog:** PSP/PS2/3DS-only support became a **data-driven catalog** — each system is one entry (extensions, folder names, known emulators, RetroArch core, Libretro cover folder) and the app figures out the rest. Android went to 18 systems, PC to 19 (adding PS3/RPCS3); v20/v1.4.0 added **PS Vita and Nintendo Switch** (20 on Android, 21 on PC).

## Features — Android

- **Full HD ambient background and armor skins (Mark 41):** the selected console/game cover behind the cards is now drawn sharp at high resolution (decoded on device with a ~1920px cap and cached) instead of the tiny blurred thumbnail from Mark 40. ⚙ Settings → "Personalização" → "Fundo" (Background) picks one of three sources: **"Ambiente Full HD"** (the selected cover, the default), **"Skin de fábrica"** (built-in skins: graphite, fog, particles, grid, dark aurora — plus two new armor-color skins, **"Homem de Ferro 616"** in deep red and gold with a discreet reactor glow, and **"Homem de Ferro Superior"** in silver/chrome and black with cold premium light; colors and glow only, no third-party art or logos, with a preview strip in settings) or **"Imagem própria"** (your own image from the phone, now kept up to 1920px). The choice applies at once and is remembered.
- **Console look, cover-first (Mark 40):** console folder cards are now mosaics made from the real cover art already in your library (up to four games per console; Favorites/Recents use their own games), with only the short console name (PSP, PS2, 3DS, GBA…), a small game count and a tiny emulator check — no empty color blocks and no cut-off full names. Words got smaller everywhere (title, subtitle, card names, badges), and the selected console/game cover becomes a dark, blurred ambient background behind the cards, like a handheld console menu. Grid and horizontal row got the same treatment: covers first, smaller names. Landscape/portrait fitting and folders-only-with-games from Mark 39 stay.

> **A nod to the number:** Mark 40 is the **XL “Shotgun”**, the hyper-velocity armor from the House Party Protocol in *Iron Man 3* — fitting for a hub built to get into the game fast. The homage lives in the app under ⚙ Settings → “Sistema” (System).

- **Landscape that fits (Mark 39):** rotating the phone now rebuilds the home screen with the new orientation's measurements, and folder/game cards are sized from the real available height — title, row and buttons each get their own band, nothing is cut off at the top or bottom, and the selected card starts centered. The console folder menu only shows consoles you actually have games for (plus Favorites/Recents when they exist); installing an emulator for a console with no games yet moved to the **"Emuladores"** screen (round button or ⚙ Settings → "Biblioteca"), where **"⬇ Instalar emulador de um console"** lists every console. The sideways cover grid fits 6 columns with shorter covers.
- **Cleaner home screen (Mark 38):** the **"▦ Pastas de consoles"** pill that sat over the covers is gone. Switching layouts (console folders / grid / horizontal row) now lives only in **⚙ Settings → "Personalização"**, so the main screen is just the games with discreet search, gear and menu buttons in the corners. The Personalization previews got their own look each — colored console cards, a cover grid and the horizontal row with its selection — the selected card carries a clear **"✓ usando"** (in use) badge, and the cover grid breathes a little more.
- **Horizontal row layout (Mark 37):** a third home layout beside console folders and the cover grid — games in one horizontal row of large covers you drag with a finger (the centered card becomes the selection) or walk with a controller: D-pad/left stick moves with smooth scrolling, **A** launches, **B** goes back, **X** opens the game's options. It works upright and sideways, inside a console folder and in All games / Favorites / Recents / search. Switch layouts in **⚙ Settings → "Personalização"** (Personalization), with a small preview of each; the choice applies at once and is saved.
- **Settings, redesigned (Mark 37):** the old gray list is gone. A discreet **⚙ gear** beside the round button opens a dark settings screen with tabs — **"Personalização"** (layout previews, background skins, show names), **"Biblioteca"** (Library: filter, hide emulators, add games, covers, emulators), **"Abertura"** (Launching: automatic-launch state with a prominent warning when restricted settings/accessibility are off, automatic console return, launch diagnostic) and **"Sistema"** (System: console/home mode, all apps, version) — rounded cards and proper switches throughout. The round-button menu got the same dark rounded panel, with icons and a short line under each option.
- **Handheld-console look (Mark 36):** a clean dark home screen with a soft glow, the selected console or game named large at the top, a horizontal row of big rounded console cards, and a spacious cover grid (2–3 columns upright, 4–5 sideways) where the cover art *is* the card and the name sits on a soft shade at its foot. Only small glass buttons live in the corners — search, gear, menu — plus a discreet clock. Controller/keyboard focus gets a glowing outline, and moving focus updates the big title without rebuilding the screen.
- **Settings button** in the bottom corner: search, show/filter, add, cover art, emulators, automatic launching and settings — 9 grouped options.
- **GameHub games by name alone:** one field, one button. The game joins the grid right away; its cover art and Steam AppID are fetched automatically in the background.
- **Launch a GameHub game directly:** via the **home screen shortcut + automatic tap on Play** (official GameHub), or via a direct intent (GameHub Lite and GameNative, which accept launching a game from another app).
- **Teach a shortcut:** if the shortcut isn't found automatically, long-press the game → *"Ensinar atalho da tela inicial"* ("Teach home screen shortcut") and tap the shortcut once; M.A.R.K memorizes the path (including swiping to another page, the app drawer and folders) and repeats it later.
- **Universal emulator catalog (20 systems):** point it at a ROM folder — any folder, even a mixed one — and the games join the grid with their system identified, launching directly in the emulator. See [the catalog section](#universal-emulator-catalog) below for the systems, emulators and detection rules. BIOS/firmware files never enter as games.
- **Cover art from the internet:** one tap downloads cover art for every game missing it — every catalog system from Libretro's public repository, PC games from Steam — with progress, cancel and a report of titles not found. Manually chosen cover art is never overwritten.
- **Restore original cover art:** per game or for all of them at once; restored cover art won't download again over your choice.
- **Favorites, recents, search and filters** (all / favorites / recents / one filter per system present in the library / PC / apps / shortcuts).
- **Multi-part games are one game (Mark 33):** Dreamcast `.gdi` + track `.bin`/`.raw` files and Disc/CD/Part 1/2/3 sets show as a single cover, like in Redream. Tapping launches disc 1 (the `.gdi`/`.cue` entry); long-press → *"Escolher disco…"* (Choose disc) picks another disc. No file is deleted — grouping is display-only, and existing libraries regroup on update.
- **Console folders (Mark 34):** on first opening Mark 34 the home screen is a console-style menu — a horizontal row of large rounded console folder cards with name and game count, the selected card bigger and highlighted, smooth sideways scrolling. Tap a console to see only its games; Back returns to the folders. Switching between folders, grid and the horizontal row happens in ⚙ Settings → *"Personalização"* (since Mark 38 there is no folders button on the main screen). Search, favorites and recents stay available.
- **Install emulators from the folder menu (Mark 35):** every console card in the folder menu shows its emulator state — *"✓ PPSSPP"* when one is installed, *"Sem emulador ainda"* (No emulator yet) when none is — and an **"⬇ Instalar emulador"** (Install emulator) button that opens the Play Store or the project's official page for that console's recommended free emulator (PPSSPP for PSP, ARMSX2 for PS2, DuckStation for PS1, Azahar for 3DS, melonDS for DS, aGBA for GBA/GBC/GB, M64Plus FZ for N64, Dolphin for GameCube/Wii, Flycast for Dreamcast, Vita3K and Eden from their official sites, RetroArch where it is the free route). Since Mark 39 the folder menu only shows consoles with games; installing an emulator before the first ROM happens from the "Emuladores" screen, which lists every console. Long-pressing a card — or the **"Emuladores"** button/chip inside a console folder — lists every accepted emulator for that console with the recommended free one starred: tap an installed one to make it the default, tap **"⬇ Instalar"** on another to open its store/official page. M.A.R.K never installs anything by itself; you tap Install in the store, and the card state refreshes when you come back. Only Play Store listings and official project pages are linked — never APK download sites. Full list: [docs/emulators.md](docs/emulators.md).
- **Simpler, prettier, same features (Mark 36):** the redesign is visual only — console folders, emulator install from the folder menu, Dreamcast grouping, search/favorites/recents, near-instant launch, automatic return, the GameHub loading screen, console mode and background skins all stay. The animated Superior Iron Man opening is unchanged.
- **Installed apps** can join the grid too.
- **Trimmed menus:** long-pressing a game shows only what's needed — *"Abrir"* (Open), *"Favoritar"* (Favorite), *"Renomear"* (Rename), *"Trocar capa"* (Change cover art), *"Voltar capa original"* (Restore original cover art), *"Remover do Hub"* (Remove from Hub) (and *"Ensinar atalho"* — Teach shortcut — on GameHub games).

### Background skins (Android)

The grid background has hand-drawn dark skins, several of them animated, under *⚙ → "Personalização" (Personalization)*:

![Background skins: Grafite, Névoa, Partículas, Grade and Aurora escura](docs/images/skins.png)

- **Grafite** (Graphite) — solid dark gray, the default
- **Névoa** (Fog) *(animated)* — soft patches of fog drifting by
- **Partículas** (Particles) *(animated)* — tiny points of light floating around
- **Grade** (Grid) *(animated)* — a fine HUD-style grid
- **Aurora escura** (Dark aurora) *(animated)* — soft aurora bands over the graphite
- **Imagem própria** (Your own image) — one of your photos as the background
- **Imagem própria + partículas** (Your own image + particles) — your photo with the particles on top

## Features — PC (Windows)

- **The same animated splash screen** with the diagonal doors and the same dark cover art grid, with a settings button and a short right-click menu.
- **Automatic Steam:** detects installed games (Windows registry + Steam library files), you check the ones you want and they join with Steam's **official cover art**, launching through the `steam://` protocol. No login, no touching your account.
- **Any game:** add an `.exe` or a shortcut; the initial cover art is the executable's icon, and you can change the cover art or restore the original.
- **Universal emulator catalog (21 systems, including PS3):** point it at a ROM folder and it scans subfolders, identifies each game's system and shows a preview before saving; you pick each system's emulator once (PCSX2, PPSSPP, RPCS3, Azahar, Dolphin…) and every game launches directly in it. PS3 games in extracted folders (`PS3_GAME/USRDIR/EBOOT.BIN`) become a single card. BIOS files and companion tracks are ignored. See [the catalog section](#universal-emulator-catalog) below.
- **Cover art from Libretro** for catalog games (tolerant title matching: region, disc number, "…, The"), with a local index cache; Steam games keep their official cover art.
- **Favorites, recents, search and filters** (all / favorites / recents / Steam / PC / one filter per system present).
- **Portable:** a single `.exe`, click and it opens, no installation. Data lives in a folder next to the executable (or in AppData, if it can't write there).

## Console mode (mini console)

Both versions can become a **mini console** — optional, off by default, and always switchable back in the same place: the round button.

### Android (v17) — M.A.R.K as the home screen

- **Turn it on:** round button → *"Modo console (tela inicial): desligado"* ("Console mode (home screen): off"). A short dialog explains what changes, then Android itself asks for confirmation (the official `RoleManager` `ROLE_HOME` flow, with the system's default-apps screen as fallback). Installing or updating M.A.R.K never changes your home screen on its own — the manifest only makes it a *candidate*. The state shown in the round button is detected for real in the system, never a saved preference.
- **As the home screen:** the **Home button opens the game grid** — back to the grid root, **without replaying the splash animation** — and **Back at the grid root doesn't exit** anywhere (it closes search/filter first), like a real home screen. The grid stays just games + the round button.
- **The rest of the phone stays reachable:** in console mode the round button gains *"Todos os apps"* ("All apps") — every installed app (phone, settings, everything) with search; tap to open.
- **GameHub games open from inside GameHub:** the game's home-screen shortcut isn't on M.A.R.K's grid, so in console mode the automatic opening skips the shortcut route, opens GameHub and finds the game and taps Play in there, with an on-screen notice explaining it (nothing silent). Teaching likewise becomes *"Ensinar abertura no GameHub"* ("Teach opening in GameHub").
- **Turn it off / back to your normal launcher:** the same option in the round button — *"✓ Modo console (tela inicial): ligado"* — is always visible while the mode is on. It opens the system screen to pick another home app (e.g. One UI Home). The dialog also gives the manual path — Samsung: *Settings → Apps → Choose default apps → Home app*; stock Android: *Settings → Apps → Default apps → Home app*.

### PC (v1.2.0) — full screen + start with Windows

- **Turn it on:** round button → *"Modo console: desligado (ligar)"* ("Console mode: off (turn on)"). M.A.R.K goes **full screen** and registers itself to **start with Windows** (using the portable executable's real path, `PORTABLE_EXECUTABLE_FILE` — never the temporary extracted copy; if no trustworthy path exists, it warns instead of registering a wrong one). Opening M.A.R.K with the mode on starts straight in the full-screen grid.
- **Not a locked kiosk:** **Esc or F11 leaves full screen** without closing the app and without turning the mode off (F11 goes back to full screen). **Alt+F4** — or round button → *"Fechar o M.A.R.K"* ("Close M.A.R.K") — closes the app.
- **Coming back from a game** returns to the full-screen grid **without replaying the splash animation**.
- **Turn it off:** uncheck the same option in the round button — *"✓ Modo console: ligado (desmarcar)"*. That removes M.A.R.K from Windows startup, leaves full screen and returns to a normal window.

### Calm loading screen (Android, v17; rebuilt in v18/v19/v20, simplified in v21, hardened in v22)

While a GameHub game opens automatically, you no longer watch the scramble (home screen → shortcut → GameHub → Play). A **calm full-screen loading screen** covers the whole opening: the black-and-white Superior Iron Man artwork **breathing** slowly, the arc reactor **pulsing**, and *"Abrindo {jogo}…"* ("Opening {game}…") underneath — no frantic spinner. The automation reads and clicks **underneath** it (an opaque, non-focusable `TYPE_ACCESSIBILITY_OVERLAY` window; node clicks don't go through touch, and for fallback gestures the window becomes non-touchable only for the instant of the gesture, without leaving the screen). A simple tap only shows the exit hint — **long-press or Back cancels** the opening (the service filters the Back key and only consumes it while this screen is open).

**Fit (v18):** in real use the screen sat badly, with a piece missing at the edge. The window is now the **real screen size** (not `MATCH_PARENT`, which can stop before the navigation bar/cutout), at origin (0,0) with the cutout allowed, and it **refits on every rotation**; the geometry comes from `LoadingLayout` — backdrop with overscan past the edges, whole uncropped artwork, and the art+text group centered with a safe margin in portrait and landscape.

**Knowing when it ends (v19):** tapping Play is not assumed success,
and the v18 check depended too much on accessibility nodes under the
opaque overlay — on a real phone they can come back invisible/empty,
and GameHub's view tree can stay behind the running game, so the
screen did not know when to leave. v19 combines the foreground
window (package, bounds, title, active/focused), accessibility
window events, **visible** nodes only (hidden UI markers do not
count), an in-memory frame probe compared against a baseline of the
loading screen itself (**no image is saved or sent**; if the system
captures the overlay, that signal is discarded), and the
opened-game signature saved with the teach data, on every confirmed
entry, and when you dismiss the screen by hand already inside the
game. Only a strong contrary signal — Play/GameHub UI **visible**
and dense — holds the screen and retries Play (up to twice); with no
such signal for a few seconds after Play, it fades out instead of
hanging. The copyable diagnostic (round button → Settings) logs the
timeline with raw values and the final decision with its reason.

**Knowing when it ends, again (v20):** in real use v19 still left at
the wrong moment — the hidden GameHub details screen under the opaque
overlay could score as "game running" in under a second, showing the
scramble, and a signature learned from that same details screen
reinforced the mistake. v20 requires a **minimum coverage time per
kind of proof** (foreign full-screen window, frame evidence, or
nodes/signature alone), sustained confirmation, and a signature that
only counts with discriminating evidence and is only saved from a
screen that is clearly the game. A visible Play button now holds the
timed exit instead of being shown; without a strong contrary signal
the screen still leaves on its own (about 13–20 s), and the failure
screen carries a **"Copiar diagnóstico"** (Copy diagnostic) button
with the conclusion at the top of the copied text.

**Simplified in v21, the user's own design:** entry detection still
did not behave on his phone, so he asked for the fail-proof version —
the calm screen now covers only the shortcut/launcher scramble and
**fades out the instant GameHub enters the foreground**, while the
automation keeps going behind it until it taps Play. No entry
verification, no ceiling, no hanging. If GameHub never enters, a
short timeout shows the failure with Close/Copy-diagnostic buttons,
and the diagnostic records when GameHub entered and when the screen
left.

**Hardened in v22:** the simplified screen still misbehaved, so its
exit got simple redundant signals instead of smarter detection — the
GameHub **window-state event**, a **400 ms periodic foreground
check** while the screen is active, and the shortcut chain itself —
and the diagnostic now names exactly which signal made it leave.
Auditing v21 found real traps: the soft-timeout failure screen
stayed stuck even when GameHub entered right after (the exit only
applied to the active state), a background content event from
GameHub could drop the screen early or keep it from opening, and
the screen could cover an already-open GameHub when it connected
late. v22 leaves from any visible state, only window-state events
count, an already-foreground GameHub is never covered, a failed
window open retries with breathing room instead of spamming, and a
short absolute cap (35 s) guarantees the screen never stays stuck
over the game. Long-press/Back still cancels.

### Automatic console mode (Android, Mark 25; session since v22, hardened in v23)

The user's design, made fully automatic in **Mark 25**: opening an
Android game/app from M.A.R.K (Minecraft, CarX Drift, …, and likewise
an emulator ROM or a GameHub game) **arms a console session by
itself** — nothing appears over the game and there is nothing to tap.
(History: v21 added a small white return ball over the game and
v22–Mark 24 a "portable console" session escaped by long-pressing
that ball; he did not like the ball, so Mark 25 removed it and made
the whole thing automatic.) While the session is active, leaving
the game to the Android home screen — Home button, or Back out of
the game — brings the **M.A.R.K grid forward at once**, with no
recents screen and without killing the game, which stays in the
background. **Reaching the grid ends the session and restores
normal mode**: already on the grid, Home goes to the Android home
screen as usual, and opening a game from M.A.R.K again arms a new
session. Honest limit: Android does not let any app silently swap
the default launcher or undo that swap, so this never becomes the
default launcher — the existing accessibility service simply
notices the arrival at the launcher during the armed session and
brings M.A.R.K forward. Guardrails so it never traps you: it only
intercepts after the game has actually been in the foreground,
deliberately switching to another app or opening recents neither
pulls you back nor disarms the session before the return to the
grid (leaving recents to the home screen still intercepts), and a
forgotten session expires after 6 hours. On by default; the real
toggle is in round button → *"Configurações"* (Settings) → *"Modo
console automático ao abrir jogo"* ("Automatic console mode when
opening a game") — turning it off disarms any active session at
once. It needs the same accessibility service as the automatic
GameHub opening, no new permission, and opening a game with that
service off warns in one line instead of failing silently.

**Hardened in v23** after the v22 session did not return on the
user's phone, and kept in Mark 25: the real foreground package no
longer has to equal the package requested when arming
(splash/fork/emulator packages count as "entered the game"); the
return itself tries up to six spaced routes — a **temporary
invisible overlay** (1dp, transparent, non-touchable; nothing shows
on screen) plus direct launch, `PendingIntent` with the
background-launch opt-in, task reorder, tapping the M.A.R.K card in
recents, then repeats — because a background `startActivity` can be
silently blocked; the armed session and "game seen" state survive a
service restart; the foreground poll also sees M.A.R.K itself and
SystemUI; a stale GameHub automation no longer blocks interception;
and if the real launcher is in front, it is intercepted even when
the resolver claims M.A.R.K is the default home. If every route
fails on one arrival, a **short cooldown (5 s)** starts and, if the
launcher is still in front after it, **the session ends** — no
ghost interception left behind; open the game from M.A.R.K again to
rearm. The copyable diagnostic logs arming, the real foreground
package, arrival at the launcher, every return route tried and its
result, and the session end reason.

## Universal emulator catalog

Both versions are driven by a **data-driven catalog** (`Catalog.java` on Android, `catalog.js` + `detect.js` on PC): a new system is one entry — name, file extensions, folder names that identify it, known emulators (and how to launch a game in each), the RetroArch core and the Libretro cover folder — with no code scattered across the app. M.A.R.K provides no ROMs, BIOS, keys or sources; it only organizes and opens files you already have, in emulators you installed.

### How detection decides

1. **Unique extension** — `.sfc` is SNES, `.nds` is DS, `.gdi` is Dreamcast: decided by the file alone.
2. **Folder name** — shared extensions (`.iso`, `.bin`, `.cue`, `.chd`, `.zip`…) belong to several systems, so the folder closest to the file decides: an `.iso` in a `PS2` folder is PS2, in a `GameCube` folder is GameCube. The longest matching name wins (`snes` beats `nes`, `gameboycolor` beats `gameboy`), and a shared extension only counts for a system it can actually belong to (a `.rvz` in a PS2 folder is not a PS2 game; `.wbfs` alone means Wii).
3. **Ask once** — an ambiguous file with no folder clue is not guessed: Android asks the system **once per folder** and applies it to all its games (or leaves them badged *"Sem sistema"* — "No system"); PC shows the ambiguous games in the preview and you choose before saving (undecided ones stay out).
4. **Manual fix** — if detection gets it wrong, long-press (Android) or right-click (PC) a game and change its system; on Android you can also pin a different emulator for that one game. You can also pick the system explicitly when adding a folder, instead of automatic.

BIOS/firmware files (`*bios*`, `scph*.bin`, `dc_boot.bin`, `prod.keys`…), companion tracks (the `.bin` next to a same-named `.cue`, `(Track NN)` files) and `bios/` folders never enter the grid.

### Android — 20 systems, PC — 21 systems

The complete, canonical list of every emulator M.A.R.K recognizes or
accepts — per system, on Android and PC, including RetroArch cores,
name/package heuristics for forks, the GameHub/GameHub Lite/GameNative
PC-game launchers on Android, and the suggested PC emulator for each
system — lives in **[docs/emulators.md](docs/emulators.md)**.

In short: on Android, launching prefers the system's **dedicated
emulator** if installed (each with its own launch mode: `bootPath` for
AetherSX2/NetherSX2, `GamePath` for Azahar/Citra, `AutoStartFile` for
Dolphin, the EX Plus Alpha family extra, PPSSPP's args…), then
**RetroArch with the right core** (the `ROM` + `LIBRETRO` intent),
then a message saying what to install. Unknown emulators are also
recognized by name/package heuristics, and there is a **manual
emulator** option (any app) for future emulators. If the RetroArch
core isn't downloaded yet, M.A.R.K warns with the exact core name
instead of leaving you on a black screen.

On PC the same 20 systems are joined by **PS3 via RPCS3** (extracted
game folders, `EBOOT.BIN` or `.iso`). The catalog suggests an emulator
per system, but **you** choose the actual `.exe` once per system (or
on a game's first launch), and any emulator executable you pick is
accepted. The game is passed as a plain argument, with only known,
reliable flags: Dolphin gets `-b -e <file>`, a Vita `.psvita` file
becomes `Vita3K -r <title ID>`, and RPCS3/Eden get the game path as a
plain argument. A `.pkg` is decided by folder (`ps3/` → PS3,
`psvita/` → PS Vita, loose → you choose in the preview). Old data
keeps working: a hand-written system name that matches the catalog
(including "Switch" and "PS Vita") becomes its `systemId`.

### Honest limits of the catalog

- **PS3 does not run on Android.** A PS3 folder on the phone produces an explanation (play it on PC with RPCS3) and does not enter the library.
- **PS Vita games must be installed inside Vita3K first** (with firmware from your own Vita). A `.psvita` file holding the title ID — or a name/folder carrying it — launches the installed game directly; a bare `.vpk`/`.pkg` opens Vita3K with a message to install it there. M.A.R.K provides no firmware, keys or games.
- **Nintendo Switch is heavy on a phone.** Eden needs keys/firmware from your own Switch; on a Galaxy S20 FE only light games have a chance, and M.A.R.K says so when launching instead of promising performance.
- **PS2, GameCube and Wii have no RetroArch fallback on Android** — RetroArch's PS2 core (LRPS2) is x86_64-only and there is no reliable Android core for GameCube/Wii either, so those systems need their dedicated emulator (ARMSX2/NetherSX2…, Dolphin). The app says so instead of promising what doesn't run.
- **32X on Android is RetroArch + PicoDrive only** — no reliable dedicated emulator was confirmed (MD.emu does not run 32X).
- Detection is extension + folder name, not file-content inspection: a mislabeled folder can mislabel its games — that's what the manual fix is for.

## How it works under the hood

### Android

- **Native Java, no external libraries.** Permissions: `QUERY_ALL_PACKAGES` (to list the device's apps — the list is only read on the device), `INTERNET` and `ACCESS_NETWORK_STATE` (only to download cover art and search for games on Steam, when you ask). ROM folders come in through the system picker, with no broad storage permission. By default it's a regular app; it only becomes the home screen (launcher) if you turn on console mode (below) and confirm on the system screen.
- **GameHub automatic launching** uses its own **accessibility service** (*"Abertura automática do M.A.R.K"* — "M.A.R.K automatic launching"), which you enable once in Android settings. It **only acts during the launch you requested** — going to the home screen, tapping the game's shortcut, waiting for the Play button to appear in GameHub and tapping it — and, while an automatic console session is armed (above), it watches which app is in the foreground so leaving the game to the home screen can bring the grid back. It never taps purchases, logins, ads or settings, doesn't read other apps' content and doesn't send anything off the phone. If something fails, a **local diagnostic** (round button → *"Configurações"* (Settings) → *"Diagnóstico da abertura"* (Launch diagnostic)) shows where the launch stopped, with the timing of each step, so you can copy it and send it to whoever is helping you.
- **Local data:** library, favorites, downloaded cover art, taught shortcuts and skins stay in the app's storage. Nothing leaves the device except the cover art/Steam searches you trigger.

### PC

- **Electron**, native window. Steam detection only reads local files from the Steam installation (registry, `libraryfolders.vdf` and `appmanifest_*.acf`). ROM detection is pure logic in `detect.js` (no Electron), testable outside the app. Internet is only used to download cover art (Steam's official art and Libretro's), when you ask.
- **Local data:** a JSON file with the library, next to the portable `.exe` or in AppData. No account, no telemetry, no ads.

## How to install

> The binaries (APK and EXE) don't live in this repository — they're published as *releases* when available. You can also build from source, as below.

- **Android:** download the APK from the release and install it. Since it's an app from outside the Play Store, Android/Play Protect may warn you — tap **Install anyway**. **Required:** allow restricted settings and enable accessibility, or M.A.R.K will not work properly (automatic GameHub/aGBA/Retro Gameboy entry and return to the grid depend on it). In order: Settings → Apps → M.A.R.K → ⋮ → Allow restricted settings; then Accessibility → Installed apps → enable *"Abertura automática do M.A.R.K"* (M.A.R.K automatic launching) when the app guides you (Settings → Accessibility → Installed apps → M.A.R.K → Turn on; on Samsung devices, you may need to *Allow restricted settings* in the app info first). And create each game's shortcut in GameHub once (*Add to desktop*), if it isn't on the home screen yet.
- **Windows:** download `M.A.R.K-Setup.exe` from the release and run it — assisted installer, per user (no admin), desktop and Start Menu shortcuts, uninstaller, and every DLL in place. If the Microsoft Visual C++ runtime is missing, the installer offers to download the official redistributable straight from Microsoft. A portable single-file `M.A.R.K.exe` is also in the release for whoever prefers it. Since the executables have no commercial signature, SmartScreen will probably warn you on first launch: **More info → Run anyway**.

## How to build

### Android (`android/`)

No Gradle: `javac → d8 → aapt2 → zipalign → apksigner`, via `build.sh`.

Prerequisites: JDK 17 and the Android SDK with `build-tools 34.0.0` and `platform android-34`. You need **your own signing key** (the author's key is not in this repository — and should never be in any repository):

```bash
keytool -genkeypair -keystore mark.keystore -alias mark \
  -keyalg RSA -keysize 2048 -validity 10000

export MARK_KEYSTORE=/path/to/mark.keystore
export MARK_KS_PASS='your-password'
cd android && ./build.sh   # builds android/build/M.A.R.K.apk
```

Keep your key safe: future updates need the same signature to install over the old version without uninstalling. Android 8 (API 26) or newer.

### PC (`pc/`)

Prerequisite: Node.js.

```bash
cd pc
npm install
npm start                                   # runs in development mode
bash build/build-windows.sh                 # builds installer + portable .exe in pc/dist/ (Linux, no Wine)
```

## Honest limitations

- It's a **personal project**, built for one specific phone and one specific PC and tested on them. On other devices/launchers, the shortcut automation may need the *"Ensinar atalho"* (Teach shortcut) option — and may break if GameHub changes its interface.
- The game's shortcut needs to exist on the home screen for the main route to work in the official GameHub; without a shortcut, M.A.R.K tries a fallback route inside GameHub, which is less reliable.
- The PC version was built and tested in a development environment; Steam detection, `.exe` icons and launching games/emulators depend on real Windows and may vary.
- Cover art from the internet depends on Libretro's public repositories and Steam's CDN; not every game has cover art there.
- Emulator launching depends on each emulator's intent/argument interface staying as it is; a future emulator update can break a launch mode until the catalog entry is adjusted.
- The splash screen artwork is a fan tribute, cropped from a comic book cover; the rights to the artwork and characters belong to their respective owners. This project is not affiliated with Marvel, Valve/Steam, GameSir/GameHub or the emulators mentioned.
- ROMs, games and accounts are yours: M.A.R.K only organizes and launches what's already on your device/PC. It doesn't download games.

## Privacy

- No ads, no account, no telemetry, no tracking.
- Library, favorites, cover art, taught shortcuts and diagnostics stay **only on your device/PC**.
- The internet is only used when you ask: downloading cover art and searching for games on Steam.
- The Android accessibility service only acts during the game launch you requested (home screen and GameHub) and, during an armed automatic console session, watches the foreground app to bring the grid back when you leave the game; it can be turned off at any time in Android settings.

## Repository structure

```
├── android/   # Android app (native Java) — src/, res/, AndroidManifest.xml, build.sh
├── pc/        # PC app (Electron) — main.js, catalog.js, detect.js, preload.js, renderer/, assets/
├── docs/      # images for this page
├── LICENSE    # MIT
└── README.md  # you are here
```

## License

[MIT](LICENSE) © 2026 Danilo. Use it, modify it and share it — just keep the copyright notice.
