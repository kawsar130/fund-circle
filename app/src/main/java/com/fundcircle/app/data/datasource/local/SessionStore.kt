package com.fundcircle.app.data.datasource.local

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.fundcircle.app.core.security.SessionCipher
import kotlinx.coroutines.CoroutineScope
import java.io.File

/**
 * The encrypted session store (ADR 0006). The app builds one in core/di/SessionStoreModule; tests build
 * one in a temp folder with a software key. Only one may be open per file in a process.
 */
fun createSessionStore(
    cipher: SessionCipher,
    scope: CoroutineScope,
    migrations: List<DataMigration<StoredSession>> = emptyList(),
    produceFile: () -> File,
): DataStore<StoredSession> = DataStoreFactory.create(
    serializer = SessionSerializer(cipher),
    // Bytes that can't be decrypted or decoded are replaced with an empty session: "signed out".
    corruptionHandler = ReplaceFileCorruptionHandler { StoredSession.EMPTY },
    migrations = migrations,
    scope = scope,
    produceFile = produceFile,
)
