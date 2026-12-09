package com.fundcircle.app.core.common

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The current time in epoch milliseconds. Injected so tests can fix it. */
fun interface Clock {
    fun now(): Long

    companion object {
        /** The device clock: the one place the app reads it (ArchitectureTest checks). */
        val SYSTEM = Clock { System.currentTimeMillis() }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ClockModule {
    @Provides
    fun provideClock(): Clock = Clock.SYSTEM
}
