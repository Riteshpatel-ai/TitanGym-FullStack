import { formatPrice } from "../../lib/format";

/** Totals block shared by the cart page and checkout. */
function OrderSummary({ itemCount, subTotal, children, lines }) {
    return (
        <section className="panel p-6" aria-labelledby="summary-title">
            <h2 id="summary-title" className="text-xl font-bold">Order summary</h2>
            {lines && (
                <ul className="mt-4 space-y-3 border-b border-line pb-4 text-sm dark:border-line-dark">
                    {lines.map((item) => (
                        <li key={item.id} className="flex justify-between gap-4">
                            <span className="min-w-0 text-ink-soft dark:text-slate-300">
                                <span className="line-clamp-1">{item.product.name}</span>
                                <span className="text-ink-faint">Qty {item.quantity}</span>
                            </span>
                            <span className="price shrink-0">{formatPrice(Number(item.product.price) * item.quantity)}</span>
                        </li>
                    ))}
                </ul>
            )}
            <dl className="mt-4 space-y-2 text-sm">
                <div className="flex justify-between">
                    <dt className="text-ink-soft dark:text-slate-400">Items</dt>
                    <dd className="tabular-nums">{itemCount}</dd>
                </div>
                <div className="flex items-baseline justify-between border-t border-line pt-3 dark:border-line-dark">
                    <dt className="text-base font-semibold">Total</dt>
                    <dd className="price text-2xl font-bold">{formatPrice(subTotal)}</dd>
                </div>
            </dl>
            {children && <div className="mt-6">{children}</div>}
        </section>
    );
}

export default OrderSummary;
