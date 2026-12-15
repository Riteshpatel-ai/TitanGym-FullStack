import { useCallback, useEffect, useId, useRef, useState } from "react";
import { LuSlidersHorizontal, LuX } from "react-icons/lu";
import { PRICE_PRESETS, SORT_OPTIONS, activeFilterCount } from "../../lib/productFilters";
import { formatCategory } from "../../lib/format";
import { useModalFocus } from "../../hooks/useModalFocus";

function Chip({ pressed, onClick, children, large = false }) {
    return (
        <button
            type="button"
            aria-pressed={pressed}
            onClick={onClick}
            className={`inline-flex shrink-0 items-center gap-1.5 rounded-full border px-4 text-sm font-medium transition-colors ${
                large ? "h-11" : "h-10"
            } ${
                pressed
                    ? "border-ink bg-ink text-white dark:border-white dark:bg-white dark:text-ink"
                    : "border-line bg-surface text-ink-soft hover:border-ink-faint hover:text-ink dark:border-line-dark dark:bg-surface-dark dark:text-slate-300 dark:hover:border-ink-soft-dark dark:hover:text-white"
            }`}
        >
            {children}
        </button>
    );
}

/** Category + price chip groups. Used inline on wide screens and inside the sheet on phones. */
function FilterGroups({ filters, categories, showCounts, onChange, large = false }) {
    const catId = useId();
    const priceId = useId();
    const groupLabel = "w-20 shrink-0 pt-2.5 text-sm font-medium text-ink dark:text-slate-200";
    return (
        <div className="space-y-4">
            {categories.length > 0 && (
                <div className={large ? "" : "flex gap-3"}>
                    <p id={catId} className={large ? "mb-2 text-sm font-medium text-ink dark:text-slate-200" : groupLabel}>Category</p>
                    <div role="group" aria-labelledby={catId} className="flex flex-wrap gap-2">
                        <Chip large={large} pressed={!filters.category} onClick={() => onChange("category", "")}>All</Chip>
                        {categories.map(({ category, count }) => (
                            <Chip
                                key={category}
                                large={large}
                                pressed={filters.category === category}
                                onClick={() => onChange("category", filters.category === category ? "" : category)}
                            >
                                {formatCategory(category)}
                                {showCounts && typeof count === "number" && (
                                    <span className="tabular-nums opacity-70">{count}</span>
                                )}
                            </Chip>
                        ))}
                    </div>
                </div>
            )}
            <div className={large ? "" : "flex gap-3"}>
                <p id={priceId} className={large ? "mb-2 text-sm font-medium text-ink dark:text-slate-200" : groupLabel}>Price</p>
                <div role="group" aria-labelledby={priceId} className="flex flex-wrap gap-2">
                    {PRICE_PRESETS.map((p) => (
                        <Chip
                            key={p.key}
                            large={large}
                            pressed={filters.price === p.key}
                            onClick={() => onChange("price", filters.price === p.key ? "" : p.key)}
                        >
                            {p.label}
                        </Chip>
                    ))}
                </div>
            </div>
        </div>
    );
}

function SortSelect({ value, onChange, id }) {
    return (
        <div className="flex items-center gap-2">
            <label htmlFor={id} className="shrink-0 text-sm font-medium text-ink dark:text-slate-200">Sort by</label>
            <select id={id} value={value} onChange={(e) => onChange("sort", e.target.value)} className="field w-auto pr-8">
                {SORT_OPTIONS.map((o) => (
                    <option key={o.value} value={o.value}>{o.label}</option>
                ))}
            </select>
        </div>
    );
}

