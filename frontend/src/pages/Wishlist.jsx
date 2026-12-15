import { useRef, useState } from "react";
import { Link } from "react-router-dom";
import { LuHeart, LuRotateCcw, LuShoppingBag, LuX } from "react-icons/lu";
import { useWishlist } from "../context/WishlistContext";
import { useCart } from "../context/CartContext";
import { useToast } from "../context/ToastContext";
import { useDocumentTitle } from "../hooks/useDocumentTitle";
import EmptyState from "../components/EmptyState";
import PriceTag from "../components/PriceTag";
import ProductImage from "../components/ProductImage";
import StarRating from "../components/Reviews/StarRating";
import { formatCategory } from "../lib/format";

/** `onGone` runs after the row is removed, so focus can move somewhere that still exists. */
function WishlistRow({ product, onGone }) {
    const { remove } = useWishlist();
    const { cartItems, addCartItem, isPending, loading: cartLoading, error: cartError } = useCart();
    const toast = useToast();
    const [moving, setMoving] = useState(false);
    const soldOut = typeof product.quantity === "number" && product.quantity <= 0;
    const inCart = cartItems.some((i) => i.product?.id === product.id);

    const moveToCart = async () => {
        setMoving(true);
        // The cart API sets the quantity, so a product already in the cart is left as it is.
        const ok = inCart || (await addCartItem(product.id));
        if (ok && (await remove(product.id))) {
            toast.success(`${product.name} moved to your cart.`);
            onGone();
        } else {
            setMoving(false);
        }
    };

    const busy = moving || isPending(`p${product.id}`);
    return (
        <li className="flex gap-4 py-6 sm:gap-6">
            <Link to={`/product/${product.id}`} className="shrink-0 rounded-xl" tabIndex={-1} aria-hidden>
                <ProductImage
                    src={product.imageUrl}
                    alt=""
                    className="h-24 w-24 rounded-xl border border-line sm:h-32 sm:w-32 dark:border-line-dark"
                />
            </Link>
            <div className="flex min-w-0 flex-1 flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                <div className="min-w-0">
                    {product.category && <p className="text-sm text-ink-faint">{formatCategory(product.category)}</p>}
                    <h2 className="mt-0.5 font-sans text-base font-semibold leading-snug sm:text-lg">
                        <Link to={`/product/${product.id}`} className="rounded hover:text-cobalt dark:hover:text-cobalt-light">
                            {product.name}
                        </Link>
                    </h2>
                    {product.reviewCount > 0 && product.averageRating != null && (
                        <StarRating rating={product.averageRating} count={product.reviewCount} size="sm" compact className="mt-1" />
                    )}
                    <div className="mt-3 flex items-center gap-3">
                        <PriceTag value={product.price} size="sm" holeClass="bg-paper dark:bg-paper-dark" />
                        {soldOut && <span id={`sold-out-${product.id}`} className="text-sm font-medium text-danger dark:text-danger-light">Sold out</span>}
                    </div>
                </div>
                <div className="flex shrink-0 flex-wrap gap-2">
                    <button
                        type="button"
                        onClick={moveToCart}
                        disabled={busy || soldOut || cartLoading || !!cartError}
                        className="btn-primary h-11 px-4 text-sm"
                        aria-label={`Move ${product.name} to cart`}
                        aria-describedby={soldOut ? `sold-out-${product.id}` : undefined}
                    >
                        <LuShoppingBag className="h-4 w-4" aria-hidden />
                        {busy ? "Moving…" : "Move to cart"}
                    </button>
                    <button
                        type="button"
                        onClick={async () => {
                            if (await remove(product.id)) {
                                toast.success(`${product.name} removed from your wishlist.`);
                                onGone();
                            }
                        }}
                        disabled={moving}
                        className="btn-ghost h-11 px-3 text-sm"
                        aria-label={`Remove ${product.name} from wishlist`}
                    >
                        <LuX className="h-4 w-4" aria-hidden />
                        Remove
                    </button>
                </div>
            </div>
        </li>
    );
}

function Wishlist() {
    const { items, count, loaded, loading, error, reload } = useWishlist();
    useDocumentTitle("Wishlist");
    const headingRef = useRef(null);
    const focusHeading = () => headingRef.current?.focus();

    let body;
    if (error && !loaded) {
        body = (
            <EmptyState
                icon={LuRotateCcw}
                title="Your wishlist didn't load"
                action={<button type="button" onClick={reload} className="btn-secondary">Try again</button>}
            >
                {error}
            </EmptyState>
        );
    } else if (!loaded || (loading && items.length === 0)) {
        body = (
            <div aria-hidden className="divide-y divide-line dark:divide-line-dark">
                {[0, 1, 2].map((i) => (
                    <div key={i} className="flex gap-4 py-6">
                        <div className="skeleton h-24 w-24 rounded-xl sm:h-32 sm:w-32" />
                        <div className="flex-1 space-y-2 pt-1">
                            <div className="skeleton h-3.5 w-20" />
                            <div className="skeleton h-5 w-2/3" />
                            <div className="skeleton h-7 w-24" />
                        </div>
                    </div>
                ))}
            </div>
        );
    } else if (items.length === 0) {
        body = (
            <EmptyState
                icon={LuHeart}
                title="Your wishlist is empty"
                action={<Link to="/products" className="btn-primary">Browse products</Link>}
            >
                Press the heart on any product to save it here for later.
            </EmptyState>
        );
    } else {
        body = (
            <ul className="divide-y divide-line dark:divide-line-dark">
                {items.map((p) => (
                    <WishlistRow key={p.id} product={p} onGone={focusHeading} />
                ))}
            </ul>
        );
    }

    return (
        <div className="container-page max-w-4xl pt-10">
            <header className="mb-4 flex flex-wrap items-baseline justify-between gap-x-6 gap-y-2 border-b border-line pb-6 dark:border-line-dark">
                <h1 ref={headingRef} tabIndex={-1} className="text-4xl font-extrabold outline-none sm:text-5xl">Wishlist</h1>
                {loaded && count > 0 && (
                    <p className="text-ink-soft tabular-nums dark:text-ink-soft-dark">
                        {count} {count === 1 ? "product" : "products"} saved
                    </p>
                )}
            </header>
            <div aria-busy={!loaded && !error}>{body}</div>
        </div>
    );
}

export default Wishlist;
