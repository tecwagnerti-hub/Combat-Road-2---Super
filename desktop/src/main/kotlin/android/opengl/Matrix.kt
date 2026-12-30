package android.opengl

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure Kotlin column-major 4x4 matrix helper matching android.opengl.Matrix semantics.
 */
object Matrix {
    private val tempMat = FloatArray(32)

    @JvmStatic
    fun setIdentityM(sm: FloatArray, smOffset: Int) {
        for (i in 0..15) sm[smOffset + i] = 0f
        sm[smOffset + 0] = 1f
        sm[smOffset + 5] = 1f
        sm[smOffset + 10] = 1f
        sm[smOffset + 15] = 1f
    }

    @JvmStatic
    fun multiplyMM(result: FloatArray, resultOffset: Int, lhs: FloatArray, lhsOffset: Int, rhs: FloatArray, rhsOffset: Int) {
        val out = FloatArray(16)
        for (col in 0..3) {
            val r0 = rhs[rhsOffset + col * 4 + 0]
            val r1 = rhs[rhsOffset + col * 4 + 1]
            val r2 = rhs[rhsOffset + col * 4 + 2]
            val r3 = rhs[rhsOffset + col * 4 + 3]
            for (row in 0..3) {
                out[col * 4 + row] =
                    lhs[lhsOffset + 0 * 4 + row] * r0 +
                    lhs[lhsOffset + 1 * 4 + row] * r1 +
                    lhs[lhsOffset + 2 * 4 + row] * r2 +
                    lhs[lhsOffset + 3 * 4 + row] * r3
            }
        }
        System.arraycopy(out, 0, result, resultOffset, 16)
    }

    @JvmStatic
    fun multiplyMV(resultVec: FloatArray, resultVecOffset: Int, lhsMat: FloatArray, lhsMatOffset: Int, rhsVec: FloatArray, rhsVecOffset: Int) {
        val x = rhsVec[rhsVecOffset + 0]
        val y = rhsVec[rhsVecOffset + 1]
        val z = rhsVec[rhsVecOffset + 2]
        val w = rhsVec[rhsVecOffset + 3]
        val o0 = lhsMat[lhsMatOffset + 0] * x + lhsMat[lhsMatOffset + 4] * y + lhsMat[lhsMatOffset + 8] * z + lhsMat[lhsMatOffset + 12] * w
        val o1 = lhsMat[lhsMatOffset + 1] * x + lhsMat[lhsMatOffset + 5] * y + lhsMat[lhsMatOffset + 9] * z + lhsMat[lhsMatOffset + 13] * w
        val o2 = lhsMat[lhsMatOffset + 2] * x + lhsMat[lhsMatOffset + 6] * y + lhsMat[lhsMatOffset + 10] * z + lhsMat[lhsMatOffset + 14] * w
        val o3 = lhsMat[lhsMatOffset + 3] * x + lhsMat[lhsMatOffset + 7] * y + lhsMat[lhsMatOffset + 11] * z + lhsMat[lhsMatOffset + 15] * w
        resultVec[resultVecOffset + 0] = o0
        resultVec[resultVecOffset + 1] = o1
        resultVec[resultVecOffset + 2] = o2
        resultVec[resultVecOffset + 3] = o3
    }

    @JvmStatic
    fun translateM(m: FloatArray, mOffset: Int, x: Float, y: Float, z: Float) {
        for (i in 0..3) {
            val mi = mOffset + i
            m[12 + mi] += m[mi] * x + m[4 + mi] * y + m[8 + mi] * z
        }
    }

    @JvmStatic
    fun scaleM(m: FloatArray, mOffset: Int, x: Float, y: Float, z: Float) {
        for (i in 0..3) {
            val mi = mOffset + i
            m[mi] *= x
            m[4 + mi] *= y
            m[8 + mi] *= z
        }
    }

    @JvmStatic
    fun rotateM(m: FloatArray, mOffset: Int, a: Float, x: Float, y: Float, z: Float) {
        synchronized(tempMat) {
            setRotateM(tempMat, 0, a, x, y, z)
            multiplyMM(tempMat, 16, m, mOffset, tempMat, 0)
            System.arraycopy(tempMat, 16, m, mOffset, 16)
        }
    }

