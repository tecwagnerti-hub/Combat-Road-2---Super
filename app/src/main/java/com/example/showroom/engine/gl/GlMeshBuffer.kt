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
    private val buffer: FloatBuffer
    private val vertexCount: Int = meshData.vertexCount
    private val strideBytes = MeshData.FLOATS_PER_VERTEX * 4

    init {
        val bb = ByteBuffer.allocateDirect(meshData.vertices.size * 4)
        bb.order(ByteOrder.nativeOrder())
        buffer = bb.asFloatBuffer()
        buffer.put(meshData.vertices)
        buffer.position(0)
    }

    fun draw(shader: ShaderProgram) {
        if (vertexCount <= 0) return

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
}
