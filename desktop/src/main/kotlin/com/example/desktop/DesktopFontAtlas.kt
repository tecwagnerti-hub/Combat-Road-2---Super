package com.example.desktop

import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.nio.ByteBuffer
import kotlin.math.ceil

/**
 * High-DPI anti-aliased OpenGL font atlas rendered via Java2D / TrueType.
 * Supports full Portuguese UTF-8 accents (á é í ó ú ã õ â ê ô ç º °) with zero external font files required.
 */
class DesktopFontAtlas(
    family: String,
    style: Int,
    private val pixelSize: Float
) {
    private data class Glyph(
        val u0: Float,
        val v0: Float,
        val u1: Float,
        val v1: Float,
        val w: Float,
        val h: Float,
        val advance: Float
    )

    private val glyphs = HashMap<Char, Glyph>(192)
    private var textureId: Int = 0
    val lineHeight: Float

    init {
        val chars = buildString {
            for (c in 32..126) append(c)
            append("ÁÉÍÓÚÀÈÌÒÙÂÊÔÃÕÇáéíóúàèìòùâêôãõçº°ª•–—×÷±")
        }.toCharArray().distinct()

        val font = Font(family, style, pixelSize.toInt())
        val tmpImg = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        val tmpG = tmpImg.createGraphics()
        tmpG.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        tmpG.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        tmpG.font = font
        val fm = tmpG.fontMetrics
        val ascent = fm.ascent
        val cellH = ceil(fm.height.toDouble()).toInt() + 6
        lineHeight = fm.height.toFloat()

        var maxW = 16
        for (ch in chars) {
            val cw = fm.charWidth(ch).coerceAtLeast(4) + 8
            if (cw > maxW) maxW = cw
        }
        tmpG.dispose()

        val cols = 16
        val rows = ceil(chars.size.toDouble() / cols).toInt()
        val atlasW = nextPow2(cols * maxW)
        val atlasH = nextPow2(rows * cellH)

        val img = BufferedImage(atlasW, atlasH, BufferedImage.TYPE_INT_ARGB)
        val g: Graphics2D = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        g.color = Color(0, 0, 0, 0)
        g.fillRect(0, 0, atlasW, atlasH)
        g.font = font
        g.color = Color.WHITE

        val gm = g.fontMetrics
        val pad = 3
        for ((idx, ch) in chars.withIndex()) {
            val col = idx % cols
            val row = idx / cols
            val x = col * maxW + pad
            val y = row * cellH + pad
            val adv = gm.charWidth(ch).toFloat().coerceAtLeast(pixelSize * 0.24f)
            val drawW = (adv + pad * 2f).coerceAtMost((maxW - 1).toFloat())
            g.drawString(ch.toString(), x.toFloat(), (y + ascent).toFloat())
            glyphs[ch] = Glyph(
                u0 = x.toFloat() / atlasW,
                v0 = y.toFloat() / atlasH,
                u1 = (x + drawW) / atlasW,
                v1 = (y + gm.height).toFloat() / atlasH,
                w = drawW,
                h = gm.height.toFloat(),
                advance = adv
            )
        }
        g.dispose()

        val pixels = IntArray(atlasW * atlasH)
        img.getRGB(0, 0, atlasW, atlasH, pixels, 0, atlasW)
        val buf: ByteBuffer = BufferUtils.createByteBuffer(atlasW * atlasH * 4)
        for (px in pixels) {
            buf.put(((px shr 16) and 0xFF).toByte())
            buf.put(((px shr 8) and 0xFF).toByte())
            buf.put((px and 0xFF).toByte())
            buf.put(((px shr 24) and 0xFF).toByte())
        }
        buf.flip()

        textureId = GL11.glGenTextures()
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, atlasW, atlasH, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf)
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0)
    }

    fun measureWidth(text: String, heightPx: Float): Float {
        if (text.isEmpty()) return 0f
        val scale = heightPx / pixelSize
        var w = 0f
        for (ch in text) {
            val g = glyphs[ch] ?: glyphs['?'] ?: continue
            w += g.advance * scale
        }
        return w
    }

    fun draw(text: String, x: Float, y: Float, heightPx: Float, r: Float, g: Float, b: Float, a: Float) {
        if (text.isEmpty() || textureId == 0) return
        val scale = heightPx / pixelSize
        var cx = x

        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId)
        GL11.glColor4f(r, g, b, a)
        GL11.glBegin(GL11.GL_QUADS)
        for (ch in text) {
            val gl = glyphs[ch] ?: glyphs[' '] ?: continue
            val gw = gl.w * scale
            val gh = gl.h * scale
            GL11.glTexCoord2f(gl.u0, gl.v0); GL11.glVertex2f(cx, y)
            GL11.glTexCoord2f(gl.u1, gl.v0); GL11.glVertex2f(cx + gw, y)
            GL11.glTexCoord2f(gl.u1, gl.v1); GL11.glVertex2f(cx + gw, y + gh)
            GL11.glTexCoord2f(gl.u0, gl.v1); GL11.glVertex2f(cx, y + gh)
            cx += gl.advance * scale
        }
        GL11.glEnd()
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0)
        GL11.glDisable(GL11.GL_TEXTURE_2D)
    }

    fun dispose() {
        if (textureId != 0) {
            GL11.glDeleteTextures(textureId)
            textureId = 0
        }
    }

    private fun nextPow2(v: Int): Int {
        var n = 1
        while (n < v) n = n shl 1
        return n
    }
}
