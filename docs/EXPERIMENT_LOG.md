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
