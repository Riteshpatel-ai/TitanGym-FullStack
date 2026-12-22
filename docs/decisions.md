# TitanGym decision register
One row per owner question or decision. Search by module before answering, designing or asking (global CLAUDE.md §6a).

## Open owner asks
| Ask | First asked | Times asked | State | Branch / PR |
|---|---|---|---|---|
| Wishlist feature (trial of the /feature workflow) | 2026-12-12 | 1 | PR open: converged, merge gate passed; waiting for owner merge | feat/wishlist, PR #1 |
| **Cart quantity buttons broken (owner, live):** on the 2nd item only + works, - does not; - at quantity 1 throws an error. Seen in logs as 400 on `/api/v1/cart/add`; suspected `AddToCartControls.jsx:18` (cart item id sent instead of product id). | 2026-12-12 | 1 | fixed and verified (symptom replayed in browser); waiting for owner merge | fix/cart-quantity-controls, PR #2 |
| Product admin endpoints unprotected: any signed-in user can POST/PUT/DELETE `/api/v1/products` (`ProductController.java`, no role check); a delete now also clears that product from every cart and wishlist. Found by the wishlist security review (pre-existing, HIGH). Needs an ADMIN role: who is admin is an owner decision. | 2026-12-12 | 0 (found by us) | fixed on feat/ui-overhaul: users get a role (USER/ADMIN); product writes need ADMIN; admins named by env `ADMIN_USERNAMES` (decided by standard 15-Dec-2026) | feat/ui-overhaul |
| Price mismatch: catalog shows price x83 (`ProductService.java:146`), cart and Stripe checkout use the raw price (`CartMapper.java:19`, `CheckOut.jsx:42`). Found by the wishlist architect; money bug. | 2026-12-12 | 0 (found by us) | fixed on feat/ui-overhaul: rupees stored and charged everywhere, existing prices converted once x83 (D-008) | feat/ui-overhaul |

## Decisions
| ID | Date | Module | Question / decision | Answer | Status | Source |
|---|---|---|---|---|---|---|
| D-001 | 2026-12-12 | repo | What to do with the uncommitted Java 25->21 revert on `appmod/java-upgrade-20261003051411`? | Kept aside in `git stash` ("owner 12-Dec-2026: Java 25->21 revert ..."); feature work branches from `main`. | decided | owner, chat 12-Dec-2026 |
| D-002 | 2026-12-12 | wishlist | Which feature to use for the first /feature trial? | Wishlist (M/L, no payment risk). | decided | owner, chat 12-Dec-2026 |
| D-004 | 2026-12-12 | wishlist | Approve the architect blueprint (`docs/features/wishlist/blueprint.md`)? | Approved: build it. | decided | owner, chat 12-Dec-2026 |
| D-005 | 2026-12-12 | cart/checkout | Price mismatch (catalog x83 vs cart/Stripe raw): when to fix? | Separate /bugfix on its own branch after the wishlist; wishlist shows prices like the catalog (x83). | decided | owner, chat 12-Dec-2026 |
| D-003 | 2026-12-12 | wishlist | Wishlist defaults (one list per user, server-side, newest first, adding to cart keeps the item, out-of-stock items stay visible) | Decided by standard; listed as assumptions in `docs/features/wishlist/spec.md`. Owner can override. | decided (default) | spec Assumptions |
| D-006 | 2026-12-15 | UI | Brand, market, catalogue | TitanGym, India only (INR, +91, PIN, states), gym products. | decided | owner, chat 15-Dec-2026 |
| D-007 | 2026-12-15 | shop | Which features to add with the Spring Boot upgrade? | All four: orders, filters and sort, wishlist, reviews; Spring Boot latest 3.5.x (3.5.16). Plus JWT with session management, stock check before payment, account page with orders. | decided | owner, chat 15-Dec-2026 |
| D-008 | 2026-12-15 | cart/checkout | Prices when merging feat/ui-overhaul with main | Convert existing prices once x83 to rupees on the next deploy (recorded, never twice); rupees everywhere after that. | decided | owner, chat 15-Dec-2026 |
| D-009 | 2026-12-15 | wishlist | Two wishlist implementations (main PR #1 vs feat/ui-overhaul) | Keep feat/ui-overhaul's (integrated with account, reviews, optimistic UI); its FR-007/FR-010 from main's spec ported. Keep Coach AI, restyled, at /coach-ai; after sign-in users return to the page they came from. | decided (by standard) | docs/features/shop-features/spec.md D6 |
| D-010 | 2026-12-14 | CI/CD | Auto-deploy on merge to main? | No: both deploy workflows start by hand only (`workflow_dispatch`). | decided | owner, chat 14-Dec-2026 (was D-008 in an uncommitted local copy) |
| D-011 | 2026-12-23 | CI/CD | Automatic tests before a merge? | Yes: `.github/workflows/tests.yml` runs all backend and frontend tests on every pull request and on main, and fails when fewer tests run than the recorded floor (248 / 47). | decided | owner, chat 23-Dec-2026 |
