package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Built-from-scratch autonomous racing pilot AI using:
 *  - Precomputed smoothed circuit curvature (signed arc-rate over a 40m baseline)
 *  - Multi-pass Gaussian Out -> Apex -> Out racing line clamped strictly inside asphalt
 *  - Forward/backward propagated physics speed profile (brakes at the exact right meter!)
 *  - Curvature Feedforward + Stanley Cross-Track + Pure-Pursuit heading control
 *    (zero weaving at 300+ km/h, nails every apex cleanly)
 *  - Relative-closing-speed overtaking, side-by-side courtesy, hazard dodging, and solid rival separation
 *
 * Uses the EXACT same right-handed coordinate frame as the player car & InterlagosTrack:
 *  - fwd   = (sin(yaw), 0, cos(yaw))
 *  - right = (-cos(yaw), 0, sin(yaw))  (+ = right side of track)
 *  - curvature > 0 = LEFT curve (inside apex is -right)
 *  - curvature < 0 = RIGHT curve (inside apex is +right)
 *  - omegaRad > 0 turns RIGHT (headingYawDeg decreases!)
 */
class RaceAiController(private val track: InterlagosTrack) {

    private val count: Int = track.samples.size
    private val invTrackLen: Float = 1f / track.totalLength.coerceAtLeast(100f)
    private val segDist = FloatArray(count)
    private val kappa = FloatArray(count)          // signed curvature (1/m): + = LEFT, - = RIGHT
    private val idealLane = FloatArray(count)      // meters along sample.right (strictly inside asphalt)
    private val profileSpeed = FloatArray(count)   // physics-feasible target speed (m/s)

    private val lookSample = MutableTrackSample()
    private val proj = MutableTrackProjection()

    init {
        precomputeTrackRacingData()
    }

