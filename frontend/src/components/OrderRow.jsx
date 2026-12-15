import { Link } from "react-router-dom";
import { LuChevronRight } from "react-icons/lu";
import ProductImage from "./ProductImage";
import { formatCategory, formatDate, formatPrice } from "../lib/format";

/** "PAID" -> "Paid" in a small badge. Only paid orders exist today; other statuses still render readably. */
export function OrderStatus({ status }) {
    const paid = status === "PAID";
    return (
        <span
            className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-bold ${
                paid
                    ? "bg-success-soft text-success-strong dark:bg-success-vivid/15 dark:text-success-pale"
                    : "bg-ink/5 text-ink-soft dark:bg-white/10 dark:text-slate-300"
            }`}
        >
            {formatCategory(status) || "Unknown"}
        </span>
    );
}

/**
 * "Creatine Monohydrate, 250 g" for one product (whatever the quantity), "Whey Protein and 2 more" for three
 * different products. `lineCount` is the number of different products; `itemCount` counts units.
 */
export function orderItemsSummary({ firstItemName, lineCount }) {
    if (!firstItemName) return "";
    const others = Number(lineCount) - 1;
    return others > 0 ? `${firstItemName} and ${others} more` : firstItemName;
}

/** One order summary as a link to its detail page. Used on the orders list and the account page. */
function OrderRow({ order: o }) {
    return (
        <Link
            to={`/orders/${o.id}`}
            className="panel group flex items-center gap-4 p-4 transition-colors hover:border-ink-faint dark:hover:border-ink-soft-dark"
        >
            <ProductImage
                src={o.firstImageUrl}
                alt=""
                className="h-16 w-16 shrink-0 rounded-lg border border-line dark:border-line-dark"
            />
            <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                    <span className="font-semibold text-ink group-hover:text-cobalt dark:text-white dark:group-hover:text-cobalt-light">
                        Order {o.id}
                    </span>
                    <OrderStatus status={o.status} />
                </div>
                <p className="mt-1 truncate text-sm text-ink-soft dark:text-ink-soft-dark">
                    <time dateTime={o.createdAt}>{formatDate(o.createdAt)}</time>
                    {", "}
                    {o.itemCount} {o.itemCount === 1 ? "item" : "items"}
                    {o.firstItemName && <span className="hidden sm:inline">{`: ${orderItemsSummary(o)}`}</span>}
                </p>
            </div>
            <span className="price shrink-0 text-lg font-bold text-ink dark:text-white">{formatPrice(o.total)}</span>
            <LuChevronRight className="h-5 w-5 shrink-0 text-ink-faint" aria-hidden />
        </Link>
    );
}

export default OrderRow;
