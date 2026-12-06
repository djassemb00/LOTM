# Android foundation execution status (R02)




## CURRENT RESULT — full green at182c9ce, intermittent input cause not established

CI https://github.com/djassemb00/LOTM/actions/runs/47647267608 at182c9ce PASSED:
API29 job146074960777, JVM/build job146074961017, API35 job146074961101.
Both emulator jobs require29 regular Android methods, two additional mandatory bilingual
privacy rounds and the three-process protocol. No failure retry or skipped round was added.
The production APK code is unchanged by this diagnostic batch. Both emulator jobs also
passed the immediately preceding b5f1f54 run, whose separate JVM/build job failed with
unknown cause. That earlier workflow remains failed, not retroactively repaired.

Back diagnostics now preserve native-root IDs/focus/attachment/detach and injection
acceptance alongside accessibility disappearance. Neither latest run reproduced the Back
failure, so no native-versus-accessibility failure comparison establishes its cause.
This full green is bounded evidence at its SHA, NOT proof that intermittent input is
fixed or that physical-device/accessibility acceptance is complete. New Game real-menu
happy/cancel/persistence and old-slot tests now have a full-green29-method baseline.
HUD entry remains callback, not HUD touch; reset is not atomic/all-world/failed-disk proof.

R01/all-visible-feature support and outstanding release gates remain open. Stop extending
the save/input diagnostic loop without new failure evidence: next resume the visible-action
acceptance work in UI14/UI15, distinguishing local prototype/sample/unavailable behavior
from actual support, without silently removing visible features. Retain Back diagnostics
and mandatory repetitions so a recurrence provides evidence before cleanup.

## CURRENT RESULT — both emulator jobs pass; workflow blocked by JVM/build

CI https://github.com/djassemb00/LOTM/actions/runs/47645744154 atb5f1f54:
API29 job146070144605 PASSED and API35 job146070144919 PASSED, including the29-method
baseline, both mandatory extra bilingual privacy rounds and subsequent process protocol.
JVM/build job146070145429 FAILED, with no test-result files produced. The annotation
only retains a Gradle failure/stack tail; the full log fetch failed with EOF. Root cause
is UNKNOWN: do not label this a unit assertion, dependency/network fault or app bug.
The workflow is NOT green and this does not repair previous failures retroactively.

Added test-only Back evidence: native WindowInspector root IDs, attach/detach callbacks,
focus/visibility/scroll counts, OS DOWN/UP injection acceptance, accessibility disappearance
and original-root attachment after the bounded wait. Evidence is captured before Activity
cleanup and included in repeat error annotations. It observes only; no production change,
timeout increase, skipped assertion or retry was introduced. OS injection acceptance
still does not establish delivery of a handled Back event to a specific Window.Callback.
A passing run cannot establish the cause of the earlier intermittent dismissal failure.

This run did not reproduce the Back failure, so no new failed native-versus-accessibility
comparison is available. Previous accessibility active/focused-window failures and the
round2 dismissal failure remain historical evidence; native-target focus is the current
readiness predicate. Current landscape samples do not establish orientation as the cause.
Gradle failure diagnostics now include the What-went-wrong block in addition to stack tail,
so the next genuine failure can preserve its cause without fetching redirected logs.

No new release workstream closes. Next: verify JVM/build with complete cause diagnostics;
retain mandatory emulator repeats and analyze native Back evidence if it fails again.
Do not repeatedly rerun the same failed revision until green or call one passing emulator
run proof of stable/physical-device input acceptance.

## CURRENT RESULT — mandatory repetition still catches Back/dismissal failure

CI https://github.com/djassemb00/LOTM/actions/runs/47633752614 at75dbc40:
JVM/build job146031989929 PASSED; API29 job146031990111 PASSED; API35
job146031990106 FAILED in the SECOND mandatory privacy round (round1 passed).
The29-method baseline completed before the extra rounds; no full-green workflow or
latest API35 process-protocol pass is claimed.

This batch changes test diagnostics/readiness only, not application behavior:

- Repeat error annotations now preserve first stack headers, method/stage, summary and
  orientation lines, rather than losing the cause in the last9000 characters of dumps.
- Initial/recreated menu samples record configuration orientation, display rotation,
  requested orientation, dimensions and focus. Failed samples show config2/rotation1,
  requested6 and1920x1080. They do NOT support claiming portrait rotation as the cause.
- CI47631012342 at e732e3a passed API35 but failed API29 waiting for accessibility-active
  window. A focused-window lookup instead (47632506580 atbe8f560) still failed an API29
  repeat after recreation, while both orientation samples remained landscape.
- Current readiness verifies the exact target Button in a native WindowInspector root
  with hasWindowFocus, isShown, enabled/clickable, plus UIAutomator package identity,
  on-screen bounds and existing API29 dispatcher readiness. It does NOT accept a
  foreign/null input target or replace gesture injection with performClick. This uses
  native input focus rather than treating accessibility-active/focused snapshots as
  authoritative across removed dialog windows. Failure/state assertions remain enabled.

Latest failure header is now available and specific:

```text
round-2.txt
arabicPauseMenuPersistsPrivacyActions
Privacy journey failed at dismiss-before-recreate (AR)
AssertionError: Pause menu did not dismiss
ORIENTATION: initial-menu config=2 rotation=1 requested=6 size=1920x1080 focus=false
Tests run: 2, Failures: 1
```

