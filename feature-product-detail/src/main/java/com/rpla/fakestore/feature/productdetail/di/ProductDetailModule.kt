package com.rpla.fakestore.feature.productdetail.di

import com.rpla.fakestore.feature.productdetail.data.ProductDetailRepositoryImpl
import com.rpla.fakestore.feature.productdetail.data.remote.ProductDetailService
import com.rpla.fakestore.feature.productdetail.domain.repository.ProductDetailRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ProductDetailModule {
    @Provides
    @Singleton
    fun provideProductDetailService(retrofit: Retrofit): ProductDetailService =
        retrofit.create(ProductDetailService::class.java)

    @Module
    @InstallIn(SingletonComponent::class)
    abstract class ProductDetailBindingsModule {
        @Binds
        @Singleton
        abstract fun bindProductDetailRepository(impl: ProductDetailRepositoryImpl): ProductDetailRepository
    }
}
