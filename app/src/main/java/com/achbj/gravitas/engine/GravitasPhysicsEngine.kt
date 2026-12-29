package com.achbj.gravitas.engine

import com.achbj.gravitas.model.AiArchitectResponse
import com.achbj.gravitas.model.BlockDisplacement
import com.achbj.gravitas.model.BlueprintBlock
import com.achbj.gravitas.model.BodyRuntimePose
import com.achbj.gravitas.model.CannonConfig
import com.achbj.gravitas.model.EngineeringChallenge
import com.achbj.gravitas.model.LabBodySpec
import com.achbj.gravitas.model.LabFinding
import com.achbj.gravitas.model.LabFindingSeverity
import com.achbj.gravitas.model.MissionStatus
import com.achbj.gravitas.model.PhysicsLabTelemetry
import com.achbj.gravitas.model.PlanetGravity
import com.achbj.gravitas.model.SpecimenCatalog
import com.achbj.gravitas.model.StructuralBlueprint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class KinematicLaunch(
    val muzzleX: Float,
    val muzzleY: Float,
    val muzzleZ: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
)

/**
 * Classical mechanics kinematics, live gravity-curved trajectory preview, baseline/redesigned
 * engineering blueprints, and real-time structural integrity & mission scoring engine.
 */
object GravitasPhysicsEngine {
    const val TABLE_TOP_Y = StructureCompiler.TABLE_TOP_Y
    const val BENCH_Z = StructureCompiler.BENCH_Z
    const val CANNON_X = -0.96f
    const val CANNON_PIVOT_Y = TABLE_TOP_Y + 0.24f // 1.00 m
    const val BARREL_LENGTH_M = 0.54f

    fun computeLaunchKinematics(cannon: CannonConfig): KinematicLaunch {
        val elevRad = cannon.elevationDeg * (PI / 180.0)
        val yawRad = cannon.yawDeg * (PI / 180.0)
        val cosE = cos(elevRad).toFloat()
        val sinE = sin(elevRad).toFloat()
        val cosY = cos(yawRad).toFloat()
        val sinY = sin(yawRad).toFloat()

        val dirX = cosE * cosY
        val dirY = sinE
        val dirZ = -cosE * sinY

        // Spawn projectile slightly clear of barrel tip so it never clips pedestal
        val spawnDist = BARREL_LENGTH_M + 0.04f
        return KinematicLaunch(
            muzzleX = CANNON_X + dirX * spawnDist,
            muzzleY = CANNON_PIVOT_Y + dirY * spawnDist,
            muzzleZ = BENCH_Z + dirZ * spawnDist,
            vx = cannon.speedMs * dirX,
            vy = cannon.speedMs * dirY,
            vz = cannon.speedMs * dirZ,
        )
    }

    /**
     * Exact parabolic trajectory points p(t) = p0 + v0*t + 0.5*g*t^2 for live 3D glowing preview arc!
     * Visibly bends in real time when switching Earth (-9.81) -> Mars (-3.72) -> Moon (-1.62) -> Zero-G (0.0).
     */
    fun computeTrajectoryPoints(
        cannon: CannonConfig,
        planet: PlanetGravity,
        dotCount: Int = 8,
        dtStepSec: Float = 0.035f,
    ): List<Triple<Float, Float, Float>> {
        val k = computeLaunchKinematics(cannon)
        val g = planet.gravityY
        return (1..dotCount).map { i ->
            val t = i * dtStepSec
            val px = k.muzzleX + k.vx * t
            val py = (k.muzzleY + k.vy * t + 0.5f * g * t * t).coerceAtLeast(TABLE_TOP_Y + 0.02f)
            val pz = k.muzzleZ + k.vz * t
            Triple(px, py, pz)
        }
    }

    fun buildProjectileSpec(cannon: CannonConfig, shotIndex: Int): LabBodySpec {
        val k = computeLaunchKinematics(cannon)
        // Sphere mesh origin is at bottom (y=0..0.20), so subtract radius 0.10m so sphere center matches muzzleY
        return LabBodySpec(
            id = "cannonball_$shotIndex",
            specimenId = "steel_sphere",
            x = k.muzzleX,
            y = max(TABLE_TOP_Y + 0.02f, k.muzzleY - 0.10f),
            z = k.muzzleZ,
            role = "projectile",
            isStructural = false,
            initialLinearVelocity = Triple(k.vx, k.vy, k.vz),
            initialAngularVelocity = Triple(0f, 0f, -14f),
        )
    }

