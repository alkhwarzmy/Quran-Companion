# Quran-Companion

## رفيق القرآن | Phase 1 research

Offline-first pronunciation assessment for prompted Hafs recitation. Frozen XLS-R transfer pilot implemented. Dataset access and source verification are pending. No recitation training or Android integration has started.

- [Literature](docs/LITERATURE_REVIEW.md) and [research questions](docs/RESEARCH_GAP.md)
- [Dataset evidence](docs/DATASET_ANALYSIS.md), [acquisition plan](docs/DATASET_ACQUISITION_PLAN.md) and [private storage](datasets/README.md)
- [Model comparison and resource estimates](docs/MODEL_COMPARISON.md) and [implementation roadmap](docs/SYSTEM_ARCHITECTURE.md)
- [Experiment log](docs/EXPERIMENT_LOG.md) and [checkpoint policy](models/README.md)

## CPU transfer pilot

Python 3.12 on Linux. From the checkout root run

```bash
python -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
.venv/bin/python -m ai.encoder
.venv/bin/python -m unittest discover -s tests
```

The encoder command downloads the official torchaudio XLS-R 300M checkpoint (~1.26 GB) into ignored artifacts storage if missing. It checks the observed SHA-256 and runs a generated tone. Verify model terms before redistribution.

Only after the [data audit](docs/DATASET_ACQUISITION_PLAN.md), prepare a private JSONL file outside Git. Each line needs wav (relative path to mono PCM16), speaker and recording (stable pseudonymous strings), source_split (train), split (train or dev), realized_phones (array of reviewed phone strings), reviewed_hafs and training_allowed (both true after verification). These are local fields. Never substitute prompts for realized transcripts or assume permissions from split names. Both partitions come from authorized training material. Reserve independent speakers for dev and exclude test material entirely. The inspection sample stays out of fitting.

```bash
.venv/bin/python -m ai.train /private/reviewed.jsonl artifacts/runs/pilot --epochs 5
.venv/bin/python -m ai.train /private/reviewed.jsonl artifacts/runs/pilot --resume --epochs 10
```

This bounded pilot caches up to 64 short utterances in RAM. It freezes all pretrained weights and optimizes a linear CTC head with AdamW. It uses deterministic manifest order, one utterance per update, validation-loss scheduling and early stopping on development PER. Training scores are online. Select the earliest checkpoint with minimum development PER. Resume from completed epochs in a trusted run directory. Use a fresh directory for a new run. This measures recognition only.
