// Shop filters live in the URL (SC-003): reload, back/forward and shared links keep them.
// URL keys: category, price (a preset key like "1000-2999"), sort, page (1-based). Unknown values are dropped,
// so a hand-edited link never turns into a 400 from the API.

import { readPage } from "./paging";

export const PRICE_PRESETS = [
    { key: "0-999", label: "Under ₹1,000", min: 0, max: 999 },
    { key: "1000-2999", label: "₹1,000 to ₹2,999", min: 1000, max: 2999 },
    { key: "3000-9999", label: "₹3,000 to ₹9,999", min: 3000, max: 9999 },
    { key: "10000-", label: "₹10,000 and up", min: 10000, max: null },
];

export const SORT_OPTIONS = [
    { value: "relevance", label: "Relevance" },
    { value: "price_asc", label: "Price: low to high" },
    { value: "price_desc", label: "Price: high to low" },
    { value: "newest", label: "Newest" },
    { value: "rating", label: "Top rated" },
];

export const DEFAULT_SORT = "relevance";
const SORTS = new Set(SORT_OPTIONS.map((o) => o.value));
const PRESETS = new Map(PRICE_PRESETS.map((p) => [p.key, p]));

/** Read the filter state from URL search params. `page` is 0-based. */
export function readFilters(params) {
    const category = (params.get("category") || "").trim();
    const price = params.get("price") || "";
    const sort = params.get("sort") || "";
    return {
        category,
        price: PRESETS.has(price) ? price : "",
        sort: SORTS.has(sort) ? sort : DEFAULT_SORT,
        page: readPage(params),
    };
}

/** Query params for GET /api/v1/products. Defaults are left out so the API applies its own. */
export function toApiParams({ category, price, sort, page }, { size, search } = {}) {
    const out = { page: page || 0 };
    if (size) out.size = size;
    if (search) out.search = search;
    if (category) out.category = category;
    const preset = PRESETS.get(price);
    if (preset) {
        out.minPrice = preset.min;
        if (preset.max != null) out.maxPrice = preset.max;
    }
    if (sort && sort !== DEFAULT_SORT && SORTS.has(sort)) out.sort = sort;
    return out;
}

/**
 * Return new URL params with one filter changed. Any filter change sends the user back to page 1;
 * other params (like the search `q`) are kept. Empty or default values are removed from the URL.
 */
export function withFilter(params, key, value) {
    const next = new URLSearchParams(params);
    const isDefault = !value || (key === "sort" && value === DEFAULT_SORT);
    if (isDefault) next.delete(key);
    else next.set(key, value);
    if (key !== "page") next.delete("page");
    return next;
}

/** Params with every filter removed (search and anything else kept). */
export function withoutFilters(params) {
    const next = new URLSearchParams(params);
    ["category", "price", "sort", "page"].forEach((k) => next.delete(k));
    return next;
}

/** How many filters differ from the defaults (sort included), for the "Filters (2)" badge and Clear. */
export function activeFilterCount({ category, price, sort }) {
    return (category ? 1 : 0) + (price ? 1 : 0) + (sort && sort !== DEFAULT_SORT ? 1 : 0);
}

export function priceLabel(key) {
    return PRESETS.get(key)?.label || "";
}
