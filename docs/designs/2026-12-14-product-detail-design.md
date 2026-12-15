# Product Detail — Design

- **Date:** 2026-12-14
- **Status:** implemented — merged into `develop` on 2026-12-15 (rebase and merge)
- **Branch:** `feature/product-detail` (from `develop`)
- **Modules touched:** `feature-products`, `core-ui`, `app`

## 1. Problem

`ProductsList` renders `ProductGrid(..., onItemClick = {})`
(`feature-products/.../ui/view/ProductsList.kt:119`), so tapping a product card does nothing.
The app has no screen that shows a product's description, and the only endpoint in
`ProductsService` is `GET products`.

## 2. Scope

Add a product detail screen reachable from the products grid:

- New route `products/{productId}`.
- `GET products/{id}` through the existing repository / use case / ViewModel stack.
- Loading, content and error-with-retry states.
- Favorite toggle that reuses the existing favorites use cases (no new favorites code).
- Back navigation to the grid.

### Out of scope

- Product rating (`rating { rate, count }` is returned by the API but stays unmapped).
- Opening detail from the favorites list.
- Search, category filters, offline policy.
- Instrumented (Compose) UI tests. The project still has no `src/androidTest/`; that is tracked
  in `plan/backlog/pending-features.md`.
- Any change under `core-domain`, `core-model`, `core-data`, `core-network`, `core-database`,
  `core-di`, `core-coroutines`.

## 3. Data flow

```
ProductGrid.onItemClick(id)
  -> navController.navigate("products/$id")
  -> ProductDetailRoute(productId)                 [feature-products/ui/view]
  -> ProductDetailIntent.LoadProduct(productId)    [feature-products/ui/viewmodel]
  -> ProductDetailAction.LoadProduct(productId)
  -> GetProductDetailUseCase(GetProductDetailRequest(productId))   [feature-products/domain]
  -> ProductsRepository.getProduct(id)             [feature-products/domain]
  -> ProductsRepositoryImpl.getProduct(id)         [feature-products/data]
  -> ProductsService.getProduct(id)  ->  GET products/{id}
  -> ProductDto.toModel()  ->  Product             [core-model]
  -> Product.toProductDetailUi(isFavorite)         [feature-products/ui/mapper]
  -> ProductDetailState.ProductDetailData(ui)      [StateFlow]
  -> ProductDetailScreen(state, ...)               [Compose]
```

Favorites are observed in parallel: `ObserveFavoriteIdsUseCase()` emits the set of favorite ids
and overrides `isFavorite` in the rendered state. `ToggleFavoriteUseCase(product)` writes the
favorite and the same flow propagates the change back.

## 4. Layer contracts

### 4.1 Domain — `fakestore-domain`

| File | Change |
|---|---|
| `feature-products/src/main/java/com/rpla/fakestore/feature/products/domain/GetProductDetailRequest.kt` | **new** `class GetProductDetailRequest(val productId: Int)` (mirrors `GetProductListRequest`). |
| `feature-products/.../domain/usecase/GetProductDetailUseCase.kt` | **new** `class GetProductDetailUseCase @Inject constructor(private val productsRepository: ProductsRepository) : BaseUseCase<GetProductDetailRequest, Product>()`, `run(request) = productsRepository.getProduct(request.productId)`. |
| `feature-products/.../domain/repository/ProductsRepository.kt` | **add** `suspend fun getProduct(id: Int): ResultBundle<Product>`. |

Rules: no changes to `core-domain` or `core-model`; `Product` is reused as-is.

### 4.2 Data — `fakestore-data`

| File | Change |
|---|---|
| `feature-products/.../data/remote/ProductsService.kt` | **add** `@GET("products/{id}") suspend fun getProduct(@Path("id") id: Int): ProductDto`. |
| `feature-products/.../data/ProductsRepositoryImpl.kt` | **add** `override suspend fun getProduct(id: Int): ResultBundle<Product>` with the same `try { safeApiCall { ... } } catch (RemoteException) / catch (Throwable)` shape as `getProducts`. |

