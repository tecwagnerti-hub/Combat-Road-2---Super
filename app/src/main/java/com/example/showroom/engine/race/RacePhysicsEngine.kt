package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.RaceMode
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
    val nitroHeld: Boolean = false,
    val nitroHoldControl: Boolean = false,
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
    var speedMs: Float = 0f,
    var health: Float = 100f,
    var airY: Float = 0f,
    var airVelY: Float = 0f,
    var oilSlipTimer: Float = 0f,
    var spinTimer: Float = 0f,
    var spinAngleDeg: Float = 0f,
    var flipPitchDeg: Float = 0f,
    var flipRollDeg: Float = 0f,
    var respawnTimer: Float = 0f,
    var velX: Float = 0f,
    var velZ: Float = 0f,
    var headingYawDeg: Float = 0f,
    var omegaRad: Float = 0f,
    var steerSmoothed: Float = 0f,
    var isBraking: Boolean = false,
    var wobbleTimer: Float = 0f,
    var wobblePhase: Float = 0f,
    var mistakeCooldown: Float = 4.5f,
    var mistakeTimer: Float = 0f,
    var mistakeLatBias: Float = 0f,
    var mistakeThrottleScale: Float = 1f,
    var hintSampleIdx: Int = -1,
    val difficulty: Float = 0.85f
)

data class MinimapCarDot(
    val x: Float,
    val y: Float,
    val isPlayer: Boolean
)

data class LeaderboardEntry(
    val rank: Int,
    val name: String,
    val isPlayer: Boolean,
    val accentHex: Long,
    val totalProgress: Float
)

/**
 * Immutable telemetry snapshot pushed cleanly from the GL loop to Compose HUD (~15Hz).
 */
