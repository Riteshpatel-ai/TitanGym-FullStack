import { activeFilterCount, readFilters, toApiParams, withFilter, withoutFilters } from "./productFilters";

const qs = (s) => new URLSearchParams(s);

test("reads defaults from an empty URL", () => {
    expect(readFilters(qs(""))).toEqual({ category: "", price: "", sort: "relevance", page: 0 });
});

test("reads every filter and turns the 1-based page into 0-based", () => {
    expect(readFilters(qs("category=supplements&price=1000-2999&sort=price_desc&page=3"))).toEqual({
        category: "supplements",
        price: "1000-2999",
        sort: "price_desc",
        page: 2,
    });
});

test("drops unknown price presets, sorts and bad page numbers instead of sending them to the API", () => {
    expect(readFilters(qs("price=1-2&sort=cheapest&page=-4"))).toEqual({ category: "", price: "", sort: "relevance", page: 0 });
    expect(readFilters(qs("page=abc")).page).toBe(0);
});

test("maps price presets to rupee bounds; the open-ended preset sends no maxPrice", () => {
    expect(toApiParams({ price: "0-999", page: 0 })).toEqual({ page: 0, minPrice: 0, maxPrice: 999 });
    expect(toApiParams({ price: "3000-9999", page: 0 })).toEqual({ page: 0, minPrice: 3000, maxPrice: 9999 });
    expect(toApiParams({ price: "10000-", page: 0 })).toEqual({ page: 0, minPrice: 10000 });
});

test("sends category, sort, search and size; leaves out the default sort", () => {
    expect(toApiParams({ category: "equipment", sort: "rating", page: 1 }, { size: 12, search: "bar" })).toEqual({
        page: 1, size: 12, search: "bar", category: "equipment", sort: "rating",
    });
    expect(toApiParams({ sort: "relevance", page: 0 }, { size: 12 })).toEqual({ page: 0, size: 12 });
});

test("URL -> API round trip", () => {
    const api = toApiParams(readFilters(qs("q=whey&category=supplements&price=10000-&sort=newest&page=2")), { size: 12, search: "whey" });
    expect(api).toEqual({ page: 1, size: 12, search: "whey", category: "supplements", minPrice: 10000, sort: "newest" });
});

test("changing a filter resets the page and keeps the search", () => {
    const next = withFilter(qs("q=whey&page=4&category=equipment"), "category", "supplements");
    expect(next.get("q")).toBe("whey");
    expect(next.get("category")).toBe("supplements");
    expect(next.has("page")).toBe(false);
});

test("default and empty values are removed from the URL", () => {
    expect(withFilter(qs("sort=price_asc"), "sort", "relevance").has("sort")).toBe(false);
    expect(withFilter(qs("price=0-999"), "price", "").has("price")).toBe(false);
});

test("changing the page keeps the filters", () => {
    const next = withFilter(qs("category=equipment&sort=newest"), "page", "2");
    expect(next.toString()).toBe("category=equipment&sort=newest&page=2");
});

test("clear removes filters and page but keeps the search", () => {
    expect(withoutFilters(qs("q=mat&category=a&price=0-999&sort=rating&page=2")).toString()).toBe("q=mat");
});

test("counts active filters including a non-default sort", () => {
    expect(activeFilterCount(readFilters(qs("")))).toBe(0);
    expect(activeFilterCount(readFilters(qs("category=a&price=0-999&sort=rating")))).toBe(3);
});
