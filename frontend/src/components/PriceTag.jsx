import { formatPrice } from "../lib/format";

const SIZES = {
    sm: { box: "h-7 pl-5 pr-2.5 text-sm", notch: 10, hole: "left-[7px] h-1.5 w-1.5" },
    md: { box: "h-9 pl-6 pr-3.5 text-lg", notch: 13, hole: "left-[9px] h-2 w-2" },
    lg: { box: "h-14 pl-9 pr-5 text-3xl", notch: 20, hole: "left-[13px] h-3 w-3" },
};

/**
 * The store's signature element: every price hangs on a manila tag.
 * `holeClass` should match the background the tag sits on, so the punched hole reads as a hole.
 */
function PriceTag({ value, size = "md", holeClass = "bg-surface dark:bg-surface-dark", className = "", swing = false }) {
    const s = SIZES[size] || SIZES.md;
    return (
        <span
            className={`price ${/\babsolute\b/.test(className) ? "" : "relative"} inline-flex origin-left items-center bg-tag font-bold text-ink ${s.box} ${swing ? "animate-swing" : ""} ${className}`}
            style={{
                clipPath: `polygon(${s.notch}px 0, 100% 0, 100% 100%, ${s.notch}px 100%, 0 50%)`,
                borderRadius: "0 6px 6px 0",
            }}
        >
            <span className={`absolute top-1/2 -translate-y-1/2 rounded-full ${s.hole} ${holeClass}`} aria-hidden />
            {formatPrice(value)}
        </span>
    );
}

export default PriceTag;
