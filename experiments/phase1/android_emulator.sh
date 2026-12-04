#!/usr/bin/env bash
# Independent controlled integration and existing regression reports.
set -u
cd "$(git rev-parse --show-toplevel)"
root="$PWD"
evidence="$root/phase1-evidence/android"
mkdir -p "$evidence"
{ adb devices -l; adb shell getprop ro.product.model; adb shell getprop ro.build.version.release;
  adb shell getprop ro.product.cpu.abi; adb shell cat /proc/meminfo; adb shell df -h /data;
  uname -a; lscpu; free -m; } > "$evidence/environment.txt" 2>&1
cd "$root/native/android"
set +e
set -o pipefail
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.lexicon.Phase1TextIntentTest --no-daemon --stacktrace 2>&1 | tee "$evidence/phase1-intent-tests.log"
intent_rc=$?
cp -r app/build/outputs/androidTest-results "$evidence/intent-xml" 2>/dev/null || true
adb logcat -d -t 3000 > "$evidence/intent-logcat.txt" 2>&1
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.lexicon.Phase1CatalogTest --no-daemon --stacktrace 2>&1 | tee "$evidence/catalog-tests.log"
catalog_rc=$?
cp -r app/build/outputs/androidTest-results "$evidence/catalog-xml" 2>/dev/null || true
adb logcat -d -t 3000 > "$evidence/catalog-logcat.txt" 2>&1
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.lexicon.NestedNavigationTest --no-daemon --stacktrace 2>&1 | tee "$evidence/existing-navigation-tests.log"
navigation_rc=$?
cp -r app/build/outputs/androidTest-results "$evidence/navigation-xml" 2>/dev/null || true
adb logcat -d -t 3000 > "$evidence/navigation-logcat.txt" 2>&1
# adb am start -W is activity launch on a controlled emulator, NOT actual device or UI-ready time.
# Cold process starts do not flush filesystem caches.
pkg=com.lexicon.debug
activity="$pkg/com.lexicon.MainActivity"
adb install -r app/build/outputs/apk/debug/app-debug.apk > "$evidence/benchmark-install.txt" 2>&1
for i in $(seq 1 10); do
    adb shell am force-stop "$pkg"
    adb shell am start -W -n "$activity" -a android.intent.action.PROCESS_TEXT -t text/plain \
        --es android.intent.extra.PROCESS_TEXT Solitude --ez android.intent.extra.PROCESS_TEXT_READONLY true \
        >> "$evidence/cold-process-launch.txt" 2>&1
    sleep 1
done
adb shell dumpsys meminfo "$pkg" > "$evidence/meminfo.txt" 2>&1
adb shell dumpsys cpuinfo > "$evidence/cpuinfo.txt" 2>&1
adb shell am force-stop "$pkg"
python3 - "$evidence" "$intent_rc" "$navigation_rc" <<'PY'
import json, math, pathlib, re, sys
root=pathlib.Path(sys.argv[1]); data=(root/"cold-process-launch.txt").read_text()
v=sorted(map(int,re.findall(r"TotalTime:\s*(\d+)",data)))
summary={"intent_test_exit":int(sys.argv[2]),"existing_navigation_test_exit":int(sys.argv[3]),
         "cold_process_activity_total_time_ms":v,"sample_count":len(v),
         "p50_ms":v[math.ceil(len(v)*.5)-1] if v else None,
         "p95_ms":v[math.ceil(len(v)*.95)-1] if v else None,
         "p99_ms":v[math.ceil(len(v)*.99)-1] if v else None,
         "notice":"Emulator process-cold am start -W; filesystem caches not flushed; no real Moto G or host interoperability claim."}
(root/"summary.json").write_text(json.dumps(summary,indent=2)+"\n")
print(json.dumps(summary))
PY
if [ "$intent_rc" -ne 0 ] || [ "$navigation_rc" -ne 0 ] || [ "$catalog_rc" -ne 0 ]; then exit 1; fi
