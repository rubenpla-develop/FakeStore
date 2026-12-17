# Backlog de features pendientes

Checklist viva de trabajo pendiente en FakeStore. Se actualiza cuando una feature entra en
desarrollo o se completa. El orden no es prioridad; cada entrada debería convertirse en un
`feature/<name>` con su propio diseño y plan.

## Completadas

- [x] **Favorites → Product Detail** — rama `feature/favorites-product-detail`: `FavoritesList`
      navega al detalle existente con origen (`products/{productId}?from=favorites`) y el tab de
      Favoritos queda resaltado. Integrada en `develop` el 2026-12-17 (commits `6df2871` y
      `6491ffa`). Validado (`test`, `spotlessCheck`, `:app:assembleDebug`, `lint` y flujo
      completo en emulador `medium_phone`). Diseño:
      `docs/designs/2026-12-17-favorites-product-detail-design.md`; plan:
      `docs/plans/2026-12-17-favorites-product-detail.md`.

- [x] **Product Detail** — `feature/product-detail`, primera validación end-to-end del flujo
      agéntico (domain → data → viewmodel → ui → tests → review). Integrada en `develop` el
      2026-12-15 con rebase and merge. Diseño:
      `docs/designs/2026-12-14-product-detail-design.md`; plan y triaje de review:
      `docs/plans/2026-12-14-product-detail.md`. Quedan abiertos los follow-ups de review
      (guard de carga duplicada, revert con snapshot, descripción accesible del favorito,
      buffer de eventos y tests de retry / toggle pendiente / observador).

## Pendientes

### Productos

- [ ] **Búsqueda y filtro por categoría** en el listado: `GET products/categories` +
      `products/category/{category}`, estado en `ProductsListViewModel` (query con debounce,
      categoría seleccionada) y UI con search bar + chips. Casi todo feature-local.
- [ ] **Rating del producto**: la API ya devuelve `rating { rate, count }` y no está mapeado en
      `ProductDto` / `Product`. Requiere tocar `core-model` + `ProductMappers`.

### Favoritos

- [ ] **Limpiar el estado real de favoritos**: `core-domain`/`core-data` ya implementan
      `ToggleFavoriteUseCase`, `ObserveFavoriteIdsUseCase` y `FavoritesRepositoryImpl`, pero
      `feature-products/.../data/mapper/ProductMappers.kt:14` sigue con
      `isFavorite = false, // temporary until we implement favorites`. El listado lo corrige
      en el ViewModel con `isFavoriteOverride`; hay que decidir si el mapeo se queda así o se
      documenta como intencional.

### Autenticación / sesión

- [ ] **Login con token**: pantalla de login, almacenamiento de sesión (DataStore), interceptor
      de autenticación en `core-network` y wiring en `core-di`. Es la feature de mayor
      superficie de cambio (core-* + seguridad de datos); no apta como primera validación.

### Testing

- [ ] **Tests instrumentados**: no existe ningún `*/src/androidTest/`. Añadir Compose UI tests
      aprovechando los `TestTags` de `core-ui` (ya hay tags para grid, item, nombre, precio,
      icono de favorito y perfil).
- [ ] **Cobertura de Favorites UI**: `feature-favorites` solo tiene test de ViewModel.

### Caché / offline

- [ ] **Comportamiento offline explícito**: `NetworkModule` configura un `Cache` de OkHttp de
      10 MB, pero no hay política de caché (headers, `only-if-cached`) ni estado de UI dedicado
      a "sin conexión".

## Descubrimientos útiles (para no repetir exploración)

- La API pública responde `GET /products/{id}` (200). Un id inexistente responde **200 con body
  vacío**, que Moshi no puede deserializar a `ProductDto`: acaba en `ErrorResult.GenericError`.
- `FavoritesRepository` ya es cross-feature (`core-domain` + `core-data`), no hay que crearlo de
  cero.
- El `Scaffold` con `NavigationBar` vive en `app/MainActivity.kt`; `AppDestinations` es un enum
  privado de rutas de tab y no contempla destinos con argumentos.
