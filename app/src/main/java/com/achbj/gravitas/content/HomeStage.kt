package com.achbj.gravitas.content

import android.util.Log
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.achbj.gravitas.ai.FrontierGravitasAnalyst
import com.achbj.gravitas.engine.GravitasPhysicsEngine
import com.achbj.gravitas.model.BodyRuntimePose
import com.achbj.gravitas.model.ColliderShape
import com.achbj.gravitas.model.LabBodySpec
import com.achbj.gravitas.model.LabExperiment
import com.achbj.gravitas.model.PhysicsLabTelemetry
import com.achbj.gravitas.model.PlanetGravity
import com.achbj.gravitas.model.SpecimenCatalog
import com.achbj.gravitas.model.SpecimenDef
import com.achbj.gravitas.ui.LabControlsPanel
import com.achbj.gravitas.ui.LabTelemetryPanel
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.GroundShadowComponent
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.PhysicsForceComponent
import com.pico.spatial.core.ecs.PhysicsVelocityComponent
import com.pico.spatial.core.ecs.PhysicsWorldComponent
import com.pico.spatial.core.ecs.RigidBodyComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.event.CollisionEvents
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.simulation.CollisionInfoDetailLevel
import com.pico.spatial.core.ecs.simulation.CollisionResponseMode
import com.pico.spatial.core.ecs.simulation.MassProperties
import com.pico.spatial.core.ecs.simulation.RigidBodyMode
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.panelSize
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.geometry.Offset3D
import com.pico.spatial.ui.platform.LocalAudioEffectPlayer
import com.pico.spatial.ui.platform.SpatialSoundEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "GravitasStage"

private data class TrackedBody(
    val spec: LabBodySpec,
    val entity: Entity,
    var lastX: Float,
    var lastY: Float,
    var lastZ: Float,
)

private class GravitasSceneController {
    var root: Entity? = null
    var physicsRoot: Entity? = null
    var floorCollider: Entity? = null
    var tableCollider: Entity? = null
    var tableVisual: Entity? = null
    var beaconEntity: Entity? = null

    val bodies = linkedMapOf<String, TrackedBody>()
    private val loadJobs = mutableMapOf<String, Job>()
    var convertDeltaToMeters: ((Offset3D) -> Vector3)? = null

    fun ensureStaticEnvironment(scope: CoroutineScope) {
        val world = physicsRoot ?: return
        val sceneRoot = root ?: return

        if (floorCollider == null) {
            val floor = Entity().apply {
                setName("lab_floor_collider")
                applyTransform(this, 0f, -0.20f, GravitasPhysicsEngine.BENCH_Z, 0f)
                val shape = ShapeResource.createBox(Vector3(14f, 0.40f, 14f))
                val mat = PhysicsMaterialResource(0.70f, 0.58f, 0.25f)
                components.set(
                    CollisionComponent(
                        collisionShape = listOf(shape),
                        physicsMaterial = mat,
                        collisionResponseMode = CollisionResponseMode.COLLIDER_FULL,
                        collisionInfoDetailLevel = CollisionInfoDetailLevel.BRIEF,
                    ),
                )
                shape.close()
                mat.close()
            }
            world.addChild(floor)
            floorCollider = floor
        }

        if (tableCollider == null) {
            // Static optical slab collider: 2.20m W x 0.12m H x 1.24m D, top surface at exact y = 0.76m
            val slab = Entity().apply {
                setName("lab_table_collider")
                applyTransform(this, 0f, GravitasPhysicsEngine.TABLE_TOP_Y - 0.06f, GravitasPhysicsEngine.BENCH_Z, 0f)
                val shape = ShapeResource.createBox(Vector3(2.20f, 0.12f, 1.24f))
                val mat = PhysicsMaterialResource(0.62f, 0.50f, 0.35f)
                components.set(
                    CollisionComponent(
                        collisionShape = listOf(shape),
                        physicsMaterial = mat,
                        collisionResponseMode = CollisionResponseMode.COLLIDER_FULL,
                        collisionInfoDetailLevel = CollisionInfoDetailLevel.BRIEF,
                    ),
                )
                shape.close()
                mat.close()
            }
            world.addChild(slab)
            tableCollider = slab
        }

        if (tableVisual == null && loadJobs["lab_table"]?.isActive != true) {
            loadJobs["lab_table"] = scope.launch {
                var loaded: Entity? = null
                try {
                    val entity = Entity.loadSuspend(SpecimenCatalog.TABLE_ASSET)
                    loaded = entity
                    entity.setName("lab_table_visual")
                    applyTransform(entity, 0f, 0f, GravitasPhysicsEngine.BENCH_Z, 0f)
                    entity.enableGroundShadowsHierarchy()
                    sceneRoot.addChild(entity)
                    tableVisual = entity
                    loaded = null
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    Log.e(TAG, "Failed loading lab_table visual", e)
                } finally {
                    loaded?.destroy(true)
                }
            }
        }

        if (beaconEntity == null && loadJobs["beacon"]?.isActive != true) {
            loadJobs["beacon"] = scope.launch {
                var loaded: Entity? = null
                try {
                    val pin = Entity.loadSuspend(SpecimenCatalog.BEACON_ASSET)
                    loaded = pin
                    pin.setName("lab_telemetry_beacon")
                    applyTransform(pin, 0.24f, 1.98f, GravitasPhysicsEngine.BENCH_Z, 0f)
                    sceneRoot.addChild(pin)
                    beaconEntity = pin
                    loaded = null
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    Log.e(TAG, "Failed loading beacon", e)
                } finally {
                    loaded?.destroy(true)
                }
            }
        }
    }

