# جرد الحذف والاحتفاظ / Deletion and retention inventory

## Scope

Source-based inventory of current app-owned persistence (main sources, not androidTest
artifacts). This is not a forensic erasure, OS backup restore or legal compliance audit.
Source entry points: SpaceOdysseyApp, SaveManager, OverlayDialogs.showLocalPrivacy,
MainActivity.onCreate/saveProgress, backup_rules.xml and data_extraction_rules.xml.

| Store / data | Current behavior | Diagnostics opt-out | Android backup allowlist |
|---|---|---|---|
| `lotm_privacy` / `local_diagnostics_v1` | Local consent, default false; synchronous commit requested | Writes false; preference file is not deleted | Not included |
| `lotm_crash` / `last_stack`, `last_at`, legacy `last_thread` | Current writer stores only fixed fatal category/time; invalid/expired/legacy records purged on launch/read | Clears this preference store | Not included |
| Engine session `player.crashLogs` and diagnostic counters | Reasons bounded, not personally redacted; current progress serialization excludes reason entries, load clears them | Production dialog clears current session diagnostic entries | Session memory is not a file; old saves can still contain historical fields |
| `space_odyssey_save_v2` / `game_state_json`, staging key | Main progress/settings, integrity envelope; no encryption; checksums not authentication | Requests a new save through Activity callback; does NOT delete progress or guarantee historical copies are overwritten | Included |
| `space_odyssey_slots_v1` / slot, autosave, restore, prototype cloud payload keys | Separate progress snapshots; not a remote service | NOT cleared; original bytes deliberately preserved by tests | Included |
| Android Logcat, crash dialogs/tombstones and system-managed data | OS controls these; Debug may log development details | No promise of clearing OS records | Outside application backup-rule control |
| OS/cloud/device-transfer backups or user-made copies | Platform/user-controlled copies; current allowlist includes both progress stores | No deletion request for those copies | OEM/version/account behavior must be tested separately |

## Important operation boundaries

- «تعطيل وحذف السجلات» means disable optional local diagnostics and clear CURRENT owned
  diagnostic records. It is not delete-all, delete-slots or erase-backups.
- `SaveManager.clearPrefs` clears only the main progress preference file and now returns
  commit success. New Game asks for confirmation and explains exclusions. MainActivity
  aborts reset if clear fails; after successful clear it resets the engine and reports
  the new-save result. Failure may occur after state changed: no atomic rollback is
  promised. Slot store/privacy/OS backups are not cleared. New Game is not delete-all.
- Preference clear/commit is not secure flash erasure. Old OS backups, other snapshots,
  filesystem recovery and OS logs are not covered.
- Consent setter and fatal-clear APIs now return commit success. Failed consent changes
  keep runtime collection off for the session; failed opt-out still attempts fatal clear.
  The dialog warns when storage/deletion cannot be confirmed and asks to check after
  restart. A failed disk commit may leave an old on-disk preference that resurfaces on
  restart; the session latch is not durable rollback. Real disk-failure and failure-toast
  UI execution remain unproven. Read-back alone is not disk durability evidence.
- Android app-data settings can manage local application storage, but this project does
  not promise deletion of off-device copies or all OS-owned diagnostic records.

## Evidence and remaining R04 gates

- CI47546434619 at ee9a7e4 passed API29/35:17 regular methods per API, plus two mandatory
  extra rounds of the bilingual real-menu journey, followed by the three-process protocol.
- Existing methods verify current fatal-record cleanup, retention/type rejection, slot
  bytes/loadability preserved on opt-out, real Activity callback persistence and opt-out
  across process replacement. Tests use isolated test app data, never real user data.
- The extra rounds are not failure retries: every round must pass. They use the same APKs
  and emulator boot, with forced process stops between rounds. This is bounded repetition,
  not a statistical flake rate, soak, independent-device run or physical GPU acceptance.
- Still open: owner approval of supported deletion semantics, injected-failure toast UI execution,
  actual backup/restore matrix, old-release data fixtures, first-use immersive prompt,
  TalkBack/large-text/layout/device acceptance, retention including app-unused periods,
  and legal/store review. No additional release workstream is closed by this inventory.

## العربية المختصرة

التعطيل يمسح تشخيصات الجلسة وسجل العطل المحلي الحالي، ولا يمسح تقدم اللعبة أو الخانات
أو نسخ Android أو سجلات النظام. «لعبة جديدة» ليست «حذف كل البيانات». نجاح القراءة بعد
التعطيل لا يثبت محواً جنائياً للذاكرة أو حذف نسخ خارج التطبيق. جرد الملفات وحدود الأوامر
أعلاه أساس للمراجعة، وليس اعتماداً قانونياً أو إغلاقاً لمسار R04.

## Controlled privacy failure evidence update

CI47550266405 at55e98b6 passed22 regular Android methods per API29/35 plus both
mandatory extra bilingual menu rounds, the process protocol and JVM/build. Five new
methods inject false/throw before consent commit, false before deletion, and reported
failure AFTER a successful delegate commit (deliberately updates real preferences).
They assert false result, runtime gates off, deletion attempted despite consent-write
failure, unsuccessful deletion not reported as successful, and explicit retry enabling.
This is NOT a failed-disk/cache-only simulation, actual fatal-handler race test, durable
opt-out after failed write, or direct execution of the UI failure Toast. No release
workstream is closed by this update.

New Game evidence: CI47581305268 at9501748 passed27 Android methods per API29/35,
including controlled main-clear failures, store isolation and bilingual confirmation
callback/error paths. The dialog tests do not execute a complete real-Activity reset
journey or prove whole-world reset correctness. See RELEASE_ACTION_ACCEPTANCE.md.
