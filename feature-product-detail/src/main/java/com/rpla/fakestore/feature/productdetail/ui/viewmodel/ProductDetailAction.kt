package com.rpla.fakestore.feature.productdetail.ui.viewmodel

import com.rpla.fakestore.core.ui.view.viewmodel.ViewAction

sealed class ProductDetailAction : ViewAction {
    data class LoadProduct(
        val productId: Int,
    ) : ProductDetailAction()

    data object ToggleFavorite : ProductDetailAction()
}
