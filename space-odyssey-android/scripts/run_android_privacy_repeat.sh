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
parts = []
for p in sorted(pathlib.Path('app/build/reports/android-foundation/privacy-repeat').glob('round-*.txt')):
    lines = p.read_text(errors='replace').splitlines()
    headers = [i for i, line in enumerate(lines) if line.startswith('INSTRUMENTATION_STATUS: stack=')]
    critical = '\n'.join(line for line in lines if any(token in line for token in ('failed at', 'Timed out', 'No visible', 'AssertionError:', 'ORIENTATION:', 'BACK:', 'FAILURES!!!', 'Tests run:', 'INSTRUMENTATION_FAILED')))
    first = '\n'.join(lines[headers[0]:headers[0] + 14]) if headers else '\n'.join(lines[:14])
    parts.append(p.name + '\n' + critical[:3000] + '\nFIRST FAILURE:\n' + first[:2500])
text = '\n'.join(parts)[:10000]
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
