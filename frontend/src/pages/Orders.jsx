import { useRef } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { LuReceipt, LuRotateCcw } from "react-icons/lu";
import { useDocumentTitle } from "../hooks/useDocumentTitle";
import EmptyState from "../components/EmptyState";
import Pagination from "../components/Pagination";
import OrderRow from "../components/OrderRow";
import { useOrders } from "../hooks/useOrders";
import { readPage } from "../lib/paging";

const PAGE_SIZE = 10;

function OrdersSkeleton() {
    return (
        <ul aria-hidden className="space-y-3">
            {[0, 1, 2].map((i) => (
                <li key={i} className="panel flex items-center gap-4 p-4">
                    <div className="skeleton h-16 w-16 rounded-lg" />
                    <div className="flex-1 space-y-2">
                        <div className="skeleton h-4 w-32" />
                        <div className="skeleton h-3.5 w-48" />
                    </div>
                    <div className="skeleton h-6 w-20" />
                </li>
            ))}
        </ul>
    );
}

/** The signed-in customer's orders, newest first. The page number lives in the URL. */
function Orders() {
    const [params, setParams] = useSearchParams();
    const page = readPage(params);
    const { orders, totalPages, totalItems, loading, error, reload } = useOrders({ page, size: PAGE_SIZE });
    const headingRef = useRef(null);
    useDocumentTitle("Your orders");

    const setPage = (p) => {
        const next = new URLSearchParams(params);
        if (p > 0) next.set("page", String(p + 1));
        else next.delete("page");
        setParams(next);
        window.scrollTo({ top: 0, behavior: "smooth" });
        headingRef.current?.focus({ preventScroll: true });
    };

    let body;
    if (error) {
        body = (
            <EmptyState
                icon={LuRotateCcw}
                title="Your orders didn't load"
                action={<button type="button" onClick={reload} className="btn-secondary">Try again</button>}
            >
                {error}
            </EmptyState>
        );
    } else if (loading && orders.length === 0) {
        body = <OrdersSkeleton />;
    } else if (orders.length === 0) {
        body = totalItems > 0 ? (
            <EmptyState
                icon={LuReceipt}
                title="This page is empty"
                action={<button type="button" onClick={() => setPage(0)} className="btn-secondary">Go to the first page</button>}
            />
        ) : (
            <EmptyState
                icon={LuReceipt}
                title="No orders yet"
                action={<Link to="/products" className="btn-primary">Browse products</Link>}
            >
                When you buy something, your order and its receipt show up here.
            </EmptyState>
        );
    } else {
        body = (
            <ul className={`space-y-3 ${loading ? "opacity-60" : ""}`}>
                {orders.map((o) => (
                    <li key={o.id}>
                        <OrderRow order={o} />
                    </li>
                ))}
            </ul>
        );
    }

    return (
        <div className="container-page max-w-4xl pt-10">
            <header className="mb-8 flex flex-wrap items-baseline justify-between gap-x-6 gap-y-2 border-b border-line pb-6 dark:border-line-dark">
                <h1 ref={headingRef} tabIndex={-1} className="text-4xl font-extrabold outline-none sm:text-5xl">Your orders</h1>
                {!loading && !error && totalItems > 0 && (
                    <p className="text-ink-soft tabular-nums dark:text-ink-soft-dark">
                        {totalItems} {totalItems === 1 ? "order" : "orders"}
                    </p>
                )}
            </header>
            <div aria-busy={loading}>{body}</div>
            {!loading && !error && <Pagination page={page} totalPages={totalPages} onChange={setPage} />}
        </div>
    );
}

export default Orders;
