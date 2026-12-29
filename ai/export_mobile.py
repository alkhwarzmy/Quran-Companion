"""Generate compact verse-local phonetic alignments for offline practice."""
import hashlib
import json
import xml.etree.ElementTree as ET
from pathlib import Path
import quran_transcript
from .reference import phonetic_reference

def main():
    source = Path(quran_transcript.__file__).parent / "quran-script/quran-uthmani-without-pause-sajda-hizb-marks.xml"
    out = Path("app/src/main/assets/phones")
    out.mkdir(exist_ok=True)
    chapters = ET.parse(source).getroot()
    for i, chapter in enumerate(chapters, 1):
        rows = []
        for j, verse in enumerate(chapter, 1):
            text = verse.attrib["text"]
            refs = {}
            for pause in (2, 4, 6):
                ref = phonetic_reference(text, i, j, pause)
                phones = ref["expected"]
                assert len(phones) == len(ref["word_ids"]) and all(ord(c) < 65536 for c in phones)
                refs[phones] = [n if n is not None else -1 for n in ref["word_ids"]]
            rows.append([hashlib.sha256(text.encode()).hexdigest(), list(refs.items())])
        (out / f"{i}.json").write_text(json.dumps(rows, ensure_ascii=False, separators=(",", ":")) + "\n")
        print(i, flush=True)

if __name__ == "__main__":
    main()
