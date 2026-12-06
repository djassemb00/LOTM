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
- Three foundation methods now pass on API29/35 emulators (see ANDROID_FOUNDATION_STATUS.md);
  no screenshot golden, macrobenchmark, real-hours soak or
  1000-feature UI acceptance is established by these commands/reports.
- Fixture migration tests are synthetic contracts, not historical device exports.
- Reports are GitHub artifacts with finite retention, not permanent release archives.

لا تعني نسبة تغطية الأسطر اكتمال الميزات أو جودة التأكيدات. التقرير خاص باختبارات
Debug JVM؛ اختبارات الجهاز والأداء والقبول وبوابة انخفاض التغطية ما زالت عملاً منفصلاً.

## Android foundation instrumentation (R02)

`app/src/androidTest/.../AndroidFoundationTest.kt` contains three AndroidJUnit4 tests:
real SharedPreferences opt-in/disable cleanup, slot persistence across fresh engines
(no shared engine cache), and ActivityScenario pause/resume/recreation. They operate on
isolated test app data and clear privacy/slot prefs; never run them against valued saves.
The emulator CI job uses API29/API35 google_apis x86_64/Pixel2 with software graphics and KVM,
then requires at least three executed non-skipped test cases and retains XML/HTML reports.

With an Android device/emulator attached and the SDK/toolchain installed:

```sh
gradle :app:connectedDebugAndroidTest --no-daemon --console=plain
```

Adding/building these tests is not proof they executed: inspect the emulator job and its
SpaceOdyssey3D-android-foundation-api29 / -api35 artifacts for the exact commit. The JVM/build job
is separate and can succeed before instrumentation fails; the existing Debug download
release is not a QA-approved distribution. No screenshot/black-screen, performance,
process-death, failed Android commit, malicious Intent, touch dispatch or physical-GPU
acceptance is supplied by these three tests. Consent preference reads in one process
are not a proof of process restart/OS backup behavior.

Initial lifecycle launch failure was resolved by preserving constant MAIN/LAUNCHER Intent
identity while discarding external payload. CI47484407413 at9fc9f21 passed all three
foundation methods on API29/35; see ANDROID_FOUNDATION_STATUS.md for exact evidence and
historical failure details. This does not establish the broader device acceptance gates.

### R03/R04 emulator evidence extension (not closure)

CI47486372563 at9fb40b6 passed six Android test methods on each of API29/API35,
plus JVM/coverage/build. New cases cover persisted malformed slot rejection despite a
warm cache, restored valid bytes, crash retention/type/legacy-field cleanup, and opt-out
clearing crash preferences without deleting the exact saved slot payload. Details and
limits: [ANDROID_FOUNDATION_STATUS.md](ANDROID_FOUNDATION_STATUS.md).
No runtime storage/privacy behavior changed. No process-death/full-disk/failed Android
commit, forensic deletion, consent UI or complete deletion inventory is claimed; R03/R04
remain open. The original three-method result is historical, superseded by six per API.

### R03/R04: process-boundary evidence update

CI47492170845 at e65dece passed the ordered three-process protocol on API29/35:
slot1 credits and diagnostics opt-in survive a forced stop; after disabling diagnostics,
another new process observes opt-out and still loads the saved credits. Six regular
foundation methods per API and JVM/build also passed. The phase method is skipped only
in the unordered suite and explicitly executed in all three host-controlled phases.
See ANDROID_FOUNDATION_STATUS.md for protocol, artifacts, initial harness failures and
limits. This is after completed commits, not a kill mid-write/power-loss/full-disk test;
R03/R04 remain partial and no additional workstream is closed.

### R03: main-save missing-primary recovery evidence

CI47498776556 at41e34a0 passed nine regular Android methods per API29/API35,
the three-process slot/consent protocol and JVM/build. Fixed an early return that
ignored a valid staged main save when the primary preference key was absent.
Android tests also cover corrupt-primary recovery, valid-primary precedence, and
malformed stage/both-copy rejection preserving sentinel credits and stored evidence.
See ANDROID_FOUNDATION_STATUS.md for exact scope. Synthetic persisted layouts are not
actual interrupted-write/full-disk tests; no whole-world rollback or main-save
process-death durability is claimed. R03/#990 remain partial, R04 remains open and
no additional workstream is closed. Next: controlled failure/order/counter evidence.

