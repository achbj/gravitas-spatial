package com.achbj.gravitas.model

enum class PlanetGravity(
    val label: String,
    val gravityY: Float,
    val gRatio: String,
    val description: String,
) {
    EARTH("Earth", -9.81f, "1.00 g", "Standard terrestrial gravity (-9.81 m/s²)"),
    MARS("Mars", -3.72f, "0.38 g", "Martian low gravity — slower arcs & softer topples"),
    MOON("Moon", -1.62f, "0.17 g", "Lunar micro-gravity — dramatic slow-motion impacts"),
    ZERO_G("Zero-G", 0.0f, "0.00 g", "Orbital microgravity — weightless drift after impulse"),
}

enum class LabExperiment(
    val id: String,
    val title: String,
    val actionLabel: String,
    val subtitle: String,
) {
    ARCH_STRIKE(
        id = "arch_strike",
        title = "Arch Strike",
        actionLabel = "Fire Cannonball",
        subtitle = "Launch 8 kg chrome sphere into 2-tier masonry arch",
    ),
    DOMINO_CASCADE(
        id = "domino_cascade",
        title = "Domino Chain",
        actionLabel = "Trigger Cascade",
        subtitle = "Momentum transfer across 7 ceramic domino slabs",
    ),
    GRAVITY_BOUNCE(
        id = "gravity_bounce",
        title = "Bounce Drop",
        actionLabel = "Drop Specimens",
        subtitle = "Compare restitution & mass across 4 lab materials",
    ),
}

enum class ColliderShape {
    BOX,
    SPHERE,
}

data class SpecimenDef(
    val id: String,
    val displayName: String,
    val usdzAsset: String,
    val widthM: Float,
    val heightM: Float,
    val depthM: Float,
    val massKg: Float,
    val restitution: Float,
    val staticFriction: Float,
    val dynamicFriction: Float,
    val shape: ColliderShape = ColliderShape.BOX,
    val isDynamic: Boolean = true,
)

data class LabBodySpec(
    val id: String, // SDK-safe underscore identifier only
    val specimenId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float = 0f,
    val isStructural: Boolean = true,
    val initialLinearVelocity: Triple<Float, Float, Float>? = null,
    val initialAngularVelocity: Triple<Float, Float, Float>? = null,
)

data class BodyRuntimePose(
    val id: String,
    val specimenId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val speedMs: Float,
    val isStructural: Boolean,
    val initialX: Float,
    val initialY: Float,
    val initialZ: Float,
)

data class PhysicsLabTelemetry(
    val experiment: LabExperiment = LabExperiment.ARCH_STRIKE,
    val planet: PlanetGravity = PlanetGravity.EARTH,
    val activeDynamicCount: Int = 9,
    val totalMassKg: Float = 26.9f,
    val collisionCount: Int = 0,
    val peakImpulseNs: Float = 0.0f,
    val kineticEnergyJ: Float = 0.0f,
    val potentialEnergyJ: Float = 0.0f,
    val peakSpeedMs: Float = 0.0f,
    val structuralIntegrityPct: Int = 100,
    val displacedCount: Int = 0,
    val structuralTotal: Int = 9,
    val shotsFired: Int = 0,
)

enum class LabFindingSeverity {
    INFO,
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

data class LabAiReport(
    val sourceLabel: String,
    val headline: String,
    val summary: String,
    val recommendation: String,
    val findings: List<LabFinding>,
)

object SpecimenCatalog {
    const val TABLE_ASSET = "asset://models/lab_table.usdz"
    const val BEACON_ASSET = "asset://models/target_beacon.usdz"

    val items: List<SpecimenDef> = listOf(
        SpecimenDef(
            id = "steel_sphere",
            displayName = "8 kg Steel Cannonball",
            usdzAsset = "asset://models/steel_sphere.usdz",
            widthM = 0.20f,
            heightM = 0.20f,
            depthM = 0.20f,
            massKg = 8.0f,
            restitution = 0.28f,
            staticFriction = 0.32f,
            dynamicFriction = 0.24f,
            shape = ColliderShape.SPHERE,
        ),
        SpecimenDef(
            id = "slate_pillar",
            displayName = "Basalt Column",
            usdzAsset = "asset://models/slate_pillar.usdz",
            widthM = 0.14f,
            heightM = 0.34f,
            depthM = 0.16f,
            massKg = 2.8f,
            restitution = 0.02f,
            staticFriction = 0.78f,
            dynamicFriction = 0.65f,
        ),
        SpecimenDef(
            id = "timber_beam",
            displayName = "Walnut Lintel Beam",
            usdzAsset = "asset://models/timber_beam.usdz",
            widthM = 0.58f,
            heightM = 0.08f,
            depthM = 0.16f,
            massKg = 2.4f,
            restitution = 0.02f,
            staticFriction = 0.78f,
            dynamicFriction = 0.65f,
        ),
        SpecimenDef(
            id = "oak_block",
            displayName = "Oak Masonry Block",
            usdzAsset = "asset://models/oak_block.usdz",
            widthM = 0.28f,
            heightM = 0.16f,
            depthM = 0.16f,
            massKg = 2.2f,
            restitution = 0.04f,
            staticFriction = 0.75f,
            dynamicFriction = 0.60f,
        ),
        SpecimenDef(
            id = "domino_slab",
            displayName = "Cobalt Domino Tile",
            usdzAsset = "asset://models/domino_slab.usdz",
            widthM = 0.055f,
            heightM = 0.34f,
            depthM = 0.17f,
            massKg = 1.2f,
            restitution = 0.22f,
            staticFriction = 0.48f,
            dynamicFriction = 0.38f,
        ),
        SpecimenDef(
            id = "elastic_cube",
            displayName = "Elastomer Bounce Cube",
            usdzAsset = "asset://models/elastic_cube.usdz",
            widthM = 0.18f,
            heightM = 0.18f,
            depthM = 0.18f,
            massKg = 1.5f,
            restitution = 0.88f,
            staticFriction = 0.50f,
            dynamicFriction = 0.42f,
        ),
        SpecimenDef(
            id = "copper_core",
            displayName = "6.5 kg Copper Keystone",
            usdzAsset = "asset://models/copper_core.usdz",
            widthM = 0.18f,
            heightM = 0.18f,
            depthM = 0.18f,
            massKg = 6.5f,
            restitution = 0.18f,
            staticFriction = 0.64f,
            dynamicFriction = 0.52f,
        ),
    )

    private val byId = items.associateBy { it.id }
    fun get(id: String): SpecimenDef = byId[id] ?: items.first()
}
