# Synthetic migration contract fixtures

These minimal JSON documents are hand-authored test inputs, NOT historical exports
from a released APK or player device. They exercise SaveSchemaMigrations only; they
are not complete saves and do not demonstrate Android SharedPreferences/backup restore.

| File | Expected contract |
|---|---|
| ../save_v1.json | Existing v1 fixture: rename cr/lvl/day, drop haxx |
| v2.json | Keep credits, migrate lvl/day |
| v3.json | Keep credits/level, migrate day |
| conflicting_v1.json | Canonical credits/level/sciCampaignDay win over legacy aliases |
| current_v20.json | No version steps, preserve known scalar values/language |
| future_v99.json | Block downgrade, preserve unknown future fields unchanged |

Tests also check that accepted migrations are idempotent and do not mutate input.
This is selected-field compatibility, not all-key schema coverage or a file-format
promise across every historical release. Add anonymized real-release exports only
with provenance/consent and no personal data; none are provided by this directory.