    fun setGravity(scope: CoroutineScope, planet: PlanetGravity) {
        val world = physicsRoot ?: return
        val pw = world.components[PhysicsWorldComponent::class.java]
        if (pw != null) {
            pw.gravity = Vector3(0f, planet.gravityY, 0f)
        } else {
            world.components.set(PhysicsWorldComponent().apply { gravity = Vector3(0f, planet.gravityY, 0f) })
        }
        Log.i(TAG, "Gravity switched to ${planet.label}: ${planet.gravityY} m/s^2")

        // When entering Zero-G, apply a gentle brief upward micro-buoyancy force so resting blocks visibly float!
        if (planet == PlanetGravity.ZERO_G) {
            val activeEntities = bodies.values.map { it.spec to it.entity }
            activeEntities.forEach { (spec, entity) ->
                val def = SpecimenCatalog.get(spec.specimenId)
                entity.components.set(
                    PhysicsForceComponent(
                        force = Vector3(0f, def.massKg * 1.4f, 0f),
                        torque = Vector3(0.08f, 0.14f, 0.06f),
                    ),
                )
            }
            scope.launch {
                delay(240L)
                activeEntities.forEach { (_, entity) ->
                    try {
                        entity.components.set(PhysicsForceComponent(Vector3(0f, 0f, 0f), Vector3(0f, 0f, 0f)))
                    } catch (_: Exception) {
                        // Entity may have been cleared on lab reset
                    }
                }
            }
        }
    }

    var isAssemblingExperiment: Boolean = false

    fun clearDynamicBodies() {
        loadJobs.remove("experiment_loader")?.cancel()
        loadJobs.keys.filter { it.startsWith("body_") }.forEach { key ->
            loadJobs.remove(key)?.cancel()
        }
        bodies.values.forEach { it.entity.destroy(true) }
        bodies.clear()
    }

