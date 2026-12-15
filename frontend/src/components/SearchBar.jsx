import { useEffect, useId, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { LuSearch, LuX } from "react-icons/lu";
import axios from "../api/axios";
import { formatPrice } from "../lib/format";

/** Search field with live suggestions (combobox pattern: arrows move, Enter opens, Escape closes). */
function SearchBar({ className = "" }) {
    const navigate = useNavigate();
    const location = useLocation();
    const listId = useId();
    const rootRef = useRef(null);
    const inputRef = useRef(null);

    const [term, setTerm] = useState("");
    const [results, setResults] = useState([]);
    const [open, setOpen] = useState(false);
    const [active, setActive] = useState(-1);
    const [loading, setLoading] = useState(false);

    // Keep the field in step with /search?q=…
    useEffect(() => {
        if (location.pathname === "/search") {
            setTerm(new URLSearchParams(location.search).get("q") || "");
        }
        setOpen(false);
    }, [location.pathname, location.search]);

    // Debounced suggestions; stale requests are cancelled.
    useEffect(() => {
        const q = term.trim();
        if (!q) {
            setResults([]);
            setLoading(false);
            return undefined;
        }
        setLoading(true);
        const controller = new AbortController();
        const timer = setTimeout(() => {
            axios
                .get("/api/v1/products", { params: { search: q, size: 6 }, signal: controller.signal })
                .then(({ data }) => {
                    setResults(data.products || []);
                    setActive(-1);
                })
                .catch(() => {
                    if (!controller.signal.aborted) setResults([]);
                })
                .finally(() => {
                    if (!controller.signal.aborted) setLoading(false);
                });
        }, 250);
        return () => {
            clearTimeout(timer);
            controller.abort();
        };
    }, [term]);

    useEffect(() => {
        const onDown = (e) => {
            if (rootRef.current && !rootRef.current.contains(e.target)) setOpen(false);
        };
        document.addEventListener("mousedown", onDown);
        return () => document.removeEventListener("mousedown", onDown);
    }, []);

    const goToProduct = (p) => {
        setOpen(false);
        navigate(`/product/${p.id}`);
    };

    const searchAll = () => {
        const q = term.trim();
        if (!q) return;
        setOpen(false);
        setActive(-1);
        inputRef.current?.blur();
        navigate(`/search?q=${encodeURIComponent(q)}`);
    };

    const submit = (e) => {
        e.preventDefault();
        if (active >= 0 && results[active]) return goToProduct(results[active]);
        const q = term.trim();
        if (!q) return;
        setOpen(false);
        inputRef.current?.blur();
        navigate(`/search?q=${encodeURIComponent(q)}`);
    };

    const onKeyDown = (e) => {
        if (e.key === "ArrowDown") {
            e.preventDefault();
            setOpen(true);
            setActive((i) => Math.min(i + 1, results.length - 1));
        } else if (e.key === "ArrowUp") {
            e.preventDefault();
            setActive((i) => Math.max(i - 1, -1));
        } else if (e.key === "Escape") {
            setOpen(false);
            setActive(-1);
        }
    };

    const showPanel = open && term.trim().length > 0;

    return (
        <div
            ref={rootRef}
            className={`relative ${className}`}
            onBlur={(e) => {
                if (!rootRef.current?.contains(e.relatedTarget)) setOpen(false);
            }}
        >
            <form onSubmit={submit} role="search" aria-label="Products">
                <label htmlFor={`${listId}-input`} className="sr-only">Search products</label>
                <LuSearch className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-faint" aria-hidden />
                <input
                    ref={inputRef}
                    id={`${listId}-input`}
                    type="search"
                    autoComplete="off"
                    placeholder="Search dumbbells, whey, gym wear…"
                    className="field h-10 rounded-full bg-ink/[0.04] pl-9 pr-9 dark:bg-white/[0.06] [&::-webkit-search-cancel-button]:hidden"
                    value={term}
                    onChange={(e) => {
                        setTerm(e.target.value);
                        setActive(-1);
                        setOpen(true);
                    }}
                    onFocus={() => setOpen(true)}
                    onKeyDown={onKeyDown}
                    role="combobox"
                    aria-autocomplete="list"
                    aria-expanded={showPanel}
                    aria-controls={listId}
                    aria-activedescendant={active >= 0 ? `${listId}-${active}` : undefined}
                />
                {term && (
                    <button
                        type="button"
                        onClick={() => {
                            setTerm("");
                            inputRef.current?.focus();
                        }}
                        className="absolute right-2 top-1/2 -translate-y-1/2 rounded-full p-1 text-ink-faint hover:text-ink dark:hover:text-white"
                        aria-label="Clear search"
                    >
                        <LuX className="h-4 w-4" />
                    </button>
                )}
            </form>

            <p className="sr-only" role="status">
                {showPanel && !loading
                    ? results.length
                        ? `${results.length} suggestion${results.length === 1 ? "" : "s"}. Use the arrow keys to choose.`
                        : "No matching products."
                    : ""}
            </p>
            {showPanel && (
                <div className="panel absolute inset-x-0 top-full z-50 mt-2 animate-fade-in overflow-hidden shadow-[0_16px_40px_-16px_rgba(24,32,51,0.35)]">
                    <ul id={listId} role="listbox" aria-label="Suggestions" className="max-h-80 overflow-y-auto py-1" onMouseLeave={() => setActive(-1)}>
                        {results.map((p, i) => (
                            <li
                                key={p.id}
                                id={`${listId}-${i}`}
                                role="option"
                                aria-selected={i === active}
                                onMouseEnter={() => setActive(i)}
                                onMouseDown={(e) => e.preventDefault()}
                                onClick={() => goToProduct(p)}
                                className={`flex cursor-pointer items-center gap-3 px-3 py-2 ${i === active ? "bg-ink/5 dark:bg-white/10" : ""}`}
                            >
                                <span className="flex h-10 w-10 shrink-0 items-center justify-center overflow-hidden rounded-md bg-white">
                                    {p.imageUrl && <img src={p.imageUrl} alt="" className="h-full w-full object-contain" />}
                                </span>
                                <span className="min-w-0 flex-1 truncate text-sm font-medium">{p.name}</span>
                                <span className="price text-sm text-ink-soft dark:text-slate-300">{formatPrice(p.price)}</span>
                            </li>
                        ))}
                    </ul>
                    {!loading && results.length === 0 && (
                        <p className="px-4 py-3 text-sm text-ink-soft dark:text-slate-400">No products match “{term.trim()}”.</p>
                    )}
                    {loading && results.length === 0 && (
                        <p className="px-4 py-3 text-sm text-ink-soft dark:text-slate-400">Searching…</p>
                    )}
                    <button
                        type="button"
                        onMouseDown={(e) => e.preventDefault()}
                        onClick={searchAll}
                        className="flex w-full items-center gap-2 border-t border-line px-4 py-2.5 text-left text-sm font-medium text-cobalt hover:bg-ink/5 dark:border-line-dark dark:text-cobalt-light dark:hover:bg-white/5"
                    >
                        <LuSearch className="h-4 w-4" aria-hidden />
                        See all results for “{term.trim()}”
                    </button>
                </div>
            )}
        </div>
    );
}

export default SearchBar;
