package com.rpla.fakestore.feature.productdetail.data.remote.dto

import com.squareup.moshi.Json

data class ProductDetailDto(
    @Json(name = "id") val id: Int,
    @Json(name = "title") val title: String,
    @Json(name = "price") val price: Double,
    @Json(name = "description") val description: String,
    @Json(name = "category") val category: String,
    @Json(name = "image") val image: String,
)
