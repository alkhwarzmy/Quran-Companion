# Candidate architectures

Selection is provisional until the dataset ledger is resolved. A is an encoder strategy, B is a complete detection pipeline and C changes where the reference enters the model. A can supply B or C.

| Approach | Supervision and mechanism | Advantage | Risk and experiment |
|---|---|---|---|
| A. Pretrained phone recognizer | Frozen XLS-R 300M with linear phone CTC head, then limited upper-layer fine-tuning on realized transcripts | Tests whether multilingual pretraining helps with few labels | High memory cost, domain mismatch and recognition alone cannot assign a deviation. Compare PER to a small encoder using identical splits and decoding. |
| B. Free CTC decode and edit alignment | Log-mel, small temporal encoder, CTC, greedy phones, minimum edits against accepted reference paths | Separates acoustic and alignment failures, simple CPU baseline, needs no frame labels | Ambiguous alignments and recognition errors become false alerts. Audit against realized phones and human error positions separately. |
| C. Reference-conditioned assessment | Encode expected phones, attend monotonically to audio, predict per-slot correctness, substitution identity, deletion and gap insertion with masked losses | Can learn which acoustic variation matters and use local context | Requires expert slot and gap labels. May copy the prompt. Compare with B on identical learners, include wrong-prompt controls and evaluate missed errors. |

**First model proposal after approval** — B for interpretability and cost. Start with correct-only recognition if that is all the evidence supports. Replace its encoder with A only after an error audit. Compare C when there are enough positive and negative examples per class. Without trustworthy phone targets, defer all three.

## Compute planning, not measured performance

- Observed sandbox quota was four CPU equivalents and 32 GiB RAM. No nvidia-smi executable found. Plan for CPU and 16 GB RAM. Decode one item at a time, one loader worker, cap clip duration, bucket similar lengths. A 120 s mono 16 kHz float32 buffer costs 7.68 MB excluding decoder overhead.
- A 2-layer bidirectional GRU with 80 inputs and 128 hidden units per direction has about 458k recurrent parameters. Add 257 times the output vocabulary size including blank. FP32 weights need roughly 2 MB for 50 outputs (illustrative). Start on CPU with batches of 2–4 short clips. Budget 8–16 GB host memory for the complete process and tools.
- A nominal 300M encoder requires about 1.2 GB FP32 weights or 4.8 GB including FP32 gradients and two Adam moments before activations. Try a frozen encoder first. For partial tuning plan a 12–16 GB GPU, one short clip per step, gradient accumulation and checkpointing if needed. Profile before renting compute. Use Colab only for data explicitly cleared for that environment.
- Estimate wall time from a future approved 20-step warm-up and 100 timed steps including loading. Multiply mean step time by batches per epoch and epochs, then add measured validation and checkpoint times. At 1,000 clips, batch four and ten epochs the illustrative workload is 2,500 forward/backward batches. Actual hours and convergence are unknown.
