package com.rpla.fakestore.feature.products.ui.viewmodel

sealed interface ProductDetailUiEvent {
    data object ShowFavoriteToggleError : ProductDetailUiEvent
}
