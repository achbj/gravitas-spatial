package com.achbj.gravitas.model

enum class PlanetGravity(
    val label: String,
    val gravityY: Float,
    val gRatio: String,
    val description: String,
) {
    EARTH("Earth", -9.81f, "1.00 g", "Standard terrestrial gravity (-9.81 m/s²)"),
    MARS("Mars", -3.72f, "0.38 g", "Martian gravity — flatter trajectory & lighter debris"),
    MOON("Moon", -1.62f, "0.17 g", "Lunar micro-gravity — long parabolic arcs"),
    ZERO_G("Zero-G", 0.0f, "0.00 g", "Orbital microgravity — straight-line beam & weightless drift"),
}

enum class EngineeringChallenge(
    val id: String,
    val title: String,
    val defaultPlanet: PlanetGravity,
    val defaultElevationDeg: Float,
    val defaultSpeedMs: Float,
    val brief: String,
) {
    AQUEDUCT_REACTOR(
        id = "aqueduct_reactor",
        title = "Aqueduct Core",
        defaultPlanet = PlanetGravity.EARTH,
        defaultElevationDeg = 5f,
        defaultSpeedMs = 6.2f,
        brief = "Protect the Sapphire Reactor Core atop a stone-and-steel aqueduct from an 8 kg rail-cannon strike.",
    ),
    LUNAR_FORTRESS(
        id = "lunar_fortress",
        title = "Lunar Citadel",
        defaultPlanet = PlanetGravity.MOON,
        defaultElevationDeg = 8f,
        defaultSpeedMs = 5.4f,
        brief = "Low-gravity citadel test: keep the core elevated when shear forces scatter debris in 0.17 g.",
    ),
    DOMINO_CHAIN(
        id = "domino_chain",
        title = "Momentum Chain",
        defaultPlanet = PlanetGravity.EARTH,
        defaultElevationDeg = 0f,
        defaultSpeedMs = 4.6f,
        brief = "Precision momentum cascade across 6 cobalt monoliths toward the end-stop reactor sensor.",
    ),
}

enum class ColliderShape {
    BOX,
    SPHERE,
}

data class SpecimenDef(
    val id: String,
    val displayName: String,
    val shortName: String,
    val usdzAsset: String,
    val widthM: Float,
    val heightM: Float,
    val depthM: Float,
    val massKg: Float,
    val restitution: Float,
    val staticFriction: Float,
    val dynamicFriction: Float,
    val shape: ColliderShape = ColliderShape.BOX,
)

data class CannonConfig(
    val elevationDeg: Float = 5f,
    val yawDeg: Float = 0f,
    val speedMs: Float = 6.2f,
    val projectileMassKg: Float = 8.0f,
) {
    val momentumNs: Float get() = projectileMassKg * speedMs
    val muzzleKineticJ: Float get() = 0.5f * projectileMassKg * speedMs * speedMs
}

data class BlueprintBlock(
    val id: String,
    val specimenId: String,
    val x: Float,
    val z: Float = -2.36f,
    val tier: Int = 0, // 0 = bench top, 1 = stacked on tier 0, 2 = top payload
    val yawDeg: Float = 0f,
    val role: String = "structure", // "pier", "deck", "bumper", "ballast", "core", "domino"
)

data class StructuralBlueprint(
    val generation: Int,
    val name: String,
    val sourceLabel: String,
    val rationale: String,
    val blocks: List<BlueprintBlock>,
)

data class LabBodySpec(
    val id: String, // SDK-safe underscore identifier only
    val specimenId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float = 0f,
    val role: String = "structure",
    val isStructural: Boolean = true,
    val initialLinearVelocity: Triple<Float, Float, Float>? = null,
    val initialAngularVelocity: Triple<Float, Float, Float>? = null,
)

data class BodyRuntimePose(
    val id: String,
    val specimenId: String,
    val role: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val speedMs: Float,
    val isStructural: Boolean,
    val initialX: Float,
    val initialY: Float,
    val initialZ: Float,
)

data class BlockDisplacement(
    val id: String,
    val specimenId: String,
    val role: String,
    val driftMeters: Float,
    val dropMeters: Float,
    val toppled: Boolean,
)

enum class MissionStatus(val badgeText: String) {
    READY("READY · 100%"),
    PASSED("CORE SAVED"),
    FAILED("CORE LOST"),
}

