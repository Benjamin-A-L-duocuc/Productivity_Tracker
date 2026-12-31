package com.benchmon.productivity.gate

class BypassSession {
    private var packageName: String? = null
    private var expiresAt: Long = 0L

    fun mark(pkg: String, expiresAt: Long) {
        packageName = pkg
        this.expiresAt = expiresAt
    }

    fun isBypassed(pkg: String, now: Long): Boolean =
        packageName == pkg && now < expiresAt

    fun expiryAt(pkg: String, now: Long): Long? =
        if (packageName == pkg && now < expiresAt) expiresAt else null

    fun clear() {
        packageName = null
        expiresAt = 0L
    }
}
