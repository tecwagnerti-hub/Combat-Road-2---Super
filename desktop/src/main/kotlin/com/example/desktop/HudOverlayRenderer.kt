package com.example.desktop

import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.race.RaceHudSnapshot
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL20
import org.lwjgl.stb.STBEasyFont
import java.nio.ByteBuffer
import java.text.Normalizer

data class HudButtonRect(
    val id: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
) {
    fun contains(px: Float, py: Float): Boolean = px in x..(x + w) && py in y..(y + h)
}

/**
 * Crisp zero-dependency OpenGL 2.1 2D overlay renderer powered by STBEasyFont.
 * Renders interactive clickable buttons for the Showroom/Menu AND Race/Combat Road HUD!
 */
class HudOverlayRenderer {
    private val textBuffer: ByteBuffer = BufferUtils.createByteBuffer(65536)
    val showroomButtons = ArrayList<HudButtonRect>()
    val raceButtons = ArrayList<HudButtonRect>()

    private fun begin2D(width: Int, height: Int) {
        GL20.glUseProgram(0)
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0)
        GL11.glDisable(GL11.GL_DEPTH_TEST)
        GL11.glDisable(GL11.GL_STENCIL_TEST)
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        GL11.glDisable(GL11.GL_CULL_FACE)
        GL11.glEnable(GL11.GL_BLEND)
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GL11.glViewport(0, 0, width, height)

        GL11.glMatrixMode(GL11.GL_PROJECTION)
        GL11.glPushMatrix()
        GL11.glLoadIdentity()
        GL11.glOrtho(0.0, width.toDouble(), height.toDouble(), 0.0, -1.0, 1.0)

