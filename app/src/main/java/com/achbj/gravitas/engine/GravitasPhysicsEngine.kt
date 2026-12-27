package com.achbj.gravitas.engine

import com.achbj.gravitas.model.BodyRuntimePose
import com.achbj.gravitas.model.LabAiReport
import com.achbj.gravitas.model.LabBodySpec
import com.achbj.gravitas.model.LabExperiment
import com.achbj.gravitas.model.LabFinding
import com.achbj.gravitas.model.LabFindingSeverity
import com.achbj.gravitas.model.PhysicsLabTelemetry
import com.achbj.gravitas.model.PlanetGravity
import com.achbj.gravitas.model.SpecimenCatalog
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Deterministic 3D rigid-body layout generator and classical mechanics telemetry analyzer.
 * Bench tabletop sits at y = TABLE_TOP_Y (0.76 m) centered at (0, 0, BENCH_Z = -2.18 m).
 */
object GravitasPhysicsEngine {
    const val TABLE_TOP_Y = 0.76f
    const val BENCH_Z = -2.36f

    fun buildExperimentBodies(experiment: LabExperiment, reinforced: Boolean = false): List<LabBodySpec> =
        when (experiment) {
            LabExperiment.ARCH_STRIKE -> buildArchTower(reinforced)
            LabExperiment.DOMINO_CASCADE -> buildDominoLine()
            LabExperiment.GRAVITY_BOUNCE -> buildBounceDropLineup()
        }

    /**
     * 2-tier post-and-lintel stone & walnut arch positioned on the right-center of the optical bench
     * so the left-side cannonball has a clear 1.1 m runway for high-velocity impact.
     */
    private fun buildArchTower(reinforced: Boolean): List<LabBodySpec> {
        val cx = 0.24f
        val y0 = TABLE_TOP_Y
        val beam1Y = y0 + 0.34f
        val tier2PillarY = beam1Y + 0.08f
        val beam2Y = tier2PillarY + 0.34f
        val crownY = beam2Y + 0.08f

        val bodies = mutableListOf(
            // Tier 1: Left & right basalt columns
            LabBodySpec("pillar_t1_l", "slate_pillar", x = cx - 0.20f, y = y0, z = BENCH_Z),
            LabBodySpec("pillar_t1_r", "slate_pillar", x = cx + 0.20f, y = y0, z = BENCH_Z),
            // Tier 1 lintel beam
            LabBodySpec("beam_t1", "timber_beam", x = cx, y = beam1Y, z = BENCH_Z),
            // Tier 2: Upper basalt columns
            LabBodySpec("pillar_t2_l", "slate_pillar", x = cx - 0.18f, y = tier2PillarY, z = BENCH_Z),
            LabBodySpec("pillar_t2_r", "slate_pillar", x = cx + 0.18f, y = tier2PillarY, z = BENCH_Z),
            // Tier 2 lintel beam
            LabBodySpec("beam_t2", "timber_beam", x = cx, y = beam2Y, z = BENCH_Z),
            // Crown masonry & heavy copper keystone
            LabBodySpec("keystone_copper", "copper_core", x = cx, y = crownY, z = BENCH_Z),
            // Flanking oak counter-blocks on bench
            LabBodySpec("buttress_back", "oak_block", x = cx + 0.46f, y = y0, z = BENCH_Z),
            LabBodySpec("elastic_marker", "elastic_cube", x = cx + 0.46f, y = y0 + 0.16f, z = BENCH_Z),
        )
        if (reinforced) {
            // Reinforced mode adds heavy front & rear buttress oak blocks bracing Tier 1 columns
            bodies += LabBodySpec("brace_front", "oak_block", x = cx - 0.44f, y = y0, z = BENCH_Z)
            bodies += LabBodySpec("brace_mid", "copper_core", x = cx, y = y0, z = BENCH_Z)
        }
        return bodies
    }

    /**
     * 7 evenly spaced cobalt & ivory domino tiles across the optical bench (spacing = 0.20 m < 0.34 m height).
     */
    private fun buildDominoLine(): List<LabBodySpec> {
        val y0 = TABLE_TOP_Y + 0.004f
        val startX = -0.58f
        val spacing = 0.21f
        return (0 until 7).map { idx ->
            LabBodySpec(
                id = "domino_${idx + 1}",
                specimenId = "domino_slab",
                x = startX + idx * spacing,
                y = y0,
                z = BENCH_Z,
                yawDeg = 0f,
                isStructural = true,
            )
        }
    }