data class RaceHudSnapshot(
    val speedKmh: Int = 0,
    val rpmNormalized: Float = 0.15f,
    val gear: String = "1",
    val nitroNormalized: Float = 0.25f,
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
    val cameraMode: RaceCameraMode = RaceCameraMode.CHASE_CLOSE,
    val minimapOutline: List<Pair<Float, Float>> = emptyList(),
    val minimapCars: List<MinimapCarDot> = emptyList(),
    val autoThrottle: Boolean = true,
    val steerVisual: Float = 0f,
    // Combat Road & Dramatic Crash-Cam telemetry
    val playerHealth: Float = 100f,
    val bagSlots: List<PowerUpSlot?> = listOf(null, null, null),
    val selectedBagSlot: Int = 0,
    val isCrashing: Boolean = false,
    val crashReason: String = "",
    val crashSlowMoFactor: Float = 1f,
    val damageFlash: Float = 0f,
    val collisionShake: Float = 0f,
    val oilSlipActive: Boolean = false,
    val incomingBoltWarning: Boolean = false,
    val lockedRivalDistM: Int = 0,
    val combatToast: String = "",
    val repairAuraActive: Boolean = false,
    val isCombatMode: Boolean = false,
    val bagAnchorX: Float = 0.5f,
    val bagAnchorY: Float = 0.72f,
    val bagAnchorVisible: Boolean = false,
    val raceCompletionPct: Int = 0,
    val leaderboard: List<LeaderboardEntry> = emptyList()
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
    val totalLaps: Int = 3,
    val raceMode: RaceMode = RaceMode.CIRCUIT
) {
    val isCombatMode: Boolean get() = raceMode == RaceMode.COMBAT_ROAD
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
    var nitro: Float = 0.25f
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
        get() = isCrashing || respawnGhostTimer <= 0f || ((respawnGhostTimer * 10f).toInt() % 2 == 0)
    val trackProgress: Float
        get() = lastProgress
    var lap: Int = 1
        private set
    var isFinished: Boolean = false
        private set

    // Combat Road engine & vehicle health
    val combat = CombatEngine(track)
    var playerHealth: Float = 100f
        private set
    var oilSlipTimer: Float = 0f
        private set
    var repairAuraTimer: Float = 0f
        private set
    var shockStunTimer: Float = 0f
        private set
    var airY: Float = 0f
        private set
    var airVelY: Float = 0f
        private set
    var airSpinYawDeg: Float = 0f
        private set
    var airSpinPitchDeg: Float = 0f
        private set
    var airSpinRollDeg: Float = 0f
        private set

    // Dramatic Wreckfest/Burnout-style Crash-Cam & 3D Rollover physics state
    var isCrashing: Boolean = false
        private set
    var crashRealTimer: Float = 0f
        private set
    var crashDuration: Float = 1.35f
        private set
    var crashReason: String = ""
        private set
    var timeScale: Float = 1.0f
        private set
    var lastScaledDt: Float = 1f / 60f
        private set
    var crashImpactPoint: Vec3 = Vec3.ZERO
        private set
    private var crashVelX: Float = 0f
    private var crashVelY: Float = 0f
    private var crashVelZ: Float = 0f
    private var crashAngVelX: Float = 0f
    private var crashAngVelY: Float = 0f
    private var crashAngVelZ: Float = 0f
    private var crashBounceCount: Int = 0
    private var crashLastProgress: Float = 0f
    private var crashBounceSparkSeq: Int = 0
    private var oilWobblePhase: Float = 0f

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

    // Audio & haptic event triggers
    var shiftEventSeq: Int = 0
        private set
    var collisionEventSeq: Int = 0
        private set
    var lastCollisionIntensity: Float = 0f
        private set
    var crashBounceEventSeq: Int = 0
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
    private val playerProj = MutableTrackProjection()
    private val rivalSample = MutableTrackSample()
    private val cornerLX = floatArrayOf(halfBodyW, -halfBodyW, halfBodyW, -halfBodyW)
    private val cornerLZ = floatArrayOf(halfBodyL, halfBodyL, -halfBodyL, -halfBodyL)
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

    // 3 AI rivals with distinct difficulty profiles (higher = cleaner apexes, fewer mistakes)
    val rivals: List<AiRivalState> = listOf(
        AiRivalState("M. SILVA", ShowroomCarId.AVENTADOR_SVJ, 0xD9262A, 0f, 1, 3.4f, 3.2f, 0.90f, difficulty = 0.92f),
        AiRivalState("K. SATO", ShowroomCarId.FORD_GT_2017, 0x0BA5E0, 0f, 1, -3.4f, -3.0f, 0.85f, difficulty = 0.78f),
        AiRivalState("L. ROSSI", ShowroomCarId.VULCAN_GT3, 0xD89A1C, 0f, 1, 3.4f, -1.8f, 0.92f, difficulty = 0.86f)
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
        nitro = if (isCombatMode) 0.20f else 0.65f
        nitroActive = false
        nitroCooldown = 0f
        playerHealth = 100f
        oilSlipTimer = 0f
        repairAuraTimer = 0f
        shockStunTimer = 0f
        airY = 0f
        airVelY = 0f
        airSpinYawDeg = 0f
        airSpinPitchDeg = 0f
        airSpinRollDeg = 0f
        isCrashing = false
        crashRealTimer = 0f
        crashReason = ""
        timeScale = 1.0f
        lastScaledDt = 1f / 60f
        crashVelX = 0f
        crashVelY = 0f
        crashVelZ = 0f
        crashAngVelX = 0f
        crashAngVelY = 0f
        crashAngVelZ = 0f
        crashBounceCount = 0
        crashBounceSparkSeq = 0
        oilWobblePhase = 0f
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

        combat.reset()

        val proj = track.project(position)
        hintSampleIndex = proj.sampleIndex
        groundY = proj.groundY
        roadPitchDeg = -asin(proj.sample.forward.y.coerceIn(-0.4f, 0.4f)) * RAD_TO_DEG
        roadBankDeg = -proj.sample.bankingRad * RAD_TO_DEG
        pitchDeg = roadPitchDeg
        rollDeg = roadBankDeg
        lastProgress = proj.progress
        crashLastProgress = proj.progress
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
            rival.health = 100f
            rival.airY = 0f
            rival.airVelY = 0f
            rival.oilSlipTimer = 0f
            rival.spinTimer = 0f
            rival.spinAngleDeg = 0f
            rival.flipPitchDeg = 0f
            rival.flipRollDeg = 0f
            rival.respawnTimer = 0f
            rival.velX = 0f
            rival.velZ = 0f
            rival.headingYawDeg = rYaw
            rival.omegaRad = 0f
            rival.steerSmoothed = 0f
            rival.isBraking = false
            rival.wobbleTimer = 0f
            rival.wobblePhase = 0f
            rival.mistakeCooldown = 5.0f + idx * 2.4f
            rival.mistakeTimer = 0f
            rival.mistakeLatBias = 0f
            rival.mistakeThrottleScale = 1f
            rival.hintSampleIdx = rProj.sampleIndex
        }
    }

    fun selectPowerUpSlot(index: Int) {
        combat.selectSlot(index)
    }

    fun cyclePowerUpSlot(delta: Int) {
        combat.cycleSlot(delta)
    }

    fun discardSelectedPowerUp(): Boolean {
        if (!isCombatMode) return false
        return combat.discardSelectedSlot()
    }

    fun cycleLockedTarget(): Int {
        if (!isCombatMode) return -1
        val yawRad = headingYawDeg * DEG_TO_RAD
        return combat.cycleLockedTarget(position, sin(yawRad), cos(yawRad), rivals)
    }

    fun firePowerUp(isForward: Boolean, explicitBack: Boolean = false): Boolean {
        if (!isCombatMode || !isRaceStarted || isFinished || isCrashing) return false
        return combat.consumeAndFireSelected(
            isForward = isForward,
            playerPos = position,
            playerGroundY = groundY,
            playerYawDeg = headingYawDeg,
            playerProgress = lastProgress,
            playerLateralOffset = playerProj.lateralOffset,
            playerRank = getCurrentPositionRank(),
            rivals = rivals,
            onRepairPlayer = {
                playerHealth = 100f
                repairAuraTimer = 1.6f
                oilSlipTimer = 0f
            },
            onRecoilShake = { amount ->
                collisionCameraShake = maxOf(collisionCameraShake, amount)
            },
            explicitBack = explicitBack,
            launcherSpeedMs = forwardSpeedMs.coerceAtLeast(0f)
        )
    }

    fun triggerNitro() {
        if (!isRaceStarted || isFinished || isCrashing) return
        if (nitro >= 0.16f && nitroCooldown <= 0f) {
            nitroActive = true
        }
    }

    fun step(dtRaw: Float, input: RaceInput) {
        val frameDt = dtRaw.coerceIn(0f, 0.05f)
        currentInputSource = input.inputSource
        currentAutoThrottle = input.autoThrottle
        if (input.nitroHoldControl) {
            if (input.nitroHeld) {
                if (isRaceStarted && !isFinished && !isCrashing && nitro >= 0.05f && nitroCooldown <= 0f) {
                    nitroActive = true
                }
            } else {
                nitroActive = false
            }
        } else if (input.nitroRequested) {
            triggerNitro()
        }

        // Crisp Wreckfest-style slow-motion curve: brief emphasis right at impact, then snaps back to real time!
        if (isCrashing) {
            crashRealTimer += frameDt
            timeScale = when {
                crashRealTimer < 0.14f -> 0.40f
                crashRealTimer < 0.58f -> 0.40f + ((crashRealTimer - 0.14f) / 0.44f) * 0.60f
                else -> 1.0f
            }
            val scaledDt = frameDt * timeScale
            lastScaledDt = scaledDt
            savePrevPose()
            stepCrashRollover(scaledDt, frameDt)
            stepCombatSystem(scaledDt)
            syncRenderPose(1f)
            if (crashRealTimer >= crashDuration) {
                completeCrashRespawn()
            }
            return
        }

        timeScale = 1.0f
        lastScaledDt = frameDt
        physicsAccum += frameDt
        var steps = 0
        while (physicsAccum >= fixedDt && steps < 6) {
            savePrevPose()
            stepFixed(fixedDt, input)
            if (isCrashing) {
                // Immediately exit normal fixed loop so next frame runs smooth Crash-Cam
                physicsAccum = 0f
                syncRenderPose(1f)
                return
            }
            physicsAccum -= fixedDt
            steps++
        }
        stepCombatSystem(frameDt)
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
        if (oilSlipTimer > 0f) oilSlipTimer = (oilSlipTimer - dt).coerceAtLeast(0f)
        if (repairAuraTimer > 0f) repairAuraTimer = (repairAuraTimer - dt).coerceAtLeast(0f)
        if (shockStunTimer > 0f) shockStunTimer = (shockStunTimer - dt).coerceAtLeast(0f)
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

        // NFS: The Run weighty steering — crisp at low speed, deliberate & heavy at 220–330+ km/h!
        val rawSteer = input.steer.coerceIn(-1f, 1f)
        val shapedSteer = sign(rawSteer) * abs(rawSteer).pow(1.18f)
        val speedNormSteer = (abs(forwardSpeedMs) / 78f).coerceIn(0f, 1.15f)
        val isCounterSteering = rawSteer != 0f && steerSmoothed != 0f && sign(rawSteer) != sign(steerSmoothed)
        val steerRate = when {
            isCounterSteering -> 11.2f - speedNormSteer * 3.1f   // Deliberate counter-steer weight transfer
            abs(shapedSteer) > abs(steerSmoothed) -> 8.8f - speedNormSteer * 3.4f // Heavier turn-in at high speed
            else -> 10.6f - speedNormSteer * 2.8f                // Smooth weighted self-centering
        }.coerceIn(4.6f, 11.5f)
        steerSmoothed += (shapedSteer - steerSmoothed) * (1f - exp(-dt * steerRate).toFloat())

        // Visual front-wheel angle is computed after angular velocity & slip angle update
        // so the front tires always match the exact path the car is curving/traveling.

        // Nitro consumption: Combat Road charges very slowly (grab glowing Nitro orbs for 100%!); classic modes recharge naturally!
        if (nitroActive) {
            nitro -= dt * 0.24f
            if (nitro <= 0.01f) {
                nitro = 0f
                nitroActive = false
                nitroCooldown = 0.65f
            }
        } else if (!isFinished) {
            val speedCharge = (abs(forwardSpeedMs) / 78f).coerceIn(0f, 1f)
            val chargeRate = if (isCombatMode) 0.0045f else 0.025f
            nitro = (nitro + dt * speedCharge * chargeRate).coerceAtMost(1f)
        }

        // --- 2. BASIS VECTORS & LOCAL VELOCITY DECOMPOSITION ---
        val yawRad = headingYawDeg * DEG_TO_RAD
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = -cos(yawRad)
        val rightZ = sin(yawRad)

        var vFwd = velX * fwdX + velZ * fwdZ
        var vRight = velX * rightX + velZ * rightZ

        // Track info beneath car (slope, banking, kerbs, surface) — zero heap allocation!
        track.projectInto(position.x, position.z, hintSampleIndex, playerProj)
        hintSampleIndex = playerProj.sampleIndex
        var ms = playerProj.sample
        val halfW = ms.halfWidth
        val onKerb = abs(playerProj.lateralOffset) in (halfW - 0.1f)..(halfW + 1.5f)
        isOffTrack = abs(playerProj.lateralOffset) > halfW + 1.0f

        // --- 3. PHYSICAL BRAKE-TO-DRIFT & WEIGHT-TRANSFER STATE MACHINE ---
        // Right-handed frame check: fwd=(sin(yaw), cos(yaw)), right=(-cos(yaw), sin(yaw))
        // Turning RIGHT: rawSteer > 0, omegaRad > 0, headingYawDeg DECREASES, tail swings LEFT -> vRight < 0!
        val absSteer = abs(steerSmoothed)
        val speedAbs = sqrt(vFwd * vFwd + vRight * vRight)
        if (brakeInput > 0.10f && vFwd > 9f) {
            trailBrakeMemory = 0.42f
        } else if (trailBrakeMemory > 0f) {
            trailBrakeMemory = (trailBrakeMemory - dt).coerceAtLeast(0f)
        }
        val onOil = oilSlipTimer > 0f
        val canDrift = vFwd > 10f && !isFinished && !onOil
        val steerSign = if (abs(steerSmoothed) > 0.05f) sign(steerSmoothed) else 0f
        val isSteeringHard = absSteer > 0.16f
        val counterSteeringOut = driftFactor > 0.14f &&
            rawSteer != 0f &&
            sign(rawSteer) != driftDir &&
            brakeInput < 0.08f &&
            trailBrakeMemory < 0.06f &&
            abs(vRight) < vFwd * 0.28f
        val brakeInitiates = (brakeInput > 0.08f || trailBrakeMemory > 0.05f) && absSteer > 0.12f
        val highSpeedKick = vFwd > 34f && absSteer > 0.72f && brakeInput > 0.02f
        val keepSliding = driftFactor > 0.20f && (abs(vRight) > vFwd * 0.10f || (isSteeringHard && throttleInput > 0.35f))

        val initiateDrift = canDrift && !counterSteeringOut && (brakeInitiates || highSpeedKick || keepSliding)
        if (initiateDrift) {
            if (driftFactor < 0.14f && steerSign != 0f) {
                driftDir = steerSign
            } else if (abs(vRight) < vFwd * 0.12f && steerSign != 0f && steerSign != driftDir && absSteer > 0.40f) {
                // Clean Scandinavian-flick transition into opposite corner!
                driftDir = steerSign
            }
            driftHoldTimer = 0.36f
            val weightBoost = (vFwd / 45f).coerceIn(0.6f, 1.35f) * (massKg / 1450f).coerceIn(0.9f, 1.25f)
            driftFactor = (driftFactor + dt * (5.2f + weightBoost * 2.2f)).coerceAtMost(1f)
        } else {
            if (driftHoldTimer > 0f && !counterSteeringOut && isSteeringHard && vFwd > 10f && canDrift) {
                driftHoldTimer -= dt
            } else {
                val wasDrifting = driftFactor > 0.42f
                val decayRate = if (counterSteeringOut) 6.5f else 3.8f
                driftFactor = (driftFactor - dt * decayRate).coerceAtLeast(0f)
                if (wasDrifting && driftFactor < 0.12f && throttleInput > 0.45f && vFwd > 18f) {
                    exitBoostTimer = 0.55f
                }
            }
        }

        // --- 4. LONGITUDINAL ACCELERATION, BRAKING, REVERSE & DOWNFORCE ---
        val speedRatio = (abs(vFwd) / maxSpeedMs).coerceIn(0f, 1.35f)
        val downforceFactor = 1f + wingGripBonus * (speedRatio * speedRatio).coerceAtMost(1.3f)

        // Slope gravity along car forward & right
        val slopeSin = ms.fwdY.coerceIn(-0.22f, 0.22f)
        val bankSin = sin(ms.bankingRad)
        val fwdSlopeAlign = fwdX * ms.fwdX + fwdZ * ms.fwdZ
        val rightSlopeAlign = rightX * ms.fwdX + rightZ * ms.fwdZ
        val fwdBankAlign = fwdX * ms.rightX + fwdZ * ms.rightZ
        val rightBankAlign = rightX * ms.rightX + rightZ * ms.rightZ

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
        val nitroAccel = if (nitroActive) 14.8f else 0f
        val driftExitAccel = if (exitBoostTimer > 0f) 4.6f else 0f
        val shiftScale = if (shiftCutTimer > 0f) 0.58f else 1.0f

        // Oil slick causes dramatic LOW-SPEED WHEELSPIN struggle (tires spin helplessly, RPM screams!)
        val oilLowSpeedStruggle = if (onOil && abs(vFwd) < 22f) 0.28f else if (onOil) 0.65f else 1.0f
        if (onOil && throttleInput > 0.2f && abs(vFwd) < 22f) {
            currentRpm = (currentRpm + (7800f - currentRpm) * (dt * 6f).coerceAtMost(1f))
        }

        var aFwd = gravFwdAccel
        if (throttleInput > 0.01f) {
            if (vFwd >= -0.8f) {
                val effectiveTopScale = if (nitroActive) topEndTaper.coerceAtLeast(0.45f) else topEndTaper
                aFwd += peakAccelMs2 * gearPull * torqueFill * throttleInput * effectiveTopScale * shiftScale * oilLowSpeedStruggle
                aFwd += nitroAccel + driftExitAccel
            } else {
                aFwd += maxBrakeDecelMs2 * throttleInput * (if (onOil) 0.45f else 1f)
            }
        }

        if (brakeInput > 0.01f) {
            if (vFwd > 1.2f) {
                val brakeScale = (if (driftFactor > 0.20f) 0.36f else 1.0f) * (if (onOil) 0.35f else 1f)
                aFwd -= maxBrakeDecelMs2 * brakeInput * brakeScale
            } else if (vFwd > -18f) {
                aFwd -= 8.0f * brakeInput * (if (onOil) 0.45f else 1f)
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
        val maxCap = if (nitroActive) maxSpeedMs * 1.28f else maxSpeedMs
        vFwd = vFwd.coerceIn(-18f, maxCap)

        // --- 5. TRUE PHYSICAL DRIFT PIVOT & VELOCITY-LAG STEERING ---
        // +steer = +omega = RIGHT = decreasing headingYawDeg!
        // When nose pivots RIGHT faster than momentum curves, rear sweeps LEFT -> vRight becomes NEGATIVE!
        val surfaceGrip = if (isOffTrack) 0.62f else 1.0f
        val gripFactor = (0.92f + gripScore * 0.22f) * (1f + wingGripBonus * 0.20f) * surfaceGrip

        val targetOmegaRad: Float
        if (speedAbs < 0.20f) {
            targetOmegaRad = 0f
        } else if (vFwd >= -0.4f) {
            val lowSpeedRamp = (vFwd / 5.2f).coerceIn(0f, 1f)
            val gripTurnRateMax = (2.30f / (1f + vFwd * 0.025f)).coerceIn(0.66f, 2.08f) * gripFactor * lowSpeedRamp
            val gripOmega = steerSmoothed * gripTurnRateMax

            // During brake-to-drift, front tires bite while rear breaks free -> STRONG nose rotation into the apex!
            // Driver can modulate angle smoothly: steering INTO drift deepens angle, counter-steering holds/exits!
            val brakePivotBoost = if (brakeInput > 0.10f) 1.24f else 1.0f
            val driftSteerBlend = (driftDir * 0.44f + steerSmoothed * 0.78f).coerceIn(-1.22f, 1.22f)
            val driftOmega = driftSteerBlend * gripTurnRateMax * (1.42f * brakePivotBoost)
            targetOmegaRad = gripOmega + (driftOmega - gripOmega) * driftFactor
        } else {
            val revRamp = (abs(vFwd) / 4.5f).coerceIn(0f, 1f)
            targetOmegaRad = -steerSmoothed * 1.35f * revRamp
        }

        // Responsive chassis yaw inertia: pivots crisply when breaking rear traction into a corner!
        val highSpeedMassFactor = (vFwd / 86f).coerceIn(0f, 1.15f)
        val yawResponsiveness = when {
            isOffTrack -> 6.0f
            driftFactor > 0.20f -> (9.8f - highSpeedMassFactor * 1.8f).coerceAtLeast(6.6f)
            else -> (12.4f - highSpeedMassFactor * 5.2f).coerceAtLeast(6.2f)
        }
        omegaRad += (targetOmegaRad - omegaRad) * (1f - exp(-dt * yawResponsiveness).toFloat())

        // Rotate chassis yaw around vertical axis (nose pivots into the turn!)
        val dYawRad = -omegaRad * dt
        headingYawDeg += dYawRad * RAD_TO_DEG

        // Rotate momentum frame: during drift the velocity direction LAGS BEHIND the rotating nose
        // naturally creating the REAL tail-out slip angle (zero fake sideways shoving!).
        // Check: turning RIGHT (omegaRad > 0, dYawRad < 0): frameRotRad > 0 ->
        //   rotRight = -vFwd * sin(+frameRotRad) < 0 (momentum lags LEFT -> rear kicks LEFT, nose points RIGHT!)
        val velFollowRatio = when {
            onOil -> 0.26f
            isOffTrack -> 0.56f
            driftFactor > 0.15f -> {
                // Tight hairpins & brake initiation kick rear loose while power-on holds a wide graceful arc!
                val looseRatio = if (brakeInput > 0.10f) 0.26f else 0.42f
                0.94f + (looseRatio - 0.94f) * driftFactor
            }
            else -> 0.94f
        }
        val frameRotRad = -dYawRad * velFollowRatio
        val cosDy = cos(frameRotRad)
        val sinDy = sin(frameRotRad)
        val rotFwd = vFwd * cosDy + vRight * sinDy
        val rotRight = -vFwd * sinDy + vRight * cosDy
        vFwd = rotFwd
        vRight = rotRight + gravRightAccel * dt * (if (driftFactor > 0.20f || onOil) 0.55f else 0.18f)

        // Oil slick sinusoidal fishtail torque & sideways slide
        if (onOil && abs(vFwd) > 5f) {
            oilWobblePhase += dt * 7.2f
            val oilKick = sin(oilWobblePhase) * (0.95f + 0.55f * (oilSlipTimer / 3.4f).coerceIn(0f, 1f))
            headingYawDeg += oilKick * 28f * dt
            vRight += sin(oilWobblePhase * 1.15f) * 10.5f * dt
        }

        // Physical rear-tire lateral traction & CORRECT sign for natural drift slip:
        // Turning RIGHT (driftDir = +1) -> nose RIGHT, tail LEFT -> velocity lags LEFT -> vRight < 0!
        // Turning LEFT  (driftDir = -1) -> nose LEFT, tail RIGHT -> velocity lags RIGHT -> vRight > 0!
        val naturalLateralFriction = when {
            onOil -> 1.4f
            isOffTrack -> 5.8f
            driftFactor > 0.15f -> {
                // Soft rear lateral bite lets natural momentum carry a true 20°–38° slip angle without spinning out
                val throttleHold = if (throttleInput > 0.35f) 2.2f else 3.4f
                22f + (throttleHold - 22f) * driftFactor
            }
            else -> 24.0f
        }
        // Subtle stability target pulls toward the true negative-signed slip direction (prevents snap-spin & zero-angle loss)
        val driftStabilityTarget = if (driftFactor > 0.18f && vFwd > 10f && !onOil) {
            val weightBias = (massKg / 1450f).coerceIn(0.88f, 1.25f)
            val spdBias = (vFwd / 44f).coerceIn(0.55f, 1.20f)
            val steerMod = (0.72f + (steerSmoothed * driftDir).coerceIn(-0.45f, 0.55f) * 0.55f)
            val targetSlipMag = (0.34f * weightBias * spdBias * steerMod).coerceIn(0.18f, 0.54f)
            // CRITICAL SIGN FIX: negate driftDir so nose points INSIDE the turn & rear swings OUTSIDE!
            -driftDir * vFwd * targetSlipMag * driftFactor
        } else {
            0f
        }
        // Gentle blend toward physical target (natural velocity lag dominates turn-in!)
        val blendRate = if (driftFactor > 0.18f && !onOil) 3.8f else naturalLateralFriction
        vRight += (driftStabilityTarget - vRight) * (1f - exp(-dt * blendRate).toFloat())
        // Also damp excessive sideways energy smoothly so drifting feels planted & controllable
        val maxAllowedSlipSpeed = abs(vFwd) * (when {
            onOil -> 0.85f
            driftFactor > 0.18f -> 0.72f // Allows dramatic up to ~36° physical drift angle!
            else -> 0.08f
        }) + 0.35f
        vRight = vRight.coerceIn(-maxAllowedSlipSpeed, maxAllowedSlipSpeed)

        // Clean, zero-noise centripetal lateral acceleration for body roll feel (+ = accelerating RIGHT -> leans LEFT)
        lastFwdAccel = aFwd
        lastLatAccel = (vFwd * omegaRad).coerceIn(-22f, 22f)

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
        track.projectInto(position.x, position.z, hintSampleIndex, playerProj)
        hintSampleIndex = playerProj.sampleIndex
        ms = playerProj.sample
        currentSectorName = ms.sectorName

        val wallFaceDist = ms.halfWidth + 4.92f
        val sampleRX = ms.rightX
        val sampleRZ = ms.rightZ

        var maxPen = 0f
        var hitSide = 0f
        var hitLX = 0f
        var hitLZ = 0f
        var hitRX = 0f
        var hitRZ = 0f

        for (cIdx in 0 until 4) {
            val lx = cornerLX[cIdx]
            val lz = cornerLZ[cIdx]
            val rx = nRightX * lx + nFwdX * lz
            val rz = nRightZ * lx + nFwdZ * lz
            val cornerLat = playerProj.lateralOffset + (rx * sampleRX + rz * sampleRZ)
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
            val nx = -sampleRX * hitSide
            val nz = -sampleRZ * hitSide
            val tx = -nz
            val tz = nx

            // Push cleanly off barrier
            position = Vec3(position.x + nx * (maxPen + 0.02f), position.y, position.z + nz * (maxPen + 0.02f))

            val vn = velX * nx + velZ * nz
            val vt = velX * tx + velZ * tz
            val tangSpeed = abs(vt)
            val totalSpeed = maxOf(speedAbs, 0.1f)
            val impactSpeed = (-vn).coerceAtLeast(0f)
            // True velocity angle into barrier: 0° = parallel scrape, 90° = dead perpendicular slam!
            val impactAngleDeg = asin((impactSpeed / totalSpeed).coerceIn(0f, 1f)) * RAD_TO_DEG
            // Car orientation relative to inward normal: -1 = nose-first, +1 = rear-first, ~0 = broadside
            val frontAlign = nFwdX * nx + nFwdZ * nz
            val isGlancing = impactAngleDeg < 34f || impactSpeed < 16.0f

            // Emit bright sparks & build corner scratches on wall contact
            if (tangSpeed > 2.0f || impactSpeed > 1.0f) {
                val strength = ((tangSpeed / 26f) + (impactSpeed / 16f)).coerceIn(0.32f, 1.0f)
                scrapeIntensity = maxOf(scrapeIntensity, strength)
                scrapeWorldPos = Vec3(position.x + hitRX, playerProj.groundY + 0.42f, position.z + hitRZ)
                scrapeNormalX = nx
                scrapeNormalZ = nz
                val moveDir = if (vt >= 0f) -1f else 1f
                scrapeTangentX = tx * moveDir
                scrapeTangentZ = tz * moveDir

                val wear = dt * (0.65f + strength * 1.45f)
                when {
                    hitLZ > 0f && hitLX < 0f -> scratchFL = (scratchFL + wear).coerceAtMost(1f)
                    hitLZ > 0f && hitLX > 0f -> scratchFR = (scratchFR + wear).coerceAtMost(1f)
                    hitLZ < 0f && hitLX < 0f -> scratchRL = (scratchRL + wear).coerceAtMost(1f)
                    else -> scratchRR = (scratchRR + wear).coerceAtMost(1f)
                }
            }

            if (vn < 0f) {
                // Only severe high-angle impacts (or lethal HP = 0) trigger Crash-Cam!
                val isHeadOn = frontAlign < -0.68f && impactAngleDeg >= 36f
                val isRearSlam = frontAlign > 0.60f && impactAngleDeg >= 38f
                val isBroadsideSlam = abs(frontAlign) <= 0.48f && impactAngleDeg >= 44f
                val severeBarrierCrash = !isRespawnGhost && !isFinished && (
                    (isHeadOn && impactSpeed >= 24.5f) ||
                        (isRearSlam && impactSpeed >= 28.0f) ||
                        (isBroadsideSlam && impactSpeed >= 27.0f) ||
                        (impactAngleDeg >= 42f && impactSpeed >= 28.5f) ||
                        (impactSpeed >= 36.0f)
                    )

                // Moderate impact damages HP based on normal velocity & angle — glancing scrapes deal minimal damage!
                val contactDamage = if (isGlancing) {
                    (impactSpeed * 0.14f).coerceAtMost(2.5f)
                } else {
                    ((impactSpeed - 8f) * 1.05f * (0.55f + (impactAngleDeg / 90f) * 0.65f)).coerceIn(3f, 52f)
                }
                val wouldBeLethal = !isRespawnGhost && !isFinished && contactDamage >= 4f && (playerHealth - contactDamage) <= 0f

                if (severeBarrierCrash || wouldBeLethal) {
                    val contactWorld = Vec3(position.x + hitRX, playerProj.groundY + 0.55f, position.z + hitRZ)
                    playerHealth = (playerHealth - contactDamage.coerceAtLeast(18f)).coerceAtLeast(0f)
                    val endNorm = (hitLZ / halfBodyL).coerceIn(-1f, 1f)
                    val sideNorm = (hitLX / halfBodyW).coerceIn(-1f, 1f)
                    val reason = when {
                        playerHealth <= 0f -> "DESTRUÍDO!"
                        isHeadOn && abs(sideNorm) < 0.45f -> "IMPACTO FRONTAL"
                        isRearSlam || endNorm < -0.45f -> "IMPACTO TRASEIRO"
                        isBroadsideSlam && impactSpeed >= 29f -> "CAPOTOU!"
                        isBroadsideSlam -> "IMPACTO LATERAL"
                        else -> "COLISÃO FORTE"
                    }
                    triggerDramaticCrash(
                        reason = reason,
                        impactPos = contactWorld,
                        normalX = nx,
                        normalZ = nz,
                        impactSpeed = impactSpeed,
                        impactAngleDeg = impactAngleDeg,
                        frontAlign = frontAlign,
                        hitLX = hitLX,
                        hitLZ = hitLZ,
                        isExplosive = playerHealth <= 0f && impactSpeed >= 32f
                    )
                    return
                } else {
                    if (contactDamage >= 1.5f && !isRespawnGhost && !isFinished) {
                        playerHealth = (playerHealth - contactDamage).coerceAtLeast(1f)
                    }
                    if (isGlancing) {
                        // Clean corner/side rail scrape: retain high racing speed while showering bright sparks & scratching panel!
                        val bounce = 0.06f
                        velX -= (1f + bounce) * vn * nx
                        velZ -= (1f + bounce) * vn * nz
                        velX -= vt * tx * (dt * 0.14f).coerceAtMost(0.018f)
                        velZ -= vt * tz * (dt * 0.14f).coerceAtMost(0.018f)
                        omegaRad *= exp(-dt * 10.0).toFloat()
                        driftFactor *= exp(-dt * 3.8).toFloat()
                    } else {
                        // Moderate angled/corner hit: slight momentum trim + realistic yaw whip + sparks/chips
                        val bounce = (0.12f + (impactSpeed / 52f) * 0.14f).coerceIn(0.12f, 0.26f)
                        velX -= (1f + bounce) * vn * nx
                        velZ -= (1f + bounce) * vn * nz
                        val damp = (0.97f - (impactSpeed / 180f)).coerceIn(0.90f, 0.97f)
                        velX *= damp
                        velZ *= damp
                        val leverSign = if (hitLZ >= 0f) -hitSide else hitSide
                        omegaRad += leverSign * (impactSpeed / 26f).coerceIn(0.12f, 0.90f) * 0.95f
                        driftFactor *= 0.55f

                        if (impactSpeed > 14f) {
                            val contactPt = Vec3(position.x + hitRX, playerProj.groundY + 0.45f, position.z + hitRZ)
                            combat.spawnDebrisBurst(contactPt, velX * 0.5f, velZ * 0.5f, 4 + (impactSpeed / 6f).toInt(), 0.48f)
                            combat.spawnSmokeBurst(contactPt, 3, includeFire = false)
                        }
                    }

                    if (impactSpeed > 2.0f || (isGlancing && tangSpeed > 8f)) {
                        val intensity = if (isGlancing) {
                            ((impactSpeed / 26f) + (tangSpeed / 68f)).coerceIn(0.10f, 0.38f)
                        } else {
                            (impactSpeed / 22f).coerceIn(0.20f, 0.72f)
                        }
                        collisionCameraShake = maxOf(collisionCameraShake, intensity)
                        combat.events.damageFlash = maxOf(combat.events.damageFlash, if (isGlancing) 0f else intensity * 0.38f)
                        suspVelY += intensity * 0.40f
                        suspPitchVel += (if (hitLZ > 0f) 1f else -1f) * intensity * (if (isGlancing) 6f else 18f)
                        suspRollVel += -hitSide * intensity * (if (isGlancing) 8f else 16f)
                        if (impactSpeed > 3.0f && collisionSoundCooldown <= 0f) {
                            collisionEventSeq++
                            lastCollisionIntensity = intensity
                            collisionSoundCooldown = 0.22f
                        }
                    }
                }
            }
            track.projectInto(position.x, position.z, hintSampleIndex, playerProj)
            hintSampleIndex = playerProj.sampleIndex
            ms = playerProj.sample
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
        groundY = playerProj.groundY
        val fwdRoadAlign = nFwdX * ms.fwdX + nFwdZ * ms.fwdZ
        val rightRoadAlign = nRightX * ms.fwdX + nRightZ * ms.fwdZ
        val fwdBankAlignRoad = nFwdX * ms.rightX + nFwdZ * ms.rightZ
        val rightBankAlignRoad = nRightX * ms.rightX + nRightZ * ms.rightZ
        val baseSlopeDeg = -asin(ms.fwdY.coerceIn(-0.35f, 0.35f)) * RAD_TO_DEG
        val baseBankDeg = -ms.bankingRad * RAD_TO_DEG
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

        // Airborne hop / launch physics (from mines, energy bolts, explosions)
        if (airY > 0.001f || airVelY > 0.05f) {
            airVelY -= 20.5f * dt
            airY += airVelY * dt
            if (airY <= 0f) {
                airY = 0f
                if (airVelY < -3.2f) {
                    collisionCameraShake = maxOf(collisionCameraShake, (-airVelY / 14f).coerceIn(0.2f, 0.72f))
                    suspVelY = -0.35f
                    airVelY = -airVelY * 0.24f
                } else {
                    airVelY = 0f
                }
            }
            // Gently level out airborne spin/tilt while flying
            airSpinPitchDeg *= exp(-dt * 1.4).toFloat()
            airSpinRollDeg *= exp(-dt * 1.4).toFloat()
            airSpinYawDeg *= exp(-dt * 1.2).toFloat()
        } else {
            airSpinPitchDeg *= exp(-dt * 9.0).toFloat()
            airSpinRollDeg *= exp(-dt * 9.0).toFloat()
            airSpinYawDeg *= exp(-dt * 9.0).toFloat()
        }

        position = Vec3(position.x, groundY + 0.03f + suspY + airY, position.z)
        pitchDeg = roadPitchDeg + suspPitchDeg + airSpinPitchDeg
        rollDeg = roadBankDeg + suspRollDeg + airSpinRollDeg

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
        isDrifting = abs(slipAngleDeg) > 7.5f && speedMs > 14f && !isOffTrack && !onOil
        if (isDrifting && !isFinished) {
            activeDriftPoints += abs(slipAngleDeg) * (speedMs / 34f).coerceIn(0.45f, 1.85f) * 15f * dt
            val driftNitroRate = if (isCombatMode) 0.025f else 0.16f
            nitro = (nitro + dt * driftNitroRate).coerceAtMost(1f)
        } else if (activeDriftPoints > 0f) {
            if (activeDriftPoints >= 45f) totalDriftScore += activeDriftPoints.toInt()
            activeDriftPoints = 0f
        }

        // Spin wheels accurately matching forward speed
        val circumference = (2.0 * PI * wheelRadius).toFloat()
        wheelSpinDeg = (wheelSpinDeg + (forwardSpeedMs / circumference) * 360f * dt) % 360f

        // Lap validation
        val currProg = playerProj.progress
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
                val lapNitroBonus = if (isCombatMode) 0.08f else 0.30f
                nitro = (nitro + lapNitroBonus).coerceAtMost(1f)
            }
        }
        lastProgress = currProg
        playerTotalProgress = (lap - 1) + currProg + (if (passedHalfway && currProg < 0.15f) 1f else 0f)

        updateRivals(dt)
    }

    private fun triggerDramaticCrash(
        reason: String,
        impactPos: Vec3,
        normalX: Float,
        normalZ: Float,
        impactSpeed: Float,
        impactAngleDeg: Float,
        frontAlign: Float,
        hitLX: Float,
        hitLZ: Float,
        isExplosive: Boolean
    ) {
        if (isCrashing) return
        isCrashing = true
        crashRealTimer = 0f
        crashReason = reason
        crashImpactPoint = impactPos
        crashBounceCount = 0
        crashLastProgress = lastProgress
        timeScale = 0.40f

        val normalFrac = (impactSpeed / 36f).coerceIn(0.45f, 1.45f)
        val angleFrac = (impactAngleDeg / 90f).coerceIn(0.35f, 1.0f)
        val sideNorm = (hitLX / halfBodyW).coerceIn(-1f, 1f)
        val endNorm = (hitLZ / halfBodyL).coerceIn(-1f, 1f)

        // Tangential momentum stays proportional to glancing angle (never stops dead on an angled corner clip!)
        val keepFactor = if (isExplosive) 0.52f else (0.78f - angleFrac * 0.44f).coerceIn(0.26f, 0.72f)
        val reboundSpeed = if (isExplosive) 4.0f else (impactSpeed * 0.28f + 3.2f).coerceIn(3.5f, 13.5f)
        crashVelX = velX * keepFactor + normalX * reboundSpeed
        crashVelZ = velZ * keepFactor + normalZ * reboundSpeed

        // Vertical lift depends strictly on impact type, normal speed & explosive impulse
        val isHeadOn = frontAlign < -0.68f
        val isRearHit = frontAlign > 0.58f
        val isBroadside = abs(frontAlign) <= 0.48f
        val rawUp = when {
            isExplosive -> 6.8f + normalFrac * 3.8f
            isBroadside && impactSpeed >= 28f -> 3.6f + normalFrac * 2.8f
            isHeadOn -> 2.8f + normalFrac * 2.6f
            else -> 2.2f + normalFrac * 2.2f
        }
        crashVelY = rawUp.coerceIn(2.4f, 11.2f)

        // Angular velocity driven strictly by WHERE the car was struck (lever arm r × impulse!)
        val torqueYaw = (-sideNorm * endNorm).let { if (abs(it) < 0.15f) (if (sideNorm >= 0f) -0.25f else 0.25f) else it }
        when {
            isExplosive -> {
                crashAngVelX = 165f * normalFrac
                crashAngVelZ = (if (sideNorm >= 0f) -1f else 1f) * (240f * normalFrac)
                crashAngVelY = (if (sideNorm >= 0f) -1f else 1f) * 95f
                crashDuration = 1.48f
            }
            isBroadside -> {
                // Side-slam tips car over its outer wheels (rollover!) with almost no fake nose pitch
                val rollDir = if (sideNorm >= 0f) -1f else 1f
                crashAngVelZ = rollDir * (if (impactSpeed >= 28f) 245f * normalFrac else 95f * normalFrac)
                crashAngVelX = 25f * endNorm
                crashAngVelY = torqueYaw * 165f * normalFrac
                crashDuration = if (impactSpeed >= 28f) 1.42f else 1.18f
            }
            isRearHit -> {
                // Tail hit lifts the rear up & whips the nose around (NEVER flips nose-first!)
                crashAngVelX = -105f * normalFrac
                crashAngVelZ = (if (sideNorm >= 0f) -1f else 1f) * 75f * normalFrac
                crashAngVelY = torqueYaw * 240f * normalFrac
                crashDuration = 1.20f
            }
            isHeadOn -> {
                // Dead-center nose hit pitches forward/up & compresses; off-center corner whips sideways!
                val offCenter = abs(sideNorm)
                crashAngVelX = (145f * normalFrac) * (1.1f - offCenter * 0.35f)
                crashAngVelZ = if (offCenter > 0.45f) (if (sideNorm >= 0f) -1f else 1f) * (120f * normalFrac) else 0f
                crashAngVelY = -sideNorm * (140f + normalFrac * 90f)
                crashDuration = if (impactSpeed >= 33f) 1.45f else 1.24f
            }
            else -> {
                // Angled corner clip: spin/whip around the struck corner with modest roll
                crashAngVelX = endNorm * 88f * normalFrac
                crashAngVelZ = (if (sideNorm >= 0f) -1f else 1f) * 115f * normalFrac
                crashAngVelY = torqueYaw * 220f * normalFrac
                crashDuration = 1.22f
            }
        }

        nitroActive = false
        oilSlipTimer = 0f
        driftFactor = 0f
        val shakeScale = (if (isExplosive) 1.0f else (impactSpeed / 34f).coerceIn(0.45f, 0.90f))
        collisionCameraShake = shakeScale
        combat.events.damageFlash = if (isExplosive) 0.95f else (0.35f + shakeScale * 0.35f)
        combat.events.crashSeq++

        if (isExplosive) {
            // TRUE explosion ONLY for Mines, lethal Energy Bolts, or total fuel-tank destruction!
            combat.events.explosionSeq++
            combat.events.explosionIntensity = 1.0f
            combat.spawnExplosion(ExplosionKind.FIREBALL, impactPos, 7.6f, 0.65f)
            combat.spawnDebrisBurst(impactPos, crashVelX, crashVelZ, 24, normalFrac)
            combat.spawnSmokeBurst(impactPos, 14, includeFire = true)
        } else {
            // Non-explosive barrier impact: crisp white spark flash, car paint/glass shards, dusty smoke (ZERO fireball!)
            combat.spawnExplosion(ExplosionKind.IMPACT_FLASH, impactPos, 2.2f, 0.20f)
            combat.spawnDebrisBurst(impactPos, crashVelX, crashVelZ, 12 + (normalFrac * 8).toInt(), 0.72f * normalFrac)
            combat.spawnSmokeBurst(impactPos, 7, includeFire = false)
            scrapeIntensity = 1.0f
            scrapeWorldPos = impactPos
            scrapeNormalX = normalX
            scrapeNormalZ = normalZ
            scrapeTangentX = -normalZ
            scrapeTangentZ = normalX
            crashBounceEventSeq++
        }

        if (collisionSoundCooldown <= 0f) {
            collisionEventSeq++
            lastCollisionIntensity = shakeScale
            collisionSoundCooldown = 0.22f
        }
    }

    private fun stepCrashRollover(dt: Float, rawDt: Float) {
        collisionCameraShake = (collisionCameraShake * exp(-rawDt * 2.1).toFloat()).coerceAtLeast(0.18f)
        crashVelY -= 19.8f * dt
        val nextX = position.x + crashVelX * dt
        val nextY = position.y + crashVelY * dt
        val nextZ = position.z + crashVelZ * dt

        headingYawDeg += crashAngVelY * dt
        pitchDeg += crashAngVelX * dt
        rollDeg += crashAngVelZ * dt

        track.projectInto(nextX, nextZ, hintSampleIndex, playerProj)
        hintSampleIndex = playerProj.sampleIndex
        val ms = playerProj.sample
        crashLastProgress = playerProj.progress
        groundY = playerProj.groundY

        // Keep wreck inside outer barriers while bouncing wildly off guardrails
        var clampedX = nextX
        var clampedZ = nextZ
        val wallLimit = ms.halfWidth + 4.4f
        if (abs(playerProj.lateralOffset) > wallLimit) {
            val side = if (playerProj.lateralOffset > 0f) 1f else -1f
            val pen = abs(playerProj.lateralOffset) - wallLimit
            val nx = -ms.rightX * side
            val nz = -ms.rightZ * side
            clampedX += nx * (pen + 0.08f)
            clampedZ += nz * (pen + 0.08f)
            val vn = crashVelX * nx + crashVelZ * nz
            if (vn < 0f) {
                crashVelX -= 1.48f * vn * nx
                crashVelZ -= 1.48f * vn * nz
                crashVelX *= 0.78f
                crashVelZ *= 0.78f
                crashAngVelZ += -side * 120f
                scrapeIntensity = 1.0f
                scrapeWorldPos = Vec3(clampedX, nextY.coerceAtLeast(groundY + 0.4f), clampedZ)
                scrapeNormalX = nx
                scrapeNormalZ = nz
                scrapeTangentX = -nz
                scrapeTangentZ = nx
                combat.spawnDebrisBurst(scrapeWorldPos, crashVelX, crashVelZ, 6, 0.7f)
                crashBounceEventSeq++
            }
        }

        // Asphalt chassis/roof bounce with sparks, smoke & metallic slam!
        var finalY = nextY
        val chassisFloor = groundY + 0.42f
        if (finalY < chassisFloor) {
            finalY = chassisFloor
            if (crashVelY < -2.4f) {
                val impact = (-crashVelY / 14f).coerceIn(0.35f, 1.0f)
                crashVelY = -crashVelY * 0.42f
                crashVelX *= 0.76f
                crashVelZ *= 0.76f
                crashAngVelX *= 0.68f
                crashAngVelZ *= 0.72f
                crashAngVelY *= 0.75f
                crashBounceCount++
                collisionCameraShake = maxOf(collisionCameraShake, impact)
                scrapeIntensity = 1.0f
                scrapeWorldPos = Vec3(clampedX, groundY + 0.25f, clampedZ)
                scrapeNormalX = 0f
                scrapeNormalZ = 1f
                scrapeTangentX = if (abs(crashVelX) > 0.1f) -crashVelX / (abs(crashVelX) + abs(crashVelZ)) else 0f
                scrapeTangentZ = if (abs(crashVelZ) > 0.1f) -crashVelZ / (abs(crashVelX) + abs(crashVelZ)) else -1f
                combat.spawnDebrisBurst(scrapeWorldPos, crashVelX, crashVelZ, 6, 0.60f)
                combat.spawnSmokeBurst(scrapeWorldPos, 3, includeFire = false)
                crashBounceEventSeq++
                collisionEventSeq++
                lastCollisionIntensity = impact * 0.72f
            } else {
                crashVelY = 0f
                crashVelX *= exp(-dt * 2.6).toFloat()
                crashVelZ *= exp(-dt * 2.6).toFloat()
                crashAngVelX *= exp(-dt * 3.2).toFloat()
                crashAngVelZ *= exp(-dt * 3.2).toFloat()
                crashAngVelY *= exp(-dt * 3.0).toFloat()
            }
        }

        position = Vec3(clampedX, finalY, clampedZ)
        velX = crashVelX
        velZ = crashVelZ
        speedMs = sqrt(crashVelX * crashVelX + crashVelZ * crashVelZ)
        forwardSpeedMs = speedMs
        // Emit subtle trailing gray smoke (fire only if vehicle was actually destroyed/exploded!)
        if (crashRealTimer < 1.1f && ((crashRealTimer * 18f).toInt() != ((crashRealTimer - rawDt) * 18f).toInt())) {
            combat.spawnSmokeBurst(position, 1, includeFire = playerHealth <= 0f && crashRealTimer < 0.45f)
        }
    }

    private fun completeCrashRespawn() {
        isCrashing = false
        crashRealTimer = 0f
        crashReason = ""
        timeScale = 1.0f
        lastScaledDt = 1f / 60f

        track.sampleInto(crashLastProgress, rivalSample)
        val ms = rivalSample
        val recYawDeg = atan2(ms.fwdX, ms.fwdZ) * RAD_TO_DEG
        val recSpeed = (maxSpeedMs * 0.42f).coerceIn(32f, 42f)
        position = Vec3(ms.posX, ms.posY + 0.04f, ms.posZ)
        groundY = ms.posY
        headingYawDeg = recYawDeg
        pitchDeg = -asin(ms.fwdY.coerceIn(-0.35f, 0.35f)) * RAD_TO_DEG
        rollDeg = -ms.bankingRad * RAD_TO_DEG
        roadPitchDeg = pitchDeg
        roadBankDeg = rollDeg
        velX = ms.fwdX * recSpeed
        velZ = ms.fwdZ * recSpeed
        forwardSpeedMs = recSpeed
        lateralSpeedMs = 0f
        speedMs = recSpeed
        omegaRad = 0f
        driftFactor = 0f
        driftDir = 0f
        driftHoldTimer = 0f
        trailBrakeMemory = 0f
        steerSmoothed = 0f
        suspY = 0f
        suspVelY = 0f
        suspPitchDeg = 0f
        suspPitchVel = 0f
        suspRollDeg = 0f
        suspRollVel = 0f
        airY = 0f
        airVelY = 0f
        airSpinYawDeg = 0f
        airSpinPitchDeg = 0f
        airSpinRollDeg = 0f
        oilSlipTimer = 0f
        playerHealth = 100f
        respawnGhostTimer = 2.6f
        savePrevPose()
        syncRenderPose(1f)
    }

    private fun stepCombatSystem(dt: Float) {
        combat.updateDebrisFloor(groundY)
        combat.step(
            dt = dt,
            combatEnabled = isCombatMode,
            isRaceStarted = isRaceStarted,
            isFinished = isFinished,
            playerPos = position,
            playerGroundY = groundY,
            playerYawDeg = headingYawDeg,
            playerProgress = lastProgress,
            playerLat = playerProj.lateralOffset,
            playerSpeedMs = speedMs,
            playerIntangible = isRespawnGhost || isCrashing,
            rivals = rivals,
            onPlayerFullNitro = {
                nitro = 1.0f
                nitroCooldown = 0f
            },
            onPlayerMineHit = { impactPos, spd ->
                playerHealth = (playerHealth - 38f).coerceAtLeast(0f)
                combat.events.damageFlash = 0.90f
                combat.events.explosionSeq++
                combat.events.explosionIntensity = 0.95f
                collisionCameraShake = 0.95f
                val launchVel = (3.8f + (spd / 70f) * 6.2f).coerceIn(3.8f, 9.8f)
                if (playerHealth <= 0f || spd >= 72f) {
                    val yawRad = headingYawDeg * DEG_TO_RAD
                    triggerDramaticCrash(
                        reason = if (playerHealth <= 0f) "DESTRUÍDO!" else "MINA!",
                        impactPos = impactPos,
                        normalX = -sin(yawRad) * 0.4f,
                        normalZ = -cos(yawRad) * 0.4f,
                        impactSpeed = spd * 0.50f,
                        impactAngleDeg = 70f,
                        frontAlign = -0.8f,
                        hitLX = if ((combat.events.explosionSeq % 2) == 0) 0.8f else -0.8f,
                        hitLZ = 0.7f,
                        isExplosive = true
                    )
                } else {
                    airVelY = maxOf(airVelY, launchVel)
                    airSpinPitchDeg = -22f
                    airSpinRollDeg = (if ((combat.events.explosionSeq % 2) == 0) 1f else -1f) * 26f
                    airSpinYawDeg = (if ((combat.events.explosionSeq % 2) == 0) 1f else -1f) * 32f
                    velX *= 0.76f
                    velZ *= 0.76f
                    combat.showToast("MINA! -38%", 1.4f)
                }
            },
            onPlayerOilHit = {
                oilSlipTimer = 3.4f
                combat.events.damageFlash = maxOf(combat.events.damageFlash, 0.25f)
                collisionCameraShake = maxOf(collisionCameraShake, 0.28f)
            },
            onPlayerBoltHit = { impactPos ->
                playerHealth = (playerHealth - 30f).coerceAtLeast(0f)
                combat.events.damageFlash = 0.80f
                combat.events.explosionSeq++
                combat.events.explosionIntensity = 0.80f
                collisionCameraShake = 0.80f
                if (playerHealth <= 0f) {
                    triggerDramaticCrash("DESTRUÍDO!", impactPos, 0f, -1f, 24f, 65f, -0.5f, 0.6f, 0.5f, true)
                } else {
                    airVelY = maxOf(airVelY, 4.4f)
                    airSpinRollDeg = 18f
                    velX *= 0.68f
                    velZ *= 0.68f
                    combat.showToast("DESCARGA ATINGIU!", 1.4f)
                }
            },
            onPlayerBulletHit = { _ ->
                playerHealth = (playerHealth - 12f).coerceAtLeast(0f)
                combat.events.damageFlash = maxOf(combat.events.damageFlash, 0.38f)
                collisionCameraShake = maxOf(collisionCameraShake, 0.42f)
                // Visibly destabilize the car on gunshot hit!
                val sideKick = if ((combat.events.gunshotSeq % 2) == 0) 1f else -1f
                omegaRad += sideKick * 1.35f
                val yawRad = headingYawDeg * DEG_TO_RAD
                velX += cos(yawRad) * sideKick * 4.5f
                velZ -= sin(yawRad) * sideKick * 4.5f
                if (playerHealth <= 0f) {
                    triggerDramaticCrash("DESTRUÍDO!", position, 0f, -1f, 18f, 55f, -0.4f, -0.5f, 0.4f, true)
                }
            },
            onPlayerShellshockHit = { pushX, pushZ ->
                playerHealth = (playerHealth - 30f).coerceAtLeast(0f)
                combat.events.damageFlash = maxOf(combat.events.damageFlash, 0.78f)
                collisionCameraShake = maxOf(collisionCameraShake, 0.90f)
                velX += pushX
                velZ += pushZ
                airVelY = maxOf(airVelY, 4.4f)
                omegaRad += (if (pushX >= 0f) 1f else -1f) * 2.1f
                shockStunTimer = 0.48f
                combat.showToast("SHELLSHOCK!", 1.1f)
            },
            onRivalHit = { rival, damage, launchVelY, spinSec, hitPos, isExplosive, pushX, pushZ ->
                rival.health -= damage
                rival.airVelY = maxOf(rival.airVelY, launchVelY)
                rival.velX += pushX
                rival.velZ += pushZ
                rival.wobbleTimer = maxOf(rival.wobbleTimer, spinSec)
                if (isExplosive) {
                    rival.spinTimer = maxOf(rival.spinTimer, spinSec * 0.85f)
                    rival.flipRollDeg = 180f * (if (damage > 36f) 2f else 1f)
                    rival.flipPitchDeg = if (damage > 36f) 140f else 42f
                } else {
                    // Gunshot / Shellshock destabilizes rival laterally with realistic yaw whip!
                    val sideSign = if ((rival.wobbleTimer * 10f).toInt() % 2 == 0) 1f else -1f
                    rival.omegaRad += sideSign * (if (damage > 25f) 3.4f else 1.9f)
                }
                if (rival.health <= 0f) {
                    combat.spawnExplosion(ExplosionKind.FIREBALL, hitPos, 8.2f, 0.72f)
                    combat.spawnDebrisBurst(hitPos, rival.velX * 0.3f, rival.velZ * 0.3f, 18, 1.15f)
                    combat.spawnSmokeBurst(hitPos, 12, includeFire = true)
                    rival.health = 100f
                    rival.respawnTimer = 2.4f
                    rival.velX *= 0.25f
                    rival.velZ *= 0.25f
                    rival.speedMs = 12f
                    combat.showToast("NOCAUTE!", 1.5f)
                }
            },
            onRivalOilHit = { rival ->
                rival.oilSlipTimer = 3.2f
                rival.wobbleTimer = maxOf(rival.wobbleTimer, 2.2f)
                rival.omegaRad += 2.6f
                rival.velX *= 0.68f
                rival.velZ *= 0.68f
            }
        )
    }

    private fun updateRivals(dt: Float) {
        val suspDamp = (1f - exp(-dt * 9.5)).toFloat()
        val lookSample = rivalSample
        val proj = MutableTrackProjection()
        val baseTopSpeed = 76f
        val safeEdgeMargin = 2.6f // Keeps AI wheels cleanly ON the asphalt, never wandering off-track!

        // Precompute player track progress for fair competitive pacing
        val playerProgTotal = playerTotalProgress

        for (rIdx in rivals.indices) {
            val rival = rivals[rIdx]
            val diff = rival.difficulty.coerceIn(0.68f, 0.98f)

            if (rival.respawnTimer > 0f) {
                rival.respawnTimer = (rival.respawnTimer - dt).coerceAtLeast(0f)
                if (rival.respawnTimer == 0f) {
                    track.sampleInto(rival.progress, lookSample)
                    val recLane = rival.targetLane.coerceIn(-lookSample.halfWidth + 3.2f, lookSample.halfWidth - 3.2f)
                    val recYaw = atan2(lookSample.fwdX, lookSample.fwdZ) * RAD_TO_DEG
                    val recSpeed = 34f
                    rival.position = Vec3(
                        lookSample.posX + lookSample.rightX * recLane,
                        lookSample.posY + 0.03f,
                        lookSample.posZ + lookSample.rightZ * recLane
                    )
                    rival.headingYawDeg = recYaw
                    rival.yawDeg = recYaw
                    rival.velX = lookSample.fwdX * recSpeed
                    rival.velZ = lookSample.fwdZ * recSpeed
                    rival.speedMs = recSpeed
                    rival.omegaRad = 0f
                    rival.steerSmoothed = 0f
                    rival.health = 100f
                    rival.airY = 0f
                    rival.airVelY = 0f
                    rival.flipPitchDeg = 0f
                    rival.flipRollDeg = 0f
                    rival.spinAngleDeg = 0f
                    rival.wobbleTimer = 0f
                }
                continue
            }
            if (rival.oilSlipTimer > 0f) rival.oilSlipTimer = (rival.oilSlipTimer - dt).coerceAtLeast(0f)
            if (rival.wobbleTimer > 0f) {
                rival.wobbleTimer = (rival.wobbleTimer - dt).coerceAtLeast(0f)
                rival.wobblePhase += dt * 13.5f
            }
            if (rival.spinTimer > 0f) {
                rival.spinTimer = (rival.spinTimer - dt).coerceAtLeast(0f)
                rival.spinAngleDeg = (rival.spinAngleDeg + dt * 260f) % 360f
            } else {
                rival.spinAngleDeg *= exp(-dt * 6.5).toFloat()
            }

            // Subtle, realistic human-like driver imperfections (ALWAYS kept strictly inside the asphalt!)
            if (rival.mistakeTimer > 0f) {
                rival.mistakeTimer = (rival.mistakeTimer - dt).coerceAtLeast(0f)
                if (rival.mistakeTimer == 0f) {
                    rival.mistakeLatBias = 0f
                    rival.mistakeThrottleScale = 1f
                }
            } else {
                rival.mistakeCooldown -= dt
                if (rival.mistakeCooldown <= 0f) {
                    val errorChance = (1.0f - diff) * 0.90f
                    rival.mistakeCooldown = 7.5f + rIdx * 2.6f
                    if (((rival.progress * 1000f).toInt() + rIdx * 37) % 100 < (errorChance * 100f).toInt()) {
                        val sgn = if (((rival.lap + rIdx) % 2) == 0) 1f else -1f
                        rival.mistakeLatBias = sgn * (0.8f + (1f - diff) * 1.4f) // Max ~1.2m wobble, never off-road!
                        rival.mistakeThrottleScale = 0.88f + diff * 0.10f
                        rival.mistakeTimer = 0.85f + (1f - diff) * 0.9f
                    }
                }
            }

            // 1. Project current position onto track spline
            track.projectInto(rival.position.x, rival.position.z, rival.hintSampleIdx, proj)
            rival.hintSampleIdx = proj.sampleIndex
            val ms = proj.sample
            val prevProg = rival.progress
            rival.progress = proj.progress
            if (prevProg > 0.85f && proj.progress < 0.15f) rival.lap += 1
            rival.lateralOffset = proj.lateralOffset
            rival.groundY = proj.groundY

            val speedNow = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)
            val usableHalfW = (ms.halfWidth - safeEdgeMargin).coerceAtLeast(4.5f)

            // 2. Predictive multi-point curvature scan (12m..128m ahead) so AI brakes BEFORE corners like a real pilot!
            var maxCurvAhead = abs(ms.curvature)
            var peakSignedCurv = ms.curvature
            var safeCornerSpeed = baseTopSpeed * 1.25f
            val invTrackLen = 1f / track.totalLength.coerceAtLeast(100f)
            val sampleOffsets = floatArrayOf(14f, 28f, 44f, 64f, 88f, 118f)
            for (sIdx in sampleOffsets.indices) {
                val distAhead = sampleOffsets[sIdx]
                val pAhead = (proj.progress + distAhead * invTrackLen) % 1f
                track.sampleInto(pAhead, lookSample)
                val sc = lookSample.curvature
                val ac = abs(sc)
                if (ac > maxCurvAhead) {
                    maxCurvAhead = ac
                    peakSignedCurv = sc
                }
                // Estimate real corner radius R ≈ segmentLength(6.7m) / |curvature|
                if (ac > 0.015f) {
                    val radius = (6.7f / ac).coerceIn(18f, 450f)
                    val latGripMs2 = 22f + diff * 12f // Realistic high-downforce supercar cornering limit
                    val vCorner = sqrt(latGripMs2 * radius)
                    // Account for braking distance ahead: vAllowed = sqrt(vCorner² + 2 * aBrake * distAhead)
                    val decelAllow = 12.5f + diff * 4.5f
                    val entryAllowance = sqrt(vCorner * vCorner + 2f * decelAllow * (distAhead - 8f).coerceAtLeast(0f))
                    if (entryAllowance < safeCornerSpeed) {
                        safeCornerSpeed = entryAllowance
                    }
                }
            }

            // 3. Optimal Out -> Apex -> Out racing line (strictly clamped INSIDE the painted track!)
            val apexFactor = (abs(peakSignedCurv) / 0.08f).coerceIn(0f, 1f)
            // Note: InterlagosTrack curvature > 0 curves RIGHT/LEFT? Check: crossY = vIn.z*vOut.x - vIn.x*vOut.z;
            // kerbLeft = curvature > 0.011f -> positive curvature curves LEFT (-right), negative curves RIGHT (+right)!
            val apexSide = if (peakSignedCurv > 0.008f) -1f else if (peakSignedCurv < -0.008f) 1f else 0f
            var desiredLane = if (apexFactor > 0.25f) {
                apexSide * usableHalfW * 0.62f * apexFactor + rival.targetLane * 0.25f
            } else {
                rival.targetLane
            } + rival.mistakeLatBias

            // 4. Smart Overtaking & Traffic Avoidance (player + other AI rivals ahead)
            val myTotalProg = (rival.lap - 1) + rival.progress
            for (oIdx in rivals.indices) {
                if (oIdx == rIdx) continue
                val other = rivals[oIdx]
                if (other.respawnTimer > 0f) continue
                val dAlong = ((other.progress - rival.progress + 1.5f) % 1f - 0.5f) * track.totalLength
                if (dAlong in 1.5f..28f) {
                    val latDiff = other.lateralOffset - desiredLane
                    if (abs(latDiff) < 3.4f) {
                        val passDir = if (other.lateralOffset > 0f) -1f else 1f
                        desiredLane = other.lateralOffset + passDir * 4.4f
                    }
                }
            }
            val dPlayer = ((lastProgress - rival.progress + 1.5f) % 1f - 0.5f) * track.totalLength
            if (dPlayer in 2.0f..26f && !isCrashing) {
                val latDiffP = playerProj.lateralOffset - desiredLane
                if (abs(latDiffP) < 3.5f) {
                    val passDir = if (playerProj.lateralOffset > 0f) -1f else 1f
                    desiredLane = playerProj.lateralOffset + passDir * 4.6f
                }
            }

            // 5. Smart Hazard Avoidance (dodges armed mines & oil slicks proportional to driver skill!)
            if (isCombatMode && diff > 0.72f) {
                for (h in combat.hazards) {
                    if (!h.active) continue
                    val dxH = h.position.x - rival.position.x
                    val dzH = h.position.z - rival.position.z
                    val fwdDist = dxH * ms.fwdX + dzH * ms.fwdZ
                    if (fwdDist in 3.0f..44f) {
                        val hLat = (h.position.x - ms.posX) * ms.rightX + (h.position.z - ms.posZ) * ms.rightZ
                        if (abs(hLat - desiredLane) < 3.8f) {
                            val dodgeDir = if (hLat > 0f) -1f else 1f
                            desiredLane = hLat + dodgeDir * (4.4f + (diff - 0.7f) * 3.0f)
                        }
                    }
                }
            }

            // Hard asphalt clamp: AI racing target NEVER leaves the road surface!
            desiredLane = desiredLane.coerceIn(-usableHalfW, usableHalfW)

            // 6. Dynamic look-ahead steering using SAME right-handed coordinate frame as player!
            //    fwd=(sin(yaw), cos(yaw)), right=(-cos(yaw), sin(yaw)), +omega = RIGHT, dYaw = -omega * dt
            val lookAheadM = (13f + speedNow * 0.34f).coerceIn(13f, 34f)
            val lookProg = (proj.progress + lookAheadM * invTrackLen) % 1f
            track.sampleInto(lookProg, lookSample)
            val aimLane = desiredLane.coerceIn(-(lookSample.halfWidth - safeEdgeMargin), lookSample.halfWidth - safeEdgeMargin)
            val aimX = lookSample.posX + lookSample.rightX * aimLane
            val aimZ = lookSample.posZ + lookSample.rightZ * aimLane

            val yawRad = rival.headingYawDeg * DEG_TO_RAD
            val fwdX = sin(yawRad)
            val fwdZ = cos(yawRad)
            val rightX = -cos(yawRad) // Matches player & InterlagosTrack!
            val rightZ = sin(yawRad)

            // Dot product toward aim point yields EXACT signed steering error (+ = aim is RIGHT, - = aim is LEFT!)
            val toAimX = aimX - rival.position.x
            val toAimZ = aimZ - rival.position.z
            val toAimLen = sqrt(toAimX * toAimX + toAimZ * toAimZ).coerceAtLeast(0.1f)
            val aimDotRight = (toAimX * rightX + toAimZ * rightZ) / toAimLen
            val aimDotFwd = (toAimX * fwdX + toAimZ * fwdZ) / toAimLen
            val safeRight = if (aimDotFwd < 0f && abs(aimDotRight) < 0.15f) 1f else aimDotRight
            val headingErrRad = atan2(safeRight, aimDotFwd.coerceAtLeast(0.05f))

            // Emergency centering recovery if pushed near/outside painted edge by a blast or bump
            val edgeExcess = (abs(rival.lateralOffset) - (ms.halfWidth - 2.0f)).coerceAtLeast(0f)
            val trackKeepSteer = if (edgeExcess > 0f) -sign(rival.lateralOffset) * (edgeExcess * 0.38f).coerceAtMost(0.95f) else 0f
            val wobbleSteer = if (rival.wobbleTimer > 0f) sin(rival.wobblePhase) * 0.38f else 0f
            val rawTargetSteer = (headingErrRad * 2.15f + trackKeepSteer + wobbleSteer).coerceIn(-1f, 1f)
            rival.steerSmoothed += (rawTargetSteer - rival.steerSmoothed) * (1f - exp(-dt * 10.5).toFloat())

            // 7. Real racing speed target + subtle rubber-banding (never stalls, never teleports!)
            val gapToPlayer = (playerProgTotal - myTotalProg) * track.totalLength
            val rubberBand = when {
                !isRaceStarted -> 0f
                gapToPlayer > 85f -> (1.0f + ((gapToPlayer - 85f) / 360f).coerceAtMost(0.11f))
                gapToPlayer < -110f -> (1.0f - ((-gapToPlayer - 110f) / 420f).coerceAtMost(0.10f))
                else -> 1.0f
            }
            val oilFactor = if (rival.oilSlipTimer > 0f) 0.56f else 1.0f
            val wobbleFactor = if (rival.wobbleTimer > 0f) 0.85f else 1.0f
            val offTrackSpeedCap = if (abs(rival.lateralOffset) > ms.halfWidth) 0.72f else 1.0f
            val maxCruise = baseTopSpeed * rival.baseSpeedFactor * rubberBand
            val desiredSpeed = minOf(maxCruise, safeCornerSpeed) * oilFactor * wobbleFactor * offTrackSpeedCap * rival.mistakeThrottleScale
            val targetSpeedClamped = desiredSpeed.coerceIn(18f, 84f)

            val speedDiff = targetSpeedClamped - speedNow
            val accelCmd = if (speedDiff > 0.4f) (speedDiff / 9f).coerceIn(0f, 1f) else 0f
            val brakeCmd = if (speedDiff < -2.4f) ((-speedDiff - 2.4f) / 11f).coerceIn(0f, 1f) else 0f
            rival.isBraking = brakeCmd > 0.18f

            var fwdSpeed = rival.velX * fwdX + rival.velZ * fwdZ
            var latSpeed = rival.velX * rightX + rival.velZ * rightZ

            // Engine thrust, braking, slope & drag
            val accelMs2 = (12.8f + diff * 4.6f) * (if (fwdSpeed < 22f) 1.18f else 1.0f)
            fwdSpeed += (accelCmd * accelMs2 - brakeCmd * 16.5f) * dt
            fwdSpeed += -ms.fwdY * 9.5f * dt
            fwdSpeed -= 0.0012f * fwdSpeed * abs(fwdSpeed) * dt
            if (isRaceStarted && fwdSpeed < 4.0f) {
                // Anti-stall launch push so no AI car ever gets stuck standing still!
                fwdSpeed += 8.5f * dt
            }
            fwdSpeed = fwdSpeed.coerceIn(0f, 86f)

            // Crisp lateral tire grip (with slight realistic slip in hard corners & loose slide on oil!)
            val isHardCornering = abs(rival.steerSmoothed) > 0.55f && speedNow > 32f && maxCurvAhead > 0.04f
            val latGrip = when {
                rival.oilSlipTimer > 0f -> 1.5f
                rival.wobbleTimer > 0f -> 3.6f
                isHardCornering -> 6.8f + diff * 1.4f
                else -> 14.5f + diff * 2.5f
            }
            latSpeed *= exp(-dt * latGrip).toFloat()

            // Unified RIGHT-handed angular velocity (+omega = RIGHT -> headingYawDeg DECREASES!)
            val maxYawRate = (2.25f / (1f + speedNow * 0.024f)).coerceIn(0.68f, 2.05f) * (1.0f + diff * 0.12f)
            val lowSpdRamp = (speedNow / 5.5f).coerceIn(0.25f, 1f)
            val steerTurn = rival.steerSmoothed * maxYawRate * lowSpdRamp
            rival.omegaRad += (steerTurn - rival.omegaRad) * (1f - exp(-dt * 11.0).toFloat())
            val dYawRad = -rival.omegaRad * dt
            rival.headingYawDeg = wrapAngleDeg(rival.headingYawDeg + dYawRad * RAD_TO_DEG)

            val newYawRad = rival.headingYawDeg * DEG_TO_RAD
            val nfX = sin(newYawRad)
            val nfZ = cos(newYawRad)
            val nrX = -cos(newYawRad)
            val nrZ = sin(newYawRad)
            rival.velX = nfX * fwdSpeed + nrX * latSpeed
            rival.velZ = nfZ * fwdSpeed + nrZ * latSpeed
            rival.speedMs = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)

            // Integrate world position smoothly
            var nextX = rival.position.x + rival.velX * dt
            var nextZ = rival.position.z + rival.velZ * dt

            // Strict track-keeping wall guard: keeps AI cleanly off barriers AND re-aligns nose if shoved into wall!
            val wallDist = ms.halfWidth + 2.4f
            val nextProjLat = (nextX - ms.posX) * ms.rightX + (nextZ - ms.posZ) * ms.rightZ
            if (abs(nextProjLat) > wallDist) {
                val side = if (nextProjLat > 0f) 1f else -1f
                val pen = abs(nextProjLat) - wallDist
                nextX -= ms.rightX * side * pen
                nextZ -= ms.rightZ * side * pen
                val vn = rival.velX * (-ms.rightX * side) + rival.velZ * (-ms.rightZ * side)
                if (vn < 0f) {
                    rival.velX -= 1.05f * vn * (-ms.rightX * side)
                    rival.velZ -= 1.05f * vn * (-ms.rightZ * side)
                }
                // Gently turn nose back parallel to track tangent so AI NEVER gets pinned against a guardrail!
                val trackYaw = atan2(ms.fwdX, ms.fwdZ) * RAD_TO_DEG
                rival.headingYawDeg += wrapAngleDeg(trackYaw - rival.headingYawDeg) * (dt * 6.5f).coerceAtMost(0.45f)
                rival.omegaRad *= 0.4f
                rival.speedMs = maxOf(rival.speedMs, 14f)
            }

            // Re-sync forward progress smoothly & handle vertical blast hops
            if (rival.airY > 0.001f || rival.airVelY > 0.05f) {
                rival.airVelY -= 19.5f * dt
                rival.airY += rival.airVelY * dt
                rival.flipRollDeg *= exp(-dt * 1.1).toFloat()
                rival.flipPitchDeg *= exp(-dt * 1.1).toFloat()
                if (rival.airY <= 0f) {
                    rival.airY = 0f
                    rival.airVelY = if (rival.airVelY < -3f) -rival.airVelY * 0.25f else 0f
                }
            } else {
                rival.flipRollDeg *= exp(-dt * 8.0).toFloat()
                rival.flipPitchDeg *= exp(-dt * 8.0).toFloat()
            }

            rival.position = Vec3(nextX, proj.groundY + 0.03f + rival.airY, nextZ)
            rival.yawDeg = rival.headingYawDeg + rival.spinAngleDeg
            rival.roadPitchDeg = -asin(ms.fwdY.coerceIn(-0.35f, 0.35f)) * RAD_TO_DEG
            rival.roadBankDeg = -ms.bankingRad * RAD_TO_DEG
            val bodyPitch = (if (rival.isBraking) 1.6f else if (accelCmd > 0.4f) -1.1f else 0f)
            val bodyRoll = -rival.omegaRad * (speedNow / 55f).coerceIn(0f, 1.3f) * 2.2f
            rival.pitchDeg += (rival.roadPitchDeg + bodyPitch + rival.flipPitchDeg - rival.pitchDeg) * suspDamp
            rival.rollDeg += (rival.roadBankDeg + bodyRoll + rival.flipRollDeg - rival.rollDeg) * suspDamp

            val targetSteerDeg = (-rival.steerSmoothed * 24f).coerceIn(-24f, 24f)
            rival.steerVisualDeg += (targetSteerDeg - rival.steerVisualDeg) * suspDamp
            val circ = (2.0 * PI * rival.carId.wheelRadius).toFloat()
            rival.wheelSpinDeg = (rival.wheelSpinDeg + (fwdSpeed / circ) * 360f * dt) % 360f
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

    fun buildHudSnapshot(
        cameraMode: RaceCameraMode,
        bagAnchorX: Float = 0.5f,
        bagAnchorY: Float = 0.72f,
        bagAnchorVisible: Boolean = false
    ): RaceHudSnapshot {
        val dots = ArrayList<MinimapCarDot>(rivals.size + 1)
        val rawBoard = ArrayList<LeaderboardEntry>(rivals.size + 1)
        for (r in rivals) {
            val (mx, my) = track.getMinimapCoord(r.position)
            dots.add(MinimapCarDot(mx, my, isPlayer = false))
            rawBoard.add(
                LeaderboardEntry(
                    rank = 0,
                    name = r.name,
                    isPlayer = false,
                    accentHex = r.paintHex,
                    totalProgress = (r.lap - 1) + r.progress
                )
            )
        }
        val (px, py) = track.getMinimapCoord(position)
        dots.add(MinimapCarDot(px, py, isPlayer = true))
        rawBoard.add(
            LeaderboardEntry(
                rank = 0,
                name = "VOCÊ",
                isPlayer = true,
                accentHex = 0xFFFF5E1A,
                totalProgress = playerTotalProgress
            )
        )
        rawBoard.sortByDescending { it.totalProgress }
        val sortedBoard = rawBoard.mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }
        val completionPct = ((playerTotalProgress / totalLaps.coerceAtLeast(1).toFloat()) * 100f)
            .toInt()
            .coerceIn(0, 100)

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
            steerVisual = steerSmoothed,
            playerHealth = playerHealth,
            bagSlots = combat.bagSlots.toList(),
            selectedBagSlot = combat.selectedSlotIndex,
            isCrashing = isCrashing,
            crashReason = crashReason,
            crashSlowMoFactor = timeScale,
            damageFlash = combat.events.damageFlash,
            collisionShake = collisionCameraShake,
            oilSlipActive = oilSlipTimer > 0f,
            incomingBoltWarning = isCombatMode && combat.events.incomingBoltWarning,
            lockedRivalDistM = if (isCombatMode && combat.events.lockedRivalIndex >= 0) combat.events.lockedRivalDist.toInt() else 0,
            combatToast = if (isCombatMode && combat.events.toastTimer > 0f) combat.events.lastToast else "",
            repairAuraActive = isCombatMode && repairAuraTimer > 0f,
            isCombatMode = isCombatMode,
            bagAnchorX = bagAnchorX,
            bagAnchorY = bagAnchorY,
            bagAnchorVisible = bagAnchorVisible && isCombatMode,
            raceCompletionPct = completionPct,
            leaderboard = sortedBoard
        )
    }

    private companion object {
        const val DEG_TO_RAD = (PI / 180.0).toFloat()
        const val RAD_TO_DEG = (180.0 / PI).toFloat()
    }
}
