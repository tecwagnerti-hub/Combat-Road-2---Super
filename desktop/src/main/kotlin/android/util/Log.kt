package android.util

object Log {
    @JvmStatic
    fun e(tag: String, msg: String): Int {
        System.err.println("[$tag] ERROR: $msg")
        return 0
    }

    @JvmStatic
    fun w(tag: String, msg: String): Int {
        System.err.println("[$tag] WARN: $msg")
        return 0
    }

    @JvmStatic
    fun i(tag: String, msg: String): Int {
        println("[$tag] $msg")
        return 0
    }
}