    /**
     * Loads structural bodies bottom-to-top in KINEMATIC mode, then activates DYNAMIC physics
     * on all bodies simultaneously once the tower is complete so upper tiers never fall before lower supports load.
     */
    fun loadExperiment(scope: CoroutineScope, specs: List<LabBodySpec>, onReady: () -> Unit = {}) {
        clearDynamicBodies()
        isAssemblingExperiment = true
        val world = physicsRoot ?: return
        val ordered = specs.sortedBy { it.y }
        loadJobs["experiment_loader"] = scope.launch {
            try {
                val created = mutableListOf<Pair<LabBodySpec, Entity>>()
                for (spec in ordered) {
                    val def = SpecimenCatalog.get(spec.specimenId)
                    var loaded: Entity? = null
                    try {
                        val entity = Entity.loadSuspend(def.usdzAsset)
                        loaded = entity
                        entity.setName(sanitizeName(spec.id))
                        applyTransform(entity, spec.x, spec.y, spec.z, spec.yawDeg)
                        // Start KINEMATIC until all tiers are placed cleanly
                        attachDynamicPhysics(entity, def, null, null, initialMode = RigidBodyMode.KINEMATIC)
                        entity.enableGroundShadowsHierarchy()
                        world.addChild(entity)
                        bodies[spec.id] = TrackedBody(spec, entity, spec.x, spec.y, spec.z)
                        created += spec to entity
                        loaded = null
                    } catch (c: CancellationException) {
                        throw c
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed spawning body ${spec.id}", e)
                    } finally {
                        loaded?.destroy(true)
                    }
                }
                // Release entire assembled structure into live DYNAMIC physics simultaneously
                created.forEach { (spec, entity) ->
                    val def = SpecimenCatalog.get(spec.specimenId)
                    entity.components.set(buildRigidBodyComponent(def, RigidBodyMode.DYNAMIC))
                    if (spec.initialLinearVelocity != null || spec.initialAngularVelocity != null) {
                        val lv = spec.initialLinearVelocity ?: Triple(0f, 0f, 0f)
                        val av = spec.initialAngularVelocity ?: Triple(0f, 0f, 0f)
                        entity.components.set(
                            PhysicsVelocityComponent(
                                Vector3(lv.first, lv.second, lv.third),
                                Vector3(av.first, av.second, av.third),
                            ),
                        )
                    }
                }
                Log.i(TAG, "Experiment assembled cleanly: ${created.size} dynamic rigid bodies released")
                onReady()
            } finally {
                isAssemblingExperiment = false
            }
        }
    }