data class PhysicsLabTelemetry(
    val challenge: EngineeringChallenge = EngineeringChallenge.AQUEDUCT_REACTOR,
    val planet: PlanetGravity = PlanetGravity.EARTH,
    val cannon: CannonConfig = CannonConfig(),
    val generation: Int = 1,
    val blueprintName: String = "Unbraced Aqueduct (Gen 1)",
    val activeDynamicCount: Int = 4,
    val totalMassKg: Float = 16.0f,
    val collisionCount: Int = 0,
    val peakImpulseNs: Float = 0.0f,
    val kineticEnergyJ: Float = 0.0f,
    val potentialEnergyJ: Float = 0.0f,
    val peakSpeedMs: Float = 0.0f,
    val structuralIntegrityPct: Int = 100,
    val displacedCount: Int = 0,
    val structuralTotal: Int = 4,
    val reactorCoreIntact: Boolean = true,
    val reactorDropMeters: Float = 0.0f,
    val missionStatus: MissionStatus = MissionStatus.READY,
    val shotsFired: Int = 0,
    val displacements: List<BlockDisplacement> = emptyList(),
)

enum class LabFindingSeverity {
    PASS,
    WARNING,
    CRITICAL,
}

data class LabFinding(
    val id: String,
    val severity: LabFindingSeverity,
    val title: String,
    val detail: String,
    val metric: String,
)

data class AiArchitectResponse(
    val sourceLabel: String,
    val headline: String,
    val diagnosis: String,
    val recommendation: String,
    val findings: List<LabFinding>,
    val proposedBlueprint: StructuralBlueprint? = null,
)

object SpecimenCatalog {
    const val TABLE_ASSET = "asset://models/lab_table.usdz"
    const val RAIL_CANNON_ASSET = "asset://models/rail_cannon.usdz"
    const val CANNON_PEDESTAL_ASSET = "asset://models/cannon_pedestal.usdz"
    const val TRAJECTORY_DOT_ASSET = "asset://models/trajectory_dot.usdz"

    val items: List<SpecimenDef> = listOf(
        SpecimenDef(
            id = "steel_sphere",
            displayName = "8 kg Forged Chrome Cannonball",
            shortName = "Cannonball",
            usdzAsset = "asset://models/steel_sphere.usdz",
            widthM = 0.20f,
            heightM = 0.20f,
            depthM = 0.20f,
            massKg = 8.0f,
            restitution = 0.30f,
            staticFriction = 0.32f,
            dynamicFriction = 0.24f,
            shape = ColliderShape.SPHERE,
        ),
        SpecimenDef(
            id = "stone_pier",
            displayName = "Fluted Ashlar Stone Pier",
            shortName = "Stone Pier",
            usdzAsset = "asset://models/stone_pier.usdz",
            widthM = 0.20f,
            heightM = 0.32f,
            depthM = 0.24f,
            massKg = 5.2f,
            restitution = 0.02f,
            staticFriction = 0.84f,
            dynamicFriction = 0.72f,
        ),
        SpecimenDef(
            id = "steel_girder",
            displayName = "Riveted Steel I-Beam Girder",
            shortName = "Steel I-Beam",
            usdzAsset = "asset://models/steel_girder.usdz",
            widthM = 0.66f,
            heightM = 0.09f,
            depthM = 0.22f,
            massKg = 3.2f,
            restitution = 0.02f,
            staticFriction = 0.82f,
            dynamicFriction = 0.70f,
        ),
        SpecimenDef(
            id = "walnut_block",
            displayName = "Walnut & Iron Ballast Block",
            shortName = "Ballast",
            usdzAsset = "asset://models/walnut_block.usdz",
            widthM = 0.26f,
            heightM = 0.16f,
            depthM = 0.24f,
            massKg = 6.8f,
            restitution = 0.04f,
            staticFriction = 0.88f,
            dynamicFriction = 0.76f,
        ),
        SpecimenDef(
            id = "shock_bumper",
            displayName = "Chevron Elastomer Shock Bumper",
            shortName = "Shock Bumper",
            usdzAsset = "asset://models/shock_bumper.usdz",
            widthM = 0.18f,
            heightM = 0.26f,
            depthM = 0.24f,
            massKg = 4.6f,
            restitution = 0.82f,
            staticFriction = 0.80f,
            dynamicFriction = 0.68f,
        ),
        SpecimenDef(
            id = "reactor_core",
            displayName = "Sapphire Fusion Reactor Core",
            shortName = "Reactor Core",
            usdzAsset = "asset://models/reactor_core.usdz",
            widthM = 0.20f,
            heightM = 0.22f,
            depthM = 0.20f,
            massKg = 2.4f,
            restitution = 0.08f,
            staticFriction = 0.80f,
            dynamicFriction = 0.68f,
        ),
        SpecimenDef(
            id = "domino_monolith",
            displayName = "Cobalt Ceramic Domino Monolith",
            shortName = "Domino",
            usdzAsset = "asset://models/domino_monolith.usdz",
            widthM = 0.06f,
            heightM = 0.34f,
            depthM = 0.20f,
            massKg = 1.4f,
            restitution = 0.20f,
            staticFriction = 0.56f,
            dynamicFriction = 0.44f,
        ),
    )

    private val byId = items.associateBy { it.id }
    fun get(id: String): SpecimenDef = byId[id] ?: items[1]
}
