# Wishlist blueprint (approved by the owner 2026-12-12, D-004)
Architect: ecc:architect. Requirements: `spec.md` in this folder. Builders follow this; any deviation is logged in
`spec.md` with the reason.

## 1. Data model: `model/WishlistItemEntity`, table `wishlist_items`
- `id` IDENTITY (like `CartItemEntity`).
- `user` `@ManyToOne(fetch=LAZY, optional=false) @JoinColumn(name="user_id", nullable=false) @OnDelete(action=CASCADE)`.
- `product` same, `product_id`.
- `createdAt` `Instant`, `@CreationTimestamp @Column(name="created_at", nullable=false, updatable=false)`.
- `@Table(name="wishlist_items", uniqueConstraints=@UniqueConstraint(name="uk_wishlist_user_product",
  columnNames={"user_id","product_id"}), indexes=@Index(name="idx_wishlist_product", columnList="product_id"))`.
- Created by `ddl-auto=update`. `@OnDelete` CASCADE keeps a rolled-back build's product delete working.
- Rollback: revert code; the table is harmless (optional manual `DROP TABLE wishlist_items;`).

## 2. API `/api/v1/wishlist` (JWT protected by `anyRequest().authenticated()`; unauthenticated = 403)
| Method | Path | Success | Notes |
|---|---|---|---|
| GET | `/api/v1/wishlist` | 200 `WishlistItemResponseDTO[]` newest first | FR-004 |
| PUT | `/api/v1/wishlist/{productId}` | 200 `WishlistItemResponseDTO` (new or already saved) | FR-001, FR-002 |
| DELETE | `/api/v1/wishlist/{productId}` | 204, also if not saved / product gone | FR-003 |
- Unknown or non-gym product on PUT: 404 `{"error":"Product not found"}` via new `exception/ResourceNotFoundException`
  + handler in `GlobalExceptionHandler` (not `ResponseStatusException`: the /error dispatch could turn it into 403).
- `WishlistItemResponseDTO { Long productId; Instant addedAt; ProductResponseDTO product }`.
- User id only from `@AuthenticationPrincipal UserPrincipal`; every query filters by it (FR-005).

## 3. Service and repository
- `WishlistItemRepository`: `findAllByUserIdNewestFirst` (JPQL, `join fetch w.product`, order by createdAt desc, id
  desc), `findByUserIdAndProductId`, `@Modifying deleteByUserIdAndProductId`, `@Modifying deleteByProductId`.
- `WishlistService.list(userId)` `@Transactional(readOnly=true)`: filter `GymCatalogPolicy.isGymRelevant`, map, price
  converted to INR (same as the catalog, D-005).
- `WishlistService.add(userId, productId)` **not** `@Transactional`: product missing / not gym-relevant ->
  `ResourceNotFoundException`; existing row -> return it; else `saveAndFlush`; on `DataIntegrityViolationException`
  re-read and return the existing row (race, US1/AC4).
- `WishlistService.remove(userId, productId)` `@Transactional`: delete, ignore count.
- `service/PriceConverter.toINR(BigDecimal)` static; `ProductService.convertToINR` delegates to it.
- `mapper/WishlistMapper` (like `CartMapper`), price via `PriceConverter`.
- `ProductService.deleteProduct`: also `wishlistItemRepository.deleteByProductId(id)` next to the cart cleanup, inside
  the existing `@Transactional` (FR-007).

## 4. Frontend
- `context/WishlistContext.jsx` (pattern of `CartContext.jsx`): `items`, `loading`, `error`, `pending` set;
  `savedIds`, `isSaved(id)`, `count`; fetch on token change, clear when token is null; `toggle(product)` and
  `remove(productId)` optimistic with snapshot rollback on error; ignore clicks while pending.
- `index.js`: `<WishlistProvider>` inside `<AuthProvider>` next to `CartProvider`.
- One wishlist error `Alert` in `components/Product/Layout.jsx`.
- `components/Wishlist/WishlistHeartButton.jsx`: react-icons `FaHeart`/`FaRegHeart`, `aria-pressed`, `aria-label`,
  dark mode. On `ProductCard` top-right, absolutely positioned, outside the `<Link>`. On `ProductDetailPage` next to
  `AddToCartControls`, only when `product.id` exists.
- `pages/Wishlist.jsx`, route `/wishlist` inside `<Layout>` + `PrivateRoute`: spinner, empty state with link to
  `/products`, rows with image, name link, `formatINR(price)`, stock badge, `AddToCartControls` when in stock,
  disabled "Out of stock" otherwise, Remove.
- `Navbar.jsx`: desktop link with heart + count; mobile drawer "Wishlist (N)" that closes the menu.

## 5. Tests
- Backend (Mockito / WebMvcTest; no DB): `WishlistServiceTest`, `WishlistControllerTest`
  (`@WebMvcTest` + `@Import(SecurityConfig.class)`, `@MockitoBean` service, `JWTService`, `AuthUserDetailService`),
  `ProductServiceTest` (InOrder: wishlist + cart cleanup before product delete). Run with
  `mvnw test -Dtest='Wishlist*,ProductServiceTest'`: the existing `contextLoads` needs Postgres env vars.
- Frontend: `src/setupTests.js`, `context/WishlistContext.test.jsx` (mock axios and AuthContext).

## 6. Known existing issues (not in scope)
- Price mismatch catalog vs cart/Stripe (D-005, separate /bugfix).
- `AddToCartControls.jsx:18` passes a cart item id as product id in a rarely reachable branch.
- `CartContext` does not clear on logout.
