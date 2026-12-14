package com.benchmon.productivity.gate

class BypassSession {
    private var packageName: String? = null

    fun mark(pkg: String) {
        packageName = pkg
    }

    fun onForeground(pkg: String) {
        if (packageName != null && packageName != pkg) packageName = null
    }

    fun isBypassed(pkg: String): Boolean = packageName == pkg

    fun clear() {
        packageName = null
    }
}
