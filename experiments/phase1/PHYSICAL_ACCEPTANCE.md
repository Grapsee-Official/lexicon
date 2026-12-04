# Phase 1 physical-device acceptance (NOT EXECUTED)

Scope: isolated phase1/controlled-validation only. No merge, store release or Phase 2. Use a dedicated test device and non-sensitive sample text. Record commit, catalogue SHA-256, device, OS/API, app versions, ABI, RAM, free storage, thermal/battery state, test operator and UTC date. Redact personal text and identifiers from evidence.

## Android hardware
- Confirm actual Moto G model, installed OS, RAM and supported ABI. Current minSdk=24 and arm64-v8a/x86_64 builds do not support a 32-bit-only handset. Mark incompatible hardware BLOCKED rather than pretending a different device satisfies this gate.
- Download and extract real catalogue integration artifact from https://github.com/Grapsee-Official/lexicon/actions/runs/47200186302/artifacts/15773280545 . Use the directory containing catalog.json and lexicon.sqlite (SHA256 386596ae9f876569bde0fd00b4cbb86ffcb4822d4e69d30152352e80596f94fe). Preserve original archive and license/source records. Stage only instrumentation resources, never the production data bundle.
- At the checkout root:
```sh
python3 experiments/phase1/prepare_mobile_catalog.py --catalog /path/to/catalog --out native/android/app/src/androidTest/assets/phase1_catalog
adb devices -l
adb shell getprop ro.product.model
adb shell getprop ro.build.version.sdk
adb shell getprop ro.product.cpu.abilist
adb shell cat /proc/meminfo
adb shell df -h /data
adb shell dumpsys battery
cd native/android
./gradlew assembleDebug assembleDebugAndroidTest
```
- With only the selected physical device connected, run each class separately using Gradle connectedDebugAndroidTest and -Pandroid.testInstrumentationRunnerArguments.class=com.lexicon.Phase1CatalogTest (then Phase1TextIntentTest and NestedNavigationTest). Save XML, Gradle log and adb logcat for each before the next overwrites test results. Confirm all real catalogue assertions, six intent cases and three navigation cases pass. Use no release action.
- Exercise real third-party hosts: Messages, Chrome, Gmail, a document editor, a reader/PDF app, WhatsApp (if installed). Record version and whether it actually exposes PROCESS_TEXT, share or selection. Test editable/read-only selection; exact input; leading/trailing spaces, tabs/newlines; Arabic/Bengali/Thai/Han and supplementary characters; mixed-direction text; cancellation; empty/long selections; changed or stale caller; explicit copy/share; returning without replacement. Confirm unsupported hosts are clearly distinguished from failed supported hosts. Do not assume all host apps offer replacement. Test airplane mode separately; OS translation-provider availability is not the offline C++ engine.
- On the actual 2 GB reference device, capture at least 30 process-cold launches (force-stop between runs, note filesystem caches not flushed), warm launches, native catalogue load and lookup timing, repeated searches, and memory snapshots during use. Use adb shell am start -W, dumpsys meminfo com.lexicon.debug, dumpsys gfxinfo com.lexicon.debug, dumpsys cpuinfo, thermal and battery logs; record sample counts and p50/p95/p99. Measure displayed UI readiness separately from activity launch. Separate Java/native heap, PSS and RSS. For production C++ FTS/fuzzy benchmarking on the handset, use a native instrumented build; do not treat a desktop query benchmark as a device measurement. Evaluate the existing reference-device memory, cold-start, lookup and frame-time acceptance limits, including the requested one-million-lookup target, with measured samples; no inferred pass. Record actual source/database size; do not extrapolate five-language sample performance to all 36 engines.

## iPhone hardware
- Use a compatible iPhone with iOS 16+ and locally configured signing. No credentials in repo or logs. Generate experimental project from experiments/phase1/ios/project.yml using XcodeGen. Build device architecture separately from simulator:
```sh
SDK="$(xcrun --sdk iphoneos --show-sdk-path)"
mkdir -p native/cpp/build-ios-device native/ios/Lexicon/Engine/lib
for src in native/cpp/src/*.cpp; do
  def=""
  if [ "$(basename "$src")" = hash_table.cpp ]; then def="-DLEXICON_UNICODE_EXTERNAL"; fi
  xcrun --sdk iphoneos clang++ -target arm64-apple-ios16.0 -isysroot "$SDK" -std=c++17 -O2 -fPIC $def -I native/cpp/include -c "$src" -o "native/cpp/build-ios-device/$(basename "${src%.cpp}").o"
done
xcrun --sdk iphoneos clang -target arm64-apple-ios16.0 -isysroot "$SDK" -std=c99 -O2 -fPIC -DUTF8PROC_STATIC -c native/cpp/third_party/utf8proc/utf8proc.c -o native/cpp/build-ios-device/utf8proc.o
xcrun --sdk iphoneos libtool -static -o native/ios/Lexicon/Engine/lib/liblexicon-engine.a native/cpp/build-ios-device/*.o
python3 experiments/phase1/prepare_mobile_catalog.py --catalog /path/to/catalog --out experiments/phase1/ios/phase1_catalog
cd experiments/phase1/ios
xcodegen generate
```
- In local Xcode, select unique bundle IDs and developer team for host/extensions/tests, enable signing for the device configuration (project defaults are unsigned simulator validation), install on attached iPhone and run XCTest. Do not commit local signing edits. Verify actual catalogue load, ID/exact/NFD/prefix results, definitions and memory/time logs.
- Invoke Action/Share extension from controlled host, then Notes, Safari, Messages, Mail and supported readers, using explicit host-provided text only. Record extension discovery, payload, response handling, cancellation and host behavior. Host controls whether it offers actions or consumes returned data; no universal selection menu claim.
- Enable custom keyboard in Settings without Full Access; test explicit context supplied by host, insertion/deletion, next keyboard and dismissal, and ensure secure fields, phone pads and apps prohibiting third-party keyboards are treated as platform limitations. No arbitrary background or screen reading. Test offline, termination, relaunch, extension memory and responsiveness. Save XCTest xcresult and anonymized device logs.
- Simulator compile or C ABI test success is not proof of signed installation, extension invocation or production host interoperability.

