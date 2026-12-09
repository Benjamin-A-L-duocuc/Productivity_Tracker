package com.benchmon.productivity.gate

enum class OverlayKind {
    ACCESSIBILITY,
    SYSTEM_ALERT,
}

object OverlayStrategy {
    fun choose(primaryFailed: Boolean): OverlayKind =
        if (primaryFailed) OverlayKind.SYSTEM_ALERT else OverlayKind.ACCESSIBILITY
}
