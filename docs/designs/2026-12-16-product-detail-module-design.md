# Product Detail Module Extraction — Design

- **Date:** 2026-12-16
- **Status:** implemented on branch `core/product-detail-module` — pending test/assemble/lint re-run and local commit approval
- **Branch:** `core/product-detail-module` (from `develop`)
- **Modules touched:** `feature-product-detail` (new), `feature-products`, `app`,
  `settings.gradle.kts`
- **Related:** `docs/designs/2026-12-14-product-detail-design.md`,
  `plan/backlog/pending-features.md` ("Detalle desde favoritos")

## 1. Problem

Product Detail was delivered inside `:feature-products` (all layers): domain
(`GetProductDetailRequest`, `GetProductDetailUseCase`, `getProduct` on `ProductsRepository`),
data (`ProductsService.getProduct`, `ProductsRepositoryImpl.getProduct`), ViewModel, screen,
strings and tests.

Leaving it in `:feature-products` would make `:feature-favorites` depend on `:feature-products`
just to open the detail screen, dragging in the list screen, its domain and data. That is a
feature→feature coupling in the wrong direction.

Putting the detail screen in `:core-ui` was considered and rejected: `:core-ui` is a UI kit
(theme, `ProductGrid`, `ProductItem`, `ProductImage`, `TestTags`, `BaseViewModel`,
`UiListItem`) with no Hilt, navigation, resources or domain. Product detail is a flow with
ViewModel, state, use case, repository and strings; what is shared between entry points is the
nav destination, not the composable.

## 2. Decision

1. Extract Product Detail into its own vertical-slice module: **`:feature-product-detail`**.
   `:feature-products` and `:feature-favorites` (in step 2) only import its public entry point
   (`ProductDetailRoute`); neither depends on the other.
2. **Only detail logic moves.** Product Detail owns its full vertical slice inside
   `:feature-product-detail`: domain contract/use case, data service/DTO/mapper/repository
   implementation and its own Hilt module. Nothing product-specific is added to `core-*`.
   Any feature depending on `feature-product-detail` only gets `ProductDetailRoute`; it cannot
   call the products API directly.
3. `:feature-products` keeps the list logic exclusive to its own feature and shrinks:
   - `ProductsRepository` keeps only `getProducts()` (the `getProduct(id)` method moves out
     with the detail flow).
   - `ProductsService` keeps only `getProducts()`; `ProductDto`, `ProductMappers`,
     `ProductsRepositoryImpl` and `ProductsModule` stay in `:feature-products`.
4. `core-*` stays infra-only (shared models/entities, favorites use cases, Retrofit setup,
   `safeApiCall`, `ErrorMapper`, DI for infra). No `ProductsRepository`, `ProductsService`,
   `ProductDto` or mapper in core.
5. Keep `ProductDetailUi` and the product-detail `TestTags` in `core-ui`: they are pure UI data
   holders / constants already used by the shared presentation pattern, and moving them adds no
   architectural value (`core-ui` does not depend on feature modules).
6. Keep navigation ownership in `:app`. Step 1 changes only the import of `ProductDetailRoute`;
   the route `products/{productId}`, tab highlighting and back behaviour stay identical.
7. Two-step delivery:
   - **Step 1 (this design):** behavior-preserving refactor/extraction.
   - **Step 2 (separate branch `feature/favorites-product-detail`):** wire `FavoritesList` to
     the detail destination and decide origin-aware tab highlighting.

## 3. Target structure