The orientation line is a pre-menu callback sample, not the instant of Back, and does
not prove lack of later focus. The dismissal check currently queries accessibility
scroll-container disappearance. It remains unresolved whether Back was delivered to
the expected window, app dismissal failed, or an old accessibility node persisted.
No timeout increase, failure retry or skipped round was introduced. Prior single-run
success does not establish repeatable acceptance.

Next bounded action: trace Back DOWN/UP and native menu-window attach/detach/dismiss
alongside the existing accessibility disappearance predicate, capturing BEFORE cleanup.
Do not assume orientation, renderer contention or an emulator-only issue without it.
R01/R03/R04/R07 stay open; no additional release workstream closes in this batch.

## CURRENT RESULT — real New Game journey added; mandatory repeat gate fails on API35

CI https://github.com/djassemb00/LOTM/actions/runs/47586477267 at
`ab95af1`: JVM/build job145882570697 PASSED; API29 job145882571021 PASSED;
API35 job145882571086 FAILED in the mandatory privacy repetition stage. The workflow
is NOT fully green. Earlier full-green entries below are historical for their own SHAs.

AndroidNewGameMenuTest adds two real Activity/menu/reset/save journeys (Arabic/English)
and raises the required regular method count to29. It seeds main credits86420 and a
real slot snapshot, opens the actual menu callback, injects OS taps to cancel/confirm,
verifies persisted new-main credits1200 and unchanged slot bytes/consent, recreates the
Activity and finally loads the main then the old slot into a fresh engine. The slot
restores86420 credits, establishing selected old-slot usability, not full-world equality.
GameUiInput is a test-only driver with active-window and dispatcher readiness, visible
target checks and bounded result waits. No product behavior was changed in this batch.

Initial CI47583873276 failed the Arabic assertion expecting an English Loaded banner:
slot load restores the snapshot language before forming the banner. The test now accepts
the correct localized success message AND retains the saved-credit assertion.
CI47584971988 passed API29 but API35 failed an existing privacy method requesting a
scroll container before it appeared. Both drivers now require the container to exist
before invoking real scrolling, not a fixed sleep or relaxed result assertion.

Latest API35 completed the initial connected suite and reached an extra mandatory
privacy round, which failed; its bounded tail annotation does not establish a complete
root cause/method summary. Input snapshots include a portrait dispatcher frame amid
landscape-target logs, an observation requiring window/orientation timing investigation,
not proof of a root cause. No retry-on-failure or skipped repeat was introduced.
The process protocol follows repeats, so do not claim a latest API35 process pass.

Limits: entry is MainActivity.onMenuClicked, NOT a physical HUD-menu tap; main/slot credits,
settings and bytes are selected assertions, not every reset field. No actual failed disk
write during the UI reset, atomic rollback, power-loss or backup deletion acceptance.
UI16-12 has stronger partial evidence, R01/R03/R04/R07 stay open, no new workstream closes.
Next bounded step: preserve complete repeat failure headers and rotation/window identity
at each injected gesture; reproduce the orientation transition rather than ignoring a
mandatory round. Do not represent the latest configuration as repeatably green.

## CURRENT RESULT — New Game confirmation/failure batch passes

CI https://github.com/djassemb00/LOTM/actions/runs/47581305268 at
`9501748` PASSED:27 regular Android methods per API29/API35, two additional
mandatory bilingual privacy-menu rounds, process persistence and JVM/coverage/build.

New Game now asks before replacing main progress and explicitly excludes slots,
privacy preference and Android backups. clearPrefs returns Boolean; MainActivity does
not reset on clear failure and passes the new-save Boolean to the dialog. Failed reset
callback/exception shows an error rather than calling confirmed-success. The warning
explicitly admits session/storage may already have changed, not atomic rollback.

Five AndroidNewGameTest methods cover false/throw before clear commit, successful main
clear preserving slot/consent, and Arabic/English cancel/success/false-callback dialogs.
Dialog tests use direct buttons and callback spies with an Activity window host; they
are not OS-input-to-real-reset tests. They do not verify every GameEngine reset field,
actual disk failure, power loss, backup deletion or a transaction across clear/reset/save.
Full UI16-12/R03/R04 acceptance remains open. The source surface baseline now records21
show declarations (the new confirmation helper), still not a feature count.

This full run also includes ReleaseActionHonestyTest and supersedes the earlier missing
API29 evidence for the previous signing/update claim correction; historical failures
remain recorded for their own SHAs.

## CURRENT RESULT — privacy storage-failure handling and tests pass

CI https://github.com/djassemb00/LOTM/actions/runs/47550266405 at
`55e98b6` PASSED:22 regular Android methods per API29/API35, both mandatory
extra bilingual journey rounds, the three-process protocol and JVM/coverage/build.

SpaceOdysseyApp.setDiagnosticsEnabled/clearFatalRecord now return Boolean success.
Every change first closes runtime EngineLog/consent collection gates; only a confirmed
enable reopens them. A session latch prevents Android's potentially changed preference
cache from granting consent after a reported write failure. Failed opt-out still tries
fatal-record deletion. The real dialog sets its bound engine from the effective gate,
clears current engine records when off, requests save and emits a bilingual warning if
storage or deletion cannot be confirmed. Warning explicitly limits protection to this
session and asks to check after restart, not a claim of durable deletion/opt-out.

