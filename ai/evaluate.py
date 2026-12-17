"""Offline scoring of independently reviewed, fixed-pause development recordings."""
import argparse
import json
from collections import Counter, defaultdict
from pathlib import Path

from Levenshtein import distance

from .listen import hisn, zipformer
from .reference import hafs, compare
from .train import read_audio


def ratio(n, d):
    return n / d if d else None


def measure(report, realized, events):
    """Match exact edit types and reference positions, retaining duplicate insertions."""
    if not isinstance(realized, str) or not realized.strip():
        raise ValueError("Realized transcript required")
    n = len(report["expected"])
    gold = Counter()
    for event in events:
        kind, pos = event["type"], event["position"]
        if (kind not in ("substitution", "insertion", "deletion")
                or type(pos) is not int or not 0 <= pos < n + (kind == "insertion")):
            raise ValueError("Invalid expert event")
        gold[kind, pos] += 1
    predicted = Counter((e["type"], e["position"]) for e in report["candidates"])
    hits = sum((predicted & gold).values())
    return Counter(clips=1, covered=int(report["status"] in ("review_required", "symbol_match")),
                   symbols=len(realized), edits=distance(realized, report["predicted"]),
                   tp=hits, fp=sum(predicted.values())-hits, fn=sum(gold.values())-hits)


def metrics(c):
    tp, fp, fn = c["tp"], c["fp"], c["fn"]
    return dict(counts=dict(c), coverage=ratio(c["covered"], c["clips"]),
                symbol_error_rate=ratio(c["edits"], c["symbols"]),
                precision=ratio(tp, tp+fp), recall=ratio(tp, tp+fn),
                f1=ratio(2*tp, 2*tp+fp+fn))


def evaluate(path, backend):
    total = Counter()
    groups = defaultdict(Counter)
    seen = set()
    with path.open(encoding="utf-8") as source:
        for line in source:
            row = json.loads(line)
            wav = (path.parent / row["wav"]).resolve()
            if (wav in seen or row["split"] != "dev" or row["reviewed_hafs"] is not True
                    or row["evaluation_allowed"] is not True or not row["speaker"]
                    or not row["condition"] or not isinstance(row["events"], list)):
                raise ValueError("Require unique, reviewed, authorized development recordings")
            seen.add(wav)
            ref = hafs(row["surah"], row["ayah"], row["pause"])
            if row["expected"] != ref["expected"]:
                raise ValueError("Expert event coordinates use a different reference")
            audio = read_audio(wav).numpy()
            heard = zipformer(audio) if backend == "zipformer" else hisn(audio, backend)
            counts = measure(compare(ref, heard), row["realized"], row["events"])
            total.update(counts)
            for key in ("speaker", "condition"):
                groups[(key, row[key])].update(counts)
    if not seen:
        raise ValueError("Empty development set")
    return {"backend": backend, "overall": metrics(total),
            "groups": [dict(by=k, value=v, **metrics(c)) for (k, v), c in groups.items()]}


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("manifest", type=Path)
    parser.add_argument("--backend", choices=["mhq", "zipformer", "hisn"], required=True)
    args = parser.parse_args()
    print(json.dumps(evaluate(args.manifest, args.backend), ensure_ascii=False, indent=2))
