# TitanGym

An online store for gym gear in India: weights, supplements, gym wear and accessories. Prices are in rupees, delivery is India-only, and payment runs through Stripe.

React frontend, Spring Boot API and PostgreSQL, with an optional Python service for product search.

![TitanGym home page](docs/screenshots/home.png)

## Screenshots

| Shop | Product |
|---|---|
| ![All products, each price on a yellow tag](docs/screenshots/products.png) | ![Product page with quantity controls](docs/screenshots/product-detail.png) |

| Cart | Checkout |
|---|---|
| ![Cart drawer with subtotal](docs/screenshots/cart-drawer.png) | ![India delivery form: mobile number, PIN code, state](docs/screenshots/checkout.png) |

| Sign in | Signed-in devices |
|---|---|
| ![Sign-in page](docs/screenshots/login.png) | ![List of devices signed in to the account, each with a sign-out button](docs/screenshots/devices.png) |

| Filters and sort | Reviews |
|---|---|
| ![Shop filtered to supplements, sorted by top rated](docs/screenshots/filters.png) | ![Reviews with average rating, rating bars and a write-a-review form](docs/screenshots/reviews.png) |

| Your account | Order details |
|---|---|
| ![Account page with recent orders, wishlist, devices and sign out](docs/screenshots/account.png) | ![One order with its items, total and delivery address](docs/screenshots/order-detail.png) |

| Wishlist | |
|---|---|
| ![Saved products with Move to cart and Remove](docs/screenshots/wishlist.png) | |

| Dark theme | Phone |
|---|---|
| ![Product page in the dark theme](docs/screenshots/dark-mode.png) | ![Product list on a 390 px wide phone](docs/screenshots/mobile.png) |

Product photos are free photos from Unsplash. Sources are listed in [frontend/public/assets/gym/CREDITS.md](frontend/public/assets/gym/CREDITS.md).

## Features

**Shopping**
- Product list with paging, search suggestions as you type, and a full product page with a stock badge.
- Cart drawer and cart page. Quantity can't go above stock, and lowering it from 1 removes the item.
- Filters by category and price range, sorted by relevance, price, newest or rating. The filters are in the address, so reload and the back button keep them; on phones they open in a panel.
- Wishlist: a heart on every product, a saved-products page with "Move to cart".
- Reviews and star ratings. Only customers who bought a product can review it, one review each, which they can edit or delete.
- Prices in rupees with Indian digit grouping (₹1,29,990).
- Light and dark theme, works on phones, usable with keyboard and screen reader.

