# Evidence review for Hafs pronunciation assessment

**Preliminary reading map.** The cloud proxy returned HTTP 403 for the paper index and arXiv. The bibliographic links and technical summaries below are prior knowledge pending primary-source verification. No paper was retrieved in this session. Do not cite this file as a verified results table. No numerical result is transcribed without checking the original table, supervision budget, split, decoding setup and metric.

## Quranic evidence comes first

Start with the [ISCA archive](https://www.isca-archive.org/) and [ACL Anthology](https://aclanthology.org/). Search for Iqra'Eval, IqraEval, Quranic pronunciation assessment and mispronunciation detection and diagnosis. Locate the organizer overview, official scorer and linked system papers for each edition separately. The IS26 suffix alone cannot establish a task or split.

For each system extract DOI, edition and track, allowed external data, train/dev/blind speaker overlap policy, phone alphabet, canonical versus realized labels, audio encoder, reference conditioning, augmentation, loss, alignment, threshold selection, scoring unit, official score with table number, and ablation against the organizer baseline. Check whether insertions count and whether a correct flag with the wrong diagnosis earns credit. Record macro versus pooled scores. Reproduce the scorer on hand-checked examples before comparing results.

**Open evidence gap.** No verified organizer protocol, participating system, ranking, Quran-specific performance figure or dataset-to-track mapping yet. Do not infer them from repository names. A system trained on expert recitation may learn recording style as a proxy for correctness. Require learner speech, correct controls and qualified judgments before drawing a pedagogical conclusion.

## Transfer candidates and alignment

| Primary source and objective | Data and method | Evaluation and qualitative result to verify | Transfer limit and project use |
|---|---|---|---|
| [Graves et al., CTC (2006)](https://doi.org/10.1145/1143844.1143891) — learn unsegmented labels | TIMIT phone recognition, bidirectional recurrent network, sum probabilities over monotonic paths | Phone edit error, demonstrated sequence training without frame labels | Useful for a small recognizer. Peaky frames do not give reliable phone boundaries. |
| [Baevski et al., wav2vec 2.0](https://arxiv.org/abs/2006.11477) — reduce labeled data needs | LibriSpeech/Libri-Light, waveform convolutions and Transformer, masked contrastive prediction against quantized targets, supervised CTC | LibriSpeech WER, improvements in low-label recognition | English ASR evidence. Compare a frozen base encoder before unfreezing. |
| [Babu et al., XLS-R](https://arxiv.org/abs/2111.09296) — cross-lingual transfer | Multilingual speech including Common Voice and VoxLingua107, scaled wav2vec 2.0 pretraining followed by downstream adaptation | Common Voice PER and translation BLEU among benchmarks, improved multilingual transfer | Phone recognition is relevant, Arabic exposure cannot guarantee Hafs contrasts. Candidate teacher. |
| [Hsu et al., HuBERT](https://arxiv.org/abs/2106.07447) — learn representations from hidden units | LibriSpeech and Libri-Light, iterative clustering, masked cluster prediction with Transformer, ASR fine-tuning | LibriSpeech WER, competitive recognition with limited labels | Clusters need not correspond to expert phones. Secondary control with matched labels. |
| [Seamless communication](https://arxiv.org/abs/2312.05187) and [Wav2Vec2-BERT checkpoint](https://huggingface.co/facebook/w2v-bert-2.0) — multilingual representation transfer | Multilingual unlabeled speech, feature frontend and Conformer-style contextual encoder, masked and contrastive objectives | Check encoder-specific ASR results separately from full translation system BLEU. Standalone Hafs result unknown. | Requires its own feature extractor and memory profiling. Defer until a smaller baseline is measured. |
| [Witt & Young, phone-level pronunciation scoring](https://doi.org/10.1016/S0167-6393(99)00044-8) — locate poor pronunciation | Non-native speech, HMM phone likelihoods and duration-normalized comparison to competing phones | Verify corpus, thresholds and detection trade-off in original. No verified score here. | Compare a GOP-style score with edits. Forced paths can mask omissions. |
| [Gong et al., GOPT](https://arxiv.org/abs/2205.03432) — predict several pronunciation scores | SpeechOcean762 English learner speech, Transformer over phone-level GOP features and phone identities, supervised regression | Correlation with human scores at multiple levels, reported gains in scoring | Correlation does not measure localized substitution detection. Useful reference-conditioned comparator if ratings exist. |
| [DistilHuBERT](https://arxiv.org/abs/2110.01900) — shrink speech encoders | LibriSpeech, shallow student predicts several hidden layers of a HuBERT teacher | SUPERB task metrics and efficiency, reported compression with some task-dependent losses | Distill only after verifying rare contrasts survive. Benchmark on a real phone. |

## Interpretation

A free phone decode can expose unexpected phones. Viterbi forced alignment instead seeks a best path constrained by the prompt. It can assign a frame to a missing phone. Compare both with an unconstrained alternative and evaluate against human boundaries. A language model that repairs an unusual sequence can hide exactly the difference we want to observe. Start without one.

Before selecting weights, record the exact checkpoint revision, frontend, pretraining corpus overlap, license and redistribution terms independently of the paper. Follow up the [XLS-R model card](https://huggingface.co/facebook/wav2vec2-xls-r-300m) first.
