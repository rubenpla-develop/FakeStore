package com.rpla.fakestore

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AppNavigationTest {
    @Test
    fun `productDetailRoute defaults to products origin`() {
        assertEquals("products/7?from=products", productDetailRoute(productId = 7))
    }

    @Test
    fun `productDetailRoute with PRODUCTS origin returns products route`() {
        assertEquals(
            "products/7?from=products",
            productDetailRoute(
                productId = 7,
                origin = ProductDetailOrigin.PRODUCTS,
            ),
        )
    }

    @Test
    fun `productDetailRoute with FAVORITES origin returns favorites route`() {
        assertEquals(
            "products/7?from=favorites",
            productDetailRoute(
                productId = 7,
                origin = ProductDetailOrigin.FAVORITES,
            ),
        )
    }

    @Test
    fun `tabRouteOf returns favorites for product detail from favorites`() {
        assertEquals("favorites", tabRouteOf(PRODUCT_DETAIL_ROUTE, "favorites"))
    }

    @Test
    fun `tabRouteOf returns products for product detail from products`() {
        assertEquals("products", tabRouteOf(PRODUCT_DETAIL_ROUTE, "products"))
    }

    @Test
    fun `tabRouteOf returns products for product detail with null origin`() {
        assertEquals("products", tabRouteOf(PRODUCT_DETAIL_ROUTE, null))
    }

    @Test
    fun `tabRouteOf returns products for product detail with unknown origin`() {
        assertEquals("products", tabRouteOf(PRODUCT_DETAIL_ROUTE, "unknown"))
    }

    @Test
    fun `tabRouteOf leaves non-detail routes unchanged`() {
        assertEquals(PRODUCTS_ROUTE, tabRouteOf(PRODUCTS_ROUTE, null))
        assertEquals(FAVORITES_ROUTE, tabRouteOf(FAVORITES_ROUTE, null))
        assertEquals(PROFILE_ROUTE, tabRouteOf(PROFILE_ROUTE, null))
        assertEquals("settings", tabRouteOf("settings", null))

        assertEquals(PRODUCTS_ROUTE, tabRouteOf(PRODUCTS_ROUTE, "favorites"))
        assertEquals(FAVORITES_ROUTE, tabRouteOf(FAVORITES_ROUTE, "favorites"))
        assertEquals(PROFILE_ROUTE, tabRouteOf(PROFILE_ROUTE, "favorites"))
        assertEquals("settings", tabRouteOf("settings", "favorites"))
    }

    @Test
    fun `tabRouteOf returns null for null route`() {
        assertEquals(null, tabRouteOf(null, null))
    }
}
