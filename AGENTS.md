# Gravitas Spatial v2.0 — Project Agent Guidance

## Overview
**Gravitas Spatial** (`com.achbj.gravitas`) is a native Android/Kotlin **PICO Spatial SDK 6.3.4** (`stage` template, `StageStyle.Mixed`) closed-loop AI structural architect & multi-gravity rigid-body physics lab built for the **PICO Space Program: Build with AI**.

## Architecture & Key Files
- `app/src/main/java/com/achbj/gravitas/Main.kt`: `DefaultStage` wrapped in `PicoTheme` hosting `HomeStage()`.
- `app/src/main/java/com/achbj/gravitas/content/HomeStage.kt`: Unified `SpatialView` owning an isolated `physics_world_root` (`PhysicsWorldComponent` with `SolverIterations(12, 4)` and live Earth/Mars/Moon/Zero-G gravity switching), static floor & optical bench colliders, articulated brass/gunmetal rail-cannon barrel + 8 glowing parabolic trajectory preview dots, exact `1.00×` box colliders assembled sequentially via `StructureCompiler`, `CollisionEvents.Enter` impulse listener, `PhysicsVelocityComponent` cannonball launching, Zero-G `PhysicsForceComponent` micro-buoyancy pulse, recursive `GroundShadowComponent`, separate tap/drag `pointerInput` blocks, and twin SpatialUI `AttachmentPanel`s (`lab_controls`, `lab_telemetry`).
- `app/src/main/java/com/achbj/gravitas/engine/StructureCompiler.kt`: Compiles built-in or Gemini-generated `StructuralBlueprint`s with exact `0.000 m` vertical contact snapping and same-tier horizontal de-penetration so every assembled structure settles at `100%` equilibrium (`0` spurious impacts).
- `app/src/main/java/com/achbj/gravitas/engine/GravitasPhysicsEngine.kt`: Launch kinematics, parabolic trajectory dot math, baseline/redesigned blueprints, energy (`KE`, `PE`), and Sapphire Reactor Core survival scoring (`READY` / `CORE SAVED` / `CORE LOST`).
- `app/src/main/java/com/achbj/gravitas/ai/FrontierGravitasArchitect.kt`: Live Gemini 3.5 Flash-Lite (with automatic cascade to `gemini-3.1-flash-lite`, `gemini-3.5-flash`, `gemini-flash-latest`, Claude Sonnet, and deterministic fallback) closed-loop JSON blueprint generator reading real per-block displacements & `CollisionEvents` impulse (`N·s`).
- `app/src/main/java/com/achbj/gravitas/ui/GravitasPanels.kt`: 100% SpatialUI (`PicoTheme`, `Button`, `Text`, `Material.Regular`, `spatialHoverEffect`) — zero Material/Material3 imports.
- `tools/generate_assets.py`: OpenUSD `26.8` (`pxr`) procedural PBR `.usdz` pipeline embedding 256–512 px albedo textures into 11 beveled `.usdz` assets (`5,416` triangles) in `app/src/main/assets/models/`.
- `tools/generate_icon_layers.py`: Generates 1024×1024 background & foreground PNG layers integrated via `pico-cli project icon create --target-module :app`.
- `agent-harness/verify_gravitas.py`: Strict 9-gate closed-loop verification & 16:9 cursor-free demo recording harness asserting `100%` pre-impact stability, real Gen 1 demolition, `100%` Gen 2 AI redesign, and exact-shot `CORE SAVED` survival.

## Hard Constraints
- **SpatialUI only:** All 2D UI must use `com.pico.spatial.ui.design.*` inside `PicoTheme`. Never add `androidx.compose.material` or `material3`.
- **Entity naming safety:** Never use hyphens in `Entity.setName(...)`; use underscores only.
- **Exact physics colliders & solver discipline:** Always use `1.00f * def.heightM` box colliders centered at `0.50f * def.heightM` (zero air gaps), `SolverIterations(12, 4)`, isolated `physics_world_root`, `.close()` on temporary `ShapeResource` / `PhysicsMaterialResource`, and skip no-op Compose telemetry writes so `pico-cli interact` stays responsive.
- **No committed secrets:** Pass `GEMINI_API_KEY` or `ANTHROPIC_API_KEY` via untracked `local.properties` or environment variables only.

## Build, Test & Verify
```bash
# Regenerate all 11 textured PBR OpenUSD .usdz assets
python3 tools/generate_assets.py

# Unit tests + Debug APK
./gradlew testDebugUnitTest assembleDebug --no-daemon

# Strict 9-gate E2E verification & 16:9 demo video capture
python3 agent-harness/verify_gravitas.py
```