    private fun precomputeTrackRacingData() {
        val samples = track.samples
        for (i in 0 until count) {
            val a = samples[i].position
            val b = samples[(i + 1) % count].position
            val dx = b.x - a.x
            val dz = b.z - a.z
            segDist[i] = sqrt(dx * dx + dz * dz).coerceAtLeast(0.5f)
        }

        // 1. Exact signed geometric curvature over a +/-4-segment baseline (~54m) for zero spline noise
        val span = 4
        val rawK = FloatArray(count)
        for (i in 0 until count) {
            val iPrev = (i - span + count) % count
            val iNext = (i + span) % count
            val f0 = samples[iPrev].forward
            val f1 = samples[iNext].forward
            val l0 = sqrt(f0.x * f0.x + f0.z * f0.z).coerceAtLeast(1e-5f)
            val l1 = sqrt(f1.x * f1.x + f1.z * f1.z).coerceAtLeast(1e-5f)
            val p0x = f0.x / l0; val p0z = f0.z / l0
            val p1x = f1.x / l1; val p1z = f1.z / l1
            val cross = p0z * p1x - p0x * p1z // + = LEFT curve, - = RIGHT curve
            val dot = p0x * p1x + p0z * p1z
            val dTheta = atan2(cross, dot)
            var ds = 0f
            var k = iPrev
            while (k != iNext) {
                ds += segDist[k]
                k = (k + 1) % count
            }
            rawK[i] = (dTheta / ds.coerceAtLeast(1f)).coerceIn(-0.045f, 0.045f)
        }

        // Smooth curvature slightly to keep steering feedforward silky
        val tmp = FloatArray(count)
        rawK.copyInto(kappa)
        repeat(4) {
            for (i in 0 until count) {
                val p = kappa[(i - 1 + count) % count]
                val c = kappa[i]
                val n = kappa[(i + 1) % count]
                tmp[i] = p * 0.25f + c * 0.5f + n * 0.25f
            }
            tmp.copyInto(kappa)
        }

        // 2. Build optimal Out -> Apex -> Out racing line clamped strictly INSIDE painted track edge
        for (i in 0 until count) {
            val s = samples[i]
            val usable = (s.halfWidth - 3.8f).coerceAtLeast(4.2f)
            val k = kappa[i]
            // Shift inside apex: LEFT curve (k > 0) -> negative right; RIGHT curve (k < 0) -> positive right
            val bendStrength = (abs(k) / 0.0115f).coerceIn(0f, 1f)
            idealLane[i] = -sign(k) * usable * 0.64f * bendStrength
        }
        // Broad Gaussian smoothing creates natural wide entry -> tight apex -> wide exit!
        repeat(24) {
            for (i in 0 until count) {
                val p = idealLane[(i - 1 + count) % count]
                val c = idealLane[i]
                val n = idealLane[(i + 1) % count]
                tmp[i] = p * 0.25f + c * 0.5f + n * 0.25f
            }
            for (i in 0 until count) {
                val usable = (samples[i].halfWidth - 3.8f).coerceAtLeast(4.2f)
                idealLane[i] = tmp[i].coerceIn(-usable, usable)
            }
        }

        // 3. Three-pass physics speed profile around the closed loop
        val maxStraightSpeed = 84f   // ~302 km/h top pace for skilled pilots
        val aLatMax = 24.5f          // confident arcade-simcade corner grip
        val aBrake = 13.0f           // conservative brake decel so AI NEVER overshoots hairpins!
        val aAccel = 14.5f

        for (i in 0 until count) {
            // Use peak curvature in a tight local neighborhood so apex braking settles cleanly
            val kAbs = maxOf(
                abs(kappa[i]),
                abs(rawK[i]) * 0.90f
            )
            profileSpeed[i] = if (kAbs < 0.0014f) {
                maxStraightSpeed
            } else {
                sqrt(aLatMax / kAbs).coerceIn(22f, maxStraightSpeed)
            }
        }
        // Backward braking propagation around closed loop
        repeat(3) {
            for (i in count - 1 downTo 0) {
                val next = (i + 1) % count
                val allowed = sqrt(profileSpeed[next] * profileSpeed[next] + 2f * aBrake * segDist[i])
                if (allowed < profileSpeed[i]) profileSpeed[i] = allowed
            }
        }
        // Forward acceleration propagation around closed loop
        repeat(3) {
            for (i in 0 until count) {
                val prev = (i - 1 + count) % count
                val allowed = sqrt(profileSpeed[prev] * profileSpeed[prev] + 2f * aAccel * segDist[prev])
                if (allowed < profileSpeed[i]) profileSpeed[i] = allowed
            }
        }
        repeat(4) {
            for (i in 0 until count) {
                val p = profileSpeed[(i - 1 + count) % count]
                val c = profileSpeed[i]
                val n = profileSpeed[(i + 1) % count]
                tmp[i] = p * 0.25f + c * 0.5f + n * 0.25f
            }
            tmp.copyInto(profileSpeed)
        }
    }

