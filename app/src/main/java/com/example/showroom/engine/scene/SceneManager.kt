package com.example.showroom.engine.scene

import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Thread-safe manager enforcing strict scene isolation and zero overlapping heavy assets.
 *
 * Transition guarantee (Menu -> Race and Race -> Menu):
 *  1. Detach active scene immediately so render()/update() never touch it again.
 *  2. Execute previousScene.dispose() STRICTLY on the OpenGL thread (queueEvent) and wait
 *     until all glDeleteBuffers / glDeleteVertexArrays / glDeleteTextures / glDeleteProgram complete.
 *  3. Clear previousScene reference in memory.
 *  4. Only THEN allocate & call nextScene.load(onProgress) on a background worker thread.
 *  5. Bind nextScene onto the active GL thread so the first frame uploads & renders seamlessly.
 */
class SceneManager(
    private val runOnGlThread: (() -> Unit) -> Unit
) {
    @Volatile var activeScene: GameScene? = null
        private set

    @Volatile var isTransitioning: Boolean = false
        private set

    @Volatile private var viewportWidth: Int = 1
    @Volatile private var viewportHeight: Int = 1
    private val transitionSeq = AtomicInteger(0)

    fun onViewportChanged(width: Int, height: Int) {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        viewportWidth = safeW
        viewportHeight = safeH
        activeScene?.onViewportChanged(safeW, safeH)
    }

    fun onGlContextReset() {
        activeScene?.onGlContextReset()
    }

    fun updateAndRender(dt: Float) {
        if (isTransitioning) return
        val scene = activeScene ?: return
        scene.update(dt)
        scene.render()
    }

    /**
     * Synchronously switches scenes on a single-threaded host (e.g. desktop GLFW GL loop):
     * previousScene.dispose() runs FIRST on the calling GL thread before nextScene.load().
     */
    fun switchSceneSyncOnGlThread(
        nextFactory: () -> GameScene,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): GameScene {
        transitionSeq.incrementAndGet()
        isTransitioning = true
        val prev = activeScene
        activeScene = null

        if (prev != null) {
            onProgress(0.08f, "LIBERANDO MEMÓRIA DA CENA...")
            prev.dispose()
        }

        onProgress(0.18f, "CARREGANDO PRÓXIMA CENA...")
        val next = nextFactory()
        next.load { p ->
            val mapped = 0.20f + p.coerceIn(0f, 1f) * 0.78f
            onProgress(mapped, if (p >= 0.99f) "PRONTO!" else "GERANDO CENÁRIO 3D...")
        }
        next.onViewportChanged(viewportWidth, viewportHeight)
        activeScene = next
        isTransitioning = false
        onProgress(1.0f, "PRONTO!")
        return next
    }

    /**
     * Asynchronously switches scenes for Android GLSurfaceView:
     * guarantees previousScene.dispose() executes inside queueEvent (GL thread) and completes
     * BEFORE nextScene is even constructed or procedural data is generated.
     */
    fun transitionTo(
        disposeLabel: String = "LIBERANDO MEMÓRIA...",
        loadLabel: String = "CARREGANDO CENÁRIO 3D...",
        nextFactory: () -> GameScene,
        onProgress: (Float, String) -> Unit,
        onSceneReady: (GameScene) -> Unit
    ) {
        val mySeq = transitionSeq.incrementAndGet()
        isTransitioning = true
        val prev = activeScene
        activeScene = null
        onProgress(0.06f, disposeLabel)

        Thread({
            // Step 1: Mandatory GL-thread dispose of previous scene BEFORE creating next scene
            if (prev != null) {
                val disposedLatch = CountDownLatch(1)
                runOnGlThread {
                    try {
                        prev.dispose()
                    } finally {
                        disposedLatch.countDown()
                    }
                }
                disposedLatch.await()
            }

            if (transitionSeq.get() != mySeq) return@Thread
            onProgress(0.18f, loadLabel)

            // Step 2: Generate procedural data of the next scene completely off the UI/GL threads
            val next = nextFactory()
            next.load { rawProgress ->
                if (transitionSeq.get() != mySeq) return@load
                val scaled = 0.20f + rawProgress.coerceIn(0f, 1f) * 0.72f
                onProgress(scaled, loadLabel)
            }

            if (transitionSeq.get() != mySeq) {
                // Superseded by a newer transition: dispose cleanly on GL thread
                runOnGlThread { next.dispose() }
                return@Thread
            }

            // Step 3: Attach and upload first frame inside the GL thread
            onProgress(0.95f, "FINALIZANDO RECURSOS GPU...")
            runOnGlThread {
                if (transitionSeq.get() != mySeq) {
                    next.dispose()
                    return@runOnGlThread
                }
                next.onViewportChanged(viewportWidth, viewportHeight)
                // Prime shader + initial GPU upload cleanly before revealing scene
                next.render()
                activeScene = next
                isTransitioning = false
                onProgress(1.0f, "PRONTO!")
                onSceneReady(next)
            }
        }, "SceneTransitionWorker-$mySeq").apply {
            isDaemon = true
            start()
        }
    }

    /**
     * Releases the active scene immediately on the GL thread (e.g. Activity destroy).
     */
    fun disposeActiveOnGlThread() {
        transitionSeq.incrementAndGet()
        isTransitioning = true
        val prev = activeScene
        activeScene = null
        if (prev != null) {
            runOnGlThread { prev.dispose() }
        }
    }
}
