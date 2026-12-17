# Favorites → Product Detail — Implementation Plan

> **For agentic workers:** Use `mobiai-mobile-executing-plans-with-subagents` (recommended) or
> `mobiai-mobile-executing-plans` to implement this plan task-by-task. Steps use checkbox
> syntax for tracking.

**Goal:** Open Product Detail from the Favorites list while keeping Favorites highlighted in the
bottom bar, without adding any feature→feature dependency.

**Architecture:** `:feature-favorites` exposes an `onProductClick` callback only. `:app` owns
navigation: it builds the detail route with an optional `from` origin argument
(`products/{productId}?from={from}`) and resolves the selected tab from that argument. Product
Detail, ViewModels, domain, data and Gradle dependencies are untouched.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Navigation Compose, Hilt, JUnit 5.

**Platform:** Android

**Spec:** `docs/designs/2026-12-17-favorites-product-detail-design.md`

**Status:** implemented — validation passed, reviewed; pending diff approval and local commit

---

## Operational notes for agents

- Run every command from the repository root. Shell permissions are literal: **one command per
  call**, no `;`, `&&`, `|`, or PowerShell conditionals.
- Agent write scopes: ui (`feature-*/ui/view/*`, `feature-*/ui/mapper/*`, `core-ui/*`,
  `*/src/main/res/*`), tests (`*/src/test/*`, `*/src/androidTest/*`). Master owns `app/*`,
  `core-di/*`, `feature-*/di/*`, Gradle files and docs/plans.
- Master shell allowlist covers `git status/diff/log/switch/add/commit` and `.\gradlew*`.
- No dependency/version changes, no unrelated refactors, no changes to Product Detail,
  ViewModels, domain or data.

---

## Task 0: Work branch

- [x] `git switch -C feature/favorites-product-detail develop`
- [x] Verify `git branch --show-current` → `feature/favorites-product-detail`.

---

## Task 1: `:app` navigation helpers tests (TDD first)

**Agent:** `fakestore-tests`

File: `app/src/test/java/com/rpla/fakestore/AppNavigationTest.kt` (JUnit 5; `:app` already has
`junit5.api` + engine/launcher configured with `useJUnitPlatform()`).

Test cases:

- [x] `productDetailRoute` with default/`PRODUCTS` origin → `products/7?from=products`.
- [x] `productDetailRoute` with `FAVORITES` origin → `products/7?from=favorites`.
- [x] `tabRouteOf(PRODUCT_DETAIL_ROUTE, "favorites")` → `"favorites"`.
- [x] `tabRouteOf(PRODUCT_DETAIL_ROUTE, "products")` → `"products"`.
- [x] `tabRouteOf(PRODUCT_DETAIL_ROUTE, null)` → `"products"`.
- [x] `tabRouteOf(PRODUCT_DETAIL_ROUTE, "unknown")` → `"products"`.
- [x] `tabRouteOf` leaves `"products"`, `"favorites"`, `"profile"` and an arbitrary non-detail
  route unchanged.
- [x] `tabRouteOf(null, null)` → `null`.
- [x] Red step note: the test subagent could not run Gradle (shell denied), so the helpers were
  added before the first master-run `.\gradlew test`; all tests passed there.

---

## Task 2: `:app` navigation helpers and MainActivity wiring

**Agent:** `fakestore-master`

- [x] Create `app/src/main/java/com/rpla/fakestore/AppNavigation.kt` (package
  `com.rpla.fakestore`, pure Kotlin, no Compose/Android imports):
  - `internal const val PRODUCTS_ROUTE = "products"`, `FAVORITES_ROUTE = "favorites"`,
    `PROFILE_ROUTE = "profile"`.
  - `internal const val PRODUCT_DETAIL_ROUTE = "products/{productId}?from={from}"`,
    `internal const val PRODUCT_ID_ARG = "productId"`, `internal const val FROM_ARG = "from"`.
  - `internal enum class ProductDetailOrigin(val value: String) { PRODUCTS(PRODUCTS_ROUTE), FAVORITES(FAVORITES_ROUTE) }`.
  - `internal fun productDetailRoute(productId: Int, origin: ProductDetailOrigin = ProductDetailOrigin.PRODUCTS): String = "products/$productId?from=${origin.value}"`.
  - `internal fun tabRouteOf(route: String?, origin: String?): String? = if (route == PRODUCT_DETAIL_ROUTE) { if (origin == FAVORITES_ROUTE) FAVORITES_ROUTE else PRODUCTS_ROUTE } else { route }`.
