package com.fundcircle.app.core.common

/**
 * The current time in epoch milliseconds. Injected so tests can fix it.
 *
 * Lives in the :domain module (the use cases read it) but keeps its `core.common` package, so every
 * layer imports it the same way. The app binds it in ClockModule.
 */
fun interface Clock {
    fun now(): Long

    companion object {
        /** The device clock: the one place the app reads it (ArchitectureTest checks). */
        val SYSTEM = Clock { System.currentTimeMillis() }
    }
}