**Checkout and payment**
- India-only delivery form: 10-digit mobile number (+91), 6-digit PIN code, list of states and union territories.
- The server prices the order from its own database. The browser never sends prices, so they can't be changed on the way.
- Stripe Checkout in INR. The delivery address is sent to Stripe with the payment.
- Stock is checked before payment: if the cart holds more than is left, checkout stops with "Only N left of …" and no payment page opens.
- After payment, the order is saved once (from the success page or Stripe's webhook, whichever arrives first), stock goes down and the cart is emptied. A payment link expires after 31 minutes.
- "Your account" page with recent orders, plus an order history and order detail pages with the items, total and delivery address.
- Only admins can add, change or delete products. Admins are named with `ADMIN_USERNAMES`.

**Coach AI**
- A chat page (`/coach-ai`, also linked from the home page) that answers training and product questions using the store's own catalogue. It gives general fitness and product advice, not medical advice. Needs `GROQ_API_KEY`; without it the chat says it is unavailable.

**Sign-in and sessions**
- Short-lived access token (JWT, 15 minutes) kept only in the browser's memory.
- Refresh token in an HttpOnly cookie, replaced on every use. If an old one is reused, that session ends.
- A "Signed-in devices" page lists every device signed in to the account. You can sign out one device or all others.
- Signing out ends the session on the server straight away. Signing out in one tab signs out the other tabs.

## Tech stack

| Part | Technology |
|---|---|
| Frontend | React 19, React Router 7, Tailwind CSS 3, Axios |
| Backend | Java 17, Spring Boot 3.5, Spring Security, Spring Data JPA, jjwt, Stripe Java SDK |
| Database | PostgreSQL |
| Search service (optional) | Python, Flask (`ml_backend/`) |
| Delivery | Docker, Docker Compose, GitHub Actions |

## Run it locally

You need Java 17, Node.js 18 or newer, and PostgreSQL 14 or newer.

### 1. Get the code

```bash
git clone https://github.com/Riteshpatel-ai/TitanGym-FullStack.git
cd TitanGym-FullStack
```

### 2. Start the API (port 8082)

Set these environment variables. Never commit their values.

| Variable | What it is |
|---|---|
| `DB_URL` | JDBC URL, for example `jdbc:postgresql://localhost:5432/titangym` |
| `DB_USERNAME`, `DB_PASSWORD` | Database login |
| `JWT_SECRET` | At least 32 random characters. The API won't start with a shorter one. |
| `STRIPE_SECRET_KEY` | Stripe secret key. Use a test key (`sk_test_…`) locally. |
| `FRONTEND_URL` | Where the frontend runs. Default `http://localhost:3000`. Stripe returns customers there after payment. |
| `SEED_GYM_CATALOG` | `true` adds 14 sample gym products once. Default `false`. |
| `AUTH_COOKIE_SECURE` | `false` for plain-http local development. Default `true`. |
| `AUTH_COOKIE_SAME_SITE` | `Lax` by default. Set `None` (with `AUTH_COOKIE_SECURE=true`) when the frontend and API are on different sites. |
| `CORS_EXTRA_ORIGINS` | Comma-separated extra frontend addresses allowed to call the API |
| `AUTH_ACCESS_TTL`, `AUTH_REFRESH_TTL` | Token lifetimes. Defaults `PT15M` and `P30D`. |
| `STRIPE_WEBHOOK_SECRET` | Signing secret of the Stripe webhook endpoint (`whsec_…`) for `/api/v1/stripe/webhook`. Without it the webhook answers 503; the success page still saves orders. |
| `ADMIN_USERNAMES` | Comma-separated usernames made admins at startup (they can change products). |
| `CHECKOUT_RETENTION` | How long unfinished checkout records (with the delivery address) are kept. Default `P7D`. |
| `APP_DEBUG`, `SHOW_SQL` | `true` for verbose logs locally. Default `false`. |
| `MIGRATE_PRICES_USD_TO_INR` | One-time conversion of existing product prices from dollars to rupees (×83) on the first start of this version. It records itself and never runs twice. Default `true`. |
| `CATALOG_GYM_ONLY` | `true` (default) shows only gym products in the shop list, search and categories, by keyword. |
| `GROQ_API_KEY`, `GROQ_MODEL`, `GROQ_API_URL` | Coach AI provider key and options. Optional. |

```bash
cd backend
./mvnw spring-boot:run
```

Tables are created on first start (`spring.jpa.hibernate.ddl-auto=update`).

For Stripe webhooks locally: `stripe listen --forward-to localhost:8082/api/v1/stripe/webhook` and put the printed `whsec_…` in `STRIPE_WEBHOOK_SECRET`. In the Stripe dashboard, send the events `checkout.session.completed`, `checkout.session.async_payment_succeeded` and `checkout.session.expired`.

### 3. Start the frontend (port 3000)

```bash
cd frontend
npm install
REACT_APP_API_URL=http://localhost:8082 npm start
```

Open http://localhost:3000, create an account, and sign in.

### Docker

```bash
docker-compose up --build
```

This starts the API on 8082, the frontend on 3000 and PostgreSQL on 5432. Set the variables above in `docker-compose.yml` or your shell first.

## Tests

```bash
cd backend && ./mvnw test '-Dtest=!EcommerceApplicationTests'   # unit and controller tests, no database needed
cd backend && ./mvnw test                                        # also starts the full app; needs the database variables
cd frontend && npm test
```

## Deployment

GitHub Actions run on pushes to `main`:
- `.github/workflows/frontend.yml` (when `frontend/**` changes) builds the React app and uploads it to an S3 bucket.
- `.github/workflows/backend.yml` (when `backend/**` changes) builds the API, pushes a Docker image, and redeploys it on an EC2 server over SSH.

Both need repository secrets: `S3_BUCKET_NAME`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` for the frontend, `DOCKER_USERNAME`, `DOCKER_PASSWORD` and `DOCKER_IMAGE_NAME` for the backend, `EC2_HOST` and `EC2_KEY`. In production, set `FRONTEND_URL` to the live site, `AUTH_COOKIE_SAME_SITE=None` if the site and API are on different domains, and use a live Stripe key.

## Project layout

```
.
├── backend/       Spring Boot API (auth, products, cart, Stripe checkout, orders, wishlist, reviews)
├── frontend/      React app
├── ml_backend/    Optional Python search service
├── docs/          Feature specs, decision register (docs/decisions.md) and screenshots
└── docker-compose.yml
```

Architecture notes: [ARCHITECTURE.md](ARCHITECTURE.md).

## Known gaps

- Stock is checked before payment but not held during it: two customers can pay for the last unit at the same time. The second order is marked "needs attention" and has to be refunded from the Stripe dashboard.
- Orders have one status, Paid (no shipping or refund states yet), and there is no admin screen.
- The schema is managed by `ddl-auto=update`; move to Flyway migrations before changing existing columns.
- No limit on repeated sign-in attempts.

## Contributing

1. Fork the repo and create a branch: `git checkout -b feat/your-change`
2. Commit with a clear message, for example `feat(cart): …` or `fix: …`
3. Open a pull request saying what changed and how you tested it.

Questions: open an issue or contact [Ritesh Patel](https://github.com/Riteshpatel-ai).
