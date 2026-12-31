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
  rsvg-convert -w "$s" -h "$s" stamp-mark-source.svg -o "res/mipmap-$d/ic_launcher.png"
  cp "res/mipmap-$d/ic_launcher.png" "res/mipmap-$d/ic_launcher_round.png"
done
mkdir -p res/drawable-xxxhdpi
rsvg-convert -w 432 -h 432 stamp-mark-source.svg -o res/drawable-xxxhdpi/ic_launcher_foreground.png
echo "Icons generated."
