set -euo pipefail
adb install build/outputs/apk/debug/offlinebench-debug.apk
adb install build/outputs/apk/androidTest/debug/offlinebench-debug-androidTest.apk
instrument() {
  adb shell am instrument -w -e part "${PART:-0}" -e parts "${PARTS:-1}" -e class "mt.bench.Benchmark#$1" mt.bench.test/androidx.test.runner.AndroidJUnitRunner | tee instrument.log
  grep -Fq 'OK (1 test)' instrument.log
}
usage_kib() { adb shell run-as mt.bench du -sk . | awk '{print $1}'; }
before=$(usage_kib)
instrument download
adb exec-out run-as mt.bench cat files/packs | tee packs.log
adb shell am force-stop mt.bench
echo $(( ($(usage_kib) - before) * 1024 )) > size
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
sleep 5
echo "App data delta bytes $(cat size)"
if [[ ${PART:-all} == frozen || ${PART:-all} == all ]]; then
  instrument measure
  adb exec-out run-as mt.bench cat files/results > results
fi
if [[ ${PART:-all} != frozen ]]; then
  trap 'adb exec-out run-as mt.bench cat files/pairs > pairs.log || true' EXIT
  instrument matrix
fi