Five AndroidPrivacyFailureTest methods cover false/throw consent writes, failed deletion,
delete-after-failed-opt-out, and failure reported after a successful delegate commit.
The latter intentionally changes real preferences and proves the runtime latch, NOT a
cache-only or real disk failure. Successful explicit retry can reopen consent.

Limits: no ENOSPC/power-loss/real disk fault or fatal-handler concurrency proof; the
session latch cannot undo bytes that may already be persisted, and old consent may
return after restart when a disable write failed. Failure Toast content is implemented
but not executed under injected failure through the Activity UI. APIs return failures,
not secure-erasure guarantees. See DATA_DELETION_INVENTORY.md. R04 remains partial/open.

## CURRENT RESULT — bounded mandatory repetition also passes

CI https://github.com/djassemb00/LOTM/actions/runs/47546434619 at
`ee9a7e4` PASSED on both API29 and API35, plus JVM/coverage/build.
Each API ran17 regular methods, then TWO extra mandatory rounds of the two bilingual
real-menu methods, then the ordered three-process persistence protocol. This gives
three successful executions of each menu method per API in this run, not21 distinct
features or a statistical reliability estimate.

run_android_privacy_repeat.sh installs APKs once before its rounds (AGP can remove them),
force-stops the target and verifies PID absence before each invocation, requires
`OK (2 tests)` and rejects failure/crash markers. Each round's output and success.txt
are retained under privacy-repeat/ in the per-API foundation artifact. The workflow
requires this evidence in addition to the original XML count. Any failure stops the
sequence: there is NO retry-until-green behavior. Rounds use the same emulator boot,
software graphics configuration and APKs, not independent devices or clean installs.

This is a bounded repetition result, not a long-run flakiness guarantee, a GPU/physical
matrix or R04/R07 closure. DATA_DELETION_INVENTORY.md now maps current owned stores,
opt-out/New Game boundaries, backup allowlists and remaining privacy failure gaps.

## CURRENT RESULT — full two-API journey run passes

CI https://github.com/djassemb00/LOTM/actions/runs/47541755810 at
`c1b02c2` PASSED:17 regular Android methods on each API29 and API35,
the ordered three-process slot/consent protocol, and JVM/coverage/build.
This supersedes the CURRENT-failure labels in the historical entries below.
It is one successful two-API run, not a repeatability/flakiness clearance.

Input investigation and final test preconditions:

- Direct dumpsys input evidence showed an API29 dialog with hasFocus=true but
  visible=false in InputDispatcher, despite an accessibility-visible Button at valid
  coordinates. Its touchableRegion covered the coordinates; rejection was not explained
  by a coordinate-space mismatch. Tests now wait for a focused visible dispatcher app
  window on API29 before injection, rather than tapping during surface publication.
- The active accessibility window can be temporarily absent during dialog/recreation
  transitions on API35. Tests await active app ownership, then retain the explicit
  ownership assertion before injecting. No null/foreign window is accepted.
- Tests await privacy-dialog disappearance AFTER checking consent/save changes, before
  injecting Back. Listener state changes are not equivalent to completed dismissal.
- Back carries virtual-keyboard source/device flags and distinct down/up gesture time.
  Pointer/key events are injected through Android, with mandatory resulting-state and
  dismissal checks; no performClick substitutes and neither language test is skipped.
- Emulator graphics now uses `-gpu swiftshader` (direct), not the former indirect mode.
  This is a configuration change, not proof of the old graphics mode's root cause.
  API29 passed at e0a3cec in CI47540596659; API35 in that run still failed a transient
  null active-window assertion. The final bounded readiness wait yields the full run.

Production menu scrolling, dialog width, save-before-resume, paused HUD scheduling and
frame-pacing changes remain covered by this combined run. There is no isolated causal
or performance improvement claim for any one of these changes. Detailed failures are
retained below rather than relabeled as passes.

Scope: real Activity engine, real privacy menu buttons, actual main-save callback,
consent opt-in/out, current fatal-record deletion, Back dismissal, Activity recreation
and saved credits. HUD menu entry is still invoked via MainActivity.onMenuClicked.
OS immersive tutorial is explicitly pre-confirmed and recorded. Hardware GPU/device,
first-run tutorial interaction, TalkBack, full RTL/font/layout matrix, full-data deletion,
power-loss durability and sustained performance remain unproven. R04/R07 stay partial;
no additional release workstream closes from this single successful run.

## Touch delivery evidence and partial API35 success

CI https://github.com/djassemb00/LOTM/actions/runs/47536311352 at506f88b:
API35 job145724439483 PASSED (all17 regular methods, execution evidence and
three-process protocol); JVM/build job145724439695 passed. API29
job145724439947 FAILED. This is not a fully green workflow or gate closure.

