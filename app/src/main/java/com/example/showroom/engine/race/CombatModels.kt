package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3

/**
 * Combat Road power-up arsenal inspired by Blur.
 * Note: NITRO pickup instantly fills the nitro bar to 100% and never consumes a bag slot!
 */
enum class PowerUpType(
    val shortLabel: String,
    val colorHex: Long,
    val maxCharges: Int = 1,
    val isBagItem: Boolean = true
) {
    NITRO("NITRO", 0xFF00FF4C, maxCharges = 1, isBagItem = false),
    MINE("MINA", 0xFFFF6E00, maxCharges = 1),
    OIL_SLICK("ÓLEO", 0xFFF4F8FF, maxCharges = 1),
    ENERGY_BOLT("DESCARGA", 0xFFFF1A2A, maxCharges = 1),
    REPAIR("REPARO", 0xFFFFF000, maxCharges = 1),
    MACHINE_GUN("METRALHA", 0xFF00D4FF, maxCharges = 3),
    SHELLSHOCK("SHELLSHOCK", 0xFFA030FF, maxCharges = 1)
}

data class PowerUpSlot(
    val type: PowerUpType,
    val charges: Int
)

enum class HazardKind { MINE, OIL_SLICK }

data class TrackPickup(
    val id: Int,
    val type: PowerUpType,
    val progress: Float,
    val lateralOffset: Float,
    val position: Vec3,
    val yawDeg: Float = 0f,
    val bankDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    var respawnTimer: Float = 0f
)

class ActiveHazard(
    val id: Int,
    val kind: HazardKind,
    val ownerIndex: Int, // -1 = player, 0..N = rival index
    var position: Vec3,
    var groundY: Float,
    var startPos: Vec3 = position,
    var targetPos: Vec3 = position,
    var lobTimer: Float = 0f,
    var lobDuration: Float = 0f,
    var isForwardShot: Boolean = false,
    var travelDist: Float = 0f,
    var maxTravelDist: Float = 150f,
    var velX: Float = 0f,
    var velZ: Float = 0f,
    var armTimer: Float = 0.35f,
    var lifeTimer: Float = 16f, // Oil dries in 16s; mine stays up to 28s
    var maxLife: Float = 16f,
    var active: Boolean = true,
    var hitMask: Int = 0 // Prevents same car triggering same oil slick every tick spam
)

enum class ProjectileKind { ENERGY_BOLT, BULLET }

class ActiveProjectile(
    val id: Int,
    val kind: ProjectileKind,
    val ownerIndex: Int,
    val homing: Boolean,
    var targetIndex: Int, // -1 = player, 0..N = rival, -2 = none
    var position: Vec3,
    var velX: Float,
    var velY: Float,
    var velZ: Float,
    var progress: Float,
    var lateralOffset: Float,
    var speedMs: Float,
    var maxSpeedMs: Float = speedMs,
    var accelMs2: Float = 0f,
    var ageSec: Float = 0f,
    var lifeTimer: Float,
    var active: Boolean = true
)

class ActiveShockwave(
    val id: Int,
    val ownerIndex: Int,
    var center: Vec3,
    var radius: Float = 1.0f,
    val maxRadius: Float = 8.2f,
    var lifeTimer: Float = 0.42f,
    val maxLife: Float = 0.42f,
    var hitMask: Int = 0,
    var active: Boolean = true
)

enum class ExplosionKind { FIREBALL, CYAN_ENERGY, PURPLE_DISARM, REPAIR_GREEN, IMPACT_FLASH }

class ActiveExplosion(
    var kind: ExplosionKind = ExplosionKind.FIREBALL,
    var position: Vec3 = Vec3.ZERO,
    var radius: Float = 0.5f,
    var maxRadius: Float = 5.5f,
    var life: Float = 0f,
    var maxLife: Float = 0.65f,
    var active: Boolean = false
)

class DebrisShard(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var rx: Float = 0f,
    var ry: Float = 0f,
    var rz: Float = 0f,
    var wx: Float = 0f,
    var wy: Float = 0f,
    var wz: Float = 0f,
    var scale: Float = 1f,
    var colorKind: Int = 0, // 0=paint/red, 1=carbon/dark, 2=glass/silver, 3=ember/orange
    var life: Float = 0f,
    var maxLife: Float = 2.0f
)

class SmokePuff(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var radius: Float = 0.4f,
    var isFire: Boolean = false,
    var life: Float = 0f,
    var maxLife: Float = 1.2f
)

/**
 * Lightweight event flags emitted by RacePhysicsEngine each frame for haptics & audio.
 */
class CombatEventState {
    var crashSeq: Int = 0
    var explosionSeq: Int = 0
    var explosionIntensity: Float = 0f
    var gunshotSeq: Int = 0
    var shellshockSeq: Int = 0
    var pickupSeq: Int = 0
    var repairSeq: Int = 0
    var lastToast: String = ""
    var toastTimer: Float = 0f
    var damageFlash: Float = 0f
    var incomingBoltWarning: Boolean = false
    var lockedRivalIndex: Int = -2
    var lockedRivalDist: Float = 0f
}
