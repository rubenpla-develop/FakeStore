package com.rpla.fakestore.feature.productdetail.usecase

import com.rpla.fakestore.core.domain.entity.ErrorResult
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.feature.productdetail.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.productdetail.domain.repository.ProductDetailRepository
import com.rpla.fakestore.feature.productdetail.domain.usecase.GetProductDetailUseCase
import com.rpla.fakestore.feature.productdetail.fixtures.ProductFixtures.product1
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class GetProductDetailUseCaseTest {
    private val repository: ProductDetailRepository = mockk()
    private val useCase = GetProductDetailUseCase(repository)

    @AfterEach
    fun tearDown() {
        confirmVerified(repository)
    }

    @Test
    fun `when repository returns product then usecase returns same ResultBundle`() =
        runTest {
            // Given
            val expected =
                ResultBundle(
                    data = product1(isFavorite = false),
                    error = null,
                )

            coEvery { repository.getProduct(1) } returns expected

            // When
            val result = useCase(GetProductDetailRequest(productId = 1))

            // Then
            result shouldBe expected
            coVerify(exactly = 1) { repository.getProduct(1) }
        }

    @Test
    fun `when repository returns error then usecase returns same error ResultBundle`() =
        runTest {
            // Given
            val expected =
                ResultBundle<Product>(
                    data = null,
                    error = ErrorResult.NetworkError,
                )

            coEvery { repository.getProduct(1) } returns expected

            // When
            val result = useCase(GetProductDetailRequest(productId = 1))

            // Then
            result shouldBe expected
            coVerify(exactly = 1) { repository.getProduct(1) }
        }
}
