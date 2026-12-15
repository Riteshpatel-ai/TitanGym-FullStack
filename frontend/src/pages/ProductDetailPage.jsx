import { useCallback, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { LuArrowLeft, LuLock, LuPackageX, LuRotateCcw } from "react-icons/lu";
import { useProduct } from "../hooks/useProducts";
import AddToCartControls from "../components/Cart/AddToCartControls";
import PriceTag from "../components/PriceTag";
import ProductImage from "../components/ProductImage";
import EmptyState from "../components/EmptyState";
import WishlistButton from "../components/WishlistButton";
import StarRating from "../components/Reviews/StarRating";
import ProductReviews from "../components/Reviews/ProductReviews";
import { formatCategory } from "../lib/format";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

function Stock({ stock }) {
    if (typeof stock !== "number") return null;
    const [dot, text] =
        stock <= 0 ? ["bg-danger-vivid", "Sold out"]
        : stock <= 5 ? ["bg-warning-vivid", `Only ${stock} left`]
        : ["bg-success-vivid", "In stock"];
    return (
        <p className="flex items-center gap-2 text-sm font-medium">
            <span className={`h-2 w-2 rounded-full ${dot}`} aria-hidden />
            {text}
        </p>
    );
}

function DetailSkeleton() {
    return (
        <div className="grid gap-10 md:grid-cols-2" aria-hidden>
            <div className="skeleton aspect-square rounded-2xl" />
            <div className="space-y-4 pt-4">
                <div className="skeleton h-4 w-24" />
                <div className="skeleton h-10 w-3/4" />
                <div className="skeleton h-14 w-40" />
                <div className="skeleton h-24 w-full" />
                <div className="skeleton h-11 w-full rounded-lg" />
            </div>
        </div>
    );
}

function ProductDetailPage() {
    const { id } = useParams();
    const navigate = useNavigate();
    const location = useLocation();
    const { product, loading, error, notFound, reload } = useProduct(id);
    useDocumentTitle(product?.name || (notFound ? "Product not found" : "Product"));
    // The reviews section reports the latest average, so the header updates after the user posts a review.
    const [summary, setSummary] = useState(null);
    const onSummary = useCallback((s) => setSummary(s), []);
    const fresh = summary && product && summary.productId === product.id ? summary : null;
    const averageRating = fresh ? fresh.averageRating : product?.averageRating;
    const reviewCount = fresh ? fresh.reviewCount : product?.reviewCount;

    return (
        <div className="container-page pt-6">
            <button
                type="button"
                // "default" means this page was the first one opened in the app: there's nowhere in-app to go back to.
                onClick={() => (location.key !== "default" ? navigate(-1) : navigate("/products"))}
                className="btn-ghost -ml-3 mb-6 h-9 px-3 text-sm"
            >
                <LuArrowLeft className="h-4 w-4" aria-hidden />
                Back
            </button>

            {loading ? (
                <DetailSkeleton />
            ) : notFound ? (
                <EmptyState icon={LuPackageX} title="Product not found" action={<Link to="/products" className="btn-primary">Browse products</Link>}>
                    It may have been removed, or the link is wrong.
                </EmptyState>
            ) : error ? (
                <EmptyState
                    icon={LuRotateCcw}
                    title="This product didn't load"
                    action={<button type="button" onClick={reload} className="btn-secondary">Try again</button>}
                >
                    {error}
                </EmptyState>
            ) : (
                <article className="grid gap-10 md:grid-cols-2 lg:gap-16">
                    <ProductImage
                        src={product.imageUrl}
                        alt={product.name}
                        eager
                        className="aspect-square rounded-2xl border border-line dark:border-line-dark"
                        fit="cover"
                    />

                    <div className="md:pt-4">
                        {product.category && (
                            <Link
                                to={`/products?category=${encodeURIComponent(product.category)}`}
                                className="text-sm font-medium text-ink-faint hover:text-ink dark:hover:text-white"
                            >
                                {formatCategory(product.category)}
                            </Link>
                        )}
                        <h1 className="mt-2 text-4xl font-extrabold sm:text-5xl">{product.name}</h1>
                        {reviewCount > 0 && averageRating != null ? (
                            <a href="#reviews" className="mt-3 inline-flex rounded-lg hover:underline">
                                <StarRating rating={averageRating} count={reviewCount} />
                            </a>
                        ) : (
                            <p className="mt-3 text-sm text-ink-faint">No reviews yet</p>
                        )}

                        <div className="mt-6 flex items-center gap-5">
                            <PriceTag value={product.price} size="lg" holeClass="bg-paper dark:bg-paper-dark" />
                            <Stock stock={product.quantity} />
                        </div>

                        {product.description && (
                            <p className="mt-8 max-w-prose text-lg leading-relaxed text-ink-soft dark:text-slate-300">
                                {product.description}
                            </p>
                        )}

                        <div className="mt-8 flex max-w-sm items-center gap-3">
                            <div className="flex-1">
                                <AddToCartControls product={product} block />
                            </div>
                            <WishlistButton product={product} />
                        </div>

                        <p className="mt-8 flex items-center gap-2 border-t border-line pt-6 text-sm text-ink-soft dark:border-line-dark dark:text-ink-soft-dark">
                            <LuLock className="h-4 w-4" aria-hidden />
                            Secure payment through Stripe. Card details never touch our servers.
                        </p>
                    </div>
                </article>
            )}
            {product && <ProductReviews key={product.id} productId={product.id} onSummary={onSummary} />}
        </div>
    );
}

export default ProductDetailPage;
