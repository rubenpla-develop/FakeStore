package com.rpla.fakestore.feature.productdetail.viewmodel

import com.rpla.fakestore.core.domain.entity.ErrorResult
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.domain.usecase.favorites.ObserveFavoriteIdsUseCase
import com.rpla.fakestore.core.domain.usecase.favorites.ToggleFavoriteUseCase
import com.rpla.fakestore.feature.productdetail.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.productdetail.domain.usecase.GetProductDetailUseCase
import com.rpla.fakestore.feature.productdetail.fixtures.ProductFixtures.product1
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailIntent
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailState
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailUiEvent
import com.rpla.fakestore.feature.productdetail.ui.viewmodel.ProductDetailViewModel
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProductDetailViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()

    private val getProductDetailUseCase: GetProductDetailUseCase = mockk()
    private val observeFavoriteIdsUseCase: ObserveFavoriteIdsUseCase = mockk()
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase = mockk()

    private lateinit var viewModel: ProductDetailViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)

        every { observeFavoriteIdsUseCase.invoke() } returns flowOf(emptySet())

        coEvery { getProductDetailUseCase(any<GetProductDetailRequest>()) } returns
            ResultBundle(data = product1(isFavorite = false), error = null)

        viewModel =
            ProductDetailViewModel(
                getProductDetailUseCase = getProductDetailUseCase,
                observeFavoriteIdsUseCase = observeFavoriteIdsUseCase,
                toggleFavoriteUseCase = toggleFavoriteUseCase,
                dispatcher = mainDispatcher,
            )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `when LoadProduct succeeds then emits Initial - Loading - ProductDetailData`() =
        runTest(mainDispatcher) {
            val states = mutableListOf<ProductDetailState>()
            val collectJob =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.state.take(3).toList(states)
                }

            runCurrent()

            // When
            viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(1))
            advanceUntilIdle()

            // Then
            states.size shouldBe 3
            states[0] shouldBe ProductDetailState.InitialState
            states[1] shouldBe ProductDetailState.LoadingState

            val data = states[2] as ProductDetailState.ProductDetailData
            data.ui.id shouldBe 1
            data.ui.price shouldBe "109.95 €"
            data.ui.isFavorite shouldBe false

            coVerify(exactly = 1) { getProductDetailUseCase(match { it.productId == 1 }) }
            confirmVerified(getProductDetailUseCase)

            collectJob.cancel()
        }

    @Test
    fun `when LoadProduct fails then emits ErrorState with mapped error`() =
        runTest(mainDispatcher) {
            coEvery { getProductDetailUseCase(any<GetProductDetailRequest>()) } returns
                ResultBundle(data = null, error = ErrorResult.NetworkError)

            viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(1))
            advanceUntilIdle()

            val error = viewModel.state.value as ProductDetailState.ErrorState
            error.message shouldBe ErrorResult.NetworkError.toString()
        }

    @Test
    fun `when favorite ids emit then loaded product favorite flag is overridden`() =
        runTest(mainDispatcher) {
            val favoriteIdsFlow = MutableSharedFlow<Set<Int>>(replay = 1)
            favoriteIdsFlow.emit(setOf(1))
            every { observeFavoriteIdsUseCase.invoke() } returns favoriteIdsFlow

            viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(1))
            advanceUntilIdle()

            val data = viewModel.state.value as ProductDetailState.ProductDetailData
            data.ui.isFavorite shouldBe true
        }

    @Test
    fun `when ToggleFavorite succeeds then UI flips optimistically and usecase receives the product`() =
        runTest(mainDispatcher) {
            coEvery { toggleFavoriteUseCase(any()) } returns ResultBundle(data = Unit, error = null)

            viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(1))
            advanceUntilIdle()

            // When
            viewModel.dispatchIntent(ProductDetailIntent.ToggleFavorite)

            // Then (optimistic)
            (viewModel.state.value as ProductDetailState.ProductDetailData).ui.isFavorite shouldBe true

            advanceUntilIdle()

            coVerify(exactly = 1) { toggleFavoriteUseCase(match { it.id == 1 }) }
            confirmVerified(toggleFavoriteUseCase)
        }

    @Test
    fun `when ToggleFavorite fails then UI is reverted and error event is emitted`() =
        runTest(mainDispatcher) {
            coEvery { toggleFavoriteUseCase(any()) } returns
                ResultBundle(data = null, error = ErrorResult.GenericError)

            viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(1))
            advanceUntilIdle()

            val events = mutableListOf<ProductDetailUiEvent>()
            val collectJob =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    viewModel.events.take(1).toList(events)
                }

            // When
            viewModel.dispatchIntent(ProductDetailIntent.ToggleFavorite)
            advanceUntilIdle()

            // Then
            (viewModel.state.value as ProductDetailState.ProductDetailData).ui.isFavorite shouldBe false
            events shouldBe listOf(ProductDetailUiEvent.ShowFavoriteToggleError)

            collectJob.cancel()
        }

    @Test
    fun `when ToggleFavorite is dispatched before load then usecase is not called`() =
        runTest(mainDispatcher) {
            // When
            viewModel.dispatchIntent(ProductDetailIntent.ToggleFavorite)
            advanceUntilIdle()

            // Then
            coVerify(exactly = 0) { toggleFavoriteUseCase(any()) }
        }
}
