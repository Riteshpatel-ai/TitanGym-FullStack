# TitanGym decision register
One row per owner question or decision. Search by module before answering, designing or asking (global CLAUDE.md §6a).

## Open owner asks
| Ask | First asked | Times asked | State | Branch / PR |
|---|---|---|---|---|
| Wishlist feature (trial of the /feature workflow) | 2026-12-12 | 1 | building (blueprint approved D-004) | feat/wishlist |
| Product admin endpoints unprotected: any signed-in user can POST/PUT/DELETE `/api/v1/products` (`ProductController.java`, no role check); a delete now also clears that product from every cart and wishlist. Found by the wishlist security review (pre-existing, HIGH). Needs an ADMIN role: who is admin is an owner decision. | 2026-12-12 | 0 (found by us) | open: needs owner decision | - |
| Cart "Add to cart" on an item already in the cart returns 400: `AddToCartControls.jsx:18` sends the cart item id instead of the product id (pre-existing, seen live 2026-12-12). | 2026-12-12 | 0 (found by us) | queued: fold into the D-005 cart /bugfix | - |
| Price mismatch: catalog shows price x83 (`ProductService.java:146`), cart and Stripe checkout use the raw price (`CartMapper.java:19`, `CheckOut.jsx:42`). Found by the wishlist architect; money bug. | 2026-12-12 | 0 (found by us) | queued: /bugfix after wishlist (D-005) | - |

## Decisions
| ID | Date | Module | Question / decision | Answer | Status | Source |
|---|---|---|---|---|---|---|
| D-001 | 2026-12-12 | repo | What to do with the uncommitted Java 25->21 revert on `appmod/java-upgrade-20261003051411`? | Kept aside in `git stash` ("owner 12-Dec-2026: Java 25->21 revert ..."); feature work branches from `main`. | decided | owner, chat 12-Dec-2026 |
| D-002 | 2026-12-12 | wishlist | Which feature to use for the first /feature trial? | Wishlist (M/L, no payment risk). | decided | owner, chat 12-Dec-2026 |
| D-004 | 2026-12-12 | wishlist | Approve the architect blueprint (`docs/features/wishlist/blueprint.md`)? | Approved: build it. | decided | owner, chat 12-Dec-2026 |
| D-005 | 2026-12-12 | cart/checkout | Price mismatch (catalog x83 vs cart/Stripe raw): when to fix? | Separate /bugfix on its own branch after the wishlist; wishlist shows prices like the catalog (x83). | decided | owner, chat 12-Dec-2026 |
| D-003 | 2026-12-12 | wishlist | Wishlist defaults (one list per user, server-side, newest first, adding to cart keeps the item, out-of-stock items stay visible) | Decided by standard; listed as assumptions in `docs/features/wishlist/spec.md`. Owner can override. | decided (default) | spec Assumptions |
