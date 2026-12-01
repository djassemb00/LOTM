# Space Odyssey 3D — Physics & Navigation Model

> Reference for §2 of [`ISSUES_1000.md`](ISSUES_1000.md) (issues 101–200).
> This document exists because the game had **no written physical model**: every
> constant was a literal inside a 22 000-line class, so nobody could tell whether
> `2100.0f` was a scale height or a typo, and several systems silently contradicted
> each other. Issue #200 is the requirement that this file exist and stay true.

---

## 1. Units — the contract (#199)

Everything in the simulation uses SI unless the name says otherwise. The name is the
contract: if a field is called `…Ly`, `…Mps`, `…Tons`, `…Kg`, `…Seconds`, or `…Meters`,
its unit is fixed and never converted silently at a call site.

| Quantity | Unit | Storage | Examples |
|---|---|---|---|
| Position, world space | metres | `Vec3d` (double) | `player.pos`, `planet.pos` |
| Position, camera-relative | metres | `Vec3` (float) | renderer input, shader uniforms |
| Velocity | m/s | `Vec3d` | `player.vel` |
| Mass | tonnes | `Double` | `hullType.dryMassTons`, `totalMassTons()` |
| Fuel | abstract units | `Float` | `player.fuel`, `maxFuelCapacity()` |
| Distance, galactic | light years | `Double` | `galPosLy`, `distanceLy` |
| Time | seconds | `Float`/`Double` | `dt`, `totalTimeSeconds` |

