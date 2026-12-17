# SBW Controls

![SBW Controls](docs/images/banner.png)

**Flight control schemes & camera / aiming fixes for Superb Warfare.**

- Minecraft 1.20.1 / Forge 47.3.0 / Java 17
- Dependencies: Superb Warfare 0.8.9.2 + Kotlin for Forge 4.12.0
- License: GPL-3.0
- Author: sakasiyhaha
- GitHub: https://github.com/sakasiyhaha/sbw-controls

> Unofficial addon for Superb Warfare. Not affiliated with the Superb Warfare team.

---

## AI-assisted development

This is an AI-assisted project, not a fully automated one.

- Development was done through AI pair programming (DeepSeek Harness): a substantial portion of the Java implementation, refactoring, documentation and test scaffolding was generated with AI.
- The human author defined the feature requirements and design direction, repeatedly tested the addon in-game, tuned the camera and control values, reviewed changes, and manages releases.
- AI was used as a development tool; a human remains responsible for the project and its behavior.

---

## Features

### Controls

- **Roll-bird control scheme**: mouse X roll, A/D yaw, mouse Y pitch.
- Yaw-bird / roll-bird / hybrid / fully custom schemes.
- Fixed-wing / rotorcraft separate tuning (`fixed_wing_yaw_rate`, `fixed_wing_roll_scale`, `max_yaw_rate`, `roll_scale`), fixed-wing auto-sprint and a 45° nose-up input envelope with soft zone + auto return.
- Native input-layer A/D yaw for both fixed-wing and rotorcraft (no direct `yRot` write), with native mouse-X roll coupling cancelled.
- 9 native key bindings and in-game config screen.
- Graceful multiplayer fallback when the server does not have the addon.

### Camera

- **Dynamic third-person flight camera (BF / Delta style)**: PathFrame velocity blending, spring-arm inertia, adaptive damping, speed FOV, look-ahead, collision smoothing, and input-channel offsets.
- **Explicit roll-follow modes for dynamic camera**:
  - `HORIZON`: BF6-style horizon stable; the aircraft visibly rolls.
  - `PARTIAL`: continuous custom ratio (mod extension, uses `bank_follow`).
  - `BODY`: BF6 camera-roll ON / Delta TPS roll-follow ON; the view rolls with the aircraft (camera position stays in yaw/pitch/velocity plane; use `CENTERED_FOLLOW` for body-locked orbit).
  - Dynamic roll only rotates the view; the camera position does not orbit the aircraft roll axis. Full body-locked orbit is provided by `CENTERED_FOLLOW`.
- **View modes**: `NATIVE` (stock), `CENTERED_DYNAMIC` (BF/Delta-style chase), `CENTERED_FOLLOW` (body orbit; camera position and view rotate with the aircraft; strictly rigid when `follow_hard_rotation=true`).
- **Fixed-wing independent camera**: ignores the stock Superb Warfare seat camera position, targets the aircraft bounding-box center, uses absolute distance/height and its own inward-snap collision smoothing.
- **Rotorcraft support**: dynamic roll-follow mode (default `HORIZON`), uniform roll orbit in Follow, and optional speed FOV.
- **Aim modes**: `CENTER` (center + dynamic input offset), `CENTER_STRICT` (strict look-at), `PARALLEL` (body axis).
- **FOV**: optional absolute third-person base FOV (`tps_fov`, 0 = Minecraft FOV) plus speed FOV; rotorcraft FOV is opt-in (`helicopter_fov_enabled=false` by default; reference presets enable it).
- **BF6 / Delta reference presets**: one-click starting points on the BF Dynamic page (and `/sbwctl camera bf6|delta`); they switch to dynamic view mode and change camera-feel fields, leaving distances/backend/input settings untouched.
- **Stability**: shortest-angle interpolation, continuous camera roll, path-authority guard against reversing into a 180° boom swing, state reset on vehicle/seat/mode/backend changes, and low-FPS spring dt clamping.
- **Gating**: first-person / ADS / third-person front / SW free camera / non-pilot seats remain native; `camera.enabled=false` now truly disables the camera and FOV.
- **freeCam return**: releasing the stock free camera blends view angles back over 0.22 s (shortest arc); switching to FPV/front/NATIVE/leaving the vehicle clears the transition.
- **Full camera mode & roll semantics**: [docs/CAMERA-MODES.md](docs/CAMERA-MODES.md)

