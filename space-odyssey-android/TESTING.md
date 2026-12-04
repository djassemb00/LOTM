# Test execution and coverage boundaries

## JVM tests and Debug coverage

With JDK17, Android SDK35 and Gradle8.7 available, from this directory:

```sh
gradle :app:testDebugUnitTest :app:debugJvmCoverageReport --console=plain
python3 scripts/summarize_junit.py app/build/test-results/testDebugUnitTest --label 'Debug JVM'
python3 -m unittest discover -s scripts -p 'test_*.py'
```

The `jacoco` plugin/tool0.8.12 and Android debug unit-test coverage instrumentation
produce XML/HTML under `app/build/reports/jacoco/debugJvmCoverageReport/`. Report scope
is compiled main Debug Kotlin/Java output (excluding Android generated R, Manifest and
BuildConfig). The tool may filter synthetic/compiler code; covered lines are not a
proof of assertions, feature acceptance or security. Tests and Android resources are
not coverage targets. Report source roots point to src/main/java (which contains Kotlin).

CI parses the XML report, requires classes/source files and positive executed LINE and
INSTRUCTION counters, rejects negative/duplicate/missing counters, and summarizes actual
covered/total lines so a nonempty but empty-evidence report is not silently accepted, and attaches the report to SpaceOdyssey3D-test-evidence. It does NOT set a
minimum percentage or compare against a previous commit. #992 remains open until a
reviewed baseline/scope and regression policy are defined; do not pick an arbitrary
threshold solely to make the build green. Any source-scope change must be reviewed.

## Other evidence and outstanding gaps

- Debug JUnit summaries count actual cases and expose skips/failures/errors; a missing
  or empty/all-skipped report fails the summary. This is not code coverage.
- Release runs SecurityReleaseTest only and builds an unsigned release with lint.
  Debug coverage is not release-flavor coverage or full release testing.
- Python source/integrity checks do not type-check Kotlin; Gradle compilation does.
- Android JVM stubs return defaults (`unitTests.isReturnDefaultValues=true`): tests
  cannot establish SharedPreferences, rendering, lifecycle or MotionEvent behavior.
- No instrumented-device run, screenshot golden, macrobenchmark, real-hours soak or
  1000-feature UI acceptance is established by these commands/reports.
- Fixture migration tests are synthetic contracts, not historical device exports.
- Reports are GitHub artifacts with finite retention, not permanent release archives.

لا تعني نسبة تغطية الأسطر اكتمال الميزات أو جودة التأكيدات. التقرير خاص باختبارات
Debug JVM؛ اختبارات الجهاز والأداء والقبول وبوابة انخفاض التغطية ما زالت عملاً منفصلاً.
