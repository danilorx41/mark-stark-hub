# M.A.R.K — PC (Windows)

Desktop version of M.A.R.K — Stark Hub, built with Electron. A single-file
portable executable: click and it opens, no installation.

See the [main README](../README.md) for features, privacy and limitations.

## Running and building

Prerequisite: Node.js.

```bash
npm install
npm start                                   # development
npx electron-builder --win portable --x64   # builds dist/M.A.R.K.exe
```

The `.exe` ships without a commercial signature, so SmartScreen warns you on
first launch: **More info → Run anyway**.

## Code

- `main.js` — window, local data, Steam detection, emulators
- `preload.js` — secure bridge between the window and the main process
- `renderer/` — cover art grid and animated splash screen
- `assets/` — splash screen artwork and arc reactor icon
- `afterPack.js` — applies the icon to the executable during the build
