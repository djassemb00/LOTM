# Space Odyssey — Architecture & Decomposition Plan

This document exists because item **#100** of `ISSUES_1000.md` asked for a written
plan to break up `GameEngine`, and item **#98** noted that contributors had no
architectural guide at all. It is deliberately specific: every claim below is a
number you can re-measure with `grep`, not a slogan.

## 1. What exists today

| File | Lines | Public functions | Responsibility (nominal) |
|---|---:|---:|---|
| `game/GameEngine.kt` | ~22,300 | 762 | simulation, economy, combat, story, audio glue, UI glue, save glue |
| `game/GameModels.kt` | ~7,400 | 402 | every data class in the game, including `PlayerState` (1,978 mutable fields) |
| `ui/OverlayDialogs.kt` | ~6,000 | 91 | every modal dialog |
| `game/SaveManager.kt` | ~4,600 | 58 | save schema, 704 keys written by hand |
| `game/GalaxyGenerator.kt` | ~3,800 | 61 | procedural galaxy |
| `engine/SpaceRenderer.kt` | ~3,250 | 44 | the entire render pipeline |
| `ui/GameHudView.kt` | ~1,800 | 63 | the entire HUD, 55 `RectF` hit boxes |

`GameEngine` is one class holding one `stateLock`, and `update()` runs twenty
numbered sections in a fixed order. That ordering *is* the architecture today:
`updateSection9Economy` must run after `updateSection8Systems` because it reads
what section 8 wrote. Nothing enforces it, and nothing documents it.

## 2. Target structure

```
game/
  sim/          SimulationCore      — fixed-step physics, no Android imports
  world/        WorldState          — systems, entities, spatial index
  economy/      EconomySystem       — prices, contracts, reputation
  combat/       CombatSystem        — weapons, damage, AI
  progression/  ProgressionSystem   — xp, ranks, unlocks
  narrative/    StorySystem         — chapters, decisions, contracts
  persistence/  SaveStore           — schema + migrations, one key registry
ui/             HudRenderer, DialogHost, InputRouter
```

The rule that makes the split real rather than cosmetic: **a `sim/` or `world/`
file may not import `android.*`**. That is checkable in CI in one line and it is
what currently prevents the simulation from being unit-tested on the JVM.

## 3. Decomposition order (why this order)

