import { LuStar } from "react-icons/lu";

const SIZES = { sm: "h-3.5 w-3.5", md: "h-5 w-5", lg: "h-6 w-6" };

/** "4.3 out of 5, 12 reviews" (screen readers read this instead of the stars). */
export function ratingLabel(rating, count) {
    const value = rating == null ? NaN : Number(rating);
    const stars = Number.isFinite(value) ? `${value.toFixed(1)} out of 5` : "No rating yet";
    if (count == null) return stars;
    return `${stars}, ${count} ${count === 1 ? "review" : "reviews"}`;
}

/** Five stars filled to the rating (partial stars included). Purely visual; pass the label for assistive tech. */
export function Stars({ rating, size = "md" }) {
    const pct = Math.max(0, Math.min(100, (Number(rating) || 0) * 20));
    const s = SIZES[size] || SIZES.md;
    const row = (filled) =>
        Array.from({ length: 5 }, (_, i) => (
            <LuStar key={i} className={`${s} shrink-0 ${filled ? "fill-current" : ""}`} aria-hidden />
        ));
    return (
        <span className="relative inline-flex" aria-hidden>
            <span className="inline-flex text-ink/20 dark:text-white/25">{row(false)}</span>
            <span className="absolute inset-y-0 left-0 inline-flex overflow-hidden text-tag-deep dark:text-tag" style={{ width: `${pct}%` }}>
                {row(true)}
            </span>
        </span>
    );
}

/**
 * Star rating with the number next to it. `compact` (cards) shows "4.3 (12)"; otherwise "4.3 from 12 reviews". The whole thing is one image with an accessible name.
 */
function StarRating({ rating, count, size = "md", compact = false, className = "" }) {
    const value = rating == null ? NaN : Number(rating);
    return (
        <span role="img" aria-label={ratingLabel(rating, count)} className={`inline-flex items-center gap-1.5 ${className}`}>
            <Stars rating={rating} size={size} />
            {Number.isFinite(value) && (
                <span aria-hidden className={`tabular-nums ${compact ? "text-sm text-ink-soft dark:text-ink-soft-dark" : "font-semibold text-ink dark:text-white"}`}>
                    {value.toFixed(1)}
                    {count != null && (
                        <span className="font-normal text-ink-soft dark:text-ink-soft-dark">
                            {compact ? ` (${count})` : ` from ${count} ${count === 1 ? "review" : "reviews"}`}
                        </span>
                    )}
                </span>
            )}
        </span>
    );
}

export default StarRating;