```
feature-product-detail/                          (new module)
  build.gradle.kts                               (depends on core-network, no feature deps)
  src/main/AndroidManifest.xml
  src/main/res/values/strings.xml                (detail strings)
  src/main/java/com/rpla/fakestore/feature/productdetail/
    domain/repository/ProductDetailRepository.kt (getProduct(id) only)
    domain/GetProductDetailRequest.kt
    domain/usecase/GetProductDetailUseCase.kt
    data/ProductDetailRepositoryImpl.kt
    data/mapper/ProductDetailMappers.kt
    data/remote/ProductDetailService.kt
    data/remote/dto/ProductDetailDto.kt
    di/ProductDetailModule.kt                    (service provider + repository binding)
    ui/mapper/ProductDetailUiMapper.kt
    ui/viewmodel/ProductDetailState.kt
    ui/viewmodel/ProductDetailIntent.kt
    ui/viewmodel/ProductDetailAction.kt
    ui/viewmodel/ProductDetailUiEvent.kt
    ui/viewmodel/ProductDetailViewModel.kt
    ui/view/ProductDetailScreen.kt
  src/test/java/com/rpla/fakestore/feature/productdetail/
    data/ProductDetailRepositoryImplTest.kt
    fixtures/ProductDetailDtoFixtures.kt
    fixtures/ProductFixtures.kt
    mapper/ProductDetailUiMapperTest.kt
    usecase/GetProductDetailUseCaseTest.kt
    viewmodel/ProductDetailViewModelTest.kt

feature-products/                                 (list only)
  domain/repository/ProductsRepository.kt        (getProducts() only)
  domain/GetProductListRequest.kt
  domain/usecase/GetProductsListUseCase.kt
  data/ProductsRepositoryImpl.kt                 (getProducts() only)
  data/mapper/ProductMappers.kt
  data/remote/ProductsService.kt                 (getProducts() only)
  data/remote/dto/ProductDto.kt
  di/ProductsModule.kt
  ui/view/ProductsList.kt
  ui/viewmodel/ProductList*.kt, ProductsListViewModel.kt
  ui/mapper/ProductUiMapper.kt
  res/values/strings.xml                          (action_retry, favorite_toggle_error)
  src/test/...                                    (list repo/usecase/viewmodel/mapper tests,
                                                   fixtures + ErrorMapperTest)

app/
  src/main/java/com/rpla/fakestore/MainActivity.kt  (import ProductDetailRoute only)
  build.gradle.kts                                   (+ :feature-product-detail)
settings.gradle.kts                                  (+ :feature-product-detail)
```

`core-domain`, `core-data`, `core-network` and `core-di` are unchanged on this branch (no
products-specific contract, repository, service, DTO, mapper or binding added).

## 4. Dependency rule

```
feature-products ──► core-ui, core-model, core-domain, core-network, core-coroutines
feature-favorites ──► core-ui, core-model, core-domain, core-coroutines
feature-product-detail ──► core-ui, core-model, core-domain, core-network, core-coroutines
app ──► feature-products, feature-favorites, feature-profile, feature-product-detail, core-*
```

- `feature-product-detail` exposes only `ProductDetailRoute` (and its screen/state for previews);
  consumers do not import its domain/data/viewmodel.
- `feature-product-detail` does not depend on `feature-products` or `feature-favorites`, and
  vice versa.
- Each feature owns its own Retrofit service, DTO, mapper and repository; `core-network` only
  provides shared networking infrastructure (Retrofit/Moshi deps, `safeApiCall`, exceptions,
  `ErrorMapper`).
- No new library versions or dependencies (version catalog untouched).

## 5. Layer details

### 5.1 Feature-product-detail domain/data
- `ProductDetailRepository` (`com.rpla.fakestore.feature.productdetail.domain.repository`) only
  exposes `getProduct(id): ResultBundle<Product>`.
- `GetProductDetailUseCase` injects `ProductDetailRepository`.
- `ProductDetailService` (`GET products/{id}`), `ProductDetailDto`, `ProductDetailMappers`
  (`ProductDetailDto.toModel()`, `isFavorite = false` placeholder) and
  `ProductDetailRepositoryImpl` live under `feature.productdetail.data` and preserve the
  original error handling (`safeApiCall`, `RemoteException`, `ErrorMapper`).
- `ProductDetailModule` provides the service from `Retrofit` and binds the repository
  implementation; Hilt aggregates it from `:app`, so no changes in `core-di`.

### 5.2 Feature-products
- Keeps list flow intact. `ProductsRepository`, `ProductsService`, `ProductsRepositoryImpl`
  drop the `getProduct(id)` method (kept only where the detail flow needs it).
