package com.example.desktop

import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.race.RaceHudSnapshot
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL20
import java.awt.Font
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
 * Polished motorsport OpenGL 2.1 UI overlay renderer for Windows Desktop.
 * Uses anti-aliased TrueType font atlases (full Portuguese UTF-8 accents),
 * rounded glassmorphic panels, gradient accents, curved segmented RPM bar,
 * track minimap, live leaderboard, Options drawer, and rich post-race telemetry.
 */
class HudOverlayRenderer {
    private var uiFont: DesktopFontAtlas? = null
    private var monoFont: DesktopFontAtlas? = null
    val showroomButtons = ArrayList<HudButtonRect>()
    val raceButtons = ArrayList<HudButtonRect>()

    private fun ensureFonts() {
        if (uiFont == null) {
            uiFont = DesktopFontAtlas(Font.SANS_SERIF, Font.BOLD, 34f)
        }
        if (monoFont == null) {
            monoFont = DesktopFontAtlas(Font.MONOSPACED, Font.BOLD, 28f)
        }
    }

    fun dispose() {
        uiFont?.dispose()
        monoFont?.dispose()
        uiFont = null
        monoFont = null
    }

    private fun begin2D(width: Int, height: Int) {
        ensureFonts()
        GL20.glUseProgram(0)
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0)
        GL11.glDisable(GL11.GL_DEPTH_TEST)
        GL11.glDisable(GL11.GL_STENCIL_TEST)
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        GL11.glDisable(GL11.GL_CULL_FACE)
        GL11.glDisable(GL11.GL_TEXTURE_2D)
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
        accentR: Float = 0.28f,
        accentG: Float = 0.42f,
        accentB: Float = 0.60f,
        fillAlpha: Float = 0.84f,
        primary: Boolean = false,
        fontSize: Float = 12.5f
    ) {
        list.add(HudButtonRect(id, x, y, w, h))
        val radius = (h * 0.24f).coerceAtMost(10f)
        if (primary) {
            fillRoundedRectGradient(x, y, w, h, radius, 1.0f, 0.44f, 0.12f, 0.96f, 0.86f, 0.24f, 0.05f, 0.98f)
            strokeRoundedRect(x, y, w, h, radius, 1.8f, 1.0f, 0.84f, 0.36f, 0.95f)
            drawTextCentered(label, x + w * 0.5f, y + (h - fontSize * 1.15f) * 0.5f, fontSize, 1f, 1f, 1f, 1f, ui = true)
        } else {
            fillRoundedRectGradient(x, y, w, h, radius, 0.09f, 0.12f, 0.18f, fillAlpha, 0.05f, 0.07f, 0.12f, fillAlpha + 0.06f)
            strokeRoundedRect(x, y, w, h, radius, 1.25f, accentR, accentG, accentB, 0.82f)
            drawTextCentered(label, x + w * 0.5f, y + (h - fontSize * 1.15f) * 0.5f, fontSize, 0.94f, 0.97f, 1.0f, 1f, ui = true)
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
        musicEnabled: Boolean,
        graphicsSettings: GraphicsSettings,
        showOptions: Boolean
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        showroomButtons.clear()
        begin2D(width, height)

        // Top-left brand badge
        fillRoundedRectGradient(20f, 18f, 360f, 74f, 12f, 0.05f, 0.07f, 0.12f, 0.88f, 0.03f, 0.05f, 0.09f, 0.92f)
        strokeRoundedRect(20f, 18f, 360f, 74f, 12f, 1.3f, 1.0f, 0.45f, 0.12f, 0.55f)
        fillRoundedRect(20f, 18f, 6f, 74f, 3f, 1.0f, 0.42f, 0.10f, 1.0f)
        drawText("COMBAT ROAD 2", 38f, 27f, 26f, 0.97f, 0.98f, 1.0f, 1.0f, ui = true)
        drawText("SUPER 1.6.0  •  WINDOWS PC EDITION", 39f, 61f, 12f, 1.0f, 0.56f, 0.22f, 0.96f, mono = true)

        // Top-left utility chips: Música & Opções
        drawButton(
            showroomButtons, "music",
            if (musicEnabled) "MÚSICA: ON [U]" else "MÚSICA: OFF [U]",
            20f, 100f, 160f, 34f,
            accentR = if (musicEnabled) 0.16f else 0.72f,
            accentG = if (musicEnabled) 0.84f else 0.28f,
            accentB = if (musicEnabled) 0.96f else 0.28f,
            fontSize = 11.5f
        )
        drawButton(
            showroomButtons, "options",
            if (showOptions) "FECHAR OPÇÕES" else "OPÇÕES & GRÁFICOS",
            188f, 100f, 192f, 34f,
            accentR = if (showOptions) 1.0f else 0.34f,
            accentG = if (showOptions) 0.62f else 0.52f,
            accentB = if (showOptions) 0.14f else 0.76f,
            fontSize = 11.5f
        )

        // Optional PC Options & Graphics Panel
        if (showOptions) {
            val ox = 20f
            val oy = 144f
            val ow = 360f
            val oh = 248f
            fillRoundedRectGradient(ox, oy, ow, oh, 14f, 0.06f, 0.09f, 0.14f, 0.94f, 0.04f, 0.06f, 0.10f, 0.96f)
            strokeRoundedRect(ox, oy, ow, oh, 14f, 1.5f, 1.0f, 0.52f, 0.14f, 0.82f)
            drawText("OPÇÕES DO SISTEMA (PC)", ox + 18f, oy + 14f, 14f, 1.0f, 0.72f, 0.26f, 1.0f, ui = true)

            drawButton(showroomButtons, "opt_diff", "DIFICULDADE IA: ${aiDifficulty.label}", ox + 18f, oy + 44f, ow - 36f, 34f, 0.95f, 0.76f, 0.18f, fontSize = 12f)
            drawButton(showroomButtons, "opt_gfx", "GRÁFICOS: ${graphicsSettings.preset.label}", ox + 18f, oy + 86f, ow - 36f, 34f, 0.18f, 0.84f, 0.96f, fontSize = 12f)
            drawButton(
                showroomButtons, "opt_mirror",
                "RETROVISOR: ${if (graphicsSettings.rearViewMirrorEnabled) "LIGADO" else "DESLIGADO"}",
                ox + 18f, oy + 128f, ow - 36f, 32f,
                accentR = 0.34f, accentG = 0.65f, accentB = 0.96f, fontSize = 11.5f
            )
            drawButton(
                showroomButtons, "opt_blur",
                "MOTION BLUR: ${if (graphicsSettings.motionBlurEnabled) "LIGADO" else "DESLIGADO"}",
                ox + 18f, oy + 166f, ow - 36f, 32f,
                accentR = 0.34f, accentG = 0.65f, accentB = 0.96f, fontSize = 11.5f
            )
            drawButton(
                showroomButtons, "opt_fps",
                "MOSTRAR FPS: ${if (graphicsSettings.showFpsCounter) "SIM" else "NÃO"}",
                ox + 18f, oy + 204f, ow - 36f, 32f,
                accentR = 0.28f, accentG = 0.86f, accentB = 0.48f, fontSize = 11.5f
            )
        }

        // Top-right car specs card
        val cardW = 350f
        val cardX = w - cardW - 20f
        fillRoundedRectGradient(cardX, 18f, cardW, 212f, 14f, 0.05f, 0.07f, 0.12f, 0.88f, 0.03f, 0.05f, 0.09f, 0.92f)
        strokeRoundedRect(cardX, 18f, cardW, 212f, 14f, 1.3f, 0.32f, 0.44f, 0.62f, 0.65f)
        val car = config.carId
        drawText(car.displayName, cardX + 18f, 29f, 20f, 1.0f, 1.0f, 1.0f, 1.0f, ui = true)
        drawText("${car.manufacturer}  •  ${car.year}", cardX + 18f, 56f, 12f, 0.68f, 0.78f, 0.90f, 0.95f, mono = true)

        // Active paint swatch chip
        val pc = config.paintColor()
        fillCircle(cardX + cardW - 28f, 44f, 10f, pc.r, pc.g, pc.b, 1.0f)
        strokeCircle(cardX + cardW - 28f, 44f, 11f, 1.5f, 1f, 1f, 1f, 0.85f)

        drawStatBar("POTÊNCIA", "${car.horsepower} CV", car.powerScore, cardX + 18f, 84f, cardW - 36f, 1.0f, 0.45f, 0.12f)
        drawStatBar("VEL. MÁXIMA", "${car.topSpeedKmh} KM/H", car.speedScore, cardX + 18f, 116f, cardW - 36f, 0.14f, 0.84f, 0.96f)
        drawStatBar("0–100 KM/H", "${car.zeroToHundred} S", car.accelScore, cardX + 18f, 148f, cardW - 36f, 0.98f, 0.76f, 0.14f)
        drawStatBar("ADERÊNCIA", "${(car.gripScore * 100).toInt()}%", car.gripScore, cardX + 18f, 180f, cardW - 36f, 0.24f, 0.88f, 0.46f)

        // Bottom customization & race launch dock
        val barH = 124f
        val barY = h - barH - 16f
        fillRoundedRectGradient(18f, barY, w - 36f, barH, 16f, 0.06f, 0.08f, 0.13f, 0.92f, 0.03f, 0.05f, 0.09f, 0.95f)
        strokeRoundedRect(18f, barY, w - 36f, barH, 16f, 1.5f, 1.0f, 0.44f, 0.12f, 0.65f)

        // Row 1: car & customization buttons
        val bY1 = barY + 14f
        val bh = 36f
        var bx = 32f
        val gap = 7f
        val rowAvail = (w - 270f).coerceAtLeast(700f)
        val scale = (rowAvail / 920f).coerceIn(0.85f, 1.15f)
        drawButton(showroomButtons, "car_prev", "‹ CARRO", bx, bY1, 92f * scale, bh, fontSize = 11.5f); bx += 92f * scale + gap
        drawButton(showroomButtons, "car_next", "CARRO ›", bx, bY1, 92f * scale, bh, fontSize = 11.5f); bx += 92f * scale + gap
        drawButton(showroomButtons, "paint", "COR [P]", bx, bY1, 86f * scale, bh, fontSize = 11.5f); bx += 86f * scale + gap
        drawButton(showroomButtons, "rim", "RODAS [W]", bx, bY1, 102f * scale, bh, fontSize = 11.5f); bx += 102f * scale + gap
        drawButton(showroomButtons, "spoiler", "ASA [S]", bx, bY1, 84f * scale, bh, fontSize = 11.5f); bx += 84f * scale + gap
        drawButton(showroomButtons, "skirt", "SAIA [K]", bx, bY1, 88f * scale, bh, fontSize = 11.5f); bx += 88f * scale + gap
        drawButton(showroomButtons, "decal", "FAIXA [D]", bx, bY1, 98f * scale, bh, fontSize = 11.5f); bx += 98f * scale + gap
        drawButton(showroomButtons, "light", "LUZ [L]", bx, bY1, 82f * scale, bh, fontSize = 11.5f); bx += 82f * scale + gap
        drawButton(showroomButtons, "cam", "CAM [C]", bx, bY1, 82f * scale, bh, fontSize = 11.5f)

        // Row 2: Track, Mode, Rev
        val bY2 = barY + 58f
        bx = 32f
        drawButton(showroomButtons, "track", "PISTA: ${trackName.take(18).uppercase()} [T]", bx, bY2, 260f, 34f, 0.16f, 0.82f, 0.96f, fontSize = 11.5f); bx += 268f
        drawButton(showroomButtons, "mode", "MODO: ${raceMode.label} [M]", bx, bY2, 210f, 34f, 1.0f, 0.56f, 0.14f, fontSize = 11.5f); bx += 218f
        drawButton(showroomButtons, "diff", "IA: ${aiDifficulty.label} [I]", bx, bY2, 185f, 34f, 0.96f, 0.76f, 0.18f, fontSize = 11.5f); bx += 193f
        drawButton(showroomButtons, "rev", "RONCO [R]", bx, bY2, 122f, 34f, fontSize = 11.5f)

        // Primary CORRER button
        val playW = 200f
        drawButton(showroomButtons, "start_race", "CORRER [ENTER]", w - playW - 34f, barY + 18f, playW, 70f, primary = true, fontSize = 16.5f)

        val status = "${car.displayName}  •  Cor: ${config.paint.label}  •  Rodas: ${config.rimStyle.label}  •  Asa: ${config.spoilerStyle.label}  •  Câmera: ${cameraPreset.label}${if (autoOrbit) " (Auto-Órbita)" else ""}  •  [F11] Tela Cheia"
        drawText(status, 32f, barY + 99f, 11.5f, 0.72f, 0.82f, 0.94f, 0.92f, mono = true)

        end2D()
    }

    fun drawRaceHud(
        width: Int,
        height: Int,
        hud: RaceHudSnapshot,
        isPaused: Boolean,
        loadingProgress: Float,
        loadingText: String,
        isReady: Boolean,
        showFps: Boolean = false,
        fps: Int = 60
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        raceButtons.clear()
        begin2D(width, height)

        if (!isReady) {
            fillRect(0f, 0f, w, h, 0.03f, 0.05f, 0.09f, 0.98f)
            drawTextCentered("COMBAT ROAD 2 — SUPER", w * 0.5f, h * 0.37f, 34f, 1.0f, 1.0f, 1.0f, 1.0f, ui = true)
            drawTextCentered(loadingText, w * 0.5f, h * 0.47f, 16f, 1.0f, 0.58f, 0.18f, 1.0f, mono = true)
            val bw = 460f
            val bx = (w - bw) * 0.5f
            val by = h * 0.54f
            fillRoundedRect(bx, by, bw, 14f, 7f, 0.14f, 0.18f, 0.26f, 1.0f)
            fillRoundedRectGradient(bx, by, bw * loadingProgress.coerceIn(0.02f, 1f), 14f, 7f, 1.0f, 0.44f, 0.12f, 1f, 1.0f, 0.76f, 0.20f, 1f)
            end2D()
            return
        }

        // Rear-view mirror bezel
        if (!hud.isCrashing && !hud.isFinished) {
            val mx = w * 0.340f
            val my = h * 0.022f
            val mw = w * 0.320f
            val mh = h * 0.125f
            strokeRoundedRect(mx, my, mw, mh, 8f, 2.0f, 0.85f, 0.92f, 1.0f, 0.58f)
        }

        // Top-left Position, Lap & Time
        fillRoundedRectGradient(20f, 18f, 232f, 92f, 12f, 0.05f, 0.07f, 0.12f, 0.82f, 0.03f, 0.05f, 0.09f, 0.88f)
        fillRoundedRect(20f, 18f, 5f, 92f, 2.5f, 1.0f, 0.42f, 0.10f, 1.0f)
        drawText("${hud.position}º", 36f, 24f, 34f, 1.0f, 1.0f, 1.0f, 1.0f, ui = true)
        drawText("/ ${hud.totalRacers}", 88f, 40f, 16f, 0.72f, 0.80f, 0.90f, 0.9f, mono = true)
        drawText("VOLTA ${hud.lap}/${hud.totalLaps}", 36f, 65f, 14f, 1.0f, 0.76f, 0.22f, 1.0f, ui = true)
        drawText("${formatTime(hud.currentLapTimeMs)}  •  ${hud.raceCompletionPct}%", 36f, 86f, 12f, 0.76f, 0.84f, 0.94f, 0.94f, mono = true)

        // Quick Race buttons
        drawButton(raceButtons, "pause", "PAUSA [P]", 262f, 18f, 102f, 36f, fontSize = 11.5f)
        drawButton(raceButtons, "cam", "CÂMERA [C]", 262f, 60f, 102f, 36f, fontSize = 11.5f)
        if (showFps) {
            drawText("$fps FPS", 268f, 102f, 11.5f, 0.26f, 0.92f, 0.52f, 0.95f, mono = true)
        }

        // Top-right Leaderboard & Controls hint
        val lbX = w - 270f
        fillRoundedRectGradient(lbX, 18f, 250f, 168f, 12f, 0.05f, 0.07f, 0.12f, 0.80f, 0.03f, 0.05f, 0.09f, 0.86f)
        strokeRoundedRect(lbX, 18f, 250f, 168f, 12f, 1.2f, 0.30f, 0.42f, 0.58f, 0.52f)
        drawText(if (hud.isCombatMode) "COMBAT ROAD • TOP 6" else "CORRIDA • TOP 6", lbX + 14f, 26f, 11.5f, 0.18f, 0.86f, 1.0f, 1.0f, ui = true)
        val topRows = hud.leaderboard.take(6)
        topRows.forEachIndexed { idx, entry ->
            val ry = 46f + idx * 21f
            if (entry.isPlayer) {
                fillRoundedRect(lbX + 8f, ry - 2f, 234f, 19f, 4f, 1.0f, 0.42f, 0.10f, 0.32f)
            }
            val hex = entry.accentHex
            fillRect(lbX + 12f, ry + 1f, 4f, 13f, ((hex shr 16) and 0xFF) / 255f, ((hex shr 8) and 0xFF) / 255f, (hex and 0xFF) / 255f, 1f)
            drawText("${entry.rank}", lbX + 22f, ry + 1f, 11.5f, 0.95f, 0.97f, 1.0f, 1f, mono = true)
            drawText(
                if (entry.isPlayer) "VOCÊ" else entry.name.take(16),
                lbX + 42f, ry + 1f, 11.5f,
                if (entry.isPlayer) 1.0f else 0.86f,
                if (entry.isPlayer) 0.84f else 0.90f,
                if (entry.isPlayer) 0.28f else 0.96f,
                1f, mono = true
            )
        }

        // Track minimap under leaderboard
        if (hud.minimapOutline.size >= 4 && !hud.isFinished) {
            val mapSize = 112f
            val mapX = w - mapSize - 24f
            val mapY = 198f
            fillRoundedRect(mapX - 8f, mapY - 8f, mapSize + 16f, mapSize + 16f, 12f, 0.04f, 0.06f, 0.10f, 0.72f)
            strokeRoundedRect(mapX - 8f, mapY - 8f, mapSize + 16f, mapSize + 16f, 12f, 1.1f, 0.35f, 0.48f, 0.65f, 0.48f)
            GL11.glLineWidth(2.5f)
            GL11.glColor4f(0.90f, 0.94f, 1.0f, 0.78f)
            GL11.glBegin(GL11.GL_LINE_LOOP)
            for ((nx, ny) in hud.minimapOutline) {
                GL11.glVertex2f(mapX + nx * mapSize, mapY + ny * mapSize)
            }
            GL11.glEnd()
            for (dot in hud.minimapCars) {
                if (dot.isPlayer) {
                    fillCircle(mapX + dot.x * mapSize, mapY + dot.y * mapSize, 4.8f, 1.0f, 0.34f, 0.12f, 1f)
                    strokeCircle(mapX + dot.x * mapSize, mapY + dot.y * mapSize, 5.2f, 1.4f, 1f, 1f, 1f, 1f)
                } else {
                    fillCircle(mapX + dot.x * mapSize, mapY + dot.y * mapSize, 3.0f, 0.18f, 0.84f, 1.0f, 0.95f)
                }
            }
        }

        // Countdown F1 starting lights
        if (!hud.isRaceStarted && hud.countdownLights in 1..5) {
            val lw = 310f
            val lx = (w - lw) * 0.5f
            val ly = h * 0.24f
            fillRoundedRect(lx, ly, lw, 66f, 16f, 0.05f, 0.06f, 0.10f, 0.92f)
            strokeRoundedRect(lx, ly, lw, 66f, 16f, 2f, 0.35f, 0.42f, 0.54f, 0.9f)
            val litCount = 5 - hud.countdownLights + 1
            for (i in 0 until 5) {
                val active = i < litCount
                val cx = lx + 42f + i * 56f
                fillCircle(cx, ly + 33f, 17f, if (active) 1.0f else 0.18f, if (active) 0.16f else 0.06f, 0.06f, 1.0f)
                strokeCircle(cx, ly + 33f, 18f, 1.5f, 0.35f, 0.40f, 0.48f, 0.7f)
            }
        }

        // Bottom-left Health (Combat Road) & Drift badge
        if (hud.isCombatMode && !hud.isFinished) {
            val hpFrac = (hud.playerHealth / 100f).coerceIn(0f, 1f)
            fillRoundedRectGradient(20f, h - 88f, 240f, 68f, 12f, 0.05f, 0.07f, 0.12f, 0.84f, 0.03f, 0.05f, 0.09f, 0.90f)
            strokeRoundedRect(20f, h - 88f, 240f, 68f, 12f, 1.2f, 0.32f, 0.45f, 0.62f, 0.6f)
            drawText("INTEGRIDADE", 34f, h - 77f, 11.5f, 0.78f, 0.86f, 0.94f, 0.95f, ui = true)
            drawTextRight("${hud.playerHealth.toInt()}%", 246f, h - 78f, 13f, 1.0f, 1.0f, 1.0f, 1.0f, mono = true)
            fillRoundedRect(34f, h - 48f, 212f, 14f, 7f, 0.14f, 0.17f, 0.22f, 1.0f)
            val r = if (hpFrac > 0.5f) 0.20f else 1.0f
            val g = if (hpFrac > 0.35f) 0.88f else 0.22f
            fillRoundedRect(34f, h - 48f, 212f * hpFrac, 14f, 7f, r, g, 0.26f, 1.0f)
        }
        if (hud.isDrifting && hud.activeDriftPoints > 0 && !hud.isFinished) {
            drawText("DRIFT +${hud.activeDriftPoints}", 26f, h - 124f, 22f, 1.0f, 0.74f, 0.16f, 1.0f, ui = true)
        }

        // Bottom-center Combat Road power-up bag
        if (hud.isCombatMode && !hud.isFinished) {
            val slotW = 122f
            val gap = 10f
            val totalW = slotW * 3 + gap * 2
            val sx = (w - totalW) * 0.5f
            val sy = h - 78f
            for (i in 0 until 3) {
                val x = sx + i * (slotW + gap)
                val slot = hud.bagSlots.getOrNull(i)
                val selected = i == hud.selectedBagSlot
                fillRoundedRect(x, sy, slotW, 56f, 10f, 0.06f, 0.08f, 0.13f, 0.88f)
                if (selected) {
                    strokeRoundedRect(x, sy, slotW, 56f, 10f, 2.4f, 1.0f, 0.80f, 0.18f, 1.0f)
                } else {
                    strokeRoundedRect(x, sy, slotW, 56f, 10f, 1.2f, 0.30f, 0.40f, 0.54f, 0.72f)
                }
                if (slot != null) {
                    val col = slot.type.colorHex
                    fillRoundedRect(x + 8f, sy + 6f, slotW - 16f, 5f, 2.5f, ((col shr 16) and 0xFF) / 255f, ((col shr 8) and 0xFF) / 255f, (col and 0xFF) / 255f, 1.0f)
                    drawTextCentered(slot.type.shortLabel, x + slotW * 0.5f, sy + 20f, 11.5f, 1.0f, 1.0f, 1.0f, 1.0f, ui = true)
                    if (slot.charges > 1) {
                        drawTextRight("x${slot.charges}", x + slotW - 10f, sy + 37f, 11f, 1.0f, 0.88f, 0.24f, 1.0f, mono = true)
                    }
                } else {
                    drawTextCentered("VAZIO [${i + 1}]", x + slotW * 0.5f, sy + 22f, 11f, 0.50f, 0.58f, 0.70f, 0.75f, mono = true)
                }
            }
        }

        // Bottom-right Speedometer, Curved Segmented RPM Bar, Gear & Nitro
        if (!hud.isFinished) {
            val spW = 286f
            val spX = w - spW - 22f
            val spY = h - 134f
            fillRoundedRectGradient(spX, spY, spW, 114f, 14f, 0.05f, 0.07f, 0.12f, 0.86f, 0.03f, 0.05f, 0.09f, 0.92f)
            strokeRoundedRect(spX, spY, spW, 114f, 14f, 1.3f, 0.30f, 0.42f, 0.58f, 0.65f)

            drawTextRight("${hud.speedKmh}", spX + 162f, spY + 8f, 44f, 1.0f, 1.0f, 1.0f, 1.0f, ui = true)
            drawText("KM/H", spX + 170f, spY + 34f, 12.5f, 0.70f, 0.80f, 0.92f, 0.95f, mono = true)

            // Gear pill badge
            fillRoundedRect(spX + spW - 58f, spY + 14f, 42f, 42f, 9f, 0.10f, 0.13f, 0.19f, 0.95f)
            strokeRoundedRect(spX + spW - 58f, spY + 14f, 42f, 42f, 9f, 1.8f, 1.0f, 0.48f, 0.14f, 0.95f)
            drawTextCentered(hud.gear, spX + spW - 37f, spY + 21f, 24f, 1.0f, 0.68f, 0.22f, 1.0f, ui = true)

            // 10-segment slanted RPM bar (green -> amber -> red/cyan)
            val segments = 10
            val litCount = (hud.rpmNormalized.coerceIn(0f, 1f) * segments).roundToInt().coerceIn(0, segments)
            val segStartX = spX + 18f
            val segTotalW = spW - 36f
            val segSpan = segTotalW / segments
            val segGap = 4f
            for (i in 0 until segments) {
                val x0 = segStartX + i * segSpan
                val x1 = x0 + segSpan - segGap
                val yTop = spY + 62f - i * 0.6f
                val yBot = spY + 78f - i * 0.4f
                val isLit = i < litCount
                when {
                    !isLit -> GL11.glColor4f(0.20f, 0.24f, 0.30f, 0.55f)
                    hud.nitroActive -> GL11.glColor4f(0.08f, 0.86f, 1.0f, 1.0f)
                    i >= 8 -> GL11.glColor4f(1.0f, 0.22f, 0.18f, 1.0f)
                    i >= 6 -> GL11.glColor4f(0.98f, 0.80f, 0.08f, 1.0f)
                    else -> GL11.glColor4f(0.14f, 0.82f, 0.38f, 1.0f)
                }
                GL11.glBegin(GL11.GL_QUADS)
                GL11.glVertex2f(x0, yBot)
                GL11.glVertex2f(x0 + 5f, yTop)
                GL11.glVertex2f(x1 + 5f, yTop)
                GL11.glVertex2f(x1, yBot)
                GL11.glEnd()
            }

            // Nitro bar
            drawText("NITRO", spX + 18f, spY + 89f, 11f, 0.14f, 0.86f, 1.0f, 1.0f, mono = true)
            fillRoundedRect(spX + 74f, spY + 90f, spW - 92f, 11f, 5.5f, 0.12f, 0.18f, 0.24f, 1.0f)
            val nit = hud.nitroNormalized.coerceIn(0f, 1f)
            if (nit > 0.01f) {
                fillRoundedRectGradient(
                    spX + 74f, spY + 90f, (spW - 92f) * nit, 11f, 5.5f,
                    0.06f, 0.72f, 1.0f, 1.0f, 0.30f, 0.94f, 1.0f, 1.0f
                )
            }
        }

        // Combat toast / warnings
        if (hud.isCrashing) {
            drawCenteredBanner(w, h * 0.20f, hud.crashReason.ifBlank { "IMPACTO CRÍTICO" }, 1.0f, 0.22f, 0.18f)
        } else if (hud.incomingBoltWarning) {
            drawCenteredBanner(w, h * 0.20f, "DESCARGA A CAMINHO!", 1.0f, 0.22f, 0.44f)
        } else if (hud.oilSlipActive) {
            drawCenteredBanner(w, h * 0.20f, "ÓLEO NA PISTA!", 0.86f, 0.92f, 0.20f)
        } else if (hud.combatToast.isNotBlank() && !hud.isFinished) {
            drawCenteredBanner(w, h * 0.20f, hud.combatToast, 1.0f, 0.74f, 0.16f)
        }

        // Rich Post-Race Technical Telemetry Overlay
        if (hud.isFinished) {
            fillRect(0f, 0f, w, h, 0.02f, 0.03f, 0.06f, 0.62f)
            val bw = 500f
            val bh = if (hud.isCombatMode) 414f else 356f
            val bx = (w - bw) * 0.5f
            val by = (h - bh) * 0.5f
            fillRoundedRectGradient(bx, by, bw, bh, 18f, 0.05f, 0.08f, 0.13f, 0.94f, 0.03f, 0.05f, 0.09f, 0.96f)
            strokeRoundedRect(bx, by, bw, bh, 18f, 2.2f, 0.14f, 0.86f, 0.46f, 0.95f)

            drawTextCentered("CORRIDA FINALIZADA", bx + bw * 0.5f, by + 22f, 15f, 0.18f, 0.90f, 0.50f, 1.0f, ui = true)
            drawTextCentered("${hud.position}º / ${hud.totalRacers}", bx + bw * 0.5f, by + 48f, 44f, 1.0f, 1.0f, 1.0f, 1.0f, ui = true)

            val totalHits = hud.carCollisionsCount + hud.wallHitsCount
            val statX = bx + 28f
            val statW = bw - 56f
            val boxH = if (hud.isCombatMode) 196f else 138f
            fillRoundedRect(statX, by + 114f, statW, boxH, 12f, 0.03f, 0.05f, 0.09f, 0.78f)
            strokeRoundedRect(statX, by + 114f, statW, boxH, 12f, 1.0f, 0.32f, 0.44f, 0.60f, 0.5f)

            var ry = by + 129f
            drawTelemetryRow("TEMPO TOTAL", if (hud.totalRaceTimeMs > 0L) formatTime(hud.totalRaceTimeMs) else "--:--", statX + 18f, ry, statW - 36f, 1f, 1f, 1f); ry += 28f
            drawTelemetryRow("MELHOR VOLTA", hud.bestLapTimeMs?.let(::formatTime) ?: "--:--", statX + 18f, ry, statW - 36f, 1.0f, 0.76f, 0.22f); ry += 28f
            drawTelemetryRow("DRIFT SCORE", "${hud.totalDriftScore} PTS", statX + 18f, ry, statW - 36f, 0.16f, 0.86f, 1.0f); ry += 28f
            drawTelemetryRow(
                "BATIDAS SOFRIDAS",
                "$totalHits (${hud.carCollisionsCount} CARRO / ${hud.wallHitsCount} MURO)",
                statX + 18f, ry, statW - 36f,
                if (totalHits == 0) 0.20f else 1.0f,
                if (totalHits == 0) 0.90f else 0.52f,
                if (totalHits == 0) 0.48f else 0.16f
            ); ry += 28f
            if (hud.isCombatMode) {
                drawTelemetryRow("POWER-UPS COLETADOS", "${hud.powerUpsCollectedCount}", statX + 18f, ry, statW - 36f, 0.24f, 0.80f, 1.0f); ry += 28f
                drawTelemetryRow("ACERTOS POWER-UP", "${hud.powerUpHitsDealtCount} FEITOS / ${hud.powerUpHitsTakenCount} RECEB.", statX + 18f, ry, statW - 36f, 1.0f, 0.74f, 0.20f)
            }

            val btnY = by + bh - 76f
            drawButton(raceButtons, "resume", "CORRER DE NOVO [ENTER]", bx + 28f, btnY, (bw - 68f) * 0.55f, 48f, primary = true, fontSize = 13.5f)
            drawButton(raceButtons, "garage", "GARAGEM [ESC]", bx + 40f + (bw - 68f) * 0.55f, btnY, (bw - 68f) * 0.45f, 48f, 0.36f, 0.62f, 0.96f, fontSize = 13.5f)
        } else if (isPaused) {
            fillRect(0f, 0f, w, h, 0.02f, 0.03f, 0.06f, 0.68f)
            val bw = 420f
            val bh = 236f
            val bx = (w - bw) * 0.5f
            val by = (h - bh) * 0.5f
            fillRoundedRectGradient(bx, by, bw, bh, 16f, 0.06f, 0.08f, 0.13f, 0.95f, 0.03f, 0.05f, 0.09f, 0.97f)
            strokeRoundedRect(bx, by, bw, bh, 16f, 2f, 1.0f, 0.44f, 0.12f, 0.95f)
            drawTextCentered("JOGO PAUSADO", bx + bw * 0.5f, by + 24f, 22f, 1.0f, 1.0f, 1.0f, 1.0f, ui = true)
            drawButton(raceButtons, "resume", "CONTINUAR [ENTER]", bx + 32f, by + 72f, bw - 64f, 40f, primary = true, fontSize = 13.5f)
            drawButton(raceButtons, "restart", "REINICIAR [R]", bx + 32f, by + 122f, bw - 64f, 38f, 1.0f, 0.72f, 0.22f, fontSize = 13f)
            drawButton(raceButtons, "garage", "VOLTAR À GARAGEM [ESC]", bx + 32f, by + 170f, bw - 64f, 38f, 0.40f, 0.65f, 0.96f, fontSize = 13f)
        }

        end2D()
    }

    private fun drawTelemetryRow(label: String, value: String, x: Float, y: Float, w: Float, vr: Float, vg: Float, vb: Float) {
        drawText(label, x, y, 12f, 0.66f, 0.76f, 0.88f, 1.0f, mono = true)
        drawTextRight(value, x + w, y, 12.5f, vr, vg, vb, 1.0f, mono = true)
    }

    private fun drawCenteredBanner(w: Float, y: Float, text: String, r: Float, g: Float, b: Float) {
        val font = uiFont ?: return
        val bw = font.measureWidth(text, 17f) + 48f
        val x = (w - bw) * 0.5f
        fillRoundedRect(x, y, bw, 40f, 10f, 0.05f, 0.06f, 0.10f, 0.88f)
        strokeRoundedRect(x, y, bw, 40f, 10f, 1.8f, r, g, b, 1.0f)
        drawTextCentered(text, w * 0.5f, y + 10f, 17f, r, g, b, 1.0f, ui = true)
    }

    private fun drawStatBar(label: String, valueText: String, fraction: Float, x: Float, y: Float, w: Float, r: Float, g: Float, b: Float) {
        drawText(label, x, y, 11.5f, 0.74f, 0.84f, 0.94f, 1.0f, mono = true)
        drawTextRight(valueText, x + w, y, 11.5f, 1.0f, 1.0f, 1.0f, 1.0f, mono = true)
        fillRoundedRect(x, y + 17f, w, 7f, 3.5f, 0.14f, 0.18f, 0.25f, 1.0f)
        fillRoundedRect(x, y + 17f, w * fraction.coerceIn(0f, 1f), 7f, 3.5f, r, g, b, 1.0f)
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

    private fun fillRoundedRect(x: Float, y: Float, w: Float, h: Float, radius: Float, r: Float, g: Float, b: Float, a: Float) {
        val rad = radius.coerceAtMost(minOf(w, h) * 0.5f)
        GL11.glColor4f(r, g, b, a)
        emitRoundedPoly(x, y, w, h, rad, GL11.GL_TRIANGLE_FAN)
    }

    private fun fillRoundedRectGradient(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        r0: Float, g0: Float, b0: Float, a0: Float,
        r1: Float, g1: Float, b1: Float, a1: Float
    ) {
        val rad = radius.coerceAtMost(minOf(w, h) * 0.5f)
        val segs = 6
        GL11.glBegin(GL11.GL_TRIANGLE_FAN)
        GL11.glColor4f((r0 + r1) * 0.5f, (g0 + g1) * 0.5f, (b0 + b1) * 0.5f, (a0 + a1) * 0.5f)
        GL11.glVertex2f(x + w * 0.5f, y + h * 0.5f)
        fun emitV(px: Float, py: Float) {
            val t = ((py - y) / h.coerceAtLeast(1f)).coerceIn(0f, 1f)
            GL11.glColor4f(r0 + (r1 - r0) * t, g0 + (g1 - g0) * t, b0 + (b1 - b0) * t, a0 + (a1 - a0) * t)
            GL11.glVertex2f(px, py)
        }
        val corners = listOf(
            Triple(x + w - rad, y + rad, -PI.toFloat() * 0.5f),
            Triple(x + w - rad, y + h - rad, 0f),
            Triple(x + rad, y + h - rad, PI.toFloat() * 0.5f),
            Triple(x + rad, y + rad, PI.toFloat())
        )
        for ((cx, cy, startA) in corners) {
            for (i in 0..segs) {
                val ang = startA + (i.toFloat() / segs) * (PI.toFloat() * 0.5f)
                emitV(cx + cos(ang) * rad, cy + sin(ang) * rad)
            }
        }
        emitV(x + w - rad, y)
        GL11.glEnd()
    }

    private fun strokeRoundedRect(x: Float, y: Float, w: Float, h: Float, radius: Float, lineW: Float, r: Float, g: Float, b: Float, a: Float) {
        val rad = radius.coerceAtMost(minOf(w, h) * 0.5f)
        GL11.glLineWidth(lineW)
        GL11.glColor4f(r, g, b, a)
        emitRoundedPoly(x, y, w, h, rad, GL11.GL_LINE_LOOP)
    }

    private fun emitRoundedPoly(x: Float, y: Float, w: Float, h: Float, rad: Float, mode: Int) {
        val segs = 6
        GL11.glBegin(mode)
        if (mode == GL11.GL_TRIANGLE_FAN) {
            GL11.glVertex2f(x + w * 0.5f, y + h * 0.5f)
        }
        val corners = listOf(
            Triple(x + w - rad, y + rad, -PI.toFloat() * 0.5f),
            Triple(x + w - rad, y + h - rad, 0f),
            Triple(x + rad, y + h - rad, PI.toFloat() * 0.5f),
            Triple(x + rad, y + rad, PI.toFloat())
        )
        for ((cx, cy, startA) in corners) {
            for (i in 0..segs) {
                val ang = startA + (i.toFloat() / segs) * (PI.toFloat() * 0.5f)
                GL11.glVertex2f(cx + cos(ang) * rad, cy + sin(ang) * rad)
            }
        }
        if (mode == GL11.GL_TRIANGLE_FAN) {
            GL11.glVertex2f(x + w - rad, y)
        }
        GL11.glEnd()
    }

    private fun fillCircle(cx: Float, cy: Float, rad: Float, r: Float, g: Float, b: Float, a: Float) {
        val segs = 20
        GL11.glColor4f(r, g, b, a)
        GL11.glBegin(GL11.GL_TRIANGLE_FAN)
        GL11.glVertex2f(cx, cy)
        for (i in 0..segs) {
            val ang = (i.toFloat() / segs) * (PI.toFloat() * 2f)
            GL11.glVertex2f(cx + cos(ang) * rad, cy + sin(ang) * rad)
        }
        GL11.glEnd()
    }

    private fun strokeCircle(cx: Float, cy: Float, rad: Float, lineW: Float, r: Float, g: Float, b: Float, a: Float) {
        val segs = 20
        GL11.glLineWidth(lineW)
        GL11.glColor4f(r, g, b, a)
        GL11.glBegin(GL11.GL_LINE_LOOP)
        for (i in 0 until segs) {
            val ang = (i.toFloat() / segs) * (PI.toFloat() * 2f)
            GL11.glVertex2f(cx + cos(ang) * rad, cy + sin(ang) * rad)
        }
        GL11.glEnd()
    }

    private fun drawText(text: String, x: Float, y: Float, size: Float, r: Float, g: Float, b: Float, a: Float, ui: Boolean = false, mono: Boolean = false) {
        val f = if (mono && !ui) monoFont else uiFont
        f?.draw(text, x, y, size, r, g, b, a)
    }

    private fun drawTextCentered(text: String, centerX: Float, y: Float, size: Float, r: Float, g: Float, b: Float, a: Float, ui: Boolean = false, mono: Boolean = false) {
        val f = (if (mono && !ui) monoFont else uiFont) ?: return
        val w = f.measureWidth(text, size)
        f.draw(text, centerX - w * 0.5f, y, size, r, g, b, a)
    }

    private fun drawTextRight(text: String, rightX: Float, y: Float, size: Float, r: Float, g: Float, b: Float, a: Float, ui: Boolean = false, mono: Boolean = false) {
        val f = (if (mono && !ui) monoFont else uiFont) ?: return
        val w = f.measureWidth(text, size)
        f.draw(text, rightX - w, y, size, r, g, b, a)
    }

    private fun formatTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        val tenths = (ms % 1000L) / 100L
        return "%d:%02d.%d".format(min, sec, tenths)
    }
}