Test-only observation of Button touch delivery now records native bounds, accessibility
bounds and unconsumed DOWN/UP/CANCEL (listeners return false). At CI47535149496:
API35 delivered DOWN/UP to the menu button; the English enable lookup then failed,
while Arabic advanced to Back. Native dialog text can be transformed to uppercase;
UIAutomator matching now ignores letter case without changing the localized text.
API29 InputDispatcher explicitly reported no touchable window at the injected point;
no button touch event was recorded. This is stronger evidence than assuming a callback
or consent-persistence failure, but does not identify the missing input region's cause.

The506f88b batch also changes native Back/pointer injection to async UiAutomation calls
while retaining actual OS input, active-window/visible-target checks and mandatory
resulting-dialog/state assertions. A true submission result is NOT delivery proof:
API29 still asynchronously drops input, and the following dialog assertion correctly
fails. The successful API35 result is limited to this tested configuration and SHA.

Production pause-menu dismissal now saves BEFORE clearing engine.paused, avoiding an
explicit resume-before-save race with GL's engine lock. This is an ordering correction,
not proof that all renderer lock contention or physical device performance is fixed.

An experimental syncInputTransactions call at95a6fa6 produced failing emulator jobs in
CI47537250430 with no testcase annotations obtained; its failure stage is not established
from the available output. The experimental call was removed rather than assuming it
was a supported/proven fix. The remaining code matches the tested506f88b state; no
post-removal rerun is claimed by this entry. Full workflow acceptance still requires
API29 success and repeatable results. Next: capture InputDispatcher touchable regions
and display/window transaction identity at the point of API29 rejection. R04/R07 open.

## UIAutomator cross-check — input gate still fails, not Espresso-only

CI https://github.com/djassemb00/LOTM/actions/runs/47533977668 at c234022:
JVM/build job145717181370 passed; API29 job145717181758 and API35
job145717181759 failed. No current17-method acceptance or process-protocol pass.

The two bilingual AndroidPrivacyMenuTest methods retain the same Activity engine,
real save callback, consent/clear assertions, Back dismissal, recreation and saved-credit
checks. Their driver now uses UIAutomator2.3.0 OS-coordinate/key injection and bounded
10-second observable element/state predicates rather than global main-looper idleness.
Configurator's implicit idle wait is temporarily0 and restored after each method;
this changes the harness waiting model, NOT app frame scheduling or a successful-state
assertion. Before a tap it requires the active accessibility window's package, an
enabled/clickable target and nonempty on-screen visible bounds. It checks OS injection
result and subsequently checks observable consent/save state; a reported successful
injection alone is never a successful feature test. Scrolling remains a real gesture.

Initial run47532110077 failed UiDevice initialization before legacy scroll selectors;
that harness error was fixed. Run47533167814 still observed rejected tap on API29
and absent enable target on API35. Latest run sees absent Enable locally after the menu
tap on both APIs. InputDispatcher logs mention unregistered window input channels on
API29 and disposal warnings on API35. Such messages can also accompany normal window
teardown; they do NOT establish the cause, an app input-channel leak or emulator fault.
A diagnostic follow-up excludes prior TestRunner diagnostic echoes from input summaries.

The cross-check disproves treating Espresso's global-idle assumption as a sufficient
explanation/fix. Existing17-case minimum remains; neither test is skipped, no tap is
replaced by performClick, and no acceptance gate closes. Earlier passing method counts
remain historical for their own SHAs. Scope still excludes tapping the HUD entry itself:
MainActivity.onMenuClicked opens the real pause menu before the injected gestures.

Next bounded action: trace input DOWN/UP delivery and view/window positions at the menu
button, with before/after hierarchy and frame/window identity. Distinguish a rejected
OS injection from a delivered gesture that is cancelled/consumed before the callback.
Do not keep tuning idle waits/render policy without this evidence. R04/R07 remain open.

## Frame pacing correction — mathematical tests pass, input blocker remains

CI https://github.com/djassemb00/LOTM/actions/runs/47529081443 at6e32a50:
JVM/build job145702026686 passed (including two new FramePacingTest methods);
API29 job145702026878 and API35 job145702026998 failed. No current17-method
acceptance, process-protocol pass or performance sign-off.

GLSurfaceView continuous mode still swaps after onDrawFrame returns. The early-frame
branch formerly returned immediately, rather than yielding CPU until the frame budget.
It now sleeps for the remaining monotonic interval OUTSIDE engine locks, samples the
clock again and renders. First/late/invalid intervals do not wait; sleep is interruptible.
The pure FramePolicy.pacingDelayNs contract is tested across supported24..120 FPS.
The pause flag is now volatile because UI writes it while GL/HUD scheduling reads it.
No deterministic real-time guarantee, lower battery use or measured throughput is claimed.

This did NOT resolve the existing menu journey failures:
- API29 English: coordinate-click retry exhaustion after recreation.
- API35 English: main-looper non-idleness on pressBack/dismiss-before-recreate, as the
  menu resumes live gameplay and Choreographer keeps scheduling frames.

The next investigation should match the test tool to this live-game boundary: evaluate
an OS/UIAutomator gesture protocol that waits for observable windows and persisted state,
not global main-looper idleness. Retain actual pointer/key injection, focus/visibility
and bounded-result assertions; do not use direct performClick to disguise a failed tap.
Keep the existing failing journey until a replacement provides equivalent back/resume,
recreation and persistence coverage with recorded evidence. Runtime lock contention
and physical frame/thermal measurements remain separate gates, not declared resolved.
R04/R07/R09 remain open; no further workstream is closed.

