#!/usr/bin/env bash
# Recreates the fixtures with ImageMagick. Each image comes with a .rgba file holding the pixels
# ImageMagick reads back from it, as 8-bit RGBA. The tests compare our decoders with those.
#
# The real-*.xwd files are not recreated here. They were taken with xwd 1.0.10 from a separate
# Xwayland server that showed only a small gradient.
# ImageMagick cannot read the -xy file, so it shares its pixels with the ordinary dump.
set -euo pipefail
cd "$(dirname "$0")/fixtures"

color=(-size 13x11 gradient:red-blue '(' -size 13x11 gradient:lime-black -rotate 180 ')' -compose plus -composite)
alpha=("${color[@]}" '(' -size 13x11 gradient:white-black ')' -alpha off -compose copy-opacity -composite)
gray=(-size 13x11 gradient:white-black)

for interlace in none line; do
  p=$([ $interlace = none ] && echo plain || echo adam7)
  o=(-interlace $interlace -define png:exclude-chunks=date,tIME)
  for depth in 8 16; do
    magick "${color[@]}" "${o[@]}" -define png:color-type=2 -define png:bit-depth=$depth rgb$depth-$p.png
    magick "${alpha[@]}" "${o[@]}" -define png:color-type=6 -define png:bit-depth=$depth rgba$depth-$p.png
    magick "${alpha[@]}" -colorspace gray "${o[@]}" -define png:color-type=4 -define png:bit-depth=$depth graya$depth-$p.png
    magick "${gray[@]}" "${o[@]}" -define png:color-type=0 -define png:bit-depth=$depth gray$depth-$p.png
  done
  for depth in 1 2 4; do
    magick "${gray[@]}" -dither none -colors $((1 << depth)) -depth $depth "${o[@]}" -define png:color-type=0 -define png:bit-depth=$depth gray$depth-$p.png
  done
  for depth in 1 2 4 8; do
    magick "${color[@]}" -dither none -colors $((1 << depth)) "${o[@]}" -define png:color-type=3 -define png:bit-depth=$depth indexed$depth-$p.png
  done
done

magick "${color[@]}" -type TrueColor truecolor.xwd
magick "${color[@]}" -dither none -colors 16 -type Palette palette.xwd
magick "${gray[@]}" -type Grayscale gray.xwd

for file in *.png *.xwd; do
  [[ $file == real-* ]] && continue
  magick "$file" -depth 8 "rgba:${file%.*}-${file##*.}.rgba"
done
