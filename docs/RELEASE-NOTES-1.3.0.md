# SBW Controls 1.3.0 — Release Notes

**Release date:** 2026-12-17

## Highlights

This release focuses on a BF6 / Delta Force–style third-person flight camera and a root-cause fix for the recurring "projectile drifts toward the rotation tangent during A/D turns" bug.

- **New camera modes and roll semantics**:
  - `HORIZON` (BF6-style horizon stable), `PARTIAL` (custom ratio), `BODY` (BF6 roll ON / Delta TPS roll-follow ON)
  - Dynamic roll rotates the view only; camera position does not orbit the aircraft roll axis
  - `CENTERED_FOLLOW` keeps body-locked orbit (fixed-wing independent, SW_OVERRIDE, rotorcraft), with `follow_hard_rotation` for strict rigidity
  - `CENTER` / `CENTER_STRICT` / `PARALLEL` aim semantics; `PARALLEL` now truly follows body axes
- **Camera polish**:
  - `tps_fov` base FOV, speed FOV, opt-in rotorcraft FOV (`helicopter_fov_enabled`, default off to preserve old behavior)
  - BF6 / Delta reference presets (UI buttons + `/sbwctl camera bf6|delta`)
  - freeCam return blend (0.22 s shortest-arc view blend), NoseMarker roll/FOV-aware projection, `replace_crosshair` works standalone
  - Inward-snap collision, low-FPS spring dt clamp, invalid-state gating (`camera.enabled` now truly disables camera + FOV)
  - UI truthfulness (controls enabled/disabled by mode/backend), real telemetry fields, docs
- **A/D projectile direction root fix**:
  - Fixed-wing A/D yaw now uses the native `mouseMoveSpeedX` path (inverse of the engine's `yawSpeed * clamp(0.24*speed*mouseX, ±yawLimit)` formula) instead of writing `yRot` directly; the native mouse-X roll coupling is cancelled in `deltaRot`
  - Rotorcraft yaw inverse now accounts for per-aircraft `yawSpeed`, ground/air factor and sub-engine damage bias; mouse-X roll coupling is cancelled
  - `getShootVec` center-aim fallback no longer overrides `DeltaMovement`/`Bomb` weapons (A-10A/Ju-87 bombs); cannon/rockets keep the final-direction fallback
- **Behavior tradeoff to know**: fixed-wing A/D yaw now follows Superb Warfare's native speed/bank-dependent `yawLimit` (A-10 level flight is limited to roughly 6°/s; at 60° bank it can reach roughly 48°/s), so flat-flight A/D is weaker than the old direct 45°/s while banked turns reach the configured rate.

## Flight controls (since 1.2.0)

- Fixed-wing and helicopter tuning split into separate server settings: `fixed_wing_yaw_rate=45°/s`, `fixed_wing_roll_scale=3.0`, `max_yaw_rate=75°/s` (rotorcraft), `roll_scale=4.5`, `pitch_scale=20`.
- Fixed-wing `W` now automatically enters the native maximum power/sprint tier while airborne (`fixed_wing_auto_sprint=true`), fixing the earlier "climb loses power/stalls" feel.
- Fixed-wing nose-up input envelope: `fixed_wing_max_pitch=45°`, `fixed_wing_pitch_soft_zone=10°`, `fixed_wing_auto_pitch_return=true`. It only trims the pitch input; it never writes `xRot` directly.
- Client roll smoothing is independent (`roll_smoothing=0.02s`), and mouse roll is a continuous analog `deltaRot` channel.
- `/sbwctlserver status` prints the split fixed-wing/rotorcraft settings, and the GameTest suite covers fixed-wing auto-sprint/pitch envelope.

## Camera modes

| Setting | Values |
|---|---|
| `global_view_mode` / `airplane_view_mode` / `helicopter_view_mode` | `NATIVE`, `CENTERED_DYNAMIC`, `CENTERED_FOLLOW` |
| `roll_follow_mode` (fixed-wing dynamic) | `HORIZON`, `PARTIAL`, `BODY` |
| `helicopter_roll_follow_mode` (rotorcraft dynamic) | `HORIZON` (default), `PARTIAL`, `BODY` |
| `aim_mode` | `CENTER`, `CENTER_STRICT`, `PARALLEL` |
| `tps_fov` | 0 = Minecraft FOV, or absolute degrees (e.g. 83 / 100) |
| `helicopter_fov_enabled` | `false` default (old rotorcraft FOV); presets enable it |

Full details, roll/aim semantics, tuning map, V3 test script and limitations: [CAMERA-MODES.md](CAMERA-MODES.md).

## Compatibility and migration

- Minecraft 1.20.1, Forge 47.3.0, Java 17.
- Dependencies unchanged: Superb Warfare 0.8.9.2 + Kotlin for Forge 4.12.0.
- Control packet protocol remains **3** (no protocol bump from 1.2.0); **client and server should both run SBW Controls 1.3.0**.
- Existing client TOMLs keep working. `roll_follow_mode` defaults to `PARTIAL` (`bank_follow=0.35`), `helicopter_roll_follow_mode` to `HORIZON`, `tps_fov` to `0`, and `helicopter_fov_enabled` to `false`, preserving prior behavior unless you choose new modes/presets.
- Legacy camera keys (`roll_ratio`, `lead`, `lag_roll`, `sticky_*`, `recenter_*`, `edge_*`, old `DynamicCameraEngine` settings) are retained for TOML compatibility but no longer drive the active camera; see [CAMERA-MODES.md](CAMERA-MODES.md) for the full legacy list.

## Verification

- `build`: **BUILD SUCCESSFUL** (clean clone of `main` + release changes)
- GameTest: **7/7 passed** (`runGameTestServer`), including:
  - camera math (`cameraFlightMath`: roll mode resolution, path authority, follow roll orbit, FOV/angle helpers)
  - fixed-wing native mouse-yaw inverse + roll-coupling compensation + no direct `yRot` write
  - rotorcraft `yawSpeed`/roll-coupling compensation
  - A-10A `Bomb` not overridden by center aim while `Cannon` still is
  - existing turret/center-aim/shoot-vector tests
- Headless server selftest (`SBW_SELFTEST=true ./gradlew runServer`): **PASS** (field injection, command test, support/fallback test; fixed-wing yawCh=-1.25, rollCh=-3.025 with native mouse input + roll compensation)
- Real-machine feedback after the A/D input-layer fix: user reported the A/D tangent issue resolved and current flight/camera feel good ("目前感觉良好").
- V3 checklist for remaining camera combinations is in [CAMERA-MODES.md](CAMERA-MODES.md) §11.

## Artifact

```text
sbwcontrol-1.3.0.jar
size:   226,241 bytes
SHA256: D5167D5B87808082FA874A15091E01E1B56AA4F10CEC2572BC993E690C3688BE
```

## Known limitations

- `CENTERED_DYNAMIC + BODY` rolls the view only; camera position does not orbit roll. For strict body-locked orbit use `CENTERED_FOLLOW` + `follow_hard_rotation=true`.
- freeCam release blends view angles over 0.22 s; camera position returns to the chase position immediately.
- Dynamic yaw/pitch camera response still uses input channels + boom/path inertia; there is no separate "aircraft angular rate → camera lag/lead" channel.
- Large `tps_fov` values are captured by Superb Warfare for HUD visibility/marker scaling; check HUD behavior when using the Delta 100° preset.
- Old `sticky_rigid + roll_airplane_enabled` continues to suppress FOV for legacy TOML compatibility.
- No build of 1.3.0 is implied to fix unrelated Superb Warfare/HUD issues; report with weapon/view details if any aiming issue remains.