## Latest HUD scheduling change — suite still blocked

CI https://github.com/djassemb00/LOTM/actions/runs/47521399147 at6ffcd49:
JVM/build job145678346878 passed; API29 job145678347064 and API35
job145678347075 failed. No current17-method or process-protocol acceptance.

Production GameHudView now avoids periodic snapshot-triggering invalidation while the
engine is paused or the window is hidden, retaining its60ms keep-alive to notice resume.
Engine-event invalidation now uses postInvalidate (events can arrive from the GL thread)
instead of unsafe cross-thread invalidate. This reduces unnecessary redraw requests;
there is NO measured performance gain or claim that the idle/focus issue is solved.

Latest nested causes:
- API29 English progressed to open-menu-after-recreate but failed coordinate injection
  at(896,830); nested Espresso error is click(after3 attempts), not a proven disk/GPU fault.
- API35 English failed at dismiss-before-recreate with AppNotIdleException, recurring
  Choreographer messages. This occurs on the pressBack route that dismisses the pause
  menu and resumes live gameplay. Do not conflate this with failure of consent storage.
- Direct window snapshot still confirms MainActivity focus after the explicit immersive
  tutorial precondition, not a continuing ImmersiveModeConfirmation focus claim.

Next bounded step: distinguish injected-input rejection from app UI-thread starvation,
and instrument post-menu-dismiss live HUD/render workload. A focused native-dialog
journey and a live-game dismissal have different idle behavior; document this distinction
without disabling assertions or assuming a harness-only failure. If changing the test
route, retain a dedicated back/resume regression rather than silently dropping coverage.
The paused scheduling behavior also needs focused lifecycle/redraw regression coverage
and device performance measurements. R04/R07/R09 remain open.

## Latest diagnosis — OS immersive overlay identified; suite still fails

CI https://github.com/djassemb00/LOTM/actions/runs/47519838220 at e38aa2a:
JVM/build job145673477957 passed, API29 job145673477868 and API35
job145673477657 failed. No full17-method acceptance or current process-protocol pass.

Direct post-recreate snapshots were added at afed86e, plus complete test-owned files
pulled into foundation artifacts. Error annotations retain the original Espresso error
before diagnostics. CI47518436029 atf520422 demonstrated:

```text
after-recreate-AR
mCurrentFocus=Window{... u0 ImmersiveModeConfirmation}
mFocusedApp=... com.lotm.spaceodyssey/.MainActivity
```

This proves an OS tutorial overlay owned focus at that sample, rather than evidence of
an app dialog leak or renderer deadlock. The runner now explicitly sets and verifies
`settings put secure immersive_mode_confirmations confirmed` BEFORE instrumentation;
`emulator-preconditions.txt` records it. This is a controlled emulator precondition,
not production behavior or coverage of first-run tutorial acknowledgment. Original
Espresso focus/visibility assertions and timeouts remain unchanged.

The e38aa2a API35 snapshot now shows mCurrentFocus on MainActivity, but the Arabic
journey fails AppNotIdleException (60-second main-looper idle condition; recurring
Choreographer frame messages). API29 still has a coordinate single-click PerformException
at the initial privacy menu. Thus removing the demonstrated overlay is NOT a proven
complete fix; do not attribute all failures to a single root cause or infrastructure.
Tests remain enabled and failing. There is no synchronization/rendering runtime patch
in this batch. The prior5.3-second lock sample remains a separate contention observation.

Next bounded step: preserve the complete nested cause of API29 click injection and
measure the resumed/recreated UI frame/lock workload on API35 before changing runtime
scheduling. Do not increase Espresso timeouts, disable rendering or replace gesture
clicks with performClick simply to pass. First-run OS tutorial handling remains an
explicit uncovered acceptance case. R04/R07 remain open.

## Latest focus investigation — unresolved; no runtime workaround

CI https://github.com/djassemb00/LOTM/actions/runs/47511750336 at685f99c:
JVM/build job145648386031 passed; API29 job145648386298 and API35
job145648386258 failed. The real-menu journey still fails; no current17-case pass.

This batch adds test-only stage/window/task-event diagnostics. Collection now happens
INSIDE the ActivityScenario.use scope before cleanup. Initial diagnostic runs47509652964
and47510771434 collected after use closed the Activity: launcher/EmptyActivity events
in those captures were contaminated by cleanup and must NOT be read as the failure's
cause. No production fix has been established in this batch.

API29 latest annotations identify open-menu-after-recreate for both languages. Events
include normal MainActivity create/start/resume, followed by recreate transitions. One
lock sample reports main waiting5366ms in GameEngine.applySafeInsets (line22125), with
SpaceRenderer.onDrawFrame (line496) owning the engine lock. This is a contention sample,
not proof that it caused the focus failure, an ANR, a deadlock or a memory leak.
Window dumps/annotation truncation do not yet establish the active focused system window.

Next bounded investigation: capture main/GL stacks and global window focus at the
post-recreate step BEFORE a long Espresso wait; preserve complete dumps in test-owned
files and emit compact summaries. Measure engine-lock hold times around rendering and
insets before choosing a synchronization fix. Do not simply remove locking, loosen click
visibility/focus checks, skip the journey, increase timeouts or claim emulator flakiness.
The focused-root constraint and failing assertions remain enabled. R04/R07 remain open.

