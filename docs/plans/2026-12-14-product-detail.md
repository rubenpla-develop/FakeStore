# Product Detail Implementation Plan

> **For agentic workers:** Use `mobiai-mobile-executing-plans-with-subagents` (recommended) or `mobiai-mobile-executing-plans` to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Add a product detail screen reachable from the products grid, backed by `GET products/{id}` and the existing repository → use case → ViewModel stack.

**Architecture:** One feature-local vertical slice inside `:feature-products` (domain contract, data implementation, ViewModel, Compose screen) plus a shared UI model in `:core-ui` and a new navigation destination owned by `:app`. Favorites are reused from `core-domain`/`core-data`; no core module changes beyond `core-ui` additions.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Navigation Compose, Hilt, Retrofit + Moshi, Coil, JUnit 5 + MockK + kotest.

**Platform:** Android

**Spec:** `docs/designs/2026-12-14-product-detail-design.md`

**Status:** implemented — merged into `develop` on 2026-12-15 (rebase and merge). All tasks were
executed; the follow-ups listed in the review triage remain open.

---

## How this plan adapts TDD to the agent permission model

Layer agents (`fakestore-domain`, `fakestore-data`, `fakestore-viewmodel`, `fakestore-ui`) cannot
write files under `src/test/`, and `fakestore-tests` cannot write production code. Strict
test-first would leave `:feature-products` uncompilable between tasks (adding a repository
method immediately breaks `ProductsRepositoryImpl`), so this plan uses **tests immediately after
each compilable slice**:

- A test task runs the suite against code that was just written.
- A failure at that point means the preceding layer task is wrong: fix the production code, then
  re-run. Never weaken an assertion to make a test pass.
- Red→green is preserved at slice level, not at file level.

Run every command from the repository root. Shell permissions are literal: **one command per
call**, no `;`, `&&`, `|`, or PowerShell conditionals.

---

## Task 0: Create the work branch

**Files:** none.

- [ ] **Step 1: Confirm the starting point**

Run: `git status`
Expected: `On branch develop`, `nothing to commit, working tree clean`.

- [ ] **Step 2: Create the branch**

Run: `git checkout -b feature/product-detail`
Expected: `Switched to a new branch 'feature/product-detail'`.

- [ ] **Step 3: Verify**

Run: `git branch --show-current`
Expected: `feature/product-detail`.

---

## Task 1: Domain — request, repository contract, use case

**Agent:** `fakestore-domain`

**Files:**
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/domain/GetProductDetailRequest.kt`
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/domain/usecase/GetProductDetailUseCase.kt`
- Modify: `feature-products/src/main/java/com/rpla/fakestore/feature/products/domain/repository/ProductsRepository.kt`

This task intentionally leaves `:feature-products` uncompilable (`ProductsRepositoryImpl` does
not implement the new method yet). Do **not** run Gradle here; Task 2 restores compilation.

- [ ] **Step 1: Create the request**

```kotlin
package com.rpla.fakestore.feature.products.domain

class GetProductDetailRequest(
    val productId: Int,
)
```

- [ ] **Step 2: Extend the repository contract**

Full file after the change:

```kotlin
package com.rpla.fakestore.feature.products.domain.repository

import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product

interface ProductsRepository {
    suspend fun getProducts(): ResultBundle<List<Product>>

    suspend fun getProduct(id: Int): ResultBundle<Product>
}
```

- [ ] **Step 3: Create the use case**

```kotlin
package com.rpla.fakestore.feature.products.domain.usecase

import com.rpla.fakestore.core.domain.base.BaseUseCase
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.feature.products.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.products.domain.repository.ProductsRepository
import javax.inject.Inject

class GetProductDetailUseCase
    @Inject
    constructor(
        private val productsRepository: ProductsRepository,
    ) : BaseUseCase<GetProductDetailRequest, Product>() {
        override suspend fun run(request: GetProductDetailRequest): ResultBundle<Product> =
            productsRepository.getProduct(request.productId)
    }
```

- [ ] **Step 4: Report the structured summary**

Files created/modified, the contract added, and the fact that compilation is deferred to Task 2.

---

## Task 2: Data — service method and repository implementation

**Agent:** `fakestore-data`

