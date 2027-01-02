package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.TrackBiome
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
                val usable = (s.halfWidth - 5.2f).coerceAtLeast(3.2f)
                val k = kappa[i]
                val bendStrength = (abs(k) / 0.011f).coerceIn(0f, 1f)
                idealLane[i] = -sign(k) * usable * 0.68f * bendStrength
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
                val usable = (samples[i].halfWidth - 5.2f).coerceAtLeast(3.2f)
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
        val maxHorizon = 320f
        val effectiveBrake = aBrake * (1f + diveBombBonus * 0.22f)

        var step = 0
        while (distAccum < maxHorizon && step < 68) {
            val s = track.samples[idx]
            val k = baseProfileCurv[idx]
            val cornerSpeed = if (s.isLoop) {
                maxStraightSpeed // Stay FLAT-OUT through the 360° vertical loop!
            } else if (k < 0.0028f) {
                maxStraightSpeed
            } else {
                val gripBoost = if (aiDifficulty == AiDifficulty.PROFISSIONAL || aiDifficulty == AiDifficulty.IMPLACAVEL) 1.18f else 1.12f
                val bankBoost = if (!s.isLoop && abs(s.bankingRad) > 0.14f) 1f + abs(s.bankingRad) * 0.85f else 1f
                sqrt((aLatMax * gripBoost * bankBoost) / k).coerceIn(16.5f, maxStraightSpeed)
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
        isPlayerCrashing: Boolean,
        totalLaps: Int = 3,
        nitroChargeUnlocked: Boolean = true,
        onRivalCrossedFinish: (AiRivalState) -> Unit = {}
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

            val myTotalProgPre = if (rival.hasFinished) {
                rival.finishTotalProgress
            } else {
                val frac = if (!rival.passedHalfway && rival.relProgress > 0.80f) rival.relProgress - 1f else rival.relProgress
                (rival.lap - 1) + frac
            }
            val playerGapM = (playerTotalProgress - myTotalProgPre) * track.totalLength
            // FACIL empathy: when the player is losing/falling behind (playerGapM < -20m), AI notices & commits more errors!
            val easyEmpathy = if (aiDifficulty == AiDifficulty.FACIL && isRaceStarted && playerGapM < -18f) {
                ((-playerGapM - 18f) / 140f).coerceIn(0f, 1f)
            } else 0f
            // Adaptive rival chase: lifts pace smoothly when player pulls ahead so races stay fierce!
            val proAdapt = if (isRaceStarted && playerGapM > 18f) {
                when (aiDifficulty) {
                    AiDifficulty.INTERMEDIARIO -> ((playerGapM - 18f) / 180f).coerceIn(0f, 0.07f)
                    AiDifficulty.PROFISSIONAL, AiDifficulty.IMPLACAVEL -> ((playerGapM - 18f) / 160f).coerceIn(0f, 0.10f)
                    AiDifficulty.FACIL -> 0f
                }
            } else 0f

            // Unlock personal pilot skill spread so top frontrunners genuinely fight for wins
            val skillPaceScale = (0.985f + (personalSkill - 0.94f) * 0.45f).coerceIn(0.97f, 1.03f)
            val effectivePace = (aiDifficulty.paceFactor * (1f + proAdapt) - easyEmpathy * 0.14f).coerceIn(0.76f, 1.07f)
            val carTopSpeedMs = (car.topSpeedKmh / 3.6f) * effectivePace * skillPaceScale
            val powerToWeight = (car.horsepower.toFloat() / car.weightKg.toFloat()).coerceIn(0.11f, 0.65f)
            val carAccelMs2 = (8.2f + powerToWeight * 25.0f) * aiDifficulty.accelUsage.coerceAtMost(1.10f) * (0.96f + car.accelScore * 0.14f) * (1f - easyEmpathy * 0.16f)
            val carBrakeMs2 = (13.4f + car.gripScore * 5.2f) * aiDifficulty.brakePrecision.coerceAtMost(1.08f) * brakeAgg
            // Match player lateral grip baseline (14.4 + gripScore * 4.2) so AI can hold competitive corner speeds!
            val carLatMax = (14.0f + car.gripScore * 4.9f) * trackGrip * aiDifficulty.gripUsage.coerceAtMost(1.10f)

            if (rival.respawnTimer > 0f) {
                rival.respawnTimer = (rival.respawnTimer - dt).coerceAtLeast(0f)
                if (rival.respawnTimer == 0f) {
                    resetRivalOnTrack(rival)
                }
                continue
            }

            if (rival.oilSlipTimer > 0f) rival.oilSlipTimer = (rival.oilSlipTimer - dt).coerceAtLeast(0f)
            if (rival.scarletEnergyTimer > 0f) rival.scarletEnergyTimer = (rival.scarletEnergyTimer - dt).coerceAtLeast(0f)
            if (rival.blastRecoveryTimer > 0f) rival.blastRecoveryTimer = (rival.blastRecoveryTimer - dt).coerceAtLeast(0f)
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
            if (rival.collisionYieldTimer > 0f) rival.collisionYieldTimer = (rival.collisionYieldTimer - dt).coerceAtLeast(0f)
            if (rival.collisionYieldTimer <= 0f) rival.collisionDodgeBias *= exp(-dt * 5.0).toFloat()
            if (rival.boostPadCooldown > 0f) rival.boostPadCooldown = (rival.boostPadCooldown - dt).coerceAtLeast(0f)
            if (rival.loopExitGraceTimer > 0f) rival.loopExitGraceTimer = (rival.loopExitGraceTimer - dt).coerceAtLeast(0f)
            if (rival.nitroCooldownTimer > 0f) rival.nitroCooldownTimer = (rival.nitroCooldownTimer - dt).coerceAtLeast(0f)

            // 1. 3D Local spline projection (handles Suzuka bridge & Silverstone 360° loop cleanly!)
            track.projectInto(rival.position.x, rival.position.y, rival.position.z, rival.hintSampleIdx, proj)
            rival.hintSampleIdx = proj.sampleIndex
            val ms = proj.sample
            val prevRel = rival.relProgress
            val currRel = track.relativeProgress(proj.progress)
            rival.progress = proj.progress
            if (currRel in 0.38f..0.68f) rival.passedHalfway = true
            if (rival.passedHalfway && prevRel > 0.80f && currRel < 0.20f) {
                rival.passedHalfway = false
                if (!rival.hasFinished) {
                    if (rival.lap >= totalLaps) {
                        onRivalCrossedFinish(rival)
                    } else {
                        rival.lap += 1
                    }
                }
            }
            rival.relProgress = currRel
            rival.lateralOffset = proj.lateralOffset
            rival.groundY = proj.groundY

            // Store track 3D orthonormal frame for upside-down rendering in 360° loop!
            rival.trackFwdX = ms.fwdX; rival.trackFwdY = ms.fwdY; rival.trackFwdZ = ms.fwdZ
            rival.trackRightX = ms.rightX; rival.trackRightY = ms.rightY; rival.trackRightZ = ms.rightZ
            rival.trackUpX = ms.upX; rival.trackUpY = ms.upY; rival.trackUpZ = ms.upZ
            rival.isOnLoop = ms.isLoop

            val idx = proj.sampleIndex
            val speedNow = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)
            val usableHalfW = (ms.halfWidth - 4.8f).coerceAtLeast(3.0f)
            val myTotalProg = if (rival.hasFinished) {
                rival.finishTotalProgress
            } else {
                val frac = if (!rival.passedHalfway && currRel > 0.80f) currRel - 1f else currRel
                (rival.lap - 1) + frac
            }

            // Check Silverstone Nitro Boost Pads!
            if (track.boostPads.isNotEmpty() && rival.boostPadCooldown <= 0f) {
                for (pad in track.boostPads) {
                    val dp = abs(wrapProgressDelta(rival.progress - pad.progress)) * track.totalLength
                    if (dp <= pad.halfLength + 1.5f && abs(rival.lateralOffset - pad.lateralOffset) <= pad.halfWidth + 1.6f) {
                        if (nitroChargeUnlocked) {
                            rival.nitroCharge = (rival.nitroCharge + 48f).coerceAtMost(100f)
                            rival.nitroActiveTimer = 1.65f
                        }
                        rival.boostPadCooldown = 1.0f
                        break
                    }
                }
            }

            // 2. Personalized racing line per pilot (breaks "ant colony" with genuine spread & dynamic weaving!)
            val cornerTightness = (abs(kappa[idx]) / 0.0085f).coerceIn(0f, 1f)
            val baseLine = idealLane[idx] * ((0.38f + aiDifficulty.cornerLineSkill * 0.56f) * apexCut).coerceIn(0.22f, 1.08f)
            val pilotPhase = (rival.progress * 6.283185f * 2.0f) + mSeed * 0.73f
            val dynamicRoam = sin(pilotPhase) * usableHalfW * 0.16f
            val personalStraightBias = ((p?.lineOffsetBias ?: 0f) * usableHalfW * 0.68f) + dynamicRoam
            var desiredLane = baseLine * (0.65f + cornerTightness * 0.35f) +
                (personalStraightBias + rival.targetLane * 0.30f) * (1f - cornerTightness * 0.62f)

            val isSteepBank = abs(ms.bankingRad) > 0.16f && !ms.isLoop
            if (isSteepBank) {
                if (ms.isHalfBowl) {
                    // Half-banked bowl: bots pick cleanly between the flat right lane and mid-lower curved left bowl!
                    val grooveTarget = ((p?.lineOffsetBias ?: 0f) * usableHalfW * 0.55f) + usableHalfW * 0.08f
                    desiredLane = desiredLane * 0.35f + grooveTarget * 0.65f
                } else {
                    val bankStrength = ((abs(ms.bankingRad) - 0.14f) / 0.34f).coerceIn(0f, 1f)
                    val grooveTarget = -sign(ms.bankingRad) * usableHalfW * 0.24f +
                        ((p?.lineOffsetBias ?: 0f) * usableHalfW * 0.26f)
                    val grooveBlend = 0.58f + bankStrength * 0.32f
                    desiredLane = desiredLane * (1f - grooveBlend) + grooveTarget * grooveBlend
                }
            }
            if (abs(rival.collisionDodgeBias) > 0.1f) {
                val dodgeW = if (rival.collisionYieldTimer > 0f) 1f else 0.35f
                desiredLane += rival.collisionDodgeBias * dodgeW
            }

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

            fun isCandidateLaneClear(candidateLat: Float, skipSelfIdx: Int): Boolean {
                if (abs(candidateLat) > usableHalfW) return false
                for (kIdx in rivals.indices) {
                    if (kIdx == skipSelfIdx) continue
                    val c = rivals[kIdx]
                    if (c.respawnTimer > 0f) continue
                    val da = wrapProgressDelta(c.progress - rival.progress) * track.totalLength
                    if (da in -3.5f..22f && abs(c.lateralOffset - candidateLat) < 3.0f) return false
                }
                if (!isPlayerCrashing) {
                    val daP = wrapProgressDelta(playerProgress - rival.progress) * track.totalLength
                    if (daP in -3.5f..22f && abs(playerLateralOffset - candidateLat) < 3.0f) return false
                }
                return true
            }

            fun evaluateTrafficCar(otherProg: Float, otherLat: Float, otherSpeed: Float, isPlayer: Boolean) {
                val dAlong = wrapProgressDelta(otherProg - rival.progress) * track.totalLength
                if (dAlong !in -5.2f..56f) return
                val latSep = rival.lateralOffset - otherLat

                if (dAlong < 6.2f) {
                    // Side-by-side clean door-to-door spacing
                    if (abs(latSep) < carPassWidth) {
                        val side = if (latSep >= 0f) 1f else -1f
                        desiredLane = (otherLat + side * carPassWidth).coerceIn(-usableHalfW, usableHalfW)
                    }
                    return
                }

                // Slipstream drafting behind a car on fast stretches!
                val onFastStretch = abs(kappa[idx]) < 0.0048f
                if (onFastStretch && dAlong in 10.0f..38f && abs(latSep) < 3.4f && aiDifficulty.slipstreamSkill > 0.1f) {
                    draftingActive = true
                    if (dAlong > 21.0f && speedNow <= otherSpeed + 6f) {
                        desiredLane = otherLat.coerceIn(-usableHalfW, usableHalfW)
                        return
                    }
                }

                // Proactive multi-car-aware overtaking with lane clearance check!
                val closing = speedNow - otherSpeed
                val latToDesired = abs(otherLat - desiredLane)
                if (latToDesired < carPassWidth + 0.6f && (closing > -7f || dAlong < 28f)) {
                    val leftOpt = otherLat - carPassWidth - 1.1f
                    val rightOpt = otherLat + carPassWidth + 1.1f
                    val leftClear = isCandidateLaneClear(leftOpt, rIdx)
                    val rightClear = isCandidateLaneClear(rightOpt, rIdx)

                    val chosenSide = if (rival.laneCommitTimer > 0f && rival.committedPassSide != 0) {
                        val prevOpt = otherLat + rival.committedPassSide * (carPassWidth + 1.1f)
                        if (isCandidateLaneClear(prevOpt, rIdx)) rival.committedPassSide
                        else if (leftClear) -1
                        else if (rightClear) 1
                        else rival.committedPassSide
                    } else {
                        val nextK = kappa[(idx + 12) % count]
                        val insidePref = if (abs(nextK) > 0.0035f) -sign(nextK).toInt() else 0
                        val s = when {
                            leftClear && !rightClear -> -1
                            rightClear && !leftClear -> 1
                            !leftClear && !rightClear -> if (otherLat > 0f) -1 else 1
                            insidePref != 0 && (aiDifficulty.diveBombSkill * ovBold) > 0.25f -> insidePref
                            abs(leftOpt - idealLane[idx]) <= abs(rightOpt - idealLane[idx]) -> -1
                            else -> 1
                        }
                        rival.committedPassSide = s
                        rival.laneCommitTimer = 1.45f
                        s
                    }
                    desiredLane = (otherLat + chosenSide * (carPassWidth + 1.1f)).coerceIn(-usableHalfW, usableHalfW)

                    if (isPlayer && abs(kappa[(idx + 12) % count]) > 0.0045f && dAlong < 24f) {
                        diveBombBonus = maxOf(diveBombBonus, aiDifficulty.diveBombSkill * ovBold)
                    }

                    // Active bumper-to-bumper speed cap so trailing cars NEVER plow through the car ahead
                    if (dAlong < 17.5f && abs(latSep) < 2.85f && otherSpeed < speedNow + 4f) {
                        val gapMargin = (dAlong - 6.2f).coerceAtLeast(0f)
                        trafficSpeedCap = min(trafficSpeedCap, (otherSpeed - 2.0f + gapMargin * 0.55f).coerceAtLeast(10f))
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

            val maxAllowedLane = if (isSteepBank) usableHalfW * 0.58f else usableHalfW
            desiredLane = desiredLane.coerceIn(-maxAllowedLane, maxAllowedLane)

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
                // Analytical lock inside the giant 360° vertical loop with individual pace & lane dodging!
                val maxLoopLat = RacePhysicsEngine.maxLoopLateralOffset(ms.halfWidth)
                val targetLat = rival.plannedLane.coerceIn(-maxLoopLat, maxLoopLat)
                val latDiff = targetLat - rival.lateralOffset
                val newLat = (rival.lateralOffset + latDiff * (1f - exp(-dt * 5.0).toFloat())).coerceIn(-maxLoopLat, maxLoopLat)
                val loopMax = min(carTopSpeedMs * 1.15f, trafficSpeedCap.coerceAtLeast(52f))
                val loopMinFloor = maxOf(46f, min(speedNow, 62f))
                val loopSpeed = (speedNow + (carAccelMs2 * 1.45f) * dt).coerceIn(loopMinFloor, maxOf(loopMax, loopMinFloor))
                val ds = loopSpeed * dt
                val nextProg = (rival.progress + ds * invTrackLen) % 1f
                val prevLoopRel = rival.relProgress
                val nextLoopRel = track.relativeProgress(nextProg)
                if (nextLoopRel in 0.38f..0.68f) rival.passedHalfway = true
                if (rival.passedHalfway && prevLoopRel > 0.80f && nextLoopRel < 0.20f) {
                    rival.passedHalfway = false
                    if (!rival.hasFinished) {
                        if (rival.lap >= totalLaps) onRivalCrossedFinish(rival) else rival.lap += 1
                    }
                }
                rival.progress = nextProg
                rival.relProgress = nextLoopRel
                rival.lateralOffset = newLat
                rival.hintSampleIdx = track.sampleIndexForProgress(nextProg)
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
            val lookIdx = track.sampleIndexForProgress(lookProg)
            track.sampleInto(lookProg, lookSample)
            val lookSteepBank = abs(lookSample.bankingRad) > 0.16f && !lookSample.isLoop
            val lookLimit = if (lookSteepBank) (lookSample.halfWidth - 4.6f) * 0.60f else (lookSample.halfWidth - 4.6f)
            val aimLane = rival.plannedLane.coerceIn(-lookLimit, lookLimit)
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

            val kBlend = kappa[idx] * 0.56f + kappa[lookIdx] * 0.44f
            // Physical lateral-G yaw-rate limit: high speed MUST take wider arcs, NEVER impossible snap turns!
            val physMaxOmega = (carLatMax * 1.06f / speedNow.coerceAtLeast(9.0f)).coerceIn(0.24f, 1.85f)
            val maxYawRate = if (rival.wobbleTimer > 0f) maxOf(physMaxOmega, 1.15f) else physMaxOmega
            val ffOmega = -kBlend * speedNow
            val wobbleOmega = if (rival.wobbleTimer > 0f) sin(rival.wobblePhase) * 0.85f else 0f
            val fbOmega = (aimErrRad * 2.15f + stanleyRad * 1.55f) * (1.02f + (speedNow / 68f).coerceIn(0f, 0.28f))
            val targetOmega = (ffOmega + fbOmega + wobbleOmega).coerceIn(-maxYawRate, maxYawRate)

            val rawSteerVisual = (targetOmega / maxYawRate.coerceAtLeast(0.2f)).coerceIn(-1f, 1f)
            rival.steerSmoothed += (rawSteerVisual - rival.steerSmoothed) * (1f - exp(-dt * 10.5).toFloat())

            // 6. Independent per-pilot nitro usage!
            // - FACIL: rarely uses nitro when player is trailing
            // - INTERMEDIARIO/PROFISSIONAL: fires nitro confidently on straights!
            // - IMPLACAVEL: +1.2s extra nitro duration on every activation!
            val eagerStraight = aiDifficulty != AiDifficulty.FACIL
            val onStraight = abs(kBlend) < (if (aiDifficulty == AiDifficulty.PROFISSIONAL || aiDifficulty == AiDifficulty.IMPLACAVEL) 0.0056f else if (eagerStraight) 0.0048f else 0.0038f)
            if (isRaceStarted && onStraight && speedNow > 24f && rival.nitroCharge >= nitroThresh &&
                rival.nitroActiveTimer <= 0f && rival.nitroCooldownTimer <= 0f
            ) {
                val allowedByEmpathy = easyEmpathy < 0.35f || ((mSeed + rival.lap) % 3 == 0)
                val gapToLeader = (playerTotalProgress - myTotalProg) * track.totalLength
                val shouldFire = eagerStraight || gapToLeader > -30f || draftingActive || track.hasLoop360
                if (allowedByEmpathy && shouldFire && aiDifficulty.nitroUsage > 0.2f) {
                    val baseDur = 1.25f + aiDifficulty.nitroUsage * 1.15f + (1f - nitroCdBias) * 0.25f
                    rival.nitroActiveTimer = (baseDur + aiDifficulty.extraNitroSec).coerceAtLeast(1.1f)
                    rival.nitroCharge = (rival.nitroCharge - (if (eagerStraight) 24f else 30f)).coerceAtLeast(0f)
                    rival.nitroCooldownTimer = (if (eagerStraight) 0.65f else 2.0f) * nitroCdBias + (mSeed % 4) * 0.18f
                }
            }
            if (rival.nitroActiveTimer > 0f) {
                rival.nitroActiveTimer = (rival.nitroActiveTimer - dt).coerceAtLeast(0f)
            } else if (nitroChargeUnlocked) {
                val regenRate = when (aiDifficulty) {
                    AiDifficulty.IMPLACAVEL -> 6.4f
                    AiDifficulty.PROFISSIONAL -> 5.8f
                    AiDifficulty.INTERMEDIARIO -> 4.6f
                    AiDifficulty.FACIL -> 2.4f
                }
                rival.nitroCharge = (rival.nitroCharge + dt * regenRate).coerceAtMost(100f)
            }

            // 7. Per-car lookahead target speed + responsive catch-up rubber band so strong leaders stay ahead
            val gapToPlayerM = (playerTotalProgress - myTotalProg) * track.totalLength
            val rbStr = aiDifficulty.rubberBandStrength
            val rubberBand = when {
                !isRaceStarted -> 1.0f
                gapToPlayerM > 55f -> (1.0f + ((gapToPlayerM - 55f) / 280f).coerceAtMost(0.09f) * (rbStr / 0.22f).coerceIn(0.4f, 1.15f))
                gapToPlayerM < -180f -> (1.0f - ((-gapToPlayerM - 180f) / 500f).coerceAtMost(0.04f) * (rbStr / 0.24f).coerceIn(0.25f, 1.0f))
                else -> 1.0f
            }

            val draftBoost = if (draftingActive) (1f + 0.06f * aiDifficulty.slipstreamSkill) else 1f
            val nitroSpeedBoost = if (rival.nitroActiveTimer > 0f) 1.14f else 1f
            val rawCarMaxMs = car.topSpeedKmh / 3.6f
            val paceCeiling = if (aiDifficulty == AiDifficulty.PROFISSIONAL || aiDifficulty == AiDifficulty.IMPLACAVEL) effectivePace.coerceAtLeast(1.0f) else 1.02f
            val effTopSpeed = (carTopSpeedMs * rubberBand * draftBoost * nitroSpeedBoost * rival.mistakeThrottleScale)
                .coerceAtMost(rawCarMaxMs * paceCeiling * draftBoost * nitroSpeedBoost)

            val lookTargetSpeed = computeLookaheadTargetSpeed(
                startIdx = idx,
                maxStraightSpeed = effTopSpeed,
                aLatMax = carLatMax * (if (draftingActive) 1.02f else 1.0f),
                aBrake = carBrakeMs2,
                diveBombBonus = diveBombBonus
            )
            val offTrackFactor = if (abs(rival.lateralOffset) > ms.halfWidth) 0.78f else 1.0f
            val oilFactor = if (rival.oilSlipTimer > 0f) 0.58f else 1.0f
            val blastDragFactor = if (rival.blastRecoveryTimer > 0f) {
                (1f - (rival.blastRecoveryTimer / 1.55f).coerceIn(0f, 1f) * 0.55f).coerceIn(0.45f, 1f)
            } else 1.0f
            steerTargetSpeed = min(lookTargetSpeed, trafficSpeedCap) * offTrackFactor * oilFactor * blastDragFactor

            val speedDiff = steerTargetSpeed - speedNow
            var rawAccel = if (speedDiff > 0.15f) (speedDiff / 2.2f).coerceIn(0f, 1f) else 0f
            // Only brake when genuinely overspeeding into a tight corner — lift off throttle on gentle sweepers!
            var rawBrake = if (speedDiff < -6.8f) ((-speedDiff - 6.8f) / 9.2f).coerceIn(0f, 1f) else 0f

            // Track wedged/stuck state after collision so bots smoothly back off and clear out instead of pushing forever!
            if (isRaceStarted && speedNow < 5.5f && rival.respawnTimer <= 0f) {
                rival.collisionStuckTimer += dt
            } else {
                rival.collisionStuckTimer = (rival.collisionStuckTimer - dt * 2.5f).coerceAtLeast(0f)
            }
            if (rival.collisionYieldTimer > 0f) {
                rawAccel *= 0.22f
                if (speedNow < 14f) rawBrake = maxOf(rawBrake, 0.36f)
            }
            if (rival.collisionStuckTimer > 0.70f) {
                // Gently kick away laterally toward open lane and clear jam cleanly
                val escapeSide = if (rival.lateralOffset > 0f) -1f else 1f
                rival.plannedLane = (rival.lateralOffset + escapeSide * 4.5f).coerceIn(-usableHalfW, usableHalfW)
                rival.collisionDodgeBias = escapeSide * 4.5f
                rival.collisionYieldTimer = maxOf(rival.collisionYieldTimer, 0.35f)
                rival.velX += ms.rightX * escapeSide * 5.2f * dt
                rival.velZ += ms.rightZ * escapeSide * 5.2f * dt
                if (rival.collisionStuckTimer > 2.2f) {
                    resetRivalOnTrack(rival)
                    rival.collisionStuckTimer = 0f
                    continue
                }
            }
            accelCmd = rawAccel
            brakeCmd = rawBrake
            rival.isBraking = brakeCmd > 0.18f

            var fwdSpeed = rival.velX * fwdX + rival.velZ * fwdZ
            var latSpeed = rival.velX * rightX + rival.velZ * rightZ

            // Real-time longitudinal physics matching player: P/v power limit, tire traction clamp & calibrated aero drag!
            val rMassKg = car.weightKg.toFloat()
            val rPowerW = car.horsepower * 745.7f * 0.87f * aiDifficulty.accelUsage.coerceAtMost(1.10f) * (1f - easyEmpathy * 0.14f) * blastDragFactor
            val rVmaxRaw = (car.topSpeedKmh / 3.6f).coerceAtLeast(35f)
            val rCdA = (((rPowerW / rVmaxRaw - 0.015f * rMassKg * 9.81f).coerceAtLeast(320f)) / (0.5f * 1.225f * rVmaxRaw * rVmaxRaw)).coerceIn(0.46f, 1.35f)
            val rTractionMax = (1.16f + car.gripScore * 0.24f) * 9.81f
            val rPowerAccel = (rPowerW / (rMassKg * fwdSpeed.coerceAtLeast(12f))).coerceAtMost(rTractionMax)
            val rNitroAccel = if (rival.nitroActiveTimer > 0f) 7.8f else 0f
            val rDraftDragScale = if (draftingActive) 0.72f else 1.0f
            val rAeroDecel = (0.5f * 1.225f * rCdA * rDraftDragScale * fwdSpeed * abs(fwdSpeed)) / rMassKg
            val rRollDecel = (if (abs(rival.lateralOffset) > ms.halfWidth) 0.09f else 0.015f) * 9.81f
            val rBrakeDecel = brakeCmd * carBrakeMs2 * 1.10f
            fwdSpeed += (accelCmd * rPowerAccel + rNitroAccel - rBrakeDecel - rAeroDecel - rRollDecel) * dt
            fwdSpeed += -ms.fwdY * 9.81f * dt
            // Do NOT blindly shove forward at low speed while yielding from a collision!
            if (isRaceStarted && fwdSpeed < 4.5f && accelCmd > 0.2f && rival.collisionYieldTimer <= 0f) {
                fwdSpeed += (7.2f * accelCmd) * dt
            }
            fwdSpeed = fwdSpeed.coerceIn(0f, maxOf(effTopSpeed * 1.05f, 25f))

            // Expressive controlled power-slide drifting through corners instead of riding on rails!
            val latAccelDemand = abs(kBlend) * speedNow * speedNow
            val driftThreshold = carLatMax * (0.50f - driftStyle * 0.14f)
            val inCornerDrift = abs(kBlend) > 0.0032f && speedNow > 16f && latAccelDemand > driftThreshold && rival.oilSlipTimer <= 0f
            val latGrip = when {
                rival.oilSlipTimer > 0f -> 1.55f
                rival.wobbleTimer > 0f -> (1.9f + (1f - (rival.wobbleTimer / 1.2f).coerceIn(0f, 1f)) * 2.3f)
                inCornerDrift -> (2.2f + (1f - driftStyle) * 1.2f)
                abs(kBlend) > 0.0068f && speedNow > 22f -> 5.8f + car.gripScore * 2.4f
                else -> 12.2f + car.gripScore * 2.8f
            }
            // Kick rear smoothly outward during committed corner drift so slip angle & tire smoke look thrilling!
            if (inCornerDrift && fwdSpeed > 14f) {
                val slipKick = -sign(kBlend) * ((latAccelDemand - driftThreshold) / carLatMax).coerceIn(0f, 1.05f) * (6.2f + driftStyle * 4.2f)
                latSpeed += slipKick * dt
                // Slight natural drift speed scrub
                fwdSpeed = (fwdSpeed - abs(latSpeed) * 0.11f * dt).coerceAtLeast(10f)
            }
            latSpeed *= exp(-dt * latGrip).toFloat()

            // When recently hit sideways (wobbleTimer > 0), soften AI steering snap so impact torque genuinely spins the car!
            val yawBlendRate = when {
                rival.wobbleTimer > 0f -> (2.2 + (1.0 - (rival.wobbleTimer / 1.2).coerceIn(0.0, 1.0)) * 4.0)
                inCornerDrift -> 7.2
                else -> 9.8
            }
            rival.omegaRad += (targetOmega - rival.omegaRad) * (1f - exp(-dt * yawBlendRate).toFloat())
            // Cap actual heading rotation strictly to physical yaw limit outside collisions
            if (rival.wobbleTimer <= 0f && rival.oilSlipTimer <= 0f) {
                rival.omegaRad = rival.omegaRad.coerceIn(-physMaxOmega, physMaxOmega)
            }
            rival.headingYawDeg = wrapAngleDeg(rival.headingYawDeg - rival.omegaRad * dt * RAD_TO_DEG)

            val newYawRad = rival.headingYawDeg * DEG_TO_RAD
            val nfX = sin(newYawRad)
            val nfZ = cos(newYawRad)
            val nrX = -cos(newYawRad)
            val nrZ = sin(newYawRad)
            rival.velX = nfX * fwdSpeed + nrX * latSpeed
            rival.velZ = nfZ * fwdSpeed + nrZ * latSpeed
            rival.speedMs = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)

            rival.slipAngleDeg = if (rival.speedMs > 10f) {
                (atan2(latSpeed, fwdSpeed.coerceAtLeast(1f)) * RAD_TO_DEG).coerceIn(-38f, 38f)
            } else 0f
            rival.isDrifting = abs(rival.slipAngleDeg) > 7.5f && rival.speedMs > 15f && rival.oilSlipTimer <= 0f

            var nextX = rival.position.x + rival.velX * dt
            var nextZ = rival.position.z + rival.velZ * dt

            // EXACT same 4-corner guardrail/fence barrier containment as player (side-aware on half-banked bowls!)
            val wallDistLeft = RacePhysicsEngine.barrierWallFaceDistSide(ms, isLeft = true, biome = track.theme.biome)
            val wallDistRight = RacePhysicsEngine.barrierWallFaceDistSide(ms, isLeft = false, biome = track.theme.biome)
            val botHalfW = (car.trackHalfWidth + 0.08f).coerceIn(0.95f, 1.18f)
            val botHalfL = 2.26f
            val fLenWall = sqrt(ms.fwdX * ms.fwdX + ms.fwdZ * ms.fwdZ).coerceAtLeast(1e-4f)
            val flatRightX = -ms.fwdZ / fLenWall
            val flatRightZ = ms.fwdX / fLenWall
            val isMsHalfBowl = ms.isHalfBowl
            val wallCosInv = if (isSteepBank && !isMsHalfBowl) (1f / cos(ms.bankingRad).coerceAtLeast(0.75f)) else 1f
            val centerLat = ((nextX - ms.posX) * flatRightX + (nextZ - ms.posZ) * flatRightZ) * wallCosInv
            var maxPen = 0f
            var hitSide = 0f
            for (cIdx in 0 until 4) {
                val lx = if (cIdx % 2 == 0) botHalfW else -botHalfW
                val lz = if (cIdx < 2) botHalfL else -botHalfL
                val rx = nrX * lx + nfX * lz
                val rz = nrZ * lx + nfZ * lz
                val cornerLat = centerLat + (rx * flatRightX + rz * flatRightZ) * wallCosInv
                val limit = if (cornerLat < 0f) wallDistLeft else wallDistRight
                if (abs(cornerLat) > limit) {
                    val pen = abs(cornerLat) - limit
                    if (pen > maxPen) {
                        maxPen = pen
                        hitSide = if (cornerLat > 0f) 1f else -1f
                    }
                }
            }
            if (maxPen > 0f) {
                val nx = -ms.rightX * hitSide
                val nz = -ms.rightZ * hitSide
                val tx = -nz
                val tz = nx
                nextX += nx * (maxPen + 0.02f)
                nextZ += nz * (maxPen + 0.02f)
                val vn = rival.velX * nx + rival.velZ * nz
                val vt = rival.velX * tx + rival.velZ * tz
                if (vn < 0f) {
                    val impactSpeed = -vn
                    val totalSpeed = maxOf(rival.speedMs, 0.1f)
                    val impactAngleDeg = asin((impactSpeed / totalSpeed).coerceIn(0f, 1f)) * RAD_TO_DEG
                    val isGlancing = impactAngleDeg < 48f || impactSpeed < 22.0f
                    val rest = if (isGlancing) 0.12f else 0.24f
                    rival.velX -= (1f + rest) * vn * nx
                    rival.velZ -= (1f + rest) * vn * nz
                    val scrub = if (isGlancing) (0.015f * dt * 60f).coerceAtMost(0.06f) else 0.10f
                    rival.velX -= vt * scrub * tx
                    rival.velZ -= vt * scrub * tz
                    rival.speedMs = sqrt(rival.velX * rival.velX + rival.velZ * rival.velZ)
                }
                val trackYaw = atan2(ms.fwdX, ms.fwdZ) * RAD_TO_DEG
                rival.headingYawDeg += wrapAngleDeg(trackYaw - rival.headingYawDeg) * (dt * 4.5f).coerceAtMost(0.25f)
                rival.omegaRad *= 0.65f
                rival.plannedLane = rival.plannedLane.coerceIn(-usableHalfW + 1.2f, usableHalfW - 1.2f)
            }

            // Realistic airborne tumble & bounce from combat blasts (real angular velocity!)
            val rivalTilted = abs(rival.flipRollDeg) > 10f || abs(rival.flipPitchDeg) > 10f ||
                abs(rival.flipAngVelRollDeg) > 8f || abs(rival.flipAngVelPitchDeg) > 8f
            if (rival.airY > 0.001f || rival.airVelY > 0.05f || rivalTilted) {
                if (rival.airY > 0.001f || rival.airVelY > 0.05f) {
                    rival.airVelY -= 19.8f * dt
                    rival.airY += rival.airVelY * dt
                }
                rival.flipRollDeg += rival.flipAngVelRollDeg * dt
                rival.flipPitchDeg += rival.flipAngVelPitchDeg * dt
                rival.flipAngVelRollDeg *= exp(-dt * 0.85).toFloat()
                rival.flipAngVelPitchDeg *= exp(-dt * 0.95).toFloat()
                if (rival.airY <= 0f) {
                    rival.airY = 0f
                    if (rival.airVelY < -2.6f) {
                        rival.airVelY = -rival.airVelY * 0.34f
                        rival.flipAngVelRollDeg *= 0.60f
                        rival.flipAngVelPitchDeg *= 0.58f
                    } else {
                        rival.airVelY = 0f
                        rival.flipRollDeg = wrapAngleDeg(rival.flipRollDeg) * exp(-dt * 7.2).toFloat()
                        rival.flipPitchDeg = wrapAngleDeg(rival.flipPitchDeg) * exp(-dt * 7.2).toFloat()
                        rival.flipAngVelRollDeg *= exp(-dt * 10.0).toFloat()
                        rival.flipAngVelPitchDeg *= exp(-dt * 10.0).toFloat()
                    }
                }
            } else {
                rival.flipRollDeg *= exp(-dt * 8.0).toFloat()
                rival.flipPitchDeg *= exp(-dt * 8.0).toFloat()
            }

            val rivalFlipLift = if (abs(rival.flipPitchDeg) > 6f || abs(rival.flipRollDeg) > 6f) {
                RacePhysicsEngine.rolloverGroundLift(rival.flipPitchDeg, rival.flipRollDeg)
            } else 0f
            rival.position = Vec3(nextX, proj.groundY + 0.03f + rival.airY + rivalFlipLift, nextZ)
            rival.yawDeg = rival.headingYawDeg + rival.spinAngleDeg
            rival.roadPitchDeg = -asin(ms.fwdY.coerceIn(-0.45f, 0.45f)) * RAD_TO_DEG
            val localBankRad = if (isMsHalfBowl) {
                InterlagosTrack.halfBowlSlopeRad(rival.lateralOffset, ms.halfWidth, ms.bankingRad)
            } else ms.bankingRad
            rival.roadBankDeg = -localBankRad * RAD_TO_DEG
            val bodyPitch = (if (rival.isBraking) 1.6f else if (accelCmd > 0.4f) -1.0f else 0f)
            val bodyRoll = -rival.omegaRad * (speedNow / 55f).coerceIn(0f, 1.3f) * 2.1f
            rival.pitchDeg += (rival.roadPitchDeg + bodyPitch + rival.flipPitchDeg - rival.pitchDeg) * suspDamp
            rival.rollDeg += (rival.roadBankDeg + bodyRoll + rival.flipRollDeg - rival.rollDeg) * suspDamp

            // Counter-steer front wheels visually against the rear slide during AI drifts!
            val counterSteer = if (rival.isDrifting) (rival.slipAngleDeg * 0.92f) else 0f
            val targetSteerDeg = (-rival.steerSmoothed * 22f + counterSteer).coerceIn(-28f, 28f)
            rival.steerVisualDeg += (targetSteerDeg - rival.steerVisualDeg) * suspDamp
            val circ = (2.0 * PI * car.wheelRadius).toFloat()
            rival.wheelSpinDeg = (rival.wheelSpinDeg + (fwdSpeed / circ) * 360f * dt) % 360f
        }

        // 8. Solid aligned AI-to-AI 2D rigid-body collisions (same mass/inertia/friction solver as player!)
        val loopLatMin = 2.28f
        val loopLongMin = 4.75f
        val aiColBuf = FloatArray(16)
        for (i in 0 until rivals.size) {
            val a = rivals[i]
            if (a.respawnTimer > 0f) continue
            for (j in i + 1 until rivals.size) {
                val b = rivals[j]
                if (b.respawnTimer > 0f) continue

                if (a.isOnLoop && b.isOnLoop) {
                    val dArc = wrapProgressDelta(b.progress - a.progress) * track.totalLength
                    val dLat = b.lateralOffset - a.lateralOffset
                    if (abs(dArc) < loopLongMin && abs(dLat) < loopLatMin) {
                        val penLat = loopLatMin - abs(dLat)
                        val penLong = loopLongMin - abs(dArc)
                        val maxLat = RacePhysicsEngine.maxLoopLateralOffset(track.samples[a.hintSampleIdx.coerceIn(0, count - 1)].halfWidth)
                        if (penLat <= penLong) {
                            val sgn = if (dLat >= 0f) 1f else -1f
                            val shift = penLat * 0.52f
                            a.lateralOffset = (a.lateralOffset - sgn * shift).coerceIn(-maxLat, maxLat)
                            b.lateralOffset = (b.lateralOffset + sgn * shift).coerceIn(-maxLat, maxLat)
                            a.plannedLane = a.lateralOffset
                            b.plannedLane = b.lateralOffset
                        } else {
                            val sgn = if (dArc >= 0f) 1f else -1f
                            val dP = (sgn * penLong * 0.50f) * invTrackLen
                            a.progress = (a.progress - dP + 1f) % 1f
                            b.progress = (b.progress + dP + 1f) % 1f
                            if (sgn > 0f && a.speedMs > b.speedMs) a.speedMs = maxOf(66f, b.speedMs)
                            else if (sgn < 0f && b.speedMs > a.speedMs) b.speedMs = maxOf(66f, a.speedMs)
                        }
                        track.sampleInto(a.progress, lookSample)
                        a.position = Vec3(
                            lookSample.posX + lookSample.rightX * a.lateralOffset,
                            lookSample.posY + lookSample.rightY * a.lateralOffset,
                            lookSample.posZ + lookSample.rightZ * a.lateralOffset
                        )
                        track.sampleInto(b.progress, lookSample)
                        b.position = Vec3(
                            lookSample.posX + lookSample.rightX * b.lateralOffset,
                            lookSample.posY + lookSample.rightY * b.lateralOffset,
                            lookSample.posZ + lookSample.rightZ * b.lateralOffset
                        )
                    }
                    continue
                }

                // Skip cars on vertically separated decks (bridges/tunnels)
                if (abs(a.position.y - b.position.y) > 2.6f) continue
                val dx = b.position.x - a.position.x
                val dz = b.position.z - a.position.z
                if (dx * dx + dz * dz > 30f) continue

                val aHalfW = (a.carId.trackHalfWidth + 0.08f).coerceIn(0.95f, 1.18f)
                val bHalfW = (b.carId.trackHalfWidth + 0.08f).coerceIn(0.95f, 1.18f)
                val hit = RacePhysicsEngine.resolveCarPairRigidBody(
                    aX = a.position.x, aZ = a.position.z,
                    aYawRad = a.yawDeg * DEG_TO_RAD,
                    aVelX = a.velX, aVelZ = a.velZ, aOmegaRad = a.omegaRad,
                    aMassKg = a.carId.weightKg.toFloat(), aHalfW = aHalfW, aHalfL = 2.26f,
                    bX = b.position.x, bZ = b.position.z,
                    bYawRad = b.yawDeg * DEG_TO_RAD,
                    bVelX = b.velX, bVelZ = b.velZ, bOmegaRad = b.omegaRad,
                    bMassKg = b.carId.weightKg.toFloat(), bHalfW = bHalfW, bHalfL = 2.26f,
                    restitution = 0.14f,
                    frictionMu = 0.26f,
                    out = aiColBuf
                )
                if (hit) {
                    val prevOA = a.omegaRad
                    val prevOB = b.omegaRad
                    val nx = aiColBuf[12]
                    val nz = aiColBuf[13]
                    val antiWedge = if (aiColBuf[14] < 4.0f || min(a.speedMs, b.speedMs) < 10f) 0.055f else 0.0f
                    a.position = Vec3(aiColBuf[0] + nx * antiWedge, a.position.y, aiColBuf[1] + nz * antiWedge)
                    a.velX = aiColBuf[2]; a.velZ = aiColBuf[3]; a.omegaRad = aiColBuf[4].coerceIn(-2.2f, 2.2f)
                    b.position = Vec3(aiColBuf[5] - nx * antiWedge, b.position.y, aiColBuf[6] - nz * antiWedge)
                    b.velX = aiColBuf[7]; b.velZ = aiColBuf[8]; b.omegaRad = aiColBuf[9].coerceIn(-2.2f, 2.2f)
                    val closingSpeed = aiColBuf[14]
                    val dOA = abs(a.omegaRad - prevOA)
                    val dOB = abs(b.omegaRad - prevOB)

                    // Split colliding bots sideways cleanly and yield the trailing car so they NEVER lock together!
                    val aDotRight = (nx * a.trackRightX + nz * a.trackRightZ)
                    val splitSign = if (aDotRight >= 0f) 1f else -1f
                    a.collisionDodgeBias = splitSign * 3.8f
                    b.collisionDodgeBias = -splitSign * 3.8f
                    val aFwdDot = (b.position.x - a.position.x) * a.trackFwdX + (b.position.z - a.position.z) * a.trackFwdZ
                    if (aFwdDot >= 0f) {
                        a.collisionYieldTimer = maxOf(a.collisionYieldTimer, 0.58f)
                        b.collisionYieldTimer = maxOf(b.collisionYieldTimer, 0.22f)
                    } else {
                        b.collisionYieldTimer = maxOf(b.collisionYieldTimer, 0.58f)
                        a.collisionYieldTimer = maxOf(a.collisionYieldTimer, 0.22f)
                    }
                    if (dOA > 0.24f || closingSpeed > 3.2f) {
                        a.wobbleTimer = maxOf(a.wobbleTimer, (0.18f + dOA * 0.28f + closingSpeed * 0.02f).coerceIn(0.18f, 0.55f))
                    }
                    if (dOB > 0.24f || closingSpeed > 3.2f) {
                        b.wobbleTimer = maxOf(b.wobbleTimer, (0.18f + dOB * 0.28f + closingSpeed * 0.02f).coerceIn(0.18f, 0.55f))
                    }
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
        rival.flipAngVelPitchDeg = 0f
        rival.flipAngVelRollDeg = 0f
        rival.spinAngleDeg = 0f
        rival.wobbleTimer = 0f
        rival.oilSlipTimer = 0f
        rival.scarletEnergyTimer = 0f
        rival.blastRecoveryTimer = 0f
        rival.spinTimer = 0f
        rival.isOnLoop = lookSample.isLoop
    }

    data class SemiAssistTarget(
        var steer: Float = 0f,
        var brake: Float = 0f,
        var cornerFactor: Float = 0f
    )

    /**
     * Pure-Kotlin "Semi-Condutor" (50% driver assist) for Easy difficulty.
     * Computes a pro Out -> Apex -> Out steering cue and lookahead corner braking
     * while capping authority strictly around 50% so the player remains in control.
     */
    fun computeSemiDriverAssist(
        sampleIdx: Int,
        progress: Float,
        posX: Float,
        posZ: Float,
        headingYawDeg: Float,
        speedMs: Float,
        aLatMax: Float,
        out: SemiAssistTarget
    ) {
        if (count < 4 || sampleIdx !in 0 until count) {
            out.steer = 0f
            out.brake = 0f
            out.cornerFactor = 0f
            return
        }
        val curSample = track.samples[sampleIdx]
        if (curSample.isLoop) {
            out.steer = 0f
            out.brake = 0f
            out.cornerFactor = 0f
            return
        }

        // Dynamic lookahead distance: opens corner entries smoothly like a real driver
        val lookDistM = (22f + speedMs * 0.42f).coerceIn(22f, 52f)
        val lookProg = (progress + lookDistM * invTrackLen) % 1f
        track.sampleInto(lookProg, lookSample)
        val lookIdx = (lookProg * count).toInt().coerceIn(0, count - 1)
        val targetLane = idealLane[lookIdx] * 0.92f
        val tx = lookSample.posX + lookSample.rightX * targetLane
        val tz = lookSample.posZ + lookSample.rightZ * targetLane

        val dx = tx - posX
        val dz = tz - posZ
        val desiredYaw = atan2(dx, dz) * RAD_TO_DEG
        val yawErr = wrapAngleDeg(desiredYaw - headingYawDeg)
        // Map heading error into gentle ~50% max steering authority
        val rawSteer = (-yawErr / 28f).coerceIn(-0.55f, 0.55f)

        // Look ahead along curvature profile for early, smooth corner braking
        var brakeCmd = 0f
        var peakCurv = abs(kappa[sampleIdx])
        if (speedMs > 18f) {
            var distAccum = 0f
            var idx = sampleIdx
            val aBrakeComfort = 11.2f
            val maxHorizon = 165f
            var steps = 0
            var bestSafeSpeed = 999f
            while (distAccum < maxHorizon && steps < 42) {
                val s = track.samples[idx]
                if (!s.isLoop) {
                    val k = baseProfileCurv[idx]
                    if (k > peakCurv && distAccum < 85f) peakCurv = k
                    if (k > 0.0022f) {
                        val cornerV = sqrt((aLatMax * 0.86f) / k).coerceAtLeast(16f)
                        val reachableV = sqrt(cornerV * cornerV + 2f * aBrakeComfort * distAccum)
                        if (reachableV < bestSafeSpeed) bestSafeSpeed = reachableV
                    }
                }
                distAccum += segDist[idx]
                idx = (idx + 1) % count
                steps++
            }
            val overspeed = speedMs - (bestSafeSpeed + 3.0f)
            if (overspeed > 0f) {
                // Capped at 50% braking force — smooth and non-intrusive
                brakeCmd = (overspeed / 18f).coerceIn(0f, 0.50f)
            }
        }

        out.steer = rawSteer
        out.brake = brakeCmd
        out.cornerFactor = (peakCurv / 0.012f).coerceIn(0f, 1f)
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