Reuse `ProductDto.toModel()`; no new DTO, no mapper change. `isFavorite` on the mapped model
stays `false` (existing behavior, see backlog) and is overridden by the ViewModel.

Unknown ids: the API answers **200 with an empty body**, which Moshi cannot deserialize; the
exception is mapped to `ErrorResult.GenericError`. Accepted: the screen shows the generic error
state with retry.

### 4.3 Shared UI model and mapper — `fakestore-ui`

| File | Change |
|---|---|
| `core-ui/.../core/ui/model/ProductDetailUi.kt` | **new** `data class ProductDetailUi(id: Int, title: String, price: String, category: String, description: String, imageUrl: String, isFavorite: Boolean)`. Placement mirrors `UiListItem`, which is already the payload of `ProductListState`. |
| `feature-products/.../ui/mapper/ProductDetailUiMapper.kt` | **new** `fun Product.toProductDetailUi(isFavorite: Boolean): ProductDetailUi`, formatting price with `String.format(Locale.US, "%.2f €", price)` as `toUiListItem` does. |
| `core-ui/.../view/testtags/TestTags.kt` | **add** `PRODUCT_DETAIL`, `PRODUCT_DETAIL_IMAGE`, `PRODUCT_DETAIL_TITLE`, `PRODUCT_DETAIL_PRICE`, `PRODUCT_DETAIL_CATEGORY`, `PRODUCT_DETAIL_DESCRIPTION`, `PRODUCT_DETAIL_FAVORITE_ICON`. |

`ProductDetailUi` must be created before the ViewModel compiles (the ViewModel imports it, the
same way `ProductsListViewModel` imports `toUiListItem`).

### 4.4 ViewModel — `fakestore-viewmodel`

| File | Content |
|---|---|
| `feature-products/.../ui/viewmodel/ProductDetailState.kt` | `InitialState`, `LoadingState`, `ProductDetailData(val ui: ProductDetailUi)`, `ErrorState(val message: String)`. |
| `feature-products/.../ui/viewmodel/ProductDetailIntent.kt` | `LoadProduct(productId: Int)`, `ToggleFavorite`. |
| `feature-products/.../ui/viewmodel/ProductDetailAction.kt` | `LoadProduct(productId: Int)`, `data object ToggleFavorite` (the ViewModel already holds the loaded product, so the action needs no id). |
| `feature-products/.../ui/viewmodel/ProductDetailUiEvent.kt` | `ShowFavoriteToggleError`. |
| `feature-products/.../ui/viewmodel/ProductDetailViewModel.kt` | `@HiltViewModel`, `BaseViewModel<ProductDetailIntent, ProductDetailAction, ProductDetailState>`. |

`ProductDetailViewModel` injects `GetProductDetailUseCase`, `ObserveFavoriteIdsUseCase`,
`ToggleFavoriteUseCase` and `@IODispatcher CoroutineDispatcher`. Behavior, following
`ProductsListViewModel`:

- `LoadProduct` sets `LoadingState`, calls the use case on the IO dispatcher, then
  `ProductDetailData(ui)` on success or `ErrorState(result.error ?: "Unknown error")` otherwise.
  The loaded `Product` is cached for toggles.
- `ObserveFavoriteIdsUseCase` is collected once (`collectLatest`), updating the cached
  `favoriteIds` and re-rendering `isFavorite` in the current state.
- `ToggleFavorite` applies an optimistic `isFavorite` flip, calls `ToggleFavoriteUseCase` on the
  IO dispatcher, and on failure reverts the flag and emits `ShowFavoriteToggleError`. A pending
  toggle set prevents double taps from racing, exactly like the list ViewModel.
- `events: SharedFlow<ProductDetailUiEvent>` exposed as immutable.

The `productId` is **not** read from `SavedStateHandle`; the route dispatches
`LoadProduct(productId)`, matching how `ProductsRoute` dispatches `ProductListIntent.ProductList`.

### 4.5 Screen — `fakestore-ui`

`feature-products/.../ui/view/ProductDetailScreen.kt`:

