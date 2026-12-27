# Gravitas Spatial

**Multi-Gravity 3D Mixed-Reality Rigid-Body Physics Lab & AI Structural Engineer for PICO OS 6**

Built natively on **PICO Spatial SDK 6.3.4 (Android / Kotlin)** with **live planetary gravity switching (`Earth -9.81` · `Mars -3.72` · `Moon -1.62` · `Zero-G 0.00 m/s²`)**, **real `CollisionEvents.Enter` impact & impulse (`N·s`) sensing**, **high-velocity projectile launching (`PhysicsVelocityComponent`)**, **9 procedural multi-material OpenUSD `.usdz` lab assets**, **100% SpatialUI (`PicoTheme`) twin glass panels**, a **custom 2-layer 3D spatial launcher icon**, a **Frontier AI Physics Analyst (Gemini / Claude + classical-mechanics solver)**, and an automated **Closed-Loop `pico-cli` Verification & 16:9 Demo Recording Harness**.

> Submitted for **PICO Space Program: Build with AI** — Track A (Android / Native Spatial SDK) · University Cup (Universität Hildesheim) · Best Use of Agentic Workflow · Best Use of Frontier Models.

### Live 1080p Demo Video & Verified Emulator Captures (`PICO OS 6.3.1`)
- **Watch the 1080p 16:9 Physics Demo Reel (cursor-free capture directly on PICO Emulator 6.3.1):** [`docs/demo/gravitas_spatial_demo_1080p.mp4`](docs/demo/gravitas_spatial_demo_1080p.mp4)
- **Full 11-Gate Machine-Readable Verification Receipt:** [`docs/verification_receipt_v1.json`](docs/verification_receipt_v1.json) (`11/11` checks passed, `551.9 MB` PSS, `0` crashes, `20 → 50` live `CollisionEvents`, `11.4 → 46.2 N·s` impulse)

| 1. 8 kg Chrome Cannonball Mid-Flight (`6.0 m/s`) | 2. Zero-G Orbital Float (`0.00 m/s²` · Contact Shadows) |
| :---: | :---: |
| ![Cannonball Mid-Flight](docs/screenshots/cannonball_midflight.png) | ![Zero-G Weightless Float](docs/screenshots/zero_g_float.png) |

| 3. Reinforced 2-Tier Basalt & Walnut Arch | 4. Earth Gravity Impact & Telemetry (`46.2 N·s`) |
| :---: | :---: |
| ![Reinforced Arch Standing](docs/screenshots/reinforced_arch_standing.png) | ![After Cannonball Strike](docs/screenshots/arch_after_strike.png) |

---

## Core Capabilities

1. **Real-Time Planetary Gravity Field (`PhysicsWorldComponent.gravity`)**
   - Switch between **Earth (`-9.81 m/s²`)**, **Mars (`-3.72 m/s²`)**, **Moon (`-1.62 m/s²`)**, and **Zero-G (`0.00 m/s²`)** live on an isolated `physics_world_root` subtree (`StageStyle.Mixed`).
   - Activating **Zero-G** injects a brief micro-buoyancy pulse (`PhysicsForceComponent`) so masonry columns, beams, and elastomer blocks lift smoothly off the cyan-calibrated optical bench and tumble weightlessly above their real `GroundShadowComponent` contact shadows.
2. **3 Interactive Rigid-Body Experiments & Projectile Launcher**
   - **Arch Strike:** Sequential bottom-to-top assembled 2-tier basalt & walnut masonry arch + copper keystone; **Fire Cannonball** spawns a fresh `8.0 kg` chrome sphere with `PhysicsVelocityComponent(6.0, 0.35, 0)` straight into the structure.
   - **Domino Chain:** 7 spaced cobalt & ivory domino tiles (`1.2 kg` each) triggered by an initiator sphere for live momentum transfer.
   - **Bounce Drop:** Simultaneous drop comparison across 4 distinct materials (`steel_sphere`, `elastic_cube` restitution `0.88`, `oak_block`, `copper_core`).
   - Direct pinch-and-drag 3D interaction (`detectSpatialTapGesture` + `detectSpatialDragGesture` in separate `pointerInput` blocks) plus on-demand **+ 8kg Steel Ball** & **+ Bounce Cube** spawners.
