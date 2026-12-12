# Dataset decision register

All four official card and Hub API requests were denied by the environment proxy (403). This is **not evidence of gated datasets**. No audio, schema or terms were retrieved. The project brief identifies the candidates. Names below motivate inspection order only.

| Official dataset | Training decision | Validation decision | Test decision | First question |
|---|---|---|---|---|
| [Iqra_train](https://huggingface.co/datasets/IqraEval/Iqra_train) | First candidate pending verification | Only a permitted speaker-disjoint development partition | No proposed test use | Are there verified training pairs with realized phones, or only prompts? |
| [Iqra_TTS](https://huggingface.co/datasets/IqraEval/Iqra_TTS) | Defer to augmentation ablation if synthesis and rights confirmed | Exclude from human validation | Exclude | What generated the speech and did synthesis reuse evaluation voices or prompts? |
| [Iqra_Extra_IS26](https://huggingface.co/datasets/IqraEval/Iqra_Extra_IS26) | Quarantine pending edition rules and overlap checks | Quarantine | Quarantine | Which split and track allow use, and does it duplicate other releases? |
| [QuranMB.v2](https://huggingface.co/datasets/IqraEval/QuranMB.v2) | Exclude | Exclude from tuning | Reserve pending official evaluation protocol | Is evaluation permitted, and are labels public or scored remotely? |

## Evidence ledger

U means unverified for that dataset, including every component of a grouped field. No zero counts or inferred licenses. Fill each cell with revision, source location and scope before use.

| Field | Iqra_train | Iqra_TTS | Iqra_Extra_IS26 | QuranMB.v2 |
|---|---|---|---|---|
| Download bytes / decoded bytes | U | U | U | U |
| Audio rows / unique clips / hours by split | U | U | U | U |
| Container / codec / channels / sample rates | U | U | U | U |
| Language / surah and ayah coverage / Hafs evidence | U | U | U | U |
| Speakers / sessions / real or synthetic origin | U | U | U | U |
| Prompt text / vocalization / verse IDs | U | U | U | U |
| Canonical phones / realized phones / timestamps | U | U | U | U |
| Error categories / localization / annotator agreement | U | U | U | U |
| Clipping / noise / missing audio / duplicates | U | U | U | U |
| License / commercial use / redistribution / model rights | U | U | U | U |
| Access conditions / consent / challenge rules | U | U | U | U |

Read the card, versioned license file, upstream recording terms and organizer agreement together. Public access does not grant commercial rights. Resolve conflicting or missing permissions with the owner before acquisition. Document research use, retention, derivatives, weight release and app distribution separately. Do not infer narration from Arabic script or an ayah identifier.

**Recommendation.** Inspect Iqra_train metadata first because it is the candidate explicitly named for training. If only canonical labels exist, restrict any approved pilot to expert-confirmed correct examples for phone recognition. If only text exists, stop and review a Hafs pronunciation lexicon with experts. Never manufacture learner-error labels. If speakers cannot be separated, do not claim speaker-independent validation.
