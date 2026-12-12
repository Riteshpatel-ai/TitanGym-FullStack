import { useCallback, useEffect, useRef } from "react";
import { Link } from "react-router-dom";
import { FaRegHeart } from "react-icons/fa";
import Spinner from "../components/Spinner";
import AddToCartControls from "../components/Cart/AddToCartControls";
import { useWishlist } from "../context/WishlistContext";
import { formatINR } from "../currency";

const FALLBACK_IMG = "https://images.unsplash.com/photo-1599481238640-4c1288750d7a?ixlib=rb-4.0.3&ixid=MnwxMjA3fDB8MHxwaG90by1wYWdlfHx8fGVufDB8fHx8&auto=format&fit=crop&w=2664&q=80";

const focusRing = "focus:outline-none focus-visible:ring-2 focus-visible:ring-blue-500 focus-visible:ring-offset-2 " +
    "focus-visible:ring-offset-white dark:focus-visible:ring-offset-gray-800";

function StockBadge({ inStock }) {
    return inStock ? (
        <span className="inline-flex items-center rounded-full bg-green-100 px-2.5 py-0.5 text-xs font-medium text-green-800
            dark:bg-green-900/40 dark:text-green-300">
            In stock
        </span>
    ) : (
        <span className="inline-flex items-center rounded-full bg-gray-200 px-2.5 py-0.5 text-xs font-medium text-gray-700
            dark:bg-gray-700 dark:text-gray-200">
            Out of stock
        </span>
    );
}

function WishlistRow({ item, onRemove, removing, nameRef, removeRef }) {
    const product = item.product || {};
    const id = product.id ?? item.productId;
    const name = product.name || "Product";
    // Optimistic rows (just saved from a card) may not carry quantity yet; treat unknown as in stock.
    const inStock = product.quantity == null || product.quantity > 0;

    return (
        <li className="rounded-2xl bg-white dark:bg-gray-800 shadow-md p-4 sm:p-5
            flex flex-col gap-4 sm:flex-row sm:items-center">
            <div className="flex items-start gap-4 min-w-0 flex-1">
                {/* Decorative: the name link below is the one link to the product. */}
                <div className="h-24 w-24 sm:h-28 sm:w-28 shrink-0 overflow-hidden rounded-xl bg-gray-100 flex items-center justify-center">
                    <img src={product.imageUrl || FALLBACK_IMG} alt="" loading="lazy" className="h-full w-full object-contain" />
                </div>
                <div className="min-w-0 flex-1">
                    <h2 className="text-base sm:text-lg font-bold text-gray-800 dark:text-white">
                        <Link
                            ref={nameRef}
                            to={`/product/${id}`}
                            className={`rounded hover:text-blue-600 dark:hover:text-blue-400 break-words ${focusRing}`}
                        >
                            {name}
                        </Link>
                    </h2>
                    <p className="mt-1 text-sm font-medium text-gray-600 dark:text-gray-300">{formatINR(product.price)}</p>
                    <div className="mt-2">
                        <StockBadge inStock={inStock} />
                    </div>
                </div>
            </div>

            <div className="flex items-center justify-between gap-3 sm:justify-end sm:shrink-0">
                {inStock ? (
                    <AddToCartControls id={id} />
                ) : (
                    <button
                        type="button"
                        disabled
                        className="h-10 px-6 rounded bg-gray-200 text-gray-600 dark:bg-gray-700 dark:text-gray-300 cursor-not-allowed"
                    >
                        Out of stock
                    </button>
                )}
                <button
                    ref={removeRef}
                    type="button"
                    onClick={() => onRemove(item.productId)}
                    disabled={removing}
                    aria-label={`Remove ${name} from wishlist`}
                    className={`h-11 px-4 rounded text-sm font-medium text-red-700 hover:bg-red-50
                        dark:text-red-400 dark:hover:bg-red-900/30 disabled:opacity-50 ${focusRing}`}
                >
                    Remove
                </button>
            </div>
        </li>
    );
}

