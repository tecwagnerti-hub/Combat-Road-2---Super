package android.os

object Process {
    const val THREAD_PRIORITY_BACKGROUND: Int = 10

    @JvmStatic
    fun setThreadPriority(priority: Int) {
        // No-op on desktop JVM
    }
}