- `ProductsModule` stays in `:feature-products`; `:feature-products` keeps its
  `:core-network` dependency.
- List use case and tests keep their original imports.

### 5.3 ViewModel (`fakestore-viewmodel`)
- The five files move to `com.rpla.fakestore.feature.productdetail.ui.viewmodel` with updated
  imports only. No state/behaviour change. `ProductDetailUi` import stays
  `com.rpla.fakestore.core.ui.model.ProductDetailUi`.

### 5.4 UI and resources (`fakestore-ui`)
- `ProductDetailScreen.kt` moves to `com.rpla.fakestore.feature.productdetail.ui.view`; its `R`
  import becomes `com.rpla.fakestore.feature.productdetail.R`.
- `ProductDetailUiMapper.kt` moves to `...feature.productdetail.ui.mapper`; imports
  `core-ui` `ProductDetailUi`.
- `feature-product-detail/src/main/res/values/strings.xml` gets:
  `action_back`, `action_retry`, `favorite_toggle_error`, `product_detail_title`,
  `product_detail_description_label`, `product_detail_error`,
  `content_description_product_image`, `content_description_product_favorite`.
- `feature-products/src/main/res/values/strings.xml` keeps only `action_retry` and
  `favorite_toggle_error` (used by `ProductsList`).

### 5.5 Tests (`fakestore-tests`)
- Moved to `feature-product-detail` with unchanged assertions:
  `GetProductDetailUseCaseTest`, `ProductDetailUiMapperTest`, `ProductDetailViewModelTest`,
  the 3 detail repository tests (`ProductDetailRepositoryImplTest` + `ProductDetailDtoFixtures`),
  and a duplicated `ProductFixtures` fixture.
- Stay in `feature-products`: `ProductsListViewModelTest`, `GetProductsListUseCaseTest`,
  `ProductUiMapperTest`, `ProductsRepositoryImplTest` (4 list tests), `ProductDtoFixtures`,
  `ErrorMapperTest` and `ProductFixtures`.

## 6. Out of scope

- Wiring `FavoritesList` to Product Detail (step 2).
- Origin-aware tab highlighting on the detail route (decide in step 2).
- Any behavior change or bug fix in Product Detail (review follow-ups in backlog stay open).
- Moving `ProductDetailUi` / detail `TestTags` out of `core-ui`.
- Instrumented UI tests.

## 7. Risks and assumptions

- **Tooling constraint (resolved):** the agent permission model has no delete tool; the user
  approved adding `git rm *` to `fakestore-master` in `opencode.json`.
- **DTO/mapping duplication:** list and detail each have their own `ProductDto`/`ProductDetailDto`
  and mapper. This is intentional: it keeps product-specific API surface isolated per feature
  while both features use the same API. A shared `core-*` product model would reopen the
  cross-feature API exposure this design avoids.
- **Tests must stay green** with no assertion changes; the refactor is behavior-preserving.
- `:app` still wires navigation; features only expose their route entry point.

## 8. Validation

- `.\gradlew test` (all modules)
- `.\gradlew :app:assembleDebug`
- `.\gradlew lint`
- Manual sanity flow on emulator: grid → detail → back → favorites tab.
- Dependency/structure check: `core-*` contains no products repository/service/DTO; both
  `feature-products` and `feature-product-detail` own their respective API layer;
  `:feature-product-detail` depends only on `core-*`; `:app` depends on the new module.

## 9. Step 2 outline (not part of this branch)

- Add `onProductClick: (Int) -> Unit` to `FavoritesRoute` / `FavoritesList`, forward to
  `ProductGrid.onItemClick`.
- Wire in `MainActivity`: navigate to the detail destination; decide whether to use an
  origin-aware route (e.g. `favorites/{productId}`) so the Favorites tab stays highlighted and
  each tab keeps its own stack, or keep `products/{productId}` for simplicity.
- Update `plan/backlog/pending-features.md` once both steps are merged.
