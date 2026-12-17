"""Local single-verse research inference. No download or learner grading."""
import argparse
import hashlib
from functools import lru_cache
import json
from pathlib import Path

import numpy as np

from .reference import compare, compare_pauses, hafs

ROOT = Path(__file__).resolve().parents[1] / "artifacts"


def verified(path, digest):
    with path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != digest:
            raise ValueError(f"Unexpected asset: {path.name}")
    return str(path)


@lru_cache(maxsize=1)
def streaming_model():
    import sherpa_onnx
    folder = ROOT / "zipformer"
    verified(folder / "LICENSE", "77526bdbfac94132e5114c3a34492c33f915e4b7f310f00b9995500d3610cab5")
    recognizer = sherpa_onnx.OnlineRecognizer.from_zipformer2_ctc(
        tokens=verified(folder / "tokens.txt",
                        "252c10687e442aa9291973065fae19fa39bcd681c4f5612ec496a647e20b43a1"),
        model=verified(folder / "zipformer_p_arabic_v3.1.int8.onnx",
                       "31755836528da336a6192121cd7bc82cb41752dddb65566fd000b89c8686da6b"))
    return recognizer


def zipformer(audio):
    recognizer = streaming_model()
    stream = recognizer.create_stream()
    for start in range(0, len(audio), 3200):
        stream.accept_waveform(16000, audio[start:start+3200])
        while recognizer.is_ready(stream):
            recognizer.decode_stream(stream)
    stream.accept_waveform(16000, np.zeros(8000, dtype=np.float32))
    stream.input_finished()
    while recognizer.is_ready(stream):
        recognizer.decode_stream(stream)
    return recognizer.get_result(stream).replace(" ", "")


def decode(scores, symbols):
    if scores.ndim != 2 or scores.shape[1] != len(symbols)+1 or not np.isfinite(scores).all():
        raise ValueError("Unexpected CTC output")
    ids = scores.argmax(axis=1)
    return "".join(symbols[k-1] for t, k in enumerate(ids) if k and (not t or ids[t-1] != k))


@lru_cache(maxsize=2)
def hisn_model(backend):
    import onnxruntime as ort
    from faster_whisper.feature_extractor import FeatureExtractor
    folder = ROOT / "hisn"
    path = folder / "config.json"
    verified(path, "f1351c5753a77061eb1788b0e4e8863a6e197f0a56ace0adffd2cae6db43f369")
    config = json.loads(path.read_text())
    weights = str(folder / "model-int8.onnx")
    if backend == "mhq":
        weights = verified(folder / "mhq.onnx",
                           "7e87e867afff6561a4238df33b84ddc9a685c6265eb5e6294693ed97c20be459")
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2
    model = ort.InferenceSession(weights, options, providers=["CPUExecutionProvider"])
    return model, config, FeatureExtractor(feature_size=80)


def hisn(audio, backend="hisn"):
    model, config, extractor = hisn_model(backend)
    mel = extractor(np.pad(audio, 6400), padding=0)
    inputs = {"mel": mel[None, :, :mel.shape[1] // 2 * 2].astype(np.float32),
              "riwaya": np.array([config["riwayat"].index("hafs")], dtype=np.int64)}
    return decode(model.run(None, inputs)[0][0], config["phonemes"])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("surah", type=int)
    parser.add_argument("ayah", type=int)
    parser.add_argument("--pause", type=int, choices=(2, 4, 6))
    parser.add_argument("--wav", type=Path)
    parser.add_argument("--backend", choices=("zipformer", "hisn", "mhq"))
    args = parser.parse_args()
    if bool(args.wav) != bool(args.backend):
        parser.error("Supply both --wav and --backend for audio inference")
    report = hafs(args.surah, args.ayah, args.pause or 4)
    if args.wav:
        from .train import read_audio
        audio = read_audio(args.wav).numpy()
        heard = zipformer(audio) if args.backend == "zipformer" else hisn(audio, args.backend)
        report = (compare(report, heard) if args.pause else
                  compare_pauses(args.surah, args.ayah, heard))
        report["backend"] = args.backend
        report["warning"] = "Automatic feedback can be wrong and cannot replace a qualified teacher."
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
