import { Link } from "react-router-dom";
import AddToCartControls from "../Cart/AddToCartControls";
import PriceTag from "../PriceTag";
import ProductImage from "../ProductImage";
import WishlistButton from "../WishlistButton";
import StarRating from "../Reviews/StarRating";
import { formatCategory } from "../../lib/format";

function StockNote({ stock }) {
    if (typeof stock !== "number") return null;
    // Sold out is already shown on the disabled button.
    if (stock <= 0) return null;
    if (stock <= 5) return <span className="text-sm font-medium text-amber-700 dark:text-amber-400">Only {stock} left</span>;
    return null;
}

/**
 * Product tile. The whole image + title is one link; the cart control and the heart sit outside it
 * so pressing them never navigates.
 */
function ProductCard({ product, eager = false }) {
    const { id, name, description, imageUrl, price, category, quantity, averageRating, reviewCount } = product;
    return (
        <article className="group relative flex h-full flex-col">
            <Link to={`/product/${id}`} className="block rounded-xl">
                <div className="relative">
                    <ProductImage
                        src={imageUrl}
                        alt={name}
                        eager={eager}
                        className="aspect-square rounded-xl border border-line dark:border-line-dark"
                        imgClassName="transition-transform duration-300 group-hover:scale-[1.04]"
                    />
                    <PriceTag value={price} size="sm" holeClass="bg-white" className="absolute left-3 top-3" />
                </div>
                <div className="mt-3 px-0.5">
                    {category && <p className="text-sm text-ink-faint">{formatCategory(category)}</p>}
                    <h3 className="mt-0.5 line-clamp-2 font-sans text-base font-semibold leading-snug text-ink group-hover:text-cobalt dark:text-white dark:group-hover:text-cobalt-light">
                        {name}
                    </h3>
                    {reviewCount > 0 && averageRating != null && (
                        <StarRating rating={averageRating} count={reviewCount} size="sm" compact className="mt-1" />
                    )}
                    {description && (
                        <p className="mt-1 line-clamp-2 text-sm text-ink-soft dark:text-slate-400">{description}</p>
                    )}
                </div>
            </Link>
            <WishlistButton product={product} overlay className="absolute right-2.5 top-2.5" />
            <div className="mt-auto flex items-center justify-between gap-2 px-0.5 pt-4">
                <AddToCartControls product={product} size="sm" />
                <StockNote stock={quantity} />
            </div>
        </article>
    );
}

export function ProductCardSkeleton() {
    return (
        <div aria-hidden>
            <div className="skeleton aspect-square rounded-xl" />
            <div className="skeleton mt-3 h-3.5 w-1/4" />
            <div className="skeleton mt-2 h-4 w-3/4" />
            <div className="skeleton mt-2 h-3.5 w-full" />
            <div className="skeleton mt-4 h-9 w-32 rounded-lg" />
        </div>
    );
}

export default ProductCard;