    fun baselineBlueprint(challenge: EngineeringChallenge): StructuralBlueprint =
        when (challenge) {
            EngineeringChallenge.AQUEDUCT_REACTOR -> StructuralBlueprint(
                generation = 1,
                name = "Unbraced Aqueduct (Gen 1)",
                sourceLabel = "Baseline Challenge",
                rationale = "Single-span stone aqueduct holding the Sapphire Reactor Core with zero forward shielding — vulnerable to direct pier shear.",
                blocks = listOf(
                    BlueprintBlock("pier_front", "stone_pier", x = 0.06f, z = BENCH_Z, tier = 0, role = "pier"),
                    BlueprintBlock("pier_rear", "stone_pier", x = 0.52f, z = BENCH_Z, tier = 0, role = "pier"),
                    BlueprintBlock("girder_deck", "steel_girder", x = 0.29f, z = BENCH_Z, tier = 1, role = "deck"),
                    BlueprintBlock("reactor_core", "reactor_core", x = 0.29f, z = BENCH_Z, tier = 2, role = "core"),
                ),
            )
            EngineeringChallenge.LUNAR_FORTRESS -> StructuralBlueprint(
                generation = 1,
                name = "Lunar Pedestal (Gen 1)",
                sourceLabel = "Baseline Challenge",
                rationale = "Lightweight single-span lunar outpost tested under 0.17 g micro-gravity where low friction amplifies sliding.",
                blocks = listOf(
                    BlueprintBlock("lunar_pier_l", "stone_pier", x = 0.10f, z = BENCH_Z, tier = 0, role = "pier"),
                    BlueprintBlock("lunar_pier_r", "stone_pier", x = 0.54f, z = BENCH_Z, tier = 0, role = "pier"),
                    BlueprintBlock("lunar_deck", "steel_girder", x = 0.32f, z = BENCH_Z, tier = 1, role = "deck"),
                    BlueprintBlock("reactor_core", "reactor_core", x = 0.32f, z = BENCH_Z, tier = 2, role = "core"),
                ),
            )
            EngineeringChallenge.DOMINO_CHAIN -> StructuralBlueprint(
                generation = 1,
                name = "6-Monolith Momentum Line",
                sourceLabel = "Momentum Lab",
                rationale = "6 beveled ceramic monoliths spaced at 0.19 m intervals transferring kinetic momentum toward the end-stop reactor core.",
                blocks = (0 until 6).map { i ->
                    BlueprintBlock("domino_${i + 1}", "domino_monolith", x = -0.22f + i * 0.19f, z = BENCH_Z, tier = 0, role = "domino")
                } + BlueprintBlock("reactor_core", "reactor_core", x = 0.90f, z = BENCH_Z, tier = 0, role = "core"),
            )
        }

