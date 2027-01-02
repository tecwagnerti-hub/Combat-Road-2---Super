package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.TrackBiome
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Self-contained Combat Road power-up & cinematic destruction particle engine.
 * Handles Blur-style 3-slot bag, track pickup rows, mines, oil slicks (multi-car, dries over time),
 * homing Energy Bolts (forward spline-tracking vs backward straight), 3-charge Machine Gun (100m lock),
 * Repair (full HP), Shellshock (expanding purple sphere disarming offensive items EXCEPT oil slicks),
 * plus zero-allocation explosion, debris, and smoke pools for dramatic slow-mo crashes.
 */
class CombatEngine(
    private val track: InterlagosTrack
) {
    val pickups = ArrayList<TrackPickup>(72)
    val hazards = ArrayList<ActiveHazard>(32)
    val projectiles = ArrayList<ActiveProjectile>(32)
    val shockwaves = ArrayList<ActiveShockwave>(8)

    val explosions = Array(16) { ActiveExplosion() }
    val debris = Array(84) { DebrisShard() }
    val smokePuffs = Array(64) { SmokePuff() }

    val events = CombatEventState()

    // Blur-style 3-slot floating bag (starts completely EMPTY — drive through glowing track orbs to fill!)
    val bagSlots: Array<PowerUpSlot?> = arrayOfNulls(3)
    var powerUpsCollectedCount: Int = 0
        private set
    var powerUpHitsDealtCount: Int = 0
        private set
    var powerUpHitsTakenCount: Int = 0
        private set
    var selectedSlotIndex: Int = 0
        private set
    var pickupsVisible: Boolean = false
        private set

    private var nextId = 1
    private var randSeed = 0x51A9F321u
    private val tempSample = MutableTrackSample()
    private val tempSample2 = MutableTrackSample()
    private val hazardProj = MutableTrackProjection()
    private val boltProj = MutableTrackProjection()
    private var manualLockedRivalIndex = -2
    private var explosionCursor = 0
    private var debrisCursor = 0
    private var smokeCursor = 0

    // Balanced AI fire timers (sized for up to 16 rivals so Combat Road never crashes with 11+ bots)
    private val rivalCombatCooldown = FloatArray(16) { 6f + (it % 5) * 2.5f }

    private val weightedPool = arrayOf(
        PowerUpType.NITRO,
        PowerUpType.NITRO,
        PowerUpType.MINE,
        PowerUpType.OIL_SLICK,
        PowerUpType.ENERGY_BOLT,
        PowerUpType.ENERGY_BOLT,
        PowerUpType.MACHINE_GUN,
        PowerUpType.MACHINE_GUN,
        PowerUpType.SHELLSHOCK,
        PowerUpType.REPAIR
    )

    var powerUpSettings: com.example.showroom.engine.model.PowerUpSettings =
        com.example.showroom.engine.model.PowerUpSettings()
        private set

    fun applyPowerUpSettings(settings: com.example.showroom.engine.model.PowerUpSettings) {
        powerUpSettings = settings
        buildTrackPickups()
    }

    init {
        buildTrackPickups()
        reset()
    }

    private fun nextRand01(): Float {
        randSeed = randSeed * 1664525u + 1013904223u
        return ((randSeed shr 8) and 0xFFFFu).toFloat() / 65535f
    }

    private fun activePool(): List<PowerUpType> {
        val filtered = weightedPool.filter { powerUpSettings.isTypeEnabled(it.name) }
        return if (filtered.isEmpty()) listOf(PowerUpType.NITRO) else filtered
    }

    private fun buildTrackPickups() {
        pickups.clear()
        val pool = activePool()
        val startGridPos = track.getStartGridTransform(0).first
        val startProg = track.project(startGridPos).progress
        val firstRowProg = 42f / track.totalLength.coerceAtLeast(100f)
        val spacingMeters = (430f / powerUpSettings.spawnFrequency.coerceIn(0.5f, 1.5f))
        val rowCount = (track.totalLength / spacingMeters).toInt().coerceIn(7, 34)
        val laneOffsets = floatArrayOf(-4.8f, 0f, 4.8f)
        var id = 1
        val rs = MutableTrackSample()
        for (row in 0 until rowCount) {
            val prog = (startProg + firstRowProg + row.toFloat() / rowCount) % 1f
            track.sampleInto(prog, rs)
            val baseTypes = Array(3) { lane ->
                val raw = when (row % 5) {
                    0 -> when (lane) { 0 -> PowerUpType.NITRO; 1 -> PowerUpType.ENERGY_BOLT; else -> PowerUpType.MINE }
                    1 -> when (lane) { 0 -> PowerUpType.OIL_SLICK; 1 -> PowerUpType.MACHINE_GUN; else -> PowerUpType.SHELLSHOCK }
                    2 -> when (lane) { 0 -> PowerUpType.REPAIR; 1 -> PowerUpType.NITRO; else -> PowerUpType.ENERGY_BOLT }
                    3 -> when (lane) { 0 -> PowerUpType.MINE; 1 -> PowerUpType.SHELLSHOCK; else -> PowerUpType.OIL_SLICK }
                    else -> when (lane) { 0 -> PowerUpType.MACHINE_GUN; 1 -> PowerUpType.NITRO; else -> PowerUpType.REPAIR }
                }
                if (powerUpSettings.isTypeEnabled(raw.name)) raw else pool[(row * 3 + lane) % pool.size]
            }
            for (l in laneOffsets.indices) {
                val lat = laneOffsets[l]
                val gy = if (InterlagosTrack.isHalfBankedBowl(rs.bankingRad, rs.isLoop)) {
                    rs.posY + InterlagosTrack.halfBowlRise(lat, rs.halfWidth, rs.bankingRad)
                } else {
                    rs.posY + lat * sin(rs.bankingRad)
                }
                val pYawDeg = atan2(rs.fwdX, rs.fwdZ) * (180f / PI.toFloat())
                val pBankDeg = if (InterlagosTrack.isHalfBankedBowl(rs.bankingRad, rs.isLoop)) {
                    InterlagosTrack.halfBowlSlopeRad(lat, rs.halfWidth, rs.bankingRad) * (180f / PI.toFloat())
                } else {
                    rs.bankingRad * (180f / PI.toFloat())
                }
                pickups.add(
                    TrackPickup(
                        id = id++,
                        type = baseTypes[l],
                        progress = prog,
                        lateralOffset = lat,
                        position = Vec3(
                            rs.posX + rs.rightX * lat,
                            gy + 1.05f,
                            rs.posZ + rs.rightZ * lat
                        ),
                        yawDeg = pYawDeg,
                        bankDeg = pBankDeg
                    )
                )
            }
        }
    }

    fun reset() {
        hazards.clear()
        projectiles.clear()
        shockwaves.clear()
        for (e in explosions) e.active = false
        for (d in debris) d.active = false
        for (s in smokePuffs) s.active = false
        for (p in pickups) p.respawnTimer = 0f

        // Start completely EMPTY — player must pick up power-ups on the track!
        bagSlots[0] = null
        bagSlots[1] = null
        bagSlots[2] = null
        powerUpsCollectedCount = 0
        powerUpHitsDealtCount = 0
        powerUpHitsTakenCount = 0
        selectedSlotIndex = 0
        pickupsVisible = false

        events.lastToast = ""
        events.toastTimer = 0f
        events.damageFlash = 0f
        events.incomingBoltWarning = false
        events.lockedRivalIndex = -2
        events.lockedRivalDist = 0f
        manualLockedRivalIndex = -2

        for (i in rivalCombatCooldown.indices) {
            rivalCombatCooldown[i] = 7f + i * 3.5f
        }
    }

    fun selectSlot(index: Int) {
        if (index in bagSlots.indices && bagSlots[index] != null) {
            selectedSlotIndex = index
        }
    }

    fun cycleSlot(delta: Int) {
        val n = bagSlots.size
        val step = if (delta >= 0) 1 else -1
        for (offset in 1..n) {
            val candidate = ((selectedSlotIndex + step * offset) % n + n) % n
            if (bagSlots[candidate] != null) {
                selectedSlotIndex = candidate
                return
            }
        }
    }

    fun discardSelectedSlot(): Boolean {
        if (bagSlots[selectedSlotIndex] == null) {
            autoSelectNextOccupied()
            if (bagSlots[selectedSlotIndex] == null) return false
        }
        bagSlots[selectedSlotIndex] = null
        autoSelectNextOccupied()
        showToast("DESCARTADO", 0.9f)
        return true
    }

    fun cycleLockedTarget(playerPos: Vec3, fwdX: Float, fwdZ: Float, rivals: List<AiRivalState>): Int {
        if (rivals.isEmpty()) {
            manualLockedRivalIndex = -2
            return -2
        }
        val candidates = ArrayList<Int>(rivals.size)
        for (i in rivals.indices) {
            val r = rivals[i]
            if (r.respawnTimer > 0f) continue
            val dx = r.position.x - playerPos.x
            val dz = r.position.z - playerPos.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist <= 165f && (dx * fwdX + dz * fwdZ) / dist.coerceAtLeast(0.1f) > 0.10f) {
                candidates.add(i)
            }
        }
        if (candidates.isEmpty()) {
            manualLockedRivalIndex = -2
            showToast("SEM ALVO À FRENTE", 0.85f)
            return -2
        }
        val curPos = candidates.indexOf(manualLockedRivalIndex)
        val next = candidates[(curPos + 1) % candidates.size]
        manualLockedRivalIndex = next
        showToast("ALVO: ${rivals[next].name}", 0.95f)
        return next
    }

    fun showToast(msg: String, duration: Float = 1.6f) {
        events.lastToast = msg
        events.toastTimer = duration
    }

    fun hasFreeBagSlot(): Boolean = bagSlots.any { it == null }

    private fun grantPowerUpToPlayer(type: PowerUpType, onFullNitro: () -> Unit): Boolean {
        if (type == PowerUpType.NITRO) {
            onFullNitro()
            showToast("NITRO 100%!", 1.3f)
            events.pickupSeq++
            return true
        }
        val emptyIdx = bagSlots.indexOfFirst { it == null }
        if (emptyIdx < 0) {
            return false
        }
        bagSlots[emptyIdx] = PowerUpSlot(type, type.maxCharges)
        if (bagSlots[selectedSlotIndex] == null) {
            selectedSlotIndex = emptyIdx
        }
        showToast(type.shortLabel, 1.25f)
        events.pickupSeq++
        return true
    }

    fun consumeAndFireSelected(
        isForward: Boolean,
        playerPos: Vec3,
        playerGroundY: Float,
        playerYawDeg: Float,
        playerProgress: Float,
        playerLateralOffset: Float,
        playerRank: Int,
        rivals: List<AiRivalState>,
        onRepairPlayer: () -> Unit,
        onRecoilShake: (Float) -> Unit,
        explicitBack: Boolean = false,
        launcherSpeedMs: Float = 0f
    ): Boolean {
        val slot = bagSlots[selectedSlotIndex] ?: run {
            // Auto-jump to another occupied slot if current one is empty
            val fallback = bagSlots.indexOfFirst { it != null }
            if (fallback >= 0) selectedSlotIndex = fallback
            bagSlots[selectedSlotIndex] ?: return false
        }

        val yawRad = playerYawDeg * (PI.toFloat() / 180f)
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)

        when (slot.type) {
            PowerUpType.REPAIR -> {
                onRepairPlayer()
                // Soft refreshing cool mist/sparkle burst around the car (no giant opaque green ball!)
                spawnSmokeBurst(playerPos + Vec3(0f, 0.75f, 0f), 8, includeFire = false)
                showToast("REPARO 100%!", 1.3f)
                events.repairSeq++
                bagSlots[selectedSlotIndex] = null
                autoSelectNextOccupied()
                return true
            }
            PowerUpType.SHELLSHOCK -> {
                deployShellshock(ownerIndex = -1, center = playerPos + Vec3(0f, 0.85f, 0f))
                showToast("SHELLSHOCK!", 1.15f)
                onRecoilShake(0.45f)
                bagSlots[selectedSlotIndex] = null
                autoSelectNextOccupied()
                return true
            }
            PowerUpType.MINE -> {
                spawnHazard(
                    kind = HazardKind.MINE,
                    ownerIndex = -1,
                    isForward = isForward,
                    originPos = playerPos,
                    originGroundY = playerGroundY,
                    originProgress = playerProgress,
                    originLat = playerLateralOffset,
                    fwdX = fwdX,
                    fwdZ = fwdZ
                )
                showToast(if (isForward) "MINA LANÇADA!" else "MINA ARMADA", 1.2f)
                onRecoilShake(if (isForward) 0.28f else 0.16f)
                bagSlots[selectedSlotIndex] = null
                autoSelectNextOccupied()
                return true
            }
            PowerUpType.OIL_SLICK -> {
                // Oil slick ALWAYS drops right behind the car that deployed it!
                spawnHazard(
                    kind = HazardKind.OIL_SLICK,
                    ownerIndex = -1,
                    isForward = false,
                    originPos = playerPos,
                    originGroundY = playerGroundY,
                    originProgress = playerProgress,
                    originLat = playerLateralOffset,
                    fwdX = fwdX,
                    fwdZ = fwdZ
                )
                showToast("ÓLEO NA PISTA", 1.2f)
                onRecoilShake(0.14f)
                bagSlots[selectedSlotIndex] = null
                autoSelectNextOccupied()
                return true
            }
            PowerUpType.ENERGY_BOLT -> {
                val shootForward = !explicitBack
                val targetRival = if (shootForward) {
                    if (manualLockedRivalIndex in rivals.indices && rivals[manualLockedRivalIndex].respawnTimer <= 0f) {
                        manualLockedRivalIndex
                    } else {
                        findNextAheadRankRival(playerProgress, playerRank, rivals)
                    }
                } else {
                    -2
                }
                spawnEnergyBolt(
                    ownerIndex = -1,
                    homing = shootForward,
                    targetIndex = targetRival,
                    originPos = playerPos,
                    originGroundY = playerGroundY,
                    originProgress = playerProgress,
                    originLat = playerLateralOffset,
                    fwdX = fwdX,
                    fwdZ = fwdZ,
                    launcherSpeedMs = launcherSpeedMs
                )
                showToast(if (shootForward) "DESCARGA!" else "DESCARGA TRÁS", 1.25f)
                onRecoilShake(0.32f)
                events.explosionSeq++
                events.explosionIntensity = 0.45f
                bagSlots[selectedSlotIndex] = null
                autoSelectNextOccupied()
                return true
            }
            PowerUpType.MACHINE_GUN -> {
                val shootForward = !explicitBack
                val lockedIdx = if (shootForward) {
                    if (events.lockedRivalIndex in rivals.indices) {
                        events.lockedRivalIndex
                    } else {
                        findClosestRivalWithin(playerPos, fwdX, fwdZ, rivals, 120f).first
                    }
                } else {
                    -2
                }
                spawnMachineGunShot(
                    ownerIndex = -1,
                    targetIndex = lockedIdx,
                    originPos = playerPos,
                    fwdX = fwdX,
                    fwdZ = fwdZ,
                    dirSign = if (shootForward) 1f else -1f
                )
                events.gunshotSeq++
                onRecoilShake(0.20f)
                val remaining = slot.charges - 1
                if (remaining <= 0) {
                    bagSlots[selectedSlotIndex] = null
                    autoSelectNextOccupied()
                    showToast("METRALHA VAZIA", 1.0f)
                } else {
                    bagSlots[selectedSlotIndex] = slot.copy(charges = remaining)
                    showToast(if (lockedIdx >= 0) "ALVO TRAVADO! (${remaining}x)" else "TIRO! (${remaining}x)", 0.9f)
                }
                return true
            }
            PowerUpType.NITRO -> {
                bagSlots[selectedSlotIndex] = null
                autoSelectNextOccupied()
                return true
            }
        }
    }

    private fun autoSelectNextOccupied() {
        if (bagSlots[selectedSlotIndex] != null) return
        val next = bagSlots.indexOfFirst { it != null }
        if (next >= 0) selectedSlotIndex = next
    }

    private fun findNextAheadRankRival(playerProgress: Float, playerRank: Int, rivals: List<AiRivalState>): Int {
        var bestIdx = -2
        var bestScore = Float.MAX_VALUE
        for (i in rivals.indices) {
            val r = rivals[i]
            val delta = ((r.progress - playerProgress) + 1f) % 1f
            // Prefer rival ahead in track order (even across the circuit!)
            val score = if (delta > 0.002f) delta else delta + 1f
            if (score < bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        return if (bestIdx >= 0) bestIdx else if (rivals.isNotEmpty() && playerRank > 1) 0 else -2
    }

    fun findClosestRivalWithin(
        origin: Vec3,
        fwdX: Float,
        fwdZ: Float,
        rivals: List<AiRivalState>,
        maxRange: Float
    ): Pair<Int, Float> {
        var bestIdx = -2
        var bestDist = maxRange
        for (i in rivals.indices) {
            val r = rivals[i]
            val dx = r.position.x - origin.x
            val dz = r.position.z - origin.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 2f || dist > bestDist) continue
            val dot = (dx * fwdX + dz * fwdZ) / dist
            if (dot > 0.35f) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx to bestDist
    }

    private fun spawnHazard(
        kind: HazardKind,
        ownerIndex: Int,
        isForward: Boolean,
        originPos: Vec3,
        originGroundY: Float,
        @Suppress("UNUSED_PARAMETER") originProgress: Float,
        @Suppress("UNUSED_PARAMETER") originLat: Float,
        fwdX: Float,
        fwdZ: Float
    ) {
        val shootForward = (kind == HazardKind.MINE && isForward)
        val dropStart = if (shootForward) {
            Vec3(
                originPos.x + fwdX * 3.1f,
                originGroundY + 0.62f,
                originPos.z + fwdZ * 3.1f
            )
        } else {
            Vec3(
                originPos.x - fwdX * 3.2f,
                originGroundY + (if (kind == HazardKind.MINE) 0.36f else 0.06f),
                originPos.z - fwdZ * 3.2f
            )
        }
        val shotSpeed = 222.2f // ~800 km/h straight projectile shot over 150m (~0.68s)
        val maxLife = if (kind == HazardKind.OIL_SLICK) 16.0f else 32.0f
        hazards.add(
            ActiveHazard(
                id = nextId++,
                kind = kind,
                ownerIndex = ownerIndex,
                position = dropStart,
                groundY = originGroundY,
                startPos = dropStart,
                targetPos = dropStart,
                lobTimer = 0f,
                lobDuration = 0f,
                isForwardShot = shootForward,
                travelDist = 0f,
                maxTravelDist = 150f,
                velX = if (shootForward) fwdX * shotSpeed else 0f,
                velZ = if (shootForward) fwdZ * shotSpeed else 0f,
                armTimer = if (shootForward) 0f else 0.30f,
                lifeTimer = maxLife,
                maxLife = maxLife
            )
        )
    }

    private fun spawnEnergyBolt(
        ownerIndex: Int,
        homing: Boolean,
        targetIndex: Int,
        originPos: Vec3,
        originGroundY: Float,
        originProgress: Float,
        originLat: Float,
        fwdX: Float,
        fwdZ: Float,
        launcherSpeedMs: Float = 0f
    ) {
        val dirSign = if (homing) 1f else -1f
        // User spec: Energy Bolt leaves at launcherSpeed + 100 km/h (+27.78 m/s) and ramps gradually to 560 km/h (155.56 m/s)
        val maxBoltMs = 560f / 3.6f
        val startSpeed = if (homing) {
            (launcherSpeedMs.coerceAtLeast(0f) + 100f / 3.6f).coerceIn(100f / 3.6f, maxBoltMs)
        } else {
            (launcherSpeedMs.coerceAtLeast(0f) * 0.65f + 100f / 3.6f).coerceIn(68f, maxBoltMs)
        }
        val accelMs2 = if (homing) 32f else 22f
        val startPos = Vec3(
            originPos.x + fwdX * dirSign * 4.4f,
            maxOf(originPos.y, originGroundY) + 1.25f,
            originPos.z + fwdZ * dirSign * 4.4f
        )
        projectiles.add(
            ActiveProjectile(
                id = nextId++,
                kind = ProjectileKind.ENERGY_BOLT,
                ownerIndex = ownerIndex,
                homing = homing,
                targetIndex = targetIndex,
                position = startPos,
                velX = fwdX * dirSign * startSpeed,
                velY = 0f,
                velZ = fwdZ * dirSign * startSpeed,
                progress = originProgress,
                lateralOffset = originLat,
                speedMs = startSpeed,
                maxSpeedMs = maxBoltMs,
                accelMs2 = accelMs2,
                ageSec = 0f,
                lifeTimer = if (homing) 11.0f else 3.8f
            )
        )
    }

    private fun spawnMachineGunShot(
        ownerIndex: Int,
        targetIndex: Int,
        originPos: Vec3,
        fwdX: Float,
        fwdZ: Float,
        dirSign: Float
    ) {
        val speed = 175f
        val startPos = Vec3(
            originPos.x + fwdX * dirSign * 3.0f,
            originPos.y + 0.72f,
            originPos.z + fwdZ * dirSign * 3.0f
        )
        projectiles.add(
            ActiveProjectile(
                id = nextId++,
                kind = ProjectileKind.BULLET,
                ownerIndex = ownerIndex,
                homing = targetIndex != -2 && dirSign > 0f,
                targetIndex = targetIndex,
                position = startPos,
                velX = fwdX * dirSign * speed,
                velY = 0f,
                velZ = fwdZ * dirSign * speed,
                progress = 0f,
                lateralOffset = 0f,
                speedMs = speed,
                lifeTimer = 1.4f
            )
        )
    }

    fun deployShellshock(ownerIndex: Int, center: Vec3) {
        shockwaves.add(
            ActiveShockwave(
                id = nextId++,
                ownerIndex = ownerIndex,
                center = center
            )
        )
        if (ownerIndex == -1) {
            events.shellshockSeq++
        }
    }

    // --- Dramatic VFX Spawners ---

    fun spawnExplosion(kind: ExplosionKind, pos: Vec3, maxRadius: Float, duration: Float) {
        val e = explosions[explosionCursor]
        explosionCursor = (explosionCursor + 1) % explosions.size
        e.kind = kind
        e.position = pos
        e.radius = 0.6f
        e.maxRadius = maxRadius
        e.life = duration
        e.maxLife = duration
        e.active = true
    }

    fun spawnDebrisBurst(origin: Vec3, baseVx: Float, baseVz: Float, count: Int, speedScale: Float = 1f) {
        for (i in 0 until count) {
            val d = debris[debrisCursor]
            debrisCursor = (debrisCursor + 1) % debris.size
            val ang = nextRand01() * (PI * 2.0).toFloat()
            val spd = (5.0f + nextRand01() * 14.0f) * speedScale
            d.active = true
            d.x = origin.x + (nextRand01() - 0.5f) * 1.1f
            d.y = origin.y + 0.3f + nextRand01() * 0.7f
            d.z = origin.z + (nextRand01() - 0.5f) * 1.1f
            d.vx = baseVx * 0.32f + cos(ang) * spd
            d.vy = (4.5f + nextRand01() * 9.5f) * speedScale
            d.vz = baseVz * 0.32f + sin(ang) * spd
            d.rx = nextRand01() * 360f
            d.ry = nextRand01() * 360f
            d.rz = nextRand01() * 360f
            d.wx = (nextRand01() - 0.5f) * 620f
            d.wy = (nextRand01() - 0.5f) * 620f
            d.wz = (nextRand01() - 0.5f) * 620f
            d.scale = 0.65f + nextRand01() * 1.15f
            d.colorKind = (i % 4)
            d.maxLife = 1.6f + nextRand01() * 1.4f
            d.life = d.maxLife
        }
    }

    fun spawnSmokeBurst(origin: Vec3, count: Int, includeFire: Boolean) {
        for (i in 0 until count) {
            val s = smokePuffs[smokeCursor]
            smokeCursor = (smokeCursor + 1) % smokePuffs.size
            val ang = nextRand01() * (PI * 2.0).toFloat()
            val spd = 1.2f + nextRand01() * 4.5f
            s.active = true
            s.x = origin.x + (nextRand01() - 0.5f) * 0.9f
            s.y = origin.y + 0.25f + nextRand01() * 0.5f
            s.z = origin.z + (nextRand01() - 0.5f) * 0.9f
            s.vx = cos(ang) * spd
            s.vy = 2.4f + nextRand01() * 3.8f
            s.vz = sin(ang) * spd
            s.radius = 0.38f + nextRand01() * 0.52f
            s.isFire = includeFire && (i % 2 == 0)
            s.maxLife = if (s.isFire) 0.45f + nextRand01() * 0.35f else 0.95f + nextRand01() * 0.65f
            s.life = s.maxLife
        }
    }

    // --- Main Per-Tick Update ---

    fun step(
        dt: Float,
        combatEnabled: Boolean = true,
        isRaceStarted: Boolean,
        isFinished: Boolean,
        playerPos: Vec3,
        playerGroundY: Float,
        playerYawDeg: Float,
        playerProgress: Float,
        playerLat: Float,
        playerSpeedMs: Float,
        playerIntangible: Boolean,
        raceElapsedSec: Float = 999f,
        rivals: List<AiRivalState>,
        onPlayerFullNitro: () -> Unit,
        onPlayerMineHit: (impactPos: Vec3, speedMs: Float) -> Unit,
        onPlayerOilHit: () -> Unit,
        onPlayerBoltHit: (impactPos: Vec3) -> Unit,
        onPlayerBulletHit: (impactPos: Vec3) -> Unit,
        onPlayerShellshockHit: (pushX: Float, pushZ: Float) -> Unit,
        onRivalHit: (rival: AiRivalState, damage: Float, launchVelY: Float, spinSec: Float, hitPos: Vec3, isExplosive: Boolean, pushX: Float, pushZ: Float) -> Unit,
        onRivalOilHit: (rival: AiRivalState) -> Unit
    ) {
        if (events.toastTimer > 0f) events.toastTimer = (events.toastTimer - dt).coerceAtLeast(0f)
        if (events.damageFlash > 0f) events.damageFlash = (events.damageFlash - dt * 2.2f).coerceAtLeast(0f)

        // Update VFX pools always (even during crash slow-mo & non-combat races!)
        updateExplosions(dt)
        updateDebris(dt)
        updateSmoke(dt)

        if (!combatEnabled || !isRaceStarted || isFinished) {
            pickupsVisible = false
            events.incomingBoltWarning = false
            events.lockedRivalIndex = -2
            events.lockedRivalDist = 0f
            return
        }
        pickupsVisible = raceElapsedSec >= 16f

        val yawRad = playerYawDeg * (PI.toFloat() / 180f)
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)

        // Live target lock indicator (respects R1 manual selection when still valid & in range)
        if (manualLockedRivalIndex in rivals.indices) {
            val mr = rivals[manualLockedRivalIndex]
            val dx = mr.position.x - playerPos.x
            val dz = mr.position.z - playerPos.z
            val d = sqrt(dx * dx + dz * dz)
            if (mr.respawnTimer > 0f || d > 175f || (dx * fwdX + dz * fwdZ) / d.coerceAtLeast(0.1f) < -0.1f) {
                manualLockedRivalIndex = -2
            } else {
                events.lockedRivalIndex = manualLockedRivalIndex
                events.lockedRivalDist = d
            }
        }
        if (manualLockedRivalIndex !in rivals.indices) {
            val (lIdx, lDist) = findClosestRivalWithin(playerPos, fwdX, fwdZ, rivals, 120f)
            events.lockedRivalIndex = lIdx
            events.lockedRivalDist = lDist
        }

        // 1. Track pickup collection & respawn (only active after 16s of racing!)
        if (pickupsVisible) {
            for (p in pickups) {
                if (p.respawnTimer > 0f) {
                    p.respawnTimer = (p.respawnTimer - dt).coerceAtLeast(0f)
                    continue
                }
                if (!playerIntangible) {
                    val dx = playerPos.x - p.position.x
                    val dz = playerPos.z - p.position.z
                    if (dx * dx + dz * dz < 3.4f * 3.4f) {
                        if (grantPowerUpToPlayer(p.type, onPlayerFullNitro)) {
                            p.respawnTimer = 8.0f
                            powerUpsCollectedCount++
                        }
                    }
                }
                for (r in rivals) {
                    if (p.respawnTimer > 0f) break
                    val dx = r.position.x - p.position.x
                    val dz = r.position.z - p.position.z
                    if (dx * dx + dz * dz < 3.0f * 3.0f) {
                        p.respawnTimer = 8.0f
                    }
                }
            }
        }

        // 2. Active Hazards (Mines & Oil Slicks)
        val hIter = hazards.iterator()
        while (hIter.hasNext()) {
            val h = hIter.next()
            if (!h.active) {
                hIter.remove()
                continue
            }
            if (h.kind == HazardKind.MINE && h.isForwardShot) {
                // Sub-stepped ~800 km/h straight-shot forward mine: never tunnels, stops dead on any barrier (NO ricochet!)
                val totalDx = h.velX * dt
                val totalDz = h.velZ * dt
                val totalStepDist = sqrt(totalDx * totalDx + totalDz * totalDz)
                val subSteps = maxOf(1, (totalStepDist / 4.0f).toInt())
                val subDx = totalDx / subSteps
                val subDz = totalDz / subSteps
                val subDist = totalStepDist / subSteps

                var curX = h.position.x
                var curZ = h.position.z
                var stopped = false
                for (step in 0 until subSteps) {
                    val nextX = curX + subDx
                    val nextZ = curZ + subDz
                    track.projectInto(nextX, nextZ, -1, hazardProj)
                    val railOffset = if (hazardProj.sample.isBridge || track.theme.biome == TrackBiome.MONACO_HARBOR) 2.2f else 5.0f
                    val maxLat = (hazardProj.sample.halfWidth + railOffset - 0.55f).coerceAtLeast(hazardProj.sample.halfWidth + 0.5f)
                    if (abs(hazardProj.lateralOffset) > maxLat) {
                        val clampedLat = if (hazardProj.lateralOffset > 0f) maxLat else -maxLat
                        curX = hazardProj.sample.posX + hazardProj.sample.rightX * clampedLat
                        curZ = hazardProj.sample.posZ + hazardProj.sample.rightZ * clampedLat
                        h.groundY = hazardProj.groundY
                        h.position = Vec3(curX, hazardProj.groundY + 0.48f, curZ)
                        h.isForwardShot = false
                        h.velX = 0f
                        h.velZ = 0f
                        h.armTimer = 0.05f
                        spawnDebrisBurst(h.position, 0f, 0f, 10, 0.72f)
                        stopped = true
                        break
                    }
                    curX = nextX
                    curZ = nextZ
                    h.travelDist += subDist
                    h.groundY = hazardProj.groundY
                    val hoverY = if (h.travelDist < h.maxTravelDist) 0.72f else 0.48f
                    h.position = Vec3(curX, hazardProj.groundY + hoverY, curZ)
                    if (h.travelDist >= h.maxTravelDist) {
                        // No target hit within 150m: land & arm on the asphalt!
                        h.isForwardShot = false
                        h.velX = 0f
                        h.velZ = 0f
                        h.armTimer = 0.08f
                        stopped = true
                        break
                    }
                }
                if (stopped && h.armTimer > 0f) {
                    h.armTimer = (h.armTimer - dt).coerceAtLeast(0f)
                    continue
                }
            } else if (h.lobTimer > 0f) {
                h.lobTimer = (h.lobTimer - dt).coerceAtLeast(0f)
                val t = 1f - (h.lobTimer / h.lobDuration.coerceAtLeast(0.01f))
                val arcH = sin(t * PI.toFloat()) * 4.5f
                h.position = Vec3(
                    h.startPos.x + (h.targetPos.x - h.startPos.x) * t,
                    h.startPos.y + (h.targetPos.y - h.startPos.y) * t + arcH,
                    h.startPos.z + (h.targetPos.z - h.startPos.z) * t
                )
            }
            if (h.armTimer > 0f) {
                h.armTimer = (h.armTimer - dt).coerceAtLeast(0f)
                continue
            }
            h.lifeTimer -= dt
            if (h.lifeTimer <= 0f) {
                hIter.remove()
                continue
            }

            if (h.kind == HazardKind.MINE) {
                val hitRadius = if (h.isForwardShot) 3.1f else 2.85f
                // Single-target armed/projectile mine check: player
                if (!playerIntangible && (h.ownerIndex != -1 || (!h.isForwardShot && h.lifeTimer < h.maxLife - 0.8f))) {
                    val dx = playerPos.x - h.position.x
                    val dz = playerPos.z - h.position.z
                    if (dx * dx + dz * dz < hitRadius * hitRadius) {
                        h.active = false
                        spawnExplosion(ExplosionKind.FIREBALL, h.position + Vec3(0f, 0.7f, 0f), 7.8f, 0.68f)
                        spawnDebrisBurst(h.position, h.velX * 0.25f, h.velZ * 0.25f, 16, 1.15f)
                        spawnSmokeBurst(h.position, 12, includeFire = true)
                        onPlayerMineHit(h.position, playerSpeedMs)
                        powerUpHitsTakenCount++
                        hIter.remove()
                        continue
                    }
                }
                // Check rivals (1 target only!)
                var consumed = false
                for (rIdx in rivals.indices) {
                    val r = rivals[rIdx]
                    if (r.respawnTimer > 0f) continue
                    if (h.ownerIndex == rIdx && (h.isForwardShot || h.lifeTimer > h.maxLife - 1.0f)) continue
                    val dx = r.position.x - h.position.x
                    val dz = r.position.z - h.position.z
                    if (dx * dx + dz * dz < hitRadius * hitRadius) {
                        h.active = false
                        consumed = true
                        spawnExplosion(ExplosionKind.FIREBALL, h.position + Vec3(0f, 0.7f, 0f), 7.8f, 0.68f)
                        spawnDebrisBurst(h.position, h.velX * 0.25f, h.velZ * 0.25f, 14, 1.0f)
                        spawnSmokeBurst(h.position, 10, includeFire = true)
                        val launch = (3.8f + (r.speedMs / 65f) * 6.5f).coerceIn(3.8f, 10.5f)
                        onRivalHit(r, 42f, launch, 1.35f, h.position, true, h.velX * 0.16f, h.velZ * 0.16f)
                        if (h.ownerIndex == -1) powerUpHitsDealtCount++
                        break
                    }
                }
                if (consumed) {
                    hIter.remove()
                }
            } else {
                // OIL_SLICK: persists and affects MULTIPLE cars until it dries up!
                val playerBit = 1 shl 20
                if (!playerIntangible) {
                    val dx = playerPos.x - h.position.x
                    val dz = playerPos.z - h.position.z
                    val inside = dx * dx + dz * dz < 3.6f * 3.6f
                    if (inside && (h.hitMask and playerBit) == 0) {
                        h.hitMask = h.hitMask or playerBit
                        onPlayerOilHit()
                        powerUpHitsTakenCount++
                        showToast("MANCHA DE ÓLEO!", 1.2f)
                    } else if (!inside && (h.hitMask and playerBit) != 0) {
                        h.hitMask = h.hitMask and playerBit.inv()
                    }
                }
                for (rIdx in rivals.indices) {
                    val r = rivals[rIdx]
                    if (r.respawnTimer > 0f) continue
                    val bit = 1 shl rIdx
                    val dx = r.position.x - h.position.x
                    val dz = r.position.z - h.position.z
                    val inside = dx * dx + dz * dz < 3.6f * 3.6f
                    if (inside && (h.hitMask and bit) == 0) {
                        h.hitMask = h.hitMask or bit
                        onRivalOilHit(r)
                    } else if (!inside && (h.hitMask and bit) != 0) {
                        h.hitMask = h.hitMask and bit.inv()
                    }
                }
            }
        }

        // 3. Active Projectiles (Homing Energy Bolts & Machine Gun Bullets)
        var warningActive = false
        val pIter = projectiles.iterator()
        while (pIter.hasNext()) {
            val pr = pIter.next()
            if (!pr.active) {
                pIter.remove()
                continue
            }
            pr.lifeTimer -= dt
            pr.ageSec += dt
            if (pr.lifeTimer <= 0f) {
                if (pr.kind == ProjectileKind.ENERGY_BOLT) {
                    spawnExplosion(ExplosionKind.CYAN_ENERGY, pr.position, 3.0f, 0.35f)
                }
                pIter.remove()
                continue
            }

            // Smooth acceleration up to 560 km/h (155.56 m/s) for Energy Bolts
            if (pr.kind == ProjectileKind.ENERGY_BOLT && pr.speedMs < pr.maxSpeedMs) {
                val oldSpd = pr.speedMs.coerceAtLeast(1f)
                pr.speedMs = (pr.speedMs + pr.accelMs2 * dt).coerceAtMost(pr.maxSpeedMs)
                val ratio = pr.speedMs / oldSpd
                pr.velX *= ratio
                pr.velZ *= ratio
            }

            if (pr.kind == ProjectileKind.ENERGY_BOLT && pr.homing) {
                if (pr.targetIndex == -1) warningActive = true
                // High-speed spline-guided chase along the circuit seeking target!
                val tPos: Vec3?
                val tLat: Float
                when {
                    pr.targetIndex == -1 -> {
                        tPos = playerPos
                        tLat = playerLat
                    }
                    pr.targetIndex in rivals.indices -> {
                        val r = rivals[pr.targetIndex]
                        tPos = r.position
                        tLat = r.lateralOffset
                    }
                    else -> {
                        tPos = null
                        tLat = 0f
                    }
                }
                pr.progress = (pr.progress + (pr.speedMs * dt) / track.totalLength) % 1f
                track.sampleInto(pr.progress, tempSample2)
                if (tPos != null) {
                    val dxT = tPos.x - pr.position.x
                    val dzT = tPos.z - pr.position.z
                    val distT = sqrt(dxT * dxT + dzT * dzT)
                    if (distT < 36f) {
                        val inv = 1f / distT.coerceAtLeast(0.01f)
                        pr.velX = dxT * inv * pr.speedMs
                        pr.velZ = dzT * inv * pr.speedMs
                        val nextX = pr.position.x + pr.velX * dt
                        val nextZ = pr.position.z + pr.velZ * dt
                        track.projectInto(nextX, nextZ, -1, boltProj)
                        val desiredY = maxOf(tPos.y + 1.15f, boltProj.groundY + 1.10f)
                        pr.position = Vec3(
                            nextX,
                            pr.position.y + (desiredY - pr.position.y) * (dt * 10f).coerceAtMost(1f),
                            nextZ
                        )
                    } else {
                        pr.lateralOffset += (tLat - pr.lateralOffset) * (dt * 2.5f).coerceAtMost(1f)
                        val gy = if (InterlagosTrack.isHalfBankedBowl(tempSample2.bankingRad, tempSample2.isLoop)) {
                            tempSample2.posY + InterlagosTrack.halfBowlRise(pr.lateralOffset, tempSample2.halfWidth, tempSample2.bankingRad)
                        } else {
                            tempSample2.posY + pr.lateralOffset * sin(tempSample2.bankingRad)
                        }
                        pr.position = Vec3(
                            tempSample2.posX + tempSample2.rightX * pr.lateralOffset,
                            gy + 1.25f,
                            tempSample2.posZ + tempSample2.rightZ * pr.lateralOffset
                        )
                        pr.velX = tempSample2.fwdX * pr.speedMs
                        pr.velZ = tempSample2.fwdZ * pr.speedMs
                    }
                } else {
                    val gy = if (InterlagosTrack.isHalfBankedBowl(tempSample2.bankingRad, tempSample2.isLoop)) {
                        tempSample2.posY + InterlagosTrack.halfBowlRise(pr.lateralOffset, tempSample2.halfWidth, tempSample2.bankingRad)
                    } else {
                        tempSample2.posY + pr.lateralOffset * sin(tempSample2.bankingRad)
                    }
                    pr.position = Vec3(
                        tempSample2.posX + tempSample2.rightX * pr.lateralOffset,
                        gy + 1.25f,
                        tempSample2.posZ + tempSample2.rightZ * pr.lateralOffset
                    )
                }
            } else if (pr.kind == ProjectileKind.BULLET && pr.homing && pr.targetIndex in rivals.indices) {
                val r = rivals[pr.targetIndex]
                val dx = r.position.x - pr.position.x
                val dy = (r.position.y + 0.72f) - pr.position.y
                val dz = r.position.z - pr.position.z
                val d = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
                pr.velX = (dx / d) * pr.speedMs
                pr.velY = (dy / d) * pr.speedMs
                pr.velZ = (dz / d) * pr.speedMs
                pr.position = Vec3(
                    pr.position.x + pr.velX * dt,
                    pr.position.y + pr.velY * dt,
                    pr.position.z + pr.velZ * dt
                )
            } else {
                // Straight unguided shot (rear bolts, out-of-range gunshots, rear shots)
                val nextX = pr.position.x + pr.velX * dt
                val nextZ = pr.position.z + pr.velZ * dt
                var nextY = pr.position.y + pr.velY * dt
                if (pr.kind == ProjectileKind.ENERGY_BOLT) {
                    track.projectInto(nextX, nextZ, -1, boltProj)
                    nextY = maxOf(nextY, boltProj.groundY + 1.15f)
                }
                pr.position = Vec3(nextX, nextY, nextZ)
            }

            // Bolt can collide with & detonate armed Mines on the track!
            if (pr.kind == ProjectileKind.ENERGY_BOLT) {
                var hitMine = false
                for (h in hazards) {
                    if (!h.active || h.kind != HazardKind.MINE || h.armTimer > 0f) continue
                    val dx = h.position.x - pr.position.x
                    val dz = h.position.z - pr.position.z
                    if (dx * dx + dz * dz < 2.8f * 2.8f) {
                        h.active = false
                        pr.active = false
                        hitMine = true
                        spawnExplosion(ExplosionKind.FIREBALL, h.position + Vec3(0f, 0.8f, 0f), 6.2f, 0.58f)
                        spawnSmokeBurst(h.position, 8, includeFire = true)
                        break
                    }
                }
                if (hitMine) {
                    pIter.remove()
                    continue
                }
            }

            // Collision with Player
            if (pr.ownerIndex != -1 && !playerIntangible) {
                val dx = playerPos.x - pr.position.x
                val dz = playerPos.z - pr.position.z
                val hitR = if (pr.kind == ProjectileKind.ENERGY_BOLT) 2.7f else 2.1f
                if (dx * dx + dz * dz < hitR * hitR) {
                    pr.active = false
                    if (pr.kind == ProjectileKind.ENERGY_BOLT) {
                        spawnExplosion(ExplosionKind.CYAN_ENERGY, pr.position, 5.5f, 0.55f)
                        onPlayerBoltHit(pr.position)
                        powerUpHitsTakenCount++
                    } else {
                        spawnExplosion(ExplosionKind.IMPACT_FLASH, pr.position, 2.2f, 0.22f)
                        onPlayerBulletHit(pr.position)
                        powerUpHitsTakenCount++
                    }
                    pIter.remove()
                    continue
                }
            }

            // Collision with Rivals
            var hitCar = false
            for (rIdx in rivals.indices) {
                if (pr.ownerIndex == rIdx) continue
                val r = rivals[rIdx]
                if (r.respawnTimer > 0f) continue
                val dx = r.position.x - pr.position.x
                val dz = r.position.z - pr.position.z
                val hitR = if (pr.kind == ProjectileKind.ENERGY_BOLT) 2.9f else 2.25f
                if (dx * dx + dz * dz < hitR * hitR) {
                    pr.active = false
                    hitCar = true
                    if (pr.kind == ProjectileKind.ENERGY_BOLT) {
                        spawnExplosion(ExplosionKind.CYAN_ENERGY, pr.position, 6.2f, 0.50f)
                        spawnDebrisBurst(pr.position, pr.velX * 0.22f, pr.velZ * 0.22f, 12, 0.95f)
                        onRivalHit(r, 36f, 4.8f, 1.15f, pr.position, true, pr.velX * 0.14f, pr.velZ * 0.14f)
                        if (pr.ownerIndex == -1) powerUpHitsDealtCount++
                    } else {
                        spawnExplosion(ExplosionKind.IMPACT_FLASH, pr.position, 2.2f, 0.22f)
                        // Machine gun destabilizes the hit target noticeably!
                        val dLen = sqrt(pr.velX * pr.velX + pr.velZ * pr.velZ).coerceAtLeast(1f)
                        val sideSign = if ((pr.id % 2) == 0) 1f else -1f
                        val pushLatX = (-pr.velZ / dLen) * sideSign * 7.5f
                        val pushLatZ = (pr.velX / dLen) * sideSign * 7.5f
                        onRivalHit(r, 15f, 1.1f, 0.72f, pr.position, false, pushLatX, pushLatZ)
                        if (pr.ownerIndex == -1) powerUpHitsDealtCount++
                    }
                    break
                }
            }
            if (hitCar) {
                pIter.remove()
            }
        }
        events.incomingBoltWarning = warningActive

        // 4. Expanding Purple Semi-Transparent SHELLSHOCK Spheres!
        val swIter = shockwaves.iterator()
        while (swIter.hasNext()) {
            val sw = swIter.next()
            sw.lifeTimer -= dt
            if (sw.lifeTimer <= 0f) {
                swIter.remove()
                continue
            }
            // Keep shockwave anchored to owner car while expanding
            if (sw.ownerIndex == -1) {
                sw.center = playerPos + Vec3(0f, 0.9f, 0f)
            } else if (sw.ownerIndex in rivals.indices) {
                sw.center = rivals[sw.ownerIndex].position + Vec3(0f, 0.9f, 0f)
            }
            val progress = 1f - (sw.lifeTimer / sw.maxLife)
            sw.radius = 1.4f + (sw.maxRadius - 1.4f) * (1f - (1f - progress) * (1f - progress))
            val rSq = sw.radius * sw.radius

            // Disable armed offensive power-ups (MINES) — NEVER disables OIL_SLICK!
            for (h in hazards) {
                if (!h.active || h.kind != HazardKind.MINE) continue
                val dx = h.position.x - sw.center.x
                val dz = h.position.z - sw.center.z
                if (dx * dx + dz * dz <= rSq) {
                    h.active = false
                    spawnExplosion(ExplosionKind.PURPLE_DISARM, h.position + Vec3(0f, 0.5f, 0f), 2.8f, 0.4f)
                }
            }
            // Neutralize incoming offensive projectiles (Energy Bolts & Bullets)
            for (pr in projectiles) {
                if (!pr.active || pr.ownerIndex == sw.ownerIndex) continue
                val dx = pr.position.x - sw.center.x
                val dz = pr.position.z - sw.center.z
                if (dx * dx + dz * dz <= rSq) {
                    pr.active = false
                    spawnExplosion(ExplosionKind.PURPLE_DISARM, pr.position, 2.6f, 0.35f)
                }
            }
            // Blast nearby rivals outward forcefully & deal AoE damage!
            for (rIdx in rivals.indices) {
                if (sw.ownerIndex == rIdx) continue
                val bit = 1 shl rIdx
                if ((sw.hitMask and bit) != 0) continue
                val r = rivals[rIdx]
                if (r.respawnTimer > 0f) continue
                val dx = r.position.x - sw.center.x
                val dz = r.position.z - sw.center.z
                if (dx * dx + dz * dz <= rSq) {
                    sw.hitMask = sw.hitMask or bit
                    val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                    val pushSpeed = 30f
                    spawnExplosion(ExplosionKind.PURPLE_DISARM, r.position + Vec3(0f, 0.8f, 0f), 3.4f, 0.36f)
                    onRivalHit(r, 36f, 3.8f, 1.15f, r.position, false, (dx / d) * pushSpeed, (dz / d) * pushSpeed)
                    if (sw.ownerIndex == -1) powerUpHitsDealtCount++
                }
            }
            // Blast player forcefully if rival fired Shellshock
            val pBit = 1 shl 20
            if (sw.ownerIndex != -1 && !playerIntangible && (sw.hitMask and pBit) == 0) {
                val dx = playerPos.x - sw.center.x
                val dz = playerPos.z - sw.center.z
                if (dx * dx + dz * dz <= rSq) {
                    sw.hitMask = sw.hitMask or pBit
                    val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                    onPlayerShellshockHit((dx / d) * 28f, (dz / d) * 28f)
                    powerUpHitsTakenCount++
                }
            }
        }

        // 5. Balanced AI Rival Combat Actions (starts after 16s alongside track pickups)
        if (pickupsVisible) {
            updateRivalCombat(dt, playerPos, rivals)
        }
    }

    private fun updateRivalCombat(dt: Float, playerPos: Vec3, rivals: List<AiRivalState>) {
        for (i in rivals.indices) {
            if (i !in rivalCombatCooldown.indices) continue
            val r = rivals[i]
            if (r.respawnTimer > 0f) continue
            rivalCombatCooldown[i] -= dt
            if (rivalCombatCooldown[i] > 0f) continue
            rivalCombatCooldown[i] = 10.5f + nextRand01() * 8.5f

            val dx = playerPos.x - r.position.x
            val dz = playerPos.z - r.position.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist > 140f) continue

            val yawRad = r.yawDeg * (PI.toFloat() / 180f)
            val fwdX = sin(yawRad)
            val fwdZ = cos(yawRad)
            val dotToPlayer = (dx * fwdX + dz * fwdZ) / dist.coerceAtLeast(0.1f)

            val roll = nextRand01()
            when {
                dotToPlayer < -0.25f && dist < 55f && roll < 0.50f -> {
                    // Rival drops mine or oil slick behind when player is chasing!
                    val kind = if (roll < 0.25f) HazardKind.MINE else HazardKind.OIL_SLICK
                    spawnHazard(kind, i, false, r.position, r.groundY, r.progress, r.lateralOffset, fwdX, fwdZ)
                }
                dotToPlayer > 0.35f && dist < 95f && roll < 0.45f -> {
                    // Rival launches a homing Energy Bolt toward the player!
                    spawnEnergyBolt(i, true, -1, r.position, r.groundY, r.progress, r.lateralOffset, fwdX, fwdZ, r.speedMs)
                }
                else -> Unit
            }
        }
    }

    private fun updateExplosions(dt: Float) {
        for (e in explosions) {
            if (!e.active) continue
            e.life -= dt
            if (e.life <= 0f) {
                e.active = false
                continue
            }
            val t = 1f - (e.life / e.maxLife)
            e.radius = 0.6f + (e.maxRadius - 0.6f) * sqrt(t)
        }
    }

    private fun updateDebris(dt: Float) {
        for (d in debris) {
            if (!d.active) continue
            d.life -= dt
            if (d.life <= 0f) {
                d.active = false
                continue
            }
            d.vy -= 18.5f * dt
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.z += d.vz * dt
            d.rx += d.wx * dt
            d.ry += d.wy * dt
            d.rz += d.wz * dt
        }
    }

    private fun updateSmoke(dt: Float) {
        for (s in smokePuffs) {
            if (!s.active) continue
            s.life -= dt
            if (s.life <= 0f) {
                s.active = false
                continue
            }
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.z += s.vz * dt
            s.vx *= (1f - dt * 1.4f).coerceAtLeast(0.5f)
            s.vz *= (1f - dt * 1.4f).coerceAtLeast(0.5f)
            s.radius += dt * (if (s.isFire) 1.8f else 2.4f)
        }
    }

    fun updateDebrisFloor(groundY: Float) {
        for (d in debris) {
            if (!d.active) continue
            if (d.y < groundY + 0.08f) {
                d.y = groundY + 0.08f
                if (d.vy < -1.0f) {
                    d.vy = -d.vy * 0.44f
                    d.vx *= 0.74f
                    d.vz *= 0.74f
                    d.wx *= 0.72f
                    d.wz *= 0.72f
                } else {
                    d.vy = 0f
                    d.vx *= 0.85f
                    d.vz *= 0.85f
                }
            }
        }
    }
}
