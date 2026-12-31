package android.opengl

import org.lwjgl.opengl.GL30

/**
 * Minimal desktop shim for GLES30 vertex-array calls used by GlMeshBuffer.
 */
object GLES30 {
    @JvmStatic
    fun glGenVertexArrays(n: Int, arrays: IntArray, offset: Int) {
        for (i in 0 until n) {
            arrays[offset + i] = GL30.glGenVertexArrays()
        }
    }

    @JvmStatic
    fun glBindVertexArray(array: Int) {
        GL30.glBindVertexArray(array)
    }

    @JvmStatic
    fun glDeleteVertexArrays(n: Int, arrays: IntArray, offset: Int) {
        for (i in 0 until n) {
            val id = arrays[offset + i]
            if (id != 0) GL30.glDeleteVertexArrays(id)
        }
    }
}
