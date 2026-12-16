# Offline mobile translation decision · 16 December 2026

Select **CTranslate2 with the tested Argos packs** for the mobile feasibility build.
It won 1,326 of 1,980 shared directions, had no blank probes and led on the
separate frozen regression set. This prioritizes reliability and shared-language
quality over maximum catalog size. Keep ML Kit as the deadline fallback if native
pack execution cannot be demonstrated promptly. The deterministic engine stays frozen.

| CI evidence | Argos / CTranslate2 | ML Kit Android |
|---|---:|---:|
| Language codes (includes variants) | 50 | 59 |
| Directions with five nonempty outputs | 2,450 / 2,450 | 3,385 / 3,422 |
| Blank or missing outputs | 0 / 12,250 | 47 / 17,110 |
| Matched direction mean chrF2, including blanks | 44.93 | 43.29 |
| Frozen 4,024 rows chrF2 | 57.07 | 55.27 |
| Frozen FLORES subset chrF2 | 52.34 | 51.86 |
| Frozen median ms | 52.55 Linux | 108.96 emulator |
| Frozen memory KiB | 275,052 peak RSS | 209,935 sampled PSS |
| Full inventory | 8.99 GB compressed downloads | 2.59 GB app data increase |

[Argos](https://github.com/Grapsee-Official/lexicon/actions/runs/49744143349)
and [ML Kit](https://github.com/Grapsee-Official/lexicon/actions/runs/49748835392)
ran offline. ML Kit failed the completeness gate, with 46 blank outputs into
Hungarian and one into Galician. The [audit](https://github.com/Grapsee-Official/lexicon/actions/runs/49753005984)
includes blanks. Five aligned FLORES-200 sentences per direction support screening
only. Speed, memory and storage measurements use different environments or units
of observation and cannot establish a mobile winner. See the
[protocol](../experiments/offline-mt/README.md). Argos packs were tested directly,
without a separate Helsinki OPUS-MT conversion.

## Next gate

Time-box native Android and iOS feasibility to one day. Bundle the native runtime
and tokenizers, not the Python benchmark harness. In Settings show the required
directional packs, actual download bytes, installed storage and removal impact.
Prefer a direct route, otherwise require both English legs. Share installed legs,
verify approved hashes before activation and never translate over the network.
Test cold restart, deletion, low storage and airplane mode on physical phones.
Require license clearance for each redistributed pack and dependency, independent
bilingual review and recorded device latency and memory before release.
