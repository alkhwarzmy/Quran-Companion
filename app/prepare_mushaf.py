"""Bundle the verbatim Tanzil text and notice. No network access from the app."""
import hashlib
import json
from pathlib import Path
import sys
from urllib.request import urlopen
import xml.etree.ElementTree as ET
from zipfile import ZipFile
from io import BytesIO

with urlopen("https://pypi.org/pypi/quran-transcript/0.8.0/json", timeout=30) as response:
    wheel = next(a for a in json.load(response)["urls"] if a["packagetype"] == "bdist_wheel")
with urlopen(wheel["url"], timeout=120) as response:
    data = response.read()
if hashlib.sha256(data).hexdigest() != wheel["digests"]["sha256"]:
    raise ValueError("Wheel digest mismatch")
with ZipFile(BytesIO(data)) as archive:
    base = "quran_transcript/quran-script/"
    xml = archive.read(base + "quran-uthmani-without-pause-sajda-hizb-marks.xml")
    reference = json.loads(archive.read(base + "quran-uthmani-imlaey.json"))["quran"]["sura"]

chapters = ET.fromstring(xml)
if len(chapters) != 114 or sum(map(len, chapters)) != 6236 or len(reference) != 114:
    raise ValueError("Incomplete Quran")
notice = xml.split(b"<!--", 1)[1].split(b"-->", 1)[0].decode()
if "Tanzil" not in notice:
    raise ValueError("Missing source notice")
out = Path(sys.argv[1]) / "mushaf"
out.mkdir(parents=True, exist_ok=True)
index = []
for i, chapter in enumerate(chapters, 1):
    original = reference[i - 1]
    if chapter.get("index") != str(i) or chapter.get("name") != original["@name"]:
        raise ValueError(f"Chapter mismatch {i}")
    verses = [a.attrib["text"] for a in chapter]
    if verses != [a["@uthmani"] for a in original["aya"]] or not all(verses):
        raise ValueError(f"Text mismatch {i}")
    for j, a in enumerate(chapter, 1):
        if a.get("index") != str(j):
            raise ValueError(f"Verse number mismatch {i}:{j}")
    index.append(dict(name=chapter.get("name"), count=len(verses)))
    payload = dict(notice=notice, verses=verses, opening=chapter[0].get("bismillah", ""))
    (out / f"{i}.json").write_text(json.dumps(payload, ensure_ascii=False), encoding="utf8")
(out / "index.json").write_text(json.dumps(index, ensure_ascii=False), encoding="utf8")

# Package only one continuous search stream. The per-verse aligner uses all
# configured stopping lengths and the original word mapping.
with (out / "search.txt").open("w", encoding="utf8") as stream:
    for i, chapter in enumerate(chapters, 1):
        path = Path(__file__).parent / "src/main/assets/phones" / f"{i}.json"
        rows = json.loads(path.read_text(encoding="utf8"))
        if len(rows) != len(chapter):
            raise ValueError(f"Missing phone references in {i}")
        for j, (verse, (digest, variants)) in enumerate(zip(chapter, rows), 1):
            text = verse.attrib["text"]
            if hashlib.sha256(text.encode()).hexdigest() != digest or not variants:
                raise ValueError(f"Stale phone mapping for {i}:{j}")
            for phones, owners in variants:
                if not phones or len(phones) != len(owners) or any(n < -1 or n >= len(text.split()) for n in owners):
                    raise ValueError(f"Invalid word mapping for {i}:{j}")
            stream.write(f"{i} {j} {variants[0][0]}\n")

# Check the exact imported edition and its mapping to the bundled Quran.
tafsir_hash = hashlib.sha256()
for i, chapter in enumerate(chapters, 1):
    path = Path(__file__).parent / "src/main/assets/tafsir" / f"{i}.json"
    raw = path.read_bytes()
    tafsir_hash.update(raw)
    data = json.loads(raw)
    if (data["surah"] != i or len(data["verses"]) != len(chapter)
            or any(not t.strip() for t in data["verses"])):
        raise ValueError(f"Invalid tafsir coverage for {i}")
if tafsir_hash.hexdigest() != "7b76b4275d47200ce9a6e2d6938522c22f8a1692e39ee56ebc2fc80513267af2":
    raise ValueError("Unexpected change to Al-Jami Al-Wajiz. Verify against the pinned source.")
