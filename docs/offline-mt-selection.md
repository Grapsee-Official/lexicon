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

## Mobile integration evidence · 16 December 2026

The Android and iOS Settings resource page, passage translator and paired reading
editor now use the pinned Argos inventory. Select a source and destination and
download the missing packs. Reverse directions may require separate files.
Installation verifies SHA-256 before extracting only tokenizer and model files
into staging, then renames the directory. Installed packs can be deleted from
the app. Inference reads local files only. Android now allows internet access
for manual downloads. The server sees the IP address and pack names.

| Evidence | What passed |
|---|---|
| [Archive audit](https://github.com/Grapsee-Official/lexicon/actions/runs/49755239394) | All 100 sizes, digests, language directions and supported tokenizer formats |
| [Native pack inference](https://github.com/Grapsee-Official/lexicon/actions/runs/49758726074) | One FLORES input per pack on Linux with the network disabled, no blank outputs or leaked SentencePiece boundaries |
| [Android ARM64](https://github.com/Grapsee-Official/lexicon/actions/runs/49758725864/job/153287993719) | Native library compiled |
| [Android app test](https://github.com/Grapsee-Official/lexicon/actions/runs/49761109003/job/153295957646) | Reused debug APKs from the preceding build after correcting the test-only installation flag. Checked routing across 50 codes, downloaded three packs, force-stopped, verified no active network, translated es→pt and es→en→fr, removed es→en and checked the unaffected pack |
| [iOS simulator](https://github.com/Grapsee-Official/lexicon/actions/runs/49758725864/job/153287994027) | Unsigned Release app compiled and a separate native executable translated es→pt on the simulator |

The combined build run above is red because the first Android installer lacked
the test-only flag. Its corrected Android retry used the same APKs. The iOS
probe used a pre-extracted archive and did not exercise the Swift download UI.
The Android instrumentation invokes the pack and translation APIs directly.
Neither job proves physical-device performance or UI usability.

Build the iOS translation archive alongside the dictionary library before Xcode
with `bash native/mt/build-ios.sh` (simulator default) or
`PLATFORM_NAME=iphoneos ARCHS=arm64 bash native/mt/build-ios.sh` for device builds.
The Android Gradle build invokes CMake automatically. Source pins are in
`native/mt/CMakeLists.txt`. The fastBPE header and MIT notice are from
[036711f](https://github.com/glample/fastBPE/tree/036711f8fdc3265d64e8e123a0761be12c5a8e74).
The 15 BPE packs use lightweight punctuation processing around fastBPE, not the
benchmark's full Moses pipeline. Long inputs are translated in bounded chunks.
The Python benchmark scores do not certify these native differences.

Release remains blocked on bilingual review, dependency and model clearance,
and physical Android and iOS evidence. Check downloads, interrupted transfers,
storage pressure, cold and warm latency, peak memory and cancellation on both.
