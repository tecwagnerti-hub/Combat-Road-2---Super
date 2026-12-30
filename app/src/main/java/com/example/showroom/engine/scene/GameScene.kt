package com.example.showroom.engine.scene

/**
 * Contract for completely isolated 3D game scenes (Showroom/Menu vs Race).
 * Guarantees deterministic memory lifecycle:
 *  - load(): builds heavy procedural geometry off the UI/GL thread, reporting 0f..1f progress.
 *  - update(dt): advances animations, input, physics, and camera state.
 *  - render(): issues OpenGL draw calls for the active frame.
 *  - dispose(): MUST run on the OpenGL thread to delete VBOs, VAOs, textures, shaders, and clear refs.
 */
interface GameScene {
    fun load(onProgress: (Float) -> Unit)
    fun update(dt: Float)
    fun render()
    fun dispose()
    fun onViewportChanged(width: Int, height: Int) {}
    fun onGlContextReset() {}
}
