# Favorites → Product Detail — Design

- **Date:** 2026-12-17
- **Status:** implemented — validation passed, reviewed; pending diff approval and local commit
- **Branch:** `feature/favorites-product-detail` (from `develop`)
- **Modules touched:** `feature-favorites` (`ui/view` only), `app` (navigation wiring
  and unit tests), `docs/`, `plan/backlog/`
- **Related:** `docs/designs/2026-12-16-product-detail-module-design.md` (§9 step 2),
  `docs/designs/2026-12-14-product-detail-design.md`,
  `plan/backlog/pending-features.md` ("Detalle desde favoritos")

## 1. Problem

Product Detail lives in `:feature-product-detail` and is currently reachable only from the
Products list. `FavoritesList` renders the shared `ProductGrid` but passes `onItemClick = {}`
(`feature-favorites/.../ui/view/FavoritesList.kt:119`), so tapping a favorite does nothing.

`FavoritesList` cannot import `ProductDetailRoute` or navigate by itself: `:feature-favorites`
must stay independent of `:feature-products` and `:feature-product-detail`, and navigation is
owned by `:app`.

Additionally, the detail destination `products/{productId}` currently maps unconditionally to
the Products tab (`tabRouteOf` in `MainActivity.kt:135`). If Favorites opens that same route,
the bottom bar would highlight Products while the user is looking at a detail opened from
Favorites.

## 2. Decision

1. **`:feature-favorites` stays dependency-free of other features.** `FavoritesRoute` and
   `FavoritesList` gain `onProductClick: (Int) -> Unit`, forwarded to
   `ProductGrid(onItemClick = onProductClick)`. The callback is provided by `:app`, mirroring
   `ProductsRoute`.
2. **Origin-aware detail route in `:app`.** The detail route becomes
   `products/{productId}?from={from}`, where `from` is an optional `String` navigation argument
   defaulting to `"products"`. The destination path stays `products/{productId}`, so product
   loading (`productId`) and the missing-id `popBackStack()` behavior are unchanged.
3. **Origin enum and helpers.** A small pure-Kotlin navigation helpers file in `:app` defines:
   - `ProductDetailOrigin` with `PRODUCTS("products")` and `FAVORITES("favorites")`.
   - `productDetailRoute(productId, origin = ProductDetailOrigin.PRODUCTS)` returning
     `"products/$productId?from=${origin.value}"`.
   - `tabRouteOf(route, origin)`: for the detail route, returns the Favorites tab route when
     `origin == "favorites"`, otherwise Products (including `null`/missing/unknown origins);
     for every other route it returns `route` unchanged.
4. **MainActivity reads the actual `from` argument**, not just the route pattern, when
   computing the selected tab:
   `tabRouteOf(currentDestination?.route, navBackStackEntry?.arguments?.getString(FROM_ARG))`.
   Products navigates with origin `PRODUCTS` (default), Favorites navigates with origin
   `FAVORITES`.
5. **No changes outside UI/navigation/tests.** No ViewModel, intent, domain, data,
   `feature-product-detail` or `feature-products` changes. `feature-favorites` Gradle
   dependencies and the version catalog stay untouched.

## 3. Navigation contract

| Current destination | `from` argument | Highlighted tab |
| --- | --- | --- |
| `products` | — | Products |
| `favorites` | — | Favorites |
| `profile` | — | Profile |
| `products/{productId}?from={from}` | `favorites` | Favorites |
| `products/{productId}?from={from}` | `products` | Products |
| `products/{productId}?from={from}` | missing / `null` | Products |
| `products/{productId}?from={from}` | any unknown value | Products |

Behavior preserved:

- Opening a product from Products navigates to `products/{id}?from=products`; back returns to
  Products; Products tab stays selected.
- Opening a product from Favorites navigates to `products/{id}?from=favorites`; back returns to
  Favorites; Favorites tab stays selected.
- Tapping the already-selected Favorites tab while on a detail opened from Favorites pops back
  to the Favorites tab route (`popBackStack("favorites", inclusive = false)`), as Products does
  today.
- Tapping another tab while on detail uses the existing tab navigation options unchanged.
- Missing `productId` still triggers `popBackStack()`.
- `from` lives in the back stack route, so the highlighted tab survives configuration changes
  and process recreation; if it is absent, Products is highlighted.
- Removing a favorite from the detail screen continues to refresh the Favorites list through
  the existing `ObserveFavoritesUseCase` flow when the user returns.

## 4. Layer details

### 4.1 `:app` (master)

