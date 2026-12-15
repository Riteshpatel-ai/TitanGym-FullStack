# Shop features: orders, filters and sort, wishlist, reviews (+ admin role, Spring Boot 3.5)

Status: converged (15-Dec-2026, pass 1 + merge-gate fixes; not-run: real Postgres, real Stripe). Owner asks (15-Dec-2026): "upgrade spring boot also", "add feature in frontend and backend also";
owner picked all four features (Orders, Product filters & sort, Wishlist, Reviews & ratings) and Spring Boot "Latest 3.5.x".
Size L (new tables, money, auth). Market: India, INR, gym products (see docs/features/ui-overhaul/spec.md D1-D3).

## Decisions
- D1 Spring Boot 3.4.5 -> 3.5.16 (latest 3.5.x on Maven Central, 15-Dec-2026). Clears the Tomcat/Spring/Jackson HIGH/CRITICAL findings from `trivy fs` that all came from the 3.4.5 BOM. Done 15-Dec-2026: plus patch-level pins `tomcat.version` 10.1.63, `jackson-bom.version` 2.21.10, `postgresql.version` 42.7.15 (pom properties; drop when Boot manages newer). trivy HIGH/CRITICAL: 43 -> 2. The 2 left (spring-webmvc 6.2.19: CVE-2026-47884 XsltView, CVE-2026-47890 SSE fragments) are fixed only in Spring Framework 7 / Boot 4 and are not reachable here: no XsltView, SSE or server-side views in the code (grep, 15-Dec-2026). 130 backend tests green on 3.5.16.
- D2 (by standard, found 15-Dec-2026) Admin role: `POST/PUT/DELETE /api/v1/products` were open to every signed-in user, so any customer could change prices that checkout now trusts. Users get a role (USER default, ADMIN); product writes need ADMIN. First admin set with env `ADMIN_USERNAMES` (comma-separated) applied at startup. No admin UI in this batch.

- D3 (merge gate 15-Dec-2026, decided by standard) Fixing now: purge `pending_checkout` and `processed_checkout` rows older than 7 days (scheduled job + index on created_at; 7 days, not 24 h, so a late async-payment webhook still finds its row) and delete the pending row on `checkout.session.expired`; review double-submit returns the updated review, never 500; webhook body capped at 64 KB; Stripe amount_total/currency cross-checked against the pending lines (mismatch -> order needs_attention + WARN log with order id only); indexes `orders(user_id, created_at, id)`, `wishlist_items(product_id)`, `product_reviews(user_id)`; `items_json` as text.
- D4 (accepted risk, 15-Dec-2026) Stock is checked before payment but not reserved: two buyers can pay for the last unit within the same 31-minute window; the second order is saved with needs_attention=true and a WARN log, and the shop refunds it by hand from the Stripe dashboard. Stock reservation and an admin "needs attention" list are follow-ups. Order status is only PAID; before adding SHIPPED/REFUNDED, move the schema to Flyway (ddl-auto=update will not change the existing status check).