    fun stepRivals(
        dt: Float,
        rivals: List<AiRivalState>,
        isRaceStarted: Boolean,
        isCombatMode: Boolean,
        combat: CombatEngine,
        playerPos: Vec3,
        playerProgress: Float,
        playerLateralOffset: Float,
        playerSpeedMs: Float,
        playerTotalProgress: Float,
        isPlayerCrashing: Boolean
    ) {
        val suspDamp = (1f - exp(-dt * 9.5)).toFloat()

        for (rIdx in rivals.indices) {
            val rival = rivals[rIdx]
            val diff = rival.difficulty.coerceIn(0.70f, 0.98f)

            if (rival.respawnTimer > 0f) {
                rival.respawnTimer = (rival.respawnTimer - dt).coerceAtLeast(0f)
                if (rival.respawnTimer == 0f) {
                    resetRivalOnTrack(rival)
                }
                continue
            }

            if (rival.oilSlipTimer > 0f) rival.oilSlipTimer = (rival.oilSlipTimer - dt).coerceAtLeast(0f)
            if (rival.wobbleTimer > 0f) {
                rival.wobbleTimer = (rival.wobbleTimer - dt).coerceAtLeast(0f)
                rival.wobblePhase += dt * 12.0f
            }
            if (rival.spinTimer > 0f) {
                rival.spinTimer = (rival.spinTimer - dt).coerceAtLeast(0f)
                rival.spinAngleDeg = (rival.spinAngleDeg + dt * 260f) % 360f
            } else {
                rival.spinAngleDeg *= exp(-dt * 6.5).toFloat()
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

            val idx = proj.sampleIndex
            val speedNow = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)
            val usableHalfW = (ms.halfWidth - 3.0f).coerceAtLeast(4.5f)
            val myTotalProg = (rival.lap - 1) + rival.progress

            // 2. Base desired lane = precomputed smooth racing line + slight driver offset on straights
            val cornerTightness = (abs(kappa[idx]) / 0.0085f).coerceIn(0f, 1f)
            var desiredLane = idealLane[idx] + rival.targetLane * (1f - cornerTightness) * 0.45f

            // Subtle human variation on lower difficulties (never leaves road!)
            if (rival.mistakeTimer > 0f) {
                rival.mistakeTimer = (rival.mistakeTimer - dt).coerceAtLeast(0f)
                desiredLane += rival.mistakeLatBias
                if (rival.mistakeTimer == 0f) {
                    rival.mistakeLatBias = 0f
                    rival.mistakeThrottleScale = 1f
                }
            } else {
                rival.mistakeCooldown -= dt
                if (rival.mistakeCooldown <= 0f) {
                    rival.mistakeCooldown = 8.0f + rIdx * 2.7f
                    val chance = (1f - diff) * 0.65f
                    if ((((rival.progress * 997f).toInt() + rIdx * 31) % 100) < (chance * 100f).toInt()) {
                        val sgn = if (((rival.lap + rIdx) and 1) == 0) 1f else -1f
                        rival.mistakeLatBias = sgn * (0.65f + (1f - diff) * 0.9f)
                        rival.mistakeThrottleScale = 0.91f + diff * 0.08f
                        rival.mistakeTimer = 0.75f + (1f - diff) * 0.7f
                    }
                }
            }

            // 3. Smart traffic awareness: overtake slower cars cleanly, yield when side-by-side!
            var trafficSpeedCap = 999f
            val carPassWidth = 3.65f

            fun considerObstacleCar(otherProg: Float, otherLat: Float, otherSpeed: Float) {
                val dAlong = wrapProgressDelta(otherProg - rival.progress) * track.totalLength
                if (dAlong in -4.2f..46f) {
                    val latSep = rival.lateralOffset - otherLat
                    if (dAlong < 5.0f) {
                        // Side-by-side: hold respectful lateral room, never turn into another car's door!
                        if (abs(latSep) < carPassWidth) {
                            val side = if (latSep >= 0f) 1f else -1f
                            desiredLane = (otherLat + side * carPassWidth).coerceIn(-usableHalfW, usableHalfW)
                        }
                    } else {
                        // Ahead: check if we're closing or blocking our chosen lane
                        val closing = speedNow - otherSpeed
                        val latToDesired = abs(otherLat - desiredLane)
                        if (latToDesired < carPassWidth && (closing > -4f || dAlong < 20f)) {
                            val leftTarget = (otherLat - carPassWidth - 0.65f)
                            val rightTarget = (otherLat + carPassWidth + 0.65f)
                            val leftClear = leftTarget >= -usableHalfW
                            val rightClear = rightTarget <= usableHalfW
                            val leftSpace = otherLat - (-usableHalfW)
                            val rightSpace = usableHalfW - otherLat
                            desiredLane = when {
                                leftClear && !rightClear -> leftTarget
                                rightClear && !leftClear -> rightTarget
                                leftClear && rightClear -> if (leftSpace >= rightSpace) leftTarget else rightTarget
                                else -> if (leftSpace >= rightSpace) -usableHalfW else usableHalfW
                            }
                            // Only lift/brake if VERY close directly behind and still aligned
                            if (dAlong < 13.5f && abs(rival.lateralOffset - otherLat) < 2.65f && otherSpeed < speedNow) {
                                trafficSpeedCap = min(trafficSpeedCap, otherSpeed + (dAlong - 4f).coerceAtLeast(0f) * 0.65f)
                            }
                        }
                    }
                }
            }

            for (oIdx in rivals.indices) {
                if (oIdx == rIdx) continue
                val other = rivals[oIdx]
                if (other.respawnTimer > 0f) continue
                considerObstacleCar(other.progress, other.lateralOffset, other.speedMs)
            }
            if (!isPlayerCrashing) {
                considerObstacleCar(playerProgress, playerLateralOffset, playerSpeedMs)
            }

            // 4. Smart hazard avoidance (mines & oil slicks ahead in Combat Road)
            if (isCombatMode) {
                for (h in combat.hazards) {
                    if (!h.active) continue
                    val dxH = h.position.x - rival.position.x
                    val dzH = h.position.z - rival.position.z
                    val fwdDist = dxH * ms.fwdX + dzH * ms.fwdZ
                    if (fwdDist in 3.0f..56f) {
                        val hLat = (h.position.x - ms.posX) * ms.rightX + (h.position.z - ms.posZ) * ms.rightZ
                        val dodgeMargin = 3.9f + (diff - 0.7f) * 2.2f
                        if (abs(hLat - desiredLane) < dodgeMargin) {
                            val leftOpt = hLat - dodgeMargin
                            val rightOpt = hLat + dodgeMargin
                            desiredLane = when {
                                leftOpt >= -usableHalfW && rightOpt <= usableHalfW ->
                                    if (abs(leftOpt - idealLane[idx]) <= abs(rightOpt - idealLane[idx])) leftOpt else rightOpt
                                leftOpt >= -usableHalfW -> leftOpt
                                rightOpt <= usableHalfW -> rightOpt
                                else -> if (hLat > 0f) -usableHalfW else usableHalfW
                            }
                        }
                    }
                }
            }

            desiredLane = desiredLane.coerceIn(-usableHalfW, usableHalfW)

            // Smoothly slew rival's planned lane so lane changes are silky and deliberate (never jerky!)
            val maxLaneRate = if (cornerTightness > 0.55f) 3.2f else 4.8f
            val laneDelta = (desiredLane - rival.plannedLane).coerceIn(-maxLaneRate * dt, maxLaneRate * dt)
            rival.plannedLane = (rival.plannedLane + laneDelta).coerceIn(-usableHalfW, usableHalfW)

            // 5. Look-ahead Pure Pursuit + Curvature Feedforward + Stanley Cross-Track Damping
            val lookAheadM = (16f + speedNow * 0.40f).coerceIn(16f, 44f)
            val lookProg = (proj.progress + lookAheadM * invTrackLen) % 1f
            val lookIdx = ((lookProg * count).toInt()) % count
            track.sampleInto(lookProg, lookSample)
            val aimLane = rival.plannedLane.coerceIn(-(lookSample.halfWidth - 3.0f), lookSample.halfWidth - 3.0f)
            val aimX = lookSample.posX + lookSample.rightX * aimLane
            val aimZ = lookSample.posZ + lookSample.rightZ * aimLane

            val yawRad = rival.headingYawDeg * DEG_TO_RAD
            val fwdX = sin(yawRad)
            val fwdZ = cos(yawRad)
            val rightX = -cos(yawRad)
            val rightZ = sin(yawRad)

            val toAimX = aimX - rival.position.x
            val toAimZ = aimZ - rival.position.z
            val toAimLen = sqrt(toAimX * toAimX + toAimZ * toAimZ).coerceAtLeast(0.1f)
            val aimDotRight = (toAimX * rightX + toAimZ * rightZ) / toAimLen
            val aimDotFwd = (toAimX * fwdX + toAimZ * fwdZ) / toAimLen
            // Full -pi..+pi signed angle error (+ = target RIGHT, - = target LEFT)
            val aimErrRad = atan2(aimDotRight, aimDotFwd)

            // Stanley cross-track damping pulls car smoothly onto plannedLane with ZERO weaving
            val cte = rival.lateralOffset - rival.plannedLane // + = right of lane -> steer left (-)
            val stanleyRad = -atan2(cte * 1.10f, speedNow + 15f)

            // Curvature feedforward predicts exact turn rate needed for upcoming bend!
            val kNow = kappa[idx]
            val kAhead = kappa[lookIdx]
            val kBlend = kNow * 0.55f + kAhead * 0.45f

            val maxYawRate = (2.35f / (1f + speedNow * 0.022f)).coerceIn(0.75f, 2.20f)
            val ffOmega = -kBlend * speedNow
            val wobbleOmega = if (rival.wobbleTimer > 0f) sin(rival.wobblePhase) * 0.85f else 0f
            val fbOmega = (aimErrRad * 2.55f + stanleyRad * 1.95f) * (1.15f + (speedNow / 45f).coerceIn(0f, 0.55f))
            val targetOmega = (ffOmega + fbOmega + wobbleOmega).coerceIn(-maxYawRate, maxYawRate)

            // Visual front wheel steer command aligned with heading error
            val rawSteerVisual = (targetOmega / maxYawRate.coerceAtLeast(0.2f)).coerceIn(-1f, 1f)
            rival.steerSmoothed += (rawSteerVisual - rival.steerSmoothed) * (1f - exp(-dt * 12.0).toFloat())

            // 6. Physics-profile speed target + fair rubber-banding (close, exciting packs!)
            val gapToPlayerM = (playerTotalProgress - myTotalProg) * track.totalLength
            val rubberBand = when {
                !isRaceStarted -> 1.0f
                gapToPlayerM > 70f -> (1.0f + ((gapToPlayerM - 70f) / 300f).coerceAtMost(0.14f))
                gapToPlayerM < -95f -> (1.0f - ((-gapToPlayerM - 95f) / 360f).coerceAtMost(0.11f))
                else -> 1.0f
            }
            val skillPace = rival.baseSpeedFactor * (0.94f + diff * 0.08f)
            val offTrackFactor = if (abs(rival.lateralOffset) > ms.halfWidth) 0.78f else 1.0f
            val oilFactor = if (rival.oilSlipTimer > 0f) 0.58f else 1.0f
            val targetSpeed = min(
                profileSpeed[idx] * skillPace * rubberBand * rival.mistakeThrottleScale,
                trafficSpeedCap
            ) * offTrackFactor * oilFactor
            val clampedTargetSpeed = targetSpeed.coerceIn(18f, 88f)

            val speedDiff = clampedTargetSpeed - speedNow
            val accelCmd = if (speedDiff > 0.35f) (speedDiff / 7.5f).coerceIn(0f, 1f) else 0f
            val brakeCmd = if (speedDiff < -1.8f) ((-speedDiff - 1.8f) / 10.0f).coerceIn(0f, 1f) else 0f
            rival.isBraking = brakeCmd > 0.16f

            var fwdSpeed = rival.velX * fwdX + rival.velZ * fwdZ
            var latSpeed = rival.velX * rightX + rival.velZ * rightZ

            // Engine thrust, braking, slope & drag
            val accelMs2 = (14.5f + diff * 4.5f) * (if (fwdSpeed < 24f) 1.22f else 1.0f)
            fwdSpeed += (accelCmd * accelMs2 - brakeCmd * 18.0f) * dt
            fwdSpeed += -ms.fwdY * 9.5f * dt
            fwdSpeed -= 0.0011f * fwdSpeed * abs(fwdSpeed) * dt
            if (isRaceStarted && fwdSpeed < 6.0f) {
                // Guaranteed launch & anti-stall push
                fwdSpeed += 12.0f * dt
            }
            fwdSpeed = fwdSpeed.coerceIn(0f, 89f)

            // Crisp lateral grip (slight controlled slip on hairpins, loose slide on oil)
            val latGrip = when {
                rival.oilSlipTimer > 0f -> 1.6f
                rival.wobbleTimer > 0f -> 3.8f
                abs(kBlend) > 0.009f && speedNow > 28f -> 8.5f + diff * 1.8f
                else -> 16.0f + diff * 2.5f
            }
            latSpeed *= exp(-dt * latGrip).toFloat()

            // Integrate yaw smoothly using the exact same right-handed sign (+omega = RIGHT = -dYaw)
            rival.omegaRad += (targetOmega - rival.omegaRad) * (1f - exp(-dt * 12.0).toFloat())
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

            // Integrate world position
            var nextX = rival.position.x + rival.velX * dt
            var nextZ = rival.position.z + rival.velZ * dt

            // Strict track asphalt containment (never leaves road unless airborne from explosion!)
            val maxAllowedLat = if (rival.airY > 0.4f || rival.wobbleTimer > 0.4f) {
                ms.halfWidth + 2.2f
            } else {
                ms.halfWidth - 1.35f
            }
            val nextLat = (nextX - ms.posX) * ms.rightX + (nextZ - ms.posZ) * ms.rightZ
            if (abs(nextLat) > maxAllowedLat) {
                val side = if (nextLat > 0f) 1f else -1f
                val pen = abs(nextLat) - maxAllowedLat
                nextX -= ms.rightX * side * pen
                nextZ -= ms.rightZ * side * pen
                val vn = rival.velX * (-ms.rightX * side) + rival.velZ * (-ms.rightZ * side)
                if (vn < 0f) {
                    rival.velX -= 1.02f * vn * (-ms.rightX * side)
                    rival.velZ -= 1.02f * vn * (-ms.rightZ * side)
                }
                val trackYaw = atan2(ms.fwdX, ms.fwdZ) * RAD_TO_DEG
                rival.headingYawDeg += wrapAngleDeg(trackYaw - rival.headingYawDeg) * (dt * 7.5f).coerceAtMost(0.42f)
                rival.omegaRad *= 0.45f
                rival.plannedLane = rival.plannedLane.coerceIn(-usableHalfW + 0.8f, usableHalfW - 0.8f)
                rival.speedMs = maxOf(rival.speedMs, 15f)
            }

            // Airborne & flip decay from blasts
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
            val bodyPitch = (if (rival.isBraking) 1.6f else if (accelCmd > 0.4f) -1.0f else 0f)
            val bodyRoll = -rival.omegaRad * (speedNow / 55f).coerceIn(0f, 1.3f) * 2.1f
            rival.pitchDeg += (rival.roadPitchDeg + bodyPitch + rival.flipPitchDeg - rival.pitchDeg) * suspDamp
            rival.rollDeg += (rival.roadBankDeg + bodyRoll + rival.flipRollDeg - rival.rollDeg) * suspDamp

            val targetSteerDeg = (-rival.steerSmoothed * 24f).coerceIn(-24f, 24f)
            rival.steerVisualDeg += (targetSteerDeg - rival.steerVisualDeg) * suspDamp
            val circ = (2.0 * PI * rival.carId.wheelRadius).toFloat()
            rival.wheelSpinDeg = (rival.wheelSpinDeg + (fwdSpeed / circ) * 360f * dt) % 360f
        }

        // 7. Solid soft separation between AI rivals so cars race door-to-door without clipping!
        val minSep = 2.48f
        val minSepSq = minSep * minSep
        for (i in 0 until rivals.size) {
            val a = rivals[i]
            if (a.respawnTimer > 0f) continue
            for (j in i + 1 until rivals.size) {
                val b = rivals[j]
                if (b.respawnTimer > 0f) continue
                val dx = b.position.x - a.position.x
                val dz = b.position.z - a.position.z
                val d2 = dx * dx + dz * dz
                if (d2 in 0.001f..minSepSq) {
                    val d = sqrt(d2)
                    val nx = dx / d
                    val nz = dz / d
                    val push = (minSep - d) * 0.5f
                    a.position = Vec3(a.position.x - nx * push, a.position.y, a.position.z - nz * push)
                    b.position = Vec3(b.position.x + nx * push, b.position.y, b.position.z + nz * push)
                }
            }
        }
    }

    private fun resetRivalOnTrack(rival: AiRivalState) {
        track.sampleInto(rival.progress, lookSample)
        val safeW = (lookSample.halfWidth - 3.6f).coerceAtLeast(3.5f)
        val recLane = rival.targetLane.coerceIn(-safeW, safeW)
        val recYaw = atan2(lookSample.fwdX, lookSample.fwdZ) * RAD_TO_DEG
        val recSpeed = 34f
        rival.position = Vec3(
            lookSample.posX + lookSample.rightX * recLane,
            lookSample.posY + 0.03f,
            lookSample.posZ + lookSample.rightZ * recLane
        )
        rival.plannedLane = recLane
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
        rival.oilSlipTimer = 0f
        rival.spinTimer = 0f
    }

    private fun wrapProgressDelta(delta: Float): Float {
        var d = delta % 1f
        if (d > 0.5f) d -= 1f
        if (d < -0.5f) d += 1f
        return d
    }

    private fun wrapAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    companion object {
        private const val DEG_TO_RAD = (PI / 180.0).toFloat()
        private const val RAD_TO_DEG = (180.0 / PI).toFloat()
    }
}
