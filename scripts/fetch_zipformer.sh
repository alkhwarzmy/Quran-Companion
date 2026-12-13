#!/usr/bin/env bash
# Local research only. Review Quran-Lab NPL 1.2 before use.
set -eu
cd "$(dirname "$0")/.."
mkdir -p artifacts/zipformer
cd artifacts/zipformer
fetch_checked() {
    local name=$1 digest=$2 url=$3
    if [ ! -e "$name" ]; then
        local tmp
        tmp=$(mktemp .download.XXXXXXXX)
        curl --proto '=https' --proto-redir '=https' -fsSL "$url" -o "$tmp"
        echo "$digest  $tmp" | sha256sum -c -
        ln "$tmp" "$name"
        unlink "$tmp"
    fi
    echo "$digest  $name" | sha256sum -c -
}
base=https://github.com/thehmzr/ayah-models/releases/download/phoneme-v3.1
fetch_checked LICENSE 77526bdbfac94132e5114c3a34492c33f915e4b7f310f00b9995500d3610cab5 https://raw.githubusercontent.com/thehmzr/ayah-models/main/LICENSE
fetch_checked tokens.txt 252c10687e442aa9291973065fae19fa39bcd681c4f5612ec496a647e20b43a1 "$base/tokens.txt"
model=zipformer_p_arabic_v3.1.int8.onnx
fetch_checked "$model" 31755836528da336a6192121cd7bc82cb41752dddb65566fd000b89c8686da6b "$base/$model"