## Requirements
### Orders
- FR-001 Tables `orders` (id, user_id, stripe_session_id unique, status PAID, total_paise, currency INR, shipping name/phone/address/city/state/postal, created_at) and `order_items` (order_id, product_id, product_name snapshot, unit_price_paise snapshot, quantity, image_url snapshot). Money stored as integer paise.
- FR-002 An order is created once per Stripe session: on `POST /stripe/confirm` (paid) and on the Stripe webhook `checkout.session.completed` / `checkout.session.async_payment_succeeded`, whichever comes first (idempotent by `stripe_session_id`; replaces/extends `processed_checkout`). Line items come from the session metadata (cart line id:qty) resolved to product + price at session creation: store product ids, quantities and unit prices in metadata or a `pending_checkout` row created at session creation, so the order matches what Stripe charged even if prices change later.
- FR-003 Webhook `POST /api/v1/stripe/webhook`: public, verifies the `Stripe-Signature` header with `STRIPE_WEBHOOK_SECRET` (`Webhook.constructEvent`); bad signature -> 400; never trusts unsigned data. When the secret is not set, the endpoint returns 503 and logs one warning at startup.
- FR-004 Stock: on order creation, each product's stock goes down by the ordered quantity under a row lock; never below 0. If stock was short, the order is still recorded (the customer paid) with `needs_attention=true`.
- FR-005 Cart lines paid for are removed (existing confirm behaviour) also when the order is created from the webhook.
- FR-006 `GET /api/v1/orders?page&size` (caller's orders, newest first, summary: id, createdAt, status, total, item count, first image) and `GET /api/v1/orders/{id}` (own only, else 404; items + shipping address).
- FR-008 (owner, 15-Dec-2026: "once the user shopped the things it should be able to see inside their profile") Account page `/account`: username, the latest orders (link to all orders and each order), links to Wishlist and Signed-in devices, Sign out. Navbar account icon opens it (desktop + mobile menu).
- FR-009 (owner, 15-Dec-2026: creatine showed "3 left" after buying 3; buying 3 twice was allowed) Stock is checked before payment: creating a checkout session with any cart line above the product's stock -> 409 `{"error":"Only N left of <product name>. Update your cart."}`; adding to cart or changing quantity above stock is refused with 400 "Not enough product in stock" (existing behaviour, kept; decided by standard 15-Dec-2026: refusing with a message is clearer than silently lowering the quantity). Backend built + tested 15-Dec-2026 (211 tests). After payment stock goes down (FR-004), so the product page shows the new count or "Sold out".
- FR-007 Frontend: "Orders" page (`/orders`) list + order detail page (`/orders/:id`); success page links to the new order; navbar link.

### Filters and sort
- FR-010 `GET /api/v1/products` accepts `category`, `minPrice`, `maxPrice` (rupees), `sort` = `relevance` (default) | `price_asc` | `price_desc` | `newest` (id desc) | `rating`; combines with `search` and paging. Invalid values -> 400 `{"error": ...}`.
- FR-011 `GET /api/v1/products/categories` -> distinct categories with product counts.
- FR-012 Frontend: filter bar on Shop and Search pages (category chips, price range with presets ₹0-999 / ₹1,000-2,999 / ₹3,000-9,999 / ₹10,000+, sort select), state kept in the URL, "Clear filters", result count; works on phones (filters in a sheet).

### Wishlist
- FR-020 Table `wishlist_items` (user_id, product_id, created_at, unique user+product). `GET /api/v1/wishlist` (products), `PUT /api/v1/wishlist/{productId}` (idempotent add), `DELETE /api/v1/wishlist/{productId}`.
- FR-021 Frontend: heart button on product cards and the product page (pressed state, accessible label), `/wishlist` page with "Move to cart" and remove, navbar link with count.

### Reviews and ratings
- FR-030 Table `product_reviews` (id, product_id, user_id, rating 1-5, comment max 1000, created_at, updated_at, unique user+product).
- FR-031 Only a user with a PAID order containing the product can review it; one review per user per product (edit/delete own). Otherwise 403 `{"error":"Only customers who bought this can review it."}`.
- FR-032 `GET /api/v1/products/{id}/reviews?page&size` (newest first; reviewer shown as first name or username initial, never email), `PUT /api/v1/products/{id}/reviews/mine` (create or update), `DELETE .../mine`. Product responses gain `averageRating` (1 decimal) and `reviewCount`.
- FR-033 Frontend: stars + count on cards and product page; review list with paging; "Write a review" form for eligible buyers (shows why not otherwise).

### Admin
- FR-040 Role on users (USER/ADMIN); product write endpoints need ADMIN (403 otherwise). `ADMIN_USERNAMES` env promotes listed users at startup.

## API contract (both builders follow this exactly; money in JSON is rupees as a number, e.g. 2499 or 54999.5)
Product JSON (everywhere a product appears): `{id, name, description, price, imageUrl, category, quantity, averageRating, reviewCount, wishlisted}`
- `averageRating`: number with 1 decimal or null when no reviews; `reviewCount`: int; `wishlisted`: boolean for the caller.

| Method + path | Request | Response |
|---|---|---|
| GET /api/v1/products?page&size&search&category&minPrice&maxPrice&sort | sort: relevance, price_asc, price_desc, newest, rating | `{products:[Product], totalPages, totalItems, currentPage}` (shape unchanged) |
| GET /api/v1/products/categories | | `[{category, count}]` sorted by category |
| GET /api/v1/products/{id} | | Product |
| POST/PUT/DELETE /api/v1/products... | ADMIN only | 403 `{"error":"Only admins can change products."}` for others |
| GET /api/v1/wishlist | | `[Product]` newest first |
| PUT /api/v1/wishlist/{productId} | | 204 (idempotent); 404 `{"error":"Product not found."}` |
| DELETE /api/v1/wishlist/{productId} | | 204 (idempotent) |
| GET /api/v1/products/{id}/reviews?page&size | | `{reviews:[{id, rating, comment, author, createdAt, updatedAt, mine}], totalPages, totalItems, currentPage, averageRating, reviewCount, ratingCounts:{"1":n,..."5":n}, canReview, myReview: Review or null}` |
| PUT /api/v1/products/{id}/reviews/mine | `{rating:1-5, comment: string max 1000, optional}` | 200 Review; 403 `{"error":"Only customers who bought this can review it."}`; 400 field errors `{rating: "..."}` |
| DELETE /api/v1/products/{id}/reviews/mine | | 204 |
| GET /api/v1/orders?page&size | | `{orders:[{id, createdAt, status, total, itemCount, lineCount, firstImageUrl, firstItemName}], totalPages, totalItems, currentPage}` |
| GET /api/v1/orders/{id} | | `{id, createdAt, status, total, items:[{productId, name, imageUrl, unitPrice, quantity, lineTotal}], shipping:{name, phone, address, city, state, postal}}`; 404 `{"error":"Order not found."}` |
| POST /api/v1/stripe/confirm | `{sessionId}` | `{"status":"paid","orderId": n}` (orderId added) |
| POST /api/v1/stripe/webhook | Stripe event, header Stripe-Signature | 200 `{"received":true}`; 400 bad signature; 503 if no webhook secret |

`author` = the reviewer's username (a public handle), never the email. `status` is the string "PAID".

## Success criteria
- SC-001 Paying once creates exactly one order even when confirm and webhook both arrive (also concurrently).
- SC-002 A non-admin gets 403 on product create/update/delete.
- SC-003 Filters, sort and page survive reload (URL) and the back button.

## Assumptions (decided by standard)
- Order status only PAID for now (no shipping/fulfilment states, no refunds).
- Reviews have no moderation queue; text is shown escaped (React default).
- Price filter compares rupees on `products.price`.
- Rating sort puts unrated products last.

## Surfaces
| Surface | In scope |
|---|---|
| Backend: products, cart, stripe, orders, wishlist, reviews, users/roles | yes |
| Frontend: shop, search, product card + page, cart, success page, orders, wishlist, navbar (desktop + mobile) | yes |
| Admin UI | no (role only) |

## Converge log
| Date | Pass | Result |
|---|---|---|
| 15-Dec-2026 | 1 (browser on mock :8099 + frontend :3005, working tree on e992943; backend 211 tests, frontend 26 tests) | FR-012 filters/sort/URL/phone sheet verified; FR-021 wishlist verified; FR-033 reviews (keyboard post, edit/delete shown) verified; FR-007 orders list/detail + "View your order" verified; FR-008 account page verified (desktop light); FR-009 409 message at checkout verified, buy 3 -> product "Sold out" verified (mock), backend 409 verified by tests. not-run: real Postgres, real Stripe + webhook (needs owner keys), account page dark/390px. Open nit: order row says "3 items: X and more" for one product bought 3 times (contract has no line count). |

- 15-Dec-2026: `lineCount` (number of different products in the order) added to the order summary so the row reads "3 items: Creatine…" for one product and "4 items: Whey… and 2 more" for several (owner-visible nit from the browser check).
- 15-Dec-2026 merge-gate fixes built: D3 all items (purge uses `processed_checkout.processed_at`, the existing write time; existing Postgres keeps `items_json varchar(20000)` until `ALTER TABLE pending_checkout ALTER COLUMN items_json TYPE text`), `lineCount` = distinct products; React review items 1-6 + LOW + nit. Backend 225 tests, frontend 35 tests.

## Merge with origin/main (15-Dec-2026)
- D5 (owner, 15-Dec-2026, answer "Convert once x83 (Recommended)") Prices are stored and charged in rupees everywhere. On the next deploy a one-time, recorded step multiplies every existing product price by 83 (it must never run twice); `PriceConverter` x83 display conversion from main is removed. This fixes main's money bug D-005 (catalog x83 vs cart/Stripe raw).
- D6 (by standard) Keep this branch's wishlist (contract above); port main's wishlist FR-007 (product delete removes wishlist entries) and FR-010 (out-of-stock items stay, marked, cannot be moved to cart). Keep main's Coach AI, restyled to the new design. Keep main's docs/decisions.md as the decision register and add this branch's decisions.
- 15-Dec-2026 merge with origin/main done: price migration (MIGRATE_PRICES_USD_TO_INR, recorded in `data_migrations`), gym-only listing restored from main (CATALOG_GYM_ONLY), Coach AI restyled at /coach-ai (public endpoint, 1000-char limit, no rate limit yet), CORS default without localhost. Verified on the merged tree: backend 247 tests, frontend 47 tests, browser on mock (Coach AI error path, 10 pages without sideways scroll at 390 px). not-run: real Postgres, real Stripe, real Groq.
