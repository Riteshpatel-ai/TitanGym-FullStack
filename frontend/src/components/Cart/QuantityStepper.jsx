import { LuMinus, LuPlus, LuTrash2 } from "react-icons/lu";

/** − qty + control. Shows a bin instead of − at quantity 1, because that press removes the line. */
function QuantityStepper({ quantity, onDecrease, onIncrease, disabled, maxReached, size = "md", label }) {
    const h = size === "sm" ? "h-8" : "h-11";
    const w = size === "sm" ? "w-8" : "w-11";
    return (
        <div
            className={`inline-flex ${h} items-stretch rounded-lg border border-line-field bg-surface dark:bg-surface-dark`}
            role="group"
            aria-label={label ? `Quantity of ${label}` : "Quantity"}
        >
            <button
                type="button"
                onClick={onDecrease}
                disabled={disabled}
                className={`${w} inline-flex items-center justify-center rounded-l-lg text-ink-soft hover:bg-ink/5 hover:text-ink disabled:opacity-40 dark:text-slate-300 dark:hover:bg-white/10`}
                aria-label={quantity === 1 ? "Remove from cart" : "Decrease quantity"}
            >
                {quantity === 1 ? <LuTrash2 className="h-4 w-4" /> : <LuMinus className="h-4 w-4" />}
            </button>
            <span
                className="flex min-w-[2.25rem] items-center justify-center border-x border-line-field px-1 text-sm font-semibold tabular-nums"
                aria-live="polite"
            >
                {quantity}
            </span>
            <button
                type="button"
                onClick={onIncrease}
                disabled={disabled || maxReached}
                className={`${w} inline-flex items-center justify-center rounded-r-lg text-ink-soft hover:bg-ink/5 hover:text-ink disabled:opacity-40 dark:text-slate-300 dark:hover:bg-white/10`}
                aria-label="Increase quantity"
                title={maxReached ? "No more in stock" : undefined}
            >
                <LuPlus className="h-4 w-4" />
            </button>
        </div>
    );
}

export default QuantityStepper;
