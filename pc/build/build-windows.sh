#!/usr/bin/env bash
# Full build on Linux, without Wine: packaged app + NSIS installer + portable.
set -euo pipefail
cd "$(dirname "$0")/.."
npx electron-builder --win dir --x64
# inetc plugin (official Microsoft runtime download) ships with electron-builder's NSIS
INETC_DIR="$(find "$HOME/.cache/electron-builder/nsis" -type d -path '*plugins/x86-unicode' 2>/dev/null | head -1)"
if [ -n "$INETC_DIR" ]; then
  makensis -NOCD -X"!addplugindir $INETC_DIR" build/installer.nsi
else
  makensis -NOCD build/installer.nsi
fi
npx electron-builder --win portable --x64
ls -lh dist/M.A.R.K-Setup.exe dist/M.A.R.K.exe
