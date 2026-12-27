package com.achbj.gravitas

import com.achbj.gravitas.engine.GravitasPhysicsEngine
import com.achbj.gravitas.model.BodyRuntimePose
import com.achbj.gravitas.model.LabExperiment
import com.achbj.gravitas.model.LabFindingSeverity
import com.achbj.gravitas.model.PlanetGravity
import com.achbj.gravitas.model.SpecimenCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GravitasPhysicsEngineTest {

    @Test
    fun allThreeExperimentsBuildValidNonEmptyBenchLayouts() {
        LabExperiment.entries.forEach { exp ->
            val bodies = GravitasPhysicsEngine.buildExperimentBodies(exp, reinforced = false)
            assertTrue("Experiment $exp must spawn >= 4 dynamic bodies", bodies.size >= 4)
            assertTrue(
                "All bodies in $exp must start above tabletop (${GravitasPhysicsEngine.TABLE_TOP_Y}m)",
                bodies.all { it.y >= GravitasPhysicsEngine.TABLE_TOP_Y },
            )
            assertTrue(
                "Entity names must never contain hyphens (SDK requirement)",
                bodies.all { !it.id.contains('-') },
            )
        }
    }

    @Test
    fun reinforcedArchAddsHeavyButtressMass() {
        val standard = GravitasPhysicsEngine.buildExperimentBodies(LabExperiment.ARCH_STRIKE, reinforced = false)
        val reinforced = GravitasPhysicsEngine.buildExperimentBodies(LabExperiment.ARCH_STRIKE, reinforced = true)
        assertTrue("Reinforced arch should have more structural blocks", reinforced.size > standard.size)
        val massStd = standard.sumOf { SpecimenCatalog.get(it.specimenId).massKg.toDouble() }
        val massReinf = reinforced.sumOf { SpecimenCatalog.get(it.specimenId).massKg.toDouble() }
        assertTrue("Reinforced arch mass ($massReinf) should exceed standard ($massStd)", massReinf > massStd)
    }

    @Test
    fun telemetryAccuratelyComputesCollapseIntegrityAndEnergy() {
        val bodies = GravitasPhysicsEngine.buildExperimentBodies(LabExperiment.ARCH_STRIKE)
        // Simulate 5 of 9 structural blocks knocked 0.45m sideways at 2.0 m/s
        val poses = bodies.mapIndexed { idx, spec ->
            val knocked = idx < 5
            BodyRuntimePose(
                id = spec.id,
                specimenId = spec.specimenId,
                x = spec.x + if (knocked) 0.45f else 0.0f,
                y = spec.y,
                z = spec.z,
                speedMs = if (knocked) 2.0f else 0.0f,
                isStructural = spec.isStructural,
                initialX = spec.x,
                initialY = spec.y,
                initialZ = spec.z,
            )
        }
        val telemetry = GravitasPhysicsEngine.computeTelemetry(
            experiment = LabExperiment.ARCH_STRIKE,
            planet = PlanetGravity.EARTH,
            poses = poses,
            collisionCount = 14,
            peakImpulseNs = 28.4f,
            shotsFired = 1,
        )
        assertEquals(5, telemetry.displacedCount)
        assertTrue("Integrity should drop below 50% on 5/9 collapse, got ${telemetry.structuralIntegrityPct}", telemetry.structuralIntegrityPct < 50)
        assertTrue("Kinetic energy should be positive when blocks move", telemetry.kineticEnergyJ > 10f)
        assertTrue("Potential energy should be positive under Earth gravity", telemetry.potentialEnergyJ > 10f)

        val report = GravitasPhysicsEngine.analyzeDeterministic(telemetry)
        assertTrue(
            "Report should flag CRITICAL collapse severity",
            report.findings.any { it.severity == LabFindingSeverity.CRITICAL },
        )
    }

    @Test
    fun zeroGravityYieldsZeroPotentialEnergyAndLaunchersCarryVelocity() {
        val bodies = GravitasPhysicsEngine.buildExperimentBodies(LabExperiment.GRAVITY_BOUNCE)
        val poses = bodies.map {
            BodyRuntimePose(it.id, it.specimenId, it.x, it.y, it.z, 0f, it.isStructural, it.x, it.y, it.z)
        }
        val zeroG = GravitasPhysicsEngine.computeTelemetry(
            LabExperiment.GRAVITY_BOUNCE, PlanetGravity.ZERO_G, poses, 0, 0f, 0
        )
        assertEquals(0.0f, zeroG.potentialEnergyJ, 0.001f)

        val cannonball = GravitasPhysicsEngine.buildProjectileSpec(LabExperiment.ARCH_STRIKE, 1)
        assertTrue("Cannonball must launch with high positive +X velocity", (cannonball.initialLinearVelocity?.first ?: 0f) > 5f)
    }
}
