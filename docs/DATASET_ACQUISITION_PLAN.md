# Acquisition protocol

## Gate 0 — metadata only

Read the four cards, licenses, file listings, split definitions and official task rules. Pin revision hashes. Record published totals separately from measured sample statistics. Verify approved purpose, consent, Hafs context, speaker IDs, schema and availability of individually addressable audio. Do not open blind examples. Stop on ambiguous rights or split identity.

## Gate 1 — proposed smallest balanced inspection

Request separate permission for **up to 12 Iqra_train training clips, 120 seconds and 10 MiB transferred in total**, stopping at the first limit. No weights, training, bulk shards or evaluation rows. Twelve is a design choice for coverage, not a statistical minimum.

- Aim for three speakers × two duration bands (2–5 s and over 5–10 s) × two distinct prompts per cell. This gives one within-cell comparison. Prefer shared prompts across speakers where possible and include both stopping and continuation if documented. Record missing strata. Do not infer demographics from voice.
- Sort eligible metadata records by SHA-256 of revision, stable row ID and seed 42 within each cell. Select in round-robin order. Avoid duplicate audio. Use known sizes and durations before fetching. Enforce a cumulative byte counter including retries and redirects. If only bulk archives, unknown duration or unsupported range access are available, stop and ask for an authorized small extract.
- Store privately outside Git. Record hashes, source IDs, subset rationale and exclusions. Treat inspected records as development material permanently. Never upload recordings or identifying metadata.

## Audit before any training proposal

1. Decode incrementally. Compare header and decoded rates, channels, frame count and duration. Report invalid paths, nonfinite samples, silence, clipping, peak and RMS. Inspect local waveform and log-mel plots. Count speaker, phone, duration and error-label frequencies with missing values explicit.
2. Preserve original Unicode and diacritics. Compare verse boundaries and transcripts by listening locally with a qualified reviewer. Check phone inventory, multi-character symbols, pause context, actual versus expected labels and timestamp order. Count disagreements. A matching row ID alone is insufficient.
3. Quarantine mismatches. Require documented rights, valid audio, aligned annotation semantics and reviewer sign-off for all retained pairs. Publish only aggregate findings. Report failures and selection bias before proceeding.
4. For a later approved expansion, size by minority-phone support and number of independent learners. Group by speaker and source recording before segmentation. Remove exact and near duplicates across splits and audit shared verses. Preserve official partitions and keep test data sealed. Request a new explicit budget for acquisition and a separate training decision.
