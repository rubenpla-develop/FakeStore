package com.rpla.fakestore.feature.productdetail.domain.repository

import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product

interface ProductDetailRepository {
    suspend fun getProduct(id: Int): ResultBundle<Product>
}
