# بوابات مراجعة الإصدار / Security & privacy release review

Priorities, cross-review grouping and closure criteria are consolidated in
[RELEASE_FINISH_PLAN.md](RELEASE_FINISH_PLAN.md). This checklist remains evidence detail,
not an additional independent count of remaining tasks.

## Status

تصنيف القسم12 مكتمل؛ الاعتماد الأمني/القانوني غير مكتمل. هذه قائمة تحقق للتنفيذ
والأدلة المطلوبة، وليست شهادة أو إقراراً بأن العناصر أدناه ناجحة.

Section 12's 25 findings are classified, not all resolved: 3 fixed, 6 claim corrections,
9 partial, 3 documented design choices/guidance and 4 outstanding debts. Source/JVM tests
and successful unsigned release assembly do not establish store or security approval.

## Required evidence before broader readiness claims

- [ ] **Consent on device (#966/#969):** first install is off; enable/restart/disable,
  failed SharedPreferences commit, process death and restore leave controls consistent.
  Record Android version/device, exact build SHA and expected/observed state. Current
  setters do not expose commit success to the UI; this remains a failure-mode review.
- [ ] **Fatal handling (#968/#971):** opt-out writes no app-owned record; opt-in writes
  only allowlisted category/time; legacy malformed/expired records are purged. Verify
  previous Android handler delegation on real crashes, including low-memory failures.
- [ ] **Logging (#968):** inspect a non-debuggable release's actual logcat with consent
  off/on and inspect retained ring contents. Inventory direct/third-party/OS logging.
  Debug detail is intentional and must not be sold as equivalent to release privacy.
- [ ] **External entry (#954):** explicit cold/singleTop launches with extras, data,
  ClipData and unusual parcelables do not import state, toggle consent/debug or route
  URLs. Examine the *merged* release manifest, not just the checked-in source manifest.
- [ ] **Backup/restore (#952/#953):** pre-Android12 backup plus Android12+ cloud/device
  transfer include only the two progress stores and exclude consent/fatal records.
  Test actual restore behavior across supported devices; this is not backup erasure.
- [ ] **Full erasure (#970):** define a user-confirmed local wipe spanning progress,
  slots and preferences, handle failed writes and reload/process restart; document
  what cannot be erased (older copies/OS backups/system logs). No complete flow exists.
- [ ] **Inputs (#956):** enumerate remaining names/chat/goals/emblems and save imports,
  define per-field rules, then test rejection before mutation and Arabic/Unicode UX.
  Current checks do not cover all fields, moderation, confusables or hostile save files.
- [ ] **Threat model (#959/#960/#962):** do not market public checksums/local boards as
  anti-cheat, authentication or encryption. Define any future server/secret management
  separately. Current saves are editable and legacy raw payloads remain accepted.
- [ ] **Retention (#971):** define progress/slot lifetime and deletion scope. Fatal
  expiry runs at launch/read, not while closed; engine reasons are session-local, not
  a timed archive. Document these distinctions in any final policy.
- [ ] **Legal/store (#963/#974):** accountable human review of privacy policy, Data
  safety answers, audience/children decisions and actual distributed configuration.
  No analytics/upload backend is configured now; re-review whenever that changes.
- [ ] **Licenses (#975):** close THIRD_PARTY_REVIEW.md evidence and notices gaps,
  including transitive libraries, CC-BY attribution and asset-specific source rights.

## Existing checks and their limits

CI runs Debug JVM tests, the release-specific SecurityReleaseTest, release assembly/lint,
source manifest/backup contract tests and credit coverage checks. The release test filter
is not a complete release-flavor test suite. Provenance artifacts record resolved runtime
dependencies and asset hashes, not license clearance or vulnerability scanning.

For each unchecked gate, attach reproducible steps, exact SHA, environment and observed
results with sensitive test data removed. Leave it unchecked when evidence is absent;
never infer completion from a green APK build. See ISSUES_1000.md for per-item status,
ARCHITECTURE.md for implementation passes, and SECURITY_AND_DATA.md for user guidance.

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

### R04 privacy commit failure — implemented, bounded Android evidence

CI47550266405 at55e98b6 passed22 regular Android methods per API29/35, two extra
mandatory bilingual menu rounds, process persistence and JVM/build. Consent/clear APIs
return failures; runtime gates stay off for the session after a failed change, even if
preferences changed; opt-out still attempts deletion. Dialog warns of unconfirmed
storage/deletion and restart limits. Five controlled fault cases pass; actual disk
failure, durable rollback, fatal-handler races and the injected-failure Toast UI path
remain unproven. See ANDROID_FOUNDATION_STATUS.md and DATA_DELETION_INVENTORY.md.
R04 stays partial; no additional release workstream closes.
