package com.rpla.fakestore.feature.productdetail.domain.usecase

import com.rpla.fakestore.core.domain.base.BaseUseCase
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.feature.productdetail.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.productdetail.domain.repository.ProductDetailRepository
import javax.inject.Inject

class GetProductDetailUseCase
    @Inject
    constructor(
        private val productDetailRepository: ProductDetailRepository,
    ) : BaseUseCase<GetProductDetailRequest, Product>() {
        override suspend fun run(request: GetProductDetailRequest): ResultBundle<Product> =
            productDetailRepository.getProduct(request.productId)
    }
