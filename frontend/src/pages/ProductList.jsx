import { useRef } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { LuFilterX, LuPackage, LuSearchX } from "react-icons/lu";
import { useCategories, useProducts } from "../hooks/useProducts";
import ProductGrid from "../components/Product/ProductGrid";
import FilterBar from "../components/Product/FilterBar";
import Pagination from "../components/Pagination";
import EmptyState from "../components/EmptyState";
import { useDocumentTitle } from "../hooks/useDocumentTitle";
import { activeFilterCount, readFilters, withFilter, withoutFilters } from "../lib/productFilters";

const PAGE_SIZE = 12;

/**
 * Catalogue page. With `search` it doubles as the search results page.
 * Page, category, price and sort live in the URL, so back/forward, reload and shared links keep them.
 */
function ProductList({ search = "" }) {
    const [params, setParams] = useSearchParams();
    const filters = readFilters(params);
    const { page } = filters;
    const { products, totalPages, totalItems, loading, error, reload } = useProducts({ ...filters, size: PAGE_SIZE, search });
    const categories = useCategories();
    const filtered = activeFilterCount(filters) > 0;

    const headingRef = useRef(null);
    useDocumentTitle(search ? `Results for "${search}"` : "All products");

    const setPage = (p) => {
        setParams(withFilter(params, "page", p > 0 ? String(p + 1) : ""));
        window.scrollTo({ top: 0, behavior: "smooth" });
        headingRef.current?.focus({ preventScroll: true });
    };
    const setFilter = (key, value) => setParams(withFilter(params, key, value));
    const clearFilters = () => setParams(withoutFilters(params));

    const empty = totalItems > 0 ? (
        <EmptyState
            icon={LuPackage}
            title="This page is empty"
            action={<button type="button" onClick={() => setPage(0)} className="btn-secondary">Go to the first page</button>}
        >
            There are only {totalPages} {totalPages === 1 ? "page" : "pages"} of products.
        </EmptyState>
    ) : filtered && (filters.category || filters.price) ? (
        <EmptyState
            icon={LuFilterX}
            title="No products match these filters"
            action={<button type="button" onClick={clearFilters} className="btn-secondary">Clear filters</button>}
        >
            Try another category or price range.
        </EmptyState>
    ) : search ? (
        <EmptyState
            icon={LuSearchX}
            title="No matches"
            action={<Link to="/products" className="btn-secondary">Browse all products</Link>}
        >
            Nothing matches “{search}”. Try a shorter word, or a category like supplements or equipment.
        </EmptyState>
    ) : (
        <EmptyState icon={LuPackage} title="The shop is empty">
            Products will appear here once they're added.
        </EmptyState>
    );

    return (
        <div className="container-page pt-10">
            <header className="mb-6 flex flex-wrap items-baseline justify-between gap-x-6 gap-y-2 border-b border-line pb-6 dark:border-line-dark">
                <h1 ref={headingRef} tabIndex={-1} className="text-4xl font-extrabold outline-none sm:text-5xl">
                    {search ? <>Results for “{search}”</> : "All products"}
                </h1>
                <p className="text-ink-soft tabular-nums dark:text-slate-400" aria-live="polite" aria-atomic="true">
                    {!loading && !error && (
                        <>
                            {totalItems} {totalItems === 1 ? "product" : "products"}
                            {totalPages > 1 && `, page ${page + 1} of ${totalPages}`}
                        </>
                    )}
                </p>
            </header>

            <FilterBar
                filters={filters}
                categories={categories}
                showCounts={!search}
                onChange={setFilter}
                onClear={clearFilters}
                totalItems={totalItems}
                loading={loading}
            />

            <ProductGrid products={products} loading={loading} error={error} onRetry={reload} empty={empty} />
            {!loading && !error && <Pagination page={page} totalPages={totalPages} onChange={setPage} />}
        </div>
    );
}

export default ProductList;
