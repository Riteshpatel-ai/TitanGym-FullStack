# Feature spec: Wishlist
<!-- Global CLAUDE.md §2a. Ideas adapted from GitHub spec-kit (MIT). -->
- **Slug / ticket:** wishlist / - · **Size:** L (new table + backend + frontend) · **Status:** converged
- **Owner asks / decisions:** D-002, D-003 (`docs/decisions.md`)

## Problem and goal (WHAT and WHY only)
Shoppers find gym products they like but are not ready to buy yet. Today the only way to keep a product is to put it in
the cart, which mixes "maybe later" with "buying now". A wishlist lets a signed-in user save products and come back to
them. **Non-goals:** sharing wishlists, several named lists, price-drop alerts, guest (logged-out) wishlists, moving
items from the cart into the wishlist.

## User stories
### US1 (P1): Save and unsave a product
A signed-in shopper wants to save a product with one click so that they can find it later.
**Independent test:** click the heart on a product, reload the page, the heart is still filled.
- **US1/AC1:** Given a product that is not saved, when the user clicks its heart, then it is saved and the heart shows as filled.
- **US1/AC2:** Given a saved product, when the user clicks its heart again, then it is removed and the heart shows as empty.
- **US1/AC3:** Given a saved product, when the user reloads or signs in again, then the heart still shows as filled.
- **US1/AC4:** Given the user clicks the heart twice quickly, then the product is saved at most once (no duplicates).

### US2 (P1): See my wishlist
A signed-in shopper wants one page listing everything they saved so that they can decide what to buy.
**Independent test:** save two products, open My Wishlist, both appear, newest first.
- **US2/AC1:** Given saved products, when the user opens My Wishlist, then each shows image, name, price (INR) and stock state, newest first.
- **US2/AC2:** Given no saved products, when the user opens My Wishlist, then an empty state explains how to save products and links to the catalog.
- **US2/AC3:** Given a wishlist item, when the user clicks Remove, then it disappears from the page and from their wishlist.
- **US2/AC4:** Given an in-stock wishlist item, when the user adds it to the cart, then it is in the cart and stays in the wishlist.

### US3 (P2): Wishlist count in the navigation
A shopper wants to see how many products are saved and reach the wishlist from anywhere.
**Independent test:** the navbar shows the count, and it changes right after saving or removing.
- **US3/AC1:** Given N saved products, then the navbar (desktop and mobile menu) shows a Wishlist link with N.
- **US3/AC2:** When the user saves or removes a product anywhere, then the count updates without a page reload.

## Requirements
- **FR-001:** The system MUST let a signed-in user save a product to their own wishlist.
- **FR-002:** The system MUST store at most one wishlist entry per user and product; saving an already-saved product MUST NOT create a duplicate or an error.
- **FR-003:** The system MUST let a user remove a product from their own wishlist; removing a product that is not saved MUST NOT be an error.
- **FR-004:** The system MUST return a user's wishlist with full product details, newest first.
- **FR-005:** A user MUST only ever see or change their own wishlist; every wishlist API MUST require a signed-in user.
- **FR-006:** Saving a product that does not exist MUST fail with a clear client error (not a server error).
- **FR-007:** When a product is deleted from the catalog, its wishlist entries MUST be deleted too (the delete must not fail).
- **FR-008:** Every place a product card or product detail is shown MUST show the heart with the correct saved state.
- **FR-009:** The navbar MUST show the wishlist link and count on desktop and in the mobile menu.
- **FR-010:** Out-of-stock products MUST stay in the wishlist and be marked out of stock; they cannot be added to the cart from there.

## Success criteria
- **SC-001:** A user saves a product in one click from the catalog, search results or product page.
- **SC-002:** The saved state survives reloads and new sign-ins (stored on the server, not in the browser).
- **SC-003:** No wishlist API lets one user read or change another user's wishlist.

## Surfaces
| Surface | In scope? | Requirements |
|---|---|---|
| Backend REST API `/api/v1/wishlist` (JWT protected) | yes | FR-001..FR-006 |
| DB table for wishlist items (`ddl-auto=update`, no migration tool in this repo) | yes | FR-002, FR-007 |
| Product delete (`ProductService.deleteProduct`, cleans cart items today) | yes: must also clean wishlist items | FR-007 |
| `ProductCard` via `ProductGrid` on `/products` (ProductList) | yes | FR-008 |
| `ProductCard` via `ProductGrid` on `/search` (SearchResults) | yes | FR-008 |
| `ProductDetailPage` `/product/:id` | yes | FR-008 |
| New page `/wishlist` (My Wishlist, private route) | yes | FR-004, FR-010, US2 |
| `Navbar` desktop links and mobile menu | yes | FR-009 |
| `SearchBar` suggestion dropdown | no: text-only quick links, a heart there is noise | - |
| `ImageSlider` (featured carousel) | no: promotional banner, links to the product page which has the heart | - |
| Cart popup / Cart page | no: "move to wishlist" is a non-goal | - |
| Coach AI chat | no: text replies only, no product cards | - |
| `ml_backend` image search prototype | no: separate prototype, no user accounts | - |
| README / ARCHITECTURE feature lists and API table | yes: document the feature and endpoints | docs |