function Wishlist() {
    const { items, loading, loadFailed, count, remove, isPending, pending, reload } = useWishlist();
    const headingRef = useRef(null);
    const nameRefs = useRef(new Map());
    const removeRefs = useRef(new Map());
    // { removedId, targetId, moved }: where focus goes once the removed row leaves (WCAG 2.4.3).
    const focusPlan = useRef(null);

    const setRef = (map, id) => (el) => {
        if (el) map.current.set(id, el);
        else map.current.delete(id);
    };

    const handleRemove = useCallback(async (productId) => {
        const index = items.findIndex(item => item.productId === productId);
        const target = items[index + 1] ?? items[index - 1] ?? null;
        const plan = { removedId: productId, targetId: target?.productId ?? null, moved: false };
        focusPlan.current = plan;
        await remove(productId);
        // Success: nothing more to do. Failure: the row came back and the effect below refocuses it.
        if (focusPlan.current === plan && !plan.moved) focusPlan.current = null;
    }, [items, remove]);

    useEffect(() => {
        const plan = focusPlan.current;
        if (!plan) return;
        const present = items.some(item => item.productId === plan.removedId);
        if (!present && !plan.moved) {
            const target = plan.targetId != null ? nameRefs.current.get(plan.targetId) : null;
            (target || headingRef.current)?.focus();
            plan.moved = true;
        }
        else if (present && plan.moved) {
            // The remove failed and the row is back: return focus to its Remove button.
            const button = removeRefs.current.get(plan.removedId);
            if (button && !button.disabled) {
                button.focus();
                focusPlan.current = null;
            }
        }
        else if (!present && plan.moved && !pending.has(plan.removedId)) {
            focusPlan.current = null;
        }
    }, [items, pending]);

    if (loading && items.length === 0) {
        return <Spinner />;
    }

    return (
        <div className="max-w-4xl mx-auto px-4 py-8 sm:py-12">
            <header className="mb-6">
                <h1 ref={headingRef} tabIndex={-1} className="focus:outline-none text-2xl sm:text-3xl font-bold text-gray-900 dark:text-white">My wishlist</h1>
                {count > 0 && (
                    <p className="mt-1 text-sm text-gray-600 dark:text-gray-400">
                        {count === 1 ? "1 saved product" : `${count} saved products`}
                    </p>
                )}
            </header>

            {loadFailed && items.length === 0 ? (
                <section className="rounded-2xl bg-white dark:bg-gray-800 shadow-md px-6 py-12 text-center">
                    <h2 className="text-lg font-semibold text-gray-900 dark:text-white">Your wishlist didn't load</h2>
                    <p className="mt-2 text-sm text-gray-600 dark:text-gray-300">Check your connection, then try again.</p>
                    <button
                        type="button"
                        onClick={reload}
                        className={`mt-6 h-11 px-6 rounded bg-blue-600 text-white hover:bg-blue-700 ${focusRing}`}
                    >
                        Try again
                    </button>
                </section>
            ) : items.length === 0 ? (
                <section className="rounded-2xl bg-white dark:bg-gray-800 shadow-md px-6 py-12 text-center">
                    <FaRegHeart aria-hidden="true" className="mx-auto h-10 w-10 text-gray-400 dark:text-gray-500" />
                    <h2 className="mt-4 text-lg font-semibold text-gray-900 dark:text-white">Your wishlist is empty</h2>
                    <p className="mt-2 text-sm text-gray-600 dark:text-gray-300 max-w-sm mx-auto">
                        Tap the heart on any product to save it here for later.
                    </p>
                    <Link
                        to="/products"
                        className={`mt-6 inline-flex h-11 items-center px-6 rounded bg-blue-600 text-white hover:bg-blue-700 ${focusRing}`}
                    >
                        Browse products
                    </Link>
                </section>
            ) : (
                <ul className="flex flex-col gap-4" aria-label="Saved products">
                    {items.map(item => (
                        <WishlistRow
                            key={item.productId}
                            item={item}
                            onRemove={handleRemove}
                            removing={isPending(item.productId)}
                            nameRef={setRef(nameRefs, item.productId)}
                            removeRef={setRef(removeRefs, item.productId)}
                        />
                    ))}
                </ul>
            )}
        </div>
    );
}

export default Wishlist;
