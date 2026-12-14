package com.benchmon.productivity.gate

class BypassTapTracker(
    private val requiredTaps: Int = 5,
    private val windowMillis: Long = 2000L,
) {
    private val taps = ArrayDeque<Long>()

    fun tap(now: Long): Boolean {
        taps.addLast(now)
        while (taps.isNotEmpty() && now - taps.first() > windowMillis) {
            taps.removeFirst()
        }
        if (taps.size < requiredTaps) return false
        taps.clear()
        return true
    }

    fun reset() {
        taps.clear()
    }
}
