package com.rpla.fakestore.feature.productdetail.data

import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.core.network.exception.RemoteException
import com.rpla.fakestore.core.network.mapper.ErrorMapper
import com.rpla.fakestore.core.network.retrofit.safeApiCall
import com.rpla.fakestore.feature.productdetail.data.mapper.toModel
import com.rpla.fakestore.feature.productdetail.data.remote.ProductDetailService
import com.rpla.fakestore.feature.productdetail.domain.repository.ProductDetailRepository
import javax.inject.Inject

class ProductDetailRepositoryImpl
    @Inject
    constructor(
        private val productDetailService: ProductDetailService,
        private val errorMapper: ErrorMapper,
    ) : ProductDetailRepository {
        override suspend fun getProduct(id: Int): ResultBundle<Product> =
            try {
                val product = safeApiCall { productDetailService.getProduct(id) }
                ResultBundle(data = product.toModel(), error = null)
            } catch (e: RemoteException) {
                errorMapper.mapRemoteErrorRecord(e)
            } catch (t: Throwable) {
                errorMapper.mapUnexpectedThrowableErrorResult(t)
            }
    }
