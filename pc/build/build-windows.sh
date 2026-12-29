#!/usr/bin/env bash
# Full build on Linux, without Wine: packaged app + NSIS installer + portable.
set -euo pipefail
cd "$(dirname "$0")/.."
npx electron-builder --win dir --x64
# makensis: the one on PATH, or the one electron-builder keeps in its cache
MAKENSIS="$(command -v makensis || find "$HOME/.cache/electron-builder/nsis" -type f -path '*/linux/makensis' 2>/dev/null | head -1)"
# inetc plugin (official Microsoft runtime download) ships with electron-builder's NSIS
# (the right folder is the one with INetC.dll; there is another plugins/x86-unicode without it)
INETC_DIR="$(dirname "$(find "$HOME/.cache/electron-builder/nsis" -type f -path '*plugins/x86-unicode/INetC.dll' 2>/dev/null | head -1)")"
[ "$INETC_DIR" = "." ] && INETC_DIR=""
if [ -n "$INETC_DIR" ]; then
  "$MAKENSIS" -NOCD -X"!addplugindir /x86-unicode $INETC_DIR" build/installer.nsi
else
  "$MAKENSIS" -NOCD build/installer.nsi
fi
npx electron-builder --win portable --x64
ls -lh dist/M.A.R.K-Setup.exe dist/M.A.R.K.exe
