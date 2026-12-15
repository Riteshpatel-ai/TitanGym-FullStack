/** Page-level loading indicator. Lists use skeletons instead. */
function Spinner({ label = "Loading" }) {
    return (
        <div className="flex min-h-[50vh] items-center justify-center" role="status">
            <span className="h-8 w-8 animate-spin rounded-full border-[3px] border-ink/15 border-t-cobalt dark:border-white/15 dark:border-t-cobalt-light" />
            <span className="sr-only">{label}</span>
        </div>
    );
}

export default Spinner;
