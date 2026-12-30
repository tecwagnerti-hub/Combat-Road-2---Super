package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

enum class RaceCameraMode(val label: String) {
    CHASE_DYNAMIC("CHASE"),
    CHASE_CLOSE("PRÓXIMA"),
    HOOD("CAPÔ"),
    HELI("AÉREA")
}

enum class ActiveInputSource(val label: String) {
    TOUCH_AUTO("TOQUE • AUTO"),
    KEYBOARD("TECLADO"),
    GAMEPAD("GAMEPAD")
}

data class RaceInput(
    val steer: Float = 0f,          // -1 = left, +1 = right
    val throttle: Float = 0f,       // 0..1 manual throttle
    val brake: Float = 0f,          // 0..1 manual brake / drift trigger
    val autoThrottle: Boolean = true,
    val nitroRequested: Boolean = false,
    val inputSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO
)

data class AiRivalState(
    val name: String,
    val carId: ShowroomCarId,
    val paintHex: Long,
    var progress: Float,
    var lap: Int,
    var lateralOffset: Float,
    val targetLane: Float,
    val baseSpeedFactor: Float,
    var position: Vec3 = Vec3.ZERO,
    var groundY: Float = 0f,
    var roadPitchDeg: Float = 0f,
    var roadBankDeg: Float = 0f,
    var yawDeg: Float = 0f,
    var pitchDeg: Float = 0f,
    var rollDeg: Float = 0f,
    var steerVisualDeg: Float = 0f,
    var wheelSpinDeg: Float = 0f,
    var speedMs: Float = 0f
)

data class MinimapCarDot(
    val x: Float,
    val y: Float,
    val isPlayer: Boolean
)

/**
 * Immutable telemetry snapshot pushed cleanly from the GL loop to Compose HUD (~25Hz).
 */
data class RaceHudSnapshot(
    val speedKmh: Int = 0,
    val rpmNormalized: Float = 0.15f,
    val gear: String = "1",
    val nitroNormalized: Float = 0.65f,
    val nitroActive: Boolean = false,
    val isDrifting: Boolean = false,
    val activeDriftPoints: Int = 0,
    val totalDriftScore: Int = 0,
    val lap: Int = 1,
    val totalLaps: Int = 3,
    val position: Int = 1,
    val totalRacers: Int = 4,
    val currentLapTimeMs: Long = 0L,
    val bestLapTimeMs: Long? = null,
    val sectorName: String = "LARGADA / CHEGADA",
    val countdownLights: Int = 5,
    val isRaceStarted: Boolean = false,
    val isFinished: Boolean = false,
    val isOffTrack: Boolean = false,
    val isRespawnGhost: Boolean = false,
    val inputSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO,
    val cameraMode: RaceCameraMode = RaceCameraMode.CHASE_DYNAMIC,
    val minimapOutline: List<Pair<Float, Float>> = emptyList(),
    val minimapCars: List<MinimapCarDot> = emptyList(),
    val autoThrottle: Boolean = true,
    val steerVisual: Float = 0f
)

/**
 * Brand-new from-scratch Simcade Handling Engine inspired by Need for Speed & Blur.
 *
 * Verified OpenGL coordinate convention (Matrix.rotateM(angle, 0, 1, 0)):
 *  - forward = (sin(yaw), cos(yaw))
 *  - right   = (-cos(yaw), sin(yaw))  (verified: at yaw=0, fwd=+Z, screen right is -X)
 *  - omegaRad > 0 turns RIGHT (headingYawDeg decreases!)
 *  - steerVisualDeg < 0 points front wheels RIGHT on screen
 *  - pitchDeg < 0 lifts nose UP (acceleration squat & uphill)
 *  - rollDeg < 0 leans roof LEFT (during a RIGHT turn)
 *
 * Features:
 *  - Razor-sharp progressive steering with instant counter-steer response
 *  - True velocity-driven chassis with high-grip bite + smooth brake-to-drift / power-slide
 *  - Controlled slip angles (16°–34°) with natural drift-exit traction boost (zero snap-spins!)
 *  - Punchy supercar torque curve, 6-speed gearbox, downforce, slope & banking gravity
 *  - Damped spring-damper weight transfer (squat, dive, roll, kerb rumble)
 *  - Forgiving 4-corner guardrail scrape with sparks & bare-metal corner scratches
 */
