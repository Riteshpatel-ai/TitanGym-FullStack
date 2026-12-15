// Indian market: rupees with Indian digit grouping (1,29,990). Must match the backend's Stripe currency (inr).
const whole = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 0 });
const exact = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", minimumFractionDigits: 2 });

/** Format a price as "₹1,29,990" (whole rupees) or "₹499.50" (with paise). */
export function formatPrice(value) {
    const n = Number(value);
    if (!Number.isFinite(n)) return "";
    return Number.isInteger(n) ? whole.format(n) : exact.format(n);
}

/** Sentence-case a category slug: "gym-wear" -> "Gym wear". */
export function formatCategory(value) {
    if (!value) return "";
    const s = String(value).replace(/[-_]+/g, " ").trim();
    return s.charAt(0).toUpperCase() + s.slice(1).toLowerCase();
}

const dateFormat = new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", year: "numeric" });

/** Format an ISO date as "15 Dec 2026" (Indian day-month order). Empty for missing or bad input. */
export function formatDate(value) {
    if (!value) return "";
    const d = new Date(value);
    return Number.isNaN(d.getTime()) ? "" : dateFormat.format(d);
}
