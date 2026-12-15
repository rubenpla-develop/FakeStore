package com.rpla.fakestore.feature.products.data.remote

import com.rpla.fakestore.feature.products.data.remote.dto.ProductDto
import retrofit2.http.GET
import retrofit2.http.Path

interface ProductsService {
    @GET("products")
    suspend fun getProducts(): List<ProductDto>

    @GET("products/{id}")
    suspend fun getProduct(
        @Path("id") id: Int,
    ): ProductDto
}
