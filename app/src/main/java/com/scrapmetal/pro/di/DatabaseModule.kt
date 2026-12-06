package com.scrapmetal.pro.di

import com.scrapmetal.pro.data.local.dao.ExpenseDao
import com.scrapmetal.pro.data.local.dao.MaterialPriceDao
import com.scrapmetal.pro.data.local.dao.ScrapItemDao
import com.scrapmetal.pro.data.local.dao.SupplierDao
import com.scrapmetal.pro.data.local.dao.TransactionDao
import com.scrapmetal.pro.data.local.database.ScrapMetalDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt Module: Menyediakan semua DAO dari Room Database
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideTransactionDao(database: ScrapMetalDatabase): TransactionDao =
        database.transactionDao()

    @Provides
    @Singleton
    fun provideSupplierDao(database: ScrapMetalDatabase): SupplierDao =
        database.supplierDao()

    @Provides
    @Singleton
    fun provideMaterialPriceDao(database: ScrapMetalDatabase): MaterialPriceDao =
        database.materialPriceDao()

    @Provides
    @Singleton
    fun provideExpenseDao(database: ScrapMetalDatabase): ExpenseDao =
        database.expenseDao()

    @Provides
    @Singleton
    fun provideScrapItemDao(database: ScrapMetalDatabase): ScrapItemDao =
        database.scrapItemDao()
}