    @JvmStatic
    fun setRotateM(rm: FloatArray, rmOffset: Int, a: Float, xIn: Float, yIn: Float, zIn: Float) {
        rm[rmOffset + 3] = 0f
        rm[rmOffset + 7] = 0f
        rm[rmOffset + 11] = 0f
        rm[rmOffset + 12] = 0f
        rm[rmOffset + 13] = 0f
        rm[rmOffset + 14] = 0f
        rm[rmOffset + 15] = 1f

        val rad = a * (Math.PI / 180.0).toFloat()
        val s = sin(rad)
        val c = cos(rad)
        var x = xIn
        var y = yIn
        var z = zIn
        if (x == 1f && y == 0f && z == 0f) {
            rm[rmOffset + 5] = c; rm[rmOffset + 10] = c
            rm[rmOffset + 6] = s; rm[rmOffset + 9] = -s
            rm[rmOffset + 1] = 0f; rm[rmOffset + 2] = 0f
            rm[rmOffset + 4] = 0f; rm[rmOffset + 8] = 0f
            rm[rmOffset + 0] = 1f
        } else if (x == 0f && y == 1f && z == 0f) {
            rm[rmOffset + 0] = c; rm[rmOffset + 10] = c
            rm[rmOffset + 8] = s; rm[rmOffset + 2] = -s
            rm[rmOffset + 1] = 0f; rm[rmOffset + 4] = 0f
            rm[rmOffset + 6] = 0f; rm[rmOffset + 9] = 0f
            rm[rmOffset + 5] = 1f
        } else if (x == 0f && y == 0f && z == 1f) {
            rm[rmOffset + 0] = c; rm[rmOffset + 5] = c
            rm[rmOffset + 1] = s; rm[rmOffset + 4] = -s
            rm[rmOffset + 2] = 0f; rm[rmOffset + 6] = 0f
            rm[rmOffset + 8] = 0f; rm[rmOffset + 9] = 0f
            rm[rmOffset + 10] = 1f
        } else {
            val len = sqrt(x * x + y * y + z * z)
            if (len != 0f && len != 1f) {
                val recip = 1f / len
                x *= recip; y *= recip; z *= recip
            }
            val nc = 1f - c
            val xy = x * y; val yz = y * z; val zx = z * x
            val xs = x * s; val ys = y * s; val zs = z * s
            rm[rmOffset + 0] = x * x * nc + c
            rm[rmOffset + 4] = xy * nc - zs
            rm[rmOffset + 8] = zx * nc + ys
            rm[rmOffset + 1] = xy * nc + zs
            rm[rmOffset + 5] = y * y * nc + c
            rm[rmOffset + 9] = yz * nc - xs
            rm[rmOffset + 2] = zx * nc - ys
            rm[rmOffset + 6] = yz * nc + xs
            rm[rmOffset + 10] = z * z * nc + c
        }
    }

    @JvmStatic
    fun perspectiveM(m: FloatArray, offset: Int, fovy: Float, aspect: Float, zNear: Float, zFar: Float) {
        val f = 1f / tan(fovy * (Math.PI / 360.0)).toFloat()
        val rangeReciprocal = 1f / (zNear - zFar)
        m[offset + 0] = f / aspect
        m[offset + 1] = 0f
        m[offset + 2] = 0f
        m[offset + 3] = 0f

        m[offset + 4] = 0f
        m[offset + 5] = f
        m[offset + 6] = 0f
        m[offset + 7] = 0f

        m[offset + 8] = 0f
        m[offset + 9] = 0f
        m[offset + 10] = (zFar + zNear) * rangeReciprocal
        m[offset + 11] = -1f

        m[offset + 12] = 0f
        m[offset + 13] = 0f
        m[offset + 14] = 2f * zFar * zNear * rangeReciprocal
        m[offset + 15] = 0f
    }

    @JvmStatic
    fun setLookAtM(
        rm: FloatArray,
        rmOffset: Int,
        eyeX: Float,
        eyeY: Float,
        eyeZ: Float,
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        upX: Float,
        upY: Float,
        upZ: Float
    ) {
        var fx = centerX - eyeX
        var fy = centerY - eyeY
        var fz = centerZ - eyeZ
        val rlf = 1f / sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-6f)
        fx *= rlf; fy *= rlf; fz *= rlf

        var sx = fy * upZ - fz * upY
        var sy = fz * upX - fx * upZ
        var sz = fx * upY - fy * upX
        val rls = 1f / sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-6f)
        sx *= rls; sy *= rls; sz *= rls

        val ux = sy * fz - sz * fy
        val uy = sz * fx - sx * fz
        val uz = sx * fy - sy * fx

        rm[rmOffset + 0] = sx
        rm[rmOffset + 1] = ux
        rm[rmOffset + 2] = -fx
        rm[rmOffset + 3] = 0f

        rm[rmOffset + 4] = sy
        rm[rmOffset + 5] = uy
        rm[rmOffset + 6] = -fy
        rm[rmOffset + 7] = 0f

        rm[rmOffset + 8] = sz
        rm[rmOffset + 9] = uz
        rm[rmOffset + 10] = -fz
        rm[rmOffset + 11] = 0f

        rm[rmOffset + 12] = 0f
        rm[rmOffset + 13] = 0f
        rm[rmOffset + 14] = 0f
        rm[rmOffset + 15] = 1f

        translateM(rm, rmOffset, -eyeX, -eyeY, -eyeZ)
    }
}
