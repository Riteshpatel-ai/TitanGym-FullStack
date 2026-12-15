import { LuHeart } from "react-icons/lu";
import { useWishlist } from "../context/WishlistContext";

/**
 * Heart toggle. `overlay` sits on a product photo (white disc); the default sits on the page.
 * The label names the action, aria-pressed carries the state.
 */
function WishlistButton({ product, overlay = false, className = "" }) {
    const { isWishlisted, toggle } = useWishlist();
    if (!product?.id) return null;
    const saved = isWishlisted(product);
    const label = saved ? "Remove from wishlist" : "Save to wishlist";
    return (
        <button
            type="button"
            onClick={() => toggle(product)}
            aria-pressed={saved}
            aria-label={label}
            title={label}
            className={`inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full transition-[color,background-color,transform] duration-150 active:scale-95 ${
                overlay
                    ? "bg-white/90 text-ink shadow-[0_1px_3px_rgba(24,32,51,0.18)] hover:bg-white"
                    : "border border-line bg-surface text-ink-soft hover:border-ink-faint hover:text-ink dark:border-line-dark dark:bg-surface-dark dark:text-slate-300 dark:hover:text-white"
            } ${className}`}
        >
            <LuHeart
                className={`h-5 w-5 ${saved ? "fill-danger-vivid text-danger-vivid dark:fill-danger-light dark:text-danger-light" : ""}`}
                aria-hidden
            />
        </button>
    );
}

export default WishlistButton;
