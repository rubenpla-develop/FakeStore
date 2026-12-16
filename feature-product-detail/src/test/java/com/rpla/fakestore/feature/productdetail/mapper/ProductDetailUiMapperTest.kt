package com.rpla.fakestore.feature.productdetail.mapper

import com.rpla.fakestore.feature.productdetail.fixtures.ProductFixtures.product1
import com.rpla.fakestore.feature.productdetail.fixtures.ProductFixtures.product4
import com.rpla.fakestore.feature.productdetail.ui.mapper.toProductDetailUi
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ProductDetailUiMapperTest {
    @Test
    fun `maps product fields and formats price with euros`() {
        // When
        val ui = product1(isFavorite = false).toProductDetailUi(isFavorite = true)

        // Then
        ui.id shouldBe 1
        ui.title shouldBe "Fjallraven - Foldsack No. 1 Backpack, Fits 15 Laptops"
        ui.price shouldBe "109.95 €"
        ui.category shouldBe "men's clothing"
        ui.description shouldBe
            "Your perfect pack for everyday use and walks in the forest. Stash your laptop" +
            " (up to 15\") in the padded sleeve, plus plenty of room for essentials."
        ui.imageUrl shouldBe "https://fakestoreapi.com/img/81fPKd-2AYL._AC_SL1500_.jpg"
        ui.isFavorite shouldBe true
    }

    @Test
    fun `formats whole prices with two decimals`() {
        // When
        val ui = product4().toProductDetailUi(isFavorite = false)

        // Then
        ui.price shouldBe "64.00 €"
        ui.isFavorite shouldBe false
    }
}
