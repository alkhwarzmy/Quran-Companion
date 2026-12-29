#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash scripts/fetch_zipformer.sh
out=app/build/generated/speech
mkdir -p "$out/assets/zipformer"
cp artifacts/zipformer/{LICENSE,tokens.txt,zipformer_p_arabic_v3.1.int8.onnx} "$out/assets/zipformer/"
aar="$out/sherpa.aar"
if [ ! -e "$aar" ]; then
  curl --retry 3 -fsSL https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.12.39/sherpa-onnx-1.12.39.aar -o "$aar.tmp"
  mv "$aar.tmp" "$aar"
fi
echo "d228a731ec3125170c962e2d52ad3fe012f3616e5047a87e2743d851d69c176d  $aar" | sha256sum -c -
