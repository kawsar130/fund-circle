package com.fundcircle.app.core.common

import com.fundcircle.app.domain.model.WriteKind
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Writes the server refused after the app had already told the user they were saved: queued
 * offline, or not answered within the wait. Firestore then removes the change from the phone,
 * so the app says which kind of change was lost. Refusals are kept until something reads them.
 */
@Singleton
class WriteRejections @Inject constructor() {
    private val channel = Channel<WriteKind>(Channel.UNLIMITED)

    val rejected: Flow<WriteKind> = channel.receiveAsFlow()

    fun report(kind: WriteKind) {
        channel.trySend(kind)
    }
}