function FilterSheet({ open, onClose, resultText, onClear, active, ...groupProps }) {
    const dialogRef = useRef(null);
    const closeRef = useRef(null);
    useModalFocus(open, onClose, dialogRef, closeRef);
    if (!open) return null;
    return (
        <div className="fixed inset-0 z-[60] md:hidden">
            <div className="absolute inset-0 animate-fade-in bg-ink/40 backdrop-blur-[2px]" onClick={onClose} aria-hidden />
            <div
                ref={dialogRef}
                role="dialog"
                aria-modal="true"
                aria-labelledby="filter-sheet-title"
                className="absolute inset-x-0 bottom-0 flex max-h-[85vh] animate-sheet-in flex-col rounded-t-2xl bg-surface shadow-2xl dark:bg-surface-dark"
            >
                <header className="flex items-center justify-between border-b border-line px-5 py-3 dark:border-line-dark">
                    <h2 id="filter-sheet-title" className="text-xl font-bold">Filters</h2>
                    <button ref={closeRef} type="button" onClick={onClose} className="icon-btn h-11 w-11" aria-label="Close filters">
                        <LuX className="h-5 w-5" />
                    </button>
                </header>
                <div className="flex-1 overflow-y-auto px-5 py-5">
                    <FilterGroups {...groupProps} large />
                </div>
                <footer className="flex gap-3 border-t border-line px-5 py-4 dark:border-line-dark">
                    {active > 0 && (
                        <button type="button" onClick={onClear} className="btn-secondary flex-1">Clear filters</button>
                    )}
                    <button type="button" onClick={onClose} className="btn-primary flex-1">{resultText}</button>
                </footer>
            </div>
        </div>
    );
}

/**
 * Filters and sort for the shop and search pages. State comes from and goes to the URL (owned by the page).
 * Wide screens: chips inline. Phones: sort stays visible, category and price open in a bottom sheet.
 */
function FilterBar({ filters, categories, showCounts, onChange, onClear, totalItems, loading }) {
    const [sheetOpen, setSheetOpen] = useState(false);
    const closeSheet = useCallback(() => setSheetOpen(false), []);
    // The sheet is phones-only (md:hidden). If the screen grows past md while it's open (rotation, resize),
    // close it so its focus trap and scroll lock go away with it.
    useEffect(() => {
        if (!sheetOpen || typeof window.matchMedia !== "function") return undefined;
        const mq = window.matchMedia("(min-width: 768px)");
        if (mq.matches) {
            setSheetOpen(false);
            return undefined;
        }
        const onChange = (e) => {
            if (e.matches) setSheetOpen(false);
        };
        mq.addEventListener?.("change", onChange);
        return () => mq.removeEventListener?.("change", onChange);
    }, [sheetOpen]);
    const active = activeFilterCount(filters);
    const chipFilters = (filters.category ? 1 : 0) + (filters.price ? 1 : 0);
    const resultText = loading
        ? "Show results"
        : `Show ${totalItems} ${totalItems === 1 ? "product" : "products"}`;
    const groupProps = { filters, categories, showCounts, onChange };

    return (
        <section aria-label="Filters and sort" className="mb-8">
            {/* Phones */}
            <div className="flex items-center justify-between gap-3 md:hidden">
                <button
                    type="button"
                    onClick={() => setSheetOpen(true)}
                    className="btn-secondary h-11 px-4"
                    aria-haspopup="dialog"
                >
                    <LuSlidersHorizontal className="h-4 w-4" aria-hidden />
                    Filters
                    {chipFilters > 0 && (
                        <span className="flex h-5 min-w-[1.25rem] items-center justify-center rounded-full bg-tag px-1 text-xs font-bold text-ink tabular-nums">
                            <span className="sr-only">, </span>{chipFilters}<span className="sr-only"> active</span>
                        </span>
                    )}
                </button>
                <SortSelect id="sort-mobile" value={filters.sort} onChange={onChange} />
            </div>
            {active > 0 && (
                <button type="button" onClick={onClear} className="mt-3 text-sm font-semibold text-cobalt underline-offset-4 hover:underline md:hidden dark:text-cobalt-light">
                    Clear filters
                </button>
            )}

            {/* Tablets and up */}
            <div className="hidden gap-6 md:flex md:items-start md:justify-between">
                <FilterGroups {...groupProps} />
                <div className="flex shrink-0 flex-col items-end gap-3">
                    <SortSelect id="sort-desktop" value={filters.sort} onChange={onChange} />
                    {active > 0 && (
                        <button type="button" onClick={onClear} className="btn-ghost h-10 px-3 text-sm">
                            <LuX className="h-4 w-4" aria-hidden />
                            Clear filters
                        </button>
                    )}
                </div>
            </div>

            <FilterSheet
                open={sheetOpen}
                onClose={closeSheet}
                resultText={resultText}
                onClear={onClear}
                active={active}
                {...groupProps}
            />
        </section>
    );
}

export default FilterBar;
