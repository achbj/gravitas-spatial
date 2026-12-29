# Gravitas Spatial v2.0

**Closed-Loop Frontier AI Structural Architect ↔ Real Rigid-Body Physics & Demolition Lab for PICO OS 6**

Built natively on **PICO Spatial SDK 6.3.4 (Android / Kotlin, `StageStyle.Mixed`)** with **11 textured PBR OpenUSD `.usdz` assets**, an **articulated brass & gunmetal electromagnetic rail-cannon**, a **live gravity-curved 3D parabolic trajectory preview**, **`StructureCompiler` zero-gap equilibrium grounding (`SolverIterations(12, 4)`)**, **real `CollisionEvents.Enter` impact & impulse (`N·s`) telemetry**, **Earth / Mars / Moon / Zero-G gravity switching**, **100% SpatialUI (`PicoTheme`) twin glass panels**, a **custom 2-layer 3D spatial launcher icon**, and a **Live Closed-Loop Gemini 3.5 Flash-Lite / Gemini 3.1 Flash-Lite / Claude Sonnet Blueprint Synthesizer**.

> Built for **PICO Space Program: Build with AI** — Track A (Android / Native Spatial SDK) · University Cup (Universität Hildesheim) · Best Use of Agentic Workflow · Best Use of Frontier Models.

---

### Live 1080p 16:9 Showcase Video & Verified Live-Gemini Closed-Loop Physics Proof (`PICO OS 6.3.1`)
- **Watch the 27-second 1080p Spatial Demo Reel (cursor-free capture directly on PICO Emulator 6.3.1):** [`docs/demo/gravitas_spatial_demo_1080p.mp4`](docs/demo/gravitas_spatial_demo_1080p.mp4)
- **Live Gemini 3.5 Flash-Lite Automated Verification Receipt (`13/13` Checks PASSED):** [`docs/verification_receipt_live_gemini.json`](docs/verification_receipt_live_gemini.json) (`618.1 MB` PSS, `0` crashes, `100%` Gen 1 resting stability → `CORE LOST` (`22` impacts, `28.7 N·s`) → **Live `Gemini 3.5 Flash-Lite` HTTP 200 JSON Blueprint Synthesis (`Fortified Shielded Aqueduct (Gen 2)`, `7` blocks)** → `100%` Gen 2 equilibrium → **`CORE SAVED` (`22` impacts, `31.8 N·s` rebound)** → Zero-G straight-line trajectory float)

| 1. Gen 1 Unbraced Aqueduct (`READY · 100%` · `0` Impacts) | 2. Direct Rail-Cannon Strike (`5° · 6.2 m/s · 28.7 N·s`) |
| :---: | :---: |
| ![Gen 1 Standing 100%](docs/screenshots/gen1_standing_100.png) | ![Gen 1 Mid-Collapse](docs/screenshots/gen1_mid_collapse.png) |

| 3. Gen 1 Failure (`CORE LOST` · `50%` · `22` Contacts) | 4. Live Gemini 3.5 Flash-Lite Gen 2 (`READY · 100%` · 7 Blocks) |
| :---: | :---: |
| ![Gen 1 Collapsed](docs/screenshots/gen1_collapsed.png) | ![Gen 2 Redesigned 100%](docs/screenshots/gen2_redesigned_100.png) |

| 5. Exact-Same Shot vs Gen 2 (`CORE SAVED` · `31.8 N·s` Rebound!) | 6. Zero-G (`0.00 m/s²` · Straightened Arc & Weightless Citadel) |
| :---: | :---: |
| ![Gen 2 Core Saved](docs/screenshots/gen2_core_saved.png) | ![Zero-G Weightless Float](docs/screenshots/gen2_zero_g_float.png) |

---

## How the Closed-Loop AI ↔ Physics Engineering Loop Works

1. **100% Rock-Solid Baseline (`StructureCompiler` + `SolverIterations(12, 4)`):**
   - Every blueprint is compiled by [`StructureCompiler.kt`](app/src/main/java/com/achbj/gravitas/engine/StructureCompiler.kt) to snap exact `1.00×` collider heights with `0.000 m` vertical air gaps and zero horizontal interpenetration, verified at **`100%` integrity and `0` spurious collisions** before firing.
2. **Articulated 3D Electromagnetic Rail-Cannon & Live Gravity-Curved Trajectory:**
   - Adjust **Elevation (`0°–30°`)**, **Launch Velocity (`3.5–9.5 m/s`)**, and **Planetary Gravity (`Earth -9.81` · `Mars -3.72` · `Moon -1.62` · `Zero-G 0.00 m/s²`)**.
   - The brass-and-gunmetal rail-cannon barrel visually pitches in real time and **8 glowing cyan 3D trajectory dots** plot the exact kinematic parabola $p(t) = p_0 + v_0 t + \frac{1}{2}\vec{g}t^2$ across the optical testbed — visibly flattening into a straight laser line when you switch to **Zero-G**!
3. **Real Demolition & Native `CollisionEvents.Enter` Telemetry:**
   - Tapping **Fire Cannon** launches an `8.0 kg` forged-chrome sphere via `PhysicsVelocityComponent`, smashing directly into the Gen 1 ashlar stone pier, catapulting the riveted steel I-beam, and dropping the glowing **Sapphire Reactor Core** (`CORE LOST`, `22` contacts, `28.7 N·s`).