**Why the split (#195, #199).** A `Float` carries ~7 significant decimal digits. At
`1.0e9 m` (1 million km) the spacing between representable values is about 64 m, so a
float world position cannot resolve a hull 40 m wide. All absolute positions are
therefore `Vec3d`; conversion to `Vec3` happens only after subtracting the camera
origin, where magnitudes are small. `PhysicsModel.needsDoublePrecision(v)` and
`PhysicsModel.hasSubMillimetrePrecision(v)` encode this rule so a reviewer can check
it instead of trusting a comment.

---

## 2. Constants

All constants live in `engine/PhysicsModel.kt`. A test (`PhysicsTest.physicsModelConstantsMatchDocumentation`)
pins each value, so a drive-by edit cannot drift away from this table.

| Constant | Value | Meaning |
|---|---|---|
| `G` | 6.67430e-11 | gravitational constant, m³·kg⁻¹·s⁻² |
| `STANDARD_G` | 9.80665 | standard gravity, m/s² (defines 1 g) |
| `C` | 299 792 458 | speed of light, m/s |
| `KG_PER_TONNE` | 1 000 | mass conversion |
| `FramePolicy.MAX_DT` | 0.100 s | largest step the simulation accepts |
| `FramePolicy.FIXED_STEP_SEC` | 1/120 s | sub-step length |
| `FramePolicy.MAX_FIXED_STEPS` | 8 | sub-step ceiling per frame |

### Game-design constants (not physical)

These look like physics but are authored choices. They are listed here so nobody
"fixes" them into an unplayable balance:

* **Jump range.** This game's FSD is authored as *galactic* range: authored story
  systems sit up to 26 000 ly apart (`galPosLy = (0, 22, 26_000)` for the galactic
  core). The binding constraints on a map jump are therefore **fuel, permits and the
  shared FSD cooldown**, not a light-year cap. `NavigationSystem.effectiveRangeLy`
  exists for mission authoring and route display, and `planJump` can enforce it
  (`ignoreRange = false`) when a caller wants a hard cap; `GameEngine` passes `true`
  and documents why at the call site.
* **Fuel cost.** `PhysicsModel.jumpFuelCost` scales with distance and payload mass,
  calibrated so that a 4 ly local hop costs ≈14 units and a 120 ly hop ≈36 units out
  of a 140-unit tank. It is a game economy curve, not a rocket equation.
* **Supercruise ceiling.** `NavigationSystem.supercruiseCeilingMps` caps in-system
  travel so a system can be crossed in a reasonable time.

---

## 3. Integration (#101, #102, #103, #133, #192, #194)

* `FramePolicy.clampDt` bounds the incoming frame delta to `[MIN_DT, MAX_DT]`. A
  stalled frame is counted (`starvedFrameCount`) rather than hidden.
* `PhysicsModel.boundedSteps(dt, step, max)` returns the number of sub-steps for a
  frame, capped at `MAX_FIXED_STEPS`. A frame longer than `max × step` drops the
  excess instead of taking an unbounded number of steps — the classic "spiral of
  death" guard.
* Render interpolation uses `FramePolicy.interpolationAlpha` and
  `PhysicsModel.interpolate(prev, cur, alpha)`; the simulation never renders a
  partially-integrated state.
* Time warp multiplies an `orbitalDt` that drives *only* the things that should
  accelerate: companion stars, planets, moons and comets. Ship handling always uses
  the real `dt`, so warp never changes how the ship flies (#128, #133).
* `propagateGravitySubsteps` advances coasting bodies under gravity with the same
  bounded sub-stepping, so a 100 ms frame cannot put a ship through a planet.

---

## 4. Collision (#104, #106, #198)

Discrete position tests miss a fast mover: a 1 400 m/s rail slug covers 70 m per
60 fps frame, and a 36 m target is simply skipped. `updateProjectiles` therefore
keeps `projPrevPos` and tests the **swept segment** against every target with
`PhysicsModel.sweptSphere(aStart, aEnd, bStart, bEnd, combinedRadius)`:

* solves the quadratic for the relative motion, so a moving target is handled too;
* returns `timeOfImpact ∈ [0,1]`, letting the caller place the impact effect at the
  right point on the path instead of at the end of the frame;
* returns `closestDistanceMeters` even on a miss, which is what the aim readout uses.

All six hit paths (enemy, creature, mothership, asteroid, NPC-vs-enemy, NPC-vs-player)
use it. Planet and star collision uses sphere radii directly because those bodies are
static relative to a projectile.

## 5. Impacts (#120, #124)

`PhysicsModel.ramImpulse` resolves a pair collision along the contact normal with a
coefficient of restitution (0.30 for rock, 0.35 default) and **conserves momentum**:
a 90 t fighter ramming a 2 400 t asteroid loses almost all of its speed while the
asteroid barely moves, and the reverse holds. The pre-#120 code returned
`normal × (impactSpeed × 0.65)` with no mass in it at all, so a scout bounced off a
planetoid exactly as hard as a freighter did.

Asteroid mass is derived from radius and a per-variant density
(`GameEngine.asteroidMassTons`) because `Asteroid` has no stored mass field.

## 6. Orbits (#109, #110, #126)

`engine/Math3D.kt → OrbitalMechanics` provides Kepler propagation
(`computeKeplerPosition`), Lagrange points, the Roche limit, and gravity time
dilation. `PhysicsModel.circularOrbitalSpeed`, `escapeSpeed`, `specificOrbitalEnergy`
and `isBound` give the derived quantities the HUD and mission logic need.

Two of these are wired into gameplay: orbit prediction uses the same propagator the
simulation uses (no drift between what the map draws and where the body goes), and
`isBound` decides whether a wreck or probe is captured or escapes.

## 7. Atmosphere (#153, #155, #156)

`PhysicsModel.atmosphereDensity(altitude, surfaceDensity, scaleHeight)` is exponential
with **per-world** parameters (`SurfaceSimulation.atmosphereSurfaceDensity` /
`atmosphereScaleHeight`), replacing one hard-coded 2 100 m scale height for every
world. A 1.2 kg/m³ terrestrial world and a 0.02 kg/m³ dust world now fly differently.

Drag is a force, `F = ½ ρ v² Cd A`, and — this was the bug — it is divided by hull
mass before being applied as an acceleration. Applying the raw force as `m/s²` pushed
a 60 t ship at more than 250 m/s² in dense air, which is why every atmospheric landing
was impossible to complete. `clampedDragAccel` additionally guarantees that one step
cannot remove more velocity than the ship has.

Liquid surfaces (ocean, lava) add buoyancy that cancels 55–72 % of gravity plus
hydrodynamic drag; storms add a real velocity field (shear) instead of a one-off
impulse.

## 8. Thermodynamics and radiation (#137, #139, #140, #141)

* `PhysicsModel.stellarFluxFactor(d, R)` is inverse-square, normalised to 1.0 at the
  photosphere. Radiator cooling scales with it, so a ship near a hot star sheds heat
  faster than one in the void — previously cooling was a constant.
* `PhysicsModel.radiationDosePerSec(d, R, starKind)` is zero for quiet stars and rises
  through pulsar and magnetar. Dose accumulates into `player.radiationDose` (0–140),
  which the HUD shows as a percentage and the hull damage path consumes.
* Re-entry heating (`NavigationSystem.reentrySeverity`) depends on entry angle *and*
  speed relative to escape velocity, not on a bare speed threshold (#124).

## 9. Human factors (#111, #136)

`PhysicsModel.gForce(accel)` and `gForceBand(g)` map strain to four bands:
0 comfortable (<3 g), 1 heavy (<6 g), 2 greyout (<9 g), 3 blackout (≥9 g). Band 3
applies hull damage and a HUD warning. `player.lastImpactSpeedMps` records the last
impact so the HUD can report it truthfully.

The **FSD cooldown** (`player.fsdCooldownSec`) is shared by hyperjump, warp gate and
wormhole so a player cannot chain transits to skip combat. Only an FSD-driven
hyperjump sets it; a gate or wormhole leaves it untouched.

## 10. Device awareness (#175–#187)

| Concern | Where |
|---|---|
| Battery level and charging state | `MainActivity` sticky `ACTION_BATTERY_CHANGED` → `GameEngine.updateDeviceState` |
| Low-battery auto-pause | pauses only when **not** charging; stands down via `autoPauseRequested` |
| Thermal status | `PowerManager.currentThermalStatus` → `sampleThermalStatus` |
| Low memory | `onTrimMemory` / `onLowMemory` → shed particle budget and post-processing |
| Gyro absence | `updateGyroHealth(hasGyro=false)` reports "touch controls only" |
| Gyro drift | `updateGyroHealth` auto-recalibrates above `driftToleranceDegPerSec` (1.2°/s) |
| Gyro + accelerometer fusion | `fuseAttitudeInput` (gyro for rate, accelerometer as drift reference) |
| Haptics | `GameEngine.hapticSink`, installed by the Activity; `VIBRATE` is declared |

The engine holds no Android types: the platform pushes state in and pulls intents out
through function references. That is what lets the whole simulation run as plain JVM
unit tests.

## 11. Verification

`PhysicsTest.kt` (39 tests) pins each claim above, including:

* a fast round that the old end-of-frame test missed;
* momentum conservation across a 27× mass ratio;
* an hour of simulated flight with no NaN and a unit-length quaternion;
* a 220-body asteroid field staying finite;
* `1.0e9 m` coordinates resolving a millimetre;
* low-battery pausing only when unplugged, and low memory shedding a visual tier.

Run them with `./gradlew :app:testDebugUnitTest`, or let CI do it — every push runs the
full suite before building the APK.
