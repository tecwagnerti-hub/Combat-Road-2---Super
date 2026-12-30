package com.example.showroom.engine.gl

import android.opengl.GLES20
import com.example.showroom.engine.math.MeshData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Lightweight GPU vertex buffer wrapper storing interleaved procedural low-poly geometry.
 * Automatically handles GL upload, attribute binding, drawing, and safe disposal.
 */
class GlMeshBuffer(meshData: MeshData) {
    private var fallbackBuffer: FloatBuffer? = null
    private var vboId: Int = 0
    private val vertexCount: Int = meshData.vertexCount
    private val strideBytes = MeshData.FLOATS_PER_VERTEX * 4

    init {
        if (vertexCount > 0 && meshData.vertices.isNotEmpty()) {
            val bb = ByteBuffer.allocateDirect(meshData.vertices.size * 4)
            bb.order(ByteOrder.nativeOrder())
            val floatBuf = bb.asFloatBuffer()
            floatBuf.put(meshData.vertices)
            floatBuf.position(0)

            val buffers = IntArray(1)
            GLES20.glGenBuffers(1, buffers, 0)
            val id = buffers[0]
            if (id != 0) {
                vboId = id
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
                GLES20.glBufferData(
                    GLES20.GL_ARRAY_BUFFER,
                    meshData.vertices.size * 4,
                    floatBuf,
                    GLES20.GL_STATIC_DRAW
                )
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            } else {
                fallbackBuffer = floatBuf
            }
        }
    }

    fun draw(shader: ShaderProgram) {
        if (vertexCount <= 0) return

        val id = vboId
        if (id != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
            GLES20.glEnableVertexAttribArray(shader.aPosition)
            GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, strideBytes, 0)

            GLES20.glEnableVertexAttribArray(shader.aNormal)
            GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, strideBytes, 3 * 4)

            GLES20.glEnableVertexAttribArray(shader.aColor)
            GLES20.glVertexAttribPointer(shader.aColor, 4, GLES20.GL_FLOAT, false, strideBytes, 6 * 4)

            GLES20.glEnableVertexAttribArray(shader.aMaterial)
            GLES20.glVertexAttribPointer(shader.aMaterial, 4, GLES20.GL_FLOAT, false, strideBytes, 10 * 4)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)

            GLES20.glDisableVertexAttribArray(shader.aPosition)
            GLES20.glDisableVertexAttribArray(shader.aNormal)
            GLES20.glDisableVertexAttribArray(shader.aColor)
            GLES20.glDisableVertexAttribArray(shader.aMaterial)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            return
        }

        val buffer = fallbackBuffer ?: return
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, strideBytes, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, strideBytes, buffer)

        buffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 4, GLES20.GL_FLOAT, false, strideBytes, buffer)

        buffer.position(10)
        GLES20.glEnableVertexAttribArray(shader.aMaterial)
        GLES20.glVertexAttribPointer(shader.aMaterial, 4, GLES20.GL_FLOAT, false, strideBytes, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)

        GLES20.glDisableVertexAttribArray(shader.aPosition)
        GLES20.glDisableVertexAttribArray(shader.aNormal)
        GLES20.glDisableVertexAttribArray(shader.aColor)
        GLES20.glDisableVertexAttribArray(shader.aMaterial)
    }

    fun release() {
        val id = vboId
        if (id != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(id), 0)
            vboId = 0
        }
        fallbackBuffer = null
    }
}
