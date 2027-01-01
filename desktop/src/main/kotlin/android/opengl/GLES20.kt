package android.opengl

import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL20
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.FloatBuffer

/**
 * Lightweight desktop shim mapping Android GLES20 calls directly to LWJGL OpenGL 2.1+.
 * Allows sharing ShaderProgram, GlMeshBuffer, ShowroomRenderer, CombatEffects3D, and
 * RaceRenderer unchanged between Android APK and Windows EXE builds.
 */
object GLES20 {
    const val GL_ARRAY_BUFFER: Int = GL15.GL_ARRAY_BUFFER
    const val GL_STATIC_DRAW: Int = GL15.GL_STATIC_DRAW
    const val GL_DYNAMIC_DRAW: Int = GL15.GL_DYNAMIC_DRAW
    const val GL_FLOAT: Int = GL11.GL_FLOAT
    const val GL_TRIANGLES: Int = GL11.GL_TRIANGLES

    const val GL_VERTEX_SHADER: Int = GL20.GL_VERTEX_SHADER
    const val GL_FRAGMENT_SHADER: Int = GL20.GL_FRAGMENT_SHADER
    const val GL_COMPILE_STATUS: Int = GL20.GL_COMPILE_STATUS
    const val GL_LINK_STATUS: Int = GL20.GL_LINK_STATUS

    const val GL_COLOR_BUFFER_BIT: Int = GL11.GL_COLOR_BUFFER_BIT
    const val GL_DEPTH_BUFFER_BIT: Int = GL11.GL_DEPTH_BUFFER_BIT
    const val GL_STENCIL_BUFFER_BIT: Int = GL11.GL_STENCIL_BUFFER_BIT

    const val GL_DEPTH_TEST: Int = GL11.GL_DEPTH_TEST
    const val GL_LEQUAL: Int = GL11.GL_LEQUAL
    const val GL_CULL_FACE: Int = GL11.GL_CULL_FACE
    const val GL_BLEND: Int = GL11.GL_BLEND
    const val GL_SRC_ALPHA: Int = GL11.GL_SRC_ALPHA
    const val GL_ONE_MINUS_SRC_ALPHA: Int = GL11.GL_ONE_MINUS_SRC_ALPHA
    const val GL_ONE: Int = GL11.GL_ONE

    const val GL_STENCIL_TEST: Int = GL11.GL_STENCIL_TEST
    const val GL_ALWAYS: Int = GL11.GL_ALWAYS
    const val GL_EQUAL: Int = GL11.GL_EQUAL
    const val GL_KEEP: Int = GL11.GL_KEEP
    const val GL_REPLACE: Int = GL11.GL_REPLACE
    const val GL_INCR: Int = GL11.GL_INCR

    const val GL_SCISSOR_TEST: Int = GL11.GL_SCISSOR_TEST
    const val GL_POLYGON_OFFSET_FILL: Int = GL11.GL_POLYGON_OFFSET_FILL
    const val GL_VERSION: Int = GL11.GL_VERSION
    const val GL_EXTENSIONS: Int = GL11.GL_EXTENSIONS

    const val GL_TEXTURE_2D: Int = GL11.GL_TEXTURE_2D
    const val GL_TEXTURE0: Int = GL13.GL_TEXTURE0
    const val GL_RGBA: Int = GL11.GL_RGBA
    const val GL_UNSIGNED_BYTE: Int = GL11.GL_UNSIGNED_BYTE
    const val GL_TEXTURE_MIN_FILTER: Int = GL11.GL_TEXTURE_MIN_FILTER
    const val GL_TEXTURE_MAG_FILTER: Int = GL11.GL_TEXTURE_MAG_FILTER
    const val GL_TEXTURE_WRAP_S: Int = GL11.GL_TEXTURE_WRAP_S
    const val GL_TEXTURE_WRAP_T: Int = GL11.GL_TEXTURE_WRAP_T
    const val GL_LINEAR: Int = GL11.GL_LINEAR
    const val GL_CLAMP_TO_EDGE: Int = GL12.GL_CLAMP_TO_EDGE

    private val precisionRegex = Regex("""^\s*precision\s+(lowp|mediump|highp)\s+\w+\s*;\s*$""", RegexOption.MULTILINE)
    private val esExtRegex = Regex("""^\s*#extension\s+GL_OES_standard_derivatives\s*:\s*enable\s*$""", RegexOption.MULTILINE)
    private val ifdefExtRegex = Regex("""^\s*#ifdef\s+GL_OES_standard_derivatives\s*$""", RegexOption.MULTILINE)

    @JvmStatic
    fun glGetString(name: Int): String? = GL11.glGetString(name)

    @JvmStatic
    fun glGenBuffers(n: Int, buffers: IntArray, offset: Int) {
        for (i in 0 until n) {
            buffers[offset + i] = GL15.glGenBuffers()
        }
    }

