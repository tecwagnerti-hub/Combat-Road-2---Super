package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.AiDifficulty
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
 * Autonomous racing pilot AI with:
 *  - Per-car physics limits derived from each ShowroomCarId (real speed, power, weight, grip!)
 *  - Precomputed Out -> Apex -> Out line & braking profile scaled by AiDifficulty (5 tiers)
 *  - Committed overtake hysteresis (eliminates left/right jitter & laggy corner-hugging)
 *  - Racecraft ("malandragem"): slipstream drafting + slingshot, defensive inside-line blocking,
 *    corner-entry late braking / dive-bombs, smart nitro usage, and boost-pad hunting
 *  - Full 3D orthonormal frame support for Suzuka crossover bridge & Silverstone 360° loop!
 *  - Smooth frame-to-frame interpolation snapshot (`prev*`) updated before every fixed tick
 */
class RaceAiController(
    private val track: InterlagosTrack,
    private val aiDifficulty: AiDifficulty = AiDifficulty.PROFISSIONAL
) {

    private val count: Int = track.samples.size
    private val invTrackLen: Float = 1f / track.totalLength.coerceAtLeast(100f)
    private val segDist = FloatArray(count)
    private val kappa = FloatArray(count)          // signed curvature (1/m): + = LEFT, - = RIGHT
    private val idealLane = FloatArray(count)      // meters along sample.right
    private val baseProfileCurv = FloatArray(count) // peak local curvature for per-car speed limit calc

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
            val dy = b.y - a.y
            val dz = b.z - a.z
            segDist[i] = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.5f)
        }

        val span = 4
        val rawK = FloatArray(count)
        for (i in 0 until count) {
            val s = samples[i]
            if (s.isLoop) {
                rawK[i] = 0f
                continue
            }
            val iPrev = (i - span + count) % count
            val iNext = (i + span) % count
            val f0 = samples[iPrev].forward
            val f1 = samples[iNext].forward
            val l0 = sqrt(f0.x * f0.x + f0.z * f0.z).coerceAtLeast(1e-5f)
            val l1 = sqrt(f1.x * f1.x + f1.z * f1.z).coerceAtLeast(1e-5f)
            val p0x = f0.x / l0; val p0z = f0.z / l0
            val p1x = f1.x / l1; val p1z = f1.z / l1
            val cross = p0z * p1x - p0x * p1z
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

        // Precompute Out -> Apex -> Out line clamped safely inside asphalt (leaves corner room, never hugs edge!)
        for (i in 0 until count) {
            val s = samples[i]
            if (s.isLoop) {
                idealLane[i] = 0f
            } else {
                val usable = (s.halfWidth - 4.4f).coerceAtLeast(3.8f)
                val k = kappa[i]
                val bendStrength = (abs(k) / 0.011f).coerceIn(0f, 1f)
                idealLane[i] = -sign(k) * usable * 0.58f * bendStrength
            }
            baseProfileCurv[i] = maxOf(abs(kappa[i]), abs(rawK[i]) * 0.85f)
        }
        repeat(22) {
            for (i in 0 until count) {
                val p = idealLane[(i - 1 + count) % count]
                val c = idealLane[i]
                val n = idealLane[(i + 1) % count]
                tmp[i] = p * 0.25f + c * 0.5f + n * 0.25f
            }
            for (i in 0 until count) {
                val usable = (samples[i].halfWidth - 4.4f).coerceAtLeast(3.8f)
                idealLane[i] = tmp[i].coerceIn(-usable, usable)
            }
        }
    }

    /**
     * Computes a realistic speed limit for a specific car & difficulty by propagating
     * braking and acceleration ahead along the spline (~220m horizon) — fast & zero allocations!
     */
    private fun computeLookaheadTargetSpeed(
        startIdx: Int,
        maxStraightSpeed: Float,
        aLatMax: Float,
        aBrake: Float,
        diveBombBonus: Float
    ): Float {
        var bestAllowed = maxStraightSpeed
        var distAccum = 0f
        var idx = startIdx
        val maxHorizon = 240f
        val effectiveBrake = aBrake * (1f + diveBombBonus * 0.22f)

        var step = 0
        while (distAccum < maxHorizon && step < 48) {
            val s = track.samples[idx]
            val k = baseProfileCurv[idx]
            val cornerSpeed = if (s.isLoop) {
                maxStraightSpeed // Stay FLAT-OUT through the 360° vertical loop!
            } else if (k < 0.0012f) {
                maxStraightSpeed
            } else {
                sqrt(aLatMax / k).coerceIn(19f, maxStraightSpeed)
            }
            val reachable = sqrt(cornerSpeed * cornerSpeed + 2f * effectiveBrake * distAccum)
            if (reachable < bestAllowed) bestAllowed = reachable
            distAccum += segDist[idx]
            idx = (idx + 1) % count
            step++
        }
        return bestAllowed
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
        val suspDamp = (1f - exp(-dt * 10.0)).toFloat()
        val trackGrip = track.theme.gripMultiplier

        for (rIdx in rivals.indices) {
            val rival = rivals[rIdx]

            // Snapshot previous transform for silky frame interpolation in RaceRenderer!
            rival.prevPosition = rival.position
            rival.prevYawDeg = rival.yawDeg
            rival.prevPitchDeg = rival.pitchDeg
            rival.prevRollDeg = rival.rollDeg

            // Individual car & national-style pilot personality derived from rival.carId + pilotProfile + AiDifficulty!
            val car = rival.carId
            val p = rival.pilotProfile
            val personalSkill = (p?.paceOffset ?: rival.difficulty).coerceIn(0.90f, 1.06f)
            val brakeAgg = p?.brakingAggression ?: 1.0f
            val apexCut = p?.apexCut ?: 1.0f
            val driftStyle = p?.driftTendency ?: 0.35f
            val nitroThresh = p?.nitroThreshold ?: 30f
            val nitroCdBias = p?.nitroCooldownBias ?: 1.0f
            val defAgg = p?.defenseAggression ?: 0.65f
            val ovBold = p?.overtakeBoldness ?: 0.70f
            val mSeed = p?.mistakePatternSeed ?: (rIdx * 31 + 17)

            val myTotalProgPre = (rival.lap - 1) + rival.progress
            val playerGapM = (playerTotalProgress - myTotalProgPre) * track.totalLength
            // FACIL empathy: when the player is losing/falling behind (playerGapM < -20m), AI notices & commits more errors!
            val easyEmpathy = if (aiDifficulty == AiDifficulty.FACIL && isRaceStarted && playerGapM < -18f) {
                ((-playerGapM - 18f) / 140f).coerceIn(0f, 1f)
            } else 0f
            // PROFISSIONAL adaptive rival: lifts pace subtly when player is pulling away to fight for the win!
            val proAdapt = if (aiDifficulty == AiDifficulty.PROFISSIONAL && isRaceStarted && playerGapM > 22f) {
                ((playerGapM - 22f) / 220f).coerceIn(0f, 0.08f)
            } else 0f

            val effectivePace = (aiDifficulty.paceFactor * (1f + proAdapt) - easyEmpathy * 0.14f).coerceIn(0.66f, 1.12f)
            val carTopSpeedMs = (car.topSpeedKmh / 3.6f) * (0.94f + effectivePace * 0.10f) * (0.96f + (personalSkill - 0.94f) * 0.45f)
            val powerToWeight = (car.horsepower.toFloat() / car.weightKg.toFloat()).coerceIn(0.11f, 0.65f)
            val carAccelMs2 = (7.2f + powerToWeight * 24.5f) * aiDifficulty.accelUsage * (0.94f + car.accelScore * 0.14f) * (1f - easyEmpathy * 0.16f)
            val carBrakeMs2 = (11.5f + car.gripScore * 6.5f) * aiDifficulty.brakePrecision * brakeAgg
            val carLatMax = (15.5f + car.gripScore * 14.5f) * trackGrip * aiDifficulty.gripUsage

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
                rival.wobblePhase += dt * 11.0f
            }
            if (rival.spinTimer > 0f) {
                rival.spinTimer = (rival.spinTimer - dt).coerceAtLeast(0f)
                rival.spinAngleDeg = (rival.spinAngleDeg + dt * 250f) % 360f
            } else {
                rival.spinAngleDeg *= exp(-dt * 6.5).toFloat()
            }
            if (rival.laneCommitTimer > 0f) rival.laneCommitTimer = (rival.laneCommitTimer - dt).coerceAtLeast(0f)
            if (rival.defenseTimer > 0f) rival.defenseTimer = (rival.defenseTimer - dt).coerceAtLeast(0f)
            if (rival.boostPadCooldown > 0f) rival.boostPadCooldown = (rival.boostPadCooldown - dt).coerceAtLeast(0f)
            if (rival.loopExitGraceTimer > 0f) rival.loopExitGraceTimer = (rival.loopExitGraceTimer - dt).coerceAtLeast(0f)
            if (rival.nitroCooldownTimer > 0f) rival.nitroCooldownTimer = (rival.nitroCooldownTimer - dt).coerceAtLeast(0f)

            // 1. 3D Local spline projection (handles Suzuka bridge & Silverstone 360° loop cleanly!)
            track.projectInto(rival.position.x, rival.position.y, rival.position.z, rival.hintSampleIdx, proj)
            rival.hintSampleIdx = proj.sampleIndex
            val ms = proj.sample
            val prevProg = rival.progress
            rival.progress = proj.progress
            if (prevProg > 0.85f && proj.progress < 0.15f) rival.lap += 1
            rival.lateralOffset = proj.lateralOffset
            rival.groundY = proj.groundY

            // Store track 3D orthonormal frame for upside-down rendering in 360° loop!
            rival.trackFwdX = ms.fwdX; rival.trackFwdY = ms.fwdY; rival.trackFwdZ = ms.fwdZ
            rival.trackRightX = ms.rightX; rival.trackRightY = ms.rightY; rival.trackRightZ = ms.rightZ
            rival.trackUpX = ms.upX; rival.trackUpY = ms.upY; rival.trackUpZ = ms.upZ
            rival.isOnLoop = ms.isLoop

            val idx = proj.sampleIndex
            val speedNow = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)
            val usableHalfW = (ms.halfWidth - 3.4f).coerceAtLeast(4.2f)
            val myTotalProg = (rival.lap - 1) + rival.progress

            // Check Silverstone Nitro Boost Pads!
            if (track.boostPads.isNotEmpty() && rival.boostPadCooldown <= 0f) {
                for (pad in track.boostPads) {
                    val dp = abs(wrapProgressDelta(rival.progress - pad.progress)) * track.totalLength
                    if (dp <= pad.halfLength + 1.5f && abs(rival.lateralOffset - pad.lateralOffset) <= pad.halfWidth + 1.6f) {
                        rival.nitroCharge = (rival.nitroCharge + 48f).coerceAtMost(100f)
                        rival.nitroActiveTimer = 1.65f
                        rival.boostPadCooldown = 1.0f
                        break
                    }
                }
            }

            // 2. Personalized racing line per pilot & difficulty (distinct apex cut, straight bias & mistakes!)
            val cornerTightness = (abs(kappa[idx]) / 0.0085f).coerceIn(0f, 1f)
            val baseLine = idealLane[idx] * ((0.42f + aiDifficulty.cornerLineSkill * 0.58f) * apexCut).coerceIn(0.25f, 1.15f)
            val personalStraightBias = (p?.lineOffsetBias ?: 0f) * usableHalfW * 0.45f
            var desiredLane = baseLine + (personalStraightBias + rival.targetLane * 0.35f) * (1f - cornerTightness * 0.80f)

            // Desynchronized human mistakes — amplified dynamically on FACIL when the player is losing!
            val effectiveMistakeRate = (aiDifficulty.mistakeRate + easyEmpathy * 0.38f).coerceIn(0.01f, 0.78f)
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
                    val baseCd = if (aiDifficulty == AiDifficulty.FACIL) 4.2f else 6.8f
                    rival.mistakeCooldown = baseCd + (mSeed % 7) * 1.1f + (1f - easyEmpathy) * 1.8f
                    val roll = ((rival.progress * 997f).toInt() + mSeed * 17 + rival.lap * 29) % 100
                    if (roll < (effectiveMistakeRate * 100f).toInt()) {
                        val sgn = if (((rival.lap + mSeed) and 1) == 0) 1f else -1f
                        rival.mistakeLatBias = sgn * (0.9f + effectiveMistakeRate * 2.8f)
                        rival.mistakeThrottleScale = (0.88f - effectiveMistakeRate * 0.14f).coerceIn(0.70f, 0.96f)
                        rival.mistakeTimer = 0.75f + effectiveMistakeRate * 1.15f
                    }
                }
            }

            // Aim for nearby nitro boost pads on Silverstone Metro!
            if (track.boostPads.isNotEmpty() && !ms.isLoop && rival.laneCommitTimer <= 0f) {
                for (pad in track.boostPads) {
                    val dAhead = wrapProgressDelta(pad.progress - rival.progress) * track.totalLength
                    if (dAhead in 8f..68f) {
                        desiredLane = pad.lateralOffset.coerceIn(-usableHalfW, usableHalfW)
                        break
                    }
                }
            }

            // 3. "Malandragem": Slipstream / Drafting, Committed Overtakes, Dive-Bombs & Defensive Blocking!
            var trafficSpeedCap = 999f
            var draftingActive = false
            var diveBombBonus = 0f
            val carPassWidth = 3.9f

            // Defensive blocking when player is rapidly closing from behind (committed once — no illegal weaving!)
            if (!isPlayerCrashing && isRaceStarted && !ms.isLoop && aiDifficulty.defenseSkill > 0.15f) {
                val playerGapBehind = wrapProgressDelta(rival.progress - playerProgress) * track.totalLength
                if (playerGapBehind in 4.0f..26.0f && playerSpeedMs > speedNow - 3.5f) {
                    if (rival.defenseTimer <= 0f) {
                        // Look ahead for upcoming turn inside line — defend it like a seasoned pro!
                        val nextTurnIdx = (idx + 14) % count
                        val kAhead = kappa[nextTurnIdx]
                        rival.defenseLane = if (abs(kAhead) > 0.004f) {
                            (-sign(kAhead) * (usableHalfW * 0.55f)).coerceIn(-usableHalfW, usableHalfW)
                        } else {
                            // Mirror player's lane on straightaway smoothly
                            playerLateralOffset.coerceIn(-usableHalfW * 0.75f, usableHalfW * 0.75f)
                        }
                        rival.defenseTimer = 1.6f + aiDifficulty.defenseSkill * 1.1f
                    }
                    val blendDef = (aiDifficulty.defenseSkill * defAgg * 0.85f).coerceIn(0f, 0.92f)
                    desiredLane = desiredLane * (1f - blendDef) + rival.defenseLane * blendDef
                }
            }

            fun evaluateTrafficCar(otherProg: Float, otherLat: Float, otherSpeed: Float, isPlayer: Boolean) {
                val dAlong = wrapProgressDelta(otherProg - rival.progress) * track.totalLength
                if (dAlong !in -4.8f..48f) return
                val latSep = rival.lateralOffset - otherLat

                if (dAlong < 5.5f) {
                    // Side-by-side courtesy: hold firm line with clean door-to-door space
                    if (abs(latSep) < carPassWidth) {
                        val side = if (latSep >= 0f) 1f else -1f
                        desiredLane = (otherLat + side * carPassWidth).coerceIn(-usableHalfW, usableHalfW)
                    }
                    return
                }

                // Slipstream drafting behind a car on fast stretches!
                val onFastStretch = abs(kappa[idx]) < 0.0048f
                if (onFastStretch && dAlong in 7.0f..36.0f && abs(latSep) < 3.6f && aiDifficulty.slipstreamSkill > 0.1f) {
                    draftingActive = true
                    if (dAlong > 15.5f && speedNow <= otherSpeed + 9f) {
                        // Tuck right behind in the tow to gather massive slingshot speed!
                        desiredLane = otherLat.coerceIn(-usableHalfW, usableHalfW)
                        return
                    }
                }

                // Time to slingshot / overtake cleanly with HYSTERESIS (zero left-right flickering!)
                val closing = speedNow - otherSpeed
                val latToDesired = abs(otherLat - desiredLane)
                if (latToDesired < carPassWidth + 0.4f && (closing > -5f || dAlong < 20f)) {
                    val chosenSide = if (rival.laneCommitTimer > 0f && rival.committedPassSide != 0) {
                        rival.committedPassSide
                    } else {
                        val leftOpt = otherLat - carPassWidth - 0.8f
                        val rightOpt = otherLat + carPassWidth + 0.8f
                        val leftClear = leftOpt >= -usableHalfW
                        val rightClear = rightOpt <= usableHalfW
                        val nextK = kappa[(idx + 12) % count]
                        // Prefer INSIDE line of upcoming corner when overtaking (dive-bomb!)
                        val insidePref = if (abs(nextK) > 0.0035f) -sign(nextK).toInt() else 0
                        val s = when {
                            leftClear && !rightClear -> -1
                            rightClear && !leftClear -> 1
                            insidePref != 0 && (aiDifficulty.diveBombSkill * ovBold) > 0.25f -> insidePref
                            abs(leftOpt - idealLane[idx]) <= abs(rightOpt - idealLane[idx]) -> -1
                            else -> 1
                        }
                        rival.committedPassSide = s
                        rival.laneCommitTimer = 1.35f // commit smoothly — eliminates jitter!
                        s
                    }
                    desiredLane = (otherLat + chosenSide * (carPassWidth + 0.8f)).coerceIn(-usableHalfW, usableHalfW)

                    if (isPlayer && abs(kappa[(idx + 12) % count]) > 0.0045f && dAlong < 24f) {
                        diveBombBonus = maxOf(diveBombBonus, aiDifficulty.diveBombSkill * ovBold)
                    }

                    // Gentle throttle lift only if directly bumper-to-bumper behind and still blocked
                    if (dAlong < 12.5f && abs(latSep) < 2.5f && otherSpeed < speedNow) {
                        trafficSpeedCap = min(trafficSpeedCap, otherSpeed + (dAlong - 4f).coerceAtLeast(0f) * 0.8f)
                    }
                }
            }

            for (oIdx in rivals.indices) {
                if (oIdx == rIdx) continue
                val other = rivals[oIdx]
                if (other.respawnTimer > 0f) continue
                evaluateTrafficCar(other.progress, other.lateralOffset, other.speedMs, isPlayer = false)
            }
            if (!isPlayerCrashing) {
                evaluateTrafficCar(playerProgress, playerLateralOffset, playerSpeedMs, isPlayer = true)
            }

            // 4. Smart hazard avoidance (mines & oil slicks in Combat Road)
            if (isCombatMode) {
                for (h in combat.hazards) {
                    if (!h.active) continue
                    val dxH = h.position.x - rival.position.x
                    val dzH = h.position.z - rival.position.z
                    val fwdDist = dxH * ms.fwdX + dzH * ms.fwdZ
                    if (fwdDist in 3.0f..56f) {
                        val hLat = (h.position.x - ms.posX) * ms.rightX + (h.position.z - ms.posZ) * ms.rightZ
                        val dodgeMargin = 4.1f + aiDifficulty.cornerLineSkill * 1.4f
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

            // Smooth, confident lane slew rate (fast enough to pass cleanly, smooth enough to never twitch!)
            val maxLaneRate = if (cornerTightness > 0.55f) 3.4f else 5.2f
            val laneError = desiredLane - rival.plannedLane
            val laneStep = laneError.coerceIn(-maxLaneRate * dt, maxLaneRate * dt)
            rival.plannedLane = (rival.plannedLane + laneStep).coerceIn(-usableHalfW, usableHalfW)

            // 5. Steering control (loop-safe! inside 360° loop track follows pure loop centerline tangent)
            val steerTargetSpeed: Float
            val accelCmd: Float
            val brakeCmd: Float

            if (ms.isLoop && rival.loopExitGraceTimer <= 0f) {
                // Analytical lock inside the giant 360° vertical loop — cars rocket smoothly upside-down & EXIT cleanly!
                val targetLat = rival.plannedLane.coerceIn(-ms.halfWidth + 2.8f, ms.halfWidth - 2.8f)
                val latDiff = targetLat - rival.lateralOffset
                val newLat = rival.lateralOffset + latDiff * (1f - exp(-dt * 4.0).toFloat())
                val loopSpeed = (speedNow + (carAccelMs2 * 1.55f) * dt).coerceIn(64f, maxOf(carTopSpeedMs * 1.28f, 94f))
                val ds = loopSpeed * dt
                val nextProg = (rival.progress + ds * invTrackLen) % 1f
                if (rival.progress > 0.85f && nextProg < 0.15f) rival.lap += 1
                rival.progress = nextProg
                // CRITICAL: update hintSampleIdx so next tick NEVER snaps back to loop entry!
                rival.hintSampleIdx = ((nextProg * count).toInt()) % count
                track.sampleInto(nextProg, lookSample)
                rival.position = Vec3(
                    lookSample.posX + lookSample.rightX * newLat,
                    lookSample.posY + lookSample.rightY * newLat,
                    lookSample.posZ + lookSample.rightZ * newLat
                )
                rival.velX = lookSample.fwdX * loopSpeed
                rival.velZ = lookSample.fwdZ * loopSpeed
                rival.speedMs = loopSpeed
                rival.headingYawDeg = atan2(lookSample.fwdX, lookSample.fwdZ) * RAD_TO_DEG
                rival.yawDeg = rival.headingYawDeg
                rival.trackFwdX = lookSample.fwdX; rival.trackFwdY = lookSample.fwdY; rival.trackFwdZ = lookSample.fwdZ
                rival.trackRightX = lookSample.rightX; rival.trackRightY = lookSample.rightY; rival.trackRightZ = lookSample.rightZ
                rival.trackUpX = lookSample.upX; rival.trackUpY = lookSample.upY; rival.trackUpZ = lookSample.upZ
                if (!lookSample.isLoop) {
                    rival.isOnLoop = false
                    rival.loopExitGraceTimer = 0.85f
                    rival.groundY = lookSample.posY
                    rival.omegaRad = 0f
                } else {
                    rival.isOnLoop = true
                }
                rival.isBraking = false
                rival.steerVisualDeg *= exp(-dt * 8.0).toFloat()
                val circ = (2.0 * PI * car.wheelRadius).toFloat()
                rival.wheelSpinDeg = (rival.wheelSpinDeg + (loopSpeed / circ) * 360f * dt) % 360f
                continue
            }

            val lookAheadM = (17f + speedNow * 0.42f).coerceIn(17f, 46f)
            val lookProg = (proj.progress + lookAheadM * invTrackLen) % 1f
            val lookIdx = ((lookProg * count).toInt()) % count
            track.sampleInto(lookProg, lookSample)
            val aimLane = rival.plannedLane.coerceIn(-(lookSample.halfWidth - 3.2f), lookSample.halfWidth - 3.2f)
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
            val aimErrRad = atan2(aimDotRight, aimDotFwd)

            val cte = rival.lateralOffset - rival.plannedLane
            val stanleyRad = -atan2(cte * 1.15f, speedNow + 16f)

            val kBlend = kappa[idx] * 0.52f + kappa[lookIdx] * 0.48f
            val maxYawRate = (2.45f / (1f + speedNow * 0.020f)).coerceIn(0.80f, 2.30f)
            val ffOmega = -kBlend * speedNow
            val wobbleOmega = if (rival.wobbleTimer > 0f) sin(rival.wobblePhase) * 0.85f else 0f
            val fbOmega = (aimErrRad * 2.45f + stanleyRad * 1.90f) * (1.12f + (speedNow / 46f).coerceIn(0f, 0.52f))
            val targetOmega = (ffOmega + fbOmega + wobbleOmega).coerceIn(-maxYawRate, maxYawRate)

            val rawSteerVisual = (targetOmega / maxYawRate.coerceAtLeast(0.2f)).coerceIn(-1f, 1f)
            rival.steerSmoothed += (rawSteerVisual - rival.steerSmoothed) * (1f - exp(-dt * 11.5).toFloat())

            // 6. Independent per-pilot nitro usage!
            // - FACIL: rarely uses nitro when player is trailing
            // - PROFISSIONAL: uses nitro on EVERY straight!
            // - IMPLACAVEL: +1.0s extra nitro duration on every activation!
            val onStraight = abs(kBlend) < (if (aiDifficulty == AiDifficulty.PROFISSIONAL || aiDifficulty == AiDifficulty.IMPLACAVEL) 0.0052f else 0.0038f)
            val eagerStraight = aiDifficulty == AiDifficulty.PROFISSIONAL || aiDifficulty == AiDifficulty.IMPLACAVEL
            if (isRaceStarted && onStraight && speedNow > 26f && rival.nitroCharge >= nitroThresh &&
                rival.nitroActiveTimer <= 0f && rival.nitroCooldownTimer <= 0f
            ) {
                val allowedByEmpathy = easyEmpathy < 0.35f || ((mSeed + rival.lap) % 3 == 0)
                val gapToLeader = (playerTotalProgress - myTotalProg) * track.totalLength
                val shouldFire = eagerStraight || gapToLeader > -30f || draftingActive || track.hasLoop360
                if (allowedByEmpathy && shouldFire && aiDifficulty.nitroUsage > 0.2f) {
                    val baseDur = 1.15f + aiDifficulty.nitroUsage * 1.10f + (1f - nitroCdBias) * 0.25f
                    rival.nitroActiveTimer = (baseDur + aiDifficulty.extraNitroSec).coerceAtLeast(1.0f)
                    rival.nitroCharge = (rival.nitroCharge - (if (eagerStraight) 26f else 32f)).coerceAtLeast(0f)
                    rival.nitroCooldownTimer = (if (eagerStraight) 0.8f else 2.2f) * nitroCdBias + (mSeed % 4) * 0.22f
                }
            }
            if (rival.nitroActiveTimer > 0f) {
                rival.nitroActiveTimer = (rival.nitroActiveTimer - dt).coerceAtLeast(0f)
            } else {
                val regenRate = if (eagerStraight) 5.2f else (1.8f + aiDifficulty.nitroUsage * 2.2f)
                rival.nitroCharge = (rival.nitroCharge + dt * regenRate).coerceAtMost(100f)
            }

            // 7. Per-car lookahead target speed + subtle fair rubber-banding
            val gapToPlayerM = (playerTotalProgress - myTotalProg) * track.totalLength
            val rbStr = aiDifficulty.rubberBandStrength
            val rubberBand = when {
                !isRaceStarted -> 1.0f
                gapToPlayerM > 85f -> (1.0f + ((gapToPlayerM - 85f) / 340f).coerceAtMost(0.14f) * (rbStr / 0.25f).coerceIn(0.2f, 1.2f))
                gapToPlayerM < -110f -> (1.0f - ((-gapToPlayerM - 110f) / 420f).coerceAtMost(0.10f) * (rbStr / 0.25f).coerceIn(0.2f, 1.2f))
                else -> 1.0f
            }

            val draftBoost = if (draftingActive) (1f + 0.075f * aiDifficulty.slipstreamSkill) else 1f
            val nitroSpeedBoost = if (rival.nitroActiveTimer > 0f) 1.18f else 1f
            val effTopSpeed = carTopSpeedMs * rubberBand * draftBoost * nitroSpeedBoost * rival.mistakeThrottleScale

            val lookTargetSpeed = computeLookaheadTargetSpeed(
                startIdx = idx,
                maxStraightSpeed = effTopSpeed,
                aLatMax = carLatMax * (if (draftingActive) 1.02f else 1.0f),
                aBrake = carBrakeMs2,
                diveBombBonus = diveBombBonus
            )
            val offTrackFactor = if (abs(rival.lateralOffset) > ms.halfWidth) 0.78f else 1.0f
            val oilFactor = if (rival.oilSlipTimer > 0f) 0.58f else 1.0f
            steerTargetSpeed = min(lookTargetSpeed, trafficSpeedCap) * offTrackFactor * oilFactor

            val speedDiff = steerTargetSpeed - speedNow
            accelCmd = if (speedDiff > 0.3f) (speedDiff / 7.0f).coerceIn(0f, 1f) else 0f
            brakeCmd = if (speedDiff < -1.6f) ((-speedDiff - 1.6f) / 9.5f).coerceIn(0f, 1f) else 0f
            rival.isBraking = brakeCmd > 0.16f

            var fwdSpeed = rival.velX * fwdX + rival.velZ * fwdZ
            var latSpeed = rival.velX * rightX + rival.velZ * rightZ

            val nitroAccelBonus = if (rival.nitroActiveTimer > 0f) 1.45f else 1.0f
            val accelEff = carAccelMs2 * nitroAccelBonus * (if (draftingActive) 1.14f else 1.0f) * (if (fwdSpeed < 24f) 1.24f else 1.0f)
            fwdSpeed += (accelCmd * accelEff - brakeCmd * carBrakeMs2 * 1.15f) * dt
            fwdSpeed += -ms.fwdY * 9.5f * dt
            fwdSpeed -= 0.00105f * fwdSpeed * abs(fwdSpeed) * dt
            if (isRaceStarted && fwdSpeed < 6.0f) fwdSpeed += 12.0f * dt
            fwdSpeed = fwdSpeed.coerceIn(0f, maxOf(effTopSpeed, 25f))

            // Controlled hairpin drift styling for aggressive/Japanese/Australian/PRO pilots!
            val inHairpinDrift = abs(kBlend) > 0.0085f && speedNow > 24f &&
                (aiDifficulty == AiDifficulty.PROFISSIONAL || aiDifficulty == AiDifficulty.IMPLACAVEL || driftStyle > 0.62f)
            val latGrip = when {
                rival.oilSlipTimer > 0f -> 1.8f
                rival.wobbleTimer > 0f -> 4.0f
                inHairpinDrift -> (5.2f + (1f - driftStyle) * 3.8f)
                abs(kBlend) > 0.009f && speedNow > 28f -> 9.0f + car.gripScore * 3.0f
                else -> 16.5f + car.gripScore * 3.2f
            }
            latSpeed *= exp(-dt * latGrip).toFloat()

            rival.omegaRad += (targetOmega - rival.omegaRad) * (1f - exp(-dt * 11.5).toFloat())
            val driftYawLead = if (inHairpinDrift) -sign(kBlend) * driftStyle * 0.28f else 0f
            rival.headingYawDeg = wrapAngleDeg(rival.headingYawDeg - (rival.omegaRad + driftYawLead) * dt * RAD_TO_DEG)

            val newYawRad = rival.headingYawDeg * DEG_TO_RAD
            val nfX = sin(newYawRad)
            val nfZ = cos(newYawRad)
            val nrX = -cos(newYawRad)
            val nrZ = sin(newYawRad)
            rival.velX = nfX * fwdSpeed + nrX * latSpeed
            rival.velZ = nfZ * fwdSpeed + nrZ * latSpeed
            rival.speedMs = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)

            var nextX = rival.position.x + rival.velX * dt
            var nextZ = rival.position.z + rival.velZ * dt

            // Smooth barrier containment (no abrupt yaw snapping!)
            val maxAllowedLat = if (rival.airY > 0.4f || rival.wobbleTimer > 0.4f) {
                ms.halfWidth + 2.2f
            } else {
                ms.halfWidth - 1.45f
            }
            val nextLat = (nextX - ms.posX) * ms.rightX + (nextZ - ms.posZ) * ms.rightZ
            if (abs(nextLat) > maxAllowedLat) {
                val side = if (nextLat > 0f) 1f else -1f
                val pen = abs(nextLat) - maxAllowedLat
                nextX -= ms.rightX * side * pen
                nextZ -= ms.rightZ * side * pen
                val vn = rival.velX * (-ms.rightX * side) + rival.velZ * (-ms.rightZ * side)
                if (vn < 0f) {
                    rival.velX -= 1.05f * vn * (-ms.rightX * side)
                    rival.velZ -= 1.05f * vn * (-ms.rightZ * side)
                }
                val trackYaw = atan2(ms.fwdX, ms.fwdZ) * RAD_TO_DEG
                rival.headingYawDeg += wrapAngleDeg(trackYaw - rival.headingYawDeg) * (dt * 4.5f).coerceAtMost(0.25f)
                rival.omegaRad *= 0.65f
                rival.plannedLane = rival.plannedLane.coerceIn(-usableHalfW + 1.2f, usableHalfW - 1.2f)
            }

            // Airborne & flip decay from combat blasts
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
            rival.roadPitchDeg = -asin(ms.fwdY.coerceIn(-0.45f, 0.45f)) * RAD_TO_DEG
            rival.roadBankDeg = -ms.bankingRad * RAD_TO_DEG
            val bodyPitch = (if (rival.isBraking) 1.6f else if (accelCmd > 0.4f) -1.0f else 0f)
            val bodyRoll = -rival.omegaRad * (speedNow / 55f).coerceIn(0f, 1.3f) * 2.1f
            rival.pitchDeg += (rival.roadPitchDeg + bodyPitch + rival.flipPitchDeg - rival.pitchDeg) * suspDamp
            rival.rollDeg += (rival.roadBankDeg + bodyRoll + rival.flipRollDeg - rival.rollDeg) * suspDamp

            val targetSteerDeg = (-rival.steerSmoothed * 24f).coerceIn(-24f, 24f)
            rival.steerVisualDeg += (targetSteerDeg - rival.steerVisualDeg) * suspDamp
            val circ = (2.0 * PI * car.wheelRadius).toFloat()
            rival.wheelSpinDeg = (rival.wheelSpinDeg + (fwdSpeed / circ) * 360f * dt) % 360f
        }

        // 8. Smooth spring-based lateral separation between rivals (prevents teleport popping!)
        val minSep = 2.55f
        val minSepSq = minSep * minSep
        for (i in 0 until rivals.size) {
            val a = rivals[i]
            if (a.respawnTimer > 0f || a.isOnLoop) continue
            for (j in i + 1 until rivals.size) {
                val b = rivals[j]
                if (b.respawnTimer > 0f || b.isOnLoop) continue
                val dx = b.position.x - a.position.x
                val dz = b.position.z - a.position.z
                val d2 = dx * dx + dz * dz
                if (d2 in 0.001f..minSepSq) {
                    val d = sqrt(d2)
                    val nx = dx / d
                    val nz = dz / d
                    val pen = minSep - d
                    val push = pen * 0.28f
                    a.position = Vec3(a.position.x - nx * push, a.position.y, a.position.z - nz * push)
                    b.position = Vec3(b.position.x + nx * push, b.position.y, b.position.z + nz * push)
                    // Bias lateral velocity gently apart so they separate organically instead of vibrating!
                    val impulse = pen * 2.2f
                    a.velX -= nx * impulse; a.velZ -= nz * impulse
                    b.velX += nx * impulse; b.velZ += nz * impulse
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
        rival.prevPosition = rival.position
        rival.plannedLane = recLane
        rival.headingYawDeg = recYaw
        rival.yawDeg = recYaw
        rival.prevYawDeg = recYaw
        rival.velX = lookSample.fwdX * recSpeed
        rival.velZ = lookSample.fwdZ * recSpeed
        rival.speedMs = recSpeed
        rival.omegaRad = 0f
        rival.steerSmoothed = 0f
        rival.laneCommitTimer = 0f
        rival.committedPassSide = 0
        rival.defenseTimer = 0f
        rival.health = 100f
        rival.airY = 0f
        rival.airVelY = 0f
        rival.flipPitchDeg = 0f
        rival.flipRollDeg = 0f
        rival.spinAngleDeg = 0f
        rival.wobbleTimer = 0f
        rival.oilSlipTimer = 0f
        rival.spinTimer = 0f
        rival.isOnLoop = lookSample.isLoop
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
