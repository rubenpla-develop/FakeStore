package com.rpla.fakestore.feature.productdetail.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.rpla.fakestore.core.coroutines.dispatcher.IODispatcher
import com.rpla.fakestore.core.domain.usecase.favorites.ObserveFavoriteIdsUseCase
import com.rpla.fakestore.core.domain.usecase.favorites.ToggleFavoriteUseCase
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.core.ui.view.viewmodel.BaseViewModel
import com.rpla.fakestore.feature.productdetail.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.productdetail.domain.usecase.GetProductDetailUseCase
import com.rpla.fakestore.feature.productdetail.ui.mapper.toProductDetailUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ProductDetailViewModel
    @Inject
    constructor(
        private val getProductDetailUseCase: GetProductDetailUseCase,
        private val observeFavoriteIdsUseCase: ObserveFavoriteIdsUseCase,
        private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
        @IODispatcher private val dispatcher: CoroutineDispatcher,
    ) : BaseViewModel<ProductDetailIntent, ProductDetailAction, ProductDetailState>() {
        private var favoriteIds: Set<Int> = emptySet()
        private var productCache: Product? = null
        private var observeFavoritesJob: Job? = null
        private var togglePending: Boolean = false
        private val _events = MutableSharedFlow<ProductDetailUiEvent>()
        val events = _events.asSharedFlow()

        override fun createInitialState(): ProductDetailState = ProductDetailState.InitialState

        override fun mapIntentToAction(intent: ProductDetailIntent): ProductDetailAction =
            when (intent) {
                is ProductDetailIntent.LoadProduct -> ProductDetailAction.LoadProduct(intent.productId)
                ProductDetailIntent.ToggleFavorite -> ProductDetailAction.ToggleFavorite
            }

        override fun handleAction(action: ProductDetailAction) {
            when (action) {
                is ProductDetailAction.LoadProduct -> {
                    observeFavoriteIdsIfNeeded()
                    loadProduct(action.productId)
                }

                ProductDetailAction.ToggleFavorite -> toggleFavorite()
            }
        }

        private fun observeFavoriteIdsIfNeeded() {
            if (observeFavoritesJob != null) return

            observeFavoritesJob =
                viewModelScope.launch {
                    observeFavoriteIdsUseCase()
                        .collectLatest { ids ->
                            favoriteIds = ids
                            refreshFavoriteFlag()
                        }
                }
        }

        private fun loadProduct(productId: Int) {
            viewModelScope.launch {
                setState(ProductDetailState.LoadingState)

                val result =
                    withContext(dispatcher) {
                        getProductDetailUseCase(GetProductDetailRequest(productId))
                    }

                val product = result.data
                if (product != null) {
                    productCache = product
                    setState(
                        ProductDetailState.ProductDetailData(
                            ui = product.toProductDetailUi(isFavorite = favoriteIds.contains(product.id)),
                        ),
                    )
                } else {
                    val message = result.error ?: "Unknown error"
                    setState(ProductDetailState.ErrorState(message.toString()))
                }
            }
        }

        private fun toggleFavorite() {
            if (togglePending) return

            val current = state.value
            val product = productCache
            if (current !is ProductDetailState.ProductDetailData || product == null) return

            togglePending = true

            val before = current.ui.isFavorite
            setState(ProductDetailState.ProductDetailData(current.ui.copy(isFavorite = !before)))

            viewModelScope.launch {
                val result = withContext(dispatcher) { toggleFavoriteUseCase(product) }

                togglePending = false

                if (result.error != null) {
                    val latest = state.value
                    if (latest is ProductDetailState.ProductDetailData) {
                        setState(ProductDetailState.ProductDetailData(latest.ui.copy(isFavorite = before)))
                    }
                    _events.emit(ProductDetailUiEvent.ShowFavoriteToggleError)
                }
            }
        }

        private fun refreshFavoriteFlag() {
            if (togglePending) return

            val current = state.value
            val product = productCache
            if (current is ProductDetailState.ProductDetailData && product != null) {
                setState(
                    ProductDetailState.ProductDetailData(
                        ui = product.toProductDetailUi(isFavorite = favoriteIds.contains(product.id)),
                    ),
                )
            }
        }
    }
