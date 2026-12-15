import { useRef, useState } from "react";
import { LuStar } from "react-icons/lu";

const WORDS = ["", "Poor", "Fair", "Good", "Very good", "Excellent"];

/**
 * Rating input as an ARIA radio group: one tab stop, arrow keys move and select (WAI-ARIA radio pattern),
 * Home/End jump to 1 and 5. Hovering previews the stars without changing the value.
 */
function StarPicker({ value, onChange, labelledBy, describedBy, invalid = false }) {
    const [hover, setHover] = useState(0);
    const refs = useRef([]);
    const shown = hover || value || 0;
    const focusIndex = value ? value - 1 : 0;

    const select = (n) => {
        onChange(n);
        refs.current[n - 1]?.focus();
    };

    const onKeyDown = (e) => {
        const current = value || 0;
        let next = null;
        if (e.key === "ArrowRight" || e.key === "ArrowUp") next = current >= 5 ? 1 : current + 1;
        else if (e.key === "ArrowLeft" || e.key === "ArrowDown") next = current <= 1 ? 5 : current - 1;
        else if (e.key === "Home") next = 1;
        else if (e.key === "End") next = 5;
        if (next != null) {
            e.preventDefault();
            select(next);
        }
    };

    return (
        <div className="flex flex-wrap items-center gap-3">
            <div
                role="radiogroup"
                aria-labelledby={labelledBy}
                aria-describedby={describedBy}
                aria-invalid={invalid || undefined}
                aria-required="true"
                className="inline-flex"
                onMouseLeave={() => setHover(0)}
            >
                {[1, 2, 3, 4, 5].map((n) => (
                    <button
                        key={n}
                        ref={(el) => {
                            refs.current[n - 1] = el;
                        }}
                        type="button"
                        role="radio"
                        aria-checked={value === n}
                        aria-label={`${n} ${n === 1 ? "star" : "stars"}, ${WORDS[n].toLowerCase()}`}
                        tabIndex={n - 1 === focusIndex ? 0 : -1}
                        onClick={() => select(n)}
                        onKeyDown={onKeyDown}
                        onMouseEnter={() => setHover(n)}
                        className="inline-flex h-11 w-11 items-center justify-center rounded-lg"
                    >
                        <LuStar
                            className={`h-7 w-7 transition-colors duration-100 ${
                                n <= shown ? "fill-current text-tag-deep dark:text-tag" : "text-ink-faint"
                            }`}
                            aria-hidden
                        />
                    </button>
                ))}
            </div>
            <span className="text-sm font-medium text-ink-soft dark:text-ink-soft-dark" aria-hidden>
                {WORDS[shown] || "Choose a rating"}
            </span>
        </div>
    );
}

export default StarPicker;
