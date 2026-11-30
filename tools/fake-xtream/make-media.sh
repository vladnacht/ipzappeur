#!/usr/bin/env bash
# Generates the test streams served by server.py: a 20 s MPEG-TS clip and its HLS version.
set -euo pipefail
OUT="$(cd "$(dirname "$0")" && pwd)/media"
mkdir -p "$OUT/hls"
# A dark, muted moving picture: screenshots then show the app, not a garish test card behind it.
SRC=(-f lavfi -i "testsrc2=size=1280x720:rate=25,hue=s=0,eq=brightness=-0.32:contrast=0.5" -f lavfi -i "sine=frequency=440:sample_rate=48000" -t 20)
ENC=(-c:v libx264 -preset veryfast -pix_fmt yuv420p -g 50 -b:v 2500k -c:a aac -b:a 128k)
ffmpeg -loglevel error -y "${SRC[@]}" "${ENC[@]}" -f mpegts "$OUT/test.ts"
ffmpeg -loglevel error -y "${SRC[@]}" "${ENC[@]}" -f hls -hls_time 4 -hls_list_size 0 \
  -hls_segment_filename "$OUT/hls/seg%d.ts" "$OUT/hls/index.m3u8"
echo "media ready in $OUT"
