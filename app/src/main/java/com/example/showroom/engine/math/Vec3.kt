package com.example.showroom.engine.math

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight immutable 3D vector for the standalone procedural showroom engine.
 * Zero external dependencies — ready to import into any Android game project.
 */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(scalar: Float): Vec3 = Vec3(x * scalar, y * scalar, z * scalar)
    operator fun unaryMinus(): Vec3 = Vec3(-x, -y, -z)

    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else UP
    }

    fun mirrorX(): Vec3 = Vec3(-x, y, z)

    fun rotateX(radians: Float): Vec3 {
        val c = cos(radians)
        val s = sin(radians)
        return Vec3(x, y * c - z * s, y * s + z * c)
    }

    fun rotateY(radians: Float): Vec3 {
        val c = cos(radians)
        val s = sin(radians)
        return Vec3(x * c + z * s, y, -x * s + z * c)
    }

    fun rotateZ(radians: Float): Vec3 {
        val c = cos(radians)
        val s = sin(radians)
        return Vec3(x * c - y * s, x * s + y * c, z)
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val UP = Vec3(0f, 1f, 0f)
        val RIGHT = Vec3(1f, 0f, 0f)
        val FORWARD = Vec3(0f, 0f, 1f)

        fun lerp(a: Vec3, b: Vec3, t: Float): Vec3 = Vec3(
            a.x + (b.x - a.x) * t,
            a.y + (b.y - a.y) * t,
            a.z + (b.z - a.z) * t
        )

        fun computeNormal(a: Vec3, b: Vec3, c: Vec3): Vec3 {
            return (b - a).cross(c - a).normalized()
        }
    }
}

/**
 * Compact RGBA color representation packed as normalized floats [0..1].
 */
data class Color4(val r: Float, val g: Float, val b: Float, val a: Float = 1f) {
    fun brighten(factor: Float): Color4 = Color4(
        (r * factor).coerceIn(0f, 1f),
        (g * factor).coerceIn(0f, 1f),
        (b * factor).coerceIn(0f, 1f),
        a
    )

    fun withAlpha(alpha: Float): Color4 = copy(a = alpha.coerceIn(0f, 1f))

    companion object {
        fun fromHex(hex: Long, alpha: Float = 1f): Color4 = Color4(
            r = ((hex shr 16) and 0xFF) / 255f,
            g = ((hex shr 8) and 0xFF) / 255f,
            b = (hex and 0xFF) / 255f,
            a = alpha
        )

        fun lerp(a: Color4, b: Color4, t: Float): Color4 = Color4(
            a.r + (b.r - a.r) * t,
            a.g + (b.g - a.g) * t,
            a.b + (b.b - a.b) * t,
            a.a + (b.a - a.a) * t
        )
    }
}

/**
 * Surface material parameters passed per-vertex into the showroom GLES shader.
 * Allows combining glossy clear-coat paint, matte tires, brushed alloy, carbon fiber,
 * dark glass, and emissive LED strips in a SINGLE draw call per mesh.
 */
data class VertexMaterial(
    val metallic: Float = 0.0f,
    val roughness: Float = 0.5f,
    val emissive: Float = 0.0f,
    val clearCoat: Float = 0.0f
) {
    companion object {
        val MATTE_RUBBER = VertexMaterial(metallic = 0.0f, roughness = 0.99f, emissive = 0f, clearCoat = 0.0f)
        val CARBON_FIBER = VertexMaterial(metallic = 0.22f, roughness = 0.38f, emissive = 0f, clearCoat = 0.32f)
        val DARK_PLASTIC = VertexMaterial(metallic = 0.04f, roughness = 0.78f, emissive = 0f, clearCoat = 0.0f)
        val ALLOY_METAL = VertexMaterial(metallic = 0.88f, roughness = 0.22f, emissive = 0f, clearCoat = 0.3f)
        val CHROME = VertexMaterial(metallic = 0.96f, roughness = 0.12f, emissive = 0f, clearCoat = 0.5f)
        val BRAKE_DISC = VertexMaterial(metallic = 0.78f, roughness = 0.38f, emissive = 0f, clearCoat = 0f)
        val CALIPER = VertexMaterial(metallic = 0.45f, roughness = 0.28f, emissive = 0f, clearCoat = 0.7f)
        val GLASS = VertexMaterial(metallic = 0.35f, roughness = 0.08f, emissive = 0f, clearCoat = 1.0f)
        val EMISSIVE_STRONG = VertexMaterial(metallic = 0f, roughness = 0.2f, emissive = 1.8f, clearCoat = 0f)
        val EMISSIVE_SOFT = VertexMaterial(metallic = 0f, roughness = 0.2f, emissive = 0.95f, clearCoat = 0f)
        val CONCRETE_GLOSS = VertexMaterial(metallic = 0.15f, roughness = 0.30f, emissive = 0f, clearCoat = 0.55f)
        val CONCRETE_MATTE = VertexMaterial(metallic = 0.04f, roughness = 0.82f, emissive = 0f, clearCoat = 0f)
        val STEEL_STRUCT = VertexMaterial(metallic = 0.65f, roughness = 0.42f, emissive = 0f, clearCoat = 0.1f)
        val PAINT_TOOL = VertexMaterial(metallic = 0.45f, roughness = 0.30f, emissive = 0f, clearCoat = 0.65f)
    }
}
