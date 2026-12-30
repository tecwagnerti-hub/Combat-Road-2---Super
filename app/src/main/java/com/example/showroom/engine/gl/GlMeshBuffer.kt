package com.example.showroom.engine.gl

import android.opengl.GLES20
import android.opengl.GLES30
import com.example.showroom.engine.math.MeshData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Lightweight GPU vertex buffer wrapper storing interleaved procedural low-poly geometry.
 * Supports pre-packed direct FloatBuffers built on background threads so onDrawFrame()
 * performs zero direct-memory allocations during chunk streaming.
 */
class GlMeshBuffer(
    val vertexCount: Int,
    prepackedBuffer: FloatBuffer?
) {
    constructor(meshData: MeshData) : this(
        vertexCount = meshData.vertexCount,
        prepackedBuffer = packToDirectBuffer(meshData)
    )

    private var fallbackBuffer: FloatBuffer? = null
    private var vboId: Int = 0
    private var vaoId: Int = 0
    private val idScratch = IntArray(1)
    private val strideBytes = MeshData.FLOATS_PER_VERTEX * 4

    init {
        if (vertexCount > 0 && prepackedBuffer != null) {
            prepackedBuffer.position(0)
            GLES20.glGenBuffers(1, idScratch, 0)
            val id = idScratch[0]
            if (id != 0) {
                vboId = id
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
                GLES20.glBufferData(
                    GLES20.GL_ARRAY_BUFFER,
                    vertexCount * strideBytes,
                    prepackedBuffer,
                    GLES20.GL_STATIC_DRAW
                )
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            } else {
                fallbackBuffer = prepackedBuffer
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

            if (shader.aTrackUV >= 0) {
                GLES20.glEnableVertexAttribArray(shader.aTrackUV)
                GLES20.glVertexAttribPointer(shader.aTrackUV, 2, GLES20.GL_FLOAT, false, strideBytes, 14 * 4)
            }

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)

            if (shader.aTrackUV >= 0) {
                GLES20.glDisableVertexAttribArray(shader.aTrackUV)
            }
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

        if (shader.aTrackUV >= 0) {
            buffer.position(14)
            GLES20.glEnableVertexAttribArray(shader.aTrackUV)
            GLES20.glVertexAttribPointer(shader.aTrackUV, 2, GLES20.GL_FLOAT, false, strideBytes, buffer)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)

        if (shader.aTrackUV >= 0) {
            GLES20.glDisableVertexAttribArray(shader.aTrackUV)
        }
        GLES20.glDisableVertexAttribArray(shader.aPosition)
        GLES20.glDisableVertexAttribArray(shader.aNormal)
        GLES20.glDisableVertexAttribArray(shader.aColor)
        GLES20.glDisableVertexAttribArray(shader.aMaterial)
    }

    fun release() {
        val vao = vaoId
        if (vao != 0) {
            if (isEs3Context()) {
                idScratch[0] = vao
                GLES30.glDeleteVertexArrays(1, idScratch, 0)
            }
            vaoId = 0
        }
        val id = vboId
        if (id != 0) {
            idScratch[0] = id
            GLES20.glDeleteBuffers(1, idScratch, 0)
            vboId = 0
        }
        fallbackBuffer = null
    }

    companion object {
        fun isEs3Context(): Boolean {
            val ver = GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
            return ver.contains("OpenGL ES 3") || ver.contains("OpenGL ES 3.")
        }

        /**
         * Completes scene GPU disposal strictly on the active GL thread:
         * unbinds program/array buffer, deletes any VAOs (ES 3.0) and textures,
         * and flushes pending deletions with glFinish().
         */
        fun cleanupGlPipeline(
            vaos: IntArray = IntArray(0),
            textures: IntArray = IntArray(0)
        ) {
            GLES20.glUseProgram(0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            if (vaos.isNotEmpty() && isEs3Context()) {
                GLES30.glDeleteVertexArrays(vaos.size, vaos, 0)
            }
            if (textures.isNotEmpty()) {
                GLES20.glDeleteTextures(textures.size, textures, 0)
            }
            GLES20.glFinish()
        }

        fun packToDirectBuffer(meshData: MeshData): FloatBuffer? {
            if (meshData.vertexCount <= 0 || meshData.vertices.isEmpty()) return null
            val bb = ByteBuffer.allocateDirect(meshData.vertices.size * 4)
            bb.order(ByteOrder.nativeOrder())
            val floatBuf = bb.asFloatBuffer()
            floatBuf.put(meshData.vertices)
            floatBuf.position(0)
            return floatBuf
        }
    }
}
