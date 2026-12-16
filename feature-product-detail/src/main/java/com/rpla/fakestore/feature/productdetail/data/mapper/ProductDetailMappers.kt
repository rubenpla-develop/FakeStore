package com.rpla.fakestore.feature.productdetail.data.mapper

import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.feature.productdetail.data.remote.dto.ProductDetailDto

fun ProductDetailDto.toModel(): Product =
    Product(
        id = id,
        title = title,
        price = price,
        description = description,
        category = category,
        imageUrl = image,
        isFavorite = false, // temporary until we implement favorites
    )