### R03 controlled write-failure evidence (still partial)

CI47500050758 at00b1ee4 passed13 regular Android methods per API29/35, plus the
three-process protocol and JVM/build. Four new pre-delegate fault-injection cases cover
false/throw at staging/promotion: no promotion after failed staging, one attempt/failure,
no success/time advance, previous-primary load and successful retry. See
ANDROID_FOUNDATION_STATUS.md for exact protocol and Android commit-memory caveat.
This is not actual disk failure or rollback after a partially applied commit; R03/#990
remain partial, and the number of open workstreams is unchanged.

### R04 privacy-dialog evidence extension

CI47502474001 at792d54b passed15 regular Android methods per API29/35 plus the
three-process protocol and JVM/build. English/Arabic production privacy dialogs now
have direct Android button-action tests for close/no-change, enable, disable/clear,
disclosure labels and preserved sentinel credits. The dialog is bound to an isolated
engine and callback spy, not the Activity's actual engine/save callback. Initial
queued-button test synchronization failure is documented, not hidden. Details:
ANDROID_FOUNDATION_STATUS.md. No touch/TalkBack/layout/whole-menu acceptance or full
data erasure is claimed; R04/R07 remain open and workstream counts are unchanged.

### CURRENT R04/R07 blocker — real menu journey fails

CI47506085248 at8d7d07a: JVM/build passes, API29/API35 instrumentation fails the
new real-menu journey after recreation (no focused dialog root). No17-case success or
current process-protocol success is claimed. The two new tests remain active, with the
XML minimum17. Pause-menu scrolling and privacy-dialog width were adjusted following
Espresso reachability failures; they are not complete layout acceptance. Historical
15-case green CI47502474001 remains valid only for its tested SHA. Exact runs, observed
errors and next bounded window/focus investigation: ANDROID_FOUNDATION_STATUS.md.
R04/R07 remain open, no workstream-count change.

### Latest real-menu diagnostics, still failing

CI47511750336 at685f99c: API29/35 journey failures persist, JVM/build passes.
Window/task capture now occurs before ActivityScenario cleanup; earlier post-cleanup
launcher samples were not causal evidence. API29 contains a5366ms main-thread engine-lock
contention sample in applySafeInsets versus renderer; no root-cause/ANR claim follows.
ANDROID_FOUNDATION_STATUS.md records precise runs and the next lock/window investigation.
No runtime workaround or acceptance relaxation was added in this diagnostic batch.

### Current menu diagnostic result (not green)

CI47519838220 at e38aa2a: JVM/build passes; API29/35 instrumentation still fails.
A direct post-recreate snapshot identified ImmersiveModeConfirmation owning focus.
The emulator runner now records/validates that OS tutorial as already confirmed; this
excludes first-use tutorial interaction, not app focus/click assertions. Subsequent
API35 focus is on MainActivity but Espresso reports AppNotIdleException; API29 also
reports a coordinate-click failure. No complete journey fix,17-case pass or new closure
is claimed. Complete evidence/limits/next steps: ANDROID_FOUNDATION_STATUS.md.

### Latest HUD scheduling batch — no green journey claimed

CI47521399147 at6ffcd49: JVM/build passes; API29/35 instrumentation still fails.
HUD periodic invalidation is suppressed while paused/hidden, and event invalidation is
marshaled using postInvalidate. Nested errors now show API29 coordinate-click retry
exhaustion and API35 main-looper non-idleness on menu dismissal/resuming gameplay.
ANDROID_FOUNDATION_STATUS.md records exact jobs and limits. This is not measured
performance acceptance, a proven idle fix, or17 passing methods. Tests remain active.

### Frame-pacing batch — no input acceptance

