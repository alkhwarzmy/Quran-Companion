"""Frozen multilingual speech features for short utterances."""
import hashlib
from pathlib import Path

import torch
import torchaudio

# Digest observed on the first HTTPS download from the official PyTorch bundle.
SHA = "2ad6f8ff9711c7acc72fbc6ffcdba6bc2582fba92c6b056d71de8a4ed77b6b22"


def load_encoder():
    hub = Path(__file__).resolve().parents[1] / "artifacts/hub"
    torch.hub.set_dir(str(hub))
    path = hub / "checkpoints/wav2vec2_xlsr_300m.pth"
    if not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        torch.hub.download_url_to_file(
            "https://download.pytorch.org/torchaudio/models/" + path.name,
            str(path), hash_prefix=SHA)
    with path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != SHA:
            raise ValueError("Unexpected XLS-R weights")
    return torchaudio.pipelines.WAV2VEC2_XLSR_300M.get_model().eval().requires_grad_(False)


@torch.no_grad()
def encode(model, audio):
    features, _ = model(audio.unsqueeze(0))
    if not torch.isfinite(features).all():
        raise ValueError("Invalid encoder output")
    return features[0]


if __name__ == "__main__":
    torch.set_num_threads(4)
    encoder = load_encoder()
    signal = torch.sin(torch.arange(16000) * (440 * 2 * torch.pi / 16000))
    print("Synthetic tone only", encode(encoder, signal).shape,
          sum(p.numel() for p in encoder.parameters()))
