package com.rpla.fakestore.feature.productdetail.data.remote

import com.rpla.fakestore.feature.productdetail.data.remote.dto.ProductDetailDto
import retrofit2.http.GET
import retrofit2.http.Path

interface ProductDetailService {
    @GET("products/{id}")
    suspend fun getProduct(
        @Path("id") id: Int,
    ): ProductDetailDto
}
