#!/usr/bin/env bash
# Rebuilds the README / store images from the plain screenshots in docs/images/store/screens/.
#
#   tools/store_images.sh            # uses Chrome, Brave or Chromium, whichever it finds
#   CHROME=/path/to/browser tools/store_images.sh
#
# Writes, in docs/images/store/: 01-home.png … 07-settings.png (captioned, 1080×1920, in listing order) and
# feature-graphic.png (1024×500). The layout lives in tools/store_images.html. Screenshots come from a debug build's
# demo mode (adb shell am start -n com.shayor.cadence/.MainActivity --ez demo true), 1080 px wide, dark theme.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${CHROME:-}" ]; then
  for c in "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" \
           "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser" \
           "/Applications/Chromium.app/Contents/MacOS/Chromium" \
           google-chrome chromium chromium-browser; do
    if [ -x "$c" ] || command -v "$c" >/dev/null 2>&1; then CHROME="$c"; break; fi
  done
fi
[ -n "${CHROME:-}" ] || { echo "No Chromium-based browser found; set CHROME=/path/to/browser" >&2; exit 1; }

page="file://$PWD/tools/store_images.html"
out=docs/images/store
enc() { python3 -c 'import sys, urllib.parse; print(urllib.parse.quote(sys.argv[1]))' "$1"; }
render() { "$CHROME" --headless=new --hide-scrollbars --force-device-scale-factor=1 --window-size="$1" \
  --virtual-time-budget=3000 --screenshot="$PWD/$2" "$3" >/dev/null 2>&1; }

# name | screenshot | title | subtitle
while IFS='|' read -r name shot title subtitle; do
  render 1080,1920 "$out/$name.png" "$page?shot=$shot&title=$(enc "$title")&subtitle=$(enc "$subtitle")"
  echo "$out/$name.png"
done <<'SHOTS'
01-home|home|Everything at a glance|Battery, noise control and more
02-sound|sound|Shape your sound|Presets, BassWave and a six-band EQ
03-fine-tune|finetune|Make a preset yours|Fine-tune it and compare by ear
04-controls|controls|Every touch, your way|Choose what each gesture does
05-noise-modes|noise-modes|Your noise modes|Pick what a gesture switches between
06-playing|playing|Switch, check and find|Audio source, sound check and ring
07-settings|settings|Fine-tune the rest|Earbuds, alerts and appearance
SHOTS

render 1024,500 "$out/feature-graphic.png" "$page?feature=1"
echo "$out/feature-graphic.png"