    /**
     * Deterministic fortified blueprint (also serves as offline fallback when GEMINI_API_KEY is unset).
     * Places a sacrificial chevron shock-bumper + heavy walnut ballast shield directly on the
     * cannon impact axis while shifting and double-bracing the reactor aqueduct behind it.
     */
    fun fortifiedRedesignBlueprint(
        challenge: EngineeringChallenge,
        nextGeneration: Int,
        sourceLabel: String = "Mechanics Architect",
        customRationale: String? = null,
    ): StructuralBlueprint =
        when (challenge) {
            EngineeringChallenge.DOMINO_CHAIN -> StructuralBlueprint(
                generation = nextGeneration,
                name = "Damped Domino Shield (Gen $nextGeneration)",
                sourceLabel = sourceLabel,
                rationale = customRationale ?: "Inserted heavy walnut blast-arrestor and shock bumper before the reactor core to halt momentum cascade.",
                blocks = listOf(
                    BlueprintBlock("domino_1", "domino_monolith", x = -0.22f, z = BENCH_Z, tier = 0, role = "domino"),
                    BlueprintBlock("domino_2", "domino_monolith", x = -0.03f, z = BENCH_Z, tier = 0, role = "domino"),
                    BlueprintBlock("domino_3", "domino_monolith", x = 0.16f, z = BENCH_Z, tier = 0, role = "domino"),
                    BlueprintBlock("shield_bumper", "shock_bumper", x = 0.38f, z = BENCH_Z, tier = 0, role = "bumper"),
                    BlueprintBlock("shield_ballast", "walnut_block", x = 0.62f, z = BENCH_Z, tier = 0, role = "ballast"),
                    BlueprintBlock("reactor_core", "reactor_core", x = 0.88f, z = BENCH_Z, tier = 0, role = "core"),
                ),
            )
            else -> StructuralBlueprint(
                generation = nextGeneration,
                name = "Bumper-Shielded Citadel (Gen $nextGeneration)",
                sourceLabel = sourceLabel,
                rationale = customRationale ?: "Added sacrificial chevron elastomer shock bumper & 6.8 kg walnut blast wall ahead of a setback double-pier steel aqueduct to absorb >70% impact momentum.",
                blocks = listOf(
                    // Forward sacrificial blast shield on cannon line-of-fire
                    BlueprintBlock("shield_ballast_base", "walnut_block", x = -0.16f, z = BENCH_Z, tier = 0, role = "ballast"),
                    BlueprintBlock("shield_bumper_top", "shock_bumper", x = -0.16f, z = BENCH_Z, tier = 1, role = "bumper"),
                    // Setback fortified aqueduct with center heavy counterweight ballast
                    BlueprintBlock("pier_front", "stone_pier", x = 0.30f, z = BENCH_Z, tier = 0, role = "pier"),
                    BlueprintBlock("center_ballast", "walnut_block", x = 0.54f, z = BENCH_Z, tier = 0, role = "ballast"),
                    BlueprintBlock("pier_rear", "stone_pier", x = 0.78f, z = BENCH_Z, tier = 0, role = "pier"),
                    BlueprintBlock("girder_deck", "steel_girder", x = 0.54f, z = BENCH_Z, tier = 1, role = "deck"),
                    BlueprintBlock("reactor_core", "reactor_core", x = 0.54f, z = BENCH_Z, tier = 2, role = "core"),
                ),
            )
        }

