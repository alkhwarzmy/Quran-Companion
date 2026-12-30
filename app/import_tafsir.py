"""Import unchanged tafsir_text from the three upstream v1.0 files in argv[1]."""
import hashlib
import json
from pathlib import Path
import sys

SOURCE = "https://github.com/yamanamr/quran-tafsir-jami-wajiz/tree/9ebcb53f813f538aa0d5ed483d67ac7cc7f67660"
FILES = {
    "001-020": "f4d677cfb1830cc4fed27b86267fcf34b101bd99c6aa7d05471cff31a4a648ba",
    "021-060": "547b97c85fc02f989b17141223c61f01efd552341685d5594ab78ebf4e62fdde",
    "061-114": "5ae8534e84b20713bf7c43f38f75d0ed42c00fe9b19cfb6bb6a621f2f3a97897",
}
assets = Path(__file__).parent / "src/main/assets"
chapters = {i: {} for i in range(1, 115)}
for part, expected in FILES.items():
    raw = (Path(sys.argv[1]) / f"ayah_tafsir_db_surah_{part}.json").read_bytes()
    if hashlib.sha256(raw).hexdigest() != expected:
        raise ValueError(f"Unexpected source {part}")
    for row in json.loads(raw):
        s, n, text = row["surah_number"], int(row["ayah_number"]), row["tafsir_text"]
        if n in chapters[s] or not text.strip():
            raise ValueError(f"Duplicate or empty entry {s}:{n}")
        chapters[s][n] = text

out = assets / "tafsir"
out.mkdir(exist_ok=True)
for s, entries in chapters.items():
    count = len(json.loads((assets / "phones" / f"{s}.json").read_text(encoding="utf8")))
    if set(entries) != set(range(1, count + 1)):
        raise ValueError(f"Incorrect verse coverage in {s}")
    data = dict(surah=s, source=SOURCE, author="الشيخ الدكتور أيمن فاتح آل عامر",
                license="https://creativecommons.org/licenses/by-nd/4.0/",
                verses=[entries[i] for i in range(1, count + 1)])
    (out / f"{s}.json").write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf8")