    fun spawnBody(scope: CoroutineScope, spec: LabBodySpec) {
        val world = physicsRoot ?: return
        val def = SpecimenCatalog.get(spec.specimenId)
        val jobKey = "body_${spec.id}"
        loadJobs[jobKey]?.cancel()
        loadJobs[jobKey] = scope.launch {
            var loaded: Entity? = null
            try {
                val entity = Entity.loadSuspend(def.usdzAsset)
                loaded = entity
                entity.setName(sanitizeName(spec.id))
                applyTransform(entity, spec.x, spec.y, spec.z, spec.yawDeg)
                attachDynamicPhysics(entity, def, spec.initialLinearVelocity, spec.initialAngularVelocity)
                entity.enableGroundShadowsHierarchy()
                world.addChild(entity)
                bodies[spec.id] = TrackedBody(spec, entity, spec.x, spec.y, spec.z)
                loaded = null
                if (spec.initialLinearVelocity != null) {
                    Log.i(TAG, "Launched projectile ${spec.id} (${def.massKg}kg) v=${spec.initialLinearVelocity}")
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                Log.e(TAG, "Failed spawning body ${spec.id}", e)
            } finally {
                loaded?.destroy(true)
            }
        }
    }

    fun sampleRuntimePoses(dtSec: Float = 0.20f): List<BodyRuntimePose> {
        val out = ArrayList<BodyRuntimePose>(bodies.size)
        bodies.values.forEach { tracked ->
            val tf = tracked.entity.components[TransformComponent::class.java] ?: return@forEach
            val pos = tf.position
            if (!pos.x.isFinite() || !pos.y.isFinite() || !pos.z.isFinite()) return@forEach
            // Clamp runaway off-floor projectiles so energy readouts stay physically realistic
            val clampedY = pos.y.coerceIn(-0.10f, 4.0f)
            val dx = pos.x - tracked.lastX
            val dy = clampedY - tracked.lastY
            val dz = pos.z - tracked.lastZ
            val rawSpeed = sqrt(dx * dx + dy * dy + dz * dz) / max(dtSec, 0.016f)
            val speed = rawSpeed.coerceIn(0f, 12.0f)
            tracked.lastX = pos.x
            tracked.lastY = clampedY
            tracked.lastZ = pos.z
            out += BodyRuntimePose(
                id = tracked.spec.id,
                specimenId = tracked.spec.specimenId,
                x = pos.x,
                y = clampedY,
                z = pos.z,
                speedMs = if (speed < 0.04f) 0f else speed,
                isStructural = tracked.spec.isStructural,
                initialX = tracked.spec.x,
                initialY = tracked.spec.y,
                initialZ = tracked.spec.z,
            )
        }
        return out
    }

    fun bodyIdForHit(hit: Entity?): String? {
        var cursor = hit
        while (cursor != null) {
            for ((id, tracked) in bodies) {
                if (cursor.id == tracked.entity.id) return id
            }
            cursor = cursor.getParent()
        }
        return null
    }

    fun nudgeDraggedBody(bodyId: String, deltaM: Vector3) {
        val tracked = bodies[bodyId] ?: return
        val tf = tracked.entity.components[TransformComponent::class.java] ?: return
        val pos = tf.position
        val nx = (pos.x + deltaM.x).coerceIn(-1.4f, 1.4f)
        val ny = (pos.y + deltaM.y).coerceIn(GravitasPhysicsEngine.TABLE_TOP_Y, 2.4f)
        val nz = (pos.z + deltaM.z).coerceIn(-3.0f, -1.3f)
        tf.setPosition(Vector3(nx, ny, nz))
    }

    fun tickBeacon(phaseRad: Float) {
        val pin = beaconEntity ?: return
        val bobY = 1.98f + 0.03f * sin(phaseRad.toDouble()).toFloat()
        val yaw = (phaseRad * 36f) % 360f
        applyTransform(pin, 0.24f, bobY, GravitasPhysicsEngine.BENCH_Z, yaw)
    }

    fun close() {
        loadJobs.values.forEach { it.cancel() }
        loadJobs.clear()
        bodies.values.forEach { it.entity.destroy(true) }
        bodies.clear()
        beaconEntity?.destroy(true)
        beaconEntity = null
        tableVisual?.destroy(true)
        tableVisual = null
        tableCollider?.destroy(true)
        tableCollider = null
        floorCollider?.destroy(true)
        floorCollider = null
        physicsRoot?.destroy(true)
        physicsRoot = null
        root?.destroy(true)
        root = null
        convertDeltaToMeters = null
    }
}

private fun attachDynamicPhysics(
    entity: Entity,
    def: SpecimenDef,
    initialLinearVel: Triple<Float, Float, Float>?,
    initialAngularVel: Triple<Float, Float, Float>?,
    initialMode: RigidBodyMode = RigidBodyMode.DYNAMIC,
) {
    val shape = when (def.shape) {
        ColliderShape.SPHERE -> ShapeResource.createSphere(def.widthM * 0.5f)
            .offsetByTranslation(Vector3(0f, def.heightM * 0.5f, 0f))
        ColliderShape.BOX -> ShapeResource.createBox(Vector3(def.widthM * 0.96f, def.heightM * 0.98f, def.depthM * 0.96f))
            .offsetByTranslation(Vector3(0f, def.heightM * 0.5f, 0f))
    }
    val mat = PhysicsMaterialResource(def.staticFriction, def.dynamicFriction, def.restitution)
    entity.components.set(
        CollisionComponent(
            collisionShape = listOf(shape),
            physicsMaterial = mat,
            collisionResponseMode = CollisionResponseMode.COLLIDER_FULL,
            collisionInfoDetailLevel = CollisionInfoDetailLevel.BRIEF,
        ),
    )
    shape.close()
    mat.close()

    entity.components.set(InteractableComponent())
    entity.components.set(HoverEffectComponent())
    entity.components.set(buildRigidBodyComponent(def, initialMode))

    if (initialLinearVel != null || initialAngularVel != null) {
        val lv = initialLinearVel ?: Triple(0f, 0f, 0f)
        val av = initialAngularVel ?: Triple(0f, 0f, 0f)
        entity.components.set(
            PhysicsVelocityComponent(
                linearVelocity = Vector3(lv.first, lv.second, lv.third),
                angularVelocity = Vector3(av.first, av.second, av.third),
            ),
        )
    }
}

private fun buildRigidBodyComponent(def: SpecimenDef, mode: RigidBodyMode): RigidBodyComponent {
    val inertia = def.massKg * 0.08f
    val massProps = MassProperties(
        def.massKg,
        Vector3(inertia, inertia, inertia),
        Vector3(0f, def.heightM * 0.45f, 0f),
        Quat.identity(),
    )
    return RigidBodyComponent(massProps, mode).apply {
        isAffectedByGravity = (mode == RigidBodyMode.DYNAMIC)
        linearDamping = if (def.shape == ColliderShape.SPHERE) 0.10f else 0.45f
        angularDamping = if (def.shape == ColliderShape.SPHERE) 0.15f else 0.65f
    }
}

private fun Entity.enableGroundShadowsHierarchy() {
    components.set(GroundShadowComponent(castsShadowEnabled = true, receivesShadowEnabled = true))
    getChildren().forEach { it.enableGroundShadowsHierarchy() }
}

private fun sanitizeName(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9_]"), "_").ifBlank { "body" }

private fun applyTransform(entity: Entity, x: Float, y: Float, z: Float, yawDeg: Float) {
    val tf = entity.components[TransformComponent::class.java]
        ?: TransformComponent().also { entity.components.set(it) }
    tf.setPosition(Vector3(x, y, z))
    tf.setEulerAngles(EulerAngles(0f, yawDeg, 0f))
    tf.setScaleVector(Vector3(1f, 1f, 1f))
}

@Composable
fun HomeStage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioPlayer = LocalAudioEffectPlayer.current
    val controller = remember { GravitasSceneController() }