3. **Native `CollisionEvents.Enter` Telemetry & Frontier AI Lab Engineer**
   - Subscribes directly to PICO's native `CollisionEvents.Enter` event stream to measure live **Impact Count**, **Peak Impulse (`N·s`)**, **Kinetic Energy (`½ m v²` in J)**, **Gravitational Potential Energy (`m g h` in J)**, and **Structural Integrity (`%`)**.
   - **AI Lab Report** sends live structured mechanics telemetry to **Gemini 2.5 Flash / Claude Sonnet** (with zero-crash deterministic mechanics equations fallback) and offers 1-tap **Reinforce Arch** adding oak buttresses & copper ballast.
4. **9 Procedural OpenUSD `.usdz` Assets (~97 KB) & Custom 2-Layer 3D Icon**
   - Generated via [`tools/generate_assets.py`](tools/generate_assets.py) (`pico-openusd-mesh` OpenUSD 26.8) and [`tools/generate_icon_layers.py`](tools/generate_icon_layers.py) (`pico-cli project icon create`, `check_icon_quality.py` `PASS` on inputs & outputs).
5. **Closed-Loop 11-Gate `pico-cli` Verification & 16:9 Recording Harness**
   - [`agent-harness/verify_gravitas.py`](agent-harness/verify_gravitas.py) verifies SpatialUI compliance (`PicoTheme`, zero Material3), JUnit physics tests, Gradle build, emulator boot + PSS health, live semantic button clicking (**Fire Cannonball**, **Set Gravity Zero-G**, **Reinforce Arch**), 3D showcase camera pan, `1920×1080` captures, `logcat` crash/dispatch scans, and 16:9 cursor-free MP4 export.

---

## Project Structure

```text
gravitas-spatial/
├── app/src/main/
│   ├── assets/models/              # 9 multi-material OpenUSD .usdz physics assets (~97 KB total)
│   ├── res/                        # Custom 2-layer 3D spatial launcher icon + SDF resources
│   └── java/com/achbj/gravitas/
│       ├── Main.kt                 # DefaultStage + PicoTheme entry
│       ├── content/HomeStage.kt    # SpatialView ECS, PhysicsWorld, CollisionEvents, Zero-G, gestures
│       ├── ui/GravitasPanels.kt    # 100% SpatialUI Lab Controls & AI Physics Telemetry glass panels
│       ├── model/GravitasModels.kt # Gravity fields, experiments, specimen physics defs, telemetry
│       ├── engine/GravitasPhysicsEngine.kt # Layouts, launcher specs, energy & integrity math
│       └── ai/FrontierGravitasAnalyst.kt   # Live Gemini / Claude JSON mechanics analyst
├── app/src/test/                   # 4 JUnit physics, energy, integrity & launcher suites
├── tools/
│   ├── generate_assets.py          # Procedural OpenUSD MeshSpec -> USDZ pipeline
│   └── generate_icon_layers.py     # 1024x1024 2-layer 3D spatial icon generator
├── docs/
│   ├── demo/gravitas_spatial_demo_1080p.mp4 # Verified 1080p 16:9 spatial physics demo reel
│   ├── screenshots/                # Verified emulator captures (cannonball, Zero-G, reinforced arch)
│   └── verification_receipt_v1.json# Machine-readable 11-gate E2E verification receipt
└── agent-harness/verify_gravitas.py# Closed-loop pico-cli verification & 16:9 recording harness
```

---

## Quick Start (Emulator — No Headset Required)

```bash
# 1. Run unit tests & build APK
./gradlew testDebugUnitTest assembleDebug --no-daemon

# 2. Run the full 11-gate E2E verification + 16:9 demo video capture
python3 agent-harness/verify_gravitas.py
```

### Optional: Enable Live Frontier AI Lab Reports
Add either key to your untracked `local.properties` (never commit keys):
```properties
GEMINI_API_KEY=your_key_here
# or
ANTHROPIC_API_KEY=your_key_here
```
Without an API key, `Gravitas Spatial` runs its deterministic classical-mechanics solver offline with zero latency.

## License
Apache-2.0
