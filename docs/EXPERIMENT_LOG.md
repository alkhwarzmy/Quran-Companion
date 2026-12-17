# Experiment log

## R00 — 2026-12-12 — feasibility review

- Starting commit 6895696 on work, clean checkout containing only README.md. No code, dependencies or existing tests. Python 3.12.14. Direct pip launcher failed due to a missing interpreter path. Verify python -m pip in a fresh virtual environment before stage 1.
- Card and API requests for all four datasets, ISCA index and arXiv abstract blocked with HTTP 403 even after escalation. Research references await direct verification. Network proposal saved separately for user review.
- Zero audio files, weights, model runs or evaluation scores. No scientific result. Proposed B baseline and 12-clip inspection remain conditional.
- Next record should include source URLs, revisions, license excerpts, split evidence, annotation schema and approval scope.

For future experiments record hypothesis, immutable inputs, run ID, commit, hardware, seed, command, split hashes, exclusions, checkpoint hash, metrics and uncertainty, failure examples, decision and next gate.

## R01 — 2026-12-12 — pretrained transfer setup

- User authorized download and training using pretrained weights. Switched from the proposed scratch GRU to a frozen multilingual XLS-R encoder for CPU feasibility.
- HTTP 403 from the network proxy for Iqra_train metadata and card even with escalated access. No local sample available. Network draft extended for Hugging Face transfer hosts. No dataset rows downloaded or verified.
- Installed CPU dependencies from requirements.txt. pip check passed. Official PyTorch wav2vec2_xlsr_300m.pth downloaded (1,261,921,380 bytes, observed hash in ai/encoder.py). Loaded 315,437,696 frozen parameters. A one-second 16 kHz tone yielded 49 × 1024 finite features.
- Two unit tests passed on generated fixtures covering safeguards and epoch resume equivalence. No real recitation updates, validation metrics or learned phone checkpoint. Next verify rights and schema, audit the sample and construct disjoint reviewed partitions before fitting.

## R02 — 2026-12-13 — offline inference smoke test

- Installed pinned CPU dependencies and checked consistency. Six unit tests passed. [Zipformer mirror](https://github.com/thehmzr/ayah-models/releases/tag/phoneme-v3.1) identifies upstream Quran-Lab revision 3da514fc833b22c902ee466a7710cf399896f2f0. Matched published SHA-256 values. Local NPL research only, separate from the XLS-R pipeline. The mirror's optional reference JSON is unused.
- Inspected two short MP3s (001 and 112) from [GodAloneOSS/audios](https://github.com/GodAloneOSS/audios/tree/aa736791f950ea10fc879a2f77245f6cdf1befaa), repository marked CC0. Recording provenance, narration and speaker labels unconfirmed. No training, redistribution or accuracy evaluation. File 112-sura-al-iqlas.mp3 (SHA-256 dbcefa8b938f6d9026075011869fddb8bd86642151e9a2060c14ec4893011619) was 29.21 s. Full decode suggests mixed material. The filename is insufficient as a transcript.
- Converted file 112 with FFmpeg to mono 16 kHz PCM16. Selected 4.55–7.40 s by inspecting pauses and the preliminary decode. Compared the apparent basmala with 1:1. Observed zero symbol edits at two counts, reproduced with automatic variant selection. Post-selection makes this a functionality check only. No independent human review or model comparison.
- HisnLabs config fetched directly from GitHub. Whisper feature extraction returned 80 × 100 for one synthetic second. Model weights and Iqra_train still blocked by HTTP 403. No new fitting. Next audit human-reviewed, disjoint learner data and calibrate abstention before any educational feedback.

## R03 — local model and preview validation

- Hugging Face proxy still returned HTTP 403 on the older running environment. Used an independently hosted MHQ derivative of HisnLabs and the upstream configuration. Verified pinned hashes, 80-bin inputs and 43 output classes. No official weight parity claim.
- On the previously inspected basmala smoke clip, MHQ differed at two vowel positions and Zipformer returned a matching sequence. Neither observation establishes learner errors or model ranking.
- Generated all 6,236 default four-count Hafs references. All had nonempty symbols and every symbol mapped to a word index in range. This structural check does not certify recitation rules.
- Ten unit tests passed. Headless Chromium at 390 pixels verified both inference choices, simulated microphone capture, file selection and wrong-prompt abstention. No physical handset test or learner benchmark. No new training.
