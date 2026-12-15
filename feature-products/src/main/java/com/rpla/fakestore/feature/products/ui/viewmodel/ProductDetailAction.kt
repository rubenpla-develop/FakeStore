package com.rpla.fakestore.feature.products.ui.viewmodel

import com.rpla.fakestore.core.ui.view.viewmodel.ViewAction

sealed class ProductDetailAction : ViewAction {
    data class LoadProduct(
        val productId: Int,
    ) : ProductDetailAction()

    data object ToggleFavorite : ProductDetailAction()
}
