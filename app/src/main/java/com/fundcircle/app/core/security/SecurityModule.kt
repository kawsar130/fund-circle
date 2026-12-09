package com.fundcircle.app.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.credentials.CredentialManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppPreferences

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {

    /** Encrypts the session store (core/di/SessionStoreModule) with a key held in the Android Keystore. */
    @Binds
    @Singleton
    abstract fun bindSessionCipher(impl: KeystoreSessionCipher): SessionCipher

    companion object {
        private const val PREFS_APP_SETTINGS = "fc_app_prefs"

        @Provides
        @Singleton
        @AppPreferences
        fun provideAppPreferences(
            @ApplicationContext context: Context
        ): SharedPreferences {
            return context.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
        }

        @Provides
        @Singleton
        fun provideCredentialManager(
            @ApplicationContext context: Context
        ): CredentialManager {
            return CredentialManager.create(context)
        }
    }
}