        GL11.glMatrixMode(GL11.GL_MODELVIEW)
        GL11.glPushMatrix()
        GL11.glLoadIdentity()
    }

    private fun end2D() {
        GL11.glMatrixMode(GL11.GL_MODELVIEW)
        GL11.glPopMatrix()
        GL11.glMatrixMode(GL11.GL_PROJECTION)
        GL11.glPopMatrix()
        GL11.glEnable(GL11.GL_DEPTH_TEST)
    }

    private fun drawButton(
        list: MutableList<HudButtonRect>,
        id: String,
        label: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        accentR: Float = 0.24f,
        accentG: Float = 0.34f,
        accentB: Float = 0.48f,
        fillAlpha: Float = 0.86f,
        primary: Boolean = false
    ) {
        list.add(HudButtonRect(id, x, y, w, h))
        if (primary) {
            fillRect(x, y, w, h, 0.96f, 0.38f, 0.10f, 0.95f)
            borderRect(x, y, w, h, 2f, 1.0f, 0.78f, 0.26f, 1.0f)
            drawText(label, x + (w - label.length * 9.5f) * 0.5f, y + h * 0.5f - 7f, 1.65f, 1f, 1f, 1f, 1f)
        } else {
            fillRect(x, y, w, h, 0.07f, 0.10f, 0.15f, fillAlpha)
            borderRect(x, y, w, h, 1.4f, accentR, accentG, accentB, 0.88f)
            drawText(label, x + (w - label.length * 6.8f) * 0.5f, y + h * 0.5f - 5f, 1.15f, 0.95f, 0.97f, 1.0f, 1f)
        }
    }

    fun drawShowroomHud(
        width: Int,
        height: Int,
        config: CarBuildConfig,
        raceMode: RaceMode,
        trackName: String,
        aiDifficulty: AiDifficulty,
        cameraPreset: CameraPreset,
        autoOrbit: Boolean,
        musicEnabled: Boolean
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        showroomButtons.clear()
        begin2D(width, height)

        // Top-left brand badge
        fillRect(20f, 18f, 340f, 70f, 0.05f, 0.07f, 0.11f, 0.82f)
        fillRect(20f, 18f, 5f, 70f, 1.0f, 0.42f, 0.10f, 1.0f)
        drawText("COMBAT ROAD 2", 38f, 29f, 2.25f, 0.96f, 0.97f, 0.99f, 1.0f)
        drawText("SUPER 1.6.0  |  WINDOWS EDITION", 39f, 60f, 1.18f, 1.0f, 0.50f, 0.18f, 0.95f)

        // Music toggle button top-left under badge
        drawButton(
            showroomButtons, "music",
            if (musicEnabled) "MUSICA: LIGADA [U]" else "MUSICA: OFF [U]",
            20f, 96f, 175f, 30f,
            accentR = if (musicEnabled) 0.18f else 0.55f,
            accentG = if (musicEnabled) 0.82f else 0.25f,
            accentB = if (musicEnabled) 0.96f else 0.25f
        )

        // Top-right car specs card
        val cardW = 330f
        val cardX = w - cardW - 20f
        fillRect(cardX, 18f, cardW, 186f, 0.05f, 0.07f, 0.11f, 0.84f)
        borderRect(cardX, 18f, cardW, 186f, 1.5f, 0.25f, 0.34f, 0.48f, 0.65f)
        val car = config.carId
        drawText(car.displayName, cardX + 16f, 30f, 1.85f, 1.0f, 1.0f, 1.0f, 1.0f)
        drawText("${car.manufacturer}  |  ${car.year}", cardX + 16f, 54f, 1.15f, 0.68f, 0.76f, 0.88f, 0.95f)
        drawStatBar("POTENCIA", "${car.horsepower} CV", car.powerScore, cardX + 16f, 78f, cardW - 32f, 1.0f, 0.45f, 0.12f)
        drawStatBar("VEL. MAX", "${car.topSpeedKmh} KM/H", car.speedScore, cardX + 16f, 106f, cardW - 32f, 0.14f, 0.82f, 0.96f)
        drawStatBar("0-100", "${car.zeroToHundred} S", car.accelScore, cardX + 16f, 134f, cardW - 32f, 0.98f, 0.76f, 0.14f)
        drawStatBar("ADERENCIA", "${(car.gripScore * 100).toInt()}%", car.gripScore, cardX + 16f, 162f, cardW - 32f, 0.30f, 0.86f, 0.46f)

        // Interactive bottom garage & race launch panel
        val barH = 114f
        val barY = h - barH - 14f
        fillRect(16f, barY, w - 32f, barH, 0.05f, 0.07f, 0.11f, 0.88f)
        borderRect(16f, barY, w - 32f, barH, 1.5f, 1.0f, 0.42f, 0.10f, 0.58f)

        // Row 1: clickable customization buttons
        val bY1 = barY + 12f
        val bh = 32f
        var bx = 28f
        drawButton(showroomButtons, "car_prev", "< CARRO", bx, bY1, 90f, bh); bx += 96f
        drawButton(showroomButtons, "car_next", "CARRO >", bx, bY1, 90f, bh); bx += 96f
        drawButton(showroomButtons, "paint", "COR [P]", bx, bY1, 88f, bh); bx += 94f
        drawButton(showroomButtons, "rim", "RODAS [W]", bx, bY1, 100f, bh); bx += 106f
        drawButton(showroomButtons, "spoiler", "ASA [S]", bx, bY1, 88f, bh); bx += 94f
        drawButton(showroomButtons, "skirt", "SAIA [K]", bx, bY1, 92f, bh); bx += 98f
        drawButton(showroomButtons, "decal", "FAIXA [D]", bx, bY1, 100f, bh); bx += 106f
        drawButton(showroomButtons, "light", "LUZ [L]", bx, bY1, 82f, bh); bx += 88f
        drawButton(showroomButtons, "cam", "CAM [C]", bx, bY1, 82f, bh)

        // Primary JOGAR / CORRER button on right
        val playW = 190f
        drawButton(showroomButtons, "start_race", "CORRER [ENTER]", w - playW - 30f, barY + 14f, playW, 56f, primary = true)

        // Row 2: track, mode, difficulty selectors
        val bY2 = barY + 52f
        bx = 28f
        drawButton(showroomButtons, "track", "PISTA: ${trackName.take(16).uppercase()} [T]", bx, bY2, 236f, bh, 0.22f, 0.78f, 0.96f); bx += 244f
        drawButton(showroomButtons, "mode", "MODO: ${raceMode.label} [M]", bx, bY2, 198f, bh, 1.0f, 0.56f, 0.14f); bx += 206f
        drawButton(showroomButtons, "diff", "IA: ${aiDifficulty.label} [I]", bx, bY2, 185f, bh, 0.92f, 0.74f, 0.18f); bx += 193f
        drawButton(showroomButtons, "rev", "ACELERAR [R]", bx, bY2, 128f, bh)

        val status = "CARRO: ${car.displayName}  |  COR: ${config.paint.label}  |  RODAS: ${config.rimStyle.label}  |  ASA: ${config.spoilerStyle.label}  |  SAIA: ${config.skirtStyle.label}  |  CAM: ${cameraPreset.label}${if (autoOrbit) " (ORBIT)" else ""}  |  [F11] TELA CHEIA"
        drawText(status, 28f, barY + 93f, 1.05f, 0.76f, 0.86f, 0.96f, 0.94f)

        end2D()
    }

    fun drawRaceHud(
        width: Int,
        height: Int,
        hud: RaceHudSnapshot,
        isPaused: Boolean,
        loadingProgress: Float,
        loadingText: String,
        isReady: Boolean
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        raceButtons.clear()
        begin2D(width, height)

        if (!isReady) {
            fillRect(0f, 0f, w, h, 0.04f, 0.06f, 0.10f, 0.96f)
            drawText("COMBAT ROAD 2 - SUPER", w * 0.5f - 210f, h * 0.40f, 2.5f, 1.0f, 1.0f, 1.0f, 1.0f)
            drawText(loadingText, w * 0.5f - 150f, h * 0.49f, 1.45f, 1.0f, 0.55f, 0.16f, 1.0f)
            val bw = 420f
            val bx = (w - bw) * 0.5f
            val by = h * 0.55f
            fillRect(bx, by, bw, 14f, 0.16f, 0.20f, 0.28f, 1.0f)
            fillRect(bx, by, bw * loadingProgress.coerceIn(0f, 1f), 14f, 1.0f, 0.42f, 0.10f, 1.0f)
            end2D()
            return
        }

        // Subtle rear-view mirror bezel synced with RaceRenderer constants
        if (!hud.isCrashing && !hud.isFinished) {
            val mx = w * 0.340f
            val my = h * 0.022f
            val mw = w * 0.320f
            val mh = h * 0.125f
            borderRect(mx, my, mw, mh, 2.0f, 0.85f, 0.92f, 1.0f, 0.55f)
        }

        // Top-left Position & Lap
        fillRect(20f, 18f, 220f, 82f, 0.05f, 0.07f, 0.11f, 0.78f)
        fillRect(20f, 18f, 4f, 82f, 1.0f, 0.42f, 0.10f, 1.0f)
        drawText("POS  ${hud.position}/${hud.totalRacers}", 36f, 28f, 2.2f, 1.0f, 1.0f, 1.0f, 1.0f)
        drawText("VOLTA ${hud.lap}/${hud.totalLaps}", 36f, 58f, 1.6f, 1.0f, 0.76f, 0.20f, 1.0f)
        drawText(formatTime(hud.currentLapTimeMs), 36f, 81f, 1.25f, 0.76f, 0.84f, 0.94f, 0.95f)

        // Clickable Pause button during race
        drawButton(raceButtons, "pause", "PAUSA [P]", 252f, 18f, 96f, 32f)
        drawButton(raceButtons, "cam", "CAM [C]", 252f, 56f, 96f, 32f)

        // Top-right Controls hint & mode
        fillRect(w - 290f, 18f, 270f, 82f, 0.05f, 0.07f, 0.11f, 0.76f)
        drawText(if (hud.isCombatMode) "COMBAT ROAD" else "CORRIDA", w - 274f, 28f, 1.45f, 0.22f, 0.85f, 1.0f, 1.0f)
        drawText("WASD/SETAS  SPACE:DRIFT  SHIFT:NITRO", w - 278f, 52f, 0.92f, 0.84f, 0.90f, 0.98f, 0.92f)
        if (hud.isCombatMode) {
            drawText("Q/E:ITEM  F:FRENTE  G:TRAS  U:MUSICA", w - 278f, 70f, 0.96f, 1.0f, 0.66f, 0.22f, 0.95f)
        } else {
            drawText("C:CAM  R:RESET  P:PAUSA  U:MUSICA", w - 278f, 70f, 0.96f, 0.74f, 0.82f, 0.92f, 0.92f)
        }

        // Countdown starting lights
        if (!hud.isRaceStarted && hud.countdownLights in 1..5) {
            val lw = 280f
            val lx = (w - lw) * 0.5f
            val ly = h * 0.24f
            fillRect(lx, ly, lw, 56f, 0.05f, 0.06f, 0.09f, 0.88f)
            borderRect(lx, ly, lw, 56f, 2f, 0.35f, 0.42f, 0.52f, 0.9f)
            val litCount = 5 - hud.countdownLights + 1
            for (i in 0 until 5) {
                val active = i < litCount
                val cx = lx + 26f + i * 52f
                fillRect(cx, ly + 14f, 28f, 28f, if (active) 1.0f else 0.20f, if (active) 0.16f else 0.07f, 0.07f, 1.0f)
            }
        }

        // Bottom-left Health (Combat Road) & Drift badge
        if (hud.isCombatMode) {
            val hpFrac = (hud.playerHealth / 100f).coerceIn(0f, 1f)
            fillRect(20f, h - 86f, 230f, 66f, 0.05f, 0.07f, 0.11f, 0.80f)
            drawText("INTEGRIDADE  ${hud.playerHealth.toInt()}%", 32f, h - 75f, 1.25f, 0.95f, 0.97f, 1.0f, 1.0f)
            fillRect(32f, h - 46f, 204f, 14f, 0.16f, 0.18f, 0.22f, 1.0f)
            val r = if (hpFrac > 0.5f) 0.22f else 1.0f
            val g = if (hpFrac > 0.35f) 0.86f else 0.24f
            fillRect(32f, h - 46f, 204f * hpFrac, 14f, r, g, 0.28f, 1.0f)
        }
        if (hud.isDrifting && hud.activeDriftPoints > 0) {
            drawText("DRIFT +${hud.activeDriftPoints}", 26f, h - 118f, 1.8f, 1.0f, 0.72f, 0.16f, 1.0f)
        }

        // Bottom-center Combat Road power-up bag
        if (hud.isCombatMode) {
            val slotW = 112f
            val gap = 10f
            val totalW = slotW * 3 + gap * 2
            val sx = (w - totalW) * 0.5f
            val sy = h - 74f
            for (i in 0 until 3) {
                val x = sx + i * (slotW + gap)
                val slot = hud.bagSlots.getOrNull(i)
                val selected = i == hud.selectedBagSlot
                fillRect(x, sy, slotW, 52f, 0.06f, 0.08f, 0.12f, 0.85f)
                if (selected) {
                    borderRect(x, sy, slotW, 52f, 2.5f, 1.0f, 0.82f, 0.20f, 1.0f)
                } else {
                    borderRect(x, sy, slotW, 52f, 1.2f, 0.30f, 0.38f, 0.50f, 0.75f)
                }
                if (slot != null) {
                    val col = slot.type.colorHex
                    val r = ((col shr 16) and 0xFF) / 255f
                    val g = ((col shr 8) and 0xFF) / 255f
                    val b = (col and 0xFF) / 255f
                    fillRect(x + 4f, sy + 4f, slotW - 8f, 6f, r, g, b, 1.0f)
                    drawText(slot.type.shortLabel, x + 8f, sy + 20f, 1.05f, 1.0f, 1.0f, 1.0f, 1.0f)
                    if (slot.charges > 1) {
                        drawText("x${slot.charges}", x + slotW - 28f, sy + 36f, 1.05f, 1.0f, 0.90f, 0.25f, 1.0f)
                    }
                } else {
                    drawText("VAZIO", x + 32f, sy + 22f, 1.05f, 0.45f, 0.52f, 0.62f, 0.7f)
                }
            }
        }

        // Bottom-right Speedometer, Gear, RPM & Nitro bar
        val spW = 240f
        val spX = w - spW - 20f
        val spY = h - 118f
        fillRect(spX, spY, spW, 98f, 0.05f, 0.07f, 0.11f, 0.82f)
        drawText("${hud.speedKmh}", spX + 18f, spY + 12f, 3.6f, 1.0f, 1.0f, 1.0f, 1.0f)
        drawText("KM/H", spX + 132f, spY + 34f, 1.25f, 0.68f, 0.76f, 0.88f, 0.95f)
        drawText("G${hud.gear}", spX + 188f, spY + 14f, 2.2f, 1.0f, 0.48f, 0.14f, 1.0f)

        fillRect(spX + 18f, spY + 58f, spW - 36f, 10f, 0.16f, 0.18f, 0.22f, 1.0f)
        val rpm = hud.rpmNormalized.coerceIn(0f, 1f)
        fillRect(spX + 18f, spY + 58f, (spW - 36f) * rpm, 10f, 1.0f, if (rpm > 0.85f) 0.22f else 0.55f, 0.12f, 1.0f)

        drawText("NITRO", spX + 18f, spY + 75f, 1.05f, 0.14f, 0.84f, 1.0f, 1.0f)
        fillRect(spX + 76f, spY + 75f, spW - 94f, 11f, 0.14f, 0.20f, 0.26f, 1.0f)
        val nit = hud.nitroNormalized.coerceIn(0f, 1f)
        fillRect(spX + 76f, spY + 75f, (spW - 94f) * nit, 11f, 0.14f, 0.85f, 1.0f, 1.0f)

        // Combat toast / warnings
        if (hud.isCrashing) {
            drawCenteredBanner(w, h * 0.22f, hud.crashReason.ifBlank { "IMPACTO CRITICO" }, 1.0f, 0.22f, 0.18f)
        } else if (hud.incomingBoltWarning) {
            drawCenteredBanner(w, h * 0.20f, "DESCARGA A CAMINHO!", 1.0f, 0.20f, 0.42f)
        } else if (hud.oilSlipActive) {
            drawCenteredBanner(w, h * 0.20f, "OLEO NA PISTA!", 0.82f, 0.90f, 0.22f)
        } else if (hud.combatToast.isNotBlank()) {
            drawCenteredBanner(w, h * 0.20f, hud.combatToast, 1.0f, 0.72f, 0.16f)
        }

        // Pause / Finish overlay with clickable buttons!
        if (isPaused || hud.isFinished) {
            fillRect(0f, 0f, w, h, 0.02f, 0.03f, 0.06f, 0.68f)
            val title = if (hud.isFinished) "CORRIDA FINALIZADA - P${hud.position}" else "PAUSADO"
            val bw = 460f
            val bh = 212f
            val bx = (w - bw) * 0.5f
            val by = (h - bh) * 0.5f
            fillRect(bx, by, bw, bh, 0.06f, 0.08f, 0.13f, 0.95f)
            borderRect(bx, by, bw, bh, 2f, 1.0f, 0.42f, 0.10f, 1.0f)
            drawText(title, bx + 32f, by + 26f, 2.0f, 1.0f, 1.0f, 1.0f, 1.0f)
            drawButton(raceButtons, "resume", if (hud.isFinished) "CORRER DE NOVO [ENTER]" else "CONTINUAR [ENTER]", bx + 32f, by + 68f, bw - 64f, 38f, primary = true)
            drawButton(raceButtons, "restart", "REINICIAR [R]", bx + 32f, by + 114f, bw - 64f, 36f, 1.0f, 0.72f, 0.22f)
            drawButton(raceButtons, "garage", "VOLTAR A GARAGEM [ESC]", bx + 32f, by + 158f, bw - 64f, 36f, 0.45f, 0.65f, 0.95f)
        }

        end2D()
    }

    private fun drawCenteredBanner(w: Float, y: Float, text: String, r: Float, g: Float, b: Float) {
        val clean = toAscii(text)
        val approxW = clean.length * 10.5f + 40f
        val x = (w - approxW) * 0.5f
        fillRect(x, y, approxW, 38f, 0.05f, 0.06f, 0.10f, 0.84f)
        borderRect(x, y, approxW, 38f, 2f, r, g, b, 1.0f)
        drawText(clean, x + 20f, y + 11f, 1.7f, r, g, b, 1.0f)
    }

    private fun drawStatBar(label: String, valueText: String, fraction: Float, x: Float, y: Float, w: Float, r: Float, g: Float, b: Float) {
        drawText(label, x, y, 1.15f, 0.78f, 0.84f, 0.92f, 1.0f)
        drawText(valueText, x + w - valueText.length * 7.2f, y, 1.15f, 1.0f, 1.0f, 1.0f, 1.0f)
        fillRect(x, y + 14f, w, 7f, 0.14f, 0.18f, 0.24f, 1.0f)
        fillRect(x, y + 14f, w * fraction.coerceIn(0f, 1f), 7f, r, g, b, 1.0f)
    }

    private fun fillRect(x: Float, y: Float, w: Float, h: Float, r: Float, g: Float, b: Float, a: Float) {
        GL11.glColor4f(r, g, b, a)
        GL11.glBegin(GL11.GL_QUADS)
        GL11.glVertex2f(x, y)
        GL11.glVertex2f(x + w, y)
        GL11.glVertex2f(x + w, y + h)
        GL11.glVertex2f(x, y + h)
        GL11.glEnd()
    }

    private fun borderRect(x: Float, y: Float, w: Float, h: Float, t: Float, r: Float, g: Float, b: Float, a: Float) {
        fillRect(x, y, w, t, r, g, b, a)
        fillRect(x, y + h - t, w, t, r, g, b, a)
        fillRect(x, y, t, h, r, g, b, a)
        fillRect(x + w - t, y, t, h, r, g, b, a)
    }

    private fun drawText(text: String, x: Float, y: Float, scale: Float, r: Float, g: Float, b: Float, a: Float) {
        val clean = toAscii(text)
        if (clean.isEmpty()) return
        textBuffer.clear()
        val numQuads = STBEasyFont.stb_easy_font_print(0f, 0f, clean, null, textBuffer)
        if (numQuads <= 0) return

        GL11.glPushMatrix()
        GL11.glTranslatef(x, y, 0f)
        GL11.glScalef(scale, scale, 1f)
        GL11.glColor4f(r, g, b, a)
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
        GL11.glVertexPointer(2, GL11.GL_FLOAT, 16, textBuffer)
        GL11.glDrawArrays(GL11.GL_QUADS, 0, numQuads * 4)
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY)
        GL11.glPopMatrix()
    }

    private fun formatTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        val tenths = (ms % 1000L) / 100L
        return "%d:%02d.%d".format(min, sec, tenths)
    }

    private fun toAscii(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("•", "|")
            .replace("–", "-")
            .replace("—", "-")
    }
}
