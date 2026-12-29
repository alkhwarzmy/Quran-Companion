"""Generate a single stopping reference. Indices refer to phonetic script symbols."""
from quran_transcript import Aya, MoshafAttributes, quran_phonetizer


def hafs(surah, ayah, pause=4):
    if not 1 <= surah <= 114 or not 1 <= ayah <= Aya(surah, 1).get().num_ayat_in_sura:
        raise ValueError("Unknown verse")
    if pause not in (2, 4, 6):
        raise ValueError("Expected 2, 4 or 6 counts")
    text = Aya(surah, ayah).get().uthmani
    return phonetic_reference(text, surah, ayah, pause)


def phonetic_reference(text, surah, ayah, pause):
    settings = MoshafAttributes(rewaya="hafs", madd_monfasel_len=4,
                                madd_mottasel_len=4, madd_mottasel_waqf=4,
                                madd_aared_len=pause)
    result = quran_phonetizer(text, settings, remove_spaces=True)
    # The phonetizer maps each original code point to a half-open symbol span.
    owners = [set() for _ in result.phonemes]
    word = 0
    for char, mapping in zip(text, result.mappings, strict=True):
        if char.isspace():
            word += 1
            continue
        for idx in range(*mapping.pos):
            owners[idx].add(word)
    word_ids = [next(iter(ids)) if len(ids) == 1 else None for ids in owners]
    return {"word_ids": word_ids, "verse": f"{surah}:{ayah}", "reference_text": text,
            "expected": result.phonemes, "madd_aared": pause}


def compare(reference, predicted):
    """Trace unit-cost edits. Suppress localization if multiple optimal paths exist."""
    expected = reference["expected"]
    report = dict(reference, predicted=predicted, confidence=None, candidates=[],
                  status="no_prediction")
    if not predicted:
        return report
    n, m = len(expected), len(predicted)
    if n * m > 1_000_000:
        raise ValueError("Split the recording into shorter prompts")
    cost = [list(range(m + 1))]
    ambiguous = [[False] * (m + 1)]
    for i, target in enumerate(expected, 1):
        cost.append([i])
        ambiguous.append([False])
        for j, observed in enumerate(predicted, 1):
            paths = [(cost[i-1][j-1] + (target != observed), ambiguous[i-1][j-1]),
                     (cost[i-1][j] + 1, ambiguous[i-1][j]),
                     (cost[i][j-1] + 1, ambiguous[i][j-1])]
            best = min(p[0] for p in paths)
            ties = [flag for value, flag in paths if value == best]
            cost[i].append(best)
            ambiguous[i].append(len(ties) > 1 or ties[0])
    report["symbol_distance"] = cost[n][m]
    # Conservative pilot guard against wrong prompts and truncated recitations.
    if "verse" in reference and cost[n][m] > 0.35 * n:
        return dict(report, status="check_prompt")
    if ambiguous[n][m]:
        return dict(report, status="ambiguous_alignment")
    edits = []
    i, j = n, m
    while i or j:
        if i and j and expected[i-1] == predicted[j-1]:
            i, j = i - 1, j - 1
            continue
        if i and cost[i][j] == cost[i-1][j] + 1:
            i -= 1
            kind, wanted, got = "deletion", expected[i], None
        elif j and cost[i][j] == cost[i][j-1] + 1:
            j -= 1
            kind, wanted, got = "insertion", None, predicted[j]
        else:
            i, j = i - 1, j - 1
            kind, wanted, got = "substitution", expected[i], predicted[j]
        edit = dict(type=kind, position=i, expected=wanted, observed=got)
        if "word_ids" in reference:
            ids = reference["word_ids"]
            owner = ids[i] if i < n else None
            if kind == "insertion" and (not i or i == n or ids[i-1] != owner):
                owner = None
            edit["word_index"] = owner
            edit["word"] = reference["reference_text"].split()[owner] if owner is not None else None
        edits.append(edit)
    return dict(report, status="review_required" if edits else "symbol_match",
                candidates=edits[::-1])


def compare_pauses(surah, ayah, predicted):
    """Compare three configured stopping lengths. Retain ties for human review."""
    variants = [hafs(surah, ayah, length) for length in (2, 4, 6)]
    reports = {v["expected"]: compare(v, predicted) for v in variants}
    minimum = min(r.get("symbol_distance", 0) for r in reports.values())
    best = [r for r in reports.values() if r.get("symbol_distance", 0) == minimum]
    result = best[0].copy()
    result["madd_aared"] = [v["madd_aared"] for v in variants
                            if reports[v["expected"]] in best]
    if len(best) > 1:
        result.update(word_ids=None, expected=[r["expected"] for r in best], candidates=[],
                      status="ambiguous_reference" if predicted else "no_prediction")
    return result
