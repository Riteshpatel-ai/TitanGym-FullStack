import {createContext, useCallback, useContext, useEffect, useMemo, useRef, useState} from "react";
import axios from "../api/axios";
import {useAuth} from "./AuthContext";

const WishlistContext = createContext(null);

export const SESSION_EXPIRED_MESSAGE = "Your session has expired. Please sign in again.";
export const LOAD_ERROR_MESSAGE = "Couldn't load your wishlist. Check your connection and try again.";

const authHeaders = () => ({
    headers: {
        Authorization: `Bearer ${localStorage.getItem("authToken")}`,
        "Content-Type": "application/json",
    },
});

/**
 * User-facing text for a failed request. Server text is shown only for the app's own 4xx bodies
 * (e.g. 404 {"error":"Product not found"}); Spring's default error bodies carry a reason phrase
 * ("Forbidden") next to status/path fields and are never shown.
 */
export const errorMessage = (err, fallback) => {
    const status = err?.response?.status;
    if (status === 401 || status === 403) return SESSION_EXPIRED_MESSAGE;
    const data = err?.response?.data;
    const isAppBody = Boolean(data) && typeof data.error === "string" && data.error.trim() !== ""
        && data.status === undefined && data.path === undefined;
    if (status >= 400 && status < 500 && isAppBody) return data.error;
    return fallback;
};