CI47529081443 at6e32a50 passes JVM/build including two pacing-delay unit methods;
API29/35 menu instrumentation still fails. Rendering now waits the remaining frame
interval outside engine locks instead of returning early into another continuous swap;
paused is volatile. These are scheduling corrections, not proven performance/input
fixes. Exact failures and proposed live-game gesture-tool investigation are recorded in
ANDROID_FOUNDATION_STATUS.md. No failing assertions were removed or timeouts raised.

### UIAutomator input cross-check remains blocked

CI47533977668 at c234022 passes JVM/build but fails Android API29/35. The same
bilingual real-menu methods now use actual UIAutomator OS gestures with active-window,
visible-target and resulting-state checks, not global Espresso idle waits. Initialization
was fixed, but rejected taps/absent privacy dialog remain. No17-case success or gate
closure is claimed; this is evidence against an Espresso-only explanation. Exact runs,
harness waiting semantics and next input-delivery tracing: ANDROID_FOUNDATION_STATUS.md.

### Partial real-input success, not overall green

CI47536311352 at506f88b passed API35's17 regular methods and three-process protocol
plus JVM/build; API29 still drops the menu tap (InputDispatcher: no touchable window).
Tests now observe unconsumed touch delivery, match native transformed button casing,
and use async OS gestures with mandatory resulting-state assertions. Menu dismissal
saves before resuming. A later syncInputTransactions experiment failed and was removed;
no post-removal CI rerun is claimed. ANDROID_FOUNDATION_STATUS.md retains exact runs
and limitations. R04/R07 and full two-API journey acceptance remain open.

### Current real-menu result — both emulator APIs green

CI47541755810 atc1b02c2 passed17 regular Android methods per API29/API35, the
three-process slot/consent protocol and JVM/coverage/build. This supersedes earlier
current-blocker notes for this tested SHA. Real input, real Activity engine/save callback,
consent/clear, Back, recreation and saved-credit checks are retained. Tests explicitly
wait for input-window readiness and completed dialog dismissal; they do not replace
OS input with performClick. Graphics now uses direct SwiftShader, and the OS immersive
tutorial is pre-confirmed. Details and historical failures: ANDROID_FOUNDATION_STATUS.md.
One green run is not repeatability, physical-device, full deletion, first-use tutorial,
TalkBack, screenshot/layout or performance acceptance. R04/R07 remain partial/open;
no additional release workstream is closed.

### Bounded repeatability evidence and deletion inventory

CI47546434619 at ee9a7e4 passed API29/35:17 regular methods per API, two extra
mandatory bilingual menu rounds (same APKs/boot, new processes, no failure retries),
three-process persistence and JVM/build. Each menu method therefore ran successfully
three times per API in this workflow, not a statistical stability certification.
Details: ANDROID_FOUNDATION_STATUS.md. DATA_DELETION_INVENTORY.md documents opt-out,
main progress, slots, session diagnostics and OS backups/logs; it does not implement
or certify delete-all. Privacy commit-failure handling, physical/device/accessibility
and release/legal gates remain open; no additional workstream closes.

### R04 privacy commit failure — implemented, bounded Android evidence

CI47550266405 at55e98b6 passed22 regular Android methods per API29/35, two extra
mandatory bilingual menu rounds, process persistence and JVM/build. Consent/clear APIs
return failures; runtime gates stay off for the session after a failed change, even if
preferences changed; opt-out still attempts deletion. Dialog warns of unconfirmed
storage/deletion and restart limits. Five controlled fault cases pass; actual disk
failure, durable rollback, fatal-handler races and the injected-failure Toast UI path
remain unproven. See ANDROID_FOUNDATION_STATUS.md and DATA_DELETION_INVENTORY.md.
R04 stays partial; no additional release workstream closes.

### Release action source baseline (R01, not device acceptance)

