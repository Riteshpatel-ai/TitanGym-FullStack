import { FaHeart, FaRegHeart } from "react-icons/fa";
import { useWishlist } from "../../context/WishlistContext";

/**
 * Save / unsave toggle for one product. Needs at least { id, name }; pass the
 * rest of the product (imageUrl, price, ...) so the wishlist page can show it
 * before the server answers.
 */
function WishlistHeartButton({ product, className = "" }) {
    const { isSaved, isPending, toggle } = useWishlist();
    const id = product?.id;
    if (id == null) return null;

    const saved = isSaved(id);
    const busy = isPending(id);
    const name = product.name || "this product";
    const Icon = saved ? FaHeart : FaRegHeart;

    return (
        <button
            type="button"
            onClick={() => toggle(product)}
            aria-pressed={saved}
            aria-busy={busy || undefined}
            // Constant name; aria-pressed carries the saved state (WCAG 4.1.2).
            aria-label={`Save ${name} to wishlist`}
            title="Save to wishlist"
            className={`inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full
                bg-white/90 dark:bg-gray-800/90 shadow-md
                hover:bg-white dark:hover:bg-gray-700
                focus:outline-none focus-visible:ring-2 focus-visible:ring-blue-500
                focus-visible:ring-offset-2 focus-visible:ring-offset-white dark:focus-visible:ring-offset-gray-900
                transition-transform duration-150 active:scale-90 motion-reduce:transition-none motion-reduce:active:scale-100
                ${busy ? "cursor-wait" : ""} ${className}`}
        >
            <Icon
                aria-hidden="true"
                className={`h-5 w-5 ${saved ? "text-red-600 dark:text-red-500" : "text-gray-600 dark:text-gray-300"}`}
            />
        </button>
    );
}

export default WishlistHeartButton;