- New `app/src/main/java/com/rpla/fakestore/AppNavigation.kt` (package `com.rpla.fakestore`):
  pure Kotlin, no Compose/Android imports, internal visibility so `app/src/test` can test it:
  - route constants (`PRODUCTS_ROUTE`, `FAVORITES_ROUTE`, `PROFILE_ROUTE`,
    `PRODUCT_DETAIL_ROUTE`, `PRODUCT_ID_ARG`, `FROM_ARG`),
  - `internal enum class ProductDetailOrigin(val value: String)`,
  - `internal fun productDetailRoute(productId: Int, origin: ProductDetailOrigin = PRODUCTS)`,
  - `internal fun tabRouteOf(route: String?, origin: String?): String?`.
- `MainActivity.kt`:
  - Imports the helpers from the same package; `AppDestinations` uses the shared route
    constants.
  - Detail `composable` keeps `navArgument(PRODUCT_ID_ARG) { type = NavType.IntType }` and adds
    `navArgument(FROM_ARG) { type = NavType.StringType; defaultValue = ProductDetailOrigin.PRODUCTS.value }`.
  - Selected tab computes origin from `navBackStackEntry?.arguments?.getString(FROM_ARG)`.
  - `ProductsRoute(onProductClick = { id -> navController.navigate(productDetailRoute(id)) })`.
  - `FavoritesRoute(paddingValues = innerPadding, onProductClick = { id -> navController.navigate(productDetailRoute(id, ProductDetailOrigin.FAVORITES)) })`.

### 4.2 `feature-favorites` UI (`fakestore-ui`)

- `FavoritesRoute(paddingValues, onProductClick, viewModel)` — new required
  `onProductClick: (Int) -> Unit` parameter, forwarded to `FavoritesList`.
- `FavoritesList(uiState, paddingValues, onUnpin, onProductClick)` — new required
  `onProductClick: (Int) -> Unit`; `ProductGrid(onItemClick = onProductClick)`.
- `onUnpin` / `onFavoriteClick` behavior unchanged. No new strings, resources or previews
  required.

### 4.3 Tests (`fakestore-tests`)

New `app/src/test/java/com/rpla/fakestore/AppNavigationTest.kt` using the existing JUnit 5
dependencies in `:app`:

- `productDetailRoute` builds `products/{id}?from=products` by default and
  `products/{id}?from=favorites` with the Favorites origin.
- `tabRouteOf` maps detail route with `favorites` to Favorites, detail with `products`, `null`
  and unknown origins to Products.
- `tabRouteOf` leaves `products`, `favorites`, `profile` and unknown non-detail routes
  unchanged, and returns `null` for a `null` route.

No existing tests are modified.

## 5. Out of scope

- Adding any feature→feature dependency (`feature-favorites` → `feature-product-detail` or
  `feature-products`).
- Passing origin into `ProductDetailRoute` (the detail screen does not need it).
- Deep links, per-origin duplicate detail destinations, or separate back stacks.
- ViewModel/domain/data changes, UI layout changes, or instrumented UI tests.
- The Step 1 strings duplication and other Product Detail review follow-ups in the backlog.

## 6. Risks and assumptions

- Query arguments in Navigation Compose accept default values; `from` is optional and existing
  navigation calls that omit it resolve to `"products"`.
- `currentDestination?.route` returns the route pattern with arguments
  (`products/{productId}?from={from}`); the actual origin comes from the entry arguments.
- Unit testing `:app` runs on the JVM with JUnit 5; keeping the helpers free of Compose/Android
  references avoids Robolectric.
- Unknown or corrupted `from` values fall back to Products; no crash or empty selection.

## 7. Validation

- `.\gradlew test` (all modules, including the new `:app` tests) — **BUILD SUCCESSFUL**
- `.\gradlew spotlessCheck` — **BUILD SUCCESSFUL** (after `:app:spotlessApply` normalized
  CRLF line endings in the new Kotlin files)
- `.\gradlew :app:assembleDebug` — **BUILD SUCCESSFUL**
- `.\gradlew lint` — **BUILD SUCCESSFUL**
- Dependency check: `feature-favorites/build.gradle.kts` unchanged; no `feature.products` or
  `feature.productdetail` imports inside `feature-favorites`.
- Manual sanity flow on emulator (`medium_phone`, Android 16 / API 36, headless) — **passed**:
  - Products → detail keeps Products tab highlighted → back.
  - Favorites → detail keeps Favorites tab highlighted → back.
  - Favorite added in detail appears in Favorites list; favorite removed in detail updates the
    Favorites list on back (“No favorites yet”).
  - No `FATAL EXCEPTION` or `ANR in` entries in logcat; emulator stopped after validation.
