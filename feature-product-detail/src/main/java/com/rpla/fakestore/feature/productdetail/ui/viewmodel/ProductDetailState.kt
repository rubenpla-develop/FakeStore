package com.rpla.fakestore.feature.productdetail.ui.viewmodel

import com.rpla.fakestore.core.ui.model.ProductDetailUi
import com.rpla.fakestore.core.ui.view.viewmodel.ViewState

sealed class ProductDetailState : ViewState {
    data object InitialState : ProductDetailState()

    data object LoadingState : ProductDetailState()

    data class ProductDetailData(
        val ui: ProductDetailUi,
    ) : ProductDetailState()

    data class ErrorState(
        val message: String,
    ) : ProductDetailState()
}
