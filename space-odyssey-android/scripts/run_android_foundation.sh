#!/usr/bin/env bash
# Run from the Android project root. Preserve the actual Gradle status.
set -uo pipefail
mkdir -p app/build/reports/android-foundation
# Explicit emulator precondition: the OS first-use immersive tutorial is not this
# privacy journey. It otherwise owns input focus above the app after recreation.
if ! adb shell settings put secure immersive_mode_confirmations confirmed; then
  echo "::error::Cannot establish immersive tutorial precondition"
  exit 1
fi
confirmation=$(adb shell settings get secure immersive_mode_confirmations | tr -d '\r')
if [ "$confirmation" != confirmed ]; then
  echo "::error::Immersive tutorial precondition was not applied"
  exit 1
fi
printf 'immersive_mode_confirmations=%s\n' "$confirmation" > app/build/reports/android-foundation/emulator-preconditions.txt
log=app/build/reports/android-foundation/gradle.log
gradle :app:connectedDebugAndroidTest --no-daemon --console=plain --stacktrace > "$log" 2>&1
result=$?
adb pull /sdcard/Android/data/com.lotm.spaceodyssey/files/foundation-thread-dump.txt app/build/reports/android-foundation/thread-dump.txt >/dev/null 2>&1 || true
adb pull /sdcard/Android/data/com.lotm.spaceodyssey/files/ app/build/reports/android-foundation/test-files >/dev/null 2>&1 || true
adb logcat -d -v brief > app/build/reports/android-foundation/logcat.txt 2>&1 || true
tail -90 "$log"
if [ "$result" -ne 0 ]; then
  python3 - <<'PY'
import pathlib, xml.etree.ElementTree as E
text = '\n'.join(pathlib.Path('app/build/reports/android-foundation/gradle.log').read_text(errors='replace').splitlines()[-100:])[-10000:]
print('::error::Android Gradle failure tail ' + text.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A'))
log = pathlib.Path('app/build/reports/android-foundation/logcat.txt').read_text(errors='replace')
important = [line for line in log.splitlines() if any(s in line for s in ('AndroidRuntime', 'FATAL EXCEPTION', 'ANR in ', 'am_crash', 'EGL', 'ClassNotFoundException', 'NoSuchMethodError'))]
if important:
    text = '\n'.join(important)[-9000:]
    print('::error::Android runtime ' + text.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A'))
for p in pathlib.Path('app/build/outputs/androidTest-results').rglob('*.xml'):
    try:
        root = E.parse(p).getroot()
    except (E.ParseError, OSError):
        continue
    for c in root.iter('testcase'):
        for tag in ('failure', 'error'):
            e = c.find(tag)
            if e is not None:
                text = (str(c.attrib) + ' ' + e.get('message', '') + ' ' + (e.text or ''))[:6500]
                text = text.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')
                print('::error::Android test ' + text)
PY
fi
exit "$result"
