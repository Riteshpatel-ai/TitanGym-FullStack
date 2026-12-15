/** The 0-based page from URL search params, where the URL holds a 1-based `page`. Bad values give 0. */
export function readPage(params) {
    const n = Number(params.get("page"));
    return Number.isInteger(n) && n > 0 ? n - 1 : 0;
}

/** Normalise a paged API answer ({<key>: [...], totalPages, totalItems}) to { items, totalPages, totalItems }. */
export function pageOf(data, key) {
    const items = (data && data[key]) || [];
    return { items, totalPages: data?.totalPages || 0, totalItems: data?.totalItems ?? items.length };
}
