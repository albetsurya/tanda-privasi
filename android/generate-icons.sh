#!/bin/bash
# Generate launcher PNG icons from the site logo SVG (stamp-mark-source.svg,
# copied from https://watermark.askstudio.web.id/icons/stamp-mark.svg).
# Requires rsvg-convert (librsvg) or ImageMagick with SVG support.
set -e
cd "$(dirname "$0")"
declare -A SIZES=( [mdpi]=48 [hdpi]=72 [xhdpi]=96 [xxhdpi]=144 [xxxhdpi]=192 )
for d in "${!SIZES[@]}"; do
  s=${SIZES[$d]}
  mkdir -p "res/mipmap-$d"
  if command -v rsvg-convert >/dev/null; then rsvg-convert -w "$s" -h "$s" stamp-mark-source.svg -o "res/mipmap-$d/ic_launcher.png"; else test -f "${TANDA_ICON_PNG:-}" || { echo "Install rsvg-convert or provide existing logo PNG in TANDA_ICON_PNG"; exit 1; }; convert "$TANDA_ICON_PNG" -resize "${s}x${s}" "PNG32:res/mipmap-$d/ic_launcher.png"; fi
  cp "res/mipmap-$d/ic_launcher.png" "res/mipmap-$d/ic_launcher_round.png"
done
mkdir -p res/drawable-xxxhdpi
if command -v rsvg-convert >/dev/null; then rsvg-convert -w 432 -h 432 stamp-mark-source.svg -o res/drawable-xxxhdpi/ic_launcher_foreground.png; else convert "$TANDA_ICON_PNG" -resize 432x432 PNG32:res/drawable-xxxhdpi/ic_launcher_foreground.png; fi
echo "Icons generated."
