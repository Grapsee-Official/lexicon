set -euo pipefail
adb install -t native/mt/test-apks/app.apk
adb install -t native/mt/test-apks/test.apk
trap 'adb logcat -d -b crash | tail -90' ERR
run_case() {
  timeout 300 adb shell am instrument -w -e class "com.lexicon.OfflinePackTest#$1" com.lexicon.debug.test/androidx.test.runner.AndroidJUnitRunner | tee /tmp/mt-test.log
  grep -Fq 'OK (1 test)' /tmp/mt-test.log
}
run_case download
adb shell am force-stop com.lexicon.debug
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
sleep 4
run_case offline
