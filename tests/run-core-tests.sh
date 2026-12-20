#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
if command -v javac >/dev/null; then compiler=(javac); else compiler=(java -m jdk.compiler/com.sun.tools.javac.Main); fi
"${compiler[@]}" -d "$tmp" app/src/main/java/com/lucas/xgif/{Links,GifEncoder}.java tests/CoreTest.java
java -cp "$tmp" com.lucas.xgif.CoreTest "$tmp/test.gif"
python3 - "$tmp/test.gif" <<'PY'
import sys
from PIL import Image
im=Image.open(sys.argv[1])
assert im.size==(320,240) and im.n_frames==3 and im.info["loop"]==0
for i,d in enumerate((80,90,100)):
    im.seek(i); im.load()
    assert im.info["duration"]==d
    if i==0: assert im.convert("RGB").getpixel((20,20))==(0,255,0)
print("Pillow GIF decode test passed")
PY
