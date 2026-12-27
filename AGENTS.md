# Gravitas Spatial — Project Agent Guidance

## Overview
**Gravitas Spatial** (`com.achbj.gravitas`) is a native Android/Kotlin **PICO Spatial SDK 6.3.4** (`stage` template, `StageStyle.Mixed`) multi-gravity 3D rigid-body physics lab and AI structural engineer built for the **PICO Space Program: Build with AI**.

## Architecture & Key Files
- `app/src/main/java/com/achbj/gravitas/Main.kt`: `DefaultStage` wrapped in `PicoTheme` hosting `HomeStage()`.
- `app/src/main/java/com/achbj/gravitas/content/HomeStage.kt`: Unified `SpatialView` owning an isolated `physics_world_root` (`PhysicsWorldComponent` with live Earth/Mars/Moon/Zero-G gravity switching), static floor & optical bench colliders, sequential bottom-to-top kinematic-to-dynamic tower assembly, `CollisionEvents.Enter` impulse listener, fresh `PhysicsVelocityComponent` projectile launching, Zero-G `PhysicsForceComponent` micro-buoyancy pulse, recursive `GroundShadowComponent`, separate tap/drag `pointerInput` blocks, and twin SpatialUI `AttachmentPanel`s (`lab_controls`, `lab_telemetry`).
- `app/src/main/java/com/achbj/gravitas/ui/GravitasPanels.kt`: 100% SpatialUI (`PicoTheme`, `Button`, `Text`, `Material.Regular`, `spatialHoverEffect`) — zero Material/Material3 imports.
- `app/src/main/java/com/achbj/gravitas/model/GravitasModels.kt`: `PlanetGravity`, `LabExperiment`, `SpecimenCatalog` (masses, restitution, friction, shape), `PhysicsLabTelemetry`, and `LabAiReport`.
- `app/src/main/java/com/achbj/gravitas/engine/GravitasPhysicsEngine.kt`: Deterministic 3D layout builders (`Arch Strike`, `Domino Chain`, `Bounce Drop`), projectile specs, classical mechanics energy/integrity calculator, and deterministic analysis engine.
- `app/src/main/java/com/achbj/gravitas/ai/FrontierGravitasAnalyst.kt`: Optional live Gemini 2.5 Flash / Claude Sonnet JSON physics lab analyst with offline fallback.
- `tools/generate_assets.py`: Procedural OpenUSD (`pico-openusd-mesh`) exporter producing all 9 verified `.usdz` assets in `app/src/main/assets/models/`.
- `tools/generate_icon_layers.py`: Generates 1024×1024 background & foreground PNG layers integrated via `pico-cli project icon create --target-module :app`.
- `agent-harness/verify_gravitas.py`: Automated 11-gate closed-loop verification & 16:9 cursor-free demo recording harness.

## Hard Constraints
- **SpatialUI only:** All 2D UI must use `com.pico.spatial.ui.design.*` inside `PicoTheme`. Never add `androidx.compose.material` or `material3`. Use native SpatialUI `Button` for primary actions targeted by `pico-cli interact act`.
- **Entity naming safety:** Never use hyphens in `Entity.setName(...)`; use underscores only.
- **Physics & A11Y discipline:** Keep UI `AttachmentPanel`s outside `physics_world_root`, `.close()` temporary `ShapeResource` / `PhysicsMaterialResource` handles after attaching `CollisionComponent`, round telemetry metrics and skip no-op Compose state updates so accessibility queries remain responsive, and assemble multi-tier structures sequentially before enabling `DYNAMIC` mode.
- **Separate gesture blocks:** Keep `detectSpatialTapGesture` and `detectSpatialDragGesture` in separate `Modifier.pointerInput(...)` calls.
- **No committed secrets:** Pass optional `GEMINI_API_KEY` or `ANTHROPIC_API_KEY` via `local.properties` or environment variables only.

## Build, Test & Verify
```bash
# Regenerate all 9 OpenUSD 3D physics assets
python3 tools/generate_assets.py

# Unit tests + Debug APK
./gradlew testDebugUnitTest assembleDebug --no-daemon

# Full 11-gate E2E emulator verification & 16:9 demo video capture
python3 agent-harness/verify_gravitas.py
```
