# Misbar Quran and Quran Companion

Study date 2026-12-13. Misbar Android 1.0.8 (non-Play distribution) compared with Quran Companion commit 4057239. The user-supplied [website](https://misbarquran.com/) matches the [distribution README](https://github.com/IntelGet/misbar-quran-android). The website and store were inaccessible from this network. Findings apply to the reviewed build. No live app, microphone or network behavior was tested.

## Product evidence

- [1.0.4](https://github.com/IntelGet/misbar-quran-android/releases/tag/v1.0.4) identifies the Google Play package com.intelget.hifz and provides an alternative Android build.
- [1.0.6](https://github.com/IntelGet/misbar-quran-android/releases/tag/v1.0.6) announces spaced review across memorized material and a display fix after long recitation.
- [1.0.8](https://github.com/IntelGet/misbar-quran-android/releases/tag/v1.0.8) adds verse skipping during recitation and reports a fix for live tracking freezes. These release notes document workflows. They do not measure reliability.

## Reproducible static observations

The 1.0.8 release asset misbar-quran.apk measured 277,661,384 bytes. SHA-256 matched the GitHub release digest 22a23d304b2ab0d170f80b9761d30b9ab5b36eb20189716912f1b8423348af86. Inspect the ZIP directory without installing it. Under assets/flutter_assets/assets inspect models and data. No third-party weights, texts or code are included here.

| Bundled evidence | Interpretation and limits |
|---|---|
| Flutter, ONNX Runtime and sherpa-onnx libraries across three ABIs | Local inference infrastructure is plausible. Airplane mode, privacy policy, telemetry and feature availability remain untested. |
| zipformer_p_arabic_v3.1.int8.onnx and judge.int8.onnx, each 72,705,392 bytes with distinct hashes, plus hisn_tajweed_v2.int8.onnx at 23,173,931 bytes | Three artifacts named as quantized models. File names do not prove architecture, independent training, active execution, role assignment or accuracy. The combined uncompressed model footprint is 168,584,715 bytes. |
| phonemes.json has 6,236 ayat entries. Metadata specifies Hafs, murattal, madd 4/4 and stopping at verse ends. warsh_phonemes.json has 6,214 entries. | Narration-specific references are present. Different enumeration conventions preclude interpreting the count difference as missing text. Actual handling of connected recitation needs testing. |
| Both references list eight rule entries covering lengthening and qalqalah. hisn_vocab.json contains 43 symbols including blank and short vowels. | Evidence for fine-grained reference representation. Neither CTC training nor detection of every listed rule follows from these assets. |

## Engineering decision

[Our encoder](../ai/encoder.py) freezes XLS-R 300M. [Our pilot](../ai/train.py) fits a linear CTC head to reviewed realized phones and computes aggregate edit distance. It has no learner-facing error localizer. Two fixture tests passed again, covering split safeguards and resume equivalence. The [log](EXPERIMENT_LOG.md) contains no real recitation scores. Our 1.26 GB research checkpoint and the multi-ABI Android package measure different things. Compare exported models on the same phone before making efficiency claims.

Keep XLS-R as a research baseline. Build an independently licensed, expert-reviewed Hafs reference with explicit stopping and continuation options. Separate verse tracking from phone diagnosis so that skipped verses and repeats trigger resynchronization rather than cascades of error labels. Add an uncertain state with replay and retry. Postpone extra narrations and scheduling until the core detector is validated. Do not reuse APK resources or infer licensing from internal labels.

## Head-to-head protocol for a future working build

1. Obtain informed consent and check recording retention before any app exposure. Use an independent set of learners, with two qualified reviewers blinded to app outputs. Record accepted variants, realized phones, error slots and disagreements.
2. Pair correct and incorrect realizations of the same prompt. Include short vowels, consonant substitutions, omissions, insertions, legitimate stops and joins. Separately test verse skips, repetition, silence and background noise. Randomize presentation order and keep handset, volume, distance and room fixed.
3. Compare only shared observable outputs. For tracking record time to recover and false alerts after a skip. For diagnosis report exact slot and type precision, recall, F1, false alarms per 100 correct slots, abstention and coverage. Report unsupported outputs as unavailable. PER requires exposed phone sequences. Bootstrap by speaker.
4. Test fresh launch and repeat sessions in airplane mode, with and without previously cached resources. Measure median and p95 response time, peak memory and installed size per device. Offline success alone cannot establish recording privacy.

No comparative accuracy, superiority, price or privacy claim is justified yet.