- [x] Update `app/src/main/java/com/rpla/fakestore/MainActivity.kt`:
  - Remove the private route constants/helpers now in `AppNavigation.kt`.
  - `AppDestinations` uses `PRODUCTS_ROUTE`, `FAVORITES_ROUTE`, `PROFILE_ROUTE`.
  - `val currentTabRoute = tabRouteOf(currentDestination?.route, navBackStackEntry?.arguments?.getString(FROM_ARG))`.
  - Detail composable arguments: `navArgument(PRODUCT_ID_ARG) { type = NavType.IntType }` and
    `navArgument(FROM_ARG) { type = NavType.StringType; defaultValue = ProductDetailOrigin.PRODUCTS.value }`.
    Keep the `productId == null` → `popBackStack()` guard and `ProductDetailRoute` call unchanged.
  - Products: `navController.navigate(productDetailRoute(productId))` (default `PRODUCTS`).
  - Favorites: `FavoritesRoute(paddingValues = innerPadding, onProductClick = { productId -> navController.navigate(productDetailRoute(productId, ProductDetailOrigin.FAVORITES)) })`.
- [x] Run `.\gradlew :app:testDebugUnitTest` (via `.\gradlew test`) → Task 1 tests green.

---

## Task 3: `feature-favorites` click callback

**Agent:** `fakestore-ui`

File: `feature-favorites/src/main/java/com/rpla/fakestore/feature/favorites/ui/view/FavoritesList.kt`

- [x] `FavoritesRoute` adds required `onProductClick: (Int) -> Unit` (after `paddingValues`,
  before defaulted `viewModel`) and passes it to `FavoritesList`.
- [x] `FavoritesList` adds required `onProductClick: (Int) -> Unit`; `ProductGrid` uses
  `onItemClick = onProductClick` instead of `{}`.
- [x] Keep `onUnpin` / `onFavoriteClick` unchanged; no resources or dependency changes.
- [x] Verify no `feature.products` or `feature.productdetail` import in `feature-favorites`.

---

## Task 4: Verification

**Agent:** `fakestore-master`

- [x] `.\gradlew test` — BUILD SUCCESSFUL
- [x] `.\gradlew spotlessCheck` — BUILD SUCCESSFUL (after `:app:spotlessApply`)
- [x] `.\gradlew :app:assembleDebug` — BUILD SUCCESSFUL
- [x] `.\gradlew lint` — BUILD SUCCESSFUL
- [x] Dependency check: `feature-favorites/build.gradle.kts` unchanged; no feature→feature
  dependency added; `core-*` unchanged.
- [x] Device/emulator flow: **passed** on `medium_phone` (Android 16 / API 36, headless) —
  Products → detail (Products tab highlighted) → back; favorite → Favorites → detail (Favorites
  tab highlighted) → back; remove favorite in detail → back → list updated (“No favorites yet”);
  no `FATAL EXCEPTION`/`ANR in` entries in logcat; emulator stopped after validation.

---

## Task 5: Review

**Agent:** `fakestore-review`

- [x] Review the diff read-only for leaks, style, performance, security, and navigation
  regressions (origin fallback, tab reselect/back behavior, missing productId).
- [x] Resolve any blocking/important findings and re-run affected validation.
  - No blocking/important findings.
  - Triage (minor, no code change): reviewer flagged the empty-favorites branch in
    `FavoritesList.kt` — pre-existing code, not added by this change; `assertEquals(null, …)`
    style nit in test; route string literal vs constants nit. All acceptable for this scope.

---

## Task 6: Docs, backlog and local commit

**Agent:** `fakestore-master`

- [x] Update `docs/designs/2026-12-17-favorites-product-detail-design.md` and this plan status
  with validation/review results.
- [x] Update `plan/backlog/pending-features.md`: move "Detalle desde favoritos" out of
  Pendientes into En curso (branch pending review/merge), referencing design/plan.
- [ ] Present consolidated diff for user approval.
- [ ] Only with explicit approval, commit locally using Conventional Commits, proposed split:
  - `feat(favorites): open product detail from favorites list`
    (`feature-favorites/.../FavoritesList.kt`, `app/.../AppNavigation.kt`,
    `app/.../MainActivity.kt`, `app/src/test/.../AppNavigationTest.kt`)
  - `docs(favorites): document favorites product detail wiring`
    (`docs/designs/...`, `docs/plans/...`, `plan/backlog/pending-features.md`)
- [ ] No push, merge, amend, or force push.