## Current blocker — real pause-menu Espresso journey is NOT green

Latest executed CI: https://github.com/djassemb00/LOTM/actions/runs/47506085248
at `8d7d07a`. JVM/build job145630562550 passed; API29 job145630562575 and
API35 job145630562306 failed. This supersedes the earlier all-green summary for the
CURRENT code. Last fully green pre-journey evidence is CI47502474001 at792d54b.

Added AndroidPrivacyMenuTest (two languages), Espresso3.6.1, and an XML minimum of17
regular executed methods. It opens the real Activity menu callback, uses Espresso
scroll/click on the privacy menu entry and consent actions, inspects the real main-save
perfCrashReporting field, then attempts the journey again after Activity recreation.
It also checks saved credits after close. No callback spy/isolated engine in this test.

Observed investigation:
- CI47503350819: menu buttons had no ScrollView ancestor. Production pause menu now
  wraps its content in ScrollView to make offscreen actions reachable.
- CI47504362017: English disable button did not meet Espresso's90% visible-area
  constraint; production privacy dialog now requests95% display width for long actions.
- CI47505355872: both journeys failed selecting a focused root after recreation.
- Latest run uses an explicit focused APPLICATION-dialog matcher and still fails:
  NoMatchingRootException; sampled dialog and Activity roots report no window focus.
  This is an unresolved window/focus/lifecycle or harness interaction, NOT proof of a
  root cause or that all physical devices lose focus. Do not disable click constraints,
  suppress this test or raise timeouts to claim acceptance.

Tests progressed beyond initial actions in previous runs, but the new journey methods
FAIL overall. Do not claim17 passing methods or that the final process protocol ran:
the script stops after the failed Gradle suite. Existing independent build success is
not Android journey acceptance. Earlier15-method and process results remain historical.

Next bounded action: capture window focus/lifecycle/dialog show-dismiss events and
window-manager snapshots around recreation; determine whether dialogs tied to the old
Activity survive and whether system windows steal focus. Fix an identified lifecycle
cause, or demonstrate a harness cause, then rerun both APIs without relaxing acceptance.
HUD menu entry remains a direct callback, not a touch-coordinate or TalkBack test.
R04/R07 remain open; scroll/width adjustments are not validated across layout/font/GPU
matrices. No additional workstream is closed.

## Privacy dialog actions — English and Arabic Android execution

CI https://github.com/djassemb00/LOTM/actions/runs/47502474001 at
`792d54b` passed15 regular Android methods on each API29/API35, the ordered
three-process protocol, and JVM/coverage/build.

AndroidPrivacyDialogTest launches MainActivity as a window host, but binds the real
OverlayDialogs privacy builder to an isolated GameEngine and a save-callback spy.
The builder now returns its AlertDialog and is callable directly; production button
behavior and disclosure wording are unchanged. Both languages exercise:

- Disclosure contains the retention duration and the explicit not-full-erasure warning;
  enable/disable button labels match the selected engine language.
- Close while off leaves consent off and makes no save callback; enable updates local
  preferences and the bound engine, calling the save callback once.
- Close while on leaves consent on; disable clears seeded fatal preferences and the
  bound engine's session crash entries, disables both gates, calls save again and
  preserves sentinel credits.

The initial CI47501469038 failed because the test asserted immediately after
performClick inside the same UI callback: AlertDialog dispatches listeners asynchronously.
The corrected test waits for main-loop idle between actions and assertions, not a sleep,
timeout increase or skipped assertion. No production consent bug was inferred from that
harness failure.

Limits: direct button performClick, not real MotionEvents, TalkBack, screenshots,
RTL clipping or an end-to-end pause-menu journey. The callback is a spy, not proof that
MainActivity's actual save callback persisted these actions. Process persistence is
covered separately via the setter protocol. No physical-device/Release UI acceptance
or full deletion inventory/sign-off. R04 and R07 remain partial/open.

## Controlled main-save write failures — passing ordering/counter evidence

CI https://github.com/djassemb00/LOTM/actions/runs/47500050758 at
`00b1ee46f4d0ef621a25c5d4cc77bc314ff481cd` passed thirteen regular Android
methods per API29/API35, the separate three-process protocol and JVM/coverage/build.

AndroidSaveFailureTest wraps Context/SharedPreferences/Editor using a real Android
store as delegate. At commit1 (stage) or commit2 (promotion), it returns false or
throws BEFORE invoking the delegate. Four methods assert:

- Stage failure triggers exactly one commit call; promotion is never attempted.
- Promotion failure leaves the previously committed primary plus the staged candidate.
- Both failures retain the old primary bytes and load its credits; each increments
  attempts and failures once, not successes, and leaves last-success time unchanged.
- Retrying with the real store succeeds, removes the stage and loads the new credits.

Runtime corrections: count attempts on entry (including exceptions); increment failures
for false commits; short-circuit promotion on failed staging; update successful-save time
and integrity label only after both commits report success. Existing two-commit storage
remains, not a filesystem write-then-rename or atomic transaction.

