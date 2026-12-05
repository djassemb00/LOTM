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
- `SaveManager.clearPrefs` clears only the main progress preference file. The pause-menu
  new-game callback uses it, resets the engine and saves again; it does not clear the slot
  store or privacy preference. Do not describe New Game as deletion of all app data.
- Preference clear/commit is not secure flash erasure. Old OS backups, other snapshots,
  filesystem recovery and OS logs are not covered.
- The consent setter/clear APIs currently do not return commit success to the UI; actual
  disk-failure handling for privacy preferences remains an open gap. Read-back in a test
  is not proof against a disk failure after an in-memory preference update.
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
- Still open: owner approval of supported deletion semantics, privacy commit-failure UI,
  actual backup/restore matrix, old-release data fixtures, first-use immersive prompt,
  TalkBack/large-text/layout/device acceptance, retention including app-unused periods,
  and legal/store review. No additional release workstream is closed by this inventory.

## العربية المختصرة

التعطيل يمسح تشخيصات الجلسة وسجل العطل المحلي الحالي، ولا يمسح تقدم اللعبة أو الخانات
أو نسخ Android أو سجلات النظام. «لعبة جديدة» ليست «حذف كل البيانات». نجاح القراءة بعد
التعطيل لا يثبت محواً جنائياً للذاكرة أو حذف نسخ خارج التطبيق. جرد الملفات وحدود الأوامر
أعلاه أساس للمراجعة، وليس اعتماداً قانونياً أو إغلاقاً لمسار R04.
