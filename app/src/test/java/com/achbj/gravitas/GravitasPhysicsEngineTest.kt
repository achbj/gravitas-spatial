package com.achbj.gravitas

import com.achbj.gravitas.engine.GravitasPhysicsEngine
import com.achbj.gravitas.engine.StructureCompiler
import com.achbj.gravitas.model.BodyRuntimePose
import com.achbj.gravitas.model.CannonConfig
import com.achbj.gravitas.model.EngineeringChallenge
import com.achbj.gravitas.model.MissionStatus
import com.achbj.gravitas.model.PlanetGravity
import com.achbj.gravitas.model.SpecimenCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GravitasPhysicsEngineTest {

    @Test
    fun structureCompilerSnapsAllTiersToExactZeroGapContact() {
        val bp = GravitasPhysicsEngine.baselineBlueprint(EngineeringChallenge.AQUEDUCT_REACTOR)
        val compiled = StructureCompiler.compile(bp)
        val pier = compiled.first { it.id == "pier_front" }
        val girder = compiled.first { it.id == "girder_deck" }
        val core = compiled.first { it.id == "reactor_core" }

        assertEquals(StructureCompiler.TABLE_TOP_Y, pier.y, 0.0001f)
        assertEquals(StructureCompiler.TABLE_TOP_Y + SpecimenCatalog.get("stone_pier").heightM, girder.y, 0.0001f)
        assertEquals(
            StructureCompiler.TABLE_TOP_Y + SpecimenCatalog.get("stone_pier").heightM + SpecimenCatalog.get("steel_girder").heightM,
            core.y,
            0.0001f,
        )
        assertTrue("No entity names may contain hyphens", compiled.none { it.id.contains('-') })
    }

    @Test
    fun trajectoryArcBendsPhysicallyAcrossPlanetaryGravities() {
        val cannon = CannonConfig(elevationDeg = 12f, speedMs = 6.0f)
        val earthArc = GravitasPhysicsEngine.computeTrajectoryPoints(cannon, PlanetGravity.EARTH)
        val moonArc = GravitasPhysicsEngine.computeTrajectoryPoints(cannon, PlanetGravity.MOON)
        val zeroGArc = GravitasPhysicsEngine.computeTrajectoryPoints(cannon, PlanetGravity.ZERO_G)

        assertTrue(
            "Zero-G arc endpoint (${zeroGArc.last().second}) must stay higher than Moon (${moonArc.last().second})",
            zeroGArc.last().second > moonArc.last().second,
        )
        assertTrue(
            "Moon arc endpoint (${moonArc.last().second}) must stay higher than Earth (${earthArc.last().second})",
            moonArc.last().second > earthArc.last().second,
        )
    }

    @Test
    fun fortifiedBlueprintIncludesForwardShockBumperAndCore() {
        val gen2 = GravitasPhysicsEngine.fortifiedRedesignBlueprint(EngineeringChallenge.AQUEDUCT_REACTOR, 2)
        val compiled = StructureCompiler.compile(gen2)
        assertTrue("Gen 2 must include shock_bumper", compiled.any { it.specimenId == "shock_bumper" })
        assertTrue("Gen 2 must preserve reactor_core", compiled.any { it.specimenId == "reactor_core" })
        val bumper = compiled.first { it.specimenId == "shock_bumper" }
        val core = compiled.first { it.specimenId == "reactor_core" }
        assertTrue("Shock bumper (${bumper.x}) must sit ahead of reactor core (${core.x}) on cannon axis", bumper.x < core.x)
    }

    @Test
    fun missionScoringDistinguishesCoreLostVsCoreSaved() {
        val bp = GravitasPhysicsEngine.baselineBlueprint(EngineeringChallenge.AQUEDUCT_REACTOR)
        val compiled = StructureCompiler.compile(bp)

        // Scenario A: Core dropped off aqueduct -> FAILED
        val failedPoses = compiled.map { spec ->
            val isCore = spec.specimenId == "reactor_core"
            BodyRuntimePose(
                id = spec.id,
                specimenId = spec.specimenId,
                role = spec.role,
                x = spec.x + if (isCore) 0.35f else 0.18f,
                y = if (isCore) StructureCompiler.TABLE_TOP_Y else spec.y,
                z = spec.z,
                speedMs = 1.2f,
                isStructural = true,
                initialX = spec.x,
                initialY = spec.y,
                initialZ = spec.z,
            )
        }
        val failedTel = GravitasPhysicsEngine.computeTelemetry(
            EngineeringChallenge.AQUEDUCT_REACTOR, PlanetGravity.EARTH, CannonConfig(), bp, failedPoses, 18, 44.5f, 1
        )
        assertFalse("Dropped core should fail mission", failedTel.reactorCoreIntact)
        assertEquals(MissionStatus.FAILED, failedTel.missionStatus)

        // Scenario B: Core remained seated after shot -> PASSED
        val savedPoses = compiled.map { spec ->
            BodyRuntimePose(
                id = spec.id,
                specimenId = spec.specimenId,
                role = spec.role,
                x = spec.x + 0.02f,
                y = spec.y,
                z = spec.z,
                speedMs = 0f,
                isStructural = true,
                initialX = spec.x,
                initialY = spec.y,
                initialZ = spec.z,
            )
        }
        val savedTel = GravitasPhysicsEngine.computeTelemetry(
            EngineeringChallenge.AQUEDUCT_REACTOR, PlanetGravity.EARTH, CannonConfig(), bp, savedPoses, 12, 39.2f, 1
        )
        assertTrue("Seated core should pass mission", savedTel.reactorCoreIntact)
        assertEquals(MissionStatus.PASSED, savedTel.missionStatus)
    }
}