## Edge cases
- Double click on the heart, or two tabs saving the same product: still one entry (FR-002, enforced in the database).
- Product deleted while in someone's wishlist (FR-007).
- Expired or missing JWT: API returns 401/403 and the UI keeps the user on the sign-in flow like the cart does.
- Network failure while toggling: the heart returns to its previous state and an error is shown.
- Empty wishlist (US2/AC2). Product out of stock (FR-010).

## Assumptions (decided by standard; the owner can override)
- One wishlist per user, stored on the server (D-003). No limit on the number of items.
- Newest first. Adding to cart from the wishlist keeps the item in the wishlist (like most stores' "save for later").
- Wishlist responses reuse the existing product response shape, so prices and images display the same everywhere.
- Same visual style as the existing cards (Tailwind, dark mode supported).

## Open questions
None: the defaults above cover every point.

## Clarifications
### Session 2026-12-12
- No questions needed; defaults recorded as D-003.

## Tasks
Blueprint: `blueprint.md` (approved D-004). Backend first, then frontend.
### Foundation (backend, spring-boot-engineer)
- [x] T001 `model/WishlistItemEntity.java` + `repository/WishlistItemRepository.java` (FR-002, FR-007)
- [x] T002 `exception/ResourceNotFoundException.java` + 404 handler in `GlobalExceptionHandler.java` (FR-006)
- [x] T003 `service/PriceConverter.java`; `ProductService.convertToINR` delegates (FR-004)
### US1 backend
- [x] T004 `WishlistService.add/remove` + `WishlistServiceTest` (FR-001, FR-002, FR-003, FR-006; US1/AC1, AC2, AC4)
- [x] T005 `WishlistController` PUT/DELETE + `WishlistControllerTest` (FR-005, FR-006)
### US2 backend
- [x] T006 `WishlistService.list`, `mapper/WishlistMapper.java`, `dto/WishlistDTO/WishlistItemResponseDTO.java`, GET endpoint + tests (FR-004; US2/AC1)
### Product delete
- [x] T007 `ProductService.deleteProduct` cleans wishlist items + `ProductServiceTest` (FR-007)
- [x] T008 Docs: README API table + feature list, ARCHITECTURE endpoint table (docs surface)
### US1 frontend (ui-engineer)
- [x] T009 `context/WishlistContext.jsx`, `index.js` wiring, `Layout.jsx` error Alert (FR-008; US1/AC3)
- [x] T010 `components/Wishlist/WishlistHeartButton.jsx` on `ProductCard.jsx` (/products, /search) and `ProductDetailPage.jsx` (FR-008; US1/AC1, AC2, AC4)
- [x] T011 `src/setupTests.js` + `context/WishlistContext.test.jsx` (US1/AC1, AC2; edge case network failure)
### US2 frontend
- [x] T012 `pages/Wishlist.jsx` + `/wishlist` route in `App.js` (FR-004, FR-010; US2/AC1-AC4)
### US3 frontend
- [x] T013 `Navbar.jsx` desktop + mobile wishlist link with count (FR-009; US3/AC1, AC2)

### Analyze (L, read-only, 2026-12-12)
| Check | Result |
|---|---|
| Every FR has a task | FR-001..003 T004; FR-004 T006, T012; FR-005 T005; FR-006 T002, T005; FR-007 T001, T007; FR-008 T009-T010; FR-009 T013; FR-010 T012 |
| Every in-scope surface has a task | API T004-T006; table T001; product delete T007; ProductCard (/products, /search) T010; ProductDetailPage T010; /wishlist T012; Navbar T013; docs T008 |
| Every task cites an FR/AC | yes (T008 cites the docs surface) |
| Conflicts with owner decisions | none: D-005 (price like catalog) followed in T003, T006 |

## Converge log
| Date | Gaps found (missing / partial / contradicts / unrequested) | New tasks |
|---|---|---|
| 2026-12-12 | no gaps: 10 FR, 3 SC, 11 AC, 8 in-scope surfaces ok with code + test/live evidence; not-run: none; network-failure rollback verified at unit level only (live forcing skipped) | - |
| 2026-12-12 | re-converge after merge-gate fixes (FR-002/003/006/008/009/010, US2, edge cases): no gaps; mobile nav text deviation logged | - |

## Deviations from the blueprint
- 2026-12-12 T004: `findByUserIdAndProductId` is a JPQL query that also fetches the product (not a derived query),
  because `add` is not transactional and mapping an existing row after its session closed would hit a lazy-load error.
- 2026-12-12 T004: `add` takes the user with `userRepository.getReferenceById(userId)` (no extra query); the blueprint
  did not specify it.
- 2026-12-12 T008: ARCHITECTURE "Data model" section also documents `wishlist_items` (otherwise it would be wrong).
- 2026-12-12 T009: a failed save/remove rolls back only that item (not the whole list), so another in-flight change
  on a different product is not undone; a failed remove restores the item at its old position.
- 2026-12-12 T009/T012: added `loadFailed` + `reload` so a failed first load shows "didn't load / Try again" instead
  of a false "Your wishlist is empty"; `isPending(id)` added for the buttons; `loading` starts true when a token exists.
- 2026-12-12 T012: a row with unknown stock (optimistic row before the server answers) counts as in stock until the
  server's item replaces it.

## Verification (2026-12-12, lead)
| Check | Command / method | Verdict |
|---|---|---|
| Backend unit + web tests | `./mvnw -q test -Dtest='Wishlist*,ProductServiceTest'` -> 16 run, 0 failures (12 s) | verified |
| Frontend tests | `CI=true npx react-scripts test --watchAll=false` -> 10 passed (5 s) | verified |
| Frontend production build | `npx react-scripts build` -> Compiled successfully (17 s) | verified |
| Real DB schema | `wishlist_items` on local Postgres 18 (`titangym_dev`): UNIQUE(user_id, product_id), both FKs ON DELETE CASCADE, idx_wishlist_product | verified |
| Live API (2 fake users) | scratchpad `api-check.sh`: 403 without token, idempotent PUT/DELETE, 5 parallel PUTs -> 1 row, newest first, INR price, user isolation, 404 body, product delete cleans wishlist | verified (20/20; 2 script expectation errors re-checked by hand) |
| Browser (playwright) | /products hearts + count, reload keeps state, /wishlist rows/badges/out-of-stock, add-to-cart keeps item, remove, /product/2 heart, /search?q=whey heart, 390 px + dark mode, mobile menu "Wishlist (2)", empty state, console 0 errors | verified |
| Network-failure rollback | `WishlistContext.test.jsx` (mocked reject) only; not forced in the live browser | partial (unit-level) |

## Merge gate (2026-12-12, all reviewers on opus)
| Reviewer | Verdict | Findings in this change | Action |
|---|---|---|---|
| ecc:code-reviewer | approve | 2 LOW (rollback after logout; duplicate load-error message) | fixing (frontend batch) |
| ecc:java-reviewer | approve with warnings | MEDIUM no DB-backed test; LOW FK race -> 500; LOW ddl-auto on old dev tables | fixing (backend batch: H2 test-scoped @DataJpaTest, 404 on deleted product); PR note for dev tables |
| ecc:react-reviewer | block | HIGH load-vs-mutation race; MEDIUM session guard, reload guard, missing race tests | fixing (frontend batch) |
| ecc:database-reviewer | no blocker | LOW FK race (same as above), LOW unbounded list (accepted at this scale); check unique-constraint recreate on restart | lead checks constraint OID across restart |
| ecc:security-reviewer | no issue in change | pre-existing HIGH: product endpoints lack an admin role | register open ask (owner decision) |
| ecc:a11y-architect | 2 Major, 2 Moderate, 2 Minor | focus after Remove; constant heart label; status announcements; alert timing; image link; nav name | fixing (frontend batch) |
| ecc:silent-failure-hunter | 2 MEDIUM, 3 LOW | raw reason phrase shown; stale load error; reload race; FK 500 without log | fixing (both batches) |
Skipped: impeccable-finish-reviewer (no design comp/direction contract for this feature; UI follows existing card style).

### Merge-gate fixes (2026-12-12)
- Backend: FK race now 404 (FR-006) + WARN log with ids; first DB-backed test (H2 test scope, `WishlistItemRepositoryTest`, 7). Lead re-ran: 24/24 pass, 14 s.
- Frontend: load-vs-mutation race (HIGH), session guard, error text (401/403 -> session expired; Spring reason phrases never shown), load error cleared on reload and shown once, focus after Remove, constant heart label + aria-pressed, live status region, wishlist alert no auto-dismiss, image no longer a duplicate link, same nav name on mobile. Lead re-ran: 30/30 tests (8 s), build "Compiled successfully" (101.11 kB).
- Deviation: mobile drawer shows "Wishlist" + count badge (accessible name "Wishlist, N saved products") instead of "Wishlist (N)" (WCAG 3.2.4 finding).
- Live, lead: backend restarted with the new code; `uk_wishlist_user_product` oid 275856 before and after restart (not recreated). Browser: heart label stays "Save X to wishlist" while aria-pressed false -> true; status region "Test Whey Protein 1kg saved to wishlist"; nav "Wishlist, 1 saved product".
- Follow-up (not blocking): Jest 27 cannot resolve react-router 7, so two test files use virtual jest.mock mappings; move to `jest.moduleNameMapper` + setupTests polyfill in a chore PR.
