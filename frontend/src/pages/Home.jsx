import { Link, useNavigate } from "react-router-dom";
import { useState } from "react";
import { LuDumbbell, LuSearch } from "react-icons/lu";
import { useProducts } from "../hooks/useProducts";
import ProductGrid from "../components/Product/ProductGrid";
import ProductImage from "../components/ProductImage";
import PriceTag from "../components/PriceTag";
import AddToCartControls from "../components/Cart/AddToCartControls";
import { formatCategory } from "../lib/format";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

function HeroSearch() {
    const [q, setQ] = useState("");
    const navigate = useNavigate();
    return (
        <form
            role="search"
            aria-label="Hero"
            className="mt-8 flex max-w-md gap-2"
            onSubmit={(e) => {
                e.preventDefault();
                if (q.trim()) navigate(`/search?q=${encodeURIComponent(q.trim())}`);
            }}
        >
            <label htmlFor="hero-search" className="sr-only">Search products</label>
            <div className="relative flex-1">
                <LuSearch className="pointer-events-none absolute left-3.5 top-1/2 h-5 w-5 -translate-y-1/2 text-ink-faint" aria-hidden />
                <input
                    id="hero-search"
                    type="search"
                    value={q}
                    onChange={(e) => setQ(e.target.value)}
                    placeholder="Dumbbells, protein, yoga mat…"
                    className="field h-12 pl-11 text-base"
                />
            </div>
            <button type="submit" className="btn-primary h-12">Search</button>
        </form>
    );
}

function Hero({ product, loading }) {
    return (
        <section className="container-page grid grid-cols-1 items-center gap-10 pb-16 pt-10 md:grid-cols-[minmax(0,1.25fr)_minmax(0,1fr)] md:pt-16 lg:gap-16">
            <div>
                <h1 className="text-[2.75rem] font-extrabold leading-[1.02] sm:text-6xl lg:text-[4rem]">
                    Train hard.
                    <br />
                    The price is on the tag.
                </h1>
                <p className="mt-5 max-w-md text-lg text-ink-soft dark:text-slate-400">
                    Weights, supplements, gym wear and accessories for every workout. What you see is what you pay, and checkout runs through Stripe.
                </p>
                <HeroSearch />
                <Link to="/products" className="mt-4 inline-block font-semibold text-cobalt underline-offset-4 hover:underline dark:text-cobalt-light">
                    Or browse every product
                </Link>
            </div>

            {loading ? (
                <div className="skeleton aspect-[4/3.4] w-full rounded-2xl" />
            ) : product ? (
                <div className="relative">
                    <Link to={`/product/${product.id}`} className="block rounded-2xl" aria-label={product.name}>
                        <ProductImage
                            src={product.imageUrl}
                            alt={product.name}
                            eager
                            className="aspect-[4/3.4] rounded-2xl border border-line shadow-[0_30px_60px_-30px_rgba(24,32,51,0.35)] dark:border-line-dark"
                            imgClassName=""
                        />
                    </Link>
                    {/* The one moment of motion on the site: the tag swings in on load. */}
                    <div className="absolute -left-3 top-8 sm:-left-6">
                        <span className="absolute -left-6 top-1/2 h-px w-6 bg-ink/40 dark:bg-white/40" aria-hidden />
                        <PriceTag value={product.price} size="lg" holeClass="bg-paper dark:bg-paper-dark" swing />
                    </div>
                    <div className="mt-4 flex items-center justify-between gap-4">
                        <div className="min-w-0">
                            <p className="text-sm text-ink-faint">Newest in {formatCategory(product.category) || "the shop"}</p>
                            <p className="truncate font-display text-xl font-bold">{product.name}</p>
                        </div>
                        <AddToCartControls product={product} />
                    </div>
                </div>
            ) : null}
        </section>
    );
}

function Home() {
    useDocumentTitle("");
    const { products, loading, error, reload } = useProducts({ page: 0, size: 12 });
    const [featured, ...rest] = products;
    const newIn = rest.slice(0, 8);
    const categories = [...new Set(products.map((p) => p.category).filter(Boolean))];

    return (
        <>
            <Hero product={featured} loading={loading} />

            {categories.length > 1 && (
                <section className="container-page" aria-labelledby="shop-by">
                    <h2 id="shop-by" className="sr-only">Shop by category</h2>
                    <ul className="flex flex-wrap gap-2">
                        {categories.map((c) => (
                            <li key={c}>
                                <Link
                                    to={`/search?q=${encodeURIComponent(c)}`}
                                    className="inline-flex h-10 items-center rounded-full border border-line bg-surface px-4 text-sm font-semibold hover:border-ink dark:border-line-dark dark:bg-surface-dark dark:hover:border-white"
                                >
                                    {formatCategory(c)}
                                </Link>
                            </li>
                        ))}
                    </ul>
                </section>
            )}

            <section className="container-page mt-10" aria-labelledby="coach-teaser">
                <div className="panel flex flex-col gap-4 p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
                    <div className="flex items-start gap-4">
                        <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-tag text-ink" aria-hidden>
                            <LuDumbbell className="h-5 w-5" />
                        </span>
                        <div>
                            <h2 id="coach-teaser" className="text-xl font-bold">Not sure what you need?</h2>
                            <p className="mt-1 text-ink-soft dark:text-ink-soft-dark">
                                Tell Coach AI your goal and it picks gear from the shop for you.
                            </p>
                        </div>
                    </div>
                    <Link to="/coach-ai" className="btn-secondary shrink-0">Ask Coach AI</Link>
                </div>
            </section>

            <section className="container-page mt-14" aria-labelledby="new-in">
                <div className="mb-6 flex items-end justify-between gap-4">
                    <h2 id="new-in" className="text-3xl font-bold">More in the shop</h2>
                    <Link to="/products" className="shrink-0 font-semibold text-cobalt underline-offset-4 hover:underline dark:text-cobalt-light">
                        See all
                    </Link>
                </div>
                <ProductGrid products={newIn} loading={loading} error={error} onRetry={reload} skeletonCount={4} />
            </section>
        </>
    );
}

export default Home;