    /**
     * 4 distinct materials staged 0.72 m above the bench to compare mass, gravity & coefficient of restitution.
     */
    private fun buildBounceDropLineup(): List<LabBodySpec> {
        val dropY = TABLE_TOP_Y + 0.72f
        return listOf(
            LabBodySpec("drop_steel", "steel_sphere", x = -0.60f, y = dropY, z = BENCH_Z, isStructural = true),
            LabBodySpec("drop_elastic", "elastic_cube", x = -0.20f, y = dropY, z = BENCH_Z, isStructural = true),
            LabBodySpec("drop_oak", "oak_block", x = 0.22f, y = dropY, z = BENCH_Z, isStructural = true),
            LabBodySpec("drop_copper", "copper_core", x = 0.62f, y = dropY, z = BENCH_Z, isStructural = true),
        )
    }

    fun buildProjectileSpec(experiment: LabExperiment, shotIndex: Int): LabBodySpec =
        when (experiment) {
            LabExperiment.ARCH_STRIKE -> LabBodySpec(
                id = "cannonball_$shotIndex",
                specimenId = "steel_sphere",
                x = -0.92f,
                y = TABLE_TOP_Y + 0.42f + ((shotIndex % 2) * 0.10f),
                z = BENCH_Z,
                isStructural = false,
                initialLinearVelocity = Triple(6.0f, 0.35f, 0f),
                initialAngularVelocity = Triple(0f, 0f, -14f),
            )
            LabExperiment.DOMINO_CASCADE -> LabBodySpec(
                id = "initiator_ball_$shotIndex",
                specimenId = "steel_sphere",
                x = -0.92f,
                y = TABLE_TOP_Y + 0.18f,
                z = BENCH_Z,
                isStructural = false,
                initialLinearVelocity = Triple(4.2f, 0.10f, 0f),
                initialAngularVelocity = Triple(0f, 0f, -10f),
            )
            LabExperiment.GRAVITY_BOUNCE -> LabBodySpec(
                id = "bonus_elastic_$shotIndex",
                specimenId = "elastic_cube",
                x = -0.35f + (shotIndex % 4) * 0.25f,
                y = TABLE_TOP_Y + 0.92f,
                z = BENCH_Z,
                isStructural = false,
                initialLinearVelocity = Triple(0.35f, -0.5f, 0f),
                initialAngularVelocity = Triple(2.5f, 1.5f, -2.0f),
            )
        }

    fun computeTelemetry(
        experiment: LabExperiment,
        planet: PlanetGravity,
        poses: List<BodyRuntimePose>,
        collisionCount: Int,
        peakImpulseNs: Float,
        shotsFired: Int,
    ): PhysicsLabTelemetry {
        var totalMass = 0f
        var kineticJ = 0f
        var potentialJ = 0f
        var peakSpeed = 0f
        var structuralTotal = 0
        var displaced = 0

        val gMag = abs(planet.gravityY)
        poses.forEach { p ->
            val def = SpecimenCatalog.get(p.specimenId)
            totalMass += def.massKg
            kineticJ += 0.5f * def.massKg * p.speedMs * p.speedMs
            val heightAboveTable = max(0f, p.y - TABLE_TOP_Y)
            potentialJ += def.massKg * gMag * heightAboveTable
            if (p.speedMs > peakSpeed) peakSpeed = p.speedMs
            if (p.isStructural) {
                structuralTotal++
                val dx = p.x - p.initialX
                val dy = p.y - p.initialY
                val dz = p.z - p.initialZ
                val drift = sqrt(dx * dx + dy * dy + dz * dz)
                val threshold = if (experiment == LabExperiment.DOMINO_CASCADE) 0.10f else 0.14f
                if (drift > threshold || p.y < TABLE_TOP_Y - 0.12f) {
                    displaced++
                }
            }
        }
        val integrity = if (structuralTotal == 0) {
            100
        } else {
            (((structuralTotal - displaced).toFloat() / structuralTotal.toFloat()) * 100f)
                .roundToInt()
                .coerceIn(0, 100)
        }

        fun round1(v: Float): Float = (v * 10f).roundToInt() / 10f

        return PhysicsLabTelemetry(
            experiment = experiment,
            planet = planet,
            activeDynamicCount = poses.size,
            totalMassKg = round1(totalMass),
            collisionCount = collisionCount,
            peakImpulseNs = round1(peakImpulseNs),
            kineticEnergyJ = round1(kineticJ),
            potentialEnergyJ = round1(potentialJ),
            peakSpeedMs = round1(peakSpeed),
            structuralIntegrityPct = integrity,
            displacedCount = displaced,
            structuralTotal = structuralTotal,
            shotsFired = shotsFired,
        )
    }

