# UI overhaul: storefront redesign and UI bug fixes

Status: verified (local, mock API), not committed. Branch `feat/ui-overhaul`. Date: 15-Dec-2026.

## Why
The owner asked to "examine this project, find the flaws in the UI and make an advanced UI".

## Flaws found on `main` (audit of all 24 frontend source files)
| # | Flaw | Where (main) |
|---|---|---|
| F1 | Decrease at quantity 1 sent DELETE **and** PATCH 0 (race, error) | AddToCartControls |
| F2 | "Add" for an item already in cart sent the cart line id as `productId` | AddToCartControls |
| F3 | Adding appended a duplicate cart line (reproduced by test before the fix) | CartContext |
| F4 | Cart errors stored but never shown; search request had no error handling | CartContext, SearchBar |
| F5 | No sign-out anywhere; previous user's cart kept after sign-out | Navbar, CartContext |
| F6 | Home page was a README (tech stack, git clone), not a store | Home |
| F7 | Lorem ipsum on product list; detail page showed fake product + "$$99.99" on error | ProductListHeader, ProductDetailPage |
| F8 | Prices unformatted ("$1299.9") | everywhere |
| F9 | Full-screen flashing multi-colour spinner replaced the whole page | Spinner |
| F10 | Pagination: every page number rendered, emoji arrows, page not in URL | ProductGrid |
| F11 | Cart popup: no backdrop, no Escape, no focus handling, no item count badge | CartPopup, Navbar |
| F12 | Register sent users to /products, which bounced them to /login with no message | Register |
| F13 | Login: 1 s artificial delay, no busy state (double submit), password toggle not a button, no labels | Login |
| F14 | Checkout: success/cancel URLs hard-coded to the S3 site (broke every other host); no busy state; checkout possible with empty cart; no navbar | CheckOut, App |
| F15 | Global hidden scrollbars; no visible focus; dark/light icon inverted; CRA default meta/manifest | index.css, Navbar, index.html |
| F16 | No 404 route; no per-page titles; sign-in did not return to the page that asked for it | App, PrivateRoute |

## What was built
Design: price-tag (hang-tag) signature element; Bricolage Grotesque + Figtree; paper/ink/tag-yellow/cobalt palette; light and dark themes.

Owner decisions (15-Dec-2026):
- **D1** Brand shown to customers is **TitanGym** (`main` showed "H-Tag").
- **D2** Indian market: prices in rupees (`en-IN`, ₹1,29,990), checkout India-only (state list, 6-digit PIN, +91 10-digit mobile). Backend Stripe currency changed `cad` -> `inr` (`StripeService.java:51`) so the charged currency matches the shown one.
- **D3** The store sells gym products (equipment, supplements, gym wear, accessories); all copy and placeholders are gym-focused. The catalogue itself is database data: real gym products (with rupee prices and photos) must be added through the backend.
- **D4** (15-Dec-2026, owner: "update the backend also") Checkout is priced on the server: the browser sends only the delivery details; the server reads the cart and prices from the database, builds the Stripe return URLs from `app.frontend-url` (`FRONTEND_URL`), sends the India shipping address to Stripe, and `POST /api/v1/stripe/confirm` empties the cart only after Stripe says the session is paid. Optional `SEED_GYM_CATALOG=true` adds 14 gym products once.
- **D5** (15-Dec-2026, owner: "use photo from internet") Product photos: 13 free Unsplash photos (Unsplash License) in `frontend/public/assets/gym/`, sources in `CREDITS.md` there; photos fill their card frame.
- **D6** (15-Dec-2026, owner: "jwt laga de and session management bhi") Login sessions: see `docs/features/auth-sessions/spec.md`.
- **D7** (15-Dec-2026, owner: "take the screenshots, attach in README and update it") README rewritten for TitanGym; 9 screenshots in `docs/screenshots/` taken against the mock API.
All flaws F1-F16 fixed. Plus: toasts, skeleton loading, empty/error states with retry, search combobox with keyboard support, cart drawer (focus trap), URL-synced pagination, stock badges, per-page titles, skip link, reduced-motion support.

## Verification (verdicts)
| Check | Verdict | Ran on |
|---|---|---|
| Unit tests (3, cart logic; F3 reproduced failing before fix) | verified | branch working tree, 15-Dec |
| `CI=true npm run build` (warnings = errors) | verified | branch working tree, 15-Dec |
| Browser pass: login error/success, home, list, page 2, search keyboard, detail, dark mode, cart drawer, checkout validation, success page, mobile 390px, sign-out | verified | localhost:3005 against mock API (scratchpad `mock-api.js`) |
| Against the real Spring backend + Postgres + Stripe | not-run | backend needs DB and Stripe secrets |

Merge gate: react-reviewer (2 medium, 4 low), a11y-architect (4 high, 8 medium, 4 low), security-reviewer (1 new low). All frontend findings fixed and re-verified in the browser, except the items below.

## Open items (not in this change)
1. **CRITICAL, pre-existing, backend:** `StripeService.java:52` charges the price the browser sends; a user can pay 1 cent. Fix: send cart line ids; the server reads prices from the DB.
2. **MEDIUM, pre-existing, backend:** `StripeService.java:40-41` accepts any success/cancel URL (open redirect via Stripe). Fix: build them server-side from config.
3. Backend never clears the cart after payment (needs a Stripe webhook).
4. Checkout collects name/email/phone/address but they are not sent anywhere (pre-existing). Owner decision: send them to the backend/Stripe, or remove the form (Stripe Checkout can collect them).
5. Google Fonts load from Google (privacy note); self-host if needed.
7. Product data in the database must be gym products priced in rupees; the five images in `frontend/public/assets` are electronics plus one shoe. Products without a photo show a dumbbell placeholder.
6. Merging `frontend/**` to `main` runs `.github/workflows/frontend.yml`: build and **deploy to the S3 bucket** (secrets `S3_BUCKET_NAME`, `AWS_*`).
