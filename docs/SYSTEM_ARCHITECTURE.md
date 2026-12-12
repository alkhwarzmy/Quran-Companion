# Proposed research system and roadmap

Scope is short prompted recitation in Hafs 'an Asim. The first question is whether a phone recognizer preserves differences a teacher hears. No Android UI or comprehensive Tajweed assessment.

## Data flow

1. Validate waveform and recording quality. Preserve the original. Downmix only after phase checks, resample with anti-aliasing to a provisional 16 kHz mono target and retain a time map. Flag silence and clipping rather than boosting noise. Preserve pauses and length. Segment on reviewed utterance boundaries and never split a phone across labels.
2. Store raw Arabic unchanged. Use a separate NFC view with mark-preservation tests and offsets. Version a reviewer-approved token inventory with explicit long vowels, gemination and pause variants. Tokenize by defined phone boundaries, not Unicode character. Reserve blank separately from padding. Reject unknown symbols for review.
3. Extract 80 log-mel bins with 25 ms windows and 10 ms hops. Fit normalization on training frames only. Feed packed lengths through two bidirectional GRU layers and project to phones plus blank. Bidirectionality needs the full short utterance. For future streaming compare causal convolutions or a unidirectional student.
4. Minimize CTC loss −log Σπ:B(π)=y ∏t p(πt|x). B collapses adjacent repeats then removes blanks. For example, [a,a,blank,a] yields [a,a]. Reject sequences with fewer frames than labels plus adjacent repeat pairs. This marginalizes unknown timings, without teaching whether a pronunciation is acceptable.
5. Decode freely by frame argmax and collapse. Align to permitted reference variants by dynamic programming. Each cell takes the least cost of deletion, insertion or diagonal match/substitution with unit edit costs. Initialize edges by prefix length. Retain ties as localization ambiguity. Forced CTC paths can provide tentative time spans after independent validation.
6. Report candidate edits at zero-based reference slots and insertion gaps 0 through N. Store reference text, expected and predicted token arrays, type, position, observed token, optional time span, confidence and review status. Use null confidence until calibrated. Deletions lack a directly observed phone. Compare competing paths and calibrate separately by edit type on adjudicated development data. Abstain on ambiguity, weak audio or low support. No definitive learner feedback in the pilot.

## Milestones and exit criteria

Report each stage before moving on. Obtain approval before acquisition beyond the agreed sample and before any training.

| Stage | Proposed modules and work | Exit evidence |
|---|---|---|
| 0. Research | Resolve primary sources, licenses and scorer semantics | Versioned evidence ledger and authorized sample plan |
| 1. Exploration | ai/data and private notebooks, pinned Python environment using PyTorch, torchaudio if compatible, NumPy, Pandas and Matplotlib | [Sample audit](DATASET_ACQUISITION_PLAN.md), listening review and exclusions |
| 2. Preprocessing | ai/preprocessing, ai/tokenization, tests, ai/configs | Deterministic manifests, disjoint groups, round-trip tokens, repeated-phone and time-map tests |
| 3. Baseline | ai/models and ai/training, approved tiny overfit sanity check then independent validation | Loss curves, PER breakdown, decoding examples, resume test and measured resources |
| 4. Transfer | Add Transformers and Datasets only if required. Freeze then selectively unfreeze XLS-R | Compare matched splits, seeds and compute with baseline. Retain simpler system if gain is unreliable |
| 5. Detection | ai/alignment and ai/inference, variant-aware edits and calibration | Unit tests for empty sequences, boundaries, ties, insertions, deletions, substitutions and abstention |
| 6. Evaluation | ai/evaluation, scikit-learn metrics checked against official scorer | Locked independent evaluation with subgroup counts, uncertainty and expert audit |
| 7. Deployment research | ai/deployment after quality review | ONNX parity on varying lengths, Runtime CPU benchmarks, quantization regression study, then Android feasibility decision |

Pin resolved dependencies and hashes on the target platform at stage 1. Keep checkpoints and plots private. No package installation is needed to read this research.

## Training and evaluation contract

Proposed starting values after approval are AdamW at 1e-3 for scratch, 1e-4 for a new transfer head and 1e-5 for unfrozen encoder layers. Warm up for 5% of updates then decay linearly. Clip gradient norm at 1. Stop after five validations without improved development PER. Log training and development CTC and PER, seed 42 for debugging and at least three seeds for comparison. See [checkpoint policy](../models/README.md).

PER = (S + D + I) / number of realized reference phones pooled over utterances. Report counts and a phone confusion matrix including empty symbols. For diagnosis compare predicted and expert events one-to-one by reference position and edit type. Report exact replacement identity separately. For localization accuracy use correctly localized events divided by gold events, matching each once by exact slot or gap regardless of type. Report ambiguous cases separately.

For binary detection define a positive as any deviation at a reviewed slot or gap. Count each eligible unit once, report slots and gaps separately. Precision = TP/(TP+FP), recall = TP/(TP+FN), F1 = 2TP/(2TP+FP+FN), FPR = FP/(FP+TN), FNR = FN/(FN+TP). Mark zero denominators undefined. Report coverage, conditional scores and missed positives including abstentions. Check calibration with reliability bins and Brier score. Stratify by speaker, microphone, noise and unseen verse. Bootstrap by speaker when enough independent speakers exist. Never tune on test.

For deployment compare FP32 and int8 file bytes, peak RSS, cold start, median and p95 warm latency, real-time factor and per-phone regressions with fixed device, threads and clip lengths. Test preprocessing parity, GRU operator support and offline execution before app integration.