## Independent translation and data review
Two independent bilingual reviewers per language pair should assess anonymized v4 outputs (including abstentions) without seeing expected model labels. Sample fixed seed from independently authored held-out input; report adequacy, fluency, preserved tense/person/polarity, omission/addition, abstention rate and reviewer disagreement separately. Do not substitute exact-reference matching for human grading. Review actual Arabic, Bengali, English, Mandarin and Thai sample entries and translations for source accuracy, script integrity, inflection/romanization classification, sense quality and missing metadata. Outgoing translation coverage in the four non-English samples remains absent. Preserve source/license provenance and approve redistribution before packaging.

## Record template
| Commit/catalogue hash | Device/OS/host | Case | Expected | Observed | Evidence path | PASS/FAIL/BLOCKED |
|---|---|---|---|---|---|---|
| | | | | | | NOT RUN |

No physical-device or independent human-review results have been recorded in this document.

## Latest fixture and review evidence
The rebuilt catalogue above preserves every entry, source and translation from the frozen sample; only legacy accent keys changed. Retrieve artifacts before the seven-day retention expires. For real-device run logs, include the exact installed code commit and catalogue hash, not just branch name. Independent offline Iberian candidate blinded reviewer packets are in https://github.com/Grapsee-Official/lexicon/actions/runs/47197027746/artifacts/15770647305 ; follow IBERIAN_REVIEW.md. Do not conflate candidate outputs with Lexora production translation. The five-language corpus review sample is in https://github.com/Grapsee-Official/lexicon/actions/runs/47195245786/artifacts/15769751633 . No scores have been supplied.

## Physical preflight and review preparation
Run `bash experiments/phase1/physical_android_preflight.sh SERIAL evidence/preflight` for a read-only device eligibility record. It rejects emulator, unsupported API and non-ARM64 test configurations; a kernel memory report alone is not proof of the exact Moto G 2 GB reference model. Save the actual manufacturer/model, storage, ABI, OS and host application versions. iPhone signing and physical installation still require local Xcode and an attached device. See REVIEW_PROTOCOL.md for four-direction blinded reviewer preparation and strict rating ingestion; do not include scores until real reviewers supply them.


## Explicit measurement gates and evidence checklist (all PENDING)
- Confirm the actual reference Moto G 2 GB hardware and supported Android ABI before execution; a 32-bit-only reference device requires a separately authorized compatible build, not substitution with an emulator.
- Freeze and record installed source SHA, exact catalogue SHA, APK SHA-256, OS/ABI, RAM, storage, thermal state and battery state. Keep data isolated in the experimental debug/test host.
- Collect process-cold launch and first-connection lookup distributions separately from repeated warm lookups. Mark filesystem-cold as NOT MEASURED unless a reproducible storage-cache reset procedure exists. Never infer cold storage from force-stop.
- On the physical reference device: warm exact p95 <= 10 ms, p99 <= 20 ms; fuzzy p95 <= 50 ms; peak combined process memory <= 200 MB; no main-thread operation > 100 ms; no sustained memory growth. Record p50/p95/p99/max, sample counts and raw durations for each workload. Record JVM/native allocations and process PSS/RSS separately (do not add overlapping heap and resident counters). Run the requested one-million-lookup workload in bounded batches, record peak/steady-state memory and resource trends, and separately observe app UI frames. A host C++ or simulator number is not a device pass.
- For actual selected-text tests: in each supported host record host/app version, selection type, menu availability, exact selected Unicode text, handoff, read-only/writable status, result/cancellation, returned text and unchanged unsupported host behavior. Include installed supported variants of Messages, Gmail, Chrome, WhatsApp, native editors, Kindle/ebook/PDF readers and social apps. For iPhone include Messages, Mail, Safari, Books, Notes and any supported document/reader host. Use non-sensitive fixture strings; no overlay, private API or forced host integration.
- Record Action/Share extension startup, memory and text payload/result; keyboard enablement without Full Access, insertion, deletion, language switching, context limits and secure/phone-field behavior. Capture signed device test logs, manual evidence and failures separately. No universal host support claim.
- Preserve failures and uncensored tail samples, document any excluded invalid measurement before calculating metrics. The 253.35ms simulator spike has no per-event CPU attribution; paired simulator evidence cannot substitute for physical profiling.