Important boundary: Android's actual commit implementation can update in-process memory
before reporting a disk-write failure. This test double intentionally fails BEFORE that
point; it cannot prove old bytes survive every real failure or rollback preference memory.
It does not emulate write-then-throw, ENOSPC, power loss, concurrent writers, or whole-world
transactional deserialization. The real filesystem durability/fault gate remains open.
R03/#990 remain partial. Main-save interrupted writes and privacy UI/deletion acceptance
still require evidence, not additional codec hardening by default.

## Main-save recovery extension — missing primary key fixed

CI https://github.com/djassemb00/LOTM/actions/runs/47498776556 at
`41e34a0c27476e89d8b2d7ab543047ecc776657c` passed on API29 and API35:
nine regular Android methods per API, the ordered three-process protocol, and
JVM/coverage/build. The XML minimum is now nine executed/non-skipped cases.

`loadFromPrefs` previously returned immediately when game_state_json was absent,
even with a valid game_state_json_tmp. It now distinguishes both-absent (no save)
from missing-primary-with-stage (verify stage via the existing recovery path).
No change to checksums, format or legacy compatibility; no promotion/rewrite of the
recovered staging bytes and no new transaction guarantee.

AndroidMainSaveRecoveryTest persists synthetic layouts through real Android preferences:

- Missing main plus a valid staged envelope loads the saved credits, increments the
  recovery counter and reports recovered-from-tmp without corrupt-load status.
- Corrupt main plus valid stage recovers; a valid main wins over a different valid stage
  and does not increment the recovery counter.
- Both malformed, or absent main plus malformed stage, reject with a corrupt-load count,
  preserve sentinel credits and leave the stored malformed bytes/key presence unchanged.

These tests verify selected credits/status/counters, not whole-world transactional
rollback. Layouts are deliberately staged in-process after successful commits; they do
not reproduce an interrupted commit, real disk fault, full storage, power loss or a
main-save process-death restore. The separate cross-process test still covers slot1 and
consent, not the main-save path. Well-formed but semantically incompatible main payloads
can still fail deserialization after mutation; this patch does not fix that known limit.
R03 and #990 remain partial. Next bounded step: controlled write-failure evidence,
clearly separated from physical disk durability and accompanied by counter/order checks.

## Forced-stop process protocol — passing R03/R04 evidence

CI https://github.com/djassemb00/LOTM/actions/runs/47492170845 at
`e65dece` passed on API29 and API35, alongside six regular foundation methods
per API and JVM/coverage/build. AndroidProcessPersistenceTest is intentionally
assumption-skipped in the unordered Gradle suite; the host script explicitly runs
its single method three times with ordered phase arguments. This is not three extra
independent features or a passing skipped test.

The protocol installs APKs once before seed (AGP's connected test cleanup had removed
the runner in the initial attempts), then performs no reinstall or data clear between
phases. Each phase is preceded by `am force-stop` and a check that the target PID is
absent. The next invocation asserts a different PID plus the same per-run random token
and prior phase marker from committed Android preferences:

1. Seed slot1 with314159 credits and enable diagnostics consent.
2. In a new process load slot1/credits, verify consent persisted, then disable it.
3. In another new process load slot1/credits again, verify consent remains disabled
   and crash preferences are empty; clean test-owned slot/marker data.

Each phase must emit both `OK (1 test)` and an explicit protocol-success marker;
Android's shell exit code alone is insufficient. Output for each phase and success.txt
are uploaded under the existing per-API foundation artifacts, process-persistence/.
Previous runs47490487521/47491383723 failed harness setup (missing instrumentation
package), not proven application persistence failures; they are not passing evidence.

Limits: this is process replacement AFTER successful synchronous commits and normal
instrumentation completion, not termination mid-write, power loss, OS low-memory kill
while an Activity is running, failed commits, full-disk recovery, main-save migration,
full-world equality, UI consent or secure deletion. It proves slot1/credits and stored
consent across forced stops in this protocol. The process test does not launch an
Activity, so Activity-driven autosave interference is not exercised. R03/R04 remain
open/partial; no further workstream is closed.

## Latest extension — R03/R04 Android storage and privacy evidence

Successful CI: https://github.com/djassemb00/LOTM/actions/runs/47486372563
Tested commit: `9fb40b6cfc6ad2d79b67375b9db5ca98d5a2e5dc`.
Six Android test methods passed on each of API29 and API35, with the XML evidence
minimum raised to six; JVM/coverage/build also passed. Same emulator configurations
and artifact names as below. No runtime storage/privacy code changed in this batch.

Added real Android SharedPreferences cases:

- After a successful slot write warms the engine cache, replace slot_1 with a malformed
  envelope via commit. Load rejects it and preserves sentinel credits instead of using
  the cached good snapshot. Restoring original persisted bytes allows a successful load.
- With consent enabled and a fixed clock, a valid category just inside retention survives;
  exact retention boundary, zero/future timestamps, legacy thread field, wrong category
  field type and wrong timestamp type clear all owned crash preferences.
- Disabling diagnostics clears all owned crash preference keys but preserves exact slot
  payload bytes and the slot remains loadable with the saved credits.