**Files:**
- Modify: `feature-products/src/main/java/com/rpla/fakestore/feature/products/data/remote/ProductsService.kt`
- Modify: `feature-products/src/main/java/com/rpla/fakestore/feature/products/data/ProductsRepositoryImpl.kt`

- [ ] **Step 1: Add the endpoint**

Full file after the change:

```kotlin
package com.rpla.fakestore.feature.products.data.remote

import com.rpla.fakestore.feature.products.data.remote.dto.ProductDto
import retrofit2.http.GET
import retrofit2.http.Path

interface ProductsService {
    @GET("products")
    suspend fun getProducts(): List<ProductDto>

    @GET("products/{id}")
    suspend fun getProduct(
        @Path("id") id: Int,
    ): ProductDto
}
```

- [ ] **Step 2: Implement the repository method**

Full file after the change:

```kotlin
package com.rpla.fakestore.feature.products.data

import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.core.network.exception.RemoteException
import com.rpla.fakestore.core.network.mapper.ErrorMapper
import com.rpla.fakestore.core.network.retrofit.safeApiCall
import com.rpla.fakestore.feature.products.data.mapper.toModel
import com.rpla.fakestore.feature.products.data.remote.ProductsService
import com.rpla.fakestore.feature.products.domain.repository.ProductsRepository
import javax.inject.Inject

class ProductsRepositoryImpl
    @Inject
    constructor(
        private val productsService: ProductsService,
        private val errorMapper: ErrorMapper,
    ) : ProductsRepository {
        override suspend fun getProducts(): ResultBundle<List<Product>> =
            try {
                val products = safeApiCall { productsService.getProducts() }
                ResultBundle(data = products.map { it.toModel() }, error = null)
            } catch (e: RemoteException) {
                errorMapper.mapRemoteErrorRecord(e)
            } catch (t: Throwable) {
                errorMapper.mapUnexpectedThrowableErrorResult(t)
            }

        override suspend fun getProduct(id: Int): ResultBundle<Product> =
            try {
                val product = safeApiCall { productsService.getProduct(id) }
                ResultBundle(data = product.toModel(), error = null)
            } catch (e: RemoteException) {
                errorMapper.mapRemoteErrorRecord(e)
            } catch (t: Throwable) {
                errorMapper.mapUnexpectedThrowableErrorResult(t)
            }
    }
```

- [ ] **Step 3: Compile**

