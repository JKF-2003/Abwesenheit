#!/usr/bin/env bash
# Lädt Pyodide (Python für den Browser) herunter und legt es nach web/vendor/pyodide,
# damit Python auch ohne Internet funktioniert (wird für die Android-App benutzt).
set -euo pipefail
VERSION="${PYODIDE_VERSION:-0.27.7}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/web/vendor/pyodide"
if [ -f "$DEST/pyodide.asm.wasm" ] && grep -q "\"version\": \"$VERSION\"" "$DEST/package.json" 2>/dev/null; then
  echo "Pyodide $VERSION ist schon vorhanden."; exit 0
fi
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
(cd "$TMP" && npm pack "pyodide@$VERSION" --silent >/dev/null && tar -xzf pyodide-*.tgz)
mkdir -p "$DEST"
for f in pyodide.js pyodide.asm.js pyodide.asm.wasm python_stdlib.zip pyodide-lock.json package.json; do
  cp "$TMP/package/$f" "$DEST/"
done
echo "Pyodide $VERSION nach $DEST kopiert."
