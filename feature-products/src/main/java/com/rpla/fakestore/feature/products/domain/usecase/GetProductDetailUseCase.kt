package com.rpla.fakestore.feature.products.domain.usecase

import com.rpla.fakestore.core.domain.base.BaseUseCase
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.feature.products.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.products.domain.repository.ProductsRepository
import javax.inject.Inject

class GetProductDetailUseCase
    @Inject
    constructor(
        private val productsRepository: ProductsRepository,
    ) : BaseUseCase<GetProductDetailRequest, Product>() {
        override suspend fun run(request: GetProductDetailRequest): ResultBundle<Product> = productsRepository.getProduct(request.productId)
    }
