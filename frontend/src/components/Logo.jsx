import { Link } from "react-router-dom";

/** Wordmark: "TitanGym" led by a small hang-tag, the store's price-tag motif. */
function Logo({ to = "/", className = "", inverted = false }) {
    return (
        <Link to={to} className={`inline-flex items-center gap-1.5 rounded ${className}`} aria-label="TitanGym home">
            <svg viewBox="0 0 24 24" className="h-6 w-6" aria-hidden>
                <path d="M4 12 9.5 5H20a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H9.5Z" fill="#F2C230" />
                <circle cx="9.6" cy="12" r="1.7" fill={inverted ? "#182033" : "currentColor"} className={inverted ? "" : "text-paper dark:text-paper-dark"} />
            </svg>
            <span className={`font-display text-2xl font-extrabold tracking-tight ${inverted ? "text-white" : "text-ink dark:text-white"}`}>
                TitanGym
            </span>
        </Link>
    );
}

export default Logo;
