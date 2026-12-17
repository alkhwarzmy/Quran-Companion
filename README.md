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

## Offline Hafs research CLI

Install requirements.txt as above. Reference generation uses [Quran Transcript 0.8.0](https://github.com/obadx/quran-transcript) (MIT package, retain upstream text notices). Inspect the [Quran-Lab NPL 1.2](https://github.com/thehmzr/ayah-models/blob/main/LICENSE) before using the optional Zipformer backend. Keep this experiment local and separate from training. No charging for the model or powered features. Share-alike includes models trained or evaluated using its outputs. Keep the license with any distributed assets. Automatic feedback can be wrong and cannot replace a qualified teacher.

```bash
.venv/bin/python -m ai.listen 112 1
bash scripts/fetch_zipformer.sh
.venv/bin/python -m ai.listen 1 1 --backend zipformer --wav /private/basmala.wav
```

For one complete stopped verse use mono PCM16 WAV, 0.25–10 s at 8–48 kHz. Reference-only mode defaults to four counts. Audio mode compares madd aared settings 2, 4 and 6 unless --pause selects one. The closest symbolic representation does not certify timing. A wrong prompt, partial verse, connected reading or recognition error can produce spurious differences. Use locally for research only.

Output positions index phonetic script code points starting at zero. Insertions refer to gaps. These units include vowels and repeated length markers. They are not word indices, timestamps or necessarily individual phones. Ambiguous optimal paths and empty decodes suppress candidate edits. Confidence remains null pending calibration. Do not expose diagnostic judgments to learners.

The experimental --backend hisn adapter expects artifacts/hisn/config.json from [HisnLabs](https://github.com/HisnLabs/tajweed/tree/74cd9f507dc3d07e4deb25e876e1011a3a9ff72d) and a trusted model-int8.onnx from [the model publisher](https://huggingface.co/Hisnlabs/tajweed-v2). Upstream declares Apache-2.0. Verify the weight revision and terms before use. Only frontend and decoder components have been tested. No APK assets are used.

## Resume in a new cloud task

Compare the source archive with the existing checkout before importing. Preserve newer user edits. No recordings or weights are distributed. Check the active environment's Hugging Face access with a read-only request to https://huggingface.co/api/datasets/IqraEval/Iqra_train before acquisition. Review the acquisition protocol and licenses. Prior approval covers downloading and training on eligible data. Keep test data sealed and never turn a prompt into a realized transcript.

After installing requirements in the virtual environment, run the following from the checkout root.

```bash
bash scripts/fetch_mhq.sh
.venv/bin/python -m unittest discover -s tests
.venv/bin/python -m ai.preview
```

The personal preview uses port 3000. Keep it private. Use localhost or HTTPS for microphone permission. Capture ends at ten seconds. Analyze sends the in-memory WAV to the preview server. The optional local sample is artifacts/preview/sample.wav. The separate Zipformer experiment requires its own download and terms above.

The mhq backend uses [a third-party re-quantization](https://github.com/faidarinal/mhq-aset/tree/779de1c6e14dd039293d35aafcce5725a9279682) of HisnLabs v2, declared Apache-2.0 by the distributor. Checksums pin observed files and do not certify equivalence to the original. The official hisn backend remains separate. Use --backend mhq with ai.listen to run the derivative. Word indices are zero-based. Ambiguous boundaries omit word labels. Above 35% symbol distance the pilot suppresses individual edits and suggests checking the prompt. This heuristic is uncalibrated.

## Development scoring

Run `.venv/bin/python -m ai.evaluate /private/dev.jsonl --backend mhq`. Each reviewed row requires wav, pseudonymous speaker, condition, split set to dev, reviewed_hafs and evaluation_allowed set to true, integer surah, ayah and pause, expected and realized phonetic script strings and an events array. Each event has type (substitution, deletion, insertion) and zero-based position in the expected string or gap. Require independent speaker and recording groups before scoring. Never evaluate other models using Zipformer outputs.

Use a fixed expert-selected pause for reproducible event coordinates. Report symbol error rate against realized speech, coverage and exact position-plus-type precision, recall and F1. Abstentions count as missed gold events. Undefined ratios are null. Private per-group outputs must stay local. No accuracy claim is warranted until independently labeled recordings are available.
