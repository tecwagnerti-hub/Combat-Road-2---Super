package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import com.example.showroom.engine.model.TrackBiome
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
    val brake: Float = 0f,          // 0..1 normal grip brake (L2 / S / Down)
    val handbrake: Float = 0f,      // 0..1 smooth drift handbrake (B / Space)
    val autoThrottle: Boolean = true,
    val nitroRequested: Boolean = false,
    val nitroHeld: Boolean = false,
    val nitroHoldControl: Boolean = false,
    val inputSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO,
    val semiAutoAssist: Boolean = false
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
    var scarletEnergyTimer: Float = 0f,
    var blastRecoveryTimer: Float = 0f,
    var spinTimer: Float = 0f,
    var spinAngleDeg: Float = 0f,
    var flipPitchDeg: Float = 0f,
    var flipRollDeg: Float = 0f,
    var flipAngVelPitchDeg: Float = 0f,
    var flipAngVelRollDeg: Float = 0f,
    var respawnTimer: Float = 0f,
    var velX: Float = 0f,
    var velZ: Float = 0f,
    var headingYawDeg: Float = 0f,
    var omegaRad: Float = 0f,
    var steerSmoothed: Float = 0f,
    var isBraking: Boolean = false,
    var isDrifting: Boolean = false,
    var slipAngleDeg: Float = 0f,
    var wobbleTimer: Float = 0f,
    var wobblePhase: Float = 0f,
    var mistakeCooldown: Float = 4.5f,
    var mistakeTimer: Float = 0f,
    var mistakeLatBias: Float = 0f,
    var mistakeThrottleScale: Float = 1f,
    var hintSampleIdx: Int = -1,
    val difficulty: Float = 0.95f,
    var plannedLane: Float = 0f,
    // Smooth frame-to-frame interpolation snapshot (eliminates AI jitter/stutter!)
    var prevPosition: Vec3 = Vec3.ZERO,
    var prevYawDeg: Float = 0f,
    var prevPitchDeg: Float = 0f,
    var prevRollDeg: Float = 0f,
    // Racecraft ("malandragem") & overtake hysteresis state
    var laneCommitTimer: Float = 0f,
    var committedPassSide: Int = 0,
    var defenseTimer: Float = 0f,
    var defenseLane: Float = 0f,
    var collisionYieldTimer: Float = 0f,
    var collisionDodgeBias: Float = 0f,
    var collisionStuckTimer: Float = 0f,
    var nitroCharge: Float = 0f,
    var nitroActiveTimer: Float = 0f,
    var boostPadCooldown: Float = 0f,
    // Full 3D orthonormal track basis for Suzuka bridge & Silverstone 360° vertical loop
    var trackFwdX: Float = 0f, var trackFwdY: Float = 0f, var trackFwdZ: Float = 1f,
    var trackRightX: Float = 1f, var trackRightY: Float = 0f, var trackRightZ: Float = 0f,
    var trackUpX: Float = 0f, var trackUpY: Float = 1f, var trackUpZ: Float = 0f,
    var isOnLoop: Boolean = false,
    val pilotProfile: AiPilotProfile? = null,
    var loopExitGraceTimer: Float = 0f,
    var nitroCooldownTimer: Float = 0f,
    var relProgress: Float = 0f,
    var passedHalfway: Boolean = false,
    var hasFinished: Boolean = false,
    var finishOrder: Int = 0,
    var finishTotalProgress: Float = 0f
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
    val bagScale: Float = 1f,
    val bagRollDeg: Float = 0f,
    val raceCompletionPct: Int = 0,
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    // Post-race technical telemetry
    val totalRaceTimeMs: Long = 0L,
    val carCollisionsCount: Int = 0,
    val wallHitsCount: Int = 0,
    val powerUpsCollectedCount: Int = 0,
    val powerUpHitsDealtCount: Int = 0,
    val powerUpHitsTakenCount: Int = 0,
    val semiAutoActive: Boolean = false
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
    val raceMode: RaceMode = RaceMode.CIRCUIT,
    val aiDifficulty: AiDifficulty = AiDifficulty.PROFISSIONAL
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
    var scarletEnergyTimer: Float = 0f
        private set
    var blastRecoveryTimer: Float = 0f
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
    private var airAngVelYawDeg: Float = 0f
    private var airAngVelPitchDeg: Float = 0f
    private var airAngVelRollDeg: Float = 0f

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
    var wheelspinIntensity: Float = 0f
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

    // Full 3D track basis for player rendering & camera inside Silverstone's 360° vertical loop
    var isPlayerOnLoop: Boolean = false
        private set
    var isPlayerInTunnel: Boolean = false
        private set
    var playerTrackFwdX: Float = 0f
        private set
    var playerTrackFwdY: Float = 0f
        private set
    var playerTrackFwdZ: Float = 1f
        private set
    var playerTrackRightX: Float = 1f
        private set
    var playerTrackRightY: Float = 0f
        private set
    var playerTrackRightZ: Float = 0f
        private set
    var playerTrackUpX: Float = 0f
        private set
    var playerTrackUpY: Float = 1f
        private set
    var playerTrackUpZ: Float = 0f
        private set
    private var boostPadCooldown: Float = 0f
    private var boostPadBurstTimer: Float = 0f
    var renderAlpha: Float = 1f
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
    private var impactSlideTimer: Float = 0f
    private var impactSlideSeverity: Float = 0f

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
        SpoilerStyle.SWAN_NECK -> 0.24f
        SpoilerStyle.TIME_ATTACK -> 0.28f
        SpoilerStyle.WHALE_TAIL -> 0.14f
        SpoilerStyle.LOW_CARBON_BLADE -> 0.16f
        SpoilerStyle.TWIN_PLANE_GT -> 0.26f
    }
    private val maxSpeedMs: Float = playerCarId.topSpeedKmh / 3.6f
    private val airDensity: Float = 1.225f
    private val drivetrainEff: Float = 0.87f
    private val rollingCoeff: Float = 0.015f
    private val peakPowerW: Float = playerCarId.horsepower * 745.7f
    private val maxBrakeDecelMs2: Float = 13.8f
    private val baseMaxLatAccelMs2: Float = (14.4f + gripScore * 4.2f)

    // Calibrate real CdA directly from car's horsepower & topSpeedKmh so top speed emerges physically!
    private val aeroCdA: Float = run {
        val availForceAtVmax = (peakPowerW * drivetrainEff / maxSpeedMs - rollingCoeff * massKg * gravity).coerceAtLeast(350f)
        (availForceAtVmax / (0.5f * airDensity * maxSpeedMs * maxSpeedMs)).coerceIn(0.46f, 1.35f)
    }

    // Real 6-speed ratios + car-calibrated final drive so 6th gear reaches redline right around maxSpeedMs
    private val gearRatios = floatArrayOf(3.26f, 2.18f, 1.58f, 1.22f, 0.98f, 0.82f)
    private val maxRpm = 8400f
    private val idleRpm = 1400f
    private val finalDrive: Float = run {
        val wheelOmegaAtVmax = (maxSpeedMs * 1.03f) / wheelRadius
        val maxEngineRadS = maxRpm * (2f * PI.toFloat()) / 60f
        (maxEngineRadS / (wheelOmegaAtVmax * gearRatios.last())).coerceIn(2.65f, 4.95f)
    }
    private val peakTorqueNm: Float = run {
        val peakPowerRadS = maxRpm * 0.84f * (2f * PI.toFloat()) / 60f
        (peakPowerW / peakPowerRadS) * 1.14f
    }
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
    private var lastRelProgress: Float = 0f
    private var passedHalfway: Boolean = false
    private var playerTotalProgress: Float = 0f
    private var finishSequenceCounter: Int = 0
    private var playerFinishOrder: Int = 0
    private var playerFinishTotalProgress: Float = 0f
    private var finalFinishRank: Int = 0
    private var countdownTimer: Float = 0f
    var countdownLights: Int = 5
        private set
    var isRaceStarted: Boolean = false
        private set
    private var currentLapTimeMs: Long = 0L
    private var bestLapTimeMs: Long? = null
    private var activeDriftPoints: Float = 0f
    private var totalDriftScore: Int = 0
    private var totalRaceTimeMs: Long = 0L
    private var carCollisionsCount: Int = 0
    private var wallHitsCount: Int = 0
    private var currentSectorName: String = "LARGADA / CHEGADA"
    private var currentInputSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO
    private var currentAutoThrottle: Boolean = true
    private var nitroCooldown: Float = 0f
    private var raceElapsedSec: Float = 0f

    private var loopExitGraceTimer: Float = 0f

    private val aiController = RaceAiController(track, aiDifficulty)
    private val semiAssistTarget = RaceAiController.SemiAssistTarget()
    private var semiAssistSteerSmoothed: Float = 0f
    private var semiAssistActive: Boolean = false

    // 11 unique AI rivals (excluding playerCarId) so all 12 racers drive 12 distinct cars from 12 countries!
    val rivals: List<AiRivalState> = AiPilotRoster.buildGridRivals(playerCarId)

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
        impactSlideTimer = 0f
        impactSlideSeverity = 0f
        collisionCameraShake = 0f
        collisionSoundCooldown = 0f
        scrapeIntensity = 0f
        scratchFL = 0f
        scratchFR = 0f
        scratchRL = 0f
        scratchRR = 0f
        wheelSpinDeg = 0f
        nitro = 0f
        nitroActive = false
        nitroCooldown = 0f
        raceElapsedSec = 0f
        boostPadCooldown = 0f
        boostPadBurstTimer = 0f
        isPlayerOnLoop = false
        isPlayerInTunnel = false
        loopExitGraceTimer = 0f
        playerHealth = 100f
        oilSlipTimer = 0f
        repairAuraTimer = 0f
        shockStunTimer = 0f
        scarletEnergyTimer = 0f
        blastRecoveryTimer = 0f
        airY = 0f
        airVelY = 0f
        airSpinYawDeg = 0f
        airSpinPitchDeg = 0f
        airSpinRollDeg = 0f
        airAngVelYawDeg = 0f
        airAngVelPitchDeg = 0f
        airAngVelRollDeg = 0f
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
        finishSequenceCounter = 0
        playerFinishOrder = 0
        playerFinishTotalProgress = 0f
        finalFinishRank = 0
        currentLapTimeMs = 0L
        bestLapTimeMs = null
        totalRaceTimeMs = 0L
        carCollisionsCount = 0
        wallHitsCount = 0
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
        lastRelProgress = track.relativeProgress(proj.progress)
        crashLastProgress = proj.progress
        playerTotalProgress = computeLiveTotalProgress(1, lastRelProgress, false)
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
            rival.scarletEnergyTimer = 0f
            rival.blastRecoveryTimer = 0f
            rival.spinTimer = 0f
            rival.spinAngleDeg = 0f
            rival.flipPitchDeg = 0f
            rival.flipRollDeg = 0f
            rival.flipAngVelPitchDeg = 0f
            rival.flipAngVelRollDeg = 0f
            rival.respawnTimer = 0f
            rival.velX = 0f
            rival.velZ = 0f
            rival.headingYawDeg = rYaw
            rival.omegaRad = 0f
            rival.steerSmoothed = 0f
            rival.isBraking = false
            rival.wobbleTimer = 0f
            rival.wobblePhase = 0f
            rival.mistakeCooldown = 3.2f + ((rival.pilotProfile?.mistakePatternSeed ?: (idx * 17)) % 9) * 0.9f
            rival.mistakeTimer = 0f
            rival.mistakeLatBias = 0f
            rival.mistakeThrottleScale = 1f
            rival.hintSampleIdx = rProj.sampleIndex
            rival.plannedLane = rProj.lateralOffset
            rival.prevPosition = rPos
            rival.prevYawDeg = rYaw
            rival.prevPitchDeg = rival.pitchDeg
            rival.prevRollDeg = rival.rollDeg
            rival.laneCommitTimer = 0f
            rival.committedPassSide = 0
            rival.defenseTimer = 0f
            rival.defenseLane = 0f
            rival.nitroCharge = 0f
            rival.nitroActiveTimer = 0f
            rival.nitroCooldownTimer = idx * 0.35f
            rival.boostPadCooldown = 0f
            rival.isOnLoop = false
            rival.loopExitGraceTimer = 0f
            rival.relProgress = track.relativeProgress(rProj.progress)
            rival.passedHalfway = false
            rival.hasFinished = false
            rival.finishOrder = 0
            rival.finishTotalProgress = 0f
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
        if (nitroActive) {
            nitroActive = false
        } else if (nitro >= 0.12f && nitroCooldown <= 0f) {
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
        renderAlpha = alpha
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
        if (scarletEnergyTimer > 0f) scarletEnergyTimer = (scarletEnergyTimer - dt).coerceAtLeast(0f)
        if (blastRecoveryTimer > 0f) blastRecoveryTimer = (blastRecoveryTimer - dt).coerceAtLeast(0f)
        if (boostPadCooldown > 0f) boostPadCooldown = (boostPadCooldown - dt).coerceAtLeast(0f)
        if (boostPadBurstTimer > 0f) boostPadBurstTimer = (boostPadBurstTimer - dt).coerceAtLeast(0f)
        if (impactSlideTimer > 0f) {
            impactSlideTimer = (impactSlideTimer - dt).coerceAtLeast(0f)
            if (impactSlideTimer <= 0f) impactSlideSeverity = 0f
        }
        scrapeIntensity = (scrapeIntensity * exp(-dt * 14.0).toFloat()).coerceAtLeast(0f)

        // Starting lights countdown
        if (!isRaceStarted) {
            countdownTimer += dt
            countdownLights = (5 - (countdownTimer / 0.56f).toInt()).coerceIn(0, 5)
            currentRpm = idleRpm + 2600f * (0.5f + 0.5f * sin(countdownTimer * 14f))
            if (countdownLights == 0) isRaceStarted = true
            return
        }

        if (!isFinished) {
            currentLapTimeMs += (dt * 1000f).toLong()
            totalRaceTimeMs += (dt * 1000f).toLong()
            raceElapsedSec += dt
        }

        // --- 1. INPUT CONDITIONING (switches to AI autopilot automatically after finish line!) ---
        val brakeInput: Float
        val handbrakeInput: Float
        val throttleInput: Float
        val rawSteer: Float
        if (isFinished) {
            // Post-race AI autopilot: car continues smoothly down the track ignoring player input!
            track.projectInto(position.x, position.y, position.z, hintSampleIndex, playerProj)
            val lookProg = (playerProj.progress + 34f / track.totalLength.coerceAtLeast(100f)) % 1f
            track.sampleInto(lookProg, rivalSample)
            val dx = rivalSample.posX - position.x
            val dz = rivalSample.posZ - position.z
            val desiredYaw = atan2(dx, dz) * RAD_TO_DEG
            val yawErr = wrapAngleDeg(desiredYaw - headingYawDeg)
            rawSteer = (-yawErr / 26f).coerceIn(-0.85f, 0.85f)
            val aiCruiseSpd = 54f
            throttleInput = if (forwardSpeedMs < aiCruiseSpd) 0.72f else 0.16f
            brakeInput = if (forwardSpeedMs > aiCruiseSpd + 16f) 0.35f else 0f
            handbrakeInput = 0f
            nitroActive = false
        } else {
            val humanBrake = input.brake.coerceIn(0f, 1f)
            handbrakeInput = input.handbrake.coerceIn(0f, 1f)
            val humanSteer = input.steer.coerceIn(-1f, 1f)

            val semiEnabled = aiDifficulty == AiDifficulty.FACIL && input.semiAutoAssist && !isPlayerOnLoop
            semiAssistActive = semiEnabled
            if (semiEnabled) {
                aiController.computeSemiDriverAssist(
                    sampleIdx = hintSampleIndex,
                    progress = playerProj.progress,
                    posX = position.x,
                    posZ = position.z,
                    headingYawDeg = headingYawDeg,
                    speedMs = speedMs,
                    aLatMax = baseMaxLatAccelMs2 * track.theme.gripMultiplier,
                    out = semiAssistTarget
                )
                semiAssistSteerSmoothed += (semiAssistTarget.steer - semiAssistSteerSmoothed) * (1f - exp(-dt * 8.5).toFloat())
            } else {
                semiAssistTarget.steer = 0f
                semiAssistTarget.brake = 0f
                semiAssistSteerSmoothed = 0f
            }

            // STRICT HUMAN PRIORITY: steering/braking/nitro by player always overrides Semi-Condutor
            val humanSteering = abs(humanSteer) > 0.08f
            rawSteer = when {
                humanSteering -> humanSteer
                semiEnabled -> semiAssistSteerSmoothed.coerceIn(-0.55f, 0.55f)
                else -> 0f
            }

            val humanBraking = humanBrake > 0.08f || handbrakeInput > 0.08f
            val suppressAutoBrake = humanBraking || input.nitroRequested || input.nitroHeld || nitroActive
            brakeInput = when {
                humanBraking -> humanBrake
                semiEnabled && !suppressAutoBrake -> semiAssistTarget.brake.coerceIn(0f, 0.50f)
                else -> 0f
            }

            throttleInput = when {
                input.throttle > 0.05f -> input.throttle.coerceIn(0f, 1f)
                input.autoThrottle && brakeInput < 0.14f && handbrakeInput < 0.08f -> 1.0f
                semiEnabled && input.autoThrottle && handbrakeInput < 0.08f -> 0.25f
                else -> 0f
            }
        }
        isBraking = brakeInput > 0.12f || handbrakeInput > 0.12f

        // NFS: The Run weighty steering — crisp at low speed, deliberate & heavy at 220–330+ km/h!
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
        } else if (!isFinished && raceElapsedSec >= 15f) {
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

        // Track info beneath car (3D local projection handles Suzuka bridge & Silverstone 360° loop!)
        track.projectInto(position.x, position.y, position.z, hintSampleIndex, playerProj)
        hintSampleIndex = playerProj.sampleIndex
        var ms = playerProj.sample
        val halfW = ms.halfWidth
        val onKerb = !ms.isLoop && abs(playerProj.lateralOffset) in (halfW - 0.1f)..(halfW + 1.5f)
        isOffTrack = !ms.isLoop && abs(playerProj.lateralOffset) > halfW + 1.0f

        isPlayerOnLoop = ms.isLoop
        isPlayerInTunnel = ms.isTunnel
        playerTrackFwdX = ms.fwdX; playerTrackFwdY = ms.fwdY; playerTrackFwdZ = ms.fwdZ
        playerTrackRightX = ms.rightX; playerTrackRightY = ms.rightY; playerTrackRightZ = ms.rightZ
        playerTrackUpX = ms.upX; playerTrackUpY = ms.upY; playerTrackUpZ = ms.upZ

        // Silverstone Metro 360° Nitro Boost Pads!
        if (track.boostPads.isNotEmpty() && boostPadCooldown <= 0f) {
            for (pad in track.boostPads) {
                var dp = (playerProj.progress - pad.progress) % 1f
                if (dp > 0.5f) dp -= 1f
                if (dp < -0.5f) dp += 1f
                if (abs(dp) * track.totalLength <= pad.halfLength + 1.8f && abs(playerProj.lateralOffset - pad.lateralOffset) <= pad.halfWidth + 1.8f) {
                    if (raceElapsedSec >= 15f) {
                        nitro = (nitro + 0.50f).coerceAtMost(1f)
                        nitroActive = true
                    }
                    boostPadBurstTimer = 1.65f
                    boostPadCooldown = 0.85f
                    collisionCameraShake = maxOf(collisionCameraShake, 0.22f)
                    break
                }
            }
        }

        if (loopExitGraceTimer > 0f) {
            loopExitGraceTimer = (loopExitGraceTimer - dt).coerceAtLeast(0f)
        }

        // Dedicated analytical 360° vertical loop driving physics (Sonic / Sega All-Stars smooth high-speed flow!)
        if (ms.isLoop && !isFinished && loopExitGraceTimer <= 0f) {
            currentSectorName = ms.sectorName
            val prevProg = playerProj.progress
            val maxLoopLat = maxLoopLateralOffset(ms.halfWidth)
            var nextLat = (playerProj.lateralOffset + steerSmoothed * 17.5f * dt)
                .coerceIn(-maxLoopLat, maxLoopLat)
            val loopMinSpeed = maxOf(46f, minOf(speedMs, 64f))
            val loopAccel = if (boostPadBurstTimer > 0f || nitroActive) 34f else if (throttleInput > 0.1f) 24f else 10f
            var loopSpeed = (speedMs + loopAccel * dt).coerceIn(loopMinSpeed, maxSpeedMs * 1.15f)
            var nextProg = (prevProg + (loopSpeed * dt) / track.totalLength) % 1f

            // Solid player <-> rival collision inside the 360° loop using track-local (arcDist, lateralOffset)!
            if (!isRespawnGhost) {
                val loopLatMin = 2.28f
                val loopLongMin = 4.75f
                for (rival in rivals) {
                    if (rival.respawnTimer > 0f || !rival.isOnLoop) continue
                    var dProg = nextProg - rival.progress
                    if (dProg > 0.5f) dProg -= 1f
                    if (dProg < -0.5f) dProg += 1f
                    val dArc = dProg * track.totalLength
                    val dLat = nextLat - rival.lateralOffset
                    if (abs(dArc) < loopLongMin && abs(dLat) < loopLatMin) {
                        val penLat = loopLatMin - abs(dLat)
                        val penLong = loopLongMin - abs(dArc)
                        if (penLat <= penLong) {
                            val sgn = if (dLat >= 0f) 1f else -1f
                            nextLat = (nextLat + sgn * penLat * 0.62f).coerceIn(-maxLoopLat, maxLoopLat)
                            rival.lateralOffset = (rival.lateralOffset - sgn * penLat * 0.38f).coerceIn(-maxLoopLat, maxLoopLat)
                            rival.plannedLane = rival.lateralOffset
                            collisionCameraShake = maxOf(collisionCameraShake, 0.54f)
                            scrapeIntensity = maxOf(scrapeIntensity, 0.65f)
                            if (collisionSoundCooldown <= 0f) {
                                collisionEventSeq++
                                lastCollisionIntensity = 0.58f
                                collisionSoundCooldown = 0.18f
                            }
                        } else {
                            val sgn = if (dArc >= 0f) 1f else -1f
                            nextProg = (nextProg + (sgn * penLong * 0.55f) / track.totalLength + 1f) % 1f
                            if (sgn < 0f && loopSpeed > rival.speedMs) {
                                loopSpeed = maxOf(loopMinSpeed, loopSpeed - 3.5f)
                            }
                            collisionCameraShake = maxOf(collisionCameraShake, 0.48f)
                            if (collisionSoundCooldown <= 0f) {
                                collisionEventSeq++
                                lastCollisionIntensity = 0.52f
                                collisionSoundCooldown = 0.20f
                            }
                        }
                    }
                }
            }

            track.sampleInto(nextProg, rivalSample)
            val newSampleIdx = track.sampleIndexForProgress(nextProg)
            hintSampleIndex = newSampleIdx
            position = Vec3(
                rivalSample.posX + rivalSample.rightX * nextLat,
                rivalSample.posY + rivalSample.rightY * nextLat,
                rivalSample.posZ + rivalSample.rightZ * nextLat
            )
            groundY = position.y
            velX = rivalSample.fwdX * loopSpeed
            velZ = rivalSample.fwdZ * loopSpeed
            speedMs = loopSpeed
            forwardSpeedMs = loopSpeed
            lateralSpeedMs = steerSmoothed * 5.2f
            headingYawDeg = atan2(rivalSample.fwdX, rivalSample.fwdZ) * RAD_TO_DEG
            playerTrackFwdX = rivalSample.fwdX; playerTrackFwdY = rivalSample.fwdY; playerTrackFwdZ = rivalSample.fwdZ
            playerTrackRightX = rivalSample.rightX; playerTrackRightY = rivalSample.rightY; playerTrackRightZ = rivalSample.rightZ
            playerTrackUpX = rivalSample.upX; playerTrackUpY = rivalSample.upY; playerTrackUpZ = rivalSample.upZ
            steerVisualDeg = (-steerSmoothed * 18f)
            val circ = (2.0 * PI * wheelRadius).toFloat()
            wheelSpinDeg = (wheelSpinDeg + (loopSpeed / circ) * 360f * dt) % 360f
            currentRpm = (maxRpm * (0.82f + (loopSpeed / 120f).coerceIn(0f, 0.18f)))
            lastProgress = nextProg
            val nextRel = track.relativeProgress(nextProg)
            if (nextRel in 0.38f..0.68f) passedHalfway = true
            lastRelProgress = nextRel
            playerTotalProgress = if (isFinished) {
                playerFinishTotalProgress
            } else {
                computeLiveTotalProgress(lap, nextRel, passedHalfway)
            }

            // Clean exit handoff onto the exit deck with Sonic-style burst momentum!
            if (!rivalSample.isLoop) {
                isPlayerOnLoop = false
                loopExitGraceTimer = 0.85f
                groundY = rivalSample.posY
                roadPitchDeg = -asin(rivalSample.fwdY.coerceIn(-0.35f, 0.35f)) * RAD_TO_DEG
                roadBankDeg = -rivalSample.bankingRad * RAD_TO_DEG
                pitchDeg = roadPitchDeg
                rollDeg = roadBankDeg
                omegaRad = 0f
                driftFactor = 0f
                boostPadBurstTimer = maxOf(boostPadBurstTimer, 1.05f)
            }
            updateRivals(dt)
            return
        }

        // --- 3. SEPARATE NORMAL BRAKE (GRIP) VS HANDBRAKE (SNAPPY, CONTROLLABLE DRIFT) ---
        val absSteer = abs(steerSmoothed)
        val speedAbs = sqrt(vFwd * vFwd + vRight * vRight)
        if (handbrakeInput > 0.08f && vFwd > 9f) {
            trailBrakeMemory = 0.26f
        } else if (trailBrakeMemory > 0f) {
            trailBrakeMemory = (trailBrakeMemory - dt).coerceAtLeast(0f)
        }
        val onOil = oilSlipTimer > 0f
        val canDrift = vFwd > 10f && !isFinished && !onOil
        val steerSign = if (abs(steerSmoothed) > 0.05f) sign(steerSmoothed) else 0f
        val handbrakeHeld = handbrakeInput > 0.08f
        val steeringOpposite = driftFactor > 0.10f &&
            rawSteer != 0f &&
            driftDir != 0f &&
            sign(rawSteer) != driftDir

        // Responsive, rewarding drift: quick initiation, silky throttle-feathered hold, progressive grip recovery
        if (canDrift && handbrakeHeld && absSteer > 0.06f) {
            if (driftFactor < 0.18f && steerSign != 0f) {
                driftDir = steerSign
            } else if (abs(vRight) < vFwd * 0.12f && steerSign != 0f && steerSign != driftDir && absSteer > 0.28f) {
                driftDir = steerSign
            }
            driftHoldTimer = 0.52f
            val speedScale = (vFwd / 38f).coerceIn(0.88f, 1.30f)
            driftFactor = (driftFactor + dt * (6.4f * speedScale)).coerceAtMost(1f)
        } else if (canDrift && handbrakeHeld && driftFactor > 0.05f) {
            driftHoldTimer = 0.42f
            driftFactor = (driftFactor + dt * 3.0f).coerceAtMost(1f)
        } else if (canDrift && !steeringOpposite && throttleInput > 0.22f && absSteer > 0.10f && driftFactor > 0.20f && driftHoldTimer > 0f) {
            // Feathering analog throttle smoothly sustains the drift arc around sweeping bends!
            driftHoldTimer -= dt * (1.0f - (throttleInput * 0.42f))
            val sustainTarget = (0.42f + throttleInput * 0.42f).coerceIn(0.42f, 0.84f)
            driftFactor += (sustainTarget - driftFactor) * (dt * 1.6f).coerceAtMost(1f)
        } else {
            // Progressive grip recovery without harsh snap-back when exiting or counter-steering
            val wasDrifting = driftFactor > 0.40f
            val recoverRate = when {
                steeringOpposite -> 4.2f
                absSteer < 0.12f -> 3.6f
                else -> 2.7f
            }
            driftFactor = (driftFactor - dt * recoverRate).coerceAtLeast(0f)
            if (wasDrifting && driftFactor < 0.16f && throttleInput > 0.40f && vFwd > 18f) {
                exitBoostTimer = 0.52f
            }
            if (driftFactor < 0.04f) driftDir = 0f
        }

        // --- 4. LONGITUDINAL ACCELERATION, BRAKING, REVERSE & DOWNFORCE ---
        val speedRatio = (abs(vFwd) / maxSpeedMs).coerceIn(0f, 1.35f)
        val downforceFactor = 1f + wingGripBonus * (speedRatio * speedRatio).coerceAtMost(1.3f)

        // Slope gravity along car forward & right (exact local slope on asymmetric half-banked bowls!)
        val slopeSin = ms.fwdY.coerceIn(-0.22f, 0.22f)
        val isHalfBowl = ms.isHalfBowl
        val localBankRad = if (isHalfBowl) {
            InterlagosTrack.halfBowlSlopeRad(playerProj.lateralOffset, ms.halfWidth, ms.bankingRad)
        } else ms.bankingRad
        val bankSin = sin(localBankRad)
        val fwdSlopeAlign = fwdX * ms.fwdX + fwdZ * ms.fwdZ
        val rightSlopeAlign = rightX * ms.fwdX + rightZ * ms.fwdZ
        val fwdBankAlign = fwdX * ms.rightX + fwdZ * ms.rightZ
        val rightBankAlign = rightX * ms.rightX + rightZ * ms.rightZ

        val isSteepBank = abs(localBankRad) > 0.14f && !ms.isLoop
        val bankHighSpeedEase = if (isSteepBank) (1f - ((abs(vFwd) - 16f) / 36f).coerceIn(0f, 0.84f)) else 1f
        val effectiveBankSin = if (isSteepBank) bankSin * 0.48f * bankHighSpeedEase else bankSin
        val gravFwdAccel = -gravity * (slopeSin * fwdSlopeAlign + effectiveBankSin * fwdBankAlign)
        val gravRightAccel = -gravity * (slopeSin * rightSlopeAlign + effectiveBankSin * rightBankAlign)

        // 6-speed gearbox & RPM curve
        val wheelOmega = abs(vFwd) / wheelRadius
        val rawEngineRpm = (wheelOmega * gearRatios[currentGearIndex] * finalDrive * 60f / (2f * PI.toFloat()))
            .coerceIn(idleRpm, maxRpm + 250f)

        if (shiftCutTimer > 0f) {
            shiftCutTimer = (shiftCutTimer - dt).coerceAtLeast(0f)
        } else if (rawEngineRpm >= 8050f && currentGearIndex < gearRatios.lastIndex && vFwd > 7f) {
            currentGearIndex++
            shiftCutTimer = 0.085f
            shiftEventSeq++
        } else if (rawEngineRpm < 3900f && currentGearIndex > 0) {
            currentGearIndex--
        }
        currentRpm += (rawEngineRpm.coerceAtMost(maxRpm) - currentRpm) * (dt * 18f).coerceAtMost(1f)

        val rpmNorm = (currentRpm / maxRpm).coerceIn(0.16f, 1.0f)
        // Realistic engine torque curve: builds smoothly off idle, broad mid-range plateau, slight roll-off near redline
        val torqueCurve = when {
            rpmNorm < 0.35f -> 0.62f + ((rpmNorm - 0.16f) / 0.19f).coerceIn(0f, 1f) * 0.24f
            rpmNorm < 0.72f -> 0.86f + sin(((rpmNorm - 0.35f) / 0.37f) * (PI.toFloat() * 0.5f)) * 0.14f
            else -> 1.00f - ((rpmNorm - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.19f
        }
        val engineTorqueNm = peakTorqueNm * torqueCurve
        val totalGearRatio = gearRatios[currentGearIndex] * finalDrive
        val wheelDriveForceN = (engineTorqueNm * totalGearRatio * drivetrainEff) / wheelRadius
        // Tire longitudinal traction ceiling grows naturally with aerodynamic downforce
        val normalLoadN = massKg * gravity * (1f + wingGripBonus * (speedRatio * speedRatio).coerceAtMost(1.35f))
        val tireMuLong = (1.16f + gripScore * 0.22f) * (if (isOffTrack) 0.58f else 1.0f)
        val maxTractionForceN = normalLoadN * tireMuLong
        val shiftScale = if (shiftCutTimer > 0f) 0.22f else 1.0f

        // Oil slick causes dramatic LOW-SPEED WHEELSPIN struggle (tires spin helplessly, RPM screams!)
        val oilLowSpeedStruggle = if (onOil && abs(vFwd) < 22f) 0.26f else if (onOil) 0.60f else 1.0f
        if (onOil && throttleInput > 0.2f && abs(vFwd) < 22f) {
            currentRpm = (currentRpm + (7950f - currentRpm) * (dt * 6f).coerceAtMost(1f))
        }

        // Physical nitro thrust force (realistic strong push without teleporting instantly to Vmax)
        val nitroForceN = if (nitroActive) (massKg * 6.8f + peakPowerW * 0.28f / vFwd.coerceAtLeast(18f)).coerceAtMost(massKg * 9.5f) else 0f
        val driftExitAccel = if (exitBoostTimer > 0f) 2.2f else 0f

        var aFwd = gravFwdAccel
        var rawWheelspin = 0f
        if (throttleInput > 0.01f) {
            if (vFwd >= -0.8f) {
                val requestedDriveN = wheelDriveForceN * throttleInput
                val blastDragScale = if (blastRecoveryTimer > 0f) {
                    (1f - (blastRecoveryTimer / 1.55f).coerceIn(0f, 1f) * 0.62f).coerceIn(0.38f, 1f)
                } else 1f
                val limitedDriveN = minOf(requestedDriveN, maxTractionForceN) * shiftScale * oilLowSpeedStruggle * blastDragScale
                if (requestedDriveN > maxTractionForceN * 0.96f && vFwd < 28f && !isFinished) {
                    rawWheelspin = ((requestedDriveN / maxTractionForceN.coerceAtLeast(1f)) - 0.92f).coerceIn(0f, 1f)
                } else if (currentGearIndex == 0 && throttleInput > 0.78f && vFwd in 0.6f..22f && !isFinished) {
                    rawWheelspin = ((throttleInput - 0.72f) / 0.28f).coerceIn(0f, 0.75f)
                }
                if (onOil && throttleInput > 0.2f) rawWheelspin = maxOf(rawWheelspin, 0.85f)
                // Smooth governor fade only right at aerodynamic/gearbox limiter
                val revLimiter = (1f - ((vFwd / (maxSpeedMs * (if (nitroActive) 1.12f else 1.03f))).coerceIn(0f, 1.05f) - 0.96f).coerceAtLeast(0f) / 0.08f).coerceIn(0f, 1f)
                aFwd += (limitedDriveN / massKg) * revLimiter + (nitroForceN / massKg) + driftExitAccel
            } else {
                aFwd += maxBrakeDecelMs2 * throttleInput * (if (onOil) 0.45f else 1f)
            }
        } else if (nitroActive && vFwd >= -0.5f) {
            aFwd += nitroForceN / massKg
        }
        wheelspinIntensity += (rawWheelspin - wheelspinIntensity) * (dt * 12f).coerceAtMost(1f)

        if (brakeInput > 0.01f) {
            if (vFwd > 1.2f) {
                val brakeScale = if (onOil) 0.38f else 1.0f
                val aeroAssistBrake = (0.5f * airDensity * aeroCdA * 0.15f * vFwd * vFwd) / massKg
                aFwd -= (maxBrakeDecelMs2 + aeroAssistBrake) * brakeInput * brakeScale
            } else if (vFwd > -18f) {
                aFwd -= 7.2f * brakeInput * (if (onOil) 0.45f else 1f)
            }
        }
        if (handbrakeInput > 0.01f && vFwd > 2.5f) {
            aFwd -= 1.45f * handbrakeInput * (if (onOil) 0.45f else 1f)
        }

        // True real-time aerodynamic drag (0.5 * rho * CdA * v^2 / m) + rolling resistance (Crr * g)
        val surfaceAeroScale = if (isOffTrack) 1.45f else 1.0f
        val aeroDragDecel = (0.5f * airDensity * aeroCdA * surfaceAeroScale * vFwd * abs(vFwd)) / massKg
        val rollingDecel = (if (isOffTrack) 0.11f else rollingCoeff) * gravity * (if (abs(vFwd) > 0.15f) sign(vFwd) else 0f)
        val engineBrake = if (throttleInput < 0.02f && brakeInput < 0.02f && abs(vFwd) > 0.3f) {
            (0.65f + (rpmNorm * 1.15f)) * sign(vFwd)
        } else {
            0f
        }
        val steerScrubDrag = absSteer * absSteer * (if (driftFactor > 0.25f) 0.95f else 0.65f) * (abs(vFwd) / 55f).coerceIn(0f, 1.3f)
        aFwd -= (aeroDragDecel + rollingDecel + engineBrake + steerScrubDrag)

        vFwd += aFwd * dt
        if (throttleInput < 0.01f && brakeInput < 0.01f && speedAbs < 0.45f) {
            vFwd *= exp(-dt * 7.0).toFloat()
            vRight *= exp(-dt * 8.0).toFloat()
        }
        val maxCap = if (nitroActive) maxSpeedMs * 1.14f else maxSpeedMs * 1.04f
        vFwd = vFwd.coerceIn(-18f, maxCap)

        // --- 5. SMOOTH, CONTROLLABLE STEERING & PROGRESSIVE HANDBRAKE DRIFT ---
        // +steer = +omega = RIGHT = decreasing headingYawDeg!
        val surfaceGrip = if (isOffTrack) 0.65f else 1.0f
        val bankGripBoost = if (isSteepBank) (1f + abs(ms.bankingRad) * 0.55f) else 1.0f
        val gripFactor = (0.94f + gripScore * 0.20f) * (1f + wingGripBonus * 0.18f) * surfaceGrip * bankGripBoost
        val curSlipRatio = abs(vRight) / abs(vFwd).coerceAtLeast(8f)

        val targetOmegaRad: Float
        if (speedAbs < 0.20f) {
            targetOmegaRad = 0f
        } else if (vFwd >= -0.4f) {
            val lowSpeedRamp = (vFwd / 5.2f).coerceIn(0f, 1f)
            val gripTurnRateMax = (2.22f / (1f + vFwd * 0.025f)).coerceIn(0.64f, 2.02f) * gripFactor * lowSpeedRamp
            // Normal brake gives only a subtle natural weight-transfer turn-in (1.07x), NEVER a drift snap!
            val trailTurnBonus = 1f + brakeInput * 0.07f
            val gripOmega = steerSmoothed * gripTurnRateMax * trailTurnBonus

            // Smooth handbrake drift:
            // - Driven purely by steerSmoothed (ZERO locked-in driftDir spin torque!)
            // - Self-tapers turn-in as slip angle grows past ~22° so the car settles effortlessly in the slide!
            val slipDamp = (1f - ((curSlipRatio - 0.34f) / 0.32f).coerceIn(0f, 0.55f))
            val smoothDriftGain = 1.0f + driftFactor * (0.24f * slipDamp)
            val driftOmega = steerSmoothed * gripTurnRateMax * smoothDriftGain
            targetOmegaRad = gripOmega + (driftOmega - gripOmega) * driftFactor
        } else {
            val revRamp = (abs(vFwd) / 4.5f).coerceIn(0f, 1f)
            targetOmegaRad = -steerSmoothed * 1.35f * revRamp
        }

        // Smooth, deliberate chassis yaw inertia (never snaps instantly!)
        val highSpeedMassFactor = (vFwd / 88f).coerceIn(0f, 1.1f)
        val impactActive = impactSlideTimer > 0f
        val yawResponsiveness = when {
            impactActive -> (4.6f + (1f - impactSlideSeverity) * 3.4f).coerceIn(4.2f, 8.2f)
            isOffTrack -> 5.8f
            driftFactor > 0.10f -> (8.4f - highSpeedMassFactor * 0.9f).coerceAtLeast(6.2f)
            else -> (10.6f - highSpeedMassFactor * 3.8f).coerceAtLeast(5.8f)
        }
        omegaRad += (targetOmegaRad - omegaRad) * (1f - exp(-dt * yawResponsiveness).toFloat())

        // Rotate chassis yaw around vertical axis (nose smoothly pivots into the turn!)
        val dYawRad = -omegaRad * dt
        headingYawDeg += dYawRad * RAD_TO_DEG

        // Rotate momentum frame smoothly:
        // Under drift -> nose cuts inward sharply while forward momentum slides gracefully around the arc!
        val velFollowRatio = when {
            onOil -> 0.28f
            impactActive -> (0.58f + (1f - impactSlideSeverity) * 0.26f).coerceIn(0.55f, 0.86f)
            isOffTrack -> 0.62f
            driftFactor > 0.05f -> 0.94f + (0.36f - 0.94f) * driftFactor
            else -> 0.94f
        }
        val frameRotRad = -dYawRad * velFollowRatio
        val cosDy = cos(frameRotRad)
        val sinDy = sin(frameRotRad)
        val rotFwd = vFwd * cosDy + vRight * sinDy
        val rotRight = -vFwd * sinDy + vRight * cosDy
        vFwd = rotFwd
        vRight = rotRight + gravRightAccel * dt * (if (driftFactor > 0.20f || onOil) 0.45f else 0.16f)

        // Oil slick sinusoidal fishtail torque & sideways slide
        if (onOil && abs(vFwd) > 5f) {
            oilWobblePhase += dt * 7.2f
            val oilKick = sin(oilWobblePhase) * (0.95f + 0.55f * (oilSlipTimer / 3.4f).coerceIn(0f, 1f))
            headingYawDeg += oilKick * 28f * dt
            vRight += sin(oilWobblePhase * 1.15f) * 10.5f * dt
        }

        // Progressive rear lateral damping (effortless flowing drift + controlled impact recovery!)
        val lateralDamp = when {
            onOil -> 1.4f
            impactActive -> (5.2f + (1f - impactSlideSeverity) * 4.5f).coerceIn(5.0f, 10.0f)
            isOffTrack -> 6.8f
            handbrakeHeld && driftFactor > 0.05f -> {
                1.75f + (1f - driftFactor) * 3.8f
            }
            driftFactor > 0.08f -> {
                if (steeringOpposite) 6.2f else (3.2f - throttleInput * 0.9f).coerceAtLeast(2.1f)
            }
            else -> 21.0f
        }
        vRight *= exp(-dt * lateralDamp)
        // Generous slip ceiling for effortless sweeping drifts, restrained during light car bumps!
        val maxAllowedSlipSpeed = abs(vFwd) * (when {
            onOil -> 0.85f
            impactActive -> (0.28f + impactSlideSeverity * 0.30f).coerceAtMost(0.58f)
            driftFactor > 0.06f -> (0.72f * driftFactor + 0.12f).coerceAtMost(0.80f)
            else -> 0.08f
        }) + 0.30f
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
        track.projectInto(position.x, position.y, position.z, hintSampleIndex, playerProj)
        hintSampleIndex = playerProj.sampleIndex
        ms = playerProj.sample
        currentSectorName = ms.sectorName

        val isMsBankedBowl = abs(ms.bankingRad) > 0.16f && !ms.isLoop
        val isMsHalfBowl = ms.isHalfBowl
        val wallDistLeft = barrierWallFaceDistSide(ms, isLeft = true, biome = track.theme.biome)
        val wallDistRight = barrierWallFaceDistSide(ms, isLeft = false, biome = track.theme.biome)
        val fLenWall = sqrt(ms.fwdX * ms.fwdX + ms.fwdZ * ms.fwdZ).coerceAtLeast(1e-4f)
        val sampleRX = -ms.fwdZ / fLenWall
        val sampleRZ = ms.fwdX / fLenWall
        val wallCosInv = if (isMsBankedBowl && !isMsHalfBowl) (1f / cos(ms.bankingRad).coerceAtLeast(0.75f)) else 1f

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
            val cornerLat = playerProj.lateralOffset + (rx * sampleRX + rz * sampleRZ) * wallCosInv
            val limit = if (cornerLat < 0f) wallDistLeft else wallDistRight
            if (abs(cornerLat) > limit) {
                val side = if (cornerLat > 0f) 1f else -1f
                val pen = abs(cornerLat) - limit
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
            val isGlancing = impactAngleDeg < 48f || impactSpeed < 22.0f

            // Emit bright sparks & build corner scratches on wall contact
            if (tangSpeed > 2.0f || impactSpeed > 1.0f) {
                val strength = ((tangSpeed / 28f) + (impactSpeed / 18f)).coerceIn(0.28f, 0.95f)
                scrapeIntensity = maxOf(scrapeIntensity, strength)
                scrapeWorldPos = Vec3(position.x + hitRX, playerProj.groundY + 0.42f, position.z + hitRZ)
                scrapeNormalX = nx
                scrapeNormalZ = nz
                val moveDir = if (vt >= 0f) -1f else 1f
                scrapeTangentX = tx * moveDir
                scrapeTangentZ = tz * moveDir

                val wear = dt * (0.55f + strength * 1.15f)
                when {
                    hitLZ > 0f && hitLX < 0f -> scratchFL = (scratchFL + wear).coerceAtMost(1f)
                    hitLZ > 0f && hitLX > 0f -> scratchFR = (scratchFR + wear).coerceAtMost(1f)
                    hitLZ < 0f && hitLX < 0f -> scratchRL = (scratchRL + wear).coerceAtMost(1f)
                    else -> scratchRR = (scratchRR + wear).coerceAtMost(1f)
                }
            }

            if (vn < 0f) {
                // Prevent frustrating false explosions/crash-cams at full HP!
                // Dramatic crash ONLY occurs when HP actually hits 0 OR on an extreme perpendicular dead-center slam.
                val catastrophicWallSlam = !isRespawnGhost && !isFinished &&
                    frontAlign < -0.78f && impactAngleDeg >= 60f && impactSpeed >= 38.0f

                val contactDamage = if (isGlancing) {
                    (impactSpeed * 0.08f).coerceAtMost(1.4f)
                } else {
                    ((impactSpeed - 12f) * 0.65f * (0.5f + (impactAngleDeg / 90f) * 0.5f)).coerceIn(2f, 28f)
                }
                val wouldBeLethal = !isRespawnGhost && !isFinished && contactDamage >= 2f && (playerHealth - contactDamage) <= 0f

                if (catastrophicWallSlam || wouldBeLethal) {
                    wallHitsCount++
                    val contactWorld = Vec3(position.x + hitRX, playerProj.groundY + 0.55f, position.z + hitRZ)
                    playerHealth = (playerHealth - contactDamage.coerceAtLeast(18f)).coerceAtLeast(0f)
                    val reason = if (playerHealth <= 0f) "DESTRUÍDO!" else "IMPACTO FRONTAL"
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
                        isExplosive = playerHealth <= 0f
                    )
                    return
                } else {
                    if (contactDamage >= 1.2f && !isRespawnGhost && !isFinished) {
                        playerHealth = (playerHealth - contactDamage).coerceAtLeast(1f)
                    }
                    // Smooth rail-glide alignment so glancing hits straighten the car right back onto the track!
                    val trackYaw = atan2(ms.fwdX, ms.fwdZ) * RAD_TO_DEG
                    val awayOffset = if (playerProj.lateralOffset > 0f) -4.0f else 4.0f
                    val yawErr = wrapAngleDeg((trackYaw + awayOffset) - headingYawDeg)
                    if (isGlancing) {
                        val keepSpd = totalSpeed * (0.985f - impactAngleDeg * 0.0005f).coerceIn(0.95f, 0.992f)
                        val alongSpd = maxOf(0f, velX * ms.fwdX + velZ * ms.fwdZ)
                        val blendFwd = maxOf(alongSpd, keepSpd * 0.96f)
                        val pushIn = (1.6f + maxPen * 4.5f).coerceAtMost(4.2f)
                        velX = ms.fwdX * blendFwd + nx * pushIn
                        velZ = ms.fwdZ * blendFwd + nz * pushIn
                        headingYawDeg += yawErr.coerceIn(-45f, 45f) * (dt * 14.0f).coerceAtMost(0.45f)
                        omegaRad *= exp(-dt * 14.0).toFloat()
                        driftFactor *= exp(-dt * 5.0).toFloat()
                    } else {
                        val bounce = (0.08f + (impactSpeed / 64f) * 0.10f).coerceIn(0.08f, 0.18f)
                        velX -= (1f + bounce) * vn * nx
                        velZ -= (1f + bounce) * vn * nz
                        val newSpd = sqrt(velX * velX + velZ * velZ)
                        val targetSpd = totalSpeed * (0.92f - impactAngleDeg * 0.0012f).coerceIn(0.80f, 0.92f)
                        if (newSpd > 0.5f) {
                            val scale = (targetSpd / newSpd).coerceIn(0.85f, 1.25f)
                            velX *= scale
                            velZ *= scale
                        }
                        headingYawDeg += yawErr.coerceIn(-36f, 36f) * (dt * 9.5f).coerceAtMost(0.32f)
                        omegaRad *= 0.55f
                        driftFactor *= 0.50f
                        if (impactSpeed > 18f) {
                            val contactPt = Vec3(position.x + hitRX, playerProj.groundY + 0.45f, position.z + hitRZ)
                            combat.spawnDebrisBurst(contactPt, velX * 0.4f, velZ * 0.4f, 4, 0.42f)
                            combat.spawnSmokeBurst(contactPt, 2, includeFire = false)
                        }
                    }

                    // Re-sync local vFwd/vRight cleanly from aligned velocity
                    vFwd = velX * nFwdX + velZ * nFwdZ
                    vRight = velX * nRightX + velZ * nRightZ

                    if (impactSpeed > 1.5f || (isGlancing && tangSpeed > 6f)) {
                        val intensity = if (isGlancing) {
                            ((impactSpeed / 26f) + (tangSpeed / 100f)).coerceIn(0.12f, 0.30f)
                        } else {
                            (impactSpeed / 30f).coerceIn(0.20f, 0.68f)
                        }
                        if (!isGlancing && impactSpeed >= 18.0f && totalSpeed >= 26f) {
                            val shake = ((impactSpeed - 16f) / 24f).coerceIn(0.18f, 0.65f)
                            collisionCameraShake = maxOf(collisionCameraShake, shake)
                        }
                        combat.events.damageFlash = maxOf(combat.events.damageFlash, if (isGlancing || impactSpeed < 16f) 0f else intensity * 0.22f)
                        suspVelY += intensity * (if (isGlancing) 0.12f else 0.28f)
                        suspPitchVel += (if (hitLZ > 0f) 1f else -1f) * intensity * (if (isGlancing) 3f else 10f)
                        suspRollVel += -hitSide * intensity * (if (isGlancing) 4f else 10f)
                        if (impactSpeed >= 4.8f && collisionSoundCooldown <= 0f) {
                            collisionEventSeq++
                            wallHitsCount++
                            lastCollisionIntensity = intensity
                            collisionSoundCooldown = 0.48f
                        }
                    }
                }
            }
            track.projectInto(position.x, position.y, position.z, hintSampleIndex, playerProj)
            hintSampleIndex = playerProj.sampleIndex
            ms = playerProj.sample
        }

        // --- 7. TRUE 2D RIGID-BODY CAR-TO-CAR COLLISIONS ---
        // Exact SAT manifold corner contact point + real car weight (kg) + moment of inertia + Coulomb friction impulse!
        // Whichever car is lighter, angled harder into the neighbor, or struck forward/rear of its COM pivots & skids realistically.
        if (!isRespawnGhost) {
            val colBuf = FloatArray(16)
            val pHalfW = halfBodyW
            val pHalfL = halfBodyL
            for (rival in rivals) {
                if (rival.respawnTimer > 0f || rival.isOnLoop) continue
                // Skip cars on a different deck (e.g. Suzuka bridge vs road underneath, Monaco tunnel crossover)
                if (abs(position.y - rival.position.y) > 2.6f) continue
                val dx = position.x - rival.position.x
                val dz = position.z - rival.position.z
                if (dx * dx + dz * dz > 30f) continue

                val rHalfW = (rival.carId.trackHalfWidth + 0.08f).coerceIn(0.95f, 1.18f)
                val rHalfL = 2.26f
                val hit = resolveCarPairRigidBody(
                    aX = position.x, aZ = position.z,
                    aYawRad = newYawRad,
                    aVelX = velX, aVelZ = velZ, aOmegaRad = omegaRad,
                    aMassKg = massKg, aHalfW = pHalfW, aHalfL = pHalfL,
                    bX = rival.position.x, bZ = rival.position.z,
                    bYawRad = rival.yawDeg * DEG_TO_RAD,
                    bVelX = rival.velX, bVelZ = rival.velZ, bOmegaRad = rival.omegaRad,
                    bMassKg = rival.carId.weightKg.toFloat(), bHalfW = rHalfW, bHalfL = rHalfL,
                    restitution = 0.14f,
                    frictionMu = 0.26f,
                    out = colBuf
                )
                if (hit) {
                    val prevVX = velX; val prevVZ = velZ; val prevOmegaP = omegaRad
                    val prevRVX = rival.velX; val prevRVZ = rival.velZ; val prevOmegaR = rival.omegaRad
                    // Controlled 2D rigid-body impulse blend: solid weight transfer with realistic deflection
                    val closingRaw = colBuf[14]
                    val impulseScale = (0.54f + (closingRaw / 15f) * 0.40f).coerceIn(0.54f, 0.94f)
                    position = Vec3(colBuf[0], position.y, colBuf[1])
                    velX = prevVX + (colBuf[2] - prevVX) * impulseScale
                    velZ = prevVZ + (colBuf[3] - prevVZ) * impulseScale
                    omegaRad = (prevOmegaP + (colBuf[4] - prevOmegaP) * impulseScale).coerceIn(-2.5f, 2.5f)
                    rival.position = Vec3(colBuf[5], rival.position.y, colBuf[6])
                    rival.velX = prevRVX + (colBuf[7] - prevRVX) * impulseScale
                    rival.velZ = prevRVZ + (colBuf[8] - prevRVZ) * impulseScale
                    rival.omegaRad = (prevOmegaR + (colBuf[9] - prevOmegaR) * impulseScale).coerceIn(-2.8f, 2.8f)

                    val contactX = colBuf[10]
                    val contactZ = colBuf[11]
                    val nx = colBuf[12]
                    val nz = colBuf[13]
                    val closingSpeed = closingRaw
                    val tangRel = colBuf[15]

                    // Re-sync local vFwd/vRight from the rigid-body post-impact velocity so physics step preserves the push!
                    vFwd = velX * nFwdX + velZ * nFwdZ
                    vRight = velX * nRightX + velZ * nRightZ

                    val dOmegaP = abs(omegaRad - prevOmegaP)
                    val dOmegaR = abs(rival.omegaRad - prevOmegaR)
                    val pSideDot = nx * nRightX + nz * nRightZ
                    val isSideGlance = abs(pSideDot) > 0.50f
                    val tx = -nz
                    val tz = nx

                    // Controlled slide release window (only noticeable on solid side hits, NEVER snaps light rubs!)
                    if (dOmegaP > 0.22f || closingSpeed > 4.2f) {
                        val pSev = ((dOmegaP / 2.2f) * 0.55f + (closingSpeed / 22f) * 0.45f).coerceIn(0.14f, 0.78f)
                        val pDur = (0.16f + pSev * 0.34f).coerceIn(0.16f, 0.50f)
                        impactSlideTimer = maxOf(impactSlideTimer, pDur)
                        impactSlideSeverity = maxOf(impactSlideSeverity, pSev)
                    }

                    // Extra anti-wedge normal clearance so low-speed contacts separate cleanly without locking bumpers!
                    if (closingRaw < 3.5f || speedAbs < 10f) {
                        val pushX = colBuf[12] * 0.045f
                        val pushZ = colBuf[13] * 0.045f
                        position = Vec3(position.x + pushX, position.y, position.z + pushZ)
                        rival.position = Vec3(rival.position.x - pushX, rival.position.y, rival.position.z - pushZ)
                    }

                    // Rival gets matching lane yield, throttle lift-off & sideways dodge so it NEVER keeps shoving the player!
                    val sepTrackDot = (-nx * ms.rightX - nz * ms.rightZ)
                    val dodgeSide = if (sepTrackDot >= 0f) 1f else -1f
                    val rivalRoadLane = (ms.halfWidth - 2.6f).coerceAtLeast(3.0f)
                    val rivalWallLat = (barrierWallFaceDist(ms.halfWidth, ms.isBridge, track.theme.biome, isMsBankedBowl) - (rival.carId.trackHalfWidth + 0.08f).coerceIn(0.95f, 1.18f)).coerceAtLeast(3.0f)
                    val laneShift = dodgeSide * (0.95f + closingSpeed * 0.08f + dOmegaR * 0.35f).coerceAtMost(2.8f)
                    rival.plannedLane = (rival.plannedLane + laneShift).coerceIn(-rivalRoadLane, rivalRoadLane)
                    rival.lateralOffset = (rival.lateralOffset + sepTrackDot * 0.05f).coerceIn(-rivalWallLat, rivalWallLat)
                    rival.collisionYieldTimer = maxOf(rival.collisionYieldTimer, if (closingSpeed < 6.0f || speedAbs < 12f) 0.72f else 0.48f)
                    rival.collisionDodgeBias = dodgeSide * 4.4f
                    if (dOmegaR > 0.22f || closingSpeed > 3.6f) {
                        val rSev = ((dOmegaR / 2.0f) * 0.55f + (closingSpeed / 20f) * 0.45f).coerceIn(0.16f, 0.80f)
                        rival.wobbleTimer = maxOf(rival.wobbleTimer, (0.20f + rSev * 0.42f).coerceIn(0.20f, 0.62f))
                        rival.laneCommitTimer = maxOf(rival.laneCommitTimer, 0.55f)
                    }

                    // Smooth metallic scrape audio & sparks whenever rubbing side-by-side (separate from thud!)
                    if ((isSideGlance || tangRel > 1.8f) && (tangRel > 0.9f || speedMs > 8f)) {
                        val scrapeStrength = ((speedMs / 38f) * 0.40f + (closingSpeed / 16f) * 0.32f + (tangRel / 12f) * 0.24f).coerceIn(0.24f, 0.92f)
                        scrapeIntensity = maxOf(scrapeIntensity, scrapeStrength)
                        scrapeWorldPos = Vec3(contactX, playerProj.groundY + 0.46f, contactZ)
                        scrapeNormalX = nx
                        scrapeNormalZ = nz
                        scrapeTangentX = tx
                        scrapeTangentZ = tz
                    }

                    val pFwdDot = nx * nFwdX + nz * nFwdZ
                    val intensity = if (isSideGlance) {
                        (closingSpeed / 18f + dOmegaP * 0.18f).coerceIn(0.18f, 0.62f)
                    } else {
                        (closingSpeed / 18f).coerceIn(0.24f, 0.88f)
                    }
                    // Tactile camera punch proportional to closing speed on meaningful car-to-car impacts
                    if (closingSpeed >= 4.5f) {
                        val shake = ((closingSpeed - 3.5f) / 16f).coerceIn(0.14f, 0.82f)
                        collisionCameraShake = maxOf(collisionCameraShake, shake)
                    }
                    // Suspension roll + pitch recoil for believable chassis weight transfer
                    suspRollVel += -pSideDot * (intensity + dOmegaP * 0.28f) * 14f
                    suspPitchVel += -pFwdDot * intensity * 11f

                    // Visual spark & smoke contact feedback at exact impact point
                    val contactWorld = Vec3(contactX, playerProj.groundY + 0.48f, contactZ)
                    if (closingSpeed >= 3.6f) {
                        val sparkCount = (6 + (closingSpeed * 0.7f).toInt()).coerceIn(6, 18)
                        val sparkScale = (0.55f + closingSpeed / 22f).coerceIn(0.55f, 1.35f)
                        combat.spawnDebrisBurst(
                            contactWorld,
                            (velX + rival.velX) * 0.5f,
                            (velZ + rival.velZ) * 0.5f,
                            sparkCount,
                            sparkScale
                        )
                    }
                    if (closingSpeed >= 6.8f) {
                        val smokeCount = (3 + (closingSpeed / 8f).toInt()).coerceIn(3, 8)
                        combat.spawnSmokeBurst(contactWorld, smokeCount, includeFire = false)
                    }

                    // Responsive gated ONE-SHOT impact thud
                    if (closingSpeed >= 3.2f && collisionSoundCooldown <= 0f) {
                        collisionEventSeq++
                        carCollisionsCount++
                        lastCollisionIntensity = intensity
                        collisionSoundCooldown = 0.30f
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
        val baseBankDeg = -(if (isHalfBowl) localBankRad else ms.bankingRad) * RAD_TO_DEG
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

        // Realistic airborne tumble / bounce physics (from mines, energy bolts, hard collisions!)
        val isTiltedAir = abs(airSpinPitchDeg) > 10f || abs(airSpinRollDeg) > 10f ||
            abs(airAngVelPitchDeg) > 8f || abs(airAngVelRollDeg) > 8f
        if (airY > 0.001f || airVelY > 0.05f || isTiltedAir) {
            if (airY > 0.001f || airVelY > 0.05f) {
                airVelY -= 20.5f * dt
                airY += airVelY * dt
            }
            // Integrate real angular momentum instead of instant teleporting angles!
            airSpinPitchDeg += airAngVelPitchDeg * dt
            airSpinRollDeg += airAngVelRollDeg * dt
            airSpinYawDeg += airAngVelYawDeg * dt
            airAngVelPitchDeg *= exp(-dt * 0.95).toFloat()
            airAngVelRollDeg *= exp(-dt * 0.85).toFloat()
            airAngVelYawDeg *= exp(-dt * 1.4).toFloat()

            // Continuous bumper/underside metallic spark shower when scraping low at a steep angle!
            val tiltMag = maxOf(abs(airSpinRollDeg), abs(airSpinPitchDeg))
            if (airY < 0.95f && tiltMag > 16f && speedMs > 8f) {
                val scrapStrength = ((tiltMag - 16f) / 48f).coerceIn(0.45f, 1.0f)
                scrapeIntensity = maxOf(scrapeIntensity, scrapStrength)
                scrapeWorldPos = Vec3(position.x, groundY + 0.16f, position.z)
                scrapeNormalX = 0f
                scrapeNormalZ = 1f
                val spdSafe = speedMs.coerceAtLeast(1f)
                scrapeTangentX = -velX / spdSafe
                scrapeTangentZ = -velZ / spdSafe
                if ((airY * 30f).toInt() != ((airY - airVelY * dt) * 30f).toInt()) {
                    combat.spawnDebrisBurst(scrapeWorldPos, velX * 0.45f, velZ * 0.45f, 2, 0.55f)
                }
            }

            if (airY <= 0f) {
                airY = 0f
                if (airVelY < -2.6f) {
                    val impactFrac = (-airVelY / 12f).coerceIn(0.32f, 1.0f)
                    collisionCameraShake = maxOf(collisionCameraShake, impactFrac * 0.85f)
                    suspVelY = -0.45f * impactFrac
                    airVelY = -airVelY * 0.34f
                    // Asphalt slam damps rotation while spraying sparks, glass/paint debris & dust!
                    airAngVelPitchDeg *= 0.60f
                    airAngVelRollDeg *= 0.62f
                    airAngVelYawDeg *= 0.65f
                    val hitPt = Vec3(position.x, groundY + 0.20f, position.z)
                    scrapeIntensity = 1.0f
                    scrapeWorldPos = hitPt
                    scrapeNormalX = 0f
                    scrapeNormalZ = 1f
                    val spdSafe = speedMs.coerceAtLeast(1f)
                    scrapeTangentX = -velX / spdSafe
                    scrapeTangentZ = -velZ / spdSafe
                    combat.spawnDebrisBurst(hitPt, velX * 0.45f, velZ * 0.45f, 8 + (impactFrac * 6).toInt(), 0.72f + impactFrac * 0.35f)
                    combat.spawnSmokeBurst(hitPt, 4, includeFire = false)
                    crashBounceEventSeq++
                } else {
                    airVelY = 0f
                    // Gently settle angle toward nearest upright 360° multiple after landing
                    airSpinPitchDeg = wrapAngleDeg(airSpinPitchDeg)
                    airSpinRollDeg = wrapAngleDeg(airSpinRollDeg)
                    airSpinYawDeg = wrapAngleDeg(airSpinYawDeg)
                    airSpinPitchDeg *= exp(-dt * 7.2).toFloat()
                    airSpinRollDeg *= exp(-dt * 7.2).toFloat()
                    airSpinYawDeg *= exp(-dt * 6.5).toFloat()
                    airAngVelPitchDeg *= exp(-dt * 10.0).toFloat()
                    airAngVelRollDeg *= exp(-dt * 10.0).toFloat()
                    airAngVelYawDeg *= exp(-dt * 10.0).toFloat()
                }
            }
        } else {
            airSpinPitchDeg *= exp(-dt * 9.0).toFloat()
            airSpinRollDeg *= exp(-dt * 9.0).toFloat()
            airSpinYawDeg *= exp(-dt * 9.0).toFloat()
        }

        val tumbleLift = if (abs(airSpinPitchDeg) > 6f || abs(airSpinRollDeg) > 6f) {
            rolloverGroundLift(airSpinPitchDeg, airSpinRollDeg)
        } else 0f
        position = Vec3(position.x, groundY + 0.03f + suspY + airY + tumbleLift, position.z)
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
            if (raceElapsedSec >= 15f) {
                val driftNitroRate = if (isCombatMode) 0.025f else 0.16f
                nitro = (nitro + dt * driftNitroRate).coerceAtMost(1f)
            }
        } else if (activeDriftPoints > 0f) {
            if (activeDriftPoints >= 45f) totalDriftScore += activeDriftPoints.toInt()
            activeDriftPoints = 0f
        }

        // Spin wheels accurately matching forward speed
        val circumference = (2.0 * PI * wheelRadius).toFloat()
        wheelSpinDeg = (wheelSpinDeg + (forwardSpeedMs / circumference) * 360f * dt) % 360f

        // Lap validation anchored strictly to the real checkered Start/Finish gantry!
        val currProg = playerProj.progress
        val currRel = track.relativeProgress(currProg)
        if (currRel in 0.38f..0.68f) passedHalfway = true
        if (passedHalfway && lastRelProgress > 0.80f && currRel < 0.20f && !isFinished) {
            passedHalfway = false
            val lapMs = currentLapTimeMs
            if (bestLapTimeMs == null || lapMs < bestLapTimeMs!!) bestLapTimeMs = lapMs
            if (lap >= totalLaps) {
                finishSequenceCounter += 1
                playerFinishOrder = finishSequenceCounter
                finalFinishRank = playerFinishOrder
                playerFinishTotalProgress = totalLaps.toFloat() + (1f - playerFinishOrder * 0.001f)
                playerTotalProgress = playerFinishTotalProgress
                isFinished = true
            } else {
                lap += 1
                currentLapTimeMs = 0L
                if (raceElapsedSec >= 15f) {
                    val lapNitroBonus = if (isCombatMode) 0.08f else 0.30f
                    nitro = (nitro + lapNitroBonus).coerceAtMost(1f)
                }
            }
        }
        lastProgress = currProg
        lastRelProgress = currRel
        playerTotalProgress = if (isFinished) {
            playerFinishTotalProgress
        } else {
            computeLiveTotalProgress(lap, currRel, passedHalfway)
        }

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
        scarletEnergyTimer = 0f
        blastRecoveryTimer = 0f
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
        val crashLimit = (barrierWallFaceDistSide(ms, isLeft = playerProj.lateralOffset < 0f, biome = track.theme.biome) - halfBodyW)
            .coerceAtLeast(ms.halfWidth - halfBodyW + 0.1f)
        if (abs(playerProj.lateralOffset) > crashLimit) {
            val side = if (playerProj.lateralOffset > 0f) 1f else -1f
            val pen = abs(playerProj.lateralOffset) - crashLimit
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

        // Asphalt chassis/roof bounce with angle-aware CG clearance so flipped cars never sink underground!
        var finalY = nextY
        val chassisFloor = groundY + 0.05f + rolloverGroundLift(pitchDeg, rollDeg)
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
        airAngVelYawDeg = 0f
        airAngVelPitchDeg = 0f
        airAngVelRollDeg = 0f
        oilSlipTimer = 0f
        scarletEnergyTimer = 0f
        blastRecoveryTimer = 0f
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
            raceElapsedSec = raceElapsedSec,
            rivals = rivals,
            onPlayerFullNitro = {
                if (raceElapsedSec >= 15f) {
                    nitro = 1.0f
                    nitroCooldown = 0f
                }
            },
            onPlayerMineHit = { impactPos, spd ->
                playerHealth = (playerHealth - 38f).coerceAtLeast(0f)
                combat.events.damageFlash = 0.90f
                combat.events.explosionSeq++
                combat.events.explosionIntensity = 0.95f
                collisionCameraShake = 0.95f
                val launchVel = (3.8f + (spd / 70f) * 6.2f).coerceIn(3.8f, 9.8f)
                if (playerHealth <= 0f) {
                    val yawRad = headingYawDeg * DEG_TO_RAD
                    triggerDramaticCrash(
                        reason = "DESTRUÍDO!",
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
                    // Explosive mine blast: real momentum loss, dramatic launch, angular-velocity tumble, sparks & shards!
                    val speedLoss = (0.45f - (spd / 120f) * 0.09f).coerceIn(0.36f, 0.45f)
                    val sideSign = if ((combat.events.explosionSeq % 2) == 0) 1f else -1f
                    airVelY = maxOf(airVelY, (launchVel * 1.32f).coerceIn(7.4f, 10.2f))
                    airAngVelPitchDeg = -155f
                    airAngVelRollDeg = sideSign * 315f
                    airAngVelYawDeg = sideSign * 95f
                    omegaRad += sideSign * 2.8f
                    velX *= speedLoss
                    velZ *= speedLoss
                    blastRecoveryTimer = maxOf(blastRecoveryTimer, 1.55f)
                    val hitPt = Vec3(position.x, groundY + 0.35f, position.z)
                    combat.spawnDebrisBurst(hitPt, velX * 0.45f, velZ * 0.45f, 16, 1.05f)
                    combat.spawnSmokeBurst(hitPt, 8, includeFire = true)
                    scrapeIntensity = 1.0f
                    scrapeWorldPos = hitPt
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
                combat.events.damageFlash = 0.86f
                combat.events.explosionSeq++
                combat.events.explosionIntensity = 0.88f
                collisionCameraShake = 0.90f
                if (playerHealth <= 0f) {
                    triggerDramaticCrash("DESTRUÍDO!", impactPos, 0f, -1f, 24f, 65f, -0.5f, 0.6f, 0.5f, true)
                } else {
                    // Descarga energy hit: scarlet aura, violent barrel-roll angular velocity, sparks, debris & speed loss!
                    val yawRad = headingYawDeg * DEG_TO_RAD
                    val sideSign = if ((combat.events.explosionSeq % 2) == 0) 1f else -1f
                    scarletEnergyTimer = 1.65f
                    blastRecoveryTimer = maxOf(blastRecoveryTimer, 1.35f)
                    airVelY = maxOf(airVelY, 7.6f)
                    airAngVelPitchDeg = -132f
                    airAngVelRollDeg = sideSign * 355f
                    airAngVelYawDeg = sideSign * 110f
                    omegaRad += sideSign * 2.5f
                    velX = velX * 0.48f + cos(yawRad) * sideSign * 5.2f
                    velZ = velZ * 0.48f - sin(yawRad) * sideSign * 5.2f
                    combat.spawnDebrisBurst(impactPos, velX * 0.45f, velZ * 0.45f, 14, 1.0f)
                    combat.spawnSmokeBurst(impactPos, 6, includeFire = false)
                    scrapeIntensity = 1.0f
                    scrapeWorldPos = impactPos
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
                velX = velX * 0.62f + pushX
                velZ = velZ * 0.62f + pushZ
                airVelY = maxOf(airVelY, 5.2f)
                omegaRad += (if (pushX >= 0f) 1f else -1f) * 2.4f
                shockStunTimer = 0.48f
                blastRecoveryTimer = maxOf(blastRecoveryTimer, 1.05f)
                combat.showToast("SHELLSHOCK!", 1.1f)
            },
            onRivalHit = { rival, damage, launchVelY, spinSec, hitPos, isExplosive, pushX, pushZ ->
                rival.health -= damage
                rival.airVelY = maxOf(rival.airVelY, launchVelY)
                rival.wobbleTimer = maxOf(rival.wobbleTimer, spinSec)
                if (isExplosive) {
                    // Real momentum loss after mine explosion / Descarga flip!
                    val isBoltHit = damage in 34f..38f
                    val speedRetain = if (isBoltHit) 0.48f else 0.40f
                    val sideSign = if (pushX >= 0f) 1f else -1f
                    rival.velX = rival.velX * speedRetain + pushX
                    rival.velZ = rival.velZ * speedRetain + pushZ
                    rival.speedMs = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)
                    rival.spinTimer = maxOf(rival.spinTimer, spinSec * 1.1f)
                    // Real angular-velocity barrel-roll & pitch flip instead of instant snapping!
                    rival.flipAngVelRollDeg = sideSign * (if (isBoltHit) 350f else 285f)
                    rival.flipAngVelPitchDeg = if (isBoltHit) -160f else -128f
                    rival.blastRecoveryTimer = maxOf(rival.blastRecoveryTimer, if (isBoltHit) 1.35f else 1.55f)
                    combat.spawnDebrisBurst(hitPos, rival.velX * 0.4f, rival.velZ * 0.4f, if (isBoltHit) 14 else 16, 1.0f)
                    combat.spawnSmokeBurst(hitPos, if (isBoltHit) 6 else 8, includeFire = !isBoltHit)
                    if (isBoltHit) {
                        rival.scarletEnergyTimer = 1.65f
                        rival.airVelY = maxOf(rival.airVelY, 7.6f)
                    } else {
                        rival.airVelY = maxOf(rival.airVelY, (launchVelY * 1.30f).coerceIn(7.2f, 9.8f))
                    }
                    rival.omegaRad += sideSign * 3.8f
                } else {
                    rival.velX += pushX
                    rival.velZ += pushZ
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

    private fun computeLiveTotalProgress(lapNum: Int, relProg: Float, halfwayPassed: Boolean): Float {
        // Cars starting on the grid behind the checkered gantry sit at relProg ≈ 0.96..0.99;
        // treat that as slightly before 0% of Lap 1 instead of 98% done!
        val lapFrac = if (!halfwayPassed && relProg > 0.80f) relProg - 1f else relProg
        return (lapNum - 1) + lapFrac
    }

    private fun rivalEffectiveProgress(r: AiRivalState): Float {
        return if (r.hasFinished) r.finishTotalProgress else computeLiveTotalProgress(r.lap, r.relProgress, r.passedHalfway)
    }

    private fun updateRivals(dt: Float) {
        aiController.stepRivals(
            dt = dt,
            rivals = rivals,
            isRaceStarted = isRaceStarted,
            isCombatMode = isCombatMode,
            combat = combat,
            playerPos = position,
            playerProgress = lastProgress,
            playerLateralOffset = playerProj.lateralOffset,
            playerSpeedMs = speedMs,
            playerTotalProgress = playerTotalProgress,
            isPlayerCrashing = isCrashing,
            totalLaps = totalLaps,
            nitroChargeUnlocked = raceElapsedSec >= 15f,
            onRivalCrossedFinish = { rival ->
                if (!rival.hasFinished) {
                    finishSequenceCounter += 1
                    rival.hasFinished = true
                    rival.finishOrder = finishSequenceCounter
                    rival.finishTotalProgress = totalLaps.toFloat() + (1f - rival.finishOrder * 0.001f)
                }
            }
        )
    }

    private fun wrapAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    fun getCurrentPositionRank(): Int {
        if (isFinished && finalFinishRank > 0) return finalFinishRank
        val pTotal = if (isFinished) playerFinishTotalProgress else playerTotalProgress
        var rank = 1
        for (r in rivals) {
            if (rivalEffectiveProgress(r) > pTotal) rank++
        }
        return rank
    }

    fun buildHudSnapshot(
        cameraMode: RaceCameraMode,
        bagAnchorX: Float = 0.5f,
        bagAnchorY: Float = 0.72f,
        bagAnchorVisible: Boolean = false,
        bagScale: Float = 1f,
        bagRollDeg: Float = 0f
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
                    totalProgress = rivalEffectiveProgress(r)
                )
            )
        }
        val (px, py) = track.getMinimapCoord(position)
        dots.add(MinimapCarDot(px, py, isPlayer = true))
        val pTotal = if (isFinished) playerFinishTotalProgress else playerTotalProgress
        rawBoard.add(
            LeaderboardEntry(
                rank = 0,
                name = "VOCÊ",
                isPlayer = true,
                accentHex = 0xFFFF5E1A,
                totalProgress = pTotal
            )
        )
        rawBoard.sortByDescending { it.totalProgress }
        val sortedBoard = rawBoard.mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }
        val completionPct = if (isFinished) {
            100
        } else {
            ((pTotal.coerceAtLeast(0f) / totalLaps.coerceAtLeast(1).toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)
        }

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
            bagScale = bagScale,
            bagRollDeg = bagRollDeg,
            raceCompletionPct = completionPct,
            leaderboard = sortedBoard,
            totalRaceTimeMs = totalRaceTimeMs,
            carCollisionsCount = carCollisionsCount,
            wallHitsCount = wallHitsCount,
            powerUpsCollectedCount = combat.powerUpsCollectedCount,
            powerUpHitsDealtCount = combat.powerUpHitsDealtCount,
            powerUpHitsTakenCount = combat.powerUpHitsTakenCount,
            semiAutoActive = semiAssistActive
        )
    }

    internal companion object {
        const val DEG_TO_RAD = (PI / 180.0).toFloat()
        const val RAD_TO_DEG = (180.0 / PI).toFloat()
        const val CAR_CG_Y = 0.58f

        /**
         * Extra vertical lift above groundY so a car pivoted around CAR_CG_Y stays resting
         * flush on its roof, side, or bumper during flips and rollovers instead of sinking underground.
         */
        fun rolloverGroundLift(pitchDeg: Float, rollDeg: Float): Float {
            val pr = pitchDeg * DEG_TO_RAD
            val rr = rollDeg * DEG_TO_RAD
            val cp = cos(pr)
            val sp = abs(sin(pr))
            val cr = cos(rr)
            val sr = abs(sin(rr))
            val vertAxis = cp * cr
            val vertHalf = if (vertAxis < 0f) 0.70f else CAR_CG_Y
            val halfVert = abs(vertAxis) * vertHalf + abs(cp) * sr * 0.94f + sp * 1.42f
            return (halfVert - CAR_CG_Y).coerceAtLeast(0f)
        }

        /**
         * Single source of truth for tapered barrier offset from road edge (hw) on asymmetric half-banked bowls.
         * Smoothly blends from standard runoff (5.0f on Docks / 2.2f on bridges/Monaco) down to tight flush walls
         * (0.28f left crest, 0.45f right blocks) as banking ramps 0 -> -0.16f. Zero jump, zero gap!
         */
        fun halfBowlWallOffset(bankingRad: Float, isLeft: Boolean, isBridge: Boolean, biome: TrackBiome): Float {
            val baseOffset = if (isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else 5.0f
            val targetOffset = if (isLeft) 0.28f else 0.45f
            val t = (abs(bankingRad) / 0.16f).coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            return baseOffset + (targetOffset - baseOffset) * smooth
        }

        /** Side-aware barrier collision distance supporting asymmetric half-banked bowl tapering. */
        fun barrierWallFaceDistSide(ms: MutableTrackSample, isLeft: Boolean, biome: TrackBiome): Float {
            return if (ms.isHalfBowl) {
                val off = halfBowlWallOffset(ms.bankingRad, isLeft, ms.isBridge, biome)
                (ms.halfWidth + off - 0.12f).coerceAtLeast(ms.halfWidth + 0.08f)
            } else {
                val isBankedBowl = abs(ms.bankingRad) > 0.16f && !ms.isLoop
                barrierWallFaceDist(ms.halfWidth, ms.isBridge, biome, isBankedBowl)
            }
        }

        /** Single source of truth for the physical fence/guardrail lateral distance (shared by player & AI). */
        fun barrierWallFaceDist(
            halfWidth: Float,
            isBridge: Boolean,
            biome: TrackBiome,
            isBankedBowl: Boolean = false
        ): Float {
            val railOffset = when {
                isBankedBowl -> 1.75f
                isBridge || biome == TrackBiome.MONACO_HARBOR -> 2.2f
                else -> 5.0f
            }
            return (halfWidth + railOffset - 0.12f).coerceAtLeast(halfWidth + 0.5f)
        }

        /** Single source of truth for 360° vertical loop lateral wall containment (shared by player & AI). */
        fun maxLoopLateralOffset(halfWidth: Float): Float = (halfWidth - 2.6f).coerceAtLeast(3.5f)

        /**
         * Shared pure-Kotlin 2D rigid-body OBB collision solver with:
         * - Exact SAT separation normal (pointing from B -> A)
         * - True deepest-corner manifold contact point (never naive center midpoint!)
         * - Real vehicle mass (weightKg) and rectangular yaw moment of inertia I = m * (L^2 + W^2) / 12
         * - Contact-point velocity v_c = v_com + omega x r (verified engine sign convention: +omega = RIGHT = -dYaw)
         * - Normal restitution impulse + Coulomb tangential friction impulse jT = clamp(-vt/denomT, -mu*jN, mu*jN)
         *
         * Writes 16 floats into [out]:
         * [0..1] aPosXZ, [2..3] aVelXZ, [4] aOmegaRad,
         * [5..6] bPosXZ, [7..8] bVelXZ, [9] bOmegaRad,
         * [10..11] contactXZ, [12..13] normalXZ (B->A),
         * [14] closingSpeed, [15] absTangentialSpeed.
         */
        fun resolveCarPairRigidBody(
            aX: Float, aZ: Float, aYawRad: Float,
            aVelX: Float, aVelZ: Float, aOmegaRad: Float,
            aMassKg: Float, aHalfW: Float, aHalfL: Float,
            bX: Float, bZ: Float, bYawRad: Float,
            bVelX: Float, bVelZ: Float, bOmegaRad: Float,
            bMassKg: Float, bHalfW: Float, bHalfL: Float,
            restitution: Float,
            frictionMu: Float,
            out: FloatArray
        ): Boolean {
            val aFX = sin(aYawRad); val aFZ = cos(aYawRad)
            val aRX = -cos(aYawRad); val aRZ = sin(aYawRad)
            val bFX = sin(bYawRad); val bFZ = cos(bYawRad)
            val bRX = -cos(bYawRad); val bRZ = sin(bYawRad)
            val dx = aX - bX
            val dz = aZ - bZ

            var minOverlap = Float.MAX_VALUE
            var nx = 0f
            var nz = 0f
            for (axisIdx in 0 until 4) {
                val ax = when (axisIdx) { 0 -> aRX; 1 -> aFX; 2 -> bRX; else -> bFX }
                val az = when (axisIdx) { 0 -> aRZ; 1 -> aFZ; 2 -> bRZ; else -> bFZ }
                val projA = abs(ax * aRX + az * aRZ) * aHalfW + abs(ax * aFX + az * aFZ) * aHalfL
                val projB = abs(ax * bRX + az * bRZ) * bHalfW + abs(ax * bFX + az * bFZ) * bHalfL
                val dist = dx * ax + dz * az
                val overlap = (projA + projB) - abs(dist)
                if (overlap <= 0f) return false
                if (overlap < minOverlap) {
                    minOverlap = overlap
                    val sgn = if (dist >= 0f) 1f else -1f
                    nx = ax * sgn
                    nz = az * sgn
                }
            }
            if (minOverlap <= 0f || minOverlap >= 4.5f) return false

            // Find exact deepest penetrating corner(s) of A inside B and B inside A (zero allocations)
            var sumCX = 0f
            var sumCZ = 0f
            var cCount = 0
            val margin = 0.22f
            for (ci in 0 until 4) {
                val sx = if (ci and 1 == 0) 1f else -1f
                val sz = if (ci and 2 == 0) 1f else -1f
                // Corner of A tested against B's box
                val axC = aX + aRX * (sx * aHalfW) + aFX * (sz * aHalfL)
                val azC = aZ + aRZ * (sx * aHalfW) + aFZ * (sz * aHalfL)
                val dABx = axC - bX
                val dABz = azC - bZ
                val locBR = dABx * bRX + dABz * bRZ
                val locBF = dABx * bFX + dABz * bFZ
                if (abs(locBR) <= bHalfW + margin && abs(locBF) <= bHalfL + margin) {
                    sumCX += axC
                    sumCZ += azC
                    cCount++
                }
                // Corner of B tested against A's box
                val bxC = bX + bRX * (sx * bHalfW) + bFX * (sz * bHalfL)
                val bzC = bZ + bRZ * (sx * bHalfW) + bFZ * (sz * bHalfL)
                val dBAx = bxC - aX
                val dBAz = bzC - aZ
                val locAR = dBAx * aRX + dBAz * aRZ
                val locAF = dBAx * aFX + dBAz * aFZ
                if (abs(locAR) <= aHalfW + margin && abs(locAF) <= aHalfL + margin) {
                    sumCX += bxC
                    sumCZ += bzC
                    cCount++
                }
            }
            val contactX = if (cCount > 0) sumCX / cCount else (aX + bX) * 0.5f
            val contactZ = if (cCount > 0) sumCZ / cCount else (aZ + bZ) * 0.5f

            // Real inverse mass & rectangular prism yaw moment of inertia: I = m * (L^2 + W^2) / 12
            val safeMassA = aMassKg.coerceAtLeast(450f)
            val safeMassB = bMassKg.coerceAtLeast(450f)
            val invMA = 1f / safeMassA
            val invMB = 1f / safeMassB
            val lenA = aHalfL * 2f; val widA = aHalfW * 2f
            val lenB = bHalfL * 2f; val widB = bHalfW * 2f
            val invIA = 12f / (safeMassA * (lenA * lenA + widA * widA))
            val invIB = 12f / (safeMassB * (lenB * lenB + widB * widB))

            // Inverse-mass-weighted positional separation (heavier car moves less!)
            val invMassSum = invMA + invMB
            val sepMag = minOverlap + 0.018f
            val outAX = aX + nx * sepMag * (invMA / invMassSum)
            val outAZ = aZ + nz * sepMag * (invMA / invMassSum)
            val outBX = bX - nx * sepMag * (invMB / invMassSum)
            val outBZ = bZ - nz * sepMag * (invMB / invMassSum)

            // Lever arms from each car's center of mass to exact contact point
            val rAX = contactX - aX
            val rAZ = contactZ - aZ
            val rBX = contactX - bX
            val rBZ = contactZ - bZ

            // Contact-point velocities including rotation: v_rot = (-omega * rZ, +omega * rX)
            val vACX = aVelX - aOmegaRad * rAZ
            val vACZ = aVelZ + aOmegaRad * rAX
            val vBCX = bVelX - bOmegaRad * rBZ
            val vBCZ = bVelZ + bOmegaRad * rBX

            val relVX = vACX - vBCX
            val relVZ = vACZ - vBCZ
            val vn = relVX * nx + relVZ * nz
            val closingSpeed = (-vn).coerceAtLeast(0f)

            val tx = -nz
            val tz = nx
            val vt = relVX * tx + relVZ * tz

            var outAVX = aVelX
            var outAVZ = aVelZ
            var outAOmega = aOmegaRad
            var outBVX = bVelX
            var outBVZ = bVelZ
            var outBOmega = bOmegaRad

            if (vn < 0f) {
                val rACrossN = rAX * nz - rAZ * nx
                val rBCrossN = rBX * nz - rBZ * nx
                val denomN = invMA + invMB + rACrossN * rACrossN * invIA + rBCrossN * rBCrossN * invIB
                val jN = -(1f + restitution) * vn / denomN.coerceAtLeast(1e-6f)

                // Normal impulse
                val impNX = nx * jN
                val impNZ = nz * jN
                outAVX += impNX * invMA
                outAVZ += impNZ * invMA
                outAOmega += rACrossN * jN * invIA
                outBVX -= impNX * invMB
                outBVZ -= impNZ * invMB
                outBOmega -= rBCrossN * jN * invIB

                // Coulomb tangential friction impulse (drives real fender-hook spinouts & PIT deflection!)
                val rACrossT = rAX * tz - rAZ * tx
                val rBCrossT = rBX * tz - rBZ * tx
                val denomT = invMA + invMB + rACrossT * rACrossT * invIA + rBCrossT * rBCrossT * invIB
                val maxFric = frictionMu * jN
                val jT = (-vt / denomT.coerceAtLeast(1e-6f)).coerceIn(-maxFric, maxFric)

                val impTX = tx * jT
                val impTZ = tz * jT
                outAVX += impTX * invMA
                outAVZ += impTZ * invMA
                outAOmega += rACrossT * jT * invIA
                outBVX -= impTX * invMB
                outBVZ -= impTZ * invMB
                outBOmega -= rBCrossT * jT * invIB
            } else if (minOverlap > 0.03f) {
                // Gentle lateral depenetration velocity when cars steadily lean into each other
                val biasPush = (minOverlap * 5.2f).coerceAtMost(3.4f)
                outAVX += nx * biasPush * (invMA / invMassSum)
                outAVZ += nz * biasPush * (invMA / invMassSum)
                outBVX -= nx * biasPush * (invMB / invMassSum)
                outBVZ -= nz * biasPush * (invMB / invMassSum)
            }

            // Clamp extreme angular velocities to keep physics dramatic yet glitch-free
            outAOmega = outAOmega.coerceIn(-4.8f, 4.8f)
            outBOmega = outBOmega.coerceIn(-4.8f, 4.8f)

            out[0] = outAX; out[1] = outAZ
            out[2] = outAVX; out[3] = outAVZ; out[4] = outAOmega
            out[5] = outBX; out[6] = outBZ
            out[7] = outBVX; out[8] = outBVZ; out[9] = outBOmega
            out[10] = contactX; out[11] = contactZ
            out[12] = nx; out[13] = nz
            out[14] = closingSpeed; out[15] = abs(vt)
            return true
        }
    }
}