### Aiming / weapons (1.2.0–1.3.0)

- **RollBird center aim** is active in first person, follow and dynamic third-person camera modes.
- **Helicopter A/D yaw** uses the native `mouseMoveSpeedX` channel, inverted through the engine's `yawSpeed` / `synchedPropellerRot` / ground factor / sub-engine damage bias so the configured `max_yaw_rate` still matches; its native mouse-X roll coupling is cancelled out in `deltaRot`.
- **Fixed-wing A/D yaw** also uses the native `mouseMoveSpeedX` channel (via the engine's `0.24 * speed * mouseX` and `0.3 + 3.2*|calculateY(roll)|` limit), with the native mouse-X roll coupling cancelled. It no longer writes `yRot` directly, so fixed-wing and rotorcraft share the same non-invasive input path. Flat-flight yaw authority now follows Superb Warfare's native speed/bank-dependent limit (banked turns can reach the configured rate).
- **Mouse roll** is sent as continuous native `deltaRot` (no key pulse), with independent `roll_smoothing` and compensation for the native mouse-X roll coupling.
- **Turret yaw compensation** keeps the turret at the client-frame aim direction.
- **`getShootVec` Mixin** overrides the actual server-side shot direction for fixed guns/turrets/rockets, so cannon shells/rockets leave along the client-frame aircraft/launcher direction instead of a delayed server heading. Weapons whose native direction is `DeltaMovement`/`Bomb` (A-10/Ju-87 bombs) are left untouched.
- Together with the native-yaw input path, this fixes the A/D turning case where bullets/rockets appeared to drift toward the rotation tangent.

### Compatibility

- Only fixed-wing and helicopter vehicles are taken over. Tanks, cars, boats, etc. remain stock.
- Client and server must use the same `sbwcontrol` protocol version.

---

## Documentation

- [Camera modes & roll semantics](docs/CAMERA-MODES.md)
- [1.3.0 release notes](docs/RELEASE-NOTES-1.3.0.md)
- [1.2.0 release notes](docs/RELEASE-NOTES-1.2.0.md)
- [完整更新日志](CHANGELOG.md)

---

## Installation (players)

1. Install Minecraft 1.20.1 + Forge 47.3.0 + Java 17.
2. Put into `mods/`:
   - `sbwcontrol-1.3.0.jar` (from Releases)
   - `superbwarfare-0.8.9.2-all.jar`
   - `kotlinforforge-4.12.0-all.jar`
3. Launch.

GeckoLib, Cloth Config, Curios, Flywheel, Ponder, SimpleBedrockModel and Rhino are embedded in the Superb Warfare `-all` jar through JarJar.

**Important:** this version requires both client and server to run `sbwcontrol` 1.3.0. The control packet protocol remains version 3 (unchanged from 1.2.0).

---

## Build from source

This repository does **not** include third-party jars.

1. Install JDK 17.
2. Put these files into `libs/`:
   - `superbwarfare-0.8.9.2-all.jar`
   - `kotlinforforge-4.12.0-all.jar`
3. Run:

```bash
./gradlew build
```

Windows:

```bat
gradlew.bat build
```

Output: `build/libs/sbwcontrol-1.3.0.jar`.

A headless GameTest suite is available:

```bash
./gradlew runGameTestServer
```

---

## Links

- GitHub: https://github.com/sakasiyhaha/sbw-controls
- Issues: https://github.com/sakasiyhaha/sbw-controls/issues
- Modrinth: https://modrinth.com/mod/sbw-controls
- Source and licenses: see `LICENSE` and `docs/`

---

## Credits

- Addon: **sakasiyhaha**
- Superb Warfare: **Atsuishio, Roki27, Light_Quanta and contributors** (GPL-3.0)
- Kotlin for Forge: **thedarkcolour** (LGPL-2.1)

## License

SBW Controls is licensed under **GPL-3.0**. See [LICENSE](LICENSE).

> Unofficial addon; not affiliated with the Superb Warfare team.
