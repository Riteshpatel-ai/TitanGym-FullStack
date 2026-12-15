import { useEffect, useState } from "react";
import axios, { errorMessage } from "../api/axios";
import { toApiParams } from "../lib/productFilters";
import { pageOf } from "../lib/paging";
import { useApi } from "./useApi";

/**
 * Fetch one page of products. Optional filters (category, price preset key, sort) follow lib/productFilters.
 * Cancels the previous request when the inputs change.
 */
export function useProducts({ page = 0, size = 12, search = "", category = "", price = "", sort = "" } = {}) {
    const params = toApiParams({ category, price, sort, page }, { size, search });
    const { data, loading, error, reload } = useApi("/api/v1/products", params);
    const { items, totalPages, totalItems } = pageOf(data, "products");
    return {
        products: items,
        totalPages,
        totalItems,
        loading,
        error: error ? errorMessage(error, "Couldn't load products.") : null,
        reload,
    };
}

/** Fetch a single product by id. Only the product matching `id` is returned, never the previous one. */
export function useProduct(id) {
    const { data, loading, error, status, reload } = useApi(id ? `/api/v1/products/${id}` : null);
    const product = data && String(data.id) === String(id) ? data : null;
    return {
        product: loading ? null : product,
        loading,
        notFound: !loading && (status === 404 || status === 400),
        error: error ? errorMessage(error, "Couldn't load this product.") : null,
        reload,
    };
}

/** Categories with product counts, for the filter chips. Fails quietly: the shop still works without chips. */
export function useCategories() {
    const [categories, setCategories] = useState([]);
    useEffect(() => {
        const controller = new AbortController();
        axios
            .get("/api/v1/products/categories", { signal: controller.signal })
            .then(({ data }) => setCategories(Array.isArray(data) ? data.filter((c) => c?.category) : []))
            .catch(() => {});
        return () => controller.abort();
    }, []);
    return categories;
}
