package com.fundcircle.app.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStoreFile
import com.fundcircle.app.core.common.ApplicationScope
import com.fundcircle.app.core.security.SessionCipher
import com.fundcircle.app.core.security.SessionKeys
import com.fundcircle.app.data.datasource.local.EncryptedLegacySessionFile
import com.fundcircle.app.data.datasource.local.LegacySessionMigration
import com.fundcircle.app.data.datasource.local.StoredSession
import com.fundcircle.app.data.datasource.local.createSessionStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton

/** The encrypted session store (ADR 0006). One instance per process: DataStore allows one per file. */
@Module
@InstallIn(SingletonComponent::class)
object SessionStoreModule {

    @Provides
    @Singleton
    fun provideSessionStore(
        @ApplicationContext context: Context,
        cipher: SessionCipher,
        legacySessionFile: EncryptedLegacySessionFile,
        @ApplicationScope scope: CoroutineScope,
    ): DataStore<StoredSession> = createSessionStore(
        cipher = cipher,
        scope = scope,
        // MIGRATION ONLY: remove in a later release, with security-crypto (ADR 0006).
        migrations = listOf(LegacySessionMigration(legacySessionFile)),
        produceFile = { context.dataStoreFile(SessionKeys.STORE_FILE_NAME) },
    )
}