4. **Closed-Loop Frontier AI Diagnosis & Blueprint Synthesis (`FrontierGravitasArchitect.kt`):**
   - Tapping **AI Redesign & Build** sends the **exact per-block before/after 3D displacement vectors**, core drop height, peak `CollisionEvents` impulse (`N·s`), cannon momentum (`p = m·v`), and gravity `g` to **Gemini 3.5 Flash-Lite** (with automatic cascade to `gemini-3.1-flash-lite`, `gemini-3.5-flash`, `gemini-flash-latest`, Claude Sonnet, and deterministic mechanics fallback).
   - Live Gemini synthesizes an original **Gen 2 JSON 3D structural blueprint** (e.g., **`Fortified Shielded Aqueduct (Gen 2)`** — deploying a sacrificial chevron-elastomer **Shock Bumper** atop a heavy **Walnut & Iron Ballast** wall ahead of a setback double-pier aqueduct braced by a center walnut shear-stop), which `StructureCompiler` grounds at `100%` equilibrium while displaying Gemini's live diagnosis on the SpatialUI panel.
   - Firing the **exact same `5° / 6.2 m/s` rail-cannon shot** into Gen 2 bounces the `8 kg` cannonball backward (`31.8 N·s` peak impulse across `22` ECS contacts) while keeping the **Sapphire Reactor Core 100% seated (`CORE SAVED`)**!

---

## Textured PBR OpenUSD `.usdz` Asset Pipeline (`tools/generate_assets.py`)
Generates **11 beveled, UV-mapped, multi-material OpenUSD `.usdz` assets (`5,416` triangles total)** with embedded procedural PNG albedo textures (`UsdPreviewSurface` + `UsdUVTexture`) and emissive accents using OpenUSD `26.8`:
- `lab_table.usdz` (laser-etched cyan optical grid deck, brushed titanium perimeter rails & legs)
- `rail_cannon.usdz` & `cannon_pedestal.usdz` (articulated brass rails, 4 glowing cyan inductive coils, trunnion yoke)
- `trajectory_dot.usdz` (glowing holographic cyan arc preview orbs)
- `steel_sphere.usdz` (`8.0 kg` forged chrome sphere with glowing plasma hazard band)
- `stone_pier.usdz` (fluted ashlar basalt stonework piers with brass base/cap trim)
- `steel_girder.usdz` (true I-beam riveted gunmetal bridge girder with vertical stiffeners)
- `walnut_block.usdz` (`6.8 kg` woodgrain timber ballast with forged-iron straps)
- `shock_bumper.usdz` (industrial coral/obsidian chevron elastomer absorber, restitution `0.82`)
- `reactor_core.usdz` (copper containment cage housing an emissive sapphire energy sphere)
- `domino_monolith.usdz` (beveled cobalt ceramic monolith with brass divider & ivory pips)

---

## Project Structure

```text
gravitas-spatial/
├── app/src/main/
│   ├── assets/models/              # 11 textured PBR OpenUSD .usdz assets (5,416 tris)
│   ├── res/                        # Custom 2-layer 3D spatial launcher icon + SDF resources
│   └── java/com/achbj/gravitas/
│       ├── Main.kt                 # DefaultStage + PicoTheme entry
│       ├── content/HomeStage.kt    # SpatialView ECS, PhysicsWorld (SolverIterations 12/4), articulated cannon, CollisionEvents
│       ├── ui/GravitasPanels.kt    # 100% SpatialUI Controls & AI Structural Architect glass panels
│       ├── model/GravitasModels.kt # Gravity fields, CannonConfig, StructuralBlueprint, MissionStatus, SpecimenCatalog
│       ├── engine/StructureCompiler.kt     # Zero-gap vertical snapping & de-penetration blueprint compiler
│       ├── engine/GravitasPhysicsEngine.kt # Parabolic kinematics, trajectory dots, energy & core survival scoring
│       └── ai/FrontierGravitasArchitect.kt # Closed-loop Gemini 3.5 Flash-Lite / Claude JSON blueprint generator
├── app/src/test/                   # JUnit suites (zero-gap snapping, gravity arc curvature, core scoring)
├── tools/
│   ├── generate_assets.py          # Procedural textured PBR OpenUSD 26.8 -> USDZ pipeline
│   └── generate_icon_layers.py     # 1024x1024 2-layer 3D spatial launcher icon generator
├── docs/
│   ├── demo/gravitas_spatial_demo_1080p.mp4 # Verified 1080p 16:9 spatial physics demo reel
│   ├── screenshots/                # Verified v2.0 PBR renders (Gen 1 -> Collapse -> Live Gemini Gen 2 -> Saved -> Zero-G)
│   └── verification_receipt_live_gemini.json # Machine-readable 13/13 PASS live Gemini E2E verification receipt
└── agent-harness/verify_gravitas.py# Strict closed-loop verification + live Frontier AI proof & 16:9 recording harness
```

---

## Quick Start (Emulator — No Headset Required)

```bash
# 1. Run unit tests & build APK
./gradlew testDebugUnitTest assembleDebug --no-daemon

# 2. Run the strict 9-gate closed-loop verification & 16:9 demo video capture
python3 agent-harness/verify_gravitas.py
```

### Enable Live Gemini 3.5 Flash-Lite Closed-Loop Blueprint Generation
Add your free Gemini API key to untracked `local.properties` (never commit keys):
```properties
GEMINI_API_KEY=your_key_here
# or
ANTHROPIC_API_KEY=your_key_here
```
When configured, tapping **AI Redesign & Build** displays **`Gemini 3.5 Flash-Lite (Live)`** in the SpatialUI header, preserves Gemini's live diagnosis and blueprint card on the HUD, and synthesizes live JSON structural blueprints directly from real post-impact ECS telemetry.

## License
Apache-2.0
