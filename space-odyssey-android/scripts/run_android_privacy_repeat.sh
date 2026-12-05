#!/usr/bin/env bash
# Two additional mandatory runs, NOT retry-until-green. Same APKs/emulator boot.
set -euo pipefail
out=app/build/reports/android-foundation/privacy-repeat
mkdir -p "$out"
report_failure() {
  status=$?
  if [ "$status" -ne 0 ]; then
    python3 - <<'PY'
import pathlib
text = '\n'.join(p.name + '\n' + p.read_text(errors='replace') for p in pathlib.Path('app/build/reports/android-foundation/privacy-repeat').glob('round-*.txt'))[-9000:]
print('::error::Mandatory privacy repeat failed ' + text.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A'))
PY
  fi
}
trap report_failure EXIT
# AGP may uninstall connected-test APKs; install once, not between rounds.
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
for round in 1 2; do
  adb shell am force-stop com.lotm.spaceodyssey
  remaining=$(adb shell pidof com.lotm.spaceodyssey || true)
  test -z "${remaining//[$'\r\n ']/}"
  adb shell am instrument -w -r \
    -e class com.lotm.spaceodyssey.AndroidPrivacyMenuTest \
    com.lotm.spaceodyssey.test/androidx.test.runner.AndroidJUnitRunner > "$out/round-$round.txt" 2>&1
  cat "$out/round-$round.txt"
  # Android shell status is insufficient; require actual two-method completion.
  grep -Fq 'OK (2 tests)' "$out/round-$round.txt"
  if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed|AssumptionFailure' "$out/round-$round.txt"; then
    exit 1
  fi
done
printf 'Two additional mandatory bilingual journey rounds passed; no failure retries. Same APKs and emulator boot.\n' > "$out/success.txt"
