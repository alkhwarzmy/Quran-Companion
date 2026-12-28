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
