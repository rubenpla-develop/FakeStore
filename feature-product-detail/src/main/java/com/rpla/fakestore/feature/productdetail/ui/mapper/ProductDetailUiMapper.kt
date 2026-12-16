package com.rpla.fakestore.feature.productdetail.ui.mapper

import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.core.ui.model.ProductDetailUi
import java.util.Locale

fun Product.toProductDetailUi(isFavorite: Boolean): ProductDetailUi =
    ProductDetailUi(
        id = id,
        title = title,
        price = String.format(Locale.US, "%.2f €", price),
        category = category,
        description = description,
        imageUrl = imageUrl,
        isFavorite = isFavorite,
    )
