package com.rpla.fakestore.core.ui.model

data class ProductDetailUi(
    val id: Int,
    val title: String,
    val price: String,
    val category: String,
    val description: String,
    val imageUrl: String,
    val isFavorite: Boolean,
)