export const WishlistProvider = ({ children }) => {
    const {token} = useAuth();
    const [items, setItems] = useState([]);
    // Start in loading when signed in, so /wishlist shows the spinner, not a flash of the empty state.
    const [loading, setLoading] = useState(() => Boolean(token));
    // { message, source: "load" | "action" }: a successful reload clears only a load error.
    const [errorState, setErrorState] = useState(null);
    const [loadFailed, setLoadFailed] = useState(false);
    const [pending, setPending] = useState(() => new Set());
    const [announcement, setAnnouncement] = useState({ text: "", n: 0 });

    // Synchronous guard: two clicks in the same tick must not both pass the check.
    const pendingRef = useRef(new Set());
    // Latest items, so toggle() can decide add vs remove without a stale closure.
    const itemsRef = useRef(items);
    itemsRef.current = items;
    // Bumped on every token change (sign-in, sign-out, user switch): a request from an older
    // session must not write into the new one.
    const sessionRef = useRef(0);
    // productId -> sequence number of its latest save/remove. A GET that started before that
    // mutation must not overwrite the product's local state.
    const mutationSeqRef = useRef(0);
    const mutatedAtRef = useRef(new Map());
    // Only the latest GET may apply its result.
    const fetchSeqRef = useRef(0);

    const markPending = useCallback((id, on) => {
        if (on) pendingRef.current.add(id);
        else pendingRef.current.delete(id);
        setPending(new Set(pendingRef.current));
    }, []);

    const markMutated = useCallback((id) => {
        mutationSeqRef.current += 1;
        mutatedAtRef.current.set(id, mutationSeqRef.current);
    }, []);

    const announce = useCallback((text) => {
        setAnnouncement(prev => ({ text, n: prev.n + 1 }));
    }, []);

    const fetchItems = useCallback(async () => {
        const session = sessionRef.current;
        fetchSeqRef.current += 1;
        const fetchId = fetchSeqRef.current;
        const startSeq = mutationSeqRef.current;
        const isCurrent = () => sessionRef.current === session && fetchSeqRef.current === fetchId;

        setLoading(true);
        try {
            const response = await axios.get("/api/v1/wishlist", authHeaders());
            if (!isCurrent()) return;
            const server = Array.isArray(response.data) ? response.data : [];
            // Pending now, or saved/removed after this GET started: the local state is newer.
            const touched = (id) => pendingRef.current.has(id)
                || (mutatedAtRef.current.get(id) ?? 0) > startSeq;
            setItems(prev => {
                const local = new Map(prev.map(item => [item.productId, item]));
                const merged = [];
                const seen = new Set();
                for (const item of server) {
                    seen.add(item.productId);
                    if (!touched(item.productId)) merged.push(item);
                    else if (local.has(item.productId)) merged.push(local.get(item.productId));
                }
                const localOnly = prev.filter(item => touched(item.productId) && !seen.has(item.productId));
                return [...localOnly, ...merged];
            });
            setLoadFailed(false);
            setErrorState(prev => (prev?.source === "load" ? null : prev));
        }
        catch (err) {
            if (!isCurrent()) return;
            setLoadFailed(true);
            setErrorState({ message: errorMessage(err, LOAD_ERROR_MESSAGE), source: "load" });
        }
        finally {
            if (isCurrent()) setLoading(false);
        }
    }, []);

    useEffect(() => {
        sessionRef.current += 1;
        pendingRef.current = new Set();
        mutatedAtRef.current = new Map();
        setPending(new Set());
        setItems([]);
        setErrorState(null);
        setLoadFailed(false);
        if (!token) {
            setLoading(false);
            return;
        }
        fetchItems();
    }, [token, fetchItems]);

    const remove = useCallback(async (productId) => {
        if (productId == null || pendingRef.current.has(productId)) return;
        const session = sessionRef.current;
        const alive = () => sessionRef.current === session;
        const snapshot = itemsRef.current;
        const index = snapshot.findIndex(item => item.productId === productId);
        const removed = index >= 0 ? snapshot[index] : null;
        const name = removed?.product?.name;

        markPending(productId, true);
        markMutated(productId);
        setItems(prev => prev.filter(item => item.productId !== productId));
        try {
            await axios.delete(`/api/v1/wishlist/${productId}`, authHeaders());
            if (alive()) announce(`${name || "Product"} removed from wishlist`);
        }
        catch (err) {
            if (!alive()) return;
            // Roll back only this item, so a parallel change to another product is kept.
            if (removed) {
                setItems(prev => {
                    if (prev.some(item => item.productId === productId)) return prev;
                    const next = [...prev];
                    next.splice(Math.min(index, next.length), 0, removed);
                    return next;
                });
            }
            setErrorState({
                message: errorMessage(err, `Couldn't remove ${name || "this product"} from your wishlist. Try again.`),
                source: "action",
            });
        }
        finally {
            if (alive()) markPending(productId, false);
        }
    }, [markPending, markMutated, announce]);

    const add = useCallback(async (product) => {
        const productId = product?.id;
        if (productId == null || pendingRef.current.has(productId)) return;
        const session = sessionRef.current;
        const alive = () => sessionRef.current === session;

        markPending(productId, true);
        markMutated(productId);
        const optimistic = { productId, addedAt: new Date().toISOString(), product };
        setItems(prev => [optimistic, ...prev.filter(item => item.productId !== productId)]);
        try {
            const response = await axios.put(`/api/v1/wishlist/${productId}`, null, authHeaders());
            if (!alive()) return;
            const saved = response.data;
            if (saved && saved.productId != null) {
                // Upsert: the row may be missing if something replaced the list meanwhile.
                setItems(prev => (prev.some(item => item.productId === productId)
                    ? prev.map(item => (item.productId === productId ? saved : item))
                    : [saved, ...prev]));
            }
            announce(`${product.name || "Product"} saved to wishlist`);
        }
        catch (err) {
            if (!alive()) return;
            setItems(prev => prev.filter(item => item.productId !== productId));
            setErrorState({
                message: errorMessage(err, `Couldn't save ${product.name || "this product"} to your wishlist. Try again.`),
                source: "action",
            });
        }
        finally {
            if (alive()) markPending(productId, false);
        }
    }, [markPending, markMutated, announce]);

    const toggle = useCallback((product) => {
        const productId = product?.id;
        if (productId == null || pendingRef.current.has(productId)) return Promise.resolve();
        const saved = itemsRef.current.some(item => item.productId === productId);
        return saved ? remove(productId) : add(product);
    }, [add, remove]);

    const clearError = useCallback(() => setErrorState(null), []);
    const reload = useCallback(() => fetchItems(), [fetchItems]);

    const savedIds = useMemo(() => new Set(items.map(item => item.productId)), [items]);
    const isSaved = useCallback((productId) => savedIds.has(productId), [savedIds]);
    const isPending = useCallback((productId) => pending.has(productId), [pending]);

    const error = errorState?.message ?? null;
    const errorSource = errorState?.source ?? null;

    const value = useMemo(() => ({
        items,
        loading,
        error,
        errorSource,
        loadFailed,
        pending,
        savedIds,
        count: items.length,
        isSaved,
        isPending,
        toggle,
        remove,
        clearError,
        reload,
    }), [items, loading, error, errorSource, loadFailed, pending, savedIds, isSaved, isPending, toggle, remove,
        clearError, reload]);

    return (
        <WishlistContext.Provider value={value}>
            {children}
            {/* One polite live region for confirmed saves and removes (WCAG 4.1.3). The alternating
                trailing no-break space makes a repeated message announce again. */}
            <div role="status" aria-live="polite" className="sr-only">
                {announcement.text ? `${announcement.text}${announcement.n % 2 ? "" : " "}` : ""}
            </div>
        </WishlistContext.Provider>
    );
};

export const useWishlist = () => {
    const context = useContext(WishlistContext);
    if (!context) {
        throw new Error("useWishlist must be used within a WishlistProvider");
    }
    return context;
};
