"""Engineering checks only. Test symbols and tones have no linguistic meaning."""
import json
import tempfile
import unittest
import wave
from pathlib import Path

import torch

from ai.train import fit, prepare


class TransferTests(unittest.TestCase):
    def test_resume(self):
        examples = [(s, torch.arange(24).reshape(6, 4).float(), torch.tensor([1, 1]))
                    for s in ("train", "dev")]
        with tempfile.TemporaryDirectory() as root:
            a, b = Path(root) / "a", Path(root) / "b"
            fit(examples, {"X": 1}, "unit", a, 1, False)
            fit(examples, {"X": 1}, "unit", a, 2, True)
            fit(examples, {"X": 1}, "unit", b, 2, False)
            states = [torch.load(p / "epoch-0002.pt", weights_only=True) for p in (a, b)]
            for key in ("weight", "bias"):
                self.assertTrue(torch.equal(*(s["head"][key] for s in states)))

    def test_leakage(self):
        with tempfile.TemporaryDirectory() as root:
            manifest = Path(root) / "fixture.jsonl"
            rows = []
            for i, split in enumerate(("train", "dev")):
                name = split + ".wav"
                with wave.open(str(Path(root) / name), "wb") as f:
                    f.setparams((1, 2, 16000, 0, "NONE", "NONE"))
                    f.writeframes((torch.sin(torch.arange(8000) * (.1 + i)) * 5000)
                                  .short().numpy().tobytes())
                rows.append(dict(split=split, speaker=split, recording=split, wav=name,
                                 source_split="train", training_allowed=True,
                                 reviewed_hafs=True, realized_phones=["X"]))
            def check():
                manifest.write_text("\n".join(map(json.dumps, rows)))
                return prepare(manifest)
            self.assertEqual(check()[1], {"X": 1})
            for key, value in (("source_split", "test"), ("speaker", "train"),
                               ("recording", "train"), ("wav", "train.wav"),
                               ("training_allowed", False), ("reviewed_hafs", False)):
                original = rows[1][key]
                rows[1][key] = value
                with self.assertRaises(ValueError):
                    check()
                rows[1][key] = original