Bounds: corruption rejection asserts credits, not a deep whole-world equality check.
The test deliberately corrupts preferences in-process; it does not simulate filesystem
corruption, full disk, a failed SharedPreferences commit, abrupt process death or a
power loss. A new engine/context is not a new Android process. Preference clear is not
forensic secure erasure of flash, OS backups or Logcat. No UI consent/accessibility or
production fatal-handler invocation is established. R03 and R04 remain open/partial.

Next R03 evidence: Android legacy/main-save recovery and process-death durability with
an explicit test protocol; keep failed-commit injection distinct from actual disk faults.
Next R04 evidence: consent UI/restart behavior and a full deletion inventory/semantics,
including game-save diagnostics and backup policy. Do not equate opt-out with delete-all.

## Current result — foundation passes on two emulator APIs

Successful CI: https://github.com/djassemb00/LOTM/actions/runs/47484407413

- Tested runtime/test commit: `9fc9f215fb3757177372f7201538b6ec1a017b27`.
- API29 emulator job145562589280 and API35 emulator job145562589274 both passed,
  including connectedDebugAndroidTest and the actual non-skipped testcase evidence check.
- Three foundation test methods run per API: preferences/diagnostic clear, slot storage
  across fresh engines, and activity pause/resume/recreation. JVM/coverage/build also passed.
- Both use google_apis/x86_64 Pixel2/software graphics/KVM, not physical GPUs/devices.

The failing launch was an ActivityScenario lifecycle-matching regression introduced by
replacing the activity Intent with a component-only Intent. Fixed launcher metadata now
retains constant ACTION_MAIN/CATEGORY_LAUNCHER while still discarding external data,
ClipData, extras and grants. The test asserts this identity and empty payload, then
exercises lifecycle transitions. No timeout increase, test skip or renderer bypass was
used. Previous sampled native-render frames did NOT establish a GPU deadlock.

R02's bounded emulator foundation is established. Physical-device/input/render/performance,
process-death, failed Android commit and full release acceptance remain open gates.
Artifacts: SpaceOdyssey3D-android-foundation-api29 and -api35, with finite retention.
The evidence below is historical failure/reproduction context, superseded by this result.

## Historical failure evidence, not the current result

Executed CI: https://github.com/djassemb00/LOTM/actions/runs/47453069112

- Tested commit: `077183e533a249d8a3ba2d517b5a52ef83f3750e`.
- JVM/build job145459525700: successful (includes Debug JVM, coverage, release security
  filter/assembly, Debug APK). This does not override the failed emulator job.
- Android API29 google_apis x86_64 Pixel2/software graphics/KVM job145459526117:
  **failed**, with an actual AndroidJUnit4 failure, not just compilation or setup.
- Reported failing case: `mainActivityCanPauseResumeAndRecreate`, about48 seconds.
  ActivityScenario launch timed out while its last observed transition was PRE_ON_CREATE.
- Captured main-thread stack at timeout begins:

```text
android.graphics.HardwareRenderer.nSyncAndDrawFrame(Native Method)
android.graphics.HardwareRenderer.syncAndDrawFrame(HardwareRenderer.java:422)
android.view.ThreadedRenderer.draw(ThreadedRenderer.java:670)
android.view.ViewRootImpl.draw(ViewRootImpl.java:3610)
android.view.ViewRootImpl.performDraw(ViewRootImpl.java:3418)
```

This identifies where the thread was sampled, NOT the root cause, a proven deadlock,
proof of a black screen or a physical-device failure. Do not generalize to all GPUs/APIs.
Do not infer the other cases' full results from a JVM build: inspect raw Android XML.
The artifact `SpaceOdyssey3D-android-foundation-api29` retains XML/HTML, Gradle log and
logcat when generated; GitHub retention is finite. In this workspace GitHub blob/log
redirect downloads failed, so failure details were retrieved from check annotations:
`repos/djassemb00/LOTM/check-runs/145459526117/annotations`.

## What changed

- Actual androidTest dependencies and three AndroidJUnit4 cases for real preference
  opt-in/disable cleanup, separate-engine slot persistence and activity lifecycle.
- Independent emulator job; Gradle exit status and test failures are not ignored.
- Required post-success check for at least three executed/non-skipped test records.
- Failure evidence upload plus escaped/bounded annotations for Gradle, runtime and JUnit.
- Main-thread stack captured only by the test after failed activity launch.

No lifecycle test is skipped/disabled, timeout is not raised to force a green result,
and runtime graphics code is unchanged. R02 remains **in progress / blocked by launch
failure**, and that historical workflow was not fully green. Debug artifact publication in the other
job still occurs independently; it is not release approval.

## Historical investigation plan (launch issue now resolved)

1. Preserve this exact failing environment/command as the reproduction baseline.
2. Compare the launch on a second emulator API/graphics configuration without removing
   the original regression case; collect all thread stacks/frame progress, not a single
   main-thread snapshot, to distinguish expensive drawing from blocking.
3. Isolate HUD/HWUI versus GLSurfaceView synchronization in a diagnostic test build;
   do not disable rendering in the shipped application just to pass a foundation test.
4. Fix an identified cause and rerun the original lifecycle case, then the complete
   three-case suite with XML evidence. Only then update R02 completion status.

This is foundation evidence, not process-death/commit-failure, screenshot golden,
performance, soak, full acceptance, real-device matrix or privacy/legal sign-off.
