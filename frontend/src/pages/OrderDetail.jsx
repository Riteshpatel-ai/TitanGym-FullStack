import { Link, useParams } from "react-router-dom";
import { LuArrowLeft, LuMapPin, LuReceipt, LuRotateCcw } from "react-icons/lu";
import { errorMessage } from "../api/axios";
import { useApi } from "../hooks/useApi";
import { useDocumentTitle } from "../hooks/useDocumentTitle";
import EmptyState from "../components/EmptyState";
import ProductImage from "../components/ProductImage";
import { OrderStatus } from "../components/OrderRow";
import { formatDate, formatPrice } from "../lib/format";

function DetailSkeleton() {
    return (
        <div aria-hidden className="grid gap-8 lg:grid-cols-[1fr_20rem]">
            <div className="space-y-4">
                {[0, 1].map((i) => (
                    <div key={i} className="flex gap-4">
                        <div className="skeleton h-20 w-20 rounded-lg" />
                        <div className="flex-1 space-y-2 pt-1">
                            <div className="skeleton h-4 w-2/3" />
                            <div className="skeleton h-3.5 w-1/3" />
                        </div>
                    </div>
                ))}
            </div>
            <div className="skeleton h-48 rounded-xl" />
        </div>
    );
}

/** One order: what was bought at what price, the total charged, and where it ships. Own orders only (404 otherwise). */
function OrderDetail() {
    const { id } = useParams();
    const { data, loading, error: err, status, reload } = useApi(`/api/v1/orders/${id}`);
    const order = !loading && data && String(data.id) === String(id) ? data : null;
    const notFound = !loading && (status === 404 || status === 400);
    const error = err ? errorMessage(err, "Couldn't load this order.") : null;
    useDocumentTitle(order ? `Order ${order.id}` : notFound ? "Order not found" : "Order");
    const items = order?.items || [];
    const s = order?.shipping;
    const units = items.reduce((n, it) => n + (it.quantity || 0), 0);

    return (
        <div className="container-page max-w-5xl pt-6">
            <Link to="/orders" className="btn-ghost -ml-3 mb-6 h-10 px-3 text-sm">
                <LuArrowLeft className="h-4 w-4" aria-hidden />
                All orders
            </Link>

            {loading || (!order && !error) ? (
                <DetailSkeleton />
            ) : notFound ? (
                <EmptyState icon={LuReceipt} title="Order not found" action={<Link to="/orders" className="btn-primary">See your orders</Link>}>
                    It isn't one of your orders, or the link is wrong.
                </EmptyState>
            ) : error ? (
                <EmptyState
                    icon={LuRotateCcw}
                    title="This order didn't load"
                    action={<button type="button" onClick={reload} className="btn-secondary">Try again</button>}
                >
                    {error}
                </EmptyState>
            ) : (
                <>
                    <header className="mb-8 border-b border-line pb-6 dark:border-line-dark">
                        <div className="flex flex-wrap items-center gap-3">
                            <h1 className="text-4xl font-extrabold sm:text-5xl">Order {order.id}</h1>
                            <OrderStatus status={order.status} />
                        </div>
                        <p className="mt-2 text-ink-soft dark:text-ink-soft-dark">
                            Placed on <time dateTime={order.createdAt}>{formatDate(order.createdAt)}</time>
                        </p>
                    </header>

                    <div className="grid gap-10 lg:grid-cols-[1fr_20rem]">
                        <section aria-labelledby="order-items-title">
                            <h2 id="order-items-title" className="sr-only">Items</h2>
                            <ul className="divide-y divide-line dark:divide-line-dark">
                                {items.map((item, i) => (
                                    <li key={`${item.productId}-${i}`} className="flex gap-4 py-5 first:pt-0">
                                        <ProductImage
                                            src={item.imageUrl}
                                            alt=""
                                            className="h-20 w-20 shrink-0 rounded-lg border border-line dark:border-line-dark"
                                        />
                                        <div className="flex min-w-0 flex-1 flex-col gap-1 sm:flex-row sm:items-start sm:justify-between sm:gap-4">
                                            <div className="min-w-0">
                                                {item.productId ? (
                                                    <Link to={`/product/${item.productId}`} className="font-semibold text-ink hover:text-cobalt dark:text-white dark:hover:text-cobalt-light">
                                                        {item.name}
                                                    </Link>
                                                ) : (
                                                    <span className="font-semibold">{item.name}</span>
                                                )}
                                                <p className="mt-0.5 text-sm tabular-nums text-ink-soft dark:text-ink-soft-dark">
                                                    {item.quantity} × {formatPrice(item.unitPrice)}
                                                </p>
                                            </div>
                                            <span className="price shrink-0 font-bold text-ink dark:text-white">{formatPrice(item.lineTotal)}</span>
                                        </div>
                                    </li>
                                ))}
                            </ul>
                        </section>

                        <aside className="space-y-4 lg:sticky lg:top-24 lg:self-start">
                            <div className="panel p-5">
                                <h2 className="font-sans text-base font-semibold">Total paid</h2>
                                <dl className="mt-3 space-y-2 text-sm">
                                    <div className="flex justify-between">
                                        <dt className="text-ink-soft dark:text-ink-soft-dark">
                                            {units} {units === 1 ? "item" : "items"}
                                        </dt>
                                        <dd className="tabular-nums">{formatPrice(items.reduce((n, it) => n + Number(it.lineTotal || 0), 0))}</dd>
                                    </div>
                                    <div className="flex items-baseline justify-between border-t border-line pt-3 dark:border-line-dark">
                                        <dt className="font-medium text-ink dark:text-white">Total</dt>
                                        <dd className="price text-2xl font-bold text-ink dark:text-white">{formatPrice(order.total)}</dd>
                                    </div>
                                </dl>
                            </div>
                            {s && (
                                <div className="panel p-5">
                                    <h2 className="flex items-center gap-2 font-sans text-base font-semibold">
                                        <LuMapPin className="h-4 w-4 text-ink-faint" aria-hidden />
                                        Delivery address
                                    </h2>
                                    <address className="mt-3 text-sm not-italic leading-relaxed text-ink-soft dark:text-slate-300">
                                        <span className="font-medium text-ink dark:text-white">{s.name}</span>
                                        <br />
                                        {s.address}
                                        <br />
                                        {[s.city, s.state].filter(Boolean).join(", ")} {s.postal}
                                        {s.phone && (
                                            <>
                                                <br />
                                                Phone {s.phone}
                                            </>
                                        )}
                                    </address>
                                </div>
                            )}
                        </aside>
                    </div>
                </>
            )}
        </div>
    );
}

export default OrderDetail;
