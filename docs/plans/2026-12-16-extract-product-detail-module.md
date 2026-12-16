# Extract Product Detail Module — Implementation Plan

> **For agentic workers:** Use `mobiai-mobile-executing-plans-with-subagents` (recommended) or
> `mobiai-mobile-executing-plans` to implement this plan task-by-task. Steps use checkbox syntax
> for tracking.

**Goal:** Extract Product Detail from `:feature-products` into its own `:feature-product-detail`
vertical-slice module with **no behavior change**, moving **only detail logic** and keeping the
products list API exclusive to `:feature-products`.

**Architecture:** `:feature-product-detail` owns its full vertical slice (domain contract, use
case, Retrofit service, DTO, mapper, repository implementation, Hilt module, ViewModel, screen,
strings, tests). `:feature-products` keeps only list logic and its own service/DTO/repository for
`GET products`. `core-*` stays infra-only (no product repository/service/DTO/mapper/binding).
`:app` keeps navigation wiring and only changes the `ProductDetailRoute` import.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Navigation Compose, Hilt, Retrofit + Moshi,
JUnit 5 + MockK + kotest.

**Platform:** Android

**Spec:** `docs/designs/2026-12-16-product-detail-module-design.md`

**Status:** executed (corrected design) — pending final validation re-run and local commit approval

> **Correction note:** the first execution moved `ProductsRepository`, `ProductsService`,
> `ProductDto`, `ProductsRepositoryImpl`, `ProductMappers` and their tests/bindings to
> `core-domain`/`core-network`/`core-data`/`core-di`. That exposed `getProducts()` to every
> feature (e.g. favorites could call the product list API directly), so it was reverted. The
> current state follows this plan: product logic lives in its own feature module, and `core-*`
> has no products-specific code.

---

## Operational notes for agents

- Run every command from the repository root. Shell permissions are literal: **one command per
  call**, no `;`, `&&`, `|`, or PowerShell conditionals.
- Agent write scopes: domain (`core-domain/*`, `feature-*/domain/*`), data (`core-data/*`,
  `core-network/*`, `feature-*/data/*`), viewmodel (`feature-*/ui/viewmodel/*`), ui
  (`feature-*/ui/view/*`, `feature-*/ui/mapper/*`, `core-ui/*`, `*/src/main/res/*`), tests
  (`*/src/test/*`). Master owns `settings.gradle.kts`, `build.gradle.kts` files, `core-di/*`,
  `feature-*/di/*`, `app/*`, and file removals.
- File removals use `git rm` (allowed in master allowlist with user approval).
- No assertion changes, no version upgrades, no unrelated refactors.

---

## Task 0: Work branch

- [x] `git checkout -b core/product-detail-module develop`
- [x] Verify `git branch --show-current` → `core/product-detail-module`.

---

## Task 1: Module scaffolding and Gradle wiring

**Agent:** `fakestore-master`

- [x] Add `include(":feature-product-detail")` to `settings.gradle.kts`.
- [x] Create `feature-product-detail/build.gradle.kts` mirroring `feature-products` with:
  - `namespace = "com.rpla.fakestore.feature.productdetail"`
  - dependency `implementation(project(":core-network"))` (for Retrofit service/DTO and
    `safeApiCall`/`ErrorMapper`), plus `core-ui`, `core-model`, `core-domain`,
    `core-coroutines`, same Compose/Hilt/coroutines/test deps.
- [x] Create empty `feature-product-detail/src/main/AndroidManifest.xml`.
- [x] Add `implementation(project(":feature-product-detail"))` to `app/build.gradle.kts`.
- [x] `feature-products/build.gradle.kts` keeps `implementation(project(":core-network"))`.
- [x] `core-data/build.gradle.kts`, `core-network/build.gradle.kts` and `core-di` remain
  unchanged.

---

## Task 2: `feature-product-detail` domain + data + DI

**Agents:** `fakestore-domain` (domain), `fakestore-data` (data), `fakestore-master` (DI)

**Domain:**
- [x] `feature-product-detail/.../domain/repository/ProductDetailRepository.kt`: `getProduct(id)`
  only.
- [x] `.../domain/GetProductDetailRequest.kt` (moved from `feature-products`).
- [x] `.../domain/usecase/GetProductDetailUseCase.kt` injecting `ProductDetailRepository`.

**Data (detail only):**
- [x] `.../data/remote/ProductDetailService.kt`: `@GET("products/{id}")`.
- [x] `.../data/remote/dto/ProductDetailDto.kt`: same JSON fields as the old `ProductDto`.
- [x] `.../data/mapper/ProductDetailMappers.kt`: `ProductDetailDto.toModel()` with
  `isFavorite = false` placeholder.