`python3 scripts/inventory_release_actions.py --check` compares static UI14/UI15
act labels/callbacks with release_action_inventory.json. Five added Python cases cover
baseline drift, nested/quoted braces, unsupported dynamic labels, unclosed bodies and
unreviewed acceptance status. This is a limited source scanner, not Kotlin parsing,
runtime reachability or a complete feature count. RELEASE_ACTION_ACCEPTANCE.md records
manual behavioral contracts and source-confirmed blockers; no new Android run is implied.

### Release action claim correction (not implementation)

At b58ca97, packagingReport/signRelease/checkForUpdates no longer fabricate package
counts/sizes, mutate signing/update metadata or echo untrusted aliases/versions as
verification. They explicitly report unavailable; the performance footer no longer
promises every action is measured/live. Five new JVM methods assert this contract,
including legacy metadata and Arabic. Historical flags stay serialized for compatibility,
not verification. All-visible feature target remains blocked on actual functionality.
CI47560332637: JVM/build and API35 including repeats/process protocol passed; API29
failed with no testcase failure annotation obtained, root cause not established. Do not
claim full green. RELEASE_ACTION_ACCEPTANCE.md records the updated gaps; no workstream
closes. Next bounded step is destructive New Game confirmation and failure reporting.

### New Game confirmation and error handling — bounded evidence

CI47581305268 at9501748 passed27 regular Android methods per API29/35, extra
mandatory privacy rounds, process protocol and JVM/build. Destructive reset now has
confirmation/exclusion text; clearPrefs returns success and failed clear prevents
MainActivity reset; save failure is surfaced, not declared successful. Five new methods
cover clear fault injection/isolation and bilingual dialog callback paths. Not a real
HUD-to-world-reset journey, whole-world reset proof or atomic rollback. Details:
ANDROID_FOUNDATION_STATUS.md and RELEASE_ACTION_ACCEPTANCE.md. No new workstream closes.

### Real New Game menu journey and current repeat failure

Atab95af1 the regular Android minimum is29, with two new OS-input Arabic/English
Activity-backed New Game cancel/confirm/persistence/old-slot tests. CI47586477267
passed API29 end-to-end and JVM/build; API35 reached then failed mandatory extra privacy
repetition. Not fully green, no new closure. Historical27-method full-green result stays
scoped to9501748. ANDROID_FOUNDATION_STATUS.md records exact evidence and limits, including
direct callback menu entry, selected credit/slot assertions and the unproven orientation
observation. Next preserve complete repeat failure headers before tuning input readiness.

### Current mandatory-repeat investigation (not green)

CI47633752614 at75dbc40 passed API29 and JVM/build; API35 passed baseline/round1,
then failed mandatory round2 Arabic Back/menu dismissal. Native target-window focus
readiness replaces unreliable accessibility active-window identity, with package/bounds/
input/result assertions preserved. Failure headers and landscape samples are now
retained; rotation is not established as the cause. Next trace Back delivery and native
window disappearance versus accessibility cache before cleanup. No retries/timeouts/
skips were added. ANDROID_FOUNDATION_STATUS.md records exact runs; no new closure.

### Back observation batch b5f1f54

CI47645744154: both API29/API35 jobs passed29-method baseline, two mandatory privacy
rounds and process protocol; JVM/build failed before test reports, cause unavailable
from annotation and full-log fetch EOF. Overall NOT green. Native-root detach/Back
injection/accessibility diagnostics are observation only, not a production fix or proven
root cause. Preserve repeats; inspect Gradle cause block and any future failed Back
snapshot. See current ANDROID_FOUNDATION_STATUS.md; no new acceptance closure.

### Full-green follow-up at182c9ce

CI https://github.com/djassemb00/LOTM/actions/runs/47647267608 passed JVM/build and
API29/API35, each with29 regular methods, two mandatory extra bilingual privacy rounds
and the process protocol. No automatic failure retries/skips. New Game menu journeys
now have a full-green baseline; native Back diagnostics remain observational, not an
established fix for earlier intermittent failures. No physical-device/whole-reset/atomic
acceptance or new release gate closure. Resume UI14/UI15 visible-action acceptance next,
retaining diagnostic/repeat checks instead of further expanding the save/input loop.
