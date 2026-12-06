package com.scrapmetal.pro.di

import com.scrapmetal.pro.data.repository.AuthRepositoryImpl
import com.scrapmetal.pro.data.repository.ExpenseRepositoryImpl
import com.scrapmetal.pro.data.repository.MaterialPriceRepositoryImpl
import com.scrapmetal.pro.data.repository.ScrapItemRepositoryImpl
import com.scrapmetal.pro.data.repository.SupplierRepositoryImpl
import com.scrapmetal.pro.data.repository.TransactionRepositoryImpl
import com.scrapmetal.pro.domain.repository.AuthRepository
import com.scrapmetal.pro.domain.repository.ExpenseRepository
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt Module: Binding semua Repository interface ke implementasinya
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(
        impl: TransactionRepositoryImpl
    ): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindSupplierRepository(
        impl: SupplierRepositoryImpl
    ): SupplierRepository

    @Binds
    @Singleton
    abstract fun bindMaterialPriceRepository(
        impl: MaterialPriceRepositoryImpl
    ): MaterialPriceRepository

    @Binds
    @Singleton
    abstract fun bindExpenseRepository(
        impl: ExpenseRepositoryImpl
    ): ExpenseRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindScrapItemRepository(
        impl: ScrapItemRepositoryImpl
    ): ScrapItemRepository

    @Binds
    @Singleton
    abstract fun bindBusinessProfileRepository(
        impl: com.scrapmetal.pro.data.repository.BusinessProfileRepositoryImpl
    ): com.scrapmetal.pro.domain.repository.BusinessProfileRepository

    @Binds
    @Singleton
    abstract fun bindThemeRepository(
        impl: com.scrapmetal.pro.data.repository.ThemeRepositoryImpl
    ): com.scrapmetal.pro.domain.repository.ThemeRepository
}