    var experiment by remember { mutableStateOf(LabExperiment.ARCH_STRIKE) }
    var planet by remember { mutableStateOf(PlanetGravity.EARTH) }
    var reinforced by remember { mutableStateOf(false) }
    var collisionCount by remember { mutableIntStateOf(0) }
    var peakImpulseNs by remember { mutableFloatStateOf(0f) }
    var shotsFired by remember { mutableIntStateOf(0) }
    var extraSpawnCounter by remember { mutableIntStateOf(1) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var lastSoundMs by remember { mutableStateOf(0L) }
    var collisionSubscription by remember { mutableStateOf<Cancellable?>(null) }

    var telemetry by remember { mutableStateOf(PhysicsLabTelemetry()) }
    var aiReport by remember { mutableStateOf(GravitasPhysicsEngine.analyzeDeterministic(PhysicsLabTelemetry())) }

    val latestExperiment = rememberUpdatedState(experiment)
    val latestPlanet = rememberUpdatedState(planet)
    val latestCollisions = rememberUpdatedState(collisionCount)
    val latestPeakImpulse = rememberUpdatedState(peakImpulseNs)
    val latestShots = rememberUpdatedState(shotsFired)

    fun resetCurrentLab(targetExp: LabExperiment = latestExperiment.value, isReinforced: Boolean = reinforced) {
        experiment = targetExp
        reinforced = isReinforced
        collisionCount = 0
        peakImpulseNs = 0f
        shotsFired = 0
        val specs = GravitasPhysicsEngine.buildExperimentBodies(targetExp, isReinforced)
        controller.loadExperiment(scope, specs)
        val freshTelemetry = PhysicsLabTelemetry(
            experiment = targetExp,
            planet = latestPlanet.value,
            activeDynamicCount = specs.size,
            totalMassKg = specs.sumOf { SpecimenCatalog.get(it.specimenId).massKg.toDouble() }.toFloat(),
            structuralTotal = specs.count { it.isStructural },
        )
        telemetry = freshTelemetry
        aiReport = GravitasPhysicsEngine.analyzeDeterministic(freshTelemetry)
    }

    // Gentle beacon animation (~18 Hz)
    LaunchedEffect(controller) {
        var phase = 0f
        while (isActive) {
            controller.tickBeacon(phase)
            phase = (phase + 0.14f) % (2f * PI.toFloat())
            delay(55L)
        }
    }

    // Live rigid-body pose & energy telemetry readback — skips no-op state writes so SpatialUI stays A11Y-idle when settled
    LaunchedEffect(controller) {
        while (isActive) {
            delay(if (latestPlanet.value == PlanetGravity.ZERO_G) 750L else 350L)
            if (controller.isAssemblingExperiment) continue
            val poses = controller.sampleRuntimePoses(dtSec = if (latestPlanet.value == PlanetGravity.ZERO_G) 0.75f else 0.35f)
            if (poses.isNotEmpty()) {
                val updated = GravitasPhysicsEngine.computeTelemetry(
                    experiment = latestExperiment.value,
                    planet = latestPlanet.value,
                    poses = poses,
                    collisionCount = latestCollisions.value,
                    peakImpulseNs = latestPeakImpulse.value,
                    shotsFired = latestShots.value,
                )
                if (updated != telemetry) {
                    telemetry = updated
                    if (!isAnalyzing) {
                        aiReport = GravitasPhysicsEngine.analyzeDeterministic(updated, aiReport.sourceLabel)
                    }
                }
            }
        }
    }

    DisposableEffect(controller) {
        onDispose {
            collisionSubscription?.cancel()
            collisionSubscription = null
            controller.close()
        }
    }

    val leftPanelSize = panelSize(400.dp, Dp.Unspecified)
    val rightPanelSize = panelSize(410.dp, Dp.Unspecified)

    SpatialView(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(context, controller) {
                detectSpatialTapGesture(
                    context,
                    targetedToEntity = TargetEntity.any { controller.bodyIdForHit(it) != null },
                ) { event ->
                    val hitId = controller.bodyIdForHit(event.targetEntity) ?: return@detectSpatialTapGesture
                    Log.i(TAG, "Tapped physics body: $hitId")
                    audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                }
            }
            .pointerInput(context, controller) {
                detectSpatialDragGesture(
                    context,
                    targetedToEntity = TargetEntity.any { controller.bodyIdForHit(it) != null },
                ) { event ->
                    val hitId = controller.bodyIdForHit(event.targetEntity) ?: return@detectSpatialDragGesture
                    val deltaM = controller.convertDeltaToMeters?.invoke(event.dragAmount) ?: return@detectSpatialDragGesture
                    controller.nudgeDraggedBody(hitId, deltaM)
                }
            },
        attachments = {
            AttachmentPanel(
                id = "lab_controls",
                size = leftPanelSize,
                alignment = AttachmentPanelComponent.Alignment.CENTER,
            ) {
                LabControlsPanel(
                    telemetry = telemetry,
                    reinforced = reinforced,
                    onSelectExperiment = { exp ->
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                        resetCurrentLab(exp, isReinforced = false)
                    },
                    onSelectGravity = { nextPlanet ->
                        planet = nextPlanet
                        controller.setGravity(scope, nextPlanet)
                        audioPlayer.playSystem(SpatialSoundEffect.StateOn)
                    },
                    onRunPrimaryAction = {
                        shotsFired++
                        val proj = GravitasPhysicsEngine.buildProjectileSpec(experiment, shotsFired)
                        controller.spawnBody(scope, proj)
                        audioPlayer.playSystem(SpatialSoundEffect.OpDragBegin)
                    },
                    onResetLab = {
                        audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                        resetCurrentLab(experiment, reinforced)
                    },
                    onSpawnSteelBall = {
                        val idx = extraSpawnCounter++
                        val spec = LabBodySpec(
                            id = "extra_steel_$idx",
                            specimenId = "steel_sphere",
                            x = -0.30f + (idx % 5) * 0.16f,
                            y = GravitasPhysicsEngine.TABLE_TOP_Y + 0.95f,
                            z = GravitasPhysicsEngine.BENCH_Z,
                            isStructural = false,
                        )
                        controller.spawnBody(scope, spec)
                        audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                    },
                    onSpawnElasticCube = {
                        val idx = extraSpawnCounter++
                        val spec = LabBodySpec(
                            id = "extra_elastic_$idx",
                            specimenId = "elastic_cube",
                            x = -0.25f + (idx % 5) * 0.15f,
                            y = GravitasPhysicsEngine.TABLE_TOP_Y + 1.05f,
                            z = GravitasPhysicsEngine.BENCH_Z,
                            isStructural = false,
                        )
                        controller.spawnBody(scope, spec)
                        audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                    },
                )
            }

            AttachmentPanel(
                id = "lab_telemetry",
                size = rightPanelSize,
                alignment = AttachmentPanelComponent.Alignment.CENTER,
            ) {
                LabTelemetryPanel(
                    telemetry = telemetry,
                    report = aiReport,
                    isAnalyzing = isAnalyzing,
                    onRunAiAnalysis = {
                        isAnalyzing = true
                        scope.launch {
                            try {
                                aiReport = FrontierGravitasAnalyst.analyze(telemetry)
                                audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                            } finally {
                                isAnalyzing = false
                            }
                        }
                    },
                    onReinforceAndReset = {
                        planet = PlanetGravity.EARTH
                        controller.setGravity(scope, PlanetGravity.EARTH)
                        resetCurrentLab(LabExperiment.ARCH_STRIKE, isReinforced = true)
                        audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                    },
                )
            }
        },
        initial = { content, attachments ->
            val rootEntity = Entity().apply { setName("gravitas_root") }
            val physicsWorldEntity = Entity().apply {
                setName("physics_world_root")
                components.set(
                    PhysicsWorldComponent().apply {
                        gravity = Vector3(0f, planet.gravityY, 0f)
                    },
                )
            }
            rootEntity.addChild(physicsWorldEntity)
            controller.root = rootEntity
            controller.physicsRoot = physicsWorldEntity
            content.addEntity(rootEntity)

            controller.convertDeltaToMeters = { pixels ->
                val origin = content.convertPosition(
                    Vector3(0f, 0f, 0f),
                    ViewCoordinateSpace.Local,
                    content.localSpatialCoordinateSpace,
                )
                val end = content.convertPosition(
                    Vector3(pixels.x, pixels.y, pixels.z),
                    ViewCoordinateSpace.Local,
                    content.localSpatialCoordinateSpace,
                )
                Vector3(end.x - origin.x, end.y - origin.y, end.z - origin.z)
            }

            attachments.entity("lab_controls")?.let { panel ->
                panel.setName("panel_lab_controls")
                applyTransform(panel, x = -1.68f, y = 1.46f, z = -2.14f, yawDeg = 24f)
                rootEntity.addChild(panel)
            }
            attachments.entity("lab_telemetry")?.let { panel ->
                panel.setName("panel_lab_telemetry")
                applyTransform(panel, x = 1.68f, y = 1.46f, z = -2.14f, yawDeg = -24f)
                rootEntity.addChild(panel)
            }

            // Subscribe to real native ECS CollisionEvents.Enter for live impact counts & impulse (N*s)!
            collisionSubscription = content.subscribe(CollisionEvents.Enter::class.java) { event ->
                if (controller.isAssemblingExperiment) return@subscribe
                val imp = event.impulse
                val mag = if (imp.x.isFinite() && imp.y.isFinite() && imp.z.isFinite()) {
                    sqrt(imp.x * imp.x + imp.y * imp.y + imp.z * imp.z)
                } else {
                    0f
                }
                if (mag < 0.35f) return@subscribe // Filter tiny resting micro-jitter contacts
                collisionCount++
                if (mag > peakImpulseNs) peakImpulseNs = mag
                val now = System.currentTimeMillis()
                if (mag > 1.8f && now - lastSoundMs > 220L) {
                    lastSoundMs = now
                    audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                }
            }

            controller.ensureStaticEnvironment(scope)
            controller.loadExperiment(scope, GravitasPhysicsEngine.buildExperimentBodies(experiment, reinforced))
        },
        update = { _, _ -> },
    )
}