    @JvmStatic
    fun glDeleteBuffers(n: Int, buffers: IntArray, offset: Int) {
        for (i in 0 until n) {
            val id = buffers[offset + i]
            if (id != 0) GL15.glDeleteBuffers(id)
        }
    }

    @JvmStatic
    fun glGenTextures(n: Int, textures: IntArray, offset: Int) {
        for (i in 0 until n) {
            textures[offset + i] = GL11.glGenTextures()
        }
    }

    @JvmStatic
    fun glBindTexture(target: Int, texture: Int) {
        GL11.glBindTexture(target, texture)
    }

    @JvmStatic
    fun glActiveTexture(texture: Int) {
        GL13.glActiveTexture(texture)
    }

    @JvmStatic
    fun glTexParameteri(target: Int, pname: Int, param: Int) {
        GL11.glTexParameteri(target, pname, param)
    }

    @JvmStatic
    fun glTexImage2D(
        target: Int,
        level: Int,
        internalformat: Int,
        width: Int,
        height: Int,
        border: Int,
        format: Int,
        type: Int,
        pixels: Buffer?
    ) {
        when (pixels) {
            is ByteBuffer -> GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, pixels)
            null -> GL11.glTexImage2D(target, level, internalformat, width, height, border, format, type, null as ByteBuffer?)
            else -> throw UnsupportedOperationException("Unsupported texture buffer type: ${pixels::class.java}")
        }
    }

    @JvmStatic
    fun glDeleteTextures(n: Int, textures: IntArray, offset: Int) {
        for (i in 0 until n) {
            val id = textures[offset + i]
            if (id != 0) GL11.glDeleteTextures(id)
        }
    }

    @JvmStatic
    fun glFinish() {
        GL11.glFinish()
    }

    @JvmStatic
    fun glBindBuffer(target: Int, buffer: Int) {
        GL15.glBindBuffer(target, buffer)
    }

    @JvmStatic
    fun glBufferData(target: Int, size: Int, data: Buffer?, usage: Int) {
        when (data) {
            is FloatBuffer -> GL15.glBufferData(target, data, usage)
            null -> GL15.glBufferData(target, size.toLong(), usage)
            else -> throw UnsupportedOperationException("Unsupported buffer type: ${data::class.java}")
        }
    }

    @JvmStatic
    fun glBufferSubData(target: Int, offset: Int, size: Int, data: Buffer?) {
        when (data) {
            is FloatBuffer -> GL15.glBufferSubData(target, offset.toLong(), data)
            null -> Unit
            else -> throw UnsupportedOperationException("Unsupported buffer type: ${data::class.java}")
        }
    }

    @JvmStatic
    fun glEnableVertexAttribArray(index: Int) {
        if (index >= 0) GL20.glEnableVertexAttribArray(index)
    }

    @JvmStatic
    fun glDisableVertexAttribArray(index: Int) {
        if (index >= 0) GL20.glDisableVertexAttribArray(index)
    }

    @JvmStatic
    fun glVertexAttribPointer(indx: Int, size: Int, type: Int, normalized: Boolean, stride: Int, offset: Int) {
        if (indx >= 0) GL20.glVertexAttribPointer(indx, size, type, normalized, stride, offset.toLong())
    }

    @JvmStatic
    fun glVertexAttribPointer(indx: Int, size: Int, type: Int, normalized: Boolean, stride: Int, ptr: Buffer) {
        if (indx < 0) return
        if (ptr is FloatBuffer) {
            GL20.glVertexAttribPointer(indx, size, type, normalized, stride, ptr)
        } else {
            throw UnsupportedOperationException("Unsupported attrib buffer type: ${ptr::class.java}")
        }
    }

    @JvmStatic
    fun glDrawArrays(mode: Int, first: Int, count: Int) {
        GL11.glDrawArrays(mode, first, count)
    }

    @JvmStatic
    fun glCreateShader(type: Int): Int = GL20.glCreateShader(type)

    @JvmStatic
    fun glShaderSource(shader: Int, source: String) {
        val adapted = if (source.contains("#version")) {
            source
        } else {
            val cleaned = ifdefExtRegex.replace(
                esExtRegex.replace(precisionRegex.replace(source, ""), ""),
                "#if 1"
            )
            "#version 120\n$cleaned"
        }
        GL20.glShaderSource(shader, adapted)
    }

    @JvmStatic
    fun glCompileShader(shader: Int) {
        GL20.glCompileShader(shader)
    }

    @JvmStatic
    fun glGetShaderiv(shader: Int, pname: Int, params: IntArray, offset: Int) {
        params[offset] = GL20.glGetShaderi(shader, pname)
    }

    @JvmStatic
    fun glGetShaderInfoLog(shader: Int): String = GL20.glGetShaderInfoLog(shader)

    @JvmStatic
    fun glDeleteShader(shader: Int) {
        GL20.glDeleteShader(shader)
    }

    @JvmStatic
    fun glCreateProgram(): Int = GL20.glCreateProgram()

    @JvmStatic
    fun glAttachShader(program: Int, shader: Int) {
        GL20.glAttachShader(program, shader)
    }

    @JvmStatic
    fun glLinkProgram(program: Int) {
        GL20.glLinkProgram(program)
    }

    @JvmStatic
    fun glGetProgramiv(program: Int, pname: Int, params: IntArray, offset: Int) {
        params[offset] = GL20.glGetProgrami(program, pname)
    }

    @JvmStatic
    fun glGetProgramInfoLog(program: Int): String = GL20.glGetProgramInfoLog(program)

    @JvmStatic
    fun glDeleteProgram(program: Int) {
        GL20.glDeleteProgram(program)
    }

    @JvmStatic
    fun glUseProgram(program: Int) {
        GL20.glUseProgram(program)
    }

    @JvmStatic
    fun glGetAttribLocation(program: Int, name: String): Int = GL20.glGetAttribLocation(program, name)

    @JvmStatic
    fun glGetUniformLocation(program: Int, name: String): Int = GL20.glGetUniformLocation(program, name)

    @JvmStatic
    fun glUniform1i(location: Int, x: Int) {
        if (location >= 0) GL20.glUniform1i(location, x)
    }

    @JvmStatic
    fun glUniform1f(location: Int, x: Float) {
        if (location >= 0) GL20.glUniform1f(location, x)
    }

    @JvmStatic
    fun glUniform2f(location: Int, x: Float, y: Float) {
        if (location >= 0) GL20.glUniform2f(location, x, y)
    }

    @JvmStatic
    fun glUniform3f(location: Int, x: Float, y: Float, z: Float) {
        if (location >= 0) GL20.glUniform3f(location, x, y, z)
    }

    @JvmStatic
    fun glUniform4f(location: Int, x: Float, y: Float, z: Float, w: Float) {
        if (location >= 0) GL20.glUniform4f(location, x, y, z, w)
    }

    @JvmStatic
    fun glUniformMatrix3fv(location: Int, count: Int, transpose: Boolean, value: FloatArray, offset: Int) {
        if (location < 0) return
        if (offset == 0 && count == 1 && value.size == 9) {
            GL20.glUniformMatrix3fv(location, transpose, value)
        } else {
            val slice = value.copyOfRange(offset, offset + count * 9)
            GL20.glUniformMatrix3fv(location, transpose, slice)
        }
    }

    @JvmStatic
    fun glUniformMatrix4fv(location: Int, count: Int, transpose: Boolean, value: FloatArray, offset: Int) {
        if (location < 0) return
        if (offset == 0 && count == 1 && value.size == 16) {
            GL20.glUniformMatrix4fv(location, transpose, value)
        } else {
            val slice = value.copyOfRange(offset, offset + count * 16)
            GL20.glUniformMatrix4fv(location, transpose, slice)
        }
    }

    @JvmStatic
    fun glEnable(cap: Int) {
        GL11.glEnable(cap)
    }

    @JvmStatic
    fun glDisable(cap: Int) {
        GL11.glDisable(cap)
    }

    @JvmStatic
    fun glDepthFunc(func: Int) {
        GL11.glDepthFunc(func)
    }

    @JvmStatic
    fun glDepthMask(flag: Boolean) {
        GL11.glDepthMask(flag)
    }

    @JvmStatic
    fun glColorMask(red: Boolean, green: Boolean, blue: Boolean, alpha: Boolean) {
        GL11.glColorMask(red, green, blue, alpha)
    }

    @JvmStatic
    fun glBlendFunc(sfactor: Int, dfactor: Int) {
        GL11.glBlendFunc(sfactor, dfactor)
    }

    @JvmStatic
    fun glStencilFunc(func: Int, ref: Int, mask: Int) {
        GL11.glStencilFunc(func, ref, mask)
    }

    @JvmStatic
    fun glStencilOp(fail: Int, zfail: Int, zpass: Int) {
        GL11.glStencilOp(fail, zfail, zpass)
    }

    @JvmStatic
    fun glStencilMask(mask: Int) {
        GL11.glStencilMask(mask)
    }

    @JvmStatic
    fun glClearStencil(s: Int) {
        GL11.glClearStencil(s)
    }

    @JvmStatic
    fun glClearColor(red: Float, green: Float, blue: Float, alpha: Float) {
        GL11.glClearColor(red, green, blue, alpha)
    }

    @JvmStatic
    fun glClear(mask: Int) {
        GL11.glClear(mask)
    }

    @JvmStatic
    fun glViewport(x: Int, y: Int, width: Int, height: Int) {
        GL11.glViewport(x, y, width, height)
    }

    @JvmStatic
    fun glScissor(x: Int, y: Int, width: Int, height: Int) {
        GL11.glScissor(x, y, width, height)
    }

    @JvmStatic
    fun glPolygonOffset(factor: Float, units: Float) {
        GL11.glPolygonOffset(factor, units)
    }
}
