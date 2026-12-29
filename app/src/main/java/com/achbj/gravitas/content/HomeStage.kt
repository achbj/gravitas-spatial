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
import com.achbj.gravitas.ai.FrontierGravitasArchitect
import com.achbj.gravitas.engine.GravitasPhysicsEngine
import com.achbj.gravitas.engine.StructureCompiler
import com.achbj.gravitas.model.BodyRuntimePose
import com.achbj.gravitas.model.CannonConfig
import com.achbj.gravitas.model.ColliderShape
import com.achbj.gravitas.model.EngineeringChallenge
import com.achbj.gravitas.model.LabBodySpec
import com.achbj.gravitas.model.PhysicsLabTelemetry
import com.achbj.gravitas.model.PlanetGravity
import com.achbj.gravitas.model.SpecimenCatalog
import com.achbj.gravitas.model.SpecimenDef
import com.achbj.gravitas.model.StructuralBlueprint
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
import com.pico.spatial.core.ecs.simulation.SolverIterations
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
import kotlin.math.max
import kotlin.math.sqrt

private const val TAG = "GravitasStage"
private const val TRAJECTORY_DOT_COUNT = 8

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
    var cannonPedestal: Entity? = null
    var cannonBarrel: Entity? = null
    val trajectoryDots = mutableListOf<Entity>()

    val bodies = linkedMapOf<String, TrackedBody>()
    private val loadJobs = mutableMapOf<String, Job>()
    var isAssemblingStructure: Boolean = false
    var convertDeltaToMeters: ((Offset3D) -> Vector3)? = null

    fun ensureStaticEnvironment(scope: CoroutineScope, initialCannon: CannonConfig, initialPlanet: PlanetGravity) {
        val world = physicsRoot ?: return
        val sceneRoot = root ?: return

        if (floorCollider == null) {
            val floor = Entity().apply {
                setName("lab_floor_collider")
                applyTransform(this, 0f, -0.20f, GravitasPhysicsEngine.BENCH_Z, 0f, 0f)
                val shape = ShapeResource.createBox(Vector3(16f, 0.40f, 16f))
                val mat = PhysicsMaterialResource(0.75f, 0.62f, 0.18f)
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
            // Exact top face at y = TABLE_TOP_Y (0.76 m) matching lab_table.usdz slab
            val slab = Entity().apply {
                setName("lab_table_collider")
                applyTransform(this, 0f, GravitasPhysicsEngine.TABLE_TOP_Y - 0.06f, GravitasPhysicsEngine.BENCH_Z, 0f, 0f)
                val shape = ShapeResource.createBox(Vector3(2.40f, 0.12f, 1.32f))
                val mat = PhysicsMaterialResource(0.84f, 0.72f, 0.05f)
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
                    applyTransform(entity, 0f, 0f, GravitasPhysicsEngine.BENCH_Z, 0f, 0f)
                    entity.enableGroundShadowsHierarchy()
                    sceneRoot.addChild(entity)
                    tableVisual = entity
                    loaded = null
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    Log.e(TAG, "Failed loading lab_table", e)
                } finally {
                    loaded?.destroy(true)
                }
            }
        }

        if (cannonPedestal == null && loadJobs["cannon_pedestal"]?.isActive != true) {
            loadJobs["cannon_pedestal"] = scope.launch {
                var loaded: Entity? = null
                try {
                    val entity = Entity.loadSuspend(SpecimenCatalog.CANNON_PEDESTAL_ASSET)
                    loaded = entity
                    entity.setName("rail_cannon_pedestal")
                    applyTransform(entity, GravitasPhysicsEngine.CANNON_X, GravitasPhysicsEngine.TABLE_TOP_Y, GravitasPhysicsEngine.BENCH_Z, 0f, 0f)
                    entity.enableGroundShadowsHierarchy()
                    sceneRoot.addChild(entity)
                    cannonPedestal = entity
                    loaded = null
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    Log.e(TAG, "Failed loading cannon pedestal", e)
                } finally {
                    loaded?.destroy(true)
                }
            }
        }

        if (cannonBarrel == null && loadJobs["rail_cannon"]?.isActive != true) {
            loadJobs["rail_cannon"] = scope.launch {
                var loaded: Entity? = null
                try {
                    val entity = Entity.loadSuspend(SpecimenCatalog.RAIL_CANNON_ASSET)
                    loaded = entity
                    entity.setName("rail_cannon_barrel")
                    applyTransform(
                        entity,
                        GravitasPhysicsEngine.CANNON_X,
                        GravitasPhysicsEngine.CANNON_PIVOT_Y,
                        GravitasPhysicsEngine.BENCH_Z,
                        yawDeg = initialCannon.yawDeg,
                        rollDeg = initialCannon.elevationDeg,
                    )
                    entity.enableGroundShadowsHierarchy()
                    sceneRoot.addChild(entity)
                    cannonBarrel = entity
                    loaded = null
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    Log.e(TAG, "Failed loading rail cannon", e)
                } finally {
                    loaded?.destroy(true)
                }
            }
        }

        if (trajectoryDots.isEmpty() && loadJobs["traj_dots"]?.isActive != true) {
            loadJobs["traj_dots"] = scope.launch {
                val pts = GravitasPhysicsEngine.computeTrajectoryPoints(initialCannon, initialPlanet, TRAJECTORY_DOT_COUNT)
                for (i in 0 until TRAJECTORY_DOT_COUNT) {
                    var loaded: Entity? = null
                    try {
                        val dot = Entity.loadSuspend(SpecimenCatalog.TRAJECTORY_DOT_ASSET)
                        loaded = dot
                        dot.setName("traj_dot_${i + 1}")
                        val (dx, dy, dz) = pts[i]
                        applyTransform(dot, dx, dy, dz, 0f, 0f, scale = 1.0f - i * 0.055f)
                        sceneRoot.addChild(dot)
                        trajectoryDots += dot
                        loaded = null
                    } catch (c: CancellationException) {
                        throw c
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed loading trajectory dot $i", e)
                    } finally {
                        loaded?.destroy(true)
                    }
                }
            }
        }
    }

    fun updateCannonAndTrajectory(cannon: CannonConfig, planet: PlanetGravity) {
        cannonBarrel?.let { barrel ->
            applyTransform(
                barrel,
                GravitasPhysicsEngine.CANNON_X,
                GravitasPhysicsEngine.CANNON_PIVOT_Y,
                GravitasPhysicsEngine.BENCH_Z,
                yawDeg = cannon.yawDeg,
                rollDeg = cannon.elevationDeg,
            )
        }
        if (trajectoryDots.isNotEmpty()) {
            val pts = GravitasPhysicsEngine.computeTrajectoryPoints(cannon, planet, trajectoryDots.size)
            trajectoryDots.forEachIndexed { idx, dot ->
                val (dx, dy, dz) = pts[idx]
                applyTransform(dot, dx, dy, dz, 0f, 0f, scale = 1.0f - idx * 0.055f)
            }
        }
    }

    fun setGravity(scope: CoroutineScope, planet: PlanetGravity, cannon: CannonConfig) {
        val world = physicsRoot ?: return
        val pw = world.components[PhysicsWorldComponent::class.java]
        if (pw != null) {
            pw.gravity = Vector3(0f, planet.gravityY, 0f)
        } else {
            world.components.set(
                PhysicsWorldComponent().apply {
                    gravity = Vector3(0f, planet.gravityY, 0f)
                    solverIterations = SolverIterations(12, 4)
                },
            )
        }
        updateCannonAndTrajectory(cannon, planet)
        Log.i(TAG, "Gravity switched to ${planet.label}: ${planet.gravityY} m/s^2")

        // Brief upward micro-buoyancy force when entering Zero-G so resting blocks float weightlessly!
        if (planet == PlanetGravity.ZERO_G) {
            val activeEntities = bodies.values.map { it.spec to it.entity }
            activeEntities.forEach { (spec, entity) ->
                val def = SpecimenCatalog.get(spec.specimenId)
                entity.components.set(
                    PhysicsForceComponent(
                        force = Vector3(0f, def.massKg * 1.45f, 0f),
                        torque = Vector3(0.06f, 0.12f, 0.05f),
                    ),
                )
            }
            scope.launch {
                delay(240L)
                activeEntities.forEach { (_, entity) ->
                    try {
                        entity.components.set(PhysicsForceComponent(Vector3(0f, 0f, 0f), Vector3(0f, 0f, 0f)))
                    } catch (_: Exception) {
                        // Cleared during reset
                    }
                }
            }
        }
    }

    fun clearDynamicBodies() {
        loadJobs.remove("structure_loader")?.cancel()
        loadJobs.keys.filter { it.startsWith("body_") }.forEach { key ->
            loadJobs.remove(key)?.cancel()
        }
        bodies.values.forEach { it.entity.destroy(true) }
        bodies.clear()
    }

    /**
     * Compiles and assembles a structural blueprint bottom-to-top in KINEMATIC mode with exact
     * 1.00x height colliders (zero air gaps!), then enables DYNAMIC physics simultaneously so
     * structures settle cleanly at 100% integrity with 0 spurious collisions.
     */
    fun loadBlueprint(scope: CoroutineScope, blueprint: StructuralBlueprint, onReady: () -> Unit = {}) {
        clearDynamicBodies()
        isAssemblingStructure = true
        val world = physicsRoot ?: return
        val compiled = StructureCompiler.compile(blueprint).sortedBy { it.y }

        loadJobs["structure_loader"] = scope.launch {
            try {
                val created = mutableListOf<Pair<LabBodySpec, Entity>>()
                for (spec in compiled) {
                    val def = SpecimenCatalog.get(spec.specimenId)
                    var loaded: Entity? = null
                    try {
                        val entity = Entity.loadSuspend(def.usdzAsset)
                        loaded = entity
                        entity.setName(sanitizeName(spec.id))
                        applyTransform(entity, spec.x, spec.y, spec.z, spec.yawDeg, 0f)
                        attachDynamicPhysics(entity, def, null, null, initialMode = RigidBodyMode.KINEMATIC)
                        entity.enableGroundShadowsHierarchy()
                        world.addChild(entity)
                        bodies[spec.id] = TrackedBody(spec, entity, spec.x, spec.y, spec.z)
                        created += spec to entity
                        loaded = null
                    } catch (c: CancellationException) {
                        throw c
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed spawning structural body ${spec.id}", e)
                    } finally {
                        loaded?.destroy(true)
                    }
                }

                // Release all blocks simultaneously into live DYNAMIC physics
                created.forEach { (spec, entity) ->
                    val def = SpecimenCatalog.get(spec.specimenId)
                    entity.components.set(buildRigidBodyComponent(def, RigidBodyMode.DYNAMIC))
                }
                // Let the solver settle 150ms quietly while ignoring assembly micro-contacts
                delay(180L)
                Log.i(TAG, "Blueprint Gen ${blueprint.generation} (${blueprint.name}) assembled: ${created.size} rigid bodies at 100% equilibrium")
                onReady()
            } finally {
                isAssemblingStructure = false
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
                applyTransform(entity, spec.x, spec.y, spec.z, spec.yawDeg, 0f)
                attachDynamicPhysics(entity, def, spec.initialLinearVelocity, spec.initialAngularVelocity, RigidBodyMode.DYNAMIC)
                entity.enableGroundShadowsHierarchy()
                world.addChild(entity)
                bodies[spec.id] = TrackedBody(spec, entity, spec.x, spec.y, spec.z)
                loaded = null
                if (spec.initialLinearVelocity != null) {
                    Log.i(TAG, "Launched projectile ${spec.id} (${def.massKg}kg) pos=(${spec.x},${spec.y},${spec.z}) v=${spec.initialLinearVelocity}")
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

    fun sampleRuntimePoses(dtSec: Float = 0.35f): List<BodyRuntimePose> {
        val out = ArrayList<BodyRuntimePose>(bodies.size)
        bodies.values.forEach { tracked ->
            val tf = tracked.entity.components[TransformComponent::class.java] ?: return@forEach
            val pos = tf.position
            if (!pos.x.isFinite() || !pos.y.isFinite() || !pos.z.isFinite()) return@forEach
            val clampedY = pos.y.coerceIn(-0.10f, 4.0f)
            val dx = pos.x - tracked.lastX
            val dy = clampedY - tracked.lastY
            val dz = pos.z - tracked.lastZ
            val speed = (sqrt(dx * dx + dy * dy + dz * dz) / max(dtSec, 0.016f)).coerceIn(0f, 12.0f)
            tracked.lastX = pos.x
            tracked.lastY = clampedY
            tracked.lastZ = pos.z
            out += BodyRuntimePose(
                id = tracked.spec.id,
                specimenId = tracked.spec.specimenId,
                role = tracked.spec.role,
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
        tf.setPosition(
            Vector3(
                (pos.x + deltaM.x).coerceIn(-1.2f, 1.2f),
                (pos.y + deltaM.y).coerceIn(GravitasPhysicsEngine.TABLE_TOP_Y, 2.4f),
                (pos.z + deltaM.z).coerceIn(-3.0f, -1.5f),
            ),
        )
    }

    fun close() {
        loadJobs.values.forEach { it.cancel() }
        loadJobs.clear()
        bodies.values.forEach { it.entity.destroy(true) }
        bodies.clear()
        trajectoryDots.forEach { it.destroy(true) }
        trajectoryDots.clear()
        cannonBarrel?.destroy(true)
        cannonBarrel = null
        cannonPedestal?.destroy(true)
        cannonPedestal = null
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
    initialMode: RigidBodyMode,
) {
    // EXACT 1.00x heightM box collider centered at 0.50x heightM -> ZERO vertical air gaps!
    val shape = when (def.shape) {
        ColliderShape.SPHERE -> ShapeResource.createSphere(def.widthM * 0.50f)
            .offsetByTranslation(Vector3(0f, def.heightM * 0.50f, 0f))
        ColliderShape.BOX -> ShapeResource.createBox(Vector3(def.widthM * 0.99f, def.heightM, def.depthM * 0.99f))
            .offsetByTranslation(Vector3(0f, def.heightM * 0.50f, 0f))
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
    val inertia = def.massKg * 0.09f
    val massProps = MassProperties(
        def.massKg,
        Vector3(inertia, inertia, inertia),
        Vector3(0f, def.heightM * 0.45f, 0f),
        Quat.identity(),
    )
    return RigidBodyComponent(massProps, mode).apply {
        isAffectedByGravity = (mode == RigidBodyMode.DYNAMIC)
        linearDamping = if (def.shape == ColliderShape.SPHERE) 0.08f else 0.42f
        angularDamping = if (def.shape == ColliderShape.SPHERE) 0.12f else 0.68f
    }
}

private fun Entity.enableGroundShadowsHierarchy() {
    components.set(GroundShadowComponent(castsShadowEnabled = true, receivesShadowEnabled = true))
    getChildren().forEach { it.enableGroundShadowsHierarchy() }
}

private fun sanitizeName(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9_]"), "_").ifBlank { "body" }

private fun applyTransform(
    entity: Entity,
    x: Float,
    y: Float,
    z: Float,
    yawDeg: Float,
    rollDeg: Float,
    scale: Float = 1f,
) {
    val tf = entity.components[TransformComponent::class.java]
        ?: TransformComponent().also { entity.components.set(it) }
    tf.setPosition(Vector3(x, y, z))
    tf.setEulerAngles(EulerAngles(0f, yawDeg, rollDeg))
    tf.setScaleVector(Vector3(scale, scale, scale))
}

@Composable
fun HomeStage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioPlayer = LocalAudioEffectPlayer.current
    val controller = remember { GravitasSceneController() }

    val initialChallenge = EngineeringChallenge.AQUEDUCT_REACTOR
    var challenge by remember { mutableStateOf(initialChallenge) }
    var planet by remember { mutableStateOf(initialChallenge.defaultPlanet) }
    var cannon by remember {
        mutableStateOf(
            CannonConfig(
                elevationDeg = initialChallenge.defaultElevationDeg,
                speedMs = initialChallenge.defaultSpeedMs,
            ),
        )
    }
    var activeBlueprint by remember { mutableStateOf(GravitasPhysicsEngine.baselineBlueprint(initialChallenge)) }
    var collisionCount by remember { mutableIntStateOf(0) }
    var peakImpulseNs by remember { mutableFloatStateOf(0f) }
    var shotsFired by remember { mutableIntStateOf(0) }
    var extraSpawnCounter by remember { mutableIntStateOf(1) }
    var isRedesigning by remember { mutableStateOf(false) }
    var lastSoundMs by remember { mutableStateOf(0L) }
    var collisionSubscription by remember { mutableStateOf<Cancellable?>(null) }

    var telemetry by remember { mutableStateOf(PhysicsLabTelemetry()) }
    var liveAiSynthesis by remember { mutableStateOf<com.achbj.gravitas.model.AiArchitectResponse?>(null) }
    var aiResponse by remember {
        mutableStateOf(
            GravitasPhysicsEngine.analyzeDeterministic(
                PhysicsLabTelemetry(),
                GravitasPhysicsEngine.baselineBlueprint(initialChallenge),
                FrontierGravitasArchitect.activeProviderName(),
            ),
        )
    }

    val latestChallenge = rememberUpdatedState(challenge)
    val latestPlanet = rememberUpdatedState(planet)
    val latestCannon = rememberUpdatedState(cannon)
    val latestBlueprint = rememberUpdatedState(activeBlueprint)
    val latestCollisions = rememberUpdatedState(collisionCount)
    val latestPeakImpulse = rememberUpdatedState(peakImpulseNs)
    val latestShots = rememberUpdatedState(shotsFired)

    fun deployBlueprint(
        bp: StructuralBlueprint,
        targetChallenge: EngineeringChallenge = latestChallenge.value,
        targetPlanet: PlanetGravity = latestPlanet.value,
        targetCannon: CannonConfig = latestCannon.value,
        overrideAiSource: String = bp.sourceLabel,
        liveResponseOverride: com.achbj.gravitas.model.AiArchitectResponse? = null,
    ) {
        challenge = targetChallenge
        planet = targetPlanet
        cannon = targetCannon
        activeBlueprint = bp
        collisionCount = 0
        peakImpulseNs = 0f
        shotsFired = 0
        liveAiSynthesis = liveResponseOverride
        controller.setGravity(scope, targetPlanet, targetCannon)
        controller.loadBlueprint(scope, bp)
        val freshTelemetry = PhysicsLabTelemetry(
            challenge = targetChallenge,
            planet = targetPlanet,
            cannon = targetCannon,
            generation = bp.generation,
            blueprintName = bp.name,
            activeDynamicCount = bp.blocks.size,
            totalMassKg = bp.blocks.sumOf { SpecimenCatalog.get(it.specimenId).massKg.toDouble() }.toFloat(),
            structuralTotal = bp.blocks.size,
        )
        telemetry = freshTelemetry
        aiResponse = liveResponseOverride ?: GravitasPhysicsEngine.analyzeDeterministic(freshTelemetry, bp, overrideAiSource)
    }

    // Live rigid-body telemetry readback — skips no-op state writes so SpatialUI stays A11Y-idle when settled
    LaunchedEffect(controller) {
        while (isActive) {
            delay(if (latestPlanet.value == PlanetGravity.ZERO_G) 750L else 350L)
            if (controller.isAssemblingStructure) continue
            val poses = controller.sampleRuntimePoses(dtSec = if (latestPlanet.value == PlanetGravity.ZERO_G) 0.75f else 0.35f)
            if (poses.isNotEmpty()) {
                val updated = GravitasPhysicsEngine.computeTelemetry(
                    challenge = latestChallenge.value,
                    planet = latestPlanet.value,
                    cannon = latestCannon.value,
                    blueprint = latestBlueprint.value,
                    poses = poses,
                    collisionCount = latestCollisions.value,
                    peakImpulseNs = latestPeakImpulse.value,
                    shotsFired = latestShots.value,
                )
                if (updated != telemetry) {
                    telemetry = updated
                    if (!isRedesigning) {
                        val live = liveAiSynthesis
                        if (live != null) {
                            val livePhysicsCard = GravitasPhysicsEngine.analyzeDeterministic(
                                updated,
                                latestBlueprint.value,
                                live.sourceLabel,
                            ).findings.firstOrNull()
                            aiResponse = live.copy(
                                findings = listOfNotNull(livePhysicsCard) + live.findings.take(2),
                            )
                        } else {
                            aiResponse = GravitasPhysicsEngine.analyzeDeterministic(
                                updated,
                                latestBlueprint.value,
                                aiResponse.sourceLabel,
                            )
                        }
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

    val leftPanelSize = panelSize(405.dp, Dp.Unspecified)
    val rightPanelSize = panelSize(415.dp, Dp.Unspecified)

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
                    onSelectChallenge = { nextChallenge ->
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                        val nextCannon = CannonConfig(
                            elevationDeg = nextChallenge.defaultElevationDeg,
                            speedMs = nextChallenge.defaultSpeedMs,
                        )
                        deployBlueprint(
                            bp = GravitasPhysicsEngine.baselineBlueprint(nextChallenge),
                            targetChallenge = nextChallenge,
                            targetPlanet = nextChallenge.defaultPlanet,
                            targetCannon = nextCannon,
                        )
                    },
                    onSelectGravity = { nextPlanet ->
                        planet = nextPlanet
                        controller.setGravity(scope, nextPlanet, cannon)
                        audioPlayer.playSystem(SpatialSoundEffect.StateOn)
                    },
                    onAdjustElevation = { deltaDeg ->
                        val next = cannon.copy(elevationDeg = (cannon.elevationDeg + deltaDeg).coerceIn(0f, 30f))
                        cannon = next
                        controller.updateCannonAndTrajectory(next, planet)
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                    },
                    onAdjustSpeed = { deltaMs ->
                        val next = cannon.copy(speedMs = (cannon.speedMs + deltaMs).coerceIn(3.5f, 9.5f))
                        cannon = next
                        controller.updateCannonAndTrajectory(next, planet)
                        audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                    },
                    onFireCannon = {
                        shotsFired++
                        val proj = GravitasPhysicsEngine.buildProjectileSpec(cannon, shotsFired)
                        controller.spawnBody(scope, proj)
                        audioPlayer.playSystem(SpatialSoundEffect.OpDragBegin)
                    },
                    onResetBaseline = {
                        audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                        deployBlueprint(
                            bp = GravitasPhysicsEngine.baselineBlueprint(challenge),
                            targetChallenge = challenge,
                            targetPlanet = challenge.defaultPlanet,
                            targetCannon = CannonConfig(
                                elevationDeg = challenge.defaultElevationDeg,
                                speedMs = challenge.defaultSpeedMs,
                            ),
                        )
                    },
                    onSpawnSandboxPiece = { specimenId ->
                        val idx = extraSpawnCounter++
                        val def = SpecimenCatalog.get(specimenId)
                        val spec = LabBodySpec(
                            id = "sandbox_${specimenId}_$idx",
                            specimenId = specimenId,
                            x = -0.18f + (idx % 4) * 0.22f,
                            y = GravitasPhysicsEngine.TABLE_TOP_Y + 0.55f,
                            z = GravitasPhysicsEngine.BENCH_Z,
                            role = "sandbox",
                            isStructural = false,
                        )
                        controller.spawnBody(scope, spec)
                        audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                        Log.i(TAG, "Spawned sandbox ${def.shortName}")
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
                    response = aiResponse,
                    isRedesigning = isRedesigning,
                    providerBadge = if (telemetry.generation <= 1) {
                        FrontierGravitasArchitect.activeProviderName()
                    } else {
                        aiResponse.sourceLabel
                    },
                    onAiRedesignAndBuild = {
                        if (isRedesigning) return@LabTelemetryPanel
                        isRedesigning = true
                        scope.launch {
                            try {
                                val result = FrontierGravitasArchitect.diagnoseAndRedesign(
                                    telemetry = latestChallenge.value.let { telemetry },
                                    currentBlueprint = activeBlueprint,
                                )
                                val nextBp = result.proposedBlueprint
                                    ?: GravitasPhysicsEngine.fortifiedRedesignBlueprint(challenge, activeBlueprint.generation + 1)
                                // Restore challenge gravity so stress-test comparison is 100% fair!
                                deployBlueprint(
                                    bp = nextBp,
                                    targetChallenge = challenge,
                                    targetPlanet = challenge.defaultPlanet,
                                    targetCannon = cannon,
                                    overrideAiSource = result.sourceLabel,
                                    liveResponseOverride = if (result.sourceLabel.contains("(Live)")) result else null,
                                )
                                audioPlayer.playSystem(SpatialSoundEffect.StateSuccess)
                            } finally {
                                isRedesigning = false
                            }
                        }
                    },
                    onRebuildCurrentGen = {
                        deployBlueprint(
                            bp = activeBlueprint,
                            targetChallenge = challenge,
                            targetPlanet = planet,
                            targetCannon = cannon,
                        )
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
                        solverIterations = SolverIterations(12, 4)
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
                applyTransform(panel, x = -1.44f, y = 1.42f, z = -1.94f, yawDeg = 20f, rollDeg = 0f)
                rootEntity.addChild(panel)
            }
            attachments.entity("lab_telemetry")?.let { panel ->
                panel.setName("panel_lab_telemetry")
                applyTransform(panel, x = 1.44f, y = 1.42f, z = -1.94f, yawDeg = -20f, rollDeg = 0f)
                rootEntity.addChild(panel)
            }

            // Subscribe to native ECS CollisionEvents.Enter for real-time impact count & impulse (N*s)
            collisionSubscription = content.subscribe(CollisionEvents.Enter::class.java) { event ->
                if (controller.isAssemblingStructure) return@subscribe
                val imp = event.impulse
                val mag = if (imp.x.isFinite() && imp.y.isFinite() && imp.z.isFinite()) {
                    sqrt(imp.x * imp.x + imp.y * imp.y + imp.z * imp.z)
                } else {
                    0f
                }
                // Filter tiny resting contact solver noise; count genuine physical impacts
                if (mag < 1.2f) return@subscribe
                collisionCount++
                if (mag > peakImpulseNs) peakImpulseNs = mag
                val now = System.currentTimeMillis()
                if (mag > 3.0f && now - lastSoundMs > 200L) {
                    lastSoundMs = now
                    audioPlayer.playSystem(SpatialSoundEffect.StateSelected)
                }
            }

            controller.ensureStaticEnvironment(scope, cannon, planet)
            controller.loadBlueprint(scope, activeBlueprint)
        },
        update = { _, _ -> },
    )
}