```kotlin
@Composable
fun ProductDetailRoute(
    productId: Int,
    onBack: () -> Unit,
    paddingValues: PaddingValues,
    viewModel: ProductDetailViewModel = hiltViewModel(),
)

@Composable
fun ProductDetailScreen(
    state: ProductDetailState,
    paddingValues: PaddingValues,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
)
```

- Route: `collectAsStateWithLifecycle`, `LaunchedEffect(productId) { dispatch(LoadProduct) }`,
  snackbar host for `ShowFavoriteToggleError` (reuses `R.string.favorite_toggle_error`), same
  `Box` + `SnackbarHost` shape as `ProductsRoute`.
- Screen: stateless `Column` with a `TopAppBar` (back arrow, title from strings) followed by a
  `Modifier.verticalScroll` content area, so long descriptions do not clip. No nested `Scaffold`:
  the outer `MainActivity` `Scaffold` already owns the bottom bar and window insets, so the
  `TopAppBar` must not apply them a second time.
- Content: large `ProductImage` (new reusable component in `core-ui/view` that wraps Coil
  `SubcomposeAsyncImage` with crossfade and loading/error placeholders), title, favorite
  `IconButton`, price, category chip, description. The screen must not import Coil directly:
  `:core-ui` declares it as `implementation`, not `api`.
- Preview functions for loading, content and error, following `ProductsList.kt`.
- Accessibility: `contentDescription` for image and favorite, ≥48 dp touch target, dynamic type
  via `MaterialTheme.typography`.
- New strings in `feature-products/src/main/res/values/strings.xml`:
  `action_back`, `product_detail_title`, `content_description_product_image`,
  `product_detail_price_label`, `product_detail_category_label`,
  `product_detail_description_label`. Existing `action_retry` and `favorite_toggle_error` are
  reused.

### 4.6 Grid entry point — `fakestore-ui`

`feature-products/.../ui/view/ProductsList.kt`: add `onProductClick: (Int) -> Unit` to
`ProductsRoute` and `ProductList` and forward it to `ProductGrid(onItemClick = onProductClick)`.
Previews pass `{}`. This replaces the current empty lambda at line 119.

## 5. Navigation wiring — master agent (`app`)

`app/src/main/java/com/rpla/fakestore/MainActivity.kt`:

- `private const val PRODUCT_DETAIL_ROUTE = "products/{productId}"`,
  `private const val PRODUCT_ID_ARG = "productId"`, plus
  `private fun productDetailRoute(id: Int) = "products/$id"`. `AppDestinations` keeps covering
  only the three tab routes.
- Register:
  `composable(PRODUCT_DETAIL_ROUTE, arguments = listOf(navArgument(PRODUCT_ID_ARG) { type = NavType.IntType })) { entry -> ... }`.
  Read the id with `entry.arguments?.getInt(PRODUCT_ID_ARG)`; if null, `popBackStack()` instead of
  rendering.
- Pass `onProductClick = { id -> navController.navigate(productDetailRoute(id)) }` to
  `ProductsRoute`; pass `onBack = { navController.popBackStack() }` to `ProductDetailRoute`.
- The `NavigationBar` stays visible on the detail screen: `AppDestinations` keeps covering only
  the three tabs, and no `Scaffold` restructuring is needed.
- Because `products/{productId}` is a sibling of `products`, the detail destination is mapped back
  to the Products tab with `tabRouteOf()`: the tab stays highlighted while the detail is open, and
  tapping the already-selected tab pops the nested stack back to that tab's root
  (`popBackStack(route, inclusive = false)`). Switching to another tab keeps the existing
  `popUpTo(start) { saveState }` + `restoreState` behaviour, so each tab restores its own stack
  (returning to Products reopens the detail).
- Returning to the grid must not reset its scroll. `ProductsRoute` only dispatches
  `ProductListIntent.ProductList` while the state is `ProductListState.InitialState`; otherwise the
  unconditional `LoadingState` would dispose the grid and drop the `LazyGridState` scroll position
  (this also affected tab switches before the feature).

