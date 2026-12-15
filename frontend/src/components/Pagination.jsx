import { LuChevronLeft, LuChevronRight } from "react-icons/lu";

/** Page numbers to show: always first, last, current ±1, with gaps as "…". `page` is 0-based. */
export function pageItems(page, totalPages) {
    if (totalPages <= 7) return Array.from({ length: totalPages }, (_, i) => i);
    const set = new Set([0, totalPages - 1, page - 1, page, page + 1]);
    const pages = [...set].filter((p) => p >= 0 && p < totalPages).sort((a, b) => a - b);
    const out = [];
    pages.forEach((p, i) => {
        if (i > 0 && p - pages[i - 1] > 1) out.push(`gap-${p}`);
        out.push(p);
    });
    return out;
}

function Pagination({ page, totalPages, onChange }) {
    if (totalPages <= 1) return null;
    const base = "inline-flex h-10 min-w-[2.5rem] items-center justify-center rounded-lg px-2 text-sm font-semibold tabular-nums transition-colors";
    return (
        <nav className="mt-14 flex items-center justify-center gap-1" aria-label="Pagination">
            <button
                type="button"
                onClick={() => onChange(page - 1)}
                disabled={page === 0}
                aria-label="Previous page"
                className={`${base} gap-1 pr-3 text-ink-soft hover:bg-ink/5 disabled:opacity-40 dark:text-slate-300 dark:hover:bg-white/10`}
            >
                <LuChevronLeft className="h-4 w-4" aria-hidden />
                <span className="hidden sm:inline">Previous</span>
            </button>
            {pageItems(page, totalPages).map((p) =>
                typeof p === "string" ? (
                    <span key={p} className="px-1 text-ink-faint" aria-hidden>…</span>
                ) : (
                    <button
                        key={p}
                        type="button"
                        onClick={() => onChange(p)}
                        aria-current={p === page ? "page" : undefined}
                        aria-label={`Page ${p + 1}`}
                        className={`${base} ${
                            p === page
                                ? "bg-ink text-white dark:bg-white dark:text-ink"
                                : "text-ink-soft hover:bg-ink/5 dark:text-slate-300 dark:hover:bg-white/10"
                        }`}
                    >
                        {p + 1}
                    </button>
                )
            )}
            <button
                type="button"
                onClick={() => onChange(page + 1)}
                disabled={page >= totalPages - 1}
                aria-label="Next page"
                className={`${base} gap-1 pl-3 text-ink-soft hover:bg-ink/5 disabled:opacity-40 dark:text-slate-300 dark:hover:bg-white/10`}
            >
                <span className="hidden sm:inline">Next</span>
                <LuChevronRight className="h-4 w-4" aria-hidden />
            </button>
        </nav>
    );
}

export default Pagination;
