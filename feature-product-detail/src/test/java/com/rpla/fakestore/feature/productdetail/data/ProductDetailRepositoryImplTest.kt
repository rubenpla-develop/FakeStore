package com.rpla.fakestore.feature.productdetail.data

import com.rpla.fakestore.core.domain.entity.ErrorResult
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.core.network.mapper.ErrorMapper
import com.rpla.fakestore.feature.productdetail.data.remote.ProductDetailService
import com.rpla.fakestore.feature.productdetail.fixtures.ProductDetailDtoFixtures.dto1
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.UnknownHostException

class ProductDetailRepositoryImplTest {
    private val service: ProductDetailService = mockk()
    private val errorMapper: ErrorMapper = mockk()

    private val repository =
        ProductDetailRepositoryImpl(
            productDetailService = service,
            errorMapper = errorMapper,
        )

    @AfterEach
    fun tearDown() {
        confirmVerified(service, errorMapper)
    }

    @Test
    fun `when service returns single dto then repository returns mapped Product`() =
        runTest {
            // Given
            coEvery { service.getProduct(1) } returns dto1()

            // When
            val result = repository.getProduct(1)

            // Then
            result.error shouldBe null
            val product = result.data!!
            product.id shouldBe 1
            product.title shouldBe "Fjallraven - Foldsack No. 1 Backpack, Fits 15 Laptops"
            product.price shouldBe 109.95
            product.category shouldBe "men's clothing"
            product.imageUrl shouldBe "https://fakestoreapi.com/img/81fPKd-2AYL._AC_SL1500_.jpg"
            product.isFavorite shouldBe false

            coVerify(exactly = 1) { service.getProduct(1) }
            coVerify(exactly = 0) { errorMapper.mapRemoteErrorRecord<Product>(any()) }
            coVerify(exactly = 0) { errorMapper.mapUnexpectedThrowableErrorResult<Product>(any()) }
        }

    @Test
    fun `when getProduct throws HttpException 404 then repository maps as ClientError`() =
        runTest {
            // Given
            coEvery { service.getProduct(1) } throws httpException(404)

            coEvery { errorMapper.mapRemoteErrorRecord<Product>(any()) } returns
                ResultBundle(data = null, error = ErrorResult.ClientError)

            // When
            val result = repository.getProduct(1)

            // Then
            result.data shouldBe null
            result.error shouldBe ErrorResult.ClientError

            coVerify(exactly = 1) { service.getProduct(1) }
            coVerify(exactly = 1) { errorMapper.mapRemoteErrorRecord<Product>(any()) }
            coVerify(exactly = 0) { errorMapper.mapUnexpectedThrowableErrorResult<Product>(any()) }
        }

    @Test
    fun `when getProduct throws UnknownHostException then repository maps as NetworkError`() =
        runTest {
            // Given
            coEvery { service.getProduct(1) } throws UnknownHostException("no network")

            coEvery { errorMapper.mapRemoteErrorRecord<Product>(any()) } returns
                ResultBundle(data = null, error = ErrorResult.NetworkError)

            // When
            val result = repository.getProduct(1)

            // Then
            result.data shouldBe null
            result.error shouldBe ErrorResult.NetworkError

            coVerify(exactly = 1) { service.getProduct(1) }
            coVerify(exactly = 1) { errorMapper.mapRemoteErrorRecord<Product>(any()) }
            coVerify(exactly = 0) { errorMapper.mapUnexpectedThrowableErrorResult<Product>(any()) }
        }

    private fun httpException(code: Int): HttpException {
        val mediaType = "application/json".toMediaType()
        val body = """{"error":"x"}""".toResponseBody(mediaType)
        val response: Response<Any> = Response.error(code, body)
        return HttpException(response)
    }
}