No DI changes: `ProductsService` is already provided in `ProductsModule`, the new use case and
the new ViewModel are constructor-injected with `@Inject` / `@HiltViewModel`.

## 6. Error handling and edge cases

| Case | Behavior |
|---|---|
| Network error loading detail | `ErrorState(message)` + Retry button that re-dispatches `LoadProduct`. |
| Unknown/removed id | Empty body → `GenericError` → generic error state. No dedicated "not found" copy. |
| Favorite write fails | Optimistic flip reverts and `ShowFavoriteToggleError` shows a snackbar. |
| Double tap on favorite | Ignored while a toggle for that id is pending. |
| Rotation / process death | ViewModel dies with the destination; `LaunchedEffect(productId)` re-dispatches `LoadProduct` on recreation. |
| Missing nav argument | `popBackStack()`; no empty screen. |

## 7. Testing

Unit tests only (JUnit 5 + MockK + kotest, matching the existing suites):

| Test | Location | Cases |
|---|---|---|
| `GetProductDetailUseCaseTest` | `feature-products/src/test/.../usecase/` | data returned unchanged; error returned unchanged; repository called once with the request id. |
| `ProductsRepositoryImplTest` (extend) | `feature-products/src/test/.../data/` | `getProduct` success maps DTO → `Product`; `RemoteException` (404) → `ClientError`; unknown host → `NetworkError`. |
| `ProductDetailViewModelTest` | `feature-products/src/test/.../viewmodel/` | load success → `ProductDetailData`; load error → `ErrorState`; favorite ids override `isFavorite`; toggle success keeps the flip; toggle failure reverts and emits `ShowFavoriteToggleError`. |
| `ProductDetailUiMapperTest` | `feature-products/src/test/.../mapper/` | price formatting, favorite override, field mapping. |

Fixtures: reuse `feature-products/.../fixtures/ProductFixtures.kt`.

## 8. Execution order and agent assignment

| Step | Agent | Deliverable |
|---|---|---|
| 1 | `fakestore-domain` | `GetProductDetailRequest`, `GetProductDetailUseCase`, repository contract method. |
| 2 | `fakestore-data` | service method + repository implementation. |
| 3 | `fakestore-ui` | `ProductDetailUi`, `TestTags`, mapper, strings. |
| 4 | `fakestore-viewmodel` | state/intent/action/event + ViewModel. |
| 5 | `fakestore-ui` | `ProductDetailScreen`, `ProductsList` click forwarding. |
| 6 | master | `app` navigation wiring. |
| 7 | `fakestore-tests` | the four test classes above. |
| 8 | `fakestore-review` | read-only review + `assembleDebug` / `lint`. |
| 9 | master | consolidated diff for approval, then local commit. |

Steps 1–2 and 3–4 are sequential because each depends on the previous contract. Steps 6 and 7
can run in parallel once the UI exists.

## 9. Validation

- `.\gradlew :feature-products:test`
- `.\gradlew :app:assembleDebug`
- `.\gradlew lint` (review agent)
- Manual flow on emulator (`android run`): grid → tap card → detail → back → tab switch.

## 10. Risks and assumptions

- **`ProductDetailUi` in `core-ui`** adds a shared model for a single feature. Assumed acceptable
  because `UiListItem` already lives there; the alternative (exposing the domain `Product` in the
  state) would skip the mapper and break the existing presentation pattern.
- **Bottom bar visible on detail** is accepted for this iteration; hiding it would require
  restructuring the single `Scaffold` in `MainActivity`.
- **No "not found" state**: the API cannot distinguish it from a bad payload.
- **Stale `isFavorite` mapping** in `ProductMappers.kt:14` is left untouched; the ViewModel
  override is the single source of truth in the UI.

## 11. Branch and commits

- `feature/product-detail` created from `develop`.
- Expected commits: `feat(products): add product detail domain and data`, `feat(products): add
  product detail viewmodel and screen`, `feat(app): navigate to product detail`,
  `test(products): cover product detail flow`, `docs(design): add product detail design`.
- Local only: no push, no merge, no amend without explicit approval.
