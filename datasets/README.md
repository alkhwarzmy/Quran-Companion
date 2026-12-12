# Private data handling

See the [acquisition gates](../docs/DATASET_ACQUISITION_PLAN.md) and [evidence ledger](../docs/DATASET_ANALYSIS.md). No dataset is bundled. Keep private manifests and audio outside the checkout in access-controlled storage. Use pseudonymous speaker and session IDs. Keep the re-identification key separate.

Proposed local manifest fields are source revision, split, row ID, checksum, recording group, speaker group, condition, duration, sample rate, verse span, narration evidence, pause context, raw text, expected phones, realized phones, error spans, reviewer status and rights record. These are internal requirements, not claims about Hub columns. Preserve unknowns as null. An empty error list means reviewed correct only when explicitly documented.
