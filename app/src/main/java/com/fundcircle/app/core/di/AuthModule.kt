package com.fundcircle.app.core.di

import com.fundcircle.app.data.datasource.local.FirestoreLocalDataEraser
import com.fundcircle.app.data.datasource.local.SessionLocalDataSource
import com.fundcircle.app.data.datasource.local.SessionLocalDataSourceImpl
import com.fundcircle.app.data.datasource.remote.AccountRemoteDataSource
import com.fundcircle.app.data.datasource.remote.AccountRemoteDataSourceImpl
import com.fundcircle.app.data.datasource.remote.AuthRemoteDataSource
import com.fundcircle.app.data.datasource.remote.AuthRemoteDataSourceImpl
import com.fundcircle.app.data.repository.AccountRepositoryImpl
import com.fundcircle.app.data.repository.AuthRepositoryImpl
import com.fundcircle.app.domain.repository.AccountRepository
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.LocalDataEraser
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {

    @Binds
    @Singleton
    abstract fun bindSessionLocalDataSource(
        impl: SessionLocalDataSourceImpl
    ): SessionLocalDataSource

    @Binds
    @Singleton
    abstract fun bindAuthRemoteDataSource(
        impl: AuthRemoteDataSourceImpl
    ): AuthRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindAccountRemoteDataSource(
        impl: AccountRemoteDataSourceImpl
    ): AccountRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindAccountRepository(
        impl: AccountRepositoryImpl
    ): AccountRepository

    @Binds
    @Singleton
    abstract fun bindLocalDataEraser(
        impl: FirestoreLocalDataEraser
    ): LocalDataEraser

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository
}