1. **`persistence/SaveStore`** — highest value per hour. The save path has 704
   hand-written keys and no migration registry (#30, #31); extracting it first
   gives a single place to add atomic writes and schema versions, which is also
   the fix for section 8 (701–800).
2. **`sim/FixedStep`** — already started: `FramePolicy` (engine/) owns every timing
   constant, and `stepFixedPhysics` now issues real sub-steps.
3. **`economy/`** — `updateSection9Economy` is 1,374 lines with no external
   dependencies beyond `StarSystem` and `PlayerState`; it can move as one block.
4. **`combat/`** — depends on the spatial index and on `world/` entities.
5. **`HudSnapshot` split** — 218 constructor parameters against a 255 JVM ceiling.
   Each section's HUD group becomes its own `XxxHudSnapshot`, passed by reference.
   This is already the pattern for §15–§20; the remaining sections still inline.
6. **`GameEngine` shell** — after the above, what remains is a coordinator under
   ~2,000 lines, which is the point at which the "one lock for everything" rule
   (#3, #4) can be replaced by per-system locks.

## 4. Non-negotiables during the move

- CI must stay green after every step; the workflow builds the APK on each push.
- No step may change gameplay balance. Behaviour-preserving moves only, verified
  by the existing `GalaxyAndGameTest` suite plus the new `ArchitectureTest`.
- Save compatibility: the key registry is the migration path. Renaming a key
  without a registry entry breaks existing players (#32).

## 5. Measured documentation status

`DocIndex` (game/DocIndex.kt) holds the inventory used by the in-game docs report.
It reports real counts, and `kdocReport()` no longer invents them — the previous
version claimed 1412 documented symbols out of 1284 public ones, i.e. 110%.

## 6. Known guardrails

- `FramePolicy` is the only place a `dt` may be clamped (#23).
- `EngineLog` is the only place a log line may be written (#84, #85).
- `GameEventBus` is the only way the HUD learns about a discrete change (#24).
- `WorkScheduler` is the only place work may leave the render thread (#49–#52).
- `DesignConstants` is the only place a balance number may live (#18, #19).

## §2 additions (physics, navigation, simulation)

Three new files carry the physical model that used to be scattered literals:

| File | Responsibility |
|---|---|
| `engine/PhysicsModel.kt` | unit policy, constants, swept collision, ram impulse, atmosphere, radiation, g-force, gravity assist |
| `game/NavigationSystem.kt` | jump validation and fuel, transit cooldowns, autopilot alignment, supercruise ceiling, safe approach, input-safety helpers |
| `PHYSICS_MODEL.md` | the written model itself — every constant, every game-design exception |

`PhysicsModel` imports nothing from `android.*`, so the entire flight model runs under
plain JVM unit tests (`PhysicsTest.kt`, 53 tests). Platform state flows in through
`GameEngine.updateDeviceState` / `updateGyroHealth` / `hapticSink`, and never the other
way, which keeps the simulation testable and the Activity thin.

## §3 additions (rendering and visual performance)

| File | Responsibility |
|---|---|
| `engine/RenderStats.kt` | measured draw calls / triangles, `glGetError` checking, `GraphicsPolicy`, `FrameTimeline` |
| `ui/HudTextCache.kt` | bounded string cache, locale-independent numbers, ellipsis fitting, RTL detection, legibility floor |

The renderer is the only component allowed to publish draw statistics: `SpaceRenderer`
calls `RenderStats.beginFrame()` before submission and `engine.publishRenderFrame(...)`
afterwards, so `perfTelemetry.drawCalls` and `perfTelemetry.triangles` can no longer be
written by a model. Anything that wants an estimate keeps its own field
(`lodEstimatedTriangles`), which is what the diagnostics panel labels as an estimate.

## §4 additions (economy, trade and contracts)

| File | Responsibility |
|---|---|
| `game/EconomyModel.kt` | `MarketModel`: mid/bid/ask pricing from stock, liquidity, region and rarity; market impact; restock; mission grade and payout; loan terms; quote confidence; escrow verdicts; instalments; discovery value and ids; credit saturation |
| `game/GameEngine.kt` (`marketPrice`) | the only caller that turns a station's live book into a quote — the UI never computes a price |
| `game/GameEngine.kt` (`buyResource` / `sellResource`) | pre-check via `MarketModel.purchaseCheck`, then impact, commission, ledger and daily allowance |
| `game/GameEngine.kt` (`gradeMission` / `failMission`) | grade derived from accuracy, time and damage; payout from difficulty and system danger; failure is a recorded state |

The economy is deliberately one-directional: `MarketModel` is pure (only `kotlin.math`
and `PhysicsModel` constants), so every pricing rule is asserted in plain JVM tests
(`EconomyTest.kt`, 44 tests) without an Android runtime. `GameEngine` owns the mutable
book — station stock, demand, price history, vault, the player's trade ledger — and
`MarketModel` only reads the numbers it is handed.

Two honesty constraints are worth stating, because §4 is where games usually lie:

* **No server.** `MarketModel.authoritativeValue` returns `Authority.NONE` with a null
  remote figure. Credit values are local truth; nothing in the code claims otherwise.
* **No peer market.** Every trade settles against a station's book. There is no
  player-to-player order book (#312), and the ledger records station trades only.

Credits are `Long` on `PlayerState` and every mutation goes through `safeAdd` /
`safeMultiply`, which saturate at `MAX_CREDITS` instead of wrapping negative.

## §5 additions (combat balance and difficulty)

| File | Responsibility |
|---|---|
| `game/CombatModel.kt` | `MarketModel`'s counterpart for combat: difficulty curve, elite roll, doctrine table, AI state selection, aspect/subsystem damage, heat and power, threat ranking, radar contacts, missile magazines and point defence, duel/arena adjudication, crew risk, lock verdicts, no-fire zones, accessibility warnings, and the balance sheet |
| `game/GameModels.kt` (`EnemyAiState`, `CombatDoctrine`) | the seven combat states and the per-ship doctrine that drives them |
| `game/GalaxyGenerator.kt` (`generateLocalPirates`) | the spawner is the consumer of the curve — level, elite chance, opponent cap, stats, reward, doctrine |
| `game/GameEngine.kt` (enemy loop) | runs the state machine, spends enemy heat, applies aspect damage and fires from a finite salvo |
| `game/GameEngine.kt` (`resolveDuelRound`, `playArenaRound`) | rounds are adjudicated from skill and ship state, not accepted from the caller |

The governing rule for this section was that a balance number which nothing reads is
not a mechanic. §5 therefore always pairs a constant with its consumer: the level
curve feeds the spawner, the doctrine feeds the fire interval and the preferred range,
the power split feeds damage, the heat channel feeds whether the enemy may fire, and
the missile salvo feeds point defence.

Two deliberate limits are documented rather than hidden:

* **No capital-ship combat model.** A dreadnought is a large, heavy enemy with its own
  doctrine; it is not an independently simulated multi-crew platform (#417–#421).
* **No crew evacuation minigame.** Crew loss is caused by hull damage, is bounded by
  escape pods and a med bay, and picks its victim fairly — but there is no evacuation
  sequence (#430).

`CombatModel` imports only `kotlin.math` and `Vec3d`, so all of the above is asserted
in `CombatTest.kt` (44 tests) on a plain JVM.
## §6 additions (interface and user experience)

| File | Responsibility |
|---|---|
| `game/UiModel.kt` | navigation index and search, HUD layout as a value (pin/reorder/scale/preview), the dialog contract, dp touch geometry, input bindings and analog triggers, device classes, locale switching plans, lifecycle checklists, onboarding, clock/date, motion and glow preferences |
| `MainActivity.kt` | real `WindowInsets` drive the HUD offsets, `onConfigurationChanged` rebuilds the interface, `onPause` pauses the world, `onDestroy` closes GL, gyro and audio |
| `audio/SoundEngine.kt` (`release`) | the shutdown path that never existed: stop and release every live `AudioTrack` |

The interface is treated as data wherever it can be. A HUD is a `List<HudElement>`,
a control scheme is a `List<ControlBinding>`, a locale change is a `LanguagePlan`, and a
dialog has exactly four outcomes — `APPLIED`, `NO_CHANGES`, `CANCELLED`, and
`DISMISSED`, the last of which exists so an interrupting phone call cannot silently
discard an edit. That is what makes this section testable without a device
(`UiTest.kt`, 42 tests).

What this section does **not** claim:

* **No usability session has been run with real players (#600).** `UiModel` makes the
  interface inspectable and states its own limitation in `usabilityValidationStatus()`.
* **No hardware enumeration for controllers (#533).** Input is routed through one
  abstraction so a device that reports itself can drive it; nothing discovers devices.
* **No share/export/report surfaces (#585–#592).** Those need platform intents that have
  not been built.

Three genuine defects were found while writing this section, all of which had been
invisible because the code looked finished: `applySafeInsets` was never called from the
platform's insets, a locale change left cached HUD strings in the old language, and
`SoundEngine` had no way to close the tracks it opened.

## §7 additions (content, story and discovery)

| File | Responsibility |
|---|---|
| `game/NarrativeModel.kt` | the written material: three acts over the 21 chapters, eight bilingual codex entries, six seed-gated discoveries, four station stories, GalNet copy generated from system state, derelict logs, monument responses, five learnable glyphs, two riddles with clue chains, the rival's five stages, death and IRONMAN copy, the dated journal, the JSON content schema and the roadmap |
| `game/GameEngine.kt` (§7 block) | the verbs that reach that material: `currentActReport`, `readCodexEntry`, `planetDiscoveries`, `contactBiology`, `hailDerelict`, `scanMonument`, `stationStoryReport`, `galnetReport`, `publishPlayerColumn`, `learnGlyph`, `attemptRiddle`, `meetRival`, `factionReactionFor`, `deathSceneReport`, `ironmanEpilogueReport`, `journalReport`, `narrativeRoadmapReport` |
| `game/GameEngine.kt` (`discoverCodexEntry`) | a discovery now unlocks and returns the *page*, not a counter increment |
| `game/GameEngine.kt` (`handleProgressionDeath`, `ensureSection14Story`) | the real death path narrates and recounts; every generated chapter is stamped with its act |
| `game/GameModels.kt` (`PlayerState`, `StoryChapter`) | `discoveredCodexIds`, `learnedGlyphs`, `journal`, `solvedRiddles`, `rivalEncounters`, `deathCount`, `lastNewsId`; `actIndex`/`actTitleEn` on a chapter |
| `game/SaveManager.kt` | all of the above survives a reload (`s7CodexIds`, `s7Glyphs`, `s7Riddles`, `s7Journal`, `s7Rival`, `s7Deaths`, `s7News`) |

The rule for this section was that a narrative *field* is not narrative *content*. Every
item here therefore has something a player can read or a decision they can lose: the codex
counter became a page with 150–330 characters in each language, `rareDiscoveries` became
six finds whose presence depends on the planet's own seed and radius, and a riddle is
refused unless both the answer and its clues are in hand.

What this section does **not** claim, and states in `translationStatus()`:

* **No recorded voice acting (#614).** The audio engine is still effects only.
* **No rendered illustrations (#627).** Each codex entry carries an `illustrationId`, which
  is a reference, not an asset.
* **No team content pipeline or editor (#695).** `contentSchema()` describes the JSON a
  loader would read; no loader reads it yet (#696).
* **No native-speaker Arabic review and no cultural sign-off (#698, #699).**
* **No event calendar (#655), shareable map (#690), or physical artefacts/relics
  (#691, #692).** Those remain identifiers and text.

Two defects were found while writing it. `handleProgressionDeath` — the function the game
actually calls on death — returned a bare string and never touched the death copy that had
been written for it, so `deathSceneReport` would have been test-only decoration; it is now
called from the real path, and a test asserts that path rather than the helper. Separately,
`publishPlayerColumn` read `ResourceType.baseValue` instead of calling `marketPrice`, so the
column it published quoted a catalogue price while claiming to quote what the station was
paying. It now calls the same market function the trade screen uses.

## §8 additions (save integrity and continuity)

| File | Responsibility |
|---|---|
| `game/SaveModel.kt` | pure-JVM save primitives: signed SHA-256/CRC32 envelopes, RFC 4648 Base64 + Deflater helpers, crash-injectable atomic-store model, schema migration and key registry, scalar/correlation validation, slot descriptors, backup diff/changelog, canonical JSON, per-key cloud merge, UTC day math and byte caps |
| `game/SaveManager.kt` | signs the main save; commits through a tmp key; verifies and recovers on load; applies migration/repair; persists slot/auto-save/restore/cloud metadata; rejects oversized saves and records failures in `crashLogs`; installs SharedPreferences hooks for the separate slot payload store |
| `game/GameEngine.kt` | real payloads for slots, autosaves, restore points, backups and local cloud slots; Android-free `slotPayloadSink`/`slotPayloadSource` hooks keep the engine testable on the JVM |
| `MainActivity.kt` | installs the slot store and starts/stops a daemon 300-second autosave; `onPause` persists before suspension |
| `res/xml/backup_rules.xml`, `data_extraction_rules.xml` | exclude application data first, then allow only the two save preference files to be backed up |
| `app/src/test/java/.../SaveTest.kt` | 53 §8 tests across integrity, atomicity, migrations, repairs, slots, backup diff, canonical round-trip, cloud merge, UTC math, size and real engine payload restoration |

The save envelope detects edits; it is **not encryption**. Cloud push/pull operates on the local payload store and does not claim a remote service. Compression helpers are covered independently but are not applied to the primary save yet. The save manager still uses the existing main-thread lifecycle path; the 5-minute worker is only periodic backup cadence, not asynchronous serialization. These boundaries are recorded in the §8 ledger rather than presented as finished features.

The production serializer's 714 original top-level keys were checked against its load path; the registry contains those keys plus four persisted metadata keys (718 total). Migration is explicit from legacy aliases and records each schema edge. A round-trip test caught generated market data being appended twice on each load; persisted auctions, sieges and rare-goods collections now replace generated defaults instead. The same tests caught and corrected unconditional quaternion “repair” counters, which had changed a clean save on every load.

## §9 audio specification and audit boundary (801–850)

Production sound is procedural, not a composed soundtrack or recorded speech. The legacy
“Section16” identifiers in code do not match the issue ledger's §9 numbering.

- **Format:** signed PCM16, 22,050 Hz, mono, `AudioTrack.MODE_STATIC`, `USAGE_GAME`.
  `AudioOutputMode` and pan helpers do not constitute stereo/surround rendering.
- **Routing:** `AudioMixer` applies master and named bus gains to a copy of each buffer;
  UI, music, SFX, ship AI, ambience and radio preferences live on Player and are persisted
  by SaveManager. Dynamic range soft clipping is per buffer, not a final mix limiter.
- **Music:** one static looping bed at a time, replaced on mood requests. `setLoopPoints`
  repeats the buffer; there is no streamed score, layered orchestration, audible crossfade,
  or guarantee of click-free loop seams. Music is subject to the same voice budget as SFX.
- **Voice ownership:** SoundEngine serializes creation/accounting under `playbackLock`;
  marker callbacks retire one-shots, shutdown clears all voices, and exceeding `maxVoices`
  steals the oldest track. Failed writes/loop setup are logged and retired. This is not a
  reusable AudioTrack pool. Some PCM buffers are cached, others generated on demand.
- **Interruptions:** lifecycle pause and focus loss pause live tracks and reject new ones;
  focus gain resumes them. Duck factor is temporary, does not overwrite saved faders, and
  currently affects newly mixed buffers only. Already-looping tracks retain their baked gain.
  Direct dialog `engine.paused` changes are not a universal audio pause mechanism.
  Focus changes are not headset route events: Bluetooth disconnect/noisy-route protection
  remains missing. There is no claim of ringer-policy or Bluetooth latency support.
- **Typed cues:** GameEngine uses `UiVoiceKind`; the compatibility String overload maps
  unknown keys to TAB. These are short tones, never spoken accessibility narration.

`AudioTest` contains ten pure-JVM tests for cue mapping/distinctness, duck gain/clamping,
PCM attenuation and music buffer duration. It does not exercise AudioTrack callbacks,
focus delivery, speaker output or A/V timing. CI run 46859821309 passed unit tests and APK
build on 6d39f5f. `audioSync.latencyMs` is a frame-time-derived estimate, not measurement.

Before audio acceptance on real hardware, verify pause/resume and call interruption,
route removal without speaker leakage, live-loop gain/mute changes, voice-limit stress
and release, audible loop seams, media-volume/ringer policy, Bluetooth delay, and battery
use. Measure sync against a shared timestamp before calling it A/V correction. Composed
assets must add provenance/licensing and missing-asset validation; a final limiter and
true spatial rendering need their own implementation and listening tests.

## §10 network product decision (851–900): local prototype only

This build has no multiplayer transport or backend. Wing pilots, races, friends,
leaderboards, cloud slots and economy data are local simulation, not other people.
Do not market the build as online multiplayer, cloud backup, moderation, Google Play
Games integration or public website hosting. Adding INTERNET permission alone would
not implement any of these services. The network dialog now displays this boundary.

Initial hardening: simulated session actions cannot set `networkOnline` true, the HUD
no longer infers connectivity from a requested transport enum, and loading a save
cannot restore a connection. Callsigns are trimmed, bounded to 2–24 letters/digits,
spaces, hyphens or underscores, and checked case-insensitively for duplicates.
Local conduct reports cannot be upheld by their author or impose moderation penalties.
Publishing without a portal backend clears publication/QR flags and returns unavailable;
the invented default public URL has been removed.

This is an initial pass, NOT closure of §10: other action strings still claim remote
services, clock/anti-cheat/LAN and several action reports still imply remote operation. Deep links, sharing, authentication, authoritative validation,
real transport and integration tests remain unimplemented. `NetworkHonestyTest` covers
only the hardened local contracts. No network delivery is asserted by these tests.

### §10 second hardening pass

`connectPlayGames` now returns unavailable and clears authentication/sync/account state;
the requested gamer tag is merely a bounded local display label. Cross-play activation
returns unavailable and leaves the capability disabled. Save loading disregards legacy
connection, authentication, cross-play and publication claims, also clearing stale QR
and publication flags on a reused engine. This is capability normalization, not an SDK
login, token refresh or backend migration.

The historically named push/pull cloud APIs still provide the tested §8 local payload
store/merge functionality, but their result strings explicitly say no upload/download.
The HUD never claims a remote cloud acknowledgement, and heartbeat no longer advances
cloud-save dates without creating a backup. Local copies do not update Play Games sync
time. Optional asset download returns unavailable without fabricating progress or an
installation. No endpoint, transport or asset delivery service was added.

NetworkHonestyTest now has eight tests including legacy-save normalization and negative
service contracts. Remaining prototype fields and older strings must still be audited;
this pass does not close the fifty-item network ledger.

### §10 third hardening pass: transport and server evidence

LAN host/join return unavailable without creating synthetic peers, changing a session
code or incrementing successful-session counts. Loading a save cannot revive lanHost.
`runAntiCheatAudit` discards synthetic comparison rows and returns unavailable; it does
not manufacture a reference value or impose a penalty. The HUD's `antiCheatClean` is
false even for an empty list: absence of checks is not verified fairness.

`syncServerClock` clears synced and returns unavailable without deriving clock drift
from fictional latency or incrementing convergence counters. Heartbeat no longer
advances serverTick/tick, and the orbital report explicitly labels its retained values
as a local, unverified preview. Drift zero is not a measurement. The heartbeat no longer
changes pilot latency via hashCode or generates netPings; networkQualityLabel always
says latency is unmeasured. Initial sample pilot latencies still exist for prototype
logic and must not be presented as real telemetry.

NetworkHonestyTest contains twelve local contract tests, including LAN no-side-effects,
no authoritative audit claim, no remote-clock ticking, and no fabricated pings. These
changes remove unsupported claims, not implement real network features. Older community,
friend, encounter and leaderboard reports still require a separate review.

### §10 fourth pass: fictional actors and local records

Open encounters explicitly identify fictional pilots. First-discovery results label all
branches as a local sample register, including scripted rivals and repeated claims.
Leaderboard report/submission text labels sample data as local and says that scores and
builds are not published; local score insertion does not count a Play Games submission.

Contacts are local address-book entries, not authenticated accounts. New and loaded
contacts have online=false; the HUD reports zero live friends even if stale in-memory
flags exist. Squad invitation returns unavailable without sending, counting a successful
invite or auto-joining a peer. Conduct filing explicitly says it is stored locally and
not delivered to moderation. No remote messages or identities are implemented here.

Community progress remains a local scenario. New sample goals start with zero reported
participants; valid contributions count the single local player once, not one participant
per click. Units outside 1–10000 are rejected before state changes. Sample progress and
legacy community values are not evidence of a global population. This does not implement
inventory-backed community trading, authoritative rewards, or global persistence.

NetworkHonestyTest now has seventeen local contract tests. Remaining trade, rescue, race,
ghost, spectator and mentoring claims are still audit work, not completed multiplayer.

### §10 fifth pass: local scenario boundaries and bounded work

Beacon drop/scan/read disclose local sample data and lack of transmission. Trade proposals
no longer set escrowSecured or claim that credits are reserved; decline does not claim a
refund of money never debited. Accept still executes a fictional local economy scenario,
not an authenticated two-party transaction. Bounty claim is explicitly a refund of the
player's own local funding, not verified combat against a real player.

Rescue result and queued notification both identify a fictional local responder and no
transmission. Re-completing a COMPLETE rescue is a no-op for fuel, hull and counters.
Race results label their ghost path as synthetic demonstration geometry, not recorded
motion. recordRaceLap rejects non-finite or out-of-range durations (0.5–3600 seconds)
before creating race state or allocating frames, bounding generation to at most 7201
frames. Spectator results describe a local preview with no broadcast; mentoring results
identify a fictional scenario. Local rewards remain prototype gameplay, not proof that
another person participated.

NetworkHonestyTest contains 22 tests after this pass. No network integration is claimed;
coordinate sharing/deep links, remaining HUD/dialog descriptions and legacy saved claims
still need auditing before closing the network ledger.

### §10 sixth pass: local coordinate bookmarks, not deep links

The legacy shareCoordinates/openCoordinateLink names remain source-compatible, but the
UI now says create/preview local bookmark. No lotm:// URI is generated, no clipboard or
share action is claimed, and creating a bookmark neither increments coordinatesShared
nor marks copied=true. Preview only reads an existing local entry and explicitly does
not navigate or update another person's map. Unknown codes/URIs cannot import data.

LocalCoordinateCode uses all 64 seed bits (16 hex digits), avoiding truncated-prefix
collisions. Repeated creation for a system does not add another bookmark. Entries remain
in-memory prototype data, not durable bookmarks or a cross-device format. There is no
VIEW intent-filter because usable deep-link import/navigation has not been implemented;
adding a filter alone would falsely advertise a broken feature. A future implementation
needs a versioned bounded format, validated destinations, actual Android share/receive
wiring and device tests. The network dialog title also explicitly says local simulation.

NetworkHonestyTest now contains 25 tests, including negative URI import, full-width seed
identity and no clipboard/transmission claims. The network ledger remains open pending
an exhaustive final UI/save-state audit.

### §10 final ledger pass: capability output is not prototype state

The fifty issue entries now each have an explicit disposition. This closes neither the
network implementation debt nor product acceptance. The ledger distinguishes a corrected
claim, a documented local boundary and unimplemented work. User research, external store
copy and exhaustive review of all historical strings are not asserted.

Network HUD capability fields now return false/zero for connection, measured latency,
squadron presence, voice capture/talking, clock sync, shared scanning, portal publication,
Play Games and cross-play even if stale prototype state is set in memory. The rendered
strip says local simulation and no network measurement rather than showing a requested
transport and fictional milliseconds. Network dialog action buttons are prefixed as
local prototypes. Proximity voice returns unavailable and clears voice-active flags;
loading a save cannot revive voice capture. Solo-sharing text records only a preference,
and probe messages no longer claim delivery to a team.

NetworkHonestyTest has 27 tests, including adversarial in-memory flags and negative
voice/probe/solo-sharing contracts. Local scenario data remains for compatibility, not
as authority. Outstanding product debt includes real transport/backend/authentication,
sharing/deep links, authoritative economy/time/moderation, actual motion recording and
end-to-end tests on Android hardware. Revisit the ledger when those services exist.

## §11 first pass: accessibility evidence and bounded source checks

Accessibility/RTL runtime audit actions cannot inspect a rendered Android view tree from
the pure engine. They now report unmeasured/unavailable, reset fabricated counts, and
use -1 for unknown contrast failures/misalignment rather than zero. Requested direction
and high-contrast preferences are not verification. Localisation model flags never
certify source coverage; the runtime action no longer seeds four fictional verified keys.

The shared native dialog Button builder exposes its existing visible text through the
platform accessibility implementation, explicitly opts into accessibility/focus and sets
minimum width/height to ceil(48*density). This is limited to that builder, not canvas HUD
nodes, layout-constrained actual bounds or screen-reader acceptance. TalkBack/device
verification remains required. No claim is made that a contentDescription alone makes
custom canvas controls accessible.

scripts/audit_localization.py checks 456 direct literal text(lang, ar, en) pairs in
Localization.kt for empty values and Arabic letters in English, with a narrow exception
for the native language name in toggleLang. It is regex-based, not a Kotlin parser;
dynamic expressions, other files, glossary, punctuation, bidi, clipping and human language
quality are outside scope. Five Python tests exercise its checks; CI runs both alongside
project integrity checks and Gradle tests. Three AccessibilityHonestyTest cases ensure
runtime actions cannot fabricate TalkBack hints, contrast or RTL coverage.

This starts §11 only: actual HUD semantics, keyboard focus, large-font layouts, measured
contrast, resources migration and human Arabic review are still product debt.

### §11 second pass: startup locale ownership

LanguagePolicy.startup resolves loaded in-game settings first; without them, Arabic
primary device language selects AR and all other/absent languages select EN. MainActivity
applies this after attempting settings load. Legacy saves retain the serializer's existing
language defaults; this change does not infer whether an old saved choice was explicit.

Configuration changes no longer silently overwrite engine.language from the device locale.
They invalidate HUD/rendering only. The pause-menu language action now uses switchLanguage
before rebuilding its dialog and requesting save. The app intentionally has no separate
follow-system preference. LANGUAGE_SETTINGS.md documents the actual menu and limitations.

Four LanguagePolicyTest cases cover fallback, saved precedence, loaded settings and the
language-switch direction plan. Rotation/RTL tablet layout and numeric bidi still require
Android-level checks; no device or human language acceptance is claimed here.

### §11 third pass: a limited HUD accessibility entry point

GameHudView exposes its existing root View to accessibility. On node-info requests it
provides a fresh system/speed/hull/shield/fuel summary and four labeled custom actions:
menu, galaxy map, navigation and missions. Accessibility click opens the menu. Focused
HUD keyboard M/G/N/Q invokes the same non-combat Activity callbacks, ignoring repeat
invocations and leaving modified/unknown keys to the platform. No continuous flight or
weapons control is added. Existing touch routing is unchanged.

HudAccessibility holds pure label/summary rules; three tests cover bilingual labels,
current status and invalid percentage inputs. Android action dispatch and physical keys
remain device-test work. The summary is queried, not announced every frame: there is no
FPS/speed live-region spam and no synthesized speech. This is one root node with actions,
not an AccessibilityNodeProvider/virtual semantic tree, full scene description, accessible
map or blind-play acceptance. More detailed child controls and focus/layout tests remain
explicit debt. No audit counter is increased just because these methods exist.

### §11 fourth pass: dialog text scaling, not layout certification

OverlayDialogs wraps its 19 root-content builder paths with withDialogText. Native
TextView/Button descendants apply TextScalePreset and line spacing, while legacy
largeTextEnabled imposes at least LARGE (never shrinking XL). SP is still converted by
the platform, so user font scaling is additional. API 34+ derives baseline SP with the
platform inverse conversion for nonlinear font scaling; older APIs use scaledDensity.

Each view stores its unscaled baseline in a resource-keyed tag. Layout callbacks revisit
new/rebuilt children and changed presets, setting sizes only when different to avoid
compounding scaling or an endless layout loop. The listener is removed on detachment.
This covers native root descendants only: canvas labels, system AlertDialog chrome,
fixed-height containers and visual clipping remain separate work. No automatic reduction
of user fontScale is applied to make a layout fit.

Three DialogTextPolicyTest cases cover preset ordering, legacy minimum and pure baseline
math. They do not validate widget dimensions, layout callbacks or device rendering.
Acceptance still requires small/large landscape screens, Arabic RTL and largest system
font plus XL, including scroll/focus reachability and no clipped controls.

### §11 fifth pass: static contrast evidence and non-color wing roles

ContrastPolicy implements opaque sRGB relative-luminance contrast. It rejects translucent
foreground/background inputs because the final composite depends on scene context. The
default enabled dialog Button colors now come from DialogPalette; a test asserts >=4.5:1
for that exact shared pair. Six ContrastPolicyTest cases cover black/white, equal colors,
a below-threshold #777777 reference, the shared pair, alpha rejection and wing-role shape.
No arbitrary button override, disabled-state pair, rendered shader or screenshot is
covered, and runtime accessibility counters remain explicitly unmeasured.

Wing leader markers are squares and member markers circles, retaining the previous leader
ring and callsign. The actual canvas branch uses WingMarkerPolicy, not a test-only model.
This adds a non-color role cue but does not certify colorblind palettes, target/hostile
shape distinctions, tiny-size readability or all radar semantics. Device screenshots,
color-vision simulation and human review are still required.

### §11 sixth pass: explicit numeric display tokens

NumericText is display-only: Locale.ROOT formatting is mapped explicitly to Arabic digits,
Arabic decimal separator and Arabic percent sign for AR, with ASCII numbers for EN.
Quantity tokens receive one LRI/PDI pair in Arabic prose to keep number and unit together.
Supported units are a closed enum (ly and percent); ly remains Latin intentionally.
Non-finite values render an em dash without a numeric unit claim, and precision is bounded
to 0–3 decimals. Localized strings must never be parsed back into simulation/save values.

The actual pause-menu codex distance and Arabic accessible HUD status percentages now use
this policy. Other legacy formatting is untouched, including many canvas fields. Five
NumericTextTest cases verify exact output, balanced isolation, default-locale independence,
invalid precision and non-finite handling. They do not certify Android bidi rendering or
screen-reader pronunciation. Human/device checks remain required before broader adoption.

### §11 seventh pass: source-audit coverage correction

The localization checker now masks comments (including nested block comments), quoted
examples and raw-string examples before identifying text calls. It decodes ordinary
Kotlin escapes sequentially for empty-value/Arabic-in-English checks, distinguishing a
Unicode escape from a literal backslash-u. String templates are explicitly skipped rather
than counted as fully inspected static values. No source text is executed.

Current Localization.kt coverage is 427 static pairs from 462 source calls, with 35
unsupported/dynamic calls reported. Earlier 456-pair figures included 29 interpolated
pairs: those were never runtime-value verification and are no longer counted as static
coverage. Ten Python tests exercise the narrowed scope and failure cases. This remains a
bounded lexical check, not a Kotlin/interpolation parser or proof that every btn method
is fully bilingual. All files outside the selected input and language quality remain
outside its claim. CI runs the revised checker and its tests.

### §11 eighth pass: input capability is not configuration

MultiTouchConfig capacity fields default to zero (unknown), not fabricated ten/four.
Save loading cannot restore device capacity. configureMultiTouch validates four distinct
slot values in 0..31 but explicitly describes a prototype configuration, registers no
Android gestures and does not clear dropped-event history. These slots are not evidence
of hardware limits or a live MotionEvent binding. Two additional AccessibilityHonestyTest
cases cover the boundary; real-device multi-touch measurement remains missing.

LOCALIZATION_POLICY.md defines an initial contextual glossary and policy for Latin names,
units, punctuation and human acceptance. It does not claim exhaustive adoption, resource
migration or native-speaker review. Existing inline strings and bilingual enums remain
technical debt requiring contextual rather than blind replacement.

### §11 ledger disposition and limited galaxy-map description

All fifty ledger entries 901–950 now have an explicit disposition, not blanket acceptance.
The galaxy canvas exposes a localized overview naming the current system and directing
users to the existing native text system list. It explicitly does not expose canvas sector
dragging to a screen reader or describe the whole galaxy. One additional HudAccessibilityTest
checks this bounded claim in both languages. Device focus/list selection is still untested.

Historical issue counts (9012 strings, 596 lines) are not current measurements. The claim
that strings.xml does not exist is also too broad: an app-name resource exists, but the
translation catalog is not resource-based. These distinctions are recorded in the ledger
rather than silently certifying completeness. The section remains unaccepted for release:
TalkBack, physical keyboard, RTL/tablet rotation, maximum font layouts, full contrast and
colorblind evaluation, and human Arabic review are outstanding. A disposition of corrected
claim or documented policy does not mean a missing accessibility feature was implemented.

## §12 first pass: developer tooling and log-export boundaries

GameEngine's debug-console toggle and command entry both require BuildConfig.DEBUG and
a constructor policy (which can only further disable tools). A stale enabled flag is
cleared on denial; save loading never enables the console. Three SecurityBoundaryTest
cases exercise denial, stale-save state and export claims. These are debug JVM contracts,
not a release-build penetration test or an audit of every developer action.

exportCrashLogs has no file/share backend and now returns unavailable without marking
entries exported/shared or incrementing export counts. logCrash no longer fabricates a
renderer stack frame. This does not sanitize all stored reasons: engine log entries and
the separate SpaceOdysseyApp fatal preference store remain local diagnostic data requiring
retention, consent/disclosure and deletion review. No privacy compliance certification,
encryption, remote reporting, redacted export or user-data erasure is asserted here.

### §12 second pass: minimal fatal preference and wall-clock retention

SpaceOdysseyApp's separate lotm_crash preferences now retain only an allowlisted error
category and UTC wall-clock timestamp, replacing raw stack/message/thread data. Custom
exception classes map to a generic category. The handler no longer copies recent log
breadcrumbs or explicitly logs the fatal Throwable; Android's previous handler is still
invoked and can produce its own OS diagnostics. This is not a guarantee about logcat,
EngineLog elsewhere, OEM reporting or system crash collection.

At startup and summary reads, expired records (14 real days), invalid/future timestamps,
legacy raw stacks and thread-bearing records are cleared. No background purge runs while
the app is closed. Four CrashPrivacyTest cases cover pure time/category rules; Android
preferences and actual crash delegation remain device-test work. The separate engine
crashLogs list still stores local reasons and has only a count cap, not implemented
wall-clock autoPurgeDays. Consent, disclosure and full data erasure remain open.

### §12 third pass: opt-in local diagnostic storage

Pause menu now opens a bilingual privacy/local-diagnostics disclosure. A dedicated
lotm_privacy preference (local_diagnostics_v1) defaults off and is not derived from an
imported save. Fatal preference writes require it. MainActivity applies it after save
load, clearing loaded engine diagnostic entries when disabled. GameEngine.logCrash
independently respects its runtime enabled flag; the serializer no longer grants consent.

The explicit disable action clears the fatal preference record plus engine entries and
counters, then requests the normal save path. This is not full data erasure: previous
save slots/backups, OS logs and Android backup copies are not deleted. The independent
privacy preference is outside the existing backup allowlist. No remote consent/analytics
service, legal approval or Play compliance is asserted. Engine reason data remains local
and count-capped, without wall-clock expiry. SecurityBoundaryTest now has five tests;
Android consent UI, process crash, persistence failure and erase flows need device tests.

### §12 fourth pass: actual release variant and checksum threat model

CI now runs a release-only SecurityReleaseTest (BuildConfig.DEBUG must be false), attempting
both explicit tool enablement and a stale flag before a command. It also assembles an
unsigned release APK; the debug suite/artifact remain separate. Release signing, store
acceptance and a broader penetration test are not implied.

Security correction to earlier §8 wording: SaveIntegrity.sign is a compatibility name for
an UNKEYED SHA-256/CRC32 envelope. It detects corruption or edits without recomputation,
not an adversary who can rewrite and rehash the file. Legacy raw JSON acceptance further
precludes authenticity claims. A negative-security test explicitly demonstrates that a
rehashed edited payload verifies. Ironman metadata is not authenticated competition
proof. No cryptographic authentication, encryption or server authority was added.

SECURITY_AND_DATA.md provides bilingual user guidance and explicit deletion/backup/privacy
limits. It is not legal, child-safety, Google Play or third-party license certification.

Release lint exposed an existing §8 backup-rule defect: parent-dot excludes conflicted
with the named includes. Both pre-12 and Android 12+ rules now use include-only allowlists
for the two save preferences. Earlier “later rules win” language was incorrect; rule order
is not an override mechanism. This also fixes the fatal FullBackupContent lint findings
without disabling lint. Actual cloud/device-transfer restoration still needs device tests.

### §12 fifth pass: diagnostics must not travel in progress saves

SaveManager's failure path previously bypassed diagnostic consent and copied storage
exception messages into CrashLogEntry. It now calls the consent-gated engine log API
with a generic local-save failure reason, without storage paths/messages. This does not
redact unrelated EngineLog/logcat output.

Progress serialization now emits an empty perfCrashLogs compatibility array. Loading
always clears diagnostic entries/counters and ignores imported crash records/export flags,
including when a reused engine had entries already. Engine diagnostics are session-local,
not backup payload. Previous copies already on disk or in OS backups are not remotely
removed. Fatal-category storage remains separate with its opt-in/14-day policy. Existing
in-memory reason strings remain capped at 20, not sanitized free text; they disappear on
progress load or process loss and are not a durable diagnostic archive.

### §12 sixth pass: release EngineLog minimization

EngineLog now gates all release output on local diagnostic opt-in, initialized by the
Application and updated by the privacy control. Opt-out clears its in-memory ring. Even
with release opt-in, only fixed warning/error markers are emitted: caller area/message
and Throwable are not passed to Android Log or retained. Info/debug are suppressed in
release. Debug builds keep bounded detailed development lines, independently of consent;
do not use development APK logs as a promise about release privacy.

Three LogPrivacyTest cases cover the pure policy, and a second SecurityReleaseTest case
exercises the actual EngineLog ring with the generated release BuildConfig. This is not
device logcat verification or control over Android/OEM/third-party logging. The existing
in-app disclosure is limited to app-owned diagnostic controls, not full data erasure.

### §12 seventh pass: launcher-only external entry contract

MainActivity discards the retained external Intent on creation and supplies only a fresh
explicit Intent to the superclass on singleTop re-entry. It does not read the incoming
payload, import saves, route URLs, or accept consent/debug commands. Exported launcher
status still permits explicit launches; this is neither caller authentication nor a
revocation of URI grants already handled by Android. No INTERNET permission is added.

Four mutation-based Python tests freeze the source manifest's launcher-only filter,
single component and permission list. CI runs all script tests. Merged dependency
manifests and real malicious Parcel/lifecycle/device tests remain unverified.

### §12 eighth pass: provenance review evidence

THIRD_PARTY_REVIEW.md separates declared direct Gradle dependencies, repository MIT
coverage, and unverified model credit/license claims. Four source tests enforce one
nonempty attribution row per shipped GLB, not legal accuracy. CI uploads the resolved
releaseRuntimeClasspath report, asset byte hashes/sizes, credits and review ledger as
SpaceOdyssey3D-provenance-review. This is a review aid, not an SBOM, license bundle,
vulnerability scan or distribution approval. Upstream revision/license evidence and
required in-app notices remain open, especially the recorded CC-BY satellite attribution.

### §12 ninth pass: local event queue is not OS notification delivery

Notification preference and insertion responses, and the dialog entry, now explicitly
say local-only / Android notifications unavailable. Insertion never sets delivered;
the network heartbeat also clears stale receipt flags rather than manufacturing them.
The legacy field remains for compatibility, not an acknowledgement. Two additional
NetworkHonestyTest cases cover preference combinations and the pushNotification path's
40-entry cap. Rescue insertion is separate and not covered by that capacity contract.
No notification permission, channel, push backend, background scheduler or quiet-hours
replay is implemented; absence of those features is now explicit rather than hidden.

### §12 tenth pass: bounded reasons and no invented report size

Engine diagnostic reasons are capped at 256 Unicode code points per language with ISO
controls replaced by spaces; supplementary characters are not split. This is a resource
bound, not secret/PII redaction. logCrash explicitly reports export unavailable. The legacy
totalReportsSizeKb stays zero (unmeasured/no bundle), not a fabricated 12KB increment;
zero is not a memory-usage measurement. Added pure-policy and engine integration tests
cover Arabic, supplementary characters, controls, the 20-entry cap and export/size claims.
The privacy dialog now discloses session lifetime and release/debug logging differences.

### §12 eleventh pass: ship registration input boundary

RegistrationInput validates both setShipRegistration arguments before mutation. Ship
names allow 48 Unicode code points; plates allow up to 16 raw ASCII letters/digits,
spaces or hyphens. Raw controls, Unicode FORMAT (including bidi overrides/ZWJ), line/
paragraph separators and unpaired surrogates are rejected before trimming. Ordinary
Arabic/combining marks and standalone supplementary emoji remain valid names; ZWJ
sequences are deliberately not accepted. Blank fields retain prior values for compatibility.
Four JVM tests cover the alphabet, boundaries, Unicode and atomic rejection/counter state.
This is one local metadata path, not global input validation or sanitization of old saves;
there is no identity/authentication claim or proof of painted-hull rendering.

### §12 twelfth pass: atomic squadron metadata validation

foundSquadron shares the 48-code-point display-name policy with registration, and uses
SquadronInput for a maximum four raw ASCII letter/digit tag (outer spaces may be trimmed;
internal spaces are invalid). Locale.ROOT uppercase avoids Turkish locale mutation. No
silent truncation: all arguments validate before names, tag or founding day change.
Blank names preserve existing values; a blank tag retains the historical ORIW fallback.
Four SquadronInputTest cases cover atomic rejection, Arabic, alphabet/bounds, Turkish
locale and fallback behavior. The success message explicitly describes local metadata,
not online membership/presence. No global uniqueness, moderation, confusable protection,
save migration or validation of goal/emblem fields is claimed.

### §12 classification checkpoint (not security sign-off)

All 25 findings now have explicit status: 3 fixed, 6 claim corrections, 9 partial,
3 documented, 4 debt. SECURITY_RELEASE_REVIEW.md lists unchecked device, consent-write
failure, merged-manifest, restore, deletion, input, legal and license gates. Three source
backup contract tests freeze the two-store include-only policy in legacy/cloud/transfer
rules and reject privacy/fatal preference additions and parent excludes. These guard
configuration drift, not Android backup execution, secure erasure or OEM behavior.

### §13 first pass: test reports must reflect actual execution

runAutomatedTests is not a runner: it clears historical rows rather than generating
12/5/42 suite sizes or presenting zero metrics as measured success. Its bilingual result
states that device tests/startup/frame/black-screen checks were not executed/measured,
and directs users to CI for JVM reports only. runStressTest records only a finite bounded
target (1–10h, default10 for nonfinite input), resets fabricated hours/frames/completions,
and marks drift/memory/leaks unmeasured (-1). It never claims success or runs a workload.
Progress serialization emits empty test rows and zero soak history, and loading ignores
old execution claims/resetting soak state. Four QualityHonestyTest cases cover stale
claims, repeated requests, invalid durations and imported evidence. Real instrumentation,
goldens, macrobenchmark and soak execution remain separate open requirements.

### §13 second pass: preserve measured JVM execution evidence

summarize_junit.py totals Gradle TEST-*.xml testcase records, cross-checks root counters,
and rejects missing/empty/all-skipped reports. Failures/errors remain nonzero exit status.
Five Python tests exercise aggregation, skips, failures and invalid evidence. CI summaries
separate the full Debug JVM run from the release security-only filter; neither is device
coverage. An always-run artifact step preserves raw XML/HTML/lint reports when available,
including after failure. Release failure annotations now read release XML rather than the
Debug directory. No coverage percentage, coverage regression gate or device test is added.
GitHub artifact retention is finite; archive evidence separately when needed for release.

### §13 third pass: bounded procedural-generation contracts

GalaxyGenerationContractTest adds five JVM cases over six fixed signed-coordinate
sectors and twelve generated systems: repeatable summary/structural fingerprints after
interleaved calls, within-sector finite coordinates, per-sector unique star seeds, positive
stellar dimensions/mass/temperature, nonempty names, unique planet IDs and valid positive
planet radii/orbits, stations, and independent mutable planet lists. Deliberately empty
outside-galaxy sectors are distinguished from a built system missing a valid star.
The older broad galaxy test remains. These are selected-field same-runtime comparisons,
not a cross-version golden, exhaustive seed/collision proof, physical orbit-intersection
check, all-field determinism contract, or renderer test. No generation code is changed.

### §13 fourth pass: synthetic save migration fixture matrix

SaveMigrationFixtureTest adds five JVM cases using the existing v1 resource plus five
new minimal synthetic JSON inputs for v2, v3, conflicting aliases, current v20 and future
v99. Contracts cover rewrite boundaries, canonical-value precedence, no input mutation,
idempotence and blocked downgrade preserving unknown future data. Fixture README states
provenance and expected values. This tests SaveSchemaMigrations, not complete engine
loads, all schema keys, device I/O or historical APK compatibility. No real player/device
export or release migration evidence is implied; production migration code is unchanged.

### §13 fifth pass: donation boundary regression

donateToStation rejects nonpositive donations, negative existing funding counters and
Int funding overflow before debit. Accumulation uses a temporary Long and rejects rather
than truncating/saturating paid funds. Five JVM tests cover invalid amounts including
Int.MIN_VALUE, insufficient funds, overflow, exact debit/credit conservation, and the
250000 founder threshold awarded once. Previously negative donations could mint credits.
This is one transaction path, not all-economy boundary coverage or a migration of stored
currency/counters to Long. Other counters and hostile imported state require further review.

### §13 sixth pass: bounded stock transactions

buyShares/sellShares validate finite positive price/quantity and a Double intermediate
quote before conversion to Int, rejecting sub-credit and over-limit totals. Whole-credit
truncation is retained deliberately. Purchases check holding overflow and average-cost
validity before creating/mutating a holding. Sales validate wallet, basis and profit
representability before debit/credit of shares/funds. Four StockBoundaryTest cases cover
invalid quotes, quantity/holding/wallet/profit bounds and exact simple valid trades.
This is not decimal accounting, a currency-wide Long migration or a review of the shared
P&L ledger's own accumulated Int counters; that overflow surface remains separate debt.

### §13 seventh pass: slot-write failure injection

storePayload invokes the external sink before changing its cache. The Android slot
adapter checks SharedPreferences.commit and throws on false. saveToSlot catches write
exceptions and leaves descriptors/cache unchanged instead of claiming a successful save.
Three SlotWriteFailureTest cases cover first failure, failed overwrite retaining the old
loadable cached payload and descriptor, and successful retry through injected storage.
Live gameplay is not rolled back. No disk rollback is possible if a sink partly writes
then throws, and this is not multi-file atomicity/device I/O verification. Other shared
storePayload callers (autosave/restore/schema) still need their own recovery/UI review;
they may propagate failures, rather than silently treating a false commit as success.

### §13 eighth pass: restoration requires a readable verified payload

Auto-save rollback and restore-point recovery no longer fall back to day-only or
credits/hull-only summary mutation when the payload is missing/corrupt/unreadable.
They report failure and preserve live gameplay and the unconsumed history/point.
Source read exceptions are caught for these two paths. Four RestoreFailureTest cases
cover missing cache on a descriptor-only engine, malformed/checksum-mismatched payloads,
source exceptions and successful retry; previous valid snapshot restoration tests remain.
This is not transactional rollback of a failure during deserializeState on structurally
valid JSON, schema authentication, or Android disk/restore execution. Other I/O paths
still require review. Public checksums remain corruption checks, not a trust boundary.

### §13 ninth pass: whole-gesture touch cancellation

HUD ACTION_CANCEL releases every tracked pointer/button and engine-held input before
reading any action index. Focus loss, detach and a fresh ACTION_DOWN share that reset.
TouchPointerTracker tracks accepted IDs, not event indices; unknown/ghost-rejected pointer
moves/releases cannot route control updates. Four JVM tests cover nonsequential IDs,
duplicate/unknown rejection, full cancellation/reuse and simultaneous engine input reset.
These test the pure tracker and engine separately, not Android MotionEvent dispatch,
hit regions, multi-finger same-button ownership or real hardware capacity. Ghost-origin
tracking and command debounce still need independent device-level validation.

### §13 tenth pass: report Debug JVM coverage before defining a gate

Android debug unit-test coverage is enabled and a JacocoReport task (tool0.8.12) consumes
the Debug execution data and compiled main Kotlin/Java classes. Generated R/Manifest/
BuildConfig are excluded. XML/HTML are uploaded with test evidence; CI checks XML exists
and is nonempty. No percentage baseline or regression threshold is invented. TESTING.md
explains tool scope and stub/device limitations. Release-filter execution, instrumentation,
UI acceptance and performance are not represented by this Debug line-coverage report.

### §13 eleventh pass: validate coverage evidence contents

summarize_coverage.py replaces the nonempty-file check with JaCoCo root/class/source
and LINE/INSTRUCTION counter checks. Missing, duplicate, negative, zero-total or zero-
executed metrics fail; the actual line ratio and scope warning go into the CI summary.
Five Python tests exercise evidence validation. This remains a report sanity guard, not
a minimum percentage, cross-commit ratchet, assertion quality or device-coverage gate.

### §13 classification checkpoint, not QA sign-off

All 25 QA findings have explicit status: 1 fixed, 6 claim corrections, 9 partial,
3 documented and 6 debt. QA_RELEASE_REVIEW.md records unchecked device/render/performance/
soak/regression/acceptance gates and the distinction between source/JVM and device evidence.
verify_project.py's description and success output now explicitly identify heuristic
source checks, not type checking, symbol resolution, compilation or rendered validation.
The code checks themselves are unchanged. TESTING.md retains actual Gradle requirements;
there is no local Gradle/kotlinc-on-PATH or complete wrapper claim in this environment.

### Post-classification QA debt: recovery snapshot write failures (#990)

pushAutoSaveHistory/createRestorePoint now catch snapshot/sink exceptions and return
explicit failure without catalogue addition or capacity eviction. Three additional
RecoveryWriteFailureTest cases cover first failure, failure at the 10/6 entry limits
and retries yielding restorable snapshots. Cache updates still follow external writes.
No rollback of partially completed external writes or Android failure execution is
claimed; schema/cloud callers and failures mid-deserialization remain separate work.

### Post-classification QA debt: pre-migration backup failure (#990)

migrateSaveSchema commits its backup before increasing backupsCreated or touching probe
counters. Snapshot/sink failure returns an explicit error; negative/exhausted Int backup
counters are rejected before writes. Three MigrationBackupFailureTest cases verify
counter invariance, retry numbering and a verifiable stored envelope. The function probes
a current snapshot stamped with a requested version; it is not an external-file import
or an applied world migration. Actual load migration remains in SaveManager. No external
partial-write rollback, authentication or Android device execution is implied.

### Post-classification QA debt: local prototype-copy failure (#990)

pushCloudSave (a local copy, not a network upload) catches snapshot/sink failures before
changing copy metadata/counts, and rejects negative/exhausted version/push counters.
Four PrototypeCopyFailureTest cases cover first failure, failed overwrite, verified retry
and counter bounds. ensureCloudSaves may initialize its default catalogue before writing;
metadata invariance is not a promise of no object creation. No network, authentication,
external partial-write rollback, pull/merge recovery or device I/O coverage is introduced.

### Post-classification QA debt: slot/prototype read exceptions (#990)

loadFromSlot and pullCloudSave now return explicit failure on source exceptions before
loading/merging or updating gameplay/metadata. A thrown read is not hidden by a cached
copy; a null source result still falls back to cache by the existing contract. The slot
save catch also now encloses snapshot creation. Three StorageReadFailureTest cases cover
slot read failure/retry, prototype metadata/merge invariance, and null fallback semantics.
No cache freshness, device execution or rollback during payload deserialization is claimed.

### Post-classification QA debt: refuse future schema before mutation

SaveManager.deserializeState now throws UnsupportedSaveSchemaException immediately on
downgradeBlocked, before validation/counter/gameplay mutation. The engine application
helper translates only this known pre-mutation refusal to failure, and slot/recovery/
import paths do not consume descriptors or increment success counts. Import marks its
validity flag false. Prototype-copy merge preflights the remote schema before conflict
metadata updates. Four FutureSaveRejectionTest cases cover direct loading and all those
entry paths. This is not general exception swallowing/rollback during deserialization,
a complete JSON type/schema validator or real historical-release compatibility evidence.

### Post-classification QA debt: checksum-valid malformed inner payloads

SavePayloadInput.parseObject translates org.json parse rejection into a dedicated
MalformedSavePayloadException before mutation. The engine application helper now returns
a nullable rejection message for malformed/future-schema preflight only; successful loads
return null. Slot/recovery/import/prototype entry paths report the correct rejection,
and prototype parses before merge metadata changes. Three MalformedPayloadRejectionTest
cases cover five invalid inner strings even in checksum-valid envelopes. This does not
validate every field/type, enforce strict JSON syntax/size/depth, or roll back exceptions
later in deserialization. org.json's accepted syntax remains the parser contract.

### Post-classification QA debt: pre-parse payload resource bounds

SavePayloadInput caps the inner text at SaveSizeCap.MAX_BYTES (2MiB UTF-8) and container
depth64 before JSONObject parsing. An escape-aware quote scan ignores string brackets,
including org.json's single-quote syntax; it is not a strict JSON validator. Five
SavePayloadLimitTest cases cover exact byte boundary, Arabic UTF-8 expansion, depth,
quoted/escaped brackets and pre-mutation load/recovery refusal. Outer envelope parsing,
initial file read allocation, compression and nested JSON strings re-parsed elsewhere
are not bounded by this guard; no complete denial-of-service protection is claimed.

### Post-classification QA debt: bounded save decompression

SaveIntegrity.decompressFromText checks encoded length before Base64 filtering, caps
compressed input at2MiB+64KiB framing allowance and checks output against2MiB before
each write. Trailing bytes/streams are rejected; failures return null, never partial text,
and Inflater.end remains in finally. Five JVM tests cover exact byte limit, compressible
expansion over limit, Arabic UTF-8 boundaries, encoded length, corruption/truncation and
valid empty text. This is per-call buffering, not aggregate memory/file-read/CPU bounds,
schema validity, authentication or an input limit on compressToText itself.

### Post-classification QA debt: bounded outer envelope verification

SaveIntegrity.verify uses the bounded depth64 object parser with an outer limit of
6*2MiB+4096 bytes, allowing JSON escape expansion of supported inner text plus metadata.
Checks precede trim/parse; parser details are replaced with a fixed reason. Exactly one
of sha256/payload is rejected as an incomplete envelope, not accepted as legacy raw.
Five SaveEnvelopeBoundaryTest cases cover outer size/depth, half envelopes, no raw parser
error echo and normal escaped/Arabic round-trip. Legacy raw without either marker remains
accepted; unkeyed checksums remain recomputable. No initial file-read cap, strict all-field
envelope typing or Android org.json compatibility certification is added.

### Post-classification QA debt: explicit checksum-envelope field types

Envelopes require numeric integral v1, String payload and a64-hex String SHA256. Optional
ironman must be Boolean; optional CRC must be an integral Number in unsigned32-bit range,
never coerced text/null/negative sentinel. SHA-only envelopes retain compatibility and
hex case is ignored. Five SaveEnvelopeTypeTest cases cover those contracts. Legacy raw
saves without envelope markers remain separate. This is envelope structural validation,
not all-field save validation, authentication, or prevention of deliberate rehashing.

### Post-classification QA debt: canonical padded Base64 decoding

The internal decoder checks ASCII alphabet before indexing, final-only ordered padding
and zero unused pad bits. Malformed input throws IllegalArgumentException rather than
silently decoding ambiguous padding/noncanonical bits or indexing outside the table.
Space/CR/LF tolerance remains; tabs and URL-safe alphabet are not supported. Five
SaveBase64ContractTest cases cover RFC4648 vectors, JVM reference comparison for binary
lengths0..128, malformed input, whitespace compatibility and rejected trailing compressed
streams/bytes. This is codec correctness evidence on JVM, not encryption/authentication
or proof of behavior across every Android runtime/input.

### Post-classification checkpoint: finite release finish plan

RELEASE_FINISH_PLAN.md consolidates known outstanding gates into12 open workstreams,
with explicit dependencies, evidence and exit criteria. This count is a planning grouping,
not a new all-1000-line audit, bug count, time estimate or release approval. The proposed
local-only scope still requires a channel/audience/device/feature decision. Next technical
priority is a runnable/executed Android instrumentation foundation, not indefinite codec
iterations under#990. Existing JVM work remains useful but cannot close device-save gates.
README and QA/security reviews link to the plan; runtime code and test scope are unchanged.

### R02 foundation: runnable Android instrumentation and emulator evidence

Three AndroidJUnit4 tests exercise Android SharedPreferences consent/clear, real slot
persistence with separate engines, and MainActivity pause/resume/recreation. An isolated
API29 emulator CI job runs alongside the JVM/build job, requires actual testcase evidence and
uploads XML/HTML even on failure when available. No runtime code changes. Execution
status must come from that job, not the presence of runner/dependencies or test APK.
This is software-graphics emulator smoke, not real-GPU/performance/device-matrix approval,
process-death or failed-commit recovery. Test data cleanup is destructive to its own
app prefs, so use isolated test installs only. See TESTING.md for commands and limits.

### R02 initial execution: retain the failing lifecycle gate

CI47453069112 at077183e executed the API29 foundation and failed MainActivity launch:
ActivityScenario timed out, sampled main thread in HardwareRenderer.nSyncAndDrawFrame.
This is an observed stack, not a diagnosed root cause. JVM/build passed independently.
ANDROID_FOUNDATION_STATUS.md records evidence and next investigation; the test remains
active, no timeout/skip workaround or runtime render bypass is introduced. R02 is open.

### R02 resolution: preserve safe launcher Intent identity, not external payload

CI47484407413 at9fc9f21 passed three Android foundation methods on both API29 and35,
including XML execution evidence, alongside the JVM/build job. Constant MAIN/LAUNCHER
metadata restored ActivityScenario lifecycle matching after component-only sanitization
had broken it. Extras/data/ClipData/external flags remain discarded; the instrumentation
test asserts safe launcher identity and empty payload before pause/resume/recreate.
No renderer workaround, skip or timeout increase was needed. Native-render stack samples
were not proof of a deadlock. R02's limited emulator foundation is established, not
physical-GPU/device/performance/privacy acceptance. Current #976 status is partial;
section13 counts are now1 fixed/6 claim/10 partial/3 documented/5 debt.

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
