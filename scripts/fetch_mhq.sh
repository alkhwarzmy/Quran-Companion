#!/usr/bin/env bash
# Apache-2.0 HisnLabs derivative re-quantized by mhq-aset.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p artifacts/hisn
cd artifacts/hisn
base=https://raw.githubusercontent.com/faidarinal/mhq-aset/779de1c6e14dd039293d35aafcce5725a9279682/tajwid
config=https://raw.githubusercontent.com/HisnLabs/tajweed/74cd9f507dc3d07e4deb25e876e1011a3a9ff72d/config.json
fetch_pair() {
    local file=$1 digest=$2 tmp
    shift 2
    if [[ ! -e "$file" ]]; then
        tmp=$(mktemp .asset.XXXXXXXX)
        for url in "$@"; do
            curl --proto '=https' --proto-redir '=https' -fsSL "$url" >> "$tmp"
        done
        echo "$digest  $tmp" | sha256sum -c -
        ln "$tmp" "$file"
        unlink "$tmp"
    fi
    echo "$digest  $file" | sha256sum -c -
}
fetch_pair config.json f1351c5753a77061eb1788b0e4e8863a6e197f0a56ace0adffd2cae6db43f369 "$config"
fetch_pair mhq.onnx 7e87e867afff6561a4238df33b84ddc9a685c6265eb5e6294693ed97c20be459 \
    "$base/model-int8.onnx.part0" "$base/model-int8.onnx.part1"
