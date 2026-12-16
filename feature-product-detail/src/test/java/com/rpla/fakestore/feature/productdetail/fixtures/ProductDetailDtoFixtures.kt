package com.rpla.fakestore.feature.productdetail.fixtures

import com.rpla.fakestore.feature.productdetail.data.remote.dto.ProductDetailDto

object ProductDetailDtoFixtures {
    fun dto1() =
        ProductDetailDto(
            id = 1,
            title = "Fjallraven - Foldsack No. 1 Backpack, Fits 15 Laptops",
            price = 109.95,
            description =
                "Your perfect pack for everyday use and walks in the forest. Stash your laptop" +
                    " (up to 15\") in the padded sleeve, plus plenty of room for essentials.",
            category = "men's clothing",
            image = "https://fakestoreapi.com/img/81fPKd-2AYL._AC_SL1500_.jpg",
        )
}
