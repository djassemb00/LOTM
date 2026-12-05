#!/usr/bin/env bash
# Requires the APKs installed by the foundation Gradle run; no reinstall/pm clear between phases.
set -euo pipefail
out=app/build/reports/android-foundation/process-persistence
mkdir -p "$out"
package=com.lotm.spaceodyssey
runner=$package.test/androidx.test.runner.AndroidJUnitRunner
token="$(date +%s)-$RANDOM"
report_failure() {
  status=$?
  if [ "$status" -ne 0 ]; then
    python3 - <<'PYREPORT'
import pathlib
text = "\n".join(p.name + "\n" + p.read_text(errors="replace") for p in pathlib.Path("app/build/reports/android-foundation/process-persistence").glob("*.txt"))[-9000:]
print("::error::Process protocol " + text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A"))
PYREPORT
  fi
}
trap report_failure EXIT
# AGP connected tests may uninstall their APKs on completion. Install once before seed.
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
for phase in seed disable verifyDisabled; do
  adb shell am force-stop "$package"
  remaining=$(adb shell pidof "$package" || true)
  if [ -n "${remaining//[$'\r\n ']/}" ]; then
    echo "::error::Target still running before phase $phase"
    exit 1
  fi
  adb shell am instrument -w -r \
    -e class com.lotm.spaceodyssey.AndroidProcessPersistenceTest \
    -e persistencePhase "$phase" -e protocolToken "$token" \
    "$runner" > "$out/$phase.txt" 2>&1
  cat "$out/$phase.txt"
  # am instrument can return zero even when a test fails; require positive evidence.
  grep -Fq 'OK (1 test)' "$out/$phase.txt"
  grep -Fq "PROCESS_PROTOCOL_OK phase=$phase " "$out/$phase.txt"
  if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|AssumptionFailure' "$out/$phase.txt"; then
    exit 1
  fi
done
printf 'Three ordered phases passed; force-stop and PID change checked; no data reset between phases.\n' > "$out/success.txt"
