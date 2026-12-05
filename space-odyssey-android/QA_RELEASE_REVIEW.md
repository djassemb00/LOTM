# QA release review — unchecked evidence gates

Priorities, cross-review grouping and closure criteria are consolidated in
[RELEASE_FINISH_PLAN.md](RELEASE_FINISH_PLAN.md). This checklist remains evidence detail,
not an additional independent count of remaining tasks.

## Status / الحالة

Section13's 25 findings are classified: 1 fixed, 6 claim corrections, 10 partial,
3 documented and 5 outstanding debts (updated after the emulator foundation). This is not release acceptance. The original
1000-item list is a finding/feature ledger, not a demonstrated UI acceptance suite.

اكتمال تصنيف السجل لا يعني أن كل ميزة متاحة أو مختبرة. نجاحCI يثبت الخطوات
المعلنة فيه فقط، وليس تشغيل جهاز أو اعتماد أداء أو سلامة حفظ تحت كل ظروف الفشل.

## Required independent evidence

- [ ] **Device instrumentation (#976):** three foundation tests now pass on API29/35
  emulators (CI47484407413); ANDROID_FOUNDATION_STATUS.md retains the resolved launch
  regression. Broader device/lifecycle/consent-failure coverage and retention still need review. Declaring a test runner
  alone is insufficient. Include lifecycle/pause/resume and independent consent prefs.
- [ ] **Rendered output (#978/#979):** define deterministic scene/camera/assets,
  black-screen detection and golden comparisons with documented tolerances across
  target GPUs/resolutions. Source shader checks and generated geometry are not pixels.
- [ ] **Performance (#980/#981):** actual startup/frame benchmarks on identified
  hardware/build/flavor with warmup, sample counts and methodology, not in-game labels.
- [ ] **Soak (#982–#985):** execute representative workloads for actual measured hours,
  track elapsed monotonic time, frames, numeric invariants, memory, resources, thermal
  conditions and interruptions. Target duration is not elapsed work or leak evidence.
- [ ] **Coverage regression (#992):** preserve a reviewed baseline from the report's
  exact scope, agree a meaningful no-regression policy and review denominator/exclusion
  changes. Current JaCoCo evidence sanity checks are not a percentage threshold.
- [ ] **Behavioral matrix (#986–#988):** enumerate subsystems and high-risk contracts,
  map assertions to behaviors, identify untested paths and replace call-only checks.
  Neither method counts nor line coverage establish quality or feature completeness.
- [ ] **All transaction boundaries (#989):** extend invalid/overflow tests beyond
  donation/stocks, including shared P&L accumulation and imported counters. Current
  currency and several counters remain Int; no blanket overflow safety is claimed.
- [ ] **Save failure/restore (#990/#991):** real Android commit failure, process death,
  partial external writes, device-level autosave/restore-point and schema write recovery, failures during
  deserializeState, and representative anonymized real-release fixtures. Injected map/
  sink tests and synthetic migration fixtures do not substitute for device evidence.
- [ ] **Generation (#997/#998):** define larger reproducible seed/property campaigns,
  collision expectations, orbit validity and any cross-version compatibility promises.
  Existing selected-field determinism tests are a bounded sample on the same runtime.
- [ ] **Touch dispatch (#999):** send actual multi-pointer MotionEvents through HUD hit
  regions, reorder IDs/indices, cancel/focus loss/detach and same-button multi-finger
  sequences. Tracker and engine reset JVM tests are not Android dispatch validation.
- [ ] **Acceptance (#1000):** agree supported features, navigation paths, expected
  behavior and accessible/AR/EN flows; execute and retain results. Do not assume every
  item in the original 1000-item ledger is implemented or reachable.

For each gate record exact commit/build SHA, commands, environment/device/OS, expected
and observed results, report locations and limitations. Keep gates unchecked without
those artifacts. No device execution is claimed by this document.

## Existing repeatable evidence

See TESTING.md for JVM/coverage/Python commands. CI executes Debug JVM tests and a
release security-only test filter, assembles unsigned release with lint, builds Debug,
and uploads test evidence/provenance artifacts with finite retention. XML summaries
count actual cases; JaCoCo summaries report actual covered/total lines for Debug main
classes. verify_project.py is a source heuristic checker, not a Kotlin type checker.

This workspace has no Gradle/kotlinc executable on PATH and lacks a complete runnable
Gradle wrapper; compilation here is not established. Do not infer compile success from
Python checks. Local SDK/toolchain setup is separate from repository test coverage.

Security/privacy/legal gates remain in SECURITY_RELEASE_REVIEW.md and
THIRD_PARTY_REVIEW.md; passing QA checks does not close those reviews.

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

### R01 user scope decision — not closure

User selected limited APK testing, a general non-child-directed audience, and support
for ALL visible features as the target (not local-core-only). RELEASE_SCOPE_AND_ACCEPTANCE.md
records16 Activity entry families, required behavioral contracts and explicit network/
export blockers; release_surface_inventory.json tracks20 show declarations without
claiming feature completeness. Three Python tests detect drift/missing mappings/scope
changes, not runtime acceptance. Devices and per-control cases remain open; R01 is not closed.