    fun computeTelemetry(
        challenge: EngineeringChallenge,
        planet: PlanetGravity,
        cannon: CannonConfig,
        blueprint: StructuralBlueprint,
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
        var coreIntact = true
        var coreDrop = 0f
        val dispList = mutableListOf<BlockDisplacement>()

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
                val drop = max(0f, p.initialY - p.y)
                val threshold = if (p.role == "domino") 0.08f else 0.11f
                val isToppled = drift > threshold || drop > 0.10f || p.y < TABLE_TOP_Y - 0.08f
                if (isToppled) displaced++

                dispList += BlockDisplacement(
                    id = p.id,
                    specimenId = p.specimenId,
                    role = p.role,
                    driftMeters = round2(drift),
                    dropMeters = round2(drop),
                    toppled = isToppled,
                )

                if (p.role == "core" || p.specimenId == "reactor_core") {
                    coreDrop = drop
                    // Core fails if it drops > 14 cm off its deck or drifts > 22 cm (weightless upward float in Zero-G stays intact)
                    coreIntact = if (planet == PlanetGravity.ZERO_G) {
                        p.y >= TABLE_TOP_Y - 0.04f
                    } else {
                        drop < 0.14f && drift < 0.22f && p.y >= TABLE_TOP_Y - 0.04f
                    }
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

        val status = when {
            shotsFired == 0 && integrity >= 95 -> MissionStatus.READY
            shotsFired > 0 && coreIntact -> MissionStatus.PASSED
            !coreIntact -> MissionStatus.FAILED
            else -> MissionStatus.READY
        }

        return PhysicsLabTelemetry(
            challenge = challenge,
            planet = planet,
            cannon = cannon,
            generation = blueprint.generation,
            blueprintName = blueprint.name,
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
            reactorCoreIntact = coreIntact,
            reactorDropMeters = round2(coreDrop),
            missionStatus = status,
            shotsFired = shotsFired,
            displacements = dispList,
        )
    }

    fun analyzeDeterministic(
        telemetry: PhysicsLabTelemetry,
        blueprint: StructuralBlueprint,
        sourceLabel: String = blueprint.sourceLabel,
    ): AiArchitectResponse {
        val findings = mutableListOf<LabFinding>()

        // 1. Reactor Core objective finding
        findings += LabFinding(
            id = "core_status",
            severity = when (telemetry.missionStatus) {
                MissionStatus.PASSED -> LabFindingSeverity.PASS
                MissionStatus.READY -> LabFindingSeverity.PASS
                MissionStatus.FAILED -> LabFindingSeverity.CRITICAL
            },
            title = when (telemetry.missionStatus) {
                MissionStatus.READY -> "Structure balanced at static equilibrium"
                MissionStatus.PASSED -> "Sapphire Reactor Core survived strike!"
                MissionStatus.FAILED -> "Reactor Core dropped ${"%.2f".format(telemetry.reactorDropMeters)} m!"
            },
            detail = when (telemetry.missionStatus) {
                MissionStatus.READY -> "All ${telemetry.structuralTotal} blocks contact-snapped on bench. Ready for ${"%.1f".format(telemetry.cannon.momentumNs)} N·s impact."
                MissionStatus.PASSED -> "Forward bumper & bracing absorbed ${"%.1f".format(telemetry.peakImpulseNs)} N·s peak impulse while keeping core seated."
                MissionStatus.FAILED -> "Direct lateral shear knocked ${telemetry.displacedCount}/${telemetry.structuralTotal} elements off datum — tap AI Redesign to fortify."
            },
            metric = telemetry.missionStatus.badgeText,
        )

        // 2. Impact & Cannon Momentum finding
        findings += LabFinding(
            id = "impact_momentum",
            severity = if (telemetry.collisionCount > 0 && !telemetry.reactorCoreIntact) {
                LabFindingSeverity.WARNING
            } else {
                LabFindingSeverity.PASS
            },
            title = if (telemetry.shotsFired > 0) "Rail-cannon strike logged" else "Cannon armed (${telemetry.cannon.elevationDeg.roundToInt()}° · ${"%.1f".format(telemetry.cannon.speedMs)} m/s)",
            detail = if (telemetry.shotsFired > 0) {
                "Shot #${telemetry.shotsFired} delivered ${"%.0f".format(telemetry.cannon.muzzleKineticJ)} J muzzle KE across ${telemetry.collisionCount} ECS contacts (peak ${"%.1f".format(telemetry.peakImpulseNs)} N·s)."
            } else {
                "Muzzle energy ${"%.0f".format(telemetry.cannon.muzzleKineticJ)} J (${"%.1f".format(telemetry.cannon.momentumNs)} N·s) under ${telemetry.planet.label} (${telemetry.planet.gRatio})."
            },
            metric = "${telemetry.collisionCount} hits",
        )

        // 3. Structural Blueprint provenance
        findings += LabFinding(
            id = "blueprint_gen",
            severity = LabFindingSeverity.PASS,
            title = blueprint.name,
            detail = blueprint.rationale,
            metric = "Gen ${blueprint.generation}",
        )

        val headline = when (telemetry.missionStatus) {
            MissionStatus.READY -> "Gen ${blueprint.generation} standing at ${telemetry.structuralIntegrityPct}%"
            MissionStatus.PASSED -> "Gen ${blueprint.generation} survived (${telemetry.structuralIntegrityPct}%)"
            MissionStatus.FAILED -> "Gen ${blueprint.generation} failed — redesign needed"
        }

        val recommendation = when (telemetry.missionStatus) {
            MissionStatus.FAILED -> "Tap AI Redesign & Build to synthesize a shock-shielded Gen ${blueprint.generation + 1} blueprint."
            MissionStatus.PASSED -> "Try increasing cannon velocity or switching to Moon (-1.62) / Zero-G (0.00)!"
            MissionStatus.READY -> "Adjust cannon angle/speed along the cyan arc and tap Fire Cannon."
        }

        return AiArchitectResponse(
            sourceLabel = sourceLabel,
            headline = headline,
            diagnosis = blueprint.rationale,
            recommendation = recommendation,
            findings = findings,
            proposedBlueprint = fortifiedRedesignBlueprint(telemetry.challenge, blueprint.generation + 1),
        )
    }

    private fun round1(v: Float): Float = (v * 10f).roundToInt() / 10f
    private fun round2(v: Float): Float = (v * 100f).roundToInt() / 100f
}