Run: `.\gradlew assembleDebug`
Expected: `BUILD SUCCESSFUL`. (The data agent's allowlist only matches `.\gradlew assembleDebug*` / `.\gradlew test*`, so do not add module prefixes here.)

- [ ] **Step 4: Report the structured summary**

Files modified and the compile result.

---

## Task 3: Tests — use case and repository

**Agent:** `fakestore-tests`

**Files:**
- Create: `feature-products/src/test/java/com/rpla/fakestore/feature/products/usecase/GetProductDetailUseCaseTest.kt`
- Modify: `feature-products/src/test/java/com/rpla/fakestore/feature/products/data/ProductsRepositoryImplTest.kt`

- [ ] **Step 1: Write the use case test**

```kotlin
package com.rpla.fakestore.feature.products.usecase

import com.rpla.fakestore.core.domain.entity.ErrorResult
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.feature.products.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.products.domain.repository.ProductsRepository
import com.rpla.fakestore.feature.products.domain.usecase.GetProductDetailUseCase
import com.rpla.fakestore.feature.products.fixtures.ProductFixtures.product1
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class GetProductDetailUseCaseTest {
    private val repository: ProductsRepository = mockk()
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
```

- [ ] **Step 2: Extend the repository test**

Add these three tests inside the existing `ProductsRepositoryImplTest` class, before the private
`httpException` helper. Keep the existing tests and the `tearDown` untouched.

```kotlin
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
```

> Correction vs. the first draft: `safeApiCall` wraps every `Throwable` into a `RemoteException`, so
> the `catch (RemoteException)` branch always wins and `mapUnexpectedThrowableErrorResult` is
> unreachable for a throwing service. The third test asserts the no-network mapping instead.

- [ ] **Step 3: Run the suite**

Run: `.\gradlew test`
Expected: `BUILD SUCCESSFUL`. On failure, read the failing assertion; if it exposes a defect in
Task 1 or Task 2, report it instead of editing production code.

- [ ] **Step 4: Slice commit (master, only with explicit approval)**

The tests agent cannot run git. Per `AGENTS.md`, commits need explicit user approval; the default
for this plan is **one reviewed commit at the end** (Task 10). If the user opts into slice
commits, the master runs:

```bash
git add feature-products/src/main/java/com/rpla/fakestore/feature/products/domain feature-products/src/main/java/com/rpla/fakestore/feature/products/data feature-products/src/test/java/com/rpla/fakestore/feature/products/usecase feature-products/src/test/java/com/rpla/fakestore/feature/products/data
git commit -m "feat(products): add product detail domain and data layers"
```

---

## Task 4: Shared UI model, tags, mapper, strings

**Agent:** `fakestore-ui`

**Files:**
- Create: `core-ui/src/main/java/com/rpla/fakestore/core/ui/model/ProductDetailUi.kt`
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/mapper/ProductDetailUiMapper.kt`
- Modify: `core-ui/src/main/java/com/rpla/fakestore/core/ui/view/testtags/TestTags.kt`
- Modify: `feature-products/src/main/res/values/strings.xml`

- [ ] **Step 1: Create the UI model**

```kotlin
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
```

- [ ] **Step 2: Create the mapper**

```kotlin
package com.rpla.fakestore.feature.products.ui.mapper

import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.core.ui.model.ProductDetailUi
import java.util.Locale

fun Product.toProductDetailUi(isFavorite: Boolean): ProductDetailUi =
    ProductDetailUi(
        id = id,
        title = title,
        price = String.format(Locale.US, "%.2f €", price),
        category = category,
        description = description,
        imageUrl = imageUrl,
        isFavorite = isFavorite,
    )
```

- [ ] **Step 3: Add the test tags**

Insert after the existing `PRODUCT_FAVORITE_ICON` entry in `TestTags`:

```kotlin
    // PRODUCT DETAIL
    const val PRODUCT_DETAIL = "product_detail"
    const val PRODUCT_DETAIL_IMAGE = "product_detail_image"
    const val PRODUCT_DETAIL_TITLE = "product_detail_title"
    const val PRODUCT_DETAIL_PRICE = "product_detail_price"
    const val PRODUCT_DETAIL_CATEGORY = "product_detail_category"
    const val PRODUCT_DETAIL_DESCRIPTION = "product_detail_description"
    const val PRODUCT_DETAIL_FAVORITE_ICON = "product_detail_favorite_icon"
```

- [ ] **Step 4: Add the strings**

Full file after the change:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="action_back">Back</string>
    <string name="action_retry">Retry</string>
    <string name="favorite_toggle_error">Could not update favorite. Try again.</string>
    <string name="product_detail_title">Product detail</string>
    <string name="product_detail_price_label">Price</string>
    <string name="product_detail_category_label">Category</string>
    <string name="product_detail_description_label">Description</string>
    <string name="product_detail_error">Could not load this product.</string>
    <string name="content_description_product_image">Product image</string>
    <string name="content_description_product_favorite">Toggle favorite</string>
</resources>
```

- [ ] **Step 5: Report the structured summary**

---

## Task 5: ViewModel — state, intent, action, event, ViewModel

**Agent:** `fakestore-viewmodel`

**Files:**
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/viewmodel/ProductDetailState.kt`
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/viewmodel/ProductDetailIntent.kt`
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/viewmodel/ProductDetailAction.kt`
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/viewmodel/ProductDetailUiEvent.kt`
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/viewmodel/ProductDetailViewModel.kt`

- [ ] **Step 1: State**

```kotlin
package com.rpla.fakestore.feature.products.ui.viewmodel

import com.rpla.fakestore.core.ui.model.ProductDetailUi
import com.rpla.fakestore.core.ui.view.viewmodel.ViewState

sealed class ProductDetailState : ViewState {
    data object InitialState : ProductDetailState()

    data object LoadingState : ProductDetailState()

    data class ProductDetailData(
        val ui: ProductDetailUi,
    ) : ProductDetailState()

    data class ErrorState(
        val message: String,
    ) : ProductDetailState()
}
```

- [ ] **Step 2: Intent**

```kotlin
package com.rpla.fakestore.feature.products.ui.viewmodel

import com.rpla.fakestore.core.ui.view.viewmodel.ViewIntent

sealed class ProductDetailIntent : ViewIntent {
    data class LoadProduct(
        val productId: Int,
    ) : ProductDetailIntent()

    data object ToggleFavorite : ProductDetailIntent()
}
```

- [ ] **Step 3: Action**

```kotlin
package com.rpla.fakestore.feature.products.ui.viewmodel

import com.rpla.fakestore.core.ui.view.viewmodel.ViewAction

sealed class ProductDetailAction : ViewAction {
    data class LoadProduct(
        val productId: Int,
    ) : ProductDetailAction()

    data object ToggleFavorite : ProductDetailAction()
}
```

- [ ] **Step 4: Event**

```kotlin
package com.rpla.fakestore.feature.products.ui.viewmodel

sealed interface ProductDetailUiEvent {
    data object ShowFavoriteToggleError : ProductDetailUiEvent
}
```

- [ ] **Step 5: ViewModel**

```kotlin
package com.rpla.fakestore.feature.products.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.rpla.fakestore.core.coroutines.dispatcher.IODispatcher
import com.rpla.fakestore.core.domain.usecase.favorites.ObserveFavoriteIdsUseCase
import com.rpla.fakestore.core.domain.usecase.favorites.ToggleFavoriteUseCase
import com.rpla.fakestore.core.model.Product
import com.rpla.fakestore.core.ui.view.viewmodel.BaseViewModel
import com.rpla.fakestore.feature.products.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.products.domain.usecase.GetProductDetailUseCase
import com.rpla.fakestore.feature.products.ui.mapper.toProductDetailUi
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
```

- [ ] **Step 6: Report the structured summary**

---

## Task 6: Tests — mapper and ViewModel

**Agent:** `fakestore-tests`

**Files:**
- Create: `feature-products/src/test/java/com/rpla/fakestore/feature/products/mapper/ProductDetailUiMapperTest.kt`
- Create: `feature-products/src/test/java/com/rpla/fakestore/feature/products/viewmodel/ProductDetailViewModelTest.kt`

- [ ] **Step 1: Mapper test**

```kotlin
package com.rpla.fakestore.feature.products.mapper

import com.rpla.fakestore.feature.products.fixtures.ProductFixtures.product1
import com.rpla.fakestore.feature.products.fixtures.ProductFixtures.product4
import com.rpla.fakestore.feature.products.ui.mapper.toProductDetailUi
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
```

- [ ] **Step 2: ViewModel test**

```kotlin
package com.rpla.fakestore.feature.products.viewmodel

import com.rpla.fakestore.core.domain.entity.ErrorResult
import com.rpla.fakestore.core.domain.entity.ResultBundle
import com.rpla.fakestore.core.domain.usecase.favorites.ObserveFavoriteIdsUseCase
import com.rpla.fakestore.core.domain.usecase.favorites.ToggleFavoriteUseCase
import com.rpla.fakestore.feature.products.domain.GetProductDetailRequest
import com.rpla.fakestore.feature.products.domain.usecase.GetProductDetailUseCase
import com.rpla.fakestore.feature.products.fixtures.ProductFixtures.product1
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailIntent
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailState
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailUiEvent
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailViewModel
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
```

- [ ] **Step 3: Run the suite**

Run: `.\gradlew test`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Slice commit (master, only with explicit approval)**

Same rule as Task 3: no git for the tests agent, and the default is a single reviewed commit at
the end. If slice commits are approved:

```bash
git add core-ui/src/main/java/com/rpla/fakestore/core/ui/model/ProductDetailUi.kt core-ui/src/main/java/com/rpla/fakestore/core/ui/view/testtags/TestTags.kt feature-products/src/main/java/com/rpla/fakestore/feature/products/ui feature-products/src/main/res/values/strings.xml feature-products/src/test/java/com/rpla/fakestore/feature/products/mapper feature-products/src/test/java/com/rpla/fakestore/feature/products/viewmodel
git commit -m "feat(products): add product detail viewmodel and ui model"
```

---

## Task 7: Screen and grid entry point

> **Post-compile correction (applied during execution):** the first version imported Coil
> directly in `ProductDetailScreen.kt` and the build failed (`Unresolved reference 'coil'`),
> because `:core-ui` declares `implementation(libs.coil.compose)`. The image is rendered through
> a new reusable `core-ui/view/ProductImage.kt` component instead, and `ProductDetailScreen` is
> annotated `@OptIn(ExperimentalMaterial3Api::class)` for `TopAppBar`. No build.gradle change
> was needed.

**Agent:** `fakestore-ui`

**Files:**
- Create: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/view/ProductDetailScreen.kt`
- Modify: `feature-products/src/main/java/com/rpla/fakestore/feature/products/ui/view/ProductsList.kt`

- [ ] **Step 1: Create the screen**

```kotlin
package com.rpla.fakestore.feature.products.ui.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.rpla.fakestore.core.ui.model.ProductDetailUi
import com.rpla.fakestore.core.ui.theme.FakeStoreTheme
import com.rpla.fakestore.core.ui.view.LoadingItem
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_CATEGORY
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_DESCRIPTION
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_FAVORITE_ICON
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_IMAGE
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_PRICE
import com.rpla.fakestore.core.ui.view.testtags.TestTags.PRODUCT_DETAIL_TITLE
import com.rpla.fakestore.feature.products.R
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailIntent
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailState
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailUiEvent
import com.rpla.fakestore.feature.products.ui.viewmodel.ProductDetailViewModel

@Composable
fun ProductDetailRoute(
    productId: Int,
    onBack: () -> Unit,
    paddingValues: PaddingValues,
    viewModel: ProductDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val favoriteToggleErrorMessage = stringResource(R.string.favorite_toggle_error)

    LaunchedEffect(productId) {
        viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(productId))
    }

    LaunchedEffect(viewModel, favoriteToggleErrorMessage) {
        viewModel.events.collect { event ->
            when (event) {
                ProductDetailUiEvent.ShowFavoriteToggleError -> snackbarHostState.showSnackbar(favoriteToggleErrorMessage)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ProductDetailScreen(
            state = state,
            paddingValues = paddingValues,
            onBack = onBack,
            onRetry = { viewModel.dispatchIntent(ProductDetailIntent.LoadProduct(productId)) },
            onToggleFavorite = { viewModel.dispatchIntent(ProductDetailIntent.ToggleFavorite) },
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(paddingValues),
        )
    }
}

@Composable
fun ProductDetailScreen(
    state: ProductDetailState,
    paddingValues: PaddingValues,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(paddingValues),
    ) {
        TopAppBar(
            title = { Text(text = stringResource(R.string.product_detail_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )

        when (state) {
            ProductDetailState.InitialState,
            ProductDetailState.LoadingState,
            -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingItem()
                }
            }

            is ProductDetailState.ErrorState -> ProductDetailError(message = state.message, onRetry = onRetry)

            is ProductDetailState.ProductDetailData -> ProductDetailContent(ui = state.ui, onToggleFavorite = onToggleFavorite)
        }
    }
}

@Composable
private fun ProductDetailContent(
    ui: ProductDetailUi,
    onToggleFavorite: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag(PRODUCT_DETAIL),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            SubcomposeAsyncImage(
                model =
                    ImageRequest
                        .Builder(LocalContext.current)
                        .data(ui.imageUrl)
                        .crossfade(true)
                        .build(),
                contentDescription = stringResource(R.string.content_description_product_image),
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .testTag(PRODUCT_DETAIL_IMAGE),
                loading = { LoadingItem() },
                error = {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = ui.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier =
                    Modifier
                        .weight(1f)
                        .testTag(PRODUCT_DETAIL_TITLE),
            )

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag(PRODUCT_DETAIL_FAVORITE_ICON),
            ) {
                Icon(
                    imageVector = if (ui.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.content_description_product_favorite),
                    tint = if (ui.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = ui.price,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag(PRODUCT_DETAIL_PRICE),
            )

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = ui.category,
                    style = MaterialTheme.typography.labelLarge,
                    modifier =
                        Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag(PRODUCT_DETAIL_CATEGORY),
                )
            }
        }

        Text(
            text = stringResource(R.string.product_detail_description_label),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        Text(
            text = ui.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(PRODUCT_DETAIL_DESCRIPTION),
        )
    }
}

@Composable
private fun ProductDetailError(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.product_detail_error),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

private val previewUi =
    ProductDetailUi(
        id = 1,
        title = "Fjallraven - Foldsack No. 1 Backpack, Fits 15 Laptops",
        price = "109.95 €",
        category = "men's clothing",
        description =
            "Your perfect pack for everyday use and walks in the forest. Stash your laptop" +
                " in the padded sleeve, plus plenty of room for essentials.",
        imageUrl = "https://fakestoreapi.com/img/81fPKd-2AYL._AC_SL1500_.jpg",
        isFavorite = false,
    )

@Preview(showBackground = true)
@Composable
private fun Preview_ProductDetail_Loading() {
    FakeStoreTheme {
        ProductDetailScreen(
            state = ProductDetailState.LoadingState,
            paddingValues = PaddingValues(0.dp),
            onBack = {},
            onRetry = {},
            onToggleFavorite = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun Preview_ProductDetail_Content() {
    FakeStoreTheme {
        ProductDetailScreen(
            state = ProductDetailState.ProductDetailData(ui = previewUi),
            paddingValues = PaddingValues(0.dp),
            onBack = {},
            onRetry = {},
            onToggleFavorite = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun Preview_ProductDetail_Error() {
    FakeStoreTheme {
        ProductDetailScreen(
            state = ProductDetailState.ErrorState(message = "NetworkError"),
            paddingValues = PaddingValues(0.dp),
            onBack = {},
            onRetry = {},
            onToggleFavorite = {},
        )
    }
}
```

- [ ] **Step 2: Forward clicks from the grid**

In `ProductsList.kt`, replace `ProductsRoute` and `ProductList` signatures and the `ProductGrid`
call:

```kotlin
@Composable
fun ProductsRoute(
    paddingValues: PaddingValues,
    onProductClick: (Int) -> Unit,
    viewModel: ProductsListViewModel = hiltViewModel(),
) {
    // ... existing state / snackbar / LaunchedEffect code unchanged ...

    ProductList(
        uiState = state,
        paddingValues = paddingValues,
        onRetry = { viewModel.dispatchIntent(ProductListIntent.ProductList) },
        onFavoriteClicked = { id ->
            viewModel.dispatchIntent(ProductListIntent.ToggleFavorite(id))
        },
        onProductClick = onProductClick,
    )
}

@Composable
fun ProductList(
    uiState: ProductListState,
    paddingValues: PaddingValues,
    onRetry: () -> Unit,
    onFavoriteClicked: (Int) -> Unit,
    onProductClick: (Int) -> Unit,
) {
    // ... InitialState / LoadingState / ErrorState branches unchanged ...

    is ProductListState.ProductsListData -> {
        ProductGrid(
            items = uiState.items,
            modifier = Modifier.fillMaxSize(),
            favoriteIconMode = FavoriteIconMode.Toggle,
            onItemClick = onProductClick,
            onFavoriteClick = onFavoriteClicked,
        )
    }
}
```

Update the three previews at the bottom of the file to pass `onProductClick = { _ -> }`.

Do not touch `MainActivity.kt`; the call site is wired in Task 8 by the master agent.

- [ ] **Step 3: Report the structured summary**

---

## Task 8: Navigation wiring

**Agent:** `fakestore-master`

**Files:**
- Modify: `app/src/main/java/com/rpla/fakestore/MainActivity.kt`

- [ ] **Step 1: Add imports**

```kotlin
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.rpla.fakestore.feature.products.ui.view.ProductDetailRoute
```

- [ ] **Step 2: Add the route constants and helper**

Above `private enum class AppDestinations`:

```kotlin
private const val PRODUCT_DETAIL_ROUTE = "products/{productId}"
private const val PRODUCT_ID_ARG = "productId"

private fun productDetailRoute(productId: Int) = "products/$productId"
```

- [ ] **Step 3: Register the destination and wire the callbacks**

Inside `NavHost`, replace the products destination and append the detail destination:

```kotlin
            composable(AppDestinations.PRODUCTS.route) {
                ProductsRoute(
                    paddingValues = innerPadding,
                    onProductClick = { productId ->
                        navController.navigate(productDetailRoute(productId))
                    },
                )
            }
            composable(
                route = PRODUCT_DETAIL_ROUTE,
                arguments = listOf(navArgument(PRODUCT_ID_ARG) { type = NavType.IntType }),
            ) { backStackEntry ->
                val productId = backStackEntry.arguments?.getInt(PRODUCT_ID_ARG)

                if (productId == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    ProductDetailRoute(
                        productId = productId,
                        onBack = { navController.popBackStack() },
                        paddingValues = innerPadding,
                    )
                }
            }
```

- [ ] **Step 4: Compile**

Run: `.\gradlew assembleDebug`
Expected: `BUILD SUCCESSFUL`.

---

## Task 9: Review

**Agent:** `fakestore-review` (read-only)

- [ ] **Step 1: Build and lint**

Run: `.\gradlew assembleDebug`
Run: `.\gradlew lint`

- [ ] **Step 2: Review checklist**

- `app/MainActivity.kt`: `LaunchedEffect` used for the null-argument fallback, no navigation call
  during composition; bottom bar unaffected.
- `ProductDetailViewModel`: no `GlobalScope`, no leak of `_events`, `viewModelScope` only, no
  state mutation from the UI thread.
- `ProductDetailScreen`: no business logic, stateless, previews render, test tags present,
  content descriptions on image and favorite, no double window insets.
- `ProductsList.kt`: `onItemClick` wired, no behavioral change to favorites.
- `ProductsRepositoryImpl`: identical error handling to `getProducts`.
- Style: ktlint/spotless clean, no commented-out code, no TODOs.

- [ ] **Step 3: Report findings**

Severity (`blocking` / `important` / `minor`) with `file:line`. Blocking findings reopen the
owning task.

---

## Task 10: Final validation, diff and commit

**Agent:** `fakestore-master`

- [ ] **Step 1: Formatting**

Run: `.\gradlew spotlessCheck`
If it fails: `.\gradlew spotlessApply`, then `.\gradlew spotlessCheck` again.

- [ ] **Step 2: Full verification**

Run: `.\gradlew :feature-products:test`
Run: `.\gradlew assembleDebug`
Expected: `BUILD SUCCESSFUL` for both.

- [ ] **Step 3: Manual flow (when an emulator/device is available)**

Run: `android run`
Flow: products grid → tap a card → detail shows image/title/price/category/description →
favorite toggles → back returns to the grid with the same scroll position → switch tabs and
return.

- [ ] **Step 4: Present the consolidated diff**

`git status` + `git diff --stat` + the list of files per layer. Wait for explicit approval.

- [ ] **Step 5: Commit**

```bash
git add docs/plans/2026-12-14-product-detail.md docs/designs/2026-12-14-product-detail-design.md
git commit -m "docs(products): add product detail implementation plan and design corrections"

git add app core-ui feature-products
git commit -m "feat(products): add product detail screen with favorite toggle"
```

Only after explicit approval. Explicit paths only (never `git add -A`: it would pick up the CRLF
noise in `ProfileViewModelTest.kt` and the harness `opencode.json`). No push, no merge, no amend.

---

## Self-review notes

- **Spec coverage:** every section of the spec maps to a task — domain (1), data (2), shared UI
  model/mapper/tags/strings (4), ViewModel (5), screen + grid entry (7), navigation (8), tests
  (3, 6), review (9), validation (10).
- **Deviation from the spec:** `ProductDetailAction.ToggleFavorite` is a `data object` (no
  `productId`) because the ViewModel already holds the loaded product; the intent stays
  argument-less. The spec table is updated to match.
- **Type consistency:** `ProductDetailUi`, `GetProductDetailRequest.productId`,
  `getProduct(id: Int)`, `ProductDetailState.ProductDetailData.ui` are used identically in every
  task.
- **Placeholder scan:** no TBD/TODO; every step carries the full code or the exact command.

---

## Post-execution notes (device validation)

Findings and corrections discovered while running Task 10 Step 3 on a device.

- **`android run` must be launched from `app/`.** From the repository root it resolves the Gradle
  project `:` and fails with `variant 'debug' is not an Android application and does not produce an
  installable APK`.
- **Install conflict:** a pre-existing `com.rpla.fakestore` signed with a different key produced
  `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Resolved with `adb uninstall com.rpla.fakestore` (manual
  step; `adb` is outside the master agent allowlist). After that `android run` installs cleanly.
- **Unknown product id:** `GET /products/{id}` answers `200` with an empty body, Moshi fails to
  parse it and the repository surfaces `ErrorResult.GenericError`, so the screen shows `ErrorState`
  with retry. Accepted behaviour, no code change.
- **Tab reselect (fixed, `:app`):** `products/{productId}` is a sibling of `products`, so the detail
  kept `selected == false` for the Products tab and tapping Products did nothing (it re-navigated
  with `saveState` + `restoreState`, restoring the detail). `MainActivity` now maps the detail route
  to the Products tab with `tabRouteOf()`, uses that for `selected`, and on reselect pops back to
  the tab root (`popBackStack(route, inclusive = false)`). Switching tabs keeps the previous
  `popUpTo(start) { saveState }` + `restoreState` behaviour so each tab restores its own stack.
- **Grid scroll lost on return (fixed, `:feature-products` ui):** `ProductsRoute` re-dispatched
  `ProductListIntent.ProductList` on every recomposition entry, `loadProducts()` sets
  `ProductListState.LoadingState` unconditionally, the grid left the composition and the
  `rememberSaveable` `LazyGridState` was already consumed, resetting the scroll to the top. The same
  loss happened when switching tabs, so it predates this feature but becomes visible through the
  detail back navigation. `ProductsRoute` now dispatches only when the state is
  `ProductListState.InitialState`; retry still goes through `onRetry`.
- **Review agent:** `fakestore-review` was switched to `opencode/muse-ember-1.1-free#high` after two
  provider failures (`This model is not available in your country`).
- **Device evidence:** grid with real API data; detail with Coil image, title, price, category chip
  and description; favorite toggle flips optimistically and persists (Favorites lists the item and
  Profile counts it); per-product favorite state; back returns to the grid; reselect returns to the
  grid root. The project has no `androidTest` source set, so this flow remains a manual check.
- **Agent allowlist (harness config, not part of the feature):** `android layout*`,
  `android screen*` and `android input*` were added to the master permissions in `opencode.json` to
  drive the device flow. `opencode.json` must not be included in the feature commits.

### Review triage (Task 9)

`fakestore-review` failed on two provider-side limitations (`subq-savant-1.4-free`: model not
available in your country; `muse-ember-1.1-free` with and without `#high`:
`only "auto" is supported for tool_choice`). A third attempt with `flint-v1.1-free` completed and
returned 11 findings, cross-checked by the master against the code and the device screenshots.

Accepted as follow-ups (no code change in this slice):

- `ProductGrid.kt:32` — `items(items)` without `key`: **fixed** with `items(items, key = { it.id })` so
  the grid keeps item identity across recompositions (e.g. favorite toggles) and avoids
  unnecessary item recomposition.
- `ProductDetailViewModel.kt:70-92` — no guard against a duplicate in-flight load: benign, the
  `productId` is fixed per navigation entry, so concurrent responses write the same product.
- `ProductDetailViewModel.kt:106-118` — revert uses the pre-toggle snapshot: invariant holds, since
  a failed write leaves the database in the previous state.
- `ProductDetailScreen.kt:201-210` — static favorite `contentDescription`; use a state description
  or two strings ("Add to favorites" / "Remove from favorites").
- `ProductDetailScreen.kt:78-84` — `showSnackbar` suspends inside `collect`; same pattern as
  `ProductsList`/`FavoritesList`, event lost if a second one arrives while the first is visible.
- Missing tests for duplicated load, toggle-while-pending and favorite observer cancellation.

Rejected after verification:

- `ProductDetailScreen.kt:130` — `TopAppBar(windowInsets = WindowInsets(0,0,0,0))` is intentional:
  the screen applies the outer `Scaffold` `paddingValues` (which already contains the status bar
  inset, as the outer `Scaffold` has no `topBar`), so zeroing the top bar insets avoids double
  padding. Confirmed on device: the title sits below the status bar with no overlap.
- `tabRouteOf` keeping the Products tab selected on the detail is the agreed behaviour, documented
  in the spec.
- The null-argument `popBackStack()` branch is a defensive guard that cannot trigger with the
  current routes; the preview fixture drift is cosmetic.

