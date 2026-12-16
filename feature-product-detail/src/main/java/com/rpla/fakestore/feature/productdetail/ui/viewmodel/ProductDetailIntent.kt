package com.rpla.fakestore.feature.productdetail.ui.viewmodel

import com.rpla.fakestore.core.ui.view.viewmodel.ViewIntent

sealed class ProductDetailIntent : ViewIntent {
    data class LoadProduct(
        val productId: Int,
    ) : ProductDetailIntent()

    data object ToggleFavorite : ProductDetailIntent()
}