class RacePhysicsEngine(
    val track: InterlagosTrack,
    val playerCarId: ShowroomCarId,
    val spoilerStyle: SpoilerStyle = SpoilerStyle.GT_WING,
    val totalLaps: Int = 3
) {
    // Public state read by RaceRenderer
    var position: Vec3 = Vec3.ZERO
        private set
    var groundY: Float = 0f
        private set
    var roadPitchDeg: Float = 0f
        private set
    var roadBankDeg: Float = 0f
        private set
    var headingYawDeg: Float = 0f
        private set
    var pitchDeg: Float = 0f
        private set
    var rollDeg: Float = 0f
        private set
    var steerVisualDeg: Float = 0f
        private set
    var speedMs: Float = 0f
        private set
    var forwardSpeedMs: Float = 0f
        private set
    var lateralSpeedMs: Float = 0f
        private set
    var wheelSpinDeg: Float = 0f
        private set
    var nitro: Float = 0.72f
        private set
    var nitroActive: Boolean = false
        private set
    var isDrifting: Boolean = false
        private set
    var isBraking: Boolean = false
        private set
    var isOffTrack: Boolean = false
        private set
    var respawnGhostTimer: Float = 0f
        private set
    val isRespawnGhost: Boolean
        get() = respawnGhostTimer > 0f
    val isRespawnBlinkVisible: Boolean
        get() = respawnGhostTimer <= 0f || ((respawnGhostTimer * 10f).toInt() % 2 == 0)
    val trackProgress: Float
        get() = lastProgress
    var lap: Int = 1
        private set
    var isFinished: Boolean = false
        private set

    // Velocity & drift telemetry for dynamic NFS/Blur chase camera
    var velX: Float = 0f
        private set
    var velZ: Float = 0f
        private set
    var slipAngleDeg: Float = 0f
        private set
    var driftFactor: Float = 0f
        private set
    var collisionCameraShake: Float = 0f
        private set

    // Smooth interpolated render pose (120Hz physics -> stutter-free display)
    var renderPosition: Vec3 = Vec3.ZERO
        private set
    var renderGroundY: Float = 0f
        private set
    var renderYawDeg: Float = 0f
        private set
    var renderPitchDeg: Float = 0f
        private set
    var renderRollDeg: Float = 0f
        private set
    var renderRoadPitchDeg: Float = 0f
        private set
    var renderRoadBankDeg: Float = 0f
        private set
    var renderSteerVisualDeg: Float = 0f
        private set

    // Audio event triggers
    var shiftEventSeq: Int = 0
        private set
    var collisionEventSeq: Int = 0
        private set
    var lastCollisionIntensity: Float = 0f
        private set
    private var collisionSoundCooldown: Float = 0f

    // Real-time wall-scrape spark emission & per-corner scratch wear (0..1)
    var scrapeIntensity: Float = 0f
        private set
    var scrapeWorldPos: Vec3 = Vec3.ZERO
        private set
    var scrapeNormalX: Float = 0f
        private set
    var scrapeNormalZ: Float = 0f
        private set
    var scrapeTangentX: Float = 0f
        private set
    var scrapeTangentZ: Float = 0f
        private set
    var scratchFL: Float = 0f
        private set
    var scratchFR: Float = 0f
        private set
    var scratchRL: Float = 0f
        private set
    var scratchRR: Float = 0f
        private set

    // Interpolation snapshots
    private var prevPosition: Vec3 = Vec3.ZERO
    private var prevGroundY: Float = 0f
    private var prevYawDeg: Float = 0f
    private var prevPitchDeg: Float = 0f
    private var prevRollDeg: Float = 0f
    private var prevRoadPitchDeg: Float = 0f
    private var prevRoadBankDeg: Float = 0f
    private var prevSteerVisualDeg: Float = 0f

    // Dynamic chassis state (all signed so +steer = +omega = RIGHT)
    private var steerSmoothed: Float = 0f       // -1 (left) .. +1 (right)
    private var omegaRad: Float = 0f            // + = turning RIGHT
    private var driftDir: Float = 0f            // -1 = drifting LEFT, +1 = drifting RIGHT
    private var driftHoldTimer: Float = 0f
    private var trailBrakeMemory: Float = 0f
    private var exitBoostTimer: Float = 0f

    // Spring-damper suspension state
    private var suspY: Float = 0f
    private var suspVelY: Float = 0f
    private var suspPitchDeg: Float = 0f
    private var suspPitchVel: Float = 0f
    private var suspRollDeg: Float = 0f
    private var suspRollVel: Float = 0f
    private var kerbPhase: Float = 0f
    private var lastFwdAccel: Float = 0f
    private var lastLatAccel: Float = 0f

    // Car-specific tuning derived directly from showroom specs & wing choice
    private val massKg: Float = playerCarId.weightKg.toFloat()
    private val wheelBase: Float = playerCarId.wheelBase
    private val wheelRadius: Float = playerCarId.wheelRadius
    private val halfBodyW: Float = playerCarId.trackHalfWidth + 0.08f
    private val halfBodyL: Float = 2.26f
    private val gravity: Float = 9.81f

    private val gripScore: Float = playerCarId.gripScore.coerceIn(0.65f, 1.0f)
    private val wingGripBonus: Float = when (spoilerStyle) {
        SpoilerStyle.GT_WING -> 0.22f
        SpoilerStyle.DUCKTAIL -> 0.12f
        SpoilerStyle.CLEAN_LIP -> 0.04f
    }
    private val maxSpeedMs: Float = (playerCarId.topSpeedKmh / 3.6f).coerceIn(82f, 108f)
    private val peakAccelMs2: Float = (playerCarId.horsepower / massKg * 28.5f).coerceIn(11.5f, 17.5f)
    private val maxBrakeDecelMs2: Float = 14.5f
    private val baseMaxLatAccelMs2: Float = (14.8f + gripScore * 4.4f) // ~1.75G–2.0G planted grip!

    private val gearRatios = floatArrayOf(3.22f, 2.24f, 1.66f, 1.28f, 1.02f, 0.84f)
    private val finalDrive = 3.55f
    private val maxRpm = 8400f
    private val idleRpm = 1400f
    private var currentGearIndex: Int = 0
    private var shiftCutTimer: Float = 0f
    private var currentRpm: Float = idleRpm

    // Fixed-timestep accumulator (120Hz for rock-solid feel at every framerate)
    private var physicsAccum: Float = 0f
    private val fixedDt: Float = 1f / 120f

    // Race progression & HUD telemetry
    private var hintSampleIndex: Int = -1
    private var lastProgress: Float = 0f
    private var passedHalfway: Boolean = false
    private var playerTotalProgress: Float = 0f
    private var countdownTimer: Float = 0f
    var countdownLights: Int = 5
        private set
    var isRaceStarted: Boolean = false
        private set
    private var currentLapTimeMs: Long = 0L
    private var bestLapTimeMs: Long? = null
    private var activeDriftPoints: Float = 0f
    private var totalDriftScore: Int = 0
    private var currentSectorName: String = "LARGADA / CHEGADA"
    private var currentInputSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO
    private var currentAutoThrottle: Boolean = true
    private var nitroCooldown: Float = 0f

    // 3 AI rivals
    val rivals: List<AiRivalState> = listOf(
        AiRivalState("M. SILVA", ShowroomCarId.AVENTADOR_SVJ, 0xD9262A, 0f, 1, 3.4f, 3.2f, 0.90f),
        AiRivalState("K. SATO", ShowroomCarId.FORD_GT_2017, 0x0BA5E0, 0f, 1, -3.4f, -3.0f, 0.85f),
        AiRivalState("L. ROSSI", ShowroomCarId.VULCAN_GT3, 0xD89A1C, 0f, 1, 3.4f, -1.8f, 0.92f)
    )

    init {
        reset()
    }

    fun reset() {
        val (startPos, startYaw) = track.getStartGridTransform(0)
        position = startPos
        headingYawDeg = startYaw
        velX = 0f
        velZ = 0f
        speedMs = 0f
        forwardSpeedMs = 0f
        lateralSpeedMs = 0f
        slipAngleDeg = 0f
        steerSmoothed = 0f
        steerVisualDeg = 0f
        omegaRad = 0f
        driftFactor = 0f
        driftDir = 0f
        driftHoldTimer = 0f
        trailBrakeMemory = 0f
        exitBoostTimer = 0f
        suspY = 0f
        suspVelY = 0f
        suspPitchDeg = 0f
        suspPitchVel = 0f
        suspRollDeg = 0f
        suspRollVel = 0f
        kerbPhase = 0f
        lastFwdAccel = 0f
        lastLatAccel = 0f
        collisionCameraShake = 0f
        collisionSoundCooldown = 0f
        scrapeIntensity = 0f
        scratchFL = 0f
        scratchFR = 0f
        scratchRL = 0f
        scratchRR = 0f
        wheelSpinDeg = 0f
        nitro = 0.72f
        nitroActive = false
        nitroCooldown = 0f
        isDrifting = false
        isBraking = false
        isOffTrack = false
        respawnGhostTimer = 0f
        lap = 1
        isFinished = false
        passedHalfway = false
        currentLapTimeMs = 0L
        bestLapTimeMs = null
        activeDriftPoints = 0f
        totalDriftScore = 0
        countdownTimer = 0f
        countdownLights = 5
        isRaceStarted = false
        currentGearIndex = 0
        shiftCutTimer = 0f
        currentRpm = idleRpm
        physicsAccum = 0f

        val proj = track.project(position)
        hintSampleIndex = proj.sampleIndex
        groundY = proj.groundY
        roadPitchDeg = -asin(proj.sample.forward.y.coerceIn(-0.4f, 0.4f)) * RAD_TO_DEG
        roadBankDeg = -proj.sample.bankingRad * RAD_TO_DEG
        pitchDeg = roadPitchDeg
        rollDeg = roadBankDeg
        lastProgress = proj.progress
        playerTotalProgress = proj.progress
        currentSectorName = proj.sample.sectorName

        prevPosition = position
        prevGroundY = groundY
        prevYawDeg = headingYawDeg
        prevPitchDeg = pitchDeg
        prevRollDeg = rollDeg
        prevRoadPitchDeg = roadPitchDeg
        prevRoadBankDeg = roadBankDeg
        prevSteerVisualDeg = steerVisualDeg
        syncRenderPose(1f)

        rivals.forEachIndexed { idx, rival ->
            val (rPos, rYaw) = track.getStartGridTransform(idx + 1)
            val rProj = track.project(rPos)
            rival.position = rPos
            rival.groundY = rProj.groundY
            rival.yawDeg = rYaw
            rival.progress = rProj.progress
            rival.lap = 1
            rival.lateralOffset = rProj.lateralOffset
            rival.speedMs = 0f
            rival.wheelSpinDeg = 0f
            rival.roadPitchDeg = -asin(rProj.sample.forward.y.coerceIn(-0.4f, 0.4f)) * RAD_TO_DEG
            rival.roadBankDeg = -rProj.sample.bankingRad * RAD_TO_DEG
            rival.pitchDeg = rival.roadPitchDeg
            rival.rollDeg = rival.roadBankDeg
            rival.steerVisualDeg = 0f
        }
    }

    fun triggerNitro() {
        if (!isRaceStarted || isFinished) return
        if (nitro >= 0.16f && nitroCooldown <= 0f) {
            nitroActive = true
        }
    }

    fun step(dtRaw: Float, input: RaceInput) {
        val frameDt = dtRaw.coerceIn(0f, 0.05f)
        currentInputSource = input.inputSource
        currentAutoThrottle = input.autoThrottle
        if (input.nitroRequested) triggerNitro()

        physicsAccum += frameDt
        var steps = 0
        while (physicsAccum >= fixedDt && steps < 6) {
            savePrevPose()
            stepFixed(fixedDt, input)
            physicsAccum -= fixedDt
            steps++
        }
        val alpha = (physicsAccum / fixedDt).coerceIn(0f, 1f)
        syncRenderPose(alpha)
    }

    private fun savePrevPose() {
        prevPosition = position
        prevGroundY = groundY
        prevYawDeg = headingYawDeg
        prevPitchDeg = pitchDeg
        prevRollDeg = rollDeg
        prevRoadPitchDeg = roadPitchDeg
        prevRoadBankDeg = roadBankDeg
        prevSteerVisualDeg = steerVisualDeg
    }

    private fun syncRenderPose(alpha: Float) {
        renderPosition = Vec3.lerp(prevPosition, position, alpha)
        renderGroundY = prevGroundY + (groundY - prevGroundY) * alpha
        renderYawDeg = prevYawDeg + wrapAngleDeg(headingYawDeg - prevYawDeg) * alpha
        renderPitchDeg = prevPitchDeg + (pitchDeg - prevPitchDeg) * alpha
        renderRollDeg = prevRollDeg + (rollDeg - prevRollDeg) * alpha
        renderRoadPitchDeg = prevRoadPitchDeg + (roadPitchDeg - prevRoadPitchDeg) * alpha
        renderRoadBankDeg = prevRoadBankDeg + (roadBankDeg - prevRoadBankDeg) * alpha
        renderSteerVisualDeg = prevSteerVisualDeg + (steerVisualDeg - prevSteerVisualDeg) * alpha
    }

    private fun stepFixed(dt: Float, input: RaceInput) {
        if (nitroCooldown > 0f) nitroCooldown = (nitroCooldown - dt).coerceAtLeast(0f)
        if (collisionSoundCooldown > 0f) collisionSoundCooldown = (collisionSoundCooldown - dt).coerceAtLeast(0f)
        if (collisionCameraShake > 0f) collisionCameraShake = (collisionCameraShake * exp(-dt * 10.0).toFloat()).coerceAtLeast(0f)
        if (exitBoostTimer > 0f) exitBoostTimer = (exitBoostTimer - dt).coerceAtLeast(0f)
        if (respawnGhostTimer > 0f) respawnGhostTimer = (respawnGhostTimer - dt).coerceAtLeast(0f)
        scrapeIntensity = (scrapeIntensity * exp(-dt * 14.0).toFloat()).coerceAtLeast(0f)

        // Starting lights countdown
        if (!isRaceStarted) {
            countdownTimer += dt
            countdownLights = (5 - (countdownTimer / 0.56f).toInt()).coerceIn(0, 5)
            currentRpm = idleRpm + 2600f * (0.5f + 0.5f * sin(countdownTimer * 14f))
            if (countdownLights == 0) isRaceStarted = true
            return
        }

        if (!isFinished) currentLapTimeMs += (dt * 1000f).toLong()

        // --- 1. INPUT CONDITIONING (crisp NFS / Blur response!) ---
        val brakeInput = input.brake.coerceIn(0f, 1f)
        val throttleInput = when {
            isFinished -> 0.14f
            input.throttle > 0.05f -> input.throttle.coerceIn(0f, 1f)
            input.autoThrottle && brakeInput < 0.08f -> 1.0f
            else -> 0f
        }
        isBraking = brakeInput > 0.12f

        // Progressive curve gives surgical control on slight taps and full authority on hard holds
        val rawSteer = input.steer.coerceIn(-1f, 1f)
        val shapedSteer = sign(rawSteer) * abs(rawSteer).pow(1.08f)
        val isCounterSteering = rawSteer != 0f && steerSmoothed != 0f && sign(rawSteer) != sign(steerSmoothed)
        val steerRate = when {
            isCounterSteering -> 22.0f // Instant snap when catching a slide or flicking chicanes!
            abs(shapedSteer) > abs(steerSmoothed) -> 15.5f
            else -> 18.0f // Crisp self-centering return!
        }
        steerSmoothed += (shapedSteer - steerSmoothed) * (1f - exp(-dt * steerRate).toFloat())

        // Visual front-wheel angle is computed after angular velocity & slip angle update
        // so the front tires always match the exact path the car is curving/traveling.

        // Nitro consumption & passive high-speed recharge
        if (nitroActive) {
            nitro -= dt * 0.25f
            if (nitro <= 0.01f) {
                nitro = 0f
                nitroActive = false
                nitroCooldown = 0.55f
            }
        } else if (!isFinished) {
            val speedCharge = (abs(forwardSpeedMs) / 78f).coerceIn(0f, 1f)
            nitro = (nitro + dt * speedCharge * 0.025f).coerceAtMost(1f)
        }

        // --- 2. BASIS VECTORS & LOCAL VELOCITY DECOMPOSITION ---
        val yawRad = headingYawDeg * DEG_TO_RAD
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = -cos(yawRad)
        val rightZ = sin(yawRad)

        var vFwd = velX * fwdX + velZ * fwdZ
        var vRight = velX * rightX + velZ * rightZ

        // Track info beneath car (slope, banking, kerbs, surface)
        val preProj = track.project(position, hintSampleIndex)
        hintSampleIndex = preProj.sampleIndex
        val halfW = preProj.sample.halfWidth
        val onKerb = abs(preProj.lateralOffset) in (halfW - 0.1f)..(halfW + 1.5f)
        isOffTrack = abs(preProj.lateralOffset) > halfW + 1.0f

        // --- 3. WEIGHT & SPEED-DRIVEN DRIFT STATE MACHINE (Brake-then-turn OR Brake+turn!) ---
        val absSteer = abs(steerSmoothed)
        val speedAbs = sqrt(vFwd * vFwd + vRight * vRight)
        if (brakeInput > 0.14f && vFwd > 10f) {
            trailBrakeMemory = 0.45f
        } else if (trailBrakeMemory > 0f) {
            trailBrakeMemory = (trailBrakeMemory - dt).coerceAtLeast(0f)
        }
        val canDrift = !isOffTrack && vFwd > 11f && !isFinished
        val speedWeightFactor = (vFwd / 58f).coerceIn(0.45f, 1.35f) * (massKg / 1450f).coerceIn(0.90f, 1.25f)
        val counterSteeringOutOfDrift = driftFactor > 0.16f && rawSteer != 0f && sign(rawSteer) != driftDir && brakeInput < 0.10f && trailBrakeMemory < 0.08f
        val brakeTurningDrift = (brakeInput > 0.10f || trailBrakeMemory > 0.06f) && absSteer > 0.14f
        val highSpeedSnapDrift = vFwd > 44f && absSteer > 0.78f && brakeInput > 0.04f
        val initiateDrift = canDrift && !counterSteeringOutOfDrift && (
            brakeTurningDrift || highSpeedSnapDrift ||
                (driftFactor > 0.25f && absSteer > 0.14f && (brakeInput > 0.04f || throttleInput > 0.45f))
            )

        if (initiateDrift) {
            if (driftFactor < 0.18f || (absSteer > 0.42f && sign(steerSmoothed) != driftDir)) {
                driftDir = sign(steerSmoothed)
            }
            driftHoldTimer = 0.34f
            driftFactor = (driftFactor + dt * (4.6f + speedWeightFactor * 1.4f)).coerceAtMost(1f)
        } else {
            if (driftHoldTimer > 0f && !counterSteeringOutOfDrift && absSteer > 0.16f && vFwd > 11f) {
                driftHoldTimer -= dt
            } else {
                val wasDrifting = driftFactor > 0.45f
                val decayRate = if (counterSteeringOutOfDrift) 7.5f else 4.6f
                driftFactor = (driftFactor - dt * decayRate).coerceAtLeast(0f)
                // Signature mini-boost when cleanly straightening out of a sustained drift!
                if (wasDrifting && driftFactor < 0.12f && throttleInput > 0.5f && vFwd > 20f) {
                    exitBoostTimer = 0.55f
                }
            }
        }

        // --- 4. LONGITUDINAL ACCELERATION, BRAKING, REVERSE & DOWNFORCE ---
        val speedRatio = (abs(vFwd) / maxSpeedMs).coerceIn(0f, 1.35f)
        val downforceFactor = 1f + wingGripBonus * (speedRatio * speedRatio).coerceAtMost(1.3f)

        // Slope gravity along car forward & right
        val slopeSin = preProj.sample.forward.y.coerceIn(-0.22f, 0.22f)
        val bankSin = sin(preProj.sample.bankingRad)
        val fwdSlopeAlign = fwdX * preProj.sample.forward.x + fwdZ * preProj.sample.forward.z
        val rightSlopeAlign = rightX * preProj.sample.forward.x + rightZ * preProj.sample.forward.z
        val fwdBankAlign = fwdX * preProj.sample.right.x + fwdZ * preProj.sample.right.z
        val rightBankAlign = rightX * preProj.sample.right.x + rightZ * preProj.sample.right.z

        val gravFwdAccel = -gravity * (slopeSin * fwdSlopeAlign + bankSin * fwdBankAlign)
        val gravRightAccel = -gravity * (slopeSin * rightSlopeAlign + bankSin * rightBankAlign)

        // 6-speed gearbox & RPM curve
        val wheelOmega = abs(vFwd) / wheelRadius
        val rawEngineRpm = (wheelOmega * gearRatios[currentGearIndex] * finalDrive * 60f / (2f * PI.toFloat()))
            .coerceIn(idleRpm, maxRpm + 250f)

        if (shiftCutTimer > 0f) {
            shiftCutTimer = (shiftCutTimer - dt).coerceAtLeast(0f)
        } else if (rawEngineRpm >= 7920f && currentGearIndex < gearRatios.lastIndex && vFwd > 7f) {
            currentGearIndex++
            shiftCutTimer = 0.055f
            shiftEventSeq++
        } else if (rawEngineRpm < 3600f && currentGearIndex > 0) {
            currentGearIndex--
        }
        currentRpm += (rawEngineRpm.coerceAtMost(maxRpm) - currentRpm) * (dt * 18f).coerceAtMost(1f)

        val rpmNorm = (currentRpm / maxRpm).coerceIn(0.18f, 1.0f)
        val gearPull = (1.40f - currentGearIndex * 0.11f).coerceIn(0.75f, 1.40f)
        val torqueFill = (0.78f + 0.32f * sin(rpmNorm * PI.toFloat() * 0.85f)).coerceIn(0.74f, 1.12f)
        val topEndTaper = (1f - (speedRatio.pow(2.4f))).coerceIn(0f, 1f)
        val nitroAccel = if (nitroActive) 11.2f else 0f
        val driftExitAccel = if (exitBoostTimer > 0f) 4.6f else 0f
        val shiftScale = if (shiftCutTimer > 0f) 0.58f else 1.0f

        var aFwd = gravFwdAccel
        if (throttleInput > 0.01f) {
            if (vFwd >= -0.8f) {
                val effectiveTopScale = if (nitroActive) topEndTaper.coerceAtLeast(0.35f) else topEndTaper
                aFwd += peakAccelMs2 * gearPull * torqueFill * throttleInput * effectiveTopScale * shiftScale
                aFwd += nitroAccel + driftExitAccel
            } else {
                aFwd += maxBrakeDecelMs2 * throttleInput
            }
        }

        if (brakeInput > 0.01f) {
            if (vFwd > 1.2f) {
                val brakeScale = if (driftFactor > 0.20f) 0.24f else 1.0f
                aFwd -= maxBrakeDecelMs2 * brakeInput * brakeScale
            } else if (vFwd > -18f) {
                aFwd -= 8.0f * brakeInput
            }
        }

        val aeroDrag = (if (isOffTrack) 0.0022f else 0.00125f) * vFwd * abs(vFwd)
        val coastDrag = if (throttleInput < 0.02f && brakeInput < 0.02f) 1.85f * sign(vFwd) else 0f
        val offTrackDrag = if (isOffTrack) 4.2f * sign(vFwd) else 0f
        val steerScrubDrag = absSteer * absSteer * (if (driftFactor > 0.25f) 3.4f else 1.1f) * (vFwd / 60f).coerceIn(0f, 1.3f)
        aFwd -= (aeroDrag + coastDrag + offTrackDrag + steerScrubDrag)

        vFwd += aFwd * dt
        if (throttleInput < 0.01f && brakeInput < 0.01f && speedAbs < 0.45f) {
            vFwd *= exp(-dt * 7.0).toFloat()
            vRight *= exp(-dt * 8.0).toFloat()
        }
        val maxCap = if (nitroActive) maxSpeedMs * 1.19f else maxSpeedMs
        vFwd = vFwd.coerceIn(-18f, maxCap)

        // --- 5. DIRECT BLUR/NFS CARVING STEERING (+omega = RIGHT, follows front wheels!) ---
        val surfaceGrip = if (isOffTrack) 0.62f else 1.0f
        val gripFactor = (0.90f + gripScore * 0.22f) * (1f + wingGripBonus * 0.22f) * surfaceGrip

        val targetOmegaRad: Float
        if (speedAbs < 0.20f) {
            targetOmegaRad = 0f
        } else if (vFwd >= -0.4f) {
            // High-authority speed-mapped turn rate so every steering angle immediately pitches the nose into corners!
            // ~112 deg/s at 55 km/h, ~72 deg/s at 150 km/h, ~49 deg/s at 250 km/h, ~41 deg/s at 340 km/h
            val lowSpeedRamp = (vFwd / 5.5f).coerceIn(0f, 1f)
            val gripTurnRateMax = (2.30f / (1f + vFwd * 0.025f)).coerceIn(0.68f, 2.05f) * gripFactor * lowSpeedRamp
            val gripOmega = steerSmoothed * gripTurnRateMax

            // Controlled brake-to-drift adds crisp extra nose rotation without spinning out
            val driftSteerBlend = (steerSmoothed * 0.85f + driftDir * 0.25f).coerceIn(-1.15f, 1.15f)
            val driftOmega = driftSteerBlend * (gripTurnRateMax * 1.32f)
            targetOmegaRad = gripOmega + (driftOmega - gripOmega) * driftFactor
        } else {
            // Authentic reverse steering geometry (holding RIGHT backs rear right -> nose swings LEFT!)
            val revRamp = (abs(vFwd) / 4.5f).coerceIn(0f, 1f)
            targetOmegaRad = -steerSmoothed * 1.35f * revRamp
        }

        // Ultra-crisp turn-in & return-to-straight (zero sluggishness, zero wobble!)
        val yawResponsiveness = when {
            isOffTrack -> 8.5f
            driftFactor > 0.25f -> 11.5f
            else -> 19.5f
        }
        omegaRad += (targetOmegaRad - omegaRad) * (1f - exp(-dt * yawResponsiveness).toFloat())

        // Rotate chassis yaw: remember +omega = RIGHT = decreasing headingYawDeg!
        val dYawRad = -omegaRad * dt
        headingYawDeg += dYawRad * RAD_TO_DEG

        // Rotate velocity frame with chassis so forward momentum bends cleanly through corners
        // (grip mode keeps velocity tightly locked along front wheels — zero 2D sideways hovercraft sliding!)
        val velFollowRatio = when {
            isOffTrack -> 0.55f
            driftFactor > 0.20f -> 0.52f
            else -> 0.94f
        }
        val frameRotRad = -dYawRad * velFollowRatio
        val cosDy = cos(frameRotRad)
        val sinDy = sin(frameRotRad)
        val rotFwd = vFwd * cosDy + vRight * sinDy
        val rotRight = -vFwd * sinDy + vRight * cosDy
        vFwd = rotFwd
        vRight = rotRight + gravRightAccel * dt * (if (driftFactor > 0.20f) 0.65f else 0.18f)

        // Desired slip angle: 0 in grip mode, weighty speed-driven tail-out angle during drift!
        val desiredDriftSlip = if (driftFactor > 0.12f && vFwd > 11f) {
            val weightBias = (massKg / 1450f).coerceIn(0.85f, 1.25f)
            val spdBias = (vFwd / 54f).coerceIn(0.55f, 1.22f)
            val slipBase = (0.26f * weightBias * spdBias).coerceIn(0.18f, 0.34f)
            val slipFrac = (slipBase * driftDir + steerSmoothed * 0.12f).coerceIn(-0.42f, 0.42f)
            vFwd * slipFrac * driftFactor
        } else {
            0f
        }
        val lateralGripRate = when {
            isOffTrack -> 6.5f
            driftFactor > 0.20f -> 6.2f
            else -> 24.0f // Planted front+rear tire bite in grip mode!
        }
        vRight += (desiredDriftSlip - vRight) * (1f - exp(-dt * lateralGripRate).toFloat())
        // Strict slip clamp keeps normal steering laser-precise and drifts exhilarating yet controllable
        val maxAllowedSlipSpeed = abs(vFwd) * (if (driftFactor > 0.20f) 0.48f else 0.08f) + 0.35f
        vRight = vRight.coerceIn(-maxAllowedSlipSpeed, maxAllowedSlipSpeed)

        // Clean, zero-noise centripetal lateral acceleration for body roll feel (+ = accelerating RIGHT -> leans LEFT)
        lastFwdAccel = aFwd
        lastLatAccel = (vFwd * omegaRad).coerceIn(-20f, 20f)

        // Reconstruct world velocity STRICTLY from updated car-local (vFwd, vRight)
        val newYawRad = headingYawDeg * DEG_TO_RAD
        val nFwdX = sin(newYawRad)
        val nFwdZ = cos(newYawRad)
        val nRightX = -cos(newYawRad)
        val nRightZ = sin(newYawRad)
        velX = nFwdX * vFwd + nRightX * vRight
        velZ = nFwdZ * vFwd + nRightZ * vRight

        // Integrate world position directly from TRUE velocity!
        position = Vec3(position.x + velX * dt, position.y, position.z + velZ * dt)

        // --- 6. FORGIVING, REALISTIC 4-CORNER GUARDRAIL COLLISIONS + SPARKS & SCRATCHES ---
        var proj = track.project(position, hintSampleIndex)
        hintSampleIndex = proj.sampleIndex
        currentSectorName = proj.sample.sectorName

        val wallFaceDist = proj.sample.halfWidth + 4.92f
        val sampleR = proj.sample.right
        val corners = arrayOf(
            halfBodyW to halfBodyL,    // Front Right (+right)
            -halfBodyW to halfBodyL,   // Front Left  (-right)
            halfBodyW to -halfBodyL,   // Rear Right
            -halfBodyW to -halfBodyL   // Rear Left
        )

        var maxPen = 0f
        var hitSide = 0f
        var hitLX = 0f
        var hitLZ = 0f
        var hitRX = 0f
        var hitRZ = 0f

        for ((lx, lz) in corners) {
            val rx = nRightX * lx + nFwdX * lz
            val rz = nRightZ * lx + nFwdZ * lz
            val cornerLat = proj.lateralOffset + (rx * sampleR.x + rz * sampleR.z)
            if (abs(cornerLat) > wallFaceDist) {
                val side = if (cornerLat > 0f) 1f else -1f
                val pen = abs(cornerLat) - wallFaceDist
                if (pen > maxPen) {
                    maxPen = pen
                    hitSide = side
                    hitLX = lx
                    hitLZ = lz
                    hitRX = rx
                    hitRZ = rz
                }
            }
        }

        if (maxPen > 0f) {
            val nx = -sampleR.x * hitSide
            val nz = -sampleR.z * hitSide
            val tx = -nz
            val tz = nx

            // Push cleanly off barrier
            position = Vec3(position.x + nx * (maxPen + 0.02f), position.y, position.z + nz * (maxPen + 0.02f))

            val vn = velX * nx + velZ * nz
            val vt = velX * tx + velZ * tz
            val tangSpeed = abs(vt)
            val cosImpact = abs(nFwdX * nx + nFwdZ * nz)
            val isGlancing = cosImpact < 0.62f

            // Emit sparks & build corner scratches on wall contact
            if (tangSpeed > 2.5f || -vn > 1.2f) {
                val strength = ((tangSpeed / 26f) + (-vn.coerceAtMost(0f) / 14f)).coerceIn(0.24f, 1.0f)
                scrapeIntensity = maxOf(scrapeIntensity, strength)
                scrapeWorldPos = Vec3(position.x + hitRX, proj.groundY + 0.42f, position.z + hitRZ)
                scrapeNormalX = nx
                scrapeNormalZ = nz
                val moveDir = if (vt >= 0f) -1f else 1f
                scrapeTangentX = tx * moveDir
                scrapeTangentZ = tz * moveDir

                val wear = dt * (0.50f + strength * 1.4f)
                when {
                    hitLZ > 0f && hitLX < 0f -> scratchFL = (scratchFL + wear).coerceAtMost(1f)
                    hitLZ > 0f && hitLX > 0f -> scratchFR = (scratchFR + wear).coerceAtMost(1f)
                    hitLZ < 0f && hitLX < 0f -> scratchRL = (scratchRL + wear).coerceAtMost(1f)
                    else -> scratchRR = (scratchRR + wear).coerceAtMost(1f)
                }
            }

            if (vn < 0f) {
                val impactSpeed = -vn
                val hardFrontalCrash = !isRespawnGhost && !isFinished && (
                    (!isGlancing && impactSpeed >= 13.5f) ||
                        (cosImpact >= 0.35f && impactSpeed >= 24.0f)
                    )
                if (hardFrontalCrash) {
                    // Reset car onto track centerline pointing forward at medium speed, blinking & intangible
                    val recSample = proj.sample
                    val recYawDeg = atan2(recSample.forward.x, recSample.forward.z) * RAD_TO_DEG
                    val recSpeed = (maxSpeedMs * 0.42f).coerceIn(32f, 42f)
                    position = Vec3(recSample.position.x, proj.groundY + 0.04f, recSample.position.z)
                    headingYawDeg = recYawDeg
                    velX = recSample.forward.x * recSpeed
                    velZ = recSample.forward.z * recSpeed
                    forwardSpeedMs = recSpeed
                    lateralSpeedMs = 0f
                    speedMs = recSpeed
                    omegaRad = 0f
                    driftFactor = 0f
                    driftDir = 0f
                    driftHoldTimer = 0f
                    trailBrakeMemory = 0f
                    steerSmoothed = 0f
                    suspPitchVel = 0f
                    suspRollVel = 0f
                    respawnGhostTimer = 2.6f
                    collisionCameraShake = 1.0f
                    if (collisionSoundCooldown <= 0f) {
                        collisionEventSeq++
                        lastCollisionIntensity = 1.0f
                        collisionSoundCooldown = 0.35f
                    }
                } else {
                    if (isGlancing) {
                        // Clean rail scrape: deflect gently off barrier, retain momentum, ZERO wild spin!
                        val bounce = 0.08f
                        velX -= (1f + bounce) * vn * nx
                        velZ -= (1f + bounce) * vn * nz
                        velX -= vt * tx * (dt * 0.65f).coerceAtMost(0.08f)
                        velZ -= vt * tz * (dt * 0.65f).coerceAtMost(0.08f)
                        omegaRad *= exp(-dt * 12.0).toFloat()
                        driftFactor *= exp(-dt * 5.0).toFloat()
                    } else {
                        // Solid moderate impact: realistic damped rebound + weight jolt
                        val bounce = if (impactSpeed > 6f) 0.22f else 0.10f
                        velX -= (1f + bounce) * vn * nx
                        velZ -= (1f + bounce) * vn * nz
                        velX *= 0.78f
                        velZ *= 0.78f
                        omegaRad *= 0.35f
                        driftFactor = 0f
                    }

                    if (impactSpeed > 1.8f || (isGlancing && tangSpeed > 7f)) {
                        val intensity = if (isGlancing) {
                            ((impactSpeed / 22f) + (tangSpeed / 58f)).coerceIn(0.14f, 0.52f)
                        } else {
                            (impactSpeed / 16f).coerceIn(0.22f, 1.0f)
                        }
                        collisionCameraShake = maxOf(collisionCameraShake, intensity)
                        suspVelY += intensity * 0.45f
                        suspPitchVel += (if (hitLZ > 0f) 1f else -1f) * intensity * (if (isGlancing) 8f else 20f)
                        suspRollVel += -hitSide * intensity * (if (isGlancing) 10f else 18f)
                        if (impactSpeed > 2.5f && collisionSoundCooldown <= 0f) {
                            collisionEventSeq++
                            lastCollisionIntensity = intensity
                            collisionSoundCooldown = 0.22f
                        }
                    }
                }
            }
            proj = track.project(position, hintSampleIndex)
            hintSampleIndex = proj.sampleIndex
        }

        // --- 7. CAR-TO-CAR BUMP COLLISIONS (skipped while blinking intangible after a hard crash) ---
        if (!isRespawnGhost) {
            for (rival in rivals) {
                val dx = position.x - rival.position.x
                val dz = position.z - rival.position.z
                val distSq = dx * dx + dz * dz
                val minSep = 2.42f
                if (distSq in 0.001f..(minSep * minSep)) {
                    val dist = sqrt(distSq)
                    val nx = dx / dist
                    val nz = dz / dist
                    val pen = minSep - dist
                    position = Vec3(position.x + nx * pen * 0.72f, position.y, position.z + nz * pen * 0.72f)

                    val rYaw = rival.yawDeg * DEG_TO_RAD
                    val rvx = sin(rYaw) * rival.speedMs
                    val rvz = cos(rYaw) * rival.speedMs
                    val rvn = (velX - rvx) * nx + (velZ - rvz) * nz
                    if (rvn < 0f) {
                        val push = -1.25f * rvn * 0.55f
                        velX += push * nx
                        velZ += push * nz
                        val intensity = (-rvn / 16f).coerceIn(0.22f, 1.0f)
                        collisionCameraShake = maxOf(collisionCameraShake, intensity * 0.85f)
                        suspRollVel += -(nx * nRightX + nz * nRightZ) * intensity * 16f
                        if (-rvn > 2.4f && collisionSoundCooldown <= 0f) {
                            collisionEventSeq++
                            lastCollisionIntensity = intensity
                            collisionSoundCooldown = 0.22f
                        }
                    }
                }
            }
        }

        // --- 8. GROUND ELEVATION & STIFF LOW-SUPERCAR SPRING-DAMPER SUSPENSION ---
        groundY = proj.groundY
        val fwdRoadAlign = nFwdX * proj.sample.forward.x + nFwdZ * proj.sample.forward.z
        val rightRoadAlign = nRightX * proj.sample.forward.x + nRightZ * proj.sample.forward.z
        val fwdBankAlignRoad = nFwdX * proj.sample.right.x + nFwdZ * proj.sample.right.z
        val rightBankAlignRoad = nRightX * proj.sample.right.x + nRightZ * proj.sample.right.z
        val baseSlopeDeg = -asin(proj.sample.forward.y.coerceIn(-0.35f, 0.35f)) * RAD_TO_DEG
        val baseBankDeg = -proj.sample.bankingRad * RAD_TO_DEG
        roadPitchDeg = baseSlopeDeg * fwdRoadAlign + baseBankDeg * fwdBankAlignRoad
        roadBankDeg = baseBankDeg * rightBankAlignRoad + baseSlopeDeg * rightRoadAlign

        val kerbTargetY = if (onKerb && speedAbs > 8f) {
            kerbPhase += dt * speedAbs * 2.2f
            sin(kerbPhase) * 0.015f
        } else if (isOffTrack && speedAbs > 6f) {
            kerbPhase += dt * speedAbs * 1.5f
            sin(kerbPhase) * 0.014f + cos(kerbPhase * 2.4f) * 0.007f
        } else {
            0f
        }

        val heaveK = 210f
        val heaveC = 24f
        suspVelY += (-heaveK * (suspY - kerbTargetY) - heaveC * suspVelY) * dt
        suspY = (suspY + suspVelY * dt).coerceIn(-0.06f, 0.06f)

        // Low, stiff supercar anti-roll bars & dampers (tight ~1.3° corner roll, zero SUV lean/overshoot!)
        // Verified signs: accelerating (+aFwd) -> negative pitch (nose UP!); turning RIGHT (+aLat) -> negative roll (roof leans LEFT!)
        val targetPitchOffset = (-lastFwdAccel * 0.085f).coerceIn(-1.25f, 1.40f)
        val targetRollOffset = (-lastLatAccel * 0.072f).coerceIn(-1.35f, 1.35f)
        val pitchK = 220f
        val pitchC = 28.0f
        val rollK = 260f
        val rollC = 30.5f
        suspPitchVel += (-pitchK * (suspPitchDeg - targetPitchOffset) - pitchC * suspPitchVel) * dt
        suspPitchDeg = (suspPitchDeg + suspPitchVel * dt).coerceIn(-1.90f, 1.90f)
        suspRollVel += (-rollK * (suspRollDeg - targetRollOffset) - rollC * suspRollVel) * dt
        suspRollDeg = (suspRollDeg + suspRollVel * dt).coerceIn(-1.85f, 1.85f)

        position = Vec3(position.x, groundY + 0.03f + suspY, position.z)
        pitchDeg = roadPitchDeg + suspPitchDeg
        rollDeg = roadBankDeg + suspRollDeg

        // Telemetry scalars
        forwardSpeedMs = velX * nFwdX + velZ * nFwdZ
        lateralSpeedMs = velX * nRightX + velZ * nRightZ
        speedMs = sqrt(velX * velX + velZ * velZ)
        slipAngleDeg = if (speedMs > 8f) {
            atan2(lateralSpeedMs, abs(forwardSpeedMs).coerceAtLeast(1f)) * RAD_TO_DEG
        } else {
            0f
        }

        // True direction-matched front wheel steering angle (negative = turns RIGHT on screen!)
        // - Low speed / reverse: matches direct steering wheel lock
        // - Grip cornering: tracks actual Ackermann turn curvature + subtle readable slip lead
        // - Drift: counter-steers toward the real velocity vector so tires match travel direction
        val directWheelDeg = -steerSmoothed * 26f
        val targetSteerVisualDeg = when {
            speedMs < 5.0f || forwardSpeedMs < -0.5f -> directWheelDeg
            else -> {
                val speedBlend = ((speedMs - 5.0f) / 14.0f).coerceIn(0f, 1f)
                val kinematicTurnDeg = atan2(omegaRad * wheelBase, abs(forwardSpeedMs).coerceAtLeast(4.5f)) * RAD_TO_DEG
                // Subtle slip lead keeps fast curves readable while staying faithful to the real curve radius
                val gripWheelDeg = -(kinematicTurnDeg * 1.45f + steerSmoothed * 2.4f).coerceIn(-24f, 24f)
                val lowBlendGrip = directWheelDeg * (1f - speedBlend) + gripWheelDeg * speedBlend
                // Align wheels toward actual velocity direction during drift (real-world counter-steer look)
                val driftTrackDeg = (-slipAngleDeg * 0.88f).coerceIn(-28f, 28f)
                lowBlendGrip * (1f - driftFactor) + driftTrackDeg * driftFactor
            }
        }
        steerVisualDeg += (targetSteerVisualDeg - steerVisualDeg) * (1f - exp(-dt * 22.0).toFloat())

        // Drift score & nitro recharge
        isDrifting = abs(slipAngleDeg) > 7.5f && speedMs > 14f && !isOffTrack
        if (isDrifting && !isFinished) {
            activeDriftPoints += abs(slipAngleDeg) * (speedMs / 34f).coerceIn(0.45f, 1.85f) * 15f * dt
            nitro = (nitro + dt * 0.16f).coerceAtMost(1f)
        } else if (activeDriftPoints > 0f) {
            if (activeDriftPoints >= 45f) totalDriftScore += activeDriftPoints.toInt()
            activeDriftPoints = 0f
        }

        // Spin wheels accurately matching forward speed
        val circumference = (2.0 * PI * wheelRadius).toFloat()
        wheelSpinDeg = (wheelSpinDeg + (forwardSpeedMs / circumference) * 360f * dt) % 360f

        // Lap validation
        val currProg = proj.progress
        if (currProg in 0.40f..0.65f) passedHalfway = true
        if (passedHalfway && lastProgress > 0.85f && currProg < 0.15f && !isFinished) {
            passedHalfway = false
            val lapMs = currentLapTimeMs
            if (bestLapTimeMs == null || lapMs < bestLapTimeMs!!) bestLapTimeMs = lapMs
            if (lap >= totalLaps) {
                isFinished = true
            } else {
                lap += 1
                currentLapTimeMs = 0L
                nitro = (nitro + 0.30f).coerceAtMost(1f)
            }
        }
        lastProgress = currProg
        playerTotalProgress = (lap - 1) + currProg + (if (passedHalfway && currProg < 0.15f) 1f else 0f)

        updateRivals(dt)
    }

    private fun updateRivals(dt: Float) {
        val avgSpeed = 62f
        val suspDamp = (1f - exp(-dt * 10.0)).toFloat()
        val avgSampleDist = (track.totalLength / track.samples.size.coerceAtLeast(1)).coerceAtLeast(1f)
        for (rival in rivals) {
            val s = track.sampleAtProgress(rival.progress)
            val cornerSlowdown = (1f - abs(s.curvature) * 2.2f).coerceIn(0.50f, 1.0f)
            val slopeBias = -s.forward.y * 8f
            val targetSpeed = (avgSpeed * rival.baseSpeedFactor * cornerSlowdown + slopeBias).coerceIn(22f, 74f)
            rival.speedMs += (targetSpeed - rival.speedMs) * (dt * 1.8f)

            val deltaProg = (rival.speedMs * dt) / track.totalLength
            var nextProg = rival.progress + deltaProg
            if (nextProg >= 1f) {
                nextProg -= 1f
                rival.lap += 1
            }
            rival.progress = nextProg

            val ns = track.sampleAtProgress(nextProg)
            rival.lateralOffset += (rival.targetLane - rival.lateralOffset) * (dt * 1.2f)
            val gY = ns.position.y + rival.lateralOffset * sin(ns.bankingRad)
            rival.groundY = gY
            rival.position = Vec3(
                ns.position.x + ns.right.x * rival.lateralOffset,
                gY + 0.03f,
                ns.position.z + ns.right.z * rival.lateralOffset
            )
            rival.yawDeg = atan2(ns.forward.x, ns.forward.z) * RAD_TO_DEG
            rival.roadPitchDeg = -asin(ns.forward.y.coerceIn(-0.35f, 0.35f)) * RAD_TO_DEG
            rival.roadBankDeg = -ns.bankingRad * RAD_TO_DEG
            rival.pitchDeg += (rival.roadPitchDeg - rival.pitchDeg) * suspDamp
            rival.rollDeg += (rival.roadBankDeg - rival.rollDeg) * suspDamp
            // Match rival front wheel angle to real track curvature (negative curvature = right turn = negative OpenGL steer angle)
            val curvaturePerMeter = ns.curvature / avgSampleDist
            val targetRivalSteer = (kotlin.math.atan(curvaturePerMeter * rival.carId.wheelBase * 2.2f) * RAD_TO_DEG).coerceIn(-20f, 20f)
            rival.steerVisualDeg += (targetRivalSteer - rival.steerVisualDeg) * suspDamp
            val circ = (2.0 * PI * rival.carId.wheelRadius).toFloat()
            rival.wheelSpinDeg = (rival.wheelSpinDeg + (rival.speedMs / circ) * 360f * dt) % 360f
        }
    }

    private fun wrapAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    fun getCurrentPositionRank(): Int {
        var rank = 1
        for (r in rivals) {
            val rTotal = (r.lap - 1) + r.progress
            if (rTotal > playerTotalProgress) rank++
        }
        return rank
    }

    fun buildHudSnapshot(cameraMode: RaceCameraMode): RaceHudSnapshot {
        val dots = ArrayList<MinimapCarDot>(rivals.size + 1)
        for (r in rivals) {
            val (mx, my) = track.getMinimapCoord(r.position)
            dots.add(MinimapCarDot(mx, my, isPlayer = false))
        }
        val (px, py) = track.getMinimapCoord(position)
        dots.add(MinimapCarDot(px, py, isPlayer = true))

        val gearLabel = if (forwardSpeedMs < -0.5f) "R" else (currentGearIndex + 1).toString()

        return RaceHudSnapshot(
            speedKmh = (speedMs * 3.6f).toInt(),
            rpmNormalized = (currentRpm / maxRpm).coerceIn(0.12f, 1.0f),
            gear = gearLabel,
            nitroNormalized = nitro,
            nitroActive = nitroActive,
            isDrifting = isDrifting,
            activeDriftPoints = activeDriftPoints.toInt(),
            totalDriftScore = totalDriftScore,
            lap = lap.coerceAtMost(totalLaps),
            totalLaps = totalLaps,
            position = getCurrentPositionRank(),
            totalRacers = rivals.size + 1,
            currentLapTimeMs = currentLapTimeMs,
            bestLapTimeMs = bestLapTimeMs,
            sectorName = currentSectorName,
            countdownLights = countdownLights,
            isRaceStarted = isRaceStarted,
            isFinished = isFinished,
            isOffTrack = isOffTrack,
            isRespawnGhost = isRespawnGhost,
            inputSource = currentInputSource,
            cameraMode = cameraMode,
            minimapOutline = track.normalizedMinimapPoints,
            minimapCars = dots,
            autoThrottle = currentAutoThrottle,
            steerVisual = steerSmoothed
        )
    }

    private companion object {
        const val DEG_TO_RAD = (PI / 180.0).toFloat()
        const val RAD_TO_DEG = (180.0 / PI).toFloat()
    }
}
