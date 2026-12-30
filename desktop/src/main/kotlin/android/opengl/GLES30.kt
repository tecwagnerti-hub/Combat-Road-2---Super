package android.opengl

import org.lwjgl.opengl.GL30

/**
 * Minimal desktop shim for GLES30 vertex-array deletion calls used during scene disposal.
 */
object GLES30 {
    @JvmStatic
    fun glDeleteVertexArrays(n: Int, arrays: IntArray, offset: Int) {
        for (i in 0 until n) {
            val id = arrays[offset + i]
            if (id != 0) GL30.glDeleteVertexArrays(id)
        }
    }
}
