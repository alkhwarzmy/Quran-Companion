# Research questions and failure criteria

The target is an audible deviation from one of the permitted Hafs 'an Asim readings for a specified context. A transcription error and a learner error are different events. This is a project evidence gap, not a claim that no prior work exists.

1. **Can we recognize what was actually spoken?** Measure phone edit rate against expert realized transcripts on new speakers. Canonical-only labels can measure agreement with a prompt on verified correct speech. They cannot answer this question for mistakes.
2. **Can we distinguish deviation from variation?** Have two qualified reviewers independently mark acceptable variants, stopping versus continuation, realized phones, positions and uncertain regions. Retain both judgments, measure agreement on fixed slots and adjudicate disagreements. Exclude unresolved slots from binary scores and report their fraction.
3. **Does conditioning help?** Compare free decoding, forced scores and reference-conditioned detection on identical held-out learners. Measure the fraction of known deviations silently corrected by conditioning. Include correct recitations from the same microphones and learners.
4. **Does confidence protect the learner?** Choose thresholds on development speakers only. Plot false alerts against coverage including abstentions. Investigate rare consonants, vowel length, clipped boundaries, background speech and pauses separately. A low pooled PER can hide systematic false accusations.
5. **Does compression preserve useful contrasts?** Compare teacher and student on paired recordings, including per-phone recall, false alarms, latency and peak resident memory. Reject a faster model if it violates a pre-agreed safety margin.

Before a blind evaluation, preregister the false-alert budget, minimum coverage and subgroup support with teachers. No Tajweed grading, religious ruling or learner-facing correction is authorized by these experiments.
