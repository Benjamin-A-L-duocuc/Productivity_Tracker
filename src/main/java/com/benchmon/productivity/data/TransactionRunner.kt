package com.benchmon.productivity.data

fun interface TransactionRunner {
    suspend fun run(block: suspend () -> Unit)
}
