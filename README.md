# Quran Companion | رفيق القرآن

## التفسير دون اتصال

أظهر نص الآيات خارج التسجيل واضغط «تفسير الآية» أسفل الآية المطلوبة. تنقّل بين الآيات والسور وغيّر حجم الخط دون تغيير نطاق الحفظ.

يشمل التطبيق تفسير الآيات الـ٦٢٣٦ من [الجامع الوجيز في تفسير آي الكتاب العزيز](https://github.com/yamanamr/quran-tafsir-jami-wajiz/tree/9ebcb53f813f538aa0d5ed483d67ac7cc7f67660) للشيخ الدكتور أيمن فاتح آل عامر، الإصدار 1.0، بالنص الأصلي دون تعديل وفق [CC BY-ND 4.0](https://creativecommons.org/licenses/by-nd/4.0/).


يتضمن المستودع [تطبيق Android للمصحف والحفظ دون اتصال](ANDROID.md) وأدوات تحليل التلاوة. تدعم نسخة Android المتابعة الصوتية المحلية والتعرف التلقائي التجريبي.

واجهة عربية تجريبية لمقارنة تلاوة آية قصيرة برواية حفص عن عاصم بمرجع صوتي. اختر السورة والآية وسجّل صوتك، ثم راجع التسجيل قبل الضغط على **تحليل التلاوة**. قد تكون الفروق ناتجة عن خطأ في التعرّف الصوتي. لا تُغني النتيجة عن مراجعة معلّم مؤهل.

This research prototype generates Hafs phonetic references, decodes short recordings and locates possible differences. It runs on CPU after setup. The web preview and CLI support pretrained inference. The separate XLS-R training pilot awaits reviewed data. Learner accuracy, calibrated confidence, comprehensive Tajweed grading and on-device performance validation remain open.

## 1. Install on Linux

Use Python 3.12 with venv, Git, Bash, curl and sha256sum. In a new checkout run

```bash
git clone https://github.com/alkhwarzmy/Quran-Companion.git
cd Quran-Companion
```

In Codex Cloud select the current environment version and the repository's main branch. Use the existing checkout at `/workspace/Quran-Companion` when present. Run all remaining commands from the repository root.

```bash
python3.12 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
.venv/bin/python -m pip check
.venv/bin/python -m unittest discover -s tests
.venv/bin/python -m ai.listen 112 1
```

The last command prints the Uthmani text and reference symbols for Al-Ikhlas 1. This check needs no model weights. Unit tests use fixtures and do not measure learner accuracy.

## 2. Start the Arabic preview

```bash
bash scripts/fetch_mhq.sh
.venv/bin/python -m ai.preview
```

Open [the preview](http://localhost:3000) on the machine running the server. In Cloud use the Cloud desktop browser or an authenticated preview for port 3000. The server listens on all interfaces without authentication. Use a private network. Stop with Ctrl+C.

1. Select a surah, ayah and an installed backend. MHQ is sufficient for the first run. Its download uses GitHub and requires no Hugging Face account.
2. Allow microphone access on localhost or HTTPS, or select a mono 16-bit PCM WAV file. Record one complete verse ending with a stop, between 0.25 and 10 seconds. The accepted sample rate range is 8–48 kHz.
3. Play back the clip. **تحليل التلاوة** sends the audio to the preview server for processing in memory. With a cloud server the recording leaves your device. Only use recordings authorized for that environment.
4. Inspect possible word locations and expand **تفاصيل مقارنة الرموز**. A match only means that the decoded symbols agree with a configured reference. On an ambiguous result or a prompt mismatch, confirm the verse and try another recording.

No audio is bundled. To enable the optional demonstration, put an authorized basmala clip at `artifacts/preview/sample.wav`. Anyone who can access the server can retrieve that sample.

## 3. Run audio analysis from the terminal

Replace the example paths below with your private files. For a basmala recording run

```bash
.venv/bin/python -m ai.listen 1 1 --backend mhq --wav /private/basmala.wav
```

The mhq backend uses [a third-party re-quantization](https://github.com/faidarinal/mhq-aset/tree/779de1c6e14dd039293d35aafcce5725a9279682) of HisnLabs v2, declared Apache-2.0 by the distributor. Checksums pin observed files and do not certify equivalence to the original. The official hisn backend remains separate. Use --backend mhq with ai.listen to run the derivative. Word indices are zero-based. Ambiguous boundaries omit word labels. Above 35% symbol distance the pilot suppresses individual edits and suggests checking the prompt. This heuristic is uncalibrated.

Install requirements.txt as above. Reference generation uses [Quran Transcript 0.8.0](https://github.com/obadx/quran-transcript) (MIT package, retain upstream text notices). Inspect the [Quran-Lab NPL 1.2](https://github.com/thehmzr/ayah-models/blob/main/LICENSE) before using the optional Zipformer backend. Keep this experiment local and separate from training. No charging for the model or powered features. Share-alike includes models trained or evaluated using its outputs. Keep the license with any distributed assets. Automatic feedback can be wrong and cannot replace a qualified teacher.

```bash
.venv/bin/python -m ai.listen 112 1
bash scripts/fetch_zipformer.sh
.venv/bin/python -m ai.listen 1 1 --backend zipformer --wav /private/basmala.wav
```

For one complete stopped verse use mono PCM16 WAV, 0.25–10 s at 8–48 kHz. Reference-only mode defaults to four counts. Audio mode compares madd aared settings 2, 4 and 6 unless --pause selects one. The closest symbolic representation does not certify timing. A wrong prompt, partial verse, connected reading or recognition error can produce spurious differences. Use locally for research only.

Output positions index phonetic script code points starting at zero. Insertions refer to gaps. These units include vowels and repeated length markers. They are not word indices, timestamps or necessarily individual phones. Ambiguous optimal paths and empty decodes suppress candidate edits. Confidence remains null pending calibration. Do not expose diagnostic judgments to learners.

The experimental --backend hisn adapter expects artifacts/hisn/config.json from [HisnLabs](https://github.com/HisnLabs/tajweed/tree/74cd9f507dc3d07e4deb25e876e1011a3a9ff72d) and a trusted model-int8.onnx from [the model publisher](https://huggingface.co/Hisnlabs/tajweed-v2). Upstream declares Apache-2.0. Verify the weight revision and terms before use. Only frontend and decoder components have been tested. No APK assets are used.

## 4. Prepare data and run the optional XLS-R pilot

Check public metadata access before considering acquisition.

```bash
curl -fsSL https://huggingface.co/api/datasets/IqraEval/Iqra_train -o /dev/null
.venv/bin/python -m ai.encoder
```

A successful metadata request establishes connectivity only. Verify data terms, annotation semantics, consent and speaker separation independently. Keep recordings, manifests, weights and run outputs outside version control.

The encoder command downloads the official torchaudio XLS-R 300M checkpoint (~1.26 GB) into ignored artifacts storage if missing. It checks the observed SHA-256 and runs a generated tone. Verify model terms before redistribution.

Only after the [data audit](docs/DATASET_ACQUISITION_PLAN.md), prepare a private JSONL file outside Git. Each line needs wav (relative path to mono PCM16), speaker and recording (stable pseudonymous strings), source_split (train), split (train or dev), realized_phones (array of reviewed phone strings), reviewed_hafs and training_allowed (both true after verification). These are local fields. Never substitute prompts for realized transcripts or assume permissions from split names. Both partitions come from authorized training material. Reserve independent speakers for dev and exclude test material entirely. The inspection sample stays out of fitting.

```bash
.venv/bin/python -m ai.train /private/reviewed.jsonl artifacts/runs/pilot --epochs 5
.venv/bin/python -m ai.train /private/reviewed.jsonl artifacts/runs/pilot --resume --epochs 10
```

This bounded pilot caches up to 64 short utterances in RAM. It freezes all pretrained weights and optimizes a linear CTC head with AdamW. It uses deterministic manifest order, one utterance per update, validation-loss scheduling and early stopping on development PER. Training scores are online. Select the earliest checkpoint with minimum development PER. Resume from completed epochs in a trusted run directory. Use a fresh directory for a new run. This measures recognition only.

## 5. Score development recordings

Run `.venv/bin/python -m ai.evaluate /private/dev.jsonl --backend mhq`. Each reviewed row requires wav, pseudonymous speaker, condition, split set to dev, reviewed_hafs and evaluation_allowed set to true, integer surah, ayah and pause, expected and realized phonetic script strings and an events array. Each event has type (substitution, deletion, insertion) and zero-based position in the expected string or gap. Require independent speaker and recording groups before scoring. Never evaluate other models using Zipformer outputs.

Use a fixed expert-selected pause for reproducible event coordinates. Report symbol error rate against realized speech, coverage and exact position-plus-type precision, recall and F1. Abstentions count as missed gold events. Undefined ratios are null. Private per-group outputs must stay local. No accuracy claim is warranted until independently labeled recordings are available.

## 6. Troubleshooting

| Symptom | Action |
|---|---|
| HTTP 403 from the network proxy | Check the running environment's allowed domains. Start a new task with the latest published configuration if the active session predates it. A Hub access token cannot fix a blocked network route. |
| Checksum mismatch | Stop using the file and compare the upstream revision and expected digest. Preserve existing files for investigation. |
| Model unavailable | Run the appropriate fetch script from the project root and refresh the preview. Weights are stored in ignored artifact directories. |
| Audio rejected | Check duration, channels, bit depth and rate. Re-record silent or heavily clipped audio. |
| Training rejects a manifest | Check reviewed labels, disjoint groups, duplicates and development vocabulary coverage. Keep held-out test data sealed. |

## Research and engineering notes

- [Literature](docs/LITERATURE_REVIEW.md) and [research questions](docs/RESEARCH_GAP.md)
- [Dataset evidence](docs/DATASET_ANALYSIS.md), [acquisition plan](docs/DATASET_ACQUISITION_PLAN.md) and [private storage](datasets/README.md)
- [Model comparison and resource estimates](docs/MODEL_COMPARISON.md) and [implementation roadmap](docs/SYSTEM_ARCHITECTURE.md)
- [Experiment log](docs/EXPERIMENT_LOG.md) and [checkpoint policy](models/README.md)
- [Misbar Quran comparison](docs/MISBAR_COMPARISON.md)

Run scripts download third-party assets under their respective terms. Review those terms before modifying or distributing any model or derived artifact.
