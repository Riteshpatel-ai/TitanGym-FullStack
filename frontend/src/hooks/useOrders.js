import { errorMessage } from "../api/axios";
import { useApi } from "./useApi";
import { pageOf } from "../lib/paging";

/** One page of the signed-in customer's orders, newest first. */
export function useOrders({ page = 0, size = 10 } = {}) {
    const { data, loading, error, reload } = useApi("/api/v1/orders", { page, size });
    const { items, totalPages, totalItems } = pageOf(data, "orders");
    return {
        orders: items,
        totalPages,
        totalItems,
        loading,
        error: error ? errorMessage(error, "Couldn't load your orders.") : null,
        reload,
    };
}