    fun analyzeDeterministic(
        telemetry: PhysicsLabTelemetry,
        sourceLabel: String = "Mechanics Solver",
    ): LabAiReport {
        val findings = mutableListOf<LabFinding>()
        val p = telemetry.planet

        // 1. Structural integrity finding
        val integritySev = when {
            telemetry.structuralIntegrityPct >= 85 -> LabFindingSeverity.INFO
            telemetry.structuralIntegrityPct >= 50 -> LabFindingSeverity.WARNING
            else -> LabFindingSeverity.CRITICAL
        }
        findings += LabFinding(
            id = "integrity",
            severity = integritySev,
            title = when (integritySev) {
                LabFindingSeverity.INFO -> "Structure holding static equilibrium"
                LabFindingSeverity.WARNING -> "Partial buckling under lateral shear"
                LabFindingSeverity.CRITICAL -> "Catastrophic structural collapse"
            },
            detail = "${telemetry.displacedCount} of ${telemetry.structuralTotal} load-bearing elements displaced off datum.",
            metric = "${telemetry.structuralIntegrityPct}% intact",
        )

        // 2. Momentum & collision impulse finding
        findings += LabFinding(
            id = "impulse",
            severity = if (telemetry.peakImpulseNs > 12f) LabFindingSeverity.WARNING else LabFindingSeverity.INFO,
            title = if (telemetry.collisionCount > 0) "Active rigid-body impact chain" else "Awaiting projectile impact",
            detail = if (telemetry.collisionCount > 0) {
                "Recorded ${telemetry.collisionCount} native ECS contact events with peak impulse ${"%.1f".format(telemetry.peakImpulseNs)} N·s."
            } else {
                "Tap ${telemetry.experiment.actionLabel} to inject kinetic momentum (p = m·v) into the bench."
            },
            metric = "${telemetry.collisionCount} hits",
        )

        // 3. Gravitational field & energy regime
        findings += LabFinding(
            id = "gravity_energy",
            severity = if (p == PlanetGravity.ZERO_G) LabFindingSeverity.WARNING else LabFindingSeverity.INFO,
            title = "${p.label} gravity field (${p.gRatio})",
            detail = "System holds ${"%.1f".format(telemetry.potentialEnergyJ)} J gravitational potential and ${"%.1f".format(telemetry.kineticEnergyJ)} J kinetic energy.",
            metric = "${"%.2f".format(p.gravityY)} m/s²",
        )

        val headline = when {
            p == PlanetGravity.ZERO_G -> "Orbital Zero-G drift active"
            telemetry.structuralIntegrityPct < 60 -> "Arch shear failure verified (${telemetry.structuralIntegrityPct}%)"
            telemetry.shotsFired > 0 -> "Impact logged (${telemetry.collisionCount} collisions)"
            else -> "${telemetry.experiment.title} ready on ${p.label}"
        }

        val recommendation = when {
            telemetry.structuralIntegrityPct < 75 -> "Tap Reinforce Arch to brace Tier-1 columns with oak buttresses & copper ballast."
            p == PlanetGravity.EARTH -> "Try switching to Moon (-1.62 m/s²) or Zero-G (0.00 m/s²) and firing again to compare trajectories."
            else -> "Compare peak impulse and collapse speed across Earth, Mars, Moon, and Zero-G."
        }

        return LabAiReport(
            sourceLabel = sourceLabel,
            headline = headline,
            summary = "Tracking ${telemetry.activeDynamicCount} rigid bodies (${"%.1f".format(telemetry.totalMassKg)} kg) at ${"%.2f".format(p.gravityY)} m/s².",
            recommendation = recommendation,
            findings = findings,
        )
    }
}
