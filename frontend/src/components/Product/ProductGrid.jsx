import { LuRotateCcw } from "react-icons/lu";
import ProductCard, { ProductCardSkeleton } from "./ProductCard";
import EmptyState from "../EmptyState";

/** Presentational grid: skeletons while loading, a retry on error, the cards otherwise. */
function ProductGrid({ products, loading, error, onRetry, skeletonCount = 8, empty }) {
    if (error) {
        return (
            <EmptyState
                icon={LuRotateCcw}
                title="Products didn't load"
                action={onRetry && <button type="button" onClick={onRetry} className="btn-secondary">Try again</button>}
            >
                {error}
            </EmptyState>
        );
    }

    if (!loading && products.length === 0) return empty || null;

    return (
        <ul
            className={`grid grid-cols-2 gap-x-4 gap-y-10 sm:gap-x-6 lg:grid-cols-4 ${loading ? "" : "animate-fade-in"}`}
            aria-busy={loading}
        >
            {loading
                ? Array.from({ length: skeletonCount }, (_, i) => (
                      <li key={i}>
                          <ProductCardSkeleton />
                      </li>
                  ))
                : products.map((product, i) => (
                      <li key={product.id}>
                          <ProductCard product={product} eager={i < 4} />
                      </li>
                  ))}
        </ul>
    );
}

export default ProductGrid;
