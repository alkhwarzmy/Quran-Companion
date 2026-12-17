"""Small CPU transfer pilot on reviewed, speaker-disjoint training material."""
import argparse
import hashlib
import json
import os
import wave
from pathlib import Path

import torch
from torch import nn
from torchaudio.functional import edit_distance, resample

from .encoder import SHA, encode, load_encoder


def read_audio(path):
    with wave.open(path if hasattr(path, "read") else str(path), "rb") as source:
        rate, frames = source.getframerate(), source.getnframes()
        if (source.getnchannels() != 1 or source.getsampwidth() != 2
                or not 8000 <= rate <= 48000 or not rate / 4 <= frames <= rate * 10):
            raise ValueError("Require 0.25–10 s mono PCM16, 8–48 kHz")
        raw = source.readframes(frames)
    if len(raw) != 2 * frames:
        raise ValueError("Truncated audio")
    audio = torch.frombuffer(bytearray(raw), dtype=torch.int16).float() / 32768
    if audio.std() < 1e-5 or (audio.abs() >= 0.999).float().mean() > .01:
        raise ValueError("Review silent or clipped recording")
    return resample(audio, rate, 16000)


def prepare(path):
    rows = [json.loads(line) for line in path.read_text().splitlines() if line.strip()]
    if not 2 <= len(rows) <= 64:
        raise ValueError("Pilot requires 2–64 clips")
    groups, seen, data = {}, set(), []
    fingerprint = hashlib.sha256(SHA.encode())
    for row in rows:
        split = row["split"]
        phones = row["realized_phones"]
        if (row["source_split"] != "train" or split not in {"train", "dev"}
                or row["reviewed_hafs"] is not True or row["training_allowed"] is not True
                or not isinstance(phones, list) or not phones
                or not all(isinstance(p, str) and p.strip() for p in phones)):
            raise ValueError("Require reviewed training audio with realized phone tokens")
        for key in ("speaker", "recording"):
            group = row[key]
            if not group or groups.setdefault((key, group), split) != split:
                raise ValueError("Missing group or split leakage")
        audio = read_audio(path.parent / row["wav"])
        digest = hashlib.sha256(audio.numpy().tobytes()).digest()
        if digest in seen:
            raise ValueError("Duplicate audio")
        seen.add(digest)
        fingerprint.update(digest + json.dumps(row, sort_keys=True).encode())
        data.append((split, audio, phones))
    if {s for s, _, _ in data} != {"train", "dev"}:
        raise ValueError("Need both train and dev")
    tokens = sorted({p for s, _, seq in data if s == "train" for p in seq})
    vocab = {p: i for i, p in enumerate(tokens, 1)}  # zero is CTC blank
    if any(p not in vocab for _, _, seq in data for p in seq):
        raise ValueError("Unseen development token. Review training coverage.")
    return data, vocab, fingerprint.hexdigest()


def featurize(data, vocab):
    encoder = load_encoder()
    examples = []
    for split, audio, phones in data:
        x = encode(encoder, audio)
        y = torch.tensor([vocab[p] for p in phones])
        if len(y) + int((y[1:] == y[:-1]).sum()) > len(x):
            raise ValueError("Insufficient CTC frames including repeated phones")
        examples.append((split, x, y))
    return examples


def run_epoch(head, examples, optimizer=None):
    training = optimizer is not None
    head.train(training)
    losses, errors, count = [], 0, 0
    for split, x, y in examples:
        if (split == "train") != training:
            continue
        with torch.set_grad_enabled(training):
            scores = head(x).log_softmax(-1)
            loss = nn.functional.ctc_loss(scores[:, None], y, [len(x)], [len(y)])
            if not torch.isfinite(loss):
                raise ValueError("Nonfinite loss")
            if training:
                optimizer.zero_grad()
                loss.backward()
                nn.utils.clip_grad_norm_(head.parameters(), 1., error_if_nonfinite=True)
                optimizer.step()
        losses.append(loss.item())
        pred = scores.argmax(-1).unique_consecutive()
        errors += edit_distance(y.tolist(), pred[pred != 0].tolist())
        count += len(y)
    return {"ctc": sum(losses) / len(losses), "per": errors / count}


def fit(examples, vocab, fingerprint, output, epochs, resume):
    torch.manual_seed(42)
    head = nn.Linear(examples[0][1].size(-1), len(vocab) + 1)
    optimizer = torch.optim.AdamW(head.parameters(), lr=1e-3)
    scheduler = torch.optim.lr_scheduler.ReduceLROnPlateau(optimizer, patience=1)
    start, best, stale = 0, float("inf"), 0
    output.mkdir(parents=True, exist_ok=resume)
    if resume:
        state = torch.load(sorted(output.glob("epoch-*.pt"))[-1], weights_only=True)
        if state["fingerprint"] != fingerprint or state["vocab"] != vocab:
            raise ValueError("Data or encoder changed")
        head.load_state_dict(state["head"])
        optimizer.load_state_dict(state["optimizer"])
        scheduler.load_state_dict(state["scheduler"])
        start, best, stale = state["epoch"], state["best"], state["stale"]
    for epoch in range(start + 1, epochs + 1):
        if stale >= 5:
            break
        train = run_epoch(head, examples, optimizer)
        dev = run_epoch(head, examples)
        scheduler.step(dev["ctc"])
        stale = 0 if dev["per"] < best else stale + 1
        best = min(best, dev["per"])
        print(epoch, train, dev)
        target = output / f"epoch-{epoch:04d}.pt"
        temp = target.with_suffix(".tmp")
        with temp.open("xb") as stream:
            torch.save(dict(epoch=epoch, best=best, stale=stale, head=head.state_dict(),
                            optimizer=optimizer.state_dict(), scheduler=scheduler.state_dict(),
                            fingerprint=fingerprint, vocab=vocab, train=train, dev=dev,
                            encoder=SHA), stream)
        os.link(temp, target)
        temp.unlink()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("manifest", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--epochs", type=int, choices=range(1, 21), default=5)
    parser.add_argument("--resume", action="store_true")
    args = parser.parse_args()
    torch.set_num_threads(4)
    data, vocab, fingerprint = prepare(args.manifest)
    fit(featurize(data, vocab), vocab, fingerprint, args.output, args.epochs, args.resume)
