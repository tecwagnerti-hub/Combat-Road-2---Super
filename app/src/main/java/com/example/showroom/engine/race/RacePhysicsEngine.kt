package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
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
    val inputSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO,
    val cameraMode: RaceCameraMode = RaceCameraMode.CHASE_DYNAMIC,
    val minimapOutline: List<Pair<Float, Float>> = emptyList(),
    val minimapCars: List<MinimapCarDot> = emptyList(),
    val autoThrottle: Boolean = true,
    val steerVisual: Float = 0f
)

/**
 * Real-time Dynamic Bicycle-Model Vehicle Physics Engine (120Hz fixed timestep).
 *
 * Key upgrades over kinematic steering:
 *  - True front & rear axle Pacejka lateral tire forces derived from real wheel slip angles
 *  - Dynamic longitudinal weight transfer (braking loads front, acceleration loads rear)
 *  - True yaw moment of inertia (Iz) driven purely by front/rear tire torque (NO fake yaw override!)
 *  - Real 4-corner oriented bounding-box guardrail collisions with lever-arm rotational impulse
 *    and ZERO fake track-flow auto-alignment (hitting a wall head-on stops/pivots on real physics!)
 *  - Real car-to-car bump impulse collisions against AI rivals
 *  - Spring-damper suspension bounce, curb rumble, weight dive/squat/roll, and full slope/banking gravity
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
    var lap: Int = 1
        private set
    var isFinished: Boolean = false
        private set

    // Exposed world velocity & impact shake for decoupled velocity-aware camera
    var velX: Float = 0f
        private set
    var velZ: Float = 0f
        private set
    var collisionCameraShake: Float = 0f
        private set

    // Smooth interpolated render pose (eliminates frame stutter / jitter)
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

    // Audio event triggers consumed by RaceAudioEngine
    var shiftEventSeq: Int = 0
        private set
    var collisionEventSeq: Int = 0
        private set
    var lastCollisionIntensity: Float = 0f
        private set
    private var collisionSoundCooldown: Float = 0f

    // Real-time wall-scrape spark emission state & cumulative corner scratch wear (0..1)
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

    private var prevPosition: Vec3 = Vec3.ZERO
    private var prevGroundY: Float = 0f
    private var prevYawDeg: Float = 0f
    private var prevPitchDeg: Float = 0f
    private var prevRollDeg: Float = 0f
    private var prevRoadPitchDeg: Float = 0f
    private var prevRoadBankDeg: Float = 0f

    // Angular yaw rate (rad/s: positive = turning LEFT toward -right)
    private var yawRateRad: Float = 0f
    private var prevLongAccel: Float = 0f
    private var prevLatAccel: Float = 0f

    // Spring-damper suspension state (physical weight, heave, dive, squat, roll, kerb rumble!)
    private var suspOffsetY: Float = 0f
    private var suspVelY: Float = 0f
    private var suspPitchOffset: Float = 0f
    private var suspPitchVel: Float = 0f
    private var suspRollOffset: Float = 0f
    private var suspRollVel: Float = 0f
    private var kerbPhase: Float = 0f

    // Physical vehicle parameters derived from the selected car & spoiler
    private val massKg: Float = playerCarId.weightKg.toFloat()
    private val wheelBase: Float = playerCarId.wheelBase
    private val lf: Float = wheelBase * 0.45f     // Responsive front-biased balance for crisp turn-in
    private val lr: Float = wheelBase - lf
    private val cgHeight: Float = 0.46f
    private val halfBodyW: Float = playerCarId.trackHalfWidth + 0.08f
    private val halfBodyL: Float = 2.26f
    private val yawInertia: Float = massKg * (4.4f * 4.4f + 2.0f * 2.0f) / 12f * 0.72f
    private val invMass: Float = 1f / massKg
    private val invInertia: Float = 1f / yawInertia

    private val gravity = 9.81f
    private val airDensity = 1.225f
    private val frontalArea = 2.08f
    private val dragCoeff: Float = when (spoilerStyle) {
        SpoilerStyle.GT_WING -> 0.365f
        SpoilerStyle.DUCKTAIL -> 0.335f
        SpoilerStyle.CLEAN_LIP -> 0.305f
    }
    private val downforceCoeff: Float = when (spoilerStyle) {
        SpoilerStyle.GT_WING -> 0.88f
        SpoilerStyle.DUCKTAIL -> 0.56f
        SpoilerStyle.CLEAN_LIP -> 0.32f
    }
    private val peakEngineForceN: Float = playerCarId.horsepower * 11.4f
    private val maxBrakeForceN: Float = massKg * 13.0f
    private val tireMuAsphalt: Float = 1.95f + playerCarId.gripScore * 0.34f
    private val tireMuGravel: Float = 0.78f
    private val maxSteerAngleRad: Float = 0.60f // ~34.4 degrees crisp supercar steering lock
    private val gearRatios = floatArrayOf(3.18f, 2.18f, 1.60f, 1.24f, 0.98f, 0.81f)
    private val finalDrive = 3.55f
    private val wheelRadius = playerCarId.wheelRadius
    private val maxRpm = 8400f
    private val idleRpm = 1400f

    // Fixed-timestep physics accumulator (120Hz for rock-solid tire & collision stability!)
    private var physicsAccum = 0f
    private val fixedDt = 1f / 120f

    // Internal racing & timing state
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
    private var currentSteerSmooth: Float = 0f
    private var currentGearIndex: Int = 0
    private var shiftCutTimer: Float = 0f
    private var currentRpm: Float = idleRpm
    private var nitroCooldown: Float = 0f

    // 3 competitive AI rivals racing smoothly on the interpolated Interlagos spline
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
        yawRateRad = 0f
        prevLongAccel = 0f
        prevLatAccel = 0f
        speedMs = 0f
        forwardSpeedMs = 0f
        lateralSpeedMs = 0f
        suspOffsetY = 0f
        suspVelY = 0f
        suspPitchOffset = 0f
        suspPitchVel = 0f
        suspRollOffset = 0f
        suspRollVel = 0f
        kerbPhase = 0f
        collisionCameraShake = 0f
        steerVisualDeg = 0f
        wheelSpinDeg = 0f
        nitro = 0.72f
        nitroActive = false
        nitroCooldown = 0f
        isDrifting = false
        isBraking = false
        isOffTrack = false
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
        currentSteerSmooth = 0f
        currentGearIndex = 0
        shiftCutTimer = 0f
        currentRpm = idleRpm
        physicsAccum = 0f

        val proj = track.project(position)
        hintSampleIndex = proj.sampleIndex
        groundY = proj.groundY
        roadPitchDeg = -asin(proj.sample.forward.y.coerceIn(-0.4f, 0.4f)) * (180f / PI.toFloat())
        roadBankDeg = -proj.sample.bankingRad * (180f / PI.toFloat())
        pitchDeg = roadPitchDeg
        rollDeg = roadBankDeg
        lastProgress = proj.progress
        playerTotalProgress = proj.progress
        currentSectorName = proj.sample.sectorName
        collisionSoundCooldown = 0f
        scrapeIntensity = 0f
        scratchFL = 0f
        scratchFR = 0f
        scratchRL = 0f
        scratchRR = 0f

        prevPosition = position
        prevGroundY = groundY
        prevYawDeg = headingYawDeg
        prevPitchDeg = pitchDeg
        prevRollDeg = rollDeg
        prevRoadPitchDeg = roadPitchDeg
        prevRoadBankDeg = roadBankDeg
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
            rival.roadPitchDeg = -asin(rProj.sample.forward.y.coerceIn(-0.4f, 0.4f)) * (180f / PI.toFloat())
            rival.roadBankDeg = -rProj.sample.bankingRad * (180f / PI.toFloat())
            rival.pitchDeg = rival.roadPitchDeg
            rival.rollDeg = rival.roadBankDeg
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
    }

    private fun syncRenderPose(alpha: Float) {
        renderPosition = Vec3.lerp(prevPosition, position, alpha)
        renderGroundY = prevGroundY + (groundY - prevGroundY) * alpha
        renderYawDeg = prevYawDeg + wrapAngleDeg(headingYawDeg - prevYawDeg) * alpha
        renderPitchDeg = prevPitchDeg + (pitchDeg - prevPitchDeg) * alpha
        renderRollDeg = prevRollDeg + (rollDeg - prevRollDeg) * alpha
        renderRoadPitchDeg = prevRoadPitchDeg + (roadPitchDeg - prevRoadPitchDeg) * alpha
        renderRoadBankDeg = prevRoadBankDeg + (roadBankDeg - prevRoadBankDeg) * alpha
    }

    private fun stepFixed(dt: Float, input: RaceInput) {
        if (nitroCooldown > 0f) nitroCooldown = (nitroCooldown - dt).coerceAtLeast(0f)
        if (collisionSoundCooldown > 0f) collisionSoundCooldown = (collisionSoundCooldown - dt).coerceAtLeast(0f)
        if (collisionCameraShake > 0f) collisionCameraShake = (collisionCameraShake * exp(-dt * 9.5).toFloat()).coerceAtLeast(0f)
        // Smooth decay of scrape spark intensity between contact ticks
        scrapeIntensity = (scrapeIntensity * exp(-dt * 14.0).toFloat()).coerceAtLeast(0f)

        // 5-light starting gantry countdown
        if (!isRaceStarted) {
            countdownTimer += dt
            countdownLights = (5 - (countdownTimer / 0.56f).toInt()).coerceIn(0, 5)
            currentRpm = idleRpm + 2600f * (0.5f + 0.5f * sin(countdownTimer * 14f))
            if (countdownLights == 0) isRaceStarted = true
            return
        }

        if (!isFinished) currentLapTimeMs += (dt * 1000f).toLong()

        val effectiveBrake = input.brake.coerceIn(0f, 1f)
        val effectiveThrottle = when {
            isFinished -> 0.12f
            input.throttle > 0.05f -> input.throttle.coerceIn(0f, 1f)
            input.autoThrottle && effectiveBrake < 0.08f -> 1.0f
            else -> 0f
        }
        isBraking = effectiveBrake > 0.12f

        // Speed-sensitive steering lock (generous authority across low, mid & high speeds!)
        val speedForLock = sqrt(velX * velX + velZ * velZ)
        val highSpeedLockScale = (1f / (1f + (speedForLock / 72f) * 0.45f)).coerceIn(0.56f, 1.0f)
        val steerResponse = if (abs(input.steer) > abs(currentSteerSmooth)) 13.0f else 16.0f
        currentSteerSmooth += (input.steer.coerceIn(-1f, 1f) - currentSteerSmooth) * (1f - exp(-dt * steerResponse).toFloat())
        // Positive deltaSteer = turn LEFT (+omega), matching right = -cos(yaw), sin(yaw)
        val deltaSteerRad = -currentSteerSmooth * maxSteerAngleRad * highSpeedLockScale
        steerVisualDeg = Math.toDegrees(deltaSteerRad.toDouble()).toFloat()

        // Nitro consumption & passive charge
        if (nitroActive) {
            nitro -= dt * 0.25f
            if (nitro <= 0.01f) {
                nitro = 0f
                nitroActive = false
                nitroCooldown = 0.55f
            }
        } else if (!isFinished) {
            val speedRatio = (abs(forwardSpeedMs) / 78f).coerceIn(0f, 1f)
            nitro = (nitro + dt * speedRatio * 0.025f).coerceAtMost(1f)
        }

        // Car-local basis vectors: fwd=(sin(yaw), cos(yaw)), right=(-cos(yaw), sin(yaw))
        val yawRad = headingYawDeg * (PI.toFloat() / 180f)
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = -cos(yawRad)
        val rightZ = sin(yawRad)

        // Decompose true world velocity into chassis-local longitudinal & lateral velocity
        val vLong = velX * fwdX + velZ * fwdZ
        val vLat = velX * rightX + velZ * rightZ
        val totalSpeedSq = vLong * vLong + vLat * vLat
        val totalSpeed = sqrt(totalSpeedSq)

        // Track projection BEFORE forces so we know slope, banking, and surface grip
        val prevProj = track.project(position, hintSampleIndex)
        hintSampleIndex = prevProj.sampleIndex
        val slopeSin = prevProj.sample.forward.y.coerceIn(-0.22f, 0.22f)
        val halfW = prevProj.sample.halfWidth
        val onKerb = abs(prevProj.lateralOffset) in (halfW - 0.1f)..(halfW + 1.5f)
        isOffTrack = abs(prevProj.lateralOffset) > halfW + 1.0f

        // --- 1. DYNAMIC NORMAL LOAD & LONGITUDINAL WEIGHT TRANSFER ---
        val downforceN = 0.5f * airDensity * downforceCoeff * frontalArea * totalSpeedSq
        val staticFzTotal = massKg * gravity + downforceN
        // Dynamic weight transfer between front & rear axles from previous step acceleration
        val deltaFzLong = (massKg * prevLongAccel * cgHeight / wheelBase).coerceIn(-staticFzTotal * 0.28f, staticFzTotal * 0.28f)
        val fzFront = (staticFzTotal * (lr / wheelBase) - deltaFzLong).coerceAtLeast(staticFzTotal * 0.18f)
        val fzRear = (staticFzTotal * (lf / wheelBase) + deltaFzLong).coerceAtLeast(staticFzTotal * 0.18f)

        // --- 2. ENGINE TORQUE CURVE, GEARBOX & BRAKING ---
        val wheelOmega = abs(vLong) / wheelRadius
        val rawEngineRpm = (wheelOmega * gearRatios[currentGearIndex] * finalDrive * 60f / (2f * PI.toFloat()))
            .coerceIn(idleRpm, maxRpm + 250f)

        if (shiftCutTimer > 0f) {
            shiftCutTimer = (shiftCutTimer - dt).coerceAtLeast(0f)
        } else if (rawEngineRpm >= 7900f && currentGearIndex < gearRatios.lastIndex && vLong > 6f) {
            currentGearIndex++
            shiftCutTimer = 0.09f
            shiftEventSeq++
        } else if (rawEngineRpm < 3650f && currentGearIndex > 0) {
            currentGearIndex--
        }
        currentRpm += (rawEngineRpm.coerceAtMost(maxRpm) - currentRpm) * (dt * 16f).coerceAtMost(1f)

        val rpmNorm = (currentRpm / maxRpm).coerceIn(0.15f, 1.0f)
        val torqueCurve = (0.68f + 0.55f * sin(rpmNorm * PI.toFloat() * 0.88f)).coerceIn(0.55f, 1.15f)
        val gearThrustScale = (gearRatios[currentGearIndex] / gearRatios[2]).coerceIn(0.55f, 1.75f)
        val shiftFactor = if (shiftCutTimer > 0f) 0.18f else 1.0f
        val nitroForce = if (nitroActive) massKg * 6.8f else 0f

        var fxLong = 0f
        var brakeRatio = 0f
        if (effectiveThrottle > 0.01f && vLong >= -1f) {
            val engineThrust = peakEngineForceN * torqueCurve * gearThrustScale * effectiveThrottle * shiftFactor
            val limiter = if (currentGearIndex == gearRatios.lastIndex && currentRpm >= maxRpm - 80f) 0.2f else 1f
            fxLong += engineThrust * limiter + nitroForce
        } else if (effectiveThrottle > 0.01f && vLong < -1f) {
            fxLong += maxBrakeForceN * effectiveThrottle
            brakeRatio = effectiveThrottle
        }

        if (effectiveBrake > 0.01f) {
            if (vLong > 0.8f) {
                fxLong -= maxBrakeForceN * effectiveBrake
                brakeRatio = effectiveBrake
            } else if (vLong > -16f) {
                // Reverse gear lets players back cleanly out of walls or hairpins!
                fxLong -= massKg * 5.8f * effectiveBrake
            }
        }

        // Real aerodynamic drag (v^2) + rolling resistance (heavier on grass/gravel!)
        val surfaceDrag = if (isOffTrack) dragCoeff * 1.45f else dragCoeff
        val aeroDragN = 0.5f * airDensity * surfaceDrag * frontalArea * vLong * abs(vLong)
        val crr = if (isOffTrack) 0.145f else 0.018f
        val rollingResistN = crr * staticFzTotal * vLong.coerceIn(-1f, 1f)

        // Real 3D gravity projected along chassis forward AND chassis right (from slope & banking!)
        val forwardAlign = fwdX * prevProj.sample.forward.x + fwdZ * prevProj.sample.forward.z
        val rightAlignSlope = rightX * prevProj.sample.forward.x + rightZ * prevProj.sample.forward.z
        val bankSin = sin(prevProj.sample.bankingRad)
        val rightAlignBank = rightX * prevProj.sample.right.x + rightZ * prevProj.sample.right.z
        val fwdAlignBank = fwdX * prevProj.sample.right.x + fwdZ * prevProj.sample.right.z

        val gravLongN = -massKg * gravity * (slopeSin * forwardAlign + bankSin * fwdAlignBank)
        val gravLatN = -massKg * gravity * (slopeSin * rightAlignSlope + bankSin * rightAlignBank)

        fxLong += -aeroDragN - rollingResistN + gravLongN

        // --- 3. TRUE FRONT & REAR AXLE TIRE PHYSICS (Pacejka-inspired Dynamic Bicycle Model!) ---
        val muBase = if (isOffTrack) tireMuGravel else tireMuAsphalt
        val cosD = cos(deltaSteerRad)
        val sinD = sin(deltaSteerRad)

        // Front & rear lateral velocities in car frame (+right)
        // Positive yawRateRad = turning LEFT (-right), so front moves -omega*lf, rear moves +omega*lr
        val vLatFront = vLat - yawRateRad * lf
        val vLatRear = vLat + yawRateRad * lr

        // Regularized denominator prevents low-speed atan2 explosion while preserving real slip feel
        val denom = abs(vLong).coerceAtLeast(3.2f)
        val vLatFrontTire = vLatFront * cosD + vLong * sinD
        val alphaFront = atan2(vLatFrontTire, denom)
        val alphaRear = atan2(vLatRear, denom)

        // Braking loosens rear axle slightly for organic handbrake/trail-braking drift initiation!
        val rearGripFactor = if (brakeRatio > 0.15f && abs(currentSteerSmooth) > 0.25f) 0.72f else 1.0f
        val peakFrontFy = fzFront * muBase * 1.18f
        val peakRearFy = fzRear * muBase * rearGripFactor

        // Magic Formula curve: F = -Fz * mu * sin(C * atan(B * alpha))
        val stiffnessB = if (isOffTrack) 5.8f else 10.5f
        val shapeC = 1.38f
        var fyFrontTire = -peakFrontFy * sin(shapeC * atan(stiffnessB * alphaFront))
        var fyRear = -peakRearFy * sin(shapeC * atan(stiffnessB * alphaRear))

        // Low-speed static tire grip fade (stops phantom jitter when nearly parked)
        val lowSpeedGripFade = (totalSpeed / 1.5f).coerceIn(0f, 1f)
        fyFrontTire *= lowSpeedGripFade
        fyRear *= lowSpeedGripFade

        // Resolve front tire force back into chassis (longitudinal, lateral) frame
        val fyFrontChassis = fyFrontTire * cosD
        val fxFrontDragFromSteer = -fyFrontTire * sinD

        val netFx = fxLong + fxFrontDragFromSteer
        val netFy = fyFrontChassis + fyRear + gravLatN
        val netTorqueZ = -lf * fyFrontChassis + lr * fyRear

        // Integrate true linear acceleration in world space & angular acceleration into yawRateRad
        val aLong = netFx * invMass
        val aLat = netFy * invMass
        prevLongAccel = aLong
        prevLatAccel = aLat

        val worldAx = fwdX * aLong + rightX * aLat
        val worldAz = fwdZ * aLong + rightZ * aLat

        velX += worldAx * dt
        velZ += worldAz * dt

        // Slight rotational tire scrub damping (keeps steering crisp without killing organic slip!)
        val yawAccel = netTorqueZ * invInertia
        yawRateRad += yawAccel * dt
        yawRateRad *= exp(-dt * (if (isOffTrack) 2.2 else 1.35)).toFloat()

        // Smooth low-speed parking/reversing assist ONLY below 3.5 m/s so tight maneuvers work naturally
        if (abs(vLong) in 0.25f..3.5f && abs(deltaSteerRad) > 0.04f) {
            val kinematicYaw = (vLong / wheelBase) * kotlin.math.tan(deltaSteerRad.toDouble()).toFloat()
            val blend = ((3.5f - abs(vLong)) / 3.25f).coerceIn(0f, 0.85f)
            yawRateRad += (kinematicYaw - yawRateRad) * blend * (dt * 10f).coerceAtMost(1f)
        }

        // Gentle stationary drag so parked cars come cleanly to rest on flat ground
        if (effectiveThrottle < 0.01f && effectiveBrake < 0.01f && totalSpeed < 0.45f) {
            velX *= exp(-dt * 6.0).toFloat()
            velZ *= exp(-dt * 6.0).toFloat()
            yawRateRad *= exp(-dt * 10.0).toFloat()
        }

        headingYawDeg += yawRateRad * (180f / PI.toFloat()) * dt

        // Integrate world position directly from TRUE world velocity vector!
        position = Vec3(position.x + velX * dt, position.y, position.z + velZ * dt)

        // --- 4. REAL 4-CORNER RIGID-BODY GUARDRAIL COLLISIONS (ZERO fake track-flow snap!) ---
        var proj = track.project(position, hintSampleIndex)
        hintSampleIndex = proj.sampleIndex
        currentSectorName = proj.sample.sectorName

        val wallFaceDist = proj.sample.halfWidth + 4.92f // matches visual Armco guardrail at hw + 5.0f!
        val cYawRad = headingYawDeg * (PI.toFloat() / 180f)
        val cFwdX = sin(cYawRad); val cFwdZ = cos(cYawRad)
        val cRightX = -cos(cYawRad); val cRightZ = sin(cYawRad)
        val sampleR = proj.sample.right

        val corners = listOf(
            halfBodyW to halfBodyL,    // Front Right
            -halfBodyW to halfBodyL,   // Front Left
            halfBodyW to -halfBodyL,   // Rear Right
            -halfBodyW to -halfBodyL   // Rear Left
        )

        var maxPenetration = 0f
        var hitCornerSide = 0f
        var hitCornerLocalX = 0f
        var hitCornerLocalZ = 0f
        var hitLeverX = 0f
        var hitLeverZ = 0f

        for ((lx, lz) in corners) {
            val rx = cRightX * lx + cFwdX * lz
            val rz = cRightZ * lx + cFwdZ * lz
            val cornerLat = proj.lateralOffset + (rx * sampleR.x + rz * sampleR.z)
            if (abs(cornerLat) > wallFaceDist) {
                val side = if (cornerLat > 0f) 1f else -1f
                val pen = abs(cornerLat) - wallFaceDist
                if (pen > maxPenetration) {
                    maxPenetration = pen
                    hitCornerSide = side
                    hitCornerLocalX = lx
                    hitCornerLocalZ = lz
                    hitLeverX = rx
                    hitLeverZ = rz
                }
            }
        }

        if (maxPenetration > 0f) {
            // Wall normal points INWARD toward track center (-sampleR * hitCornerSide)
            val nx = -sampleR.x * hitCornerSide
            val nz = -sampleR.z * hitCornerSide
            val tx = -nz
            val tz = nx

            // Push car out along exact wall normal ONLY by the actual corner penetration
            position = Vec3(position.x + nx * (maxPenetration + 0.015f), position.y, position.z + nz * (maxPenetration + 0.015f))

            // World-space contact point on the guardrail for spark emission
            val contactX = position.x + hitLeverX
            val contactZ = position.z + hitLeverZ
            val contactY = proj.groundY + 0.42f

            // Velocity at the EXACT impact corner (includes rotational velocity omega x r!)
            val leverRight = hitLeverX * cRightX + hitLeverZ * cRightZ
            val leverFwd = hitLeverX * cFwdX + hitLeverZ * cFwdZ
            val cornerVx = velX + (-yawRateRad * leverFwd * cRightX + yawRateRad * leverRight * cFwdX)
            val cornerVz = velZ + (-yawRateRad * leverFwd * cRightZ + yawRateRad * leverRight * cFwdZ)

            val vn = cornerVx * nx + cornerVz * nz // negative = moving INTO the guardrail
            val vt = cornerVx * tx + cornerVz * tz
            val tangentialSpeed = abs(vt)

            // Impact angle cosine: < 0.60 = glancing corner scrape, >= 0.60 = steep head-on crash
            val cosImpact = abs(cFwdX * nx + cFwdZ * nz)
            val isGlancingScrape = cosImpact < 0.60f

            // Record continuous spark contact & accumulate bare-metal scratch wear on the struck corner
            if (tangentialSpeed > 2.2f || -vn > 1.2f) {
                val scrapeStrength = ((tangentialSpeed / 28f) + (-vn.coerceAtMost(0f) / 14f)).coerceIn(0.22f, 1.0f)
                scrapeIntensity = maxOf(scrapeIntensity, scrapeStrength)
                scrapeWorldPos = Vec3(contactX, contactY, contactZ)
                scrapeNormalX = nx
                scrapeNormalZ = nz
                // Spray sparks opposite to corner travel direction along the rail
                val moveDir = if (vt >= 0f) -1f else 1f
                scrapeTangentX = tx * moveDir
                scrapeTangentZ = tz * moveDir

                val wearAdd = dt * (0.45f + scrapeStrength * 1.4f)
                when {
                    hitCornerLocalZ > 0f && hitCornerLocalX < 0f -> scratchFL = (scratchFL + wearAdd).coerceAtMost(1f)
                    hitCornerLocalZ > 0f && hitCornerLocalX > 0f -> scratchFR = (scratchFR + wearAdd).coerceAtMost(1f)
                    hitCornerLocalZ < 0f && hitCornerLocalX < 0f -> scratchRL = (scratchRL + wearAdd).coerceAtMost(1f)
                    else -> scratchRR = (scratchRR + wearAdd).coerceAtMost(1f)
                }
            }

            if (vn < 0f) {
                val rCrossN = hitLeverZ * nx - hitLeverX * nz
                val restitution = if (isGlancingScrape) 0.04f else if (-vn > 5f) 0.20f else 0.08f
                val denomImpulse = invMass + (rCrossN * rCrossN) * invInertia
                val jNormal = -(1f + restitution) * vn / denomImpulse

                // Push velocity off the barrier wall
                velX += jNormal * nx * invMass
                velZ += jNormal * nz * invMass

                val torqueSign = if (hitCornerSide > 0f) 1f else -1f
                if (isGlancingScrape) {
                    // Glancing corner scrape: smoothly damp spin & gently slide along barrier (NO violent spin-out!)
                    yawRateRad *= exp(-dt * 12.0).toFloat()
                    // Subtle aligning scrape drag along the rail
                    val scrapeDrag = 0.09f
                    val jFriction = (-vt / denomImpulse).coerceIn(-jNormal * scrapeDrag, jNormal * scrapeDrag)
                    velX += jFriction * tx * invMass
                    velZ += jFriction * tz * invMass
                } else {
                    // Steep head-on impact: realistic weight jolt & capped rotational rebound
                    val crossTorque = -(leverRight * (nx * cFwdX + nz * cFwdZ) - leverFwd * (nx * cRightX + nz * cRightZ))
                    yawRateRad += (crossTorque * jNormal * invInertia * 0.42f).coerceIn(-1.25f, 1.25f)

                    val muWall = 0.24f
                    val jFriction = (-vt / denomImpulse).coerceIn(-jNormal * muWall, jNormal * muWall)
                    velX += jFriction * tx * invMass
                    velZ += jFriction * tz * invMass
                }

                // Physical weight jolt: suspension heave + impact pitch/roll + camera shake + audio
                val impactSpeed = -vn
                if (impactSpeed > 1.8f || (isGlancingScrape && tangentialSpeed > 6f)) {
                    val intensity = if (isGlancingScrape) {
                        ((impactSpeed / 22f) + (tangentialSpeed / 55f)).coerceIn(0.14f, 0.55f)
                    } else {
                        (impactSpeed / 18f).coerceIn(0.20f, 1.0f)
                    }
                    collisionCameraShake = maxOf(collisionCameraShake, intensity)
                    suspVelY += intensity * 0.50f
                    suspPitchVel += (if (leverFwd > 0f) 1f else -1f) * intensity * (if (isGlancingScrape) 10f else 22f)
                    suspRollVel += torqueSign * intensity * (if (isGlancingScrape) 12f else 20f)
                    if (impactSpeed > 2.6f && collisionSoundCooldown <= 0f) {
                        collisionEventSeq++
                        lastCollisionIntensity = intensity
                        collisionSoundCooldown = 0.24f
                    }
                }
            }
            proj = track.project(position, hintSampleIndex)
            hintSampleIndex = proj.sampleIndex
        }

        // --- 5. CAR-TO-CAR RIGID-BODY IMPULSE COLLISIONS WITH AI RIVALS ---
        for (rival in rivals) {
            val dx = position.x - rival.position.x
            val dz = position.z - rival.position.z
            val distSq = dx * dx + dz * dz
            val minSep = 2.45f
            if (distSq in 0.001f..(minSep * minSep)) {
                val dist = sqrt(distSq)
                val nx = dx / dist
                val nz = dz / dist
                val pen = minSep - dist
                position = Vec3(position.x + nx * pen * 0.7f, position.y, position.z + nz * pen * 0.7f)

                val rYaw = rival.yawDeg * (PI.toFloat() / 180f)
                val rvx = sin(rYaw) * rival.speedMs
                val rvz = cos(rYaw) * rival.speedMs
                val rvn = (velX - rvx) * nx + (velZ - rvz) * nz
                if (rvn < 0f) {
                    val j = -(1.25f) * rvn * massKg * 0.55f
                    velX += j * nx * invMass
                    velZ += j * nz * invMass
                    val intensity = (-rvn / 16f).coerceIn(0.22f, 1.0f)
                    collisionCameraShake = maxOf(collisionCameraShake, intensity * 0.85f)
                    suspRollVel += (nx * cRightX + nz * cRightZ) * intensity * 18f
                    if (-rvn > 2.4f && collisionSoundCooldown <= 0f) {
                        collisionEventSeq++
                        lastCollisionIntensity = intensity
                        collisionSoundCooldown = 0.24f
                    }
                }
            }
        }

        // --- 6. EXACT GROUND ELEVATION + SPRING-DAMPER SUSPENSION DYNAMICS ---
        groundY = proj.groundY
        roadPitchDeg = -asin(proj.sample.forward.y.coerceIn(-0.35f, 0.35f)) * (180f / PI.toFloat()) * forwardAlign
        roadBankDeg = -proj.sample.bankingRad * (180f / PI.toFloat())

        // High-frequency physical kerb rumble & off-track gravel bumpiness!
        val kerbTargetY = if (onKerb && totalSpeed > 8f) {
            kerbPhase += dt * totalSpeed * 2.1f
            sin(kerbPhase) * 0.024f
        } else if (isOffTrack && totalSpeed > 6f) {
            kerbPhase += dt * totalSpeed * 1.4f
            sin(kerbPhase) * 0.018f + cos(kerbPhase * 2.3f) * 0.010f
        } else {
            0f
        }

        // Damped harmonic oscillator for vertical chassis bounce
        val heaveK = 140f
        val heaveC = 17f
        suspVelY += (-heaveK * (suspOffsetY - kerbTargetY) - heaveC * suspVelY) * dt
        suspOffsetY = (suspOffsetY + suspVelY * dt).coerceIn(-0.08f, 0.09f)

        // Damped spring-damper for acceleration squat, brake dive, and cornering body roll
        val targetSquat = (-aLong * 0.26f).coerceIn(-3.6f, 3.8f)
        val targetRoll = (-aLat * 0.34f).coerceIn(-5.2f, 5.2f)
        val prK = 95f
        val prC = 12.5f
        suspPitchVel += (-prK * (suspPitchOffset - targetSquat) - prC * suspPitchVel) * dt
        suspPitchOffset = (suspPitchOffset + suspPitchVel * dt).coerceIn(-6.5f, 6.5f)
        suspRollVel += (-prK * (suspRollOffset - targetRoll) - prC * suspRollVel) * dt
        suspRollOffset = (suspRollOffset + suspRollVel * dt).coerceIn(-7.5f, 7.5f)

        position = Vec3(position.x, groundY + 0.03f + suspOffsetY, position.z)
        pitchDeg = roadPitchDeg + suspPitchOffset
        rollDeg = roadBankDeg + suspRollOffset

        // Store speed scalars
        forwardSpeedMs = velX * cFwdX + velZ * cFwdZ
        lateralSpeedMs = velX * cRightX + velZ * cRightZ
        speedMs = sqrt(velX * velX + velZ * velZ)

        // Natural physics-derived drift detection from real tire slip angle
        val slipDeg = if (speedMs > 9f) abs(atan2(lateralSpeedMs, abs(forwardSpeedMs).coerceAtLeast(1f)) * (180f / PI.toFloat())) else 0f
        isDrifting = slipDeg > 7.5f && speedMs > 14f && !isOffTrack
        if (isDrifting && !isFinished) {
            val ptsGain = slipDeg * (speedMs / 35f).coerceIn(0.4f, 1.8f) * 14f * dt
            activeDriftPoints += ptsGain
            nitro = (nitro + dt * 0.14f).coerceAtMost(1f)
        } else if (activeDriftPoints > 0f) {
            if (activeDriftPoints >= 45f) totalDriftScore += activeDriftPoints.toInt()
            activeDriftPoints = 0f
        }

        // Spin wheels strictly according to longitudinal ground speed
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
            rival.yawDeg = atan2(ns.forward.x, ns.forward.z) * (180f / PI.toFloat())
            rival.roadPitchDeg = -asin(ns.forward.y.coerceIn(-0.35f, 0.35f)) * (180f / PI.toFloat())
            rival.roadBankDeg = -ns.bankingRad * (180f / PI.toFloat())
            rival.pitchDeg += (rival.roadPitchDeg - rival.pitchDeg) * suspDamp
            rival.rollDeg += (rival.roadBankDeg - rival.rollDeg) * suspDamp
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
            inputSource = currentInputSource,
            cameraMode = cameraMode,
            minimapOutline = track.normalizedMinimapPoints,
            minimapCars = dots,
            autoThrottle = currentAutoThrottle,
            steerVisual = currentSteerSmooth
        )
    }
}
