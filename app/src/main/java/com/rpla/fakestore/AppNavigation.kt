package com.rpla.fakestore

internal const val PRODUCTS_ROUTE = "products"
internal const val FAVORITES_ROUTE = "favorites"
internal const val PROFILE_ROUTE = "profile"

internal const val PRODUCT_DETAIL_ROUTE = "products/{productId}?from={from}"
internal const val PRODUCT_ID_ARG = "productId"
internal const val FROM_ARG = "from"

internal enum class ProductDetailOrigin(
    val value: String,
) {
    PRODUCTS(PRODUCTS_ROUTE),
    FAVORITES(FAVORITES_ROUTE),
}

internal fun productDetailRoute(
    productId: Int,
    origin: ProductDetailOrigin = ProductDetailOrigin.PRODUCTS,
): String = "products/$productId?from=${origin.value}"

internal fun tabRouteOf(
    route: String?,
    origin: String?,
): String? =
    when {
        route != PRODUCT_DETAIL_ROUTE -> route
        origin == FAVORITES_ROUTE -> FAVORITES_ROUTE
        else -> PRODUCTS_ROUTE
    }