- [x] `.../data/ProductDetailRepositoryImpl.kt`: same error handling as before (`safeApiCall`,
  `RemoteException`, `ErrorMapper`).

**DI:**
- [x] `.../di/ProductDetailModule.kt`: provides `ProductDetailService` from `Retrofit` and binds
  `ProductDetailRepositoryImpl` → `ProductDetailRepository`. Hilt aggregates it via `:app`.

---

## Task 3: `feature-product-detail` ViewModel + UI

**Agents:** `fakestore-viewmodel`, `fakestore-ui`

- [x] Move the five `ProductDetail{State,Intent,Action,UiEvent,ViewModel}.kt` files to
  `feature-product-detail/.../ui/viewmodel` (package/import updates only).
- [x] Move `ProductDetailScreen.kt` to `feature-product-detail/.../ui/view` (package, `R`
  import and viewmodel imports updated only).
- [x] Move `ProductDetailUiMapper.kt` to `feature-product-detail/.../ui/mapper`.
- [x] Create `feature-product-detail/src/main/res/values/strings.xml` with the 8 detail strings.
- [x] Reduce `feature-products/src/main/res/values/strings.xml` to `action_retry` and
  `favorite_toggle_error`.

---

## Task 4: `feature-products` list-only cleanup

**Agent:** `fakestore-master`

- [x] Keep `ProductsRepository` with only `getProducts()` (drop `getProduct(id)`).
- [x] Keep `ProductsService` (`@GET("products")` only), `ProductDto`, `ProductMappers`,
  `ProductsRepositoryImpl` (only `getProducts()`), `ProductsModule` inside `:feature-products`.
- [x] Remove old detail files from `feature-products`:
  - `domain/GetProductDetailRequest.kt`, `domain/usecase/GetProductDetailUseCase.kt`
  - `ui/mapper/ProductDetailUiMapper.kt`, `ui/view/ProductDetailScreen.kt`,
    `ui/viewmodel/ProductDetail*.kt`
- [x] `core-di`, `core-data`, `core-network`, `core-domain`: no products-specific code.

---

## Task 5: Tests

**Agent:** `fakestore-tests` (created in new modules) + master cleanup

- [x] Move to `feature-product-detail/src/test/...`:
  - `GetProductDetailUseCaseTest` (repository type `ProductDetailRepository`)
  - `ProductDetailUiMapperTest`
  - `ProductDetailViewModelTest`
  - `ProductDetailRepositoryImplTest` (3 detail tests from the old
    `ProductsRepositoryImplTest`) + `ProductDetailDtoFixtures`
  - `ProductFixtures` duplicated
- [x] Keep in `feature-products/src/test/...`:
  - `ProductsRepositoryImplTest` (4 list tests), `ProductDtoFixtures`, `ErrorMapperTest`
  - `GetProductsListUseCaseTest`, `ProductsListViewModelTest`, `ProductUiMapperTest`,
    `ProductFixtures`
- [x] No test assertions changed.

---

## Task 6: App navigation

**Agent:** `fakestore-master`

- [x] `MainActivity.kt`: import
  `com.rpla.fakestore.feature.productdetail.ui.view.ProductDetailRoute` only. Route constants,
  `tabRouteOf`, arguments and callbacks unchanged.

---

## Task 7: Verification

- [x] `.\gradlew test` → BUILD SUCCESSFUL (re-run after correction)
- [x] `.\gradlew :app:assembleDebug` → BUILD SUCCESSFUL (re-run after correction)
- [x] `.\gradlew lint` → BUILD SUCCESSFUL (re-run after correction)
- [x] grep check: no products repository/service/DTO/mapper in `core-*`; no detail code/strings
  left in `feature-products`; no `feature.products` imports in `feature-product-detail`.
- [x] `fakestore-review` — completed in isolated session with `opencode/nemotron-3.5-super-vl-free`
  override (default `opencode/flint-v1.1-free` blocked twice by provider free usage limit); no
  blocking issues, minor findings verified by master.

---

## Task 8: Docs and local commit

**Agent:** `fakestore-master`

- [x] `docs/designs/2026-12-16-product-detail-module-design.md` reflects corrected design.
- [x] `plan/backlog/pending-features.md` "Detalle desde favoritos" updated and
  `ProductMappers` path kept in `feature-products`.
- [ ] Present consolidated diff for user approval.
- [ ] Only with explicit approval, commit locally.
- [ ] No push, merge, amend, or force push.
