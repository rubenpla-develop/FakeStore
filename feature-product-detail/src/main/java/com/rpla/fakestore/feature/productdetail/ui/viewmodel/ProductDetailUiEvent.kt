package com.rpla.fakestore.feature.productdetail.ui.viewmodel

sealed interface ProductDetailUiEvent {
    data object ShowFavoriteToggleError : ProductDetailUiEvent
}
