import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import axios, { errorMessage } from "../api/axios";
import { useAuth } from "./AuthContext";
import { useToast } from "./ToastContext";

const WishlistContext = createContext(null);

/**
 * Apply the user's own changes (id -> saved) on top of a list from the server: saved ids missing from it are
 * added from `known` products, unsaved ids are taken out. Exported for tests.
 */
export function applyOverrides(list, overrides, known) {
    let out = list.filter((p) => overrides.get(p.id) !== false);
    overrides.forEach((saved, id) => {
        if (saved && !out.some((p) => p.id === id) && known.has(id)) out = [{ ...known.get(id), wishlisted: true }, ...out];
    });
    return out;
}

/**
 * The signed-in user's saved products. Loaded once per sign-in. Hearts flip at once (optimistic) through a
 * local override map that is read before the list, so they work before the list loads or if it failed;
 * a refused change removes its override (rollback) and shows an error toast.
 */
export function WishlistProvider({ children }) {
    const [items, setItems] = useState([]);
    // id -> saved, for changes the user made this session. Read first by isWishlisted.
    const [overrides, setOverrides] = useState(() => new Map());
    const [loaded, setLoaded] = useState(false);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState(null);
    const { token } = useAuth();
    const toast = useToast();
    // Product ids with a request in flight: a second press waits instead of racing the first.
    const pending = useRef(new Set());
    // Products the user saved, so a slow load can put them back into the list.
    const known = useRef(new Map());
    const overridesRef = useRef(overrides);
    const itemsRef = useRef(items);
    useEffect(() => {
        itemsRef.current = items;
    }, [items]);
    // Bumped on every sign-in/sign-out; answers from an older session are dropped.
    const session = useRef(0);

    const setOverride = useCallback((id, saved) => {
        setOverrides((prev) => {
            const next = new Map(prev);
            if (saved === undefined) next.delete(id);
            else next.set(id, saved);
            overridesRef.current = next;
            return next;
        });
    }, []);

    const load = useCallback(async () => {
        const at = session.current;
        setLoading(true);
        setError(null);
        try {
            const { data } = await axios.get("/api/v1/wishlist");
            if (session.current !== at) return;
            const list = Array.isArray(data) ? data : [];
            // The user's changes win over this answer, which may predate them: in-flight ones (pending) and ones
            // that already succeeded but landed after the GET was sent. Failed ones were already rolled back.
            // Afterwards only the in-flight ones stay as overrides.
            const stillPending = new Map([...overridesRef.current].filter(([id]) => pending.current.has(id)));
            setItems(applyOverrides(list, overridesRef.current, known.current));
            setOverrides(stillPending);
            overridesRef.current = stillPending;
            setLoaded(true);
        } catch (err) {
            if (session.current === at) setError(errorMessage(err, "Couldn't load your wishlist."));
        } finally {
            if (session.current === at) setLoading(false);
        }
    }, []);

    useEffect(() => {
        session.current += 1;
        pending.current.clear();
        known.current.clear();
        const empty = new Map();
        overridesRef.current = empty;
        setOverrides(empty);
        setItems([]);
        setLoaded(false);
        setError(null);
        if (token) load();
    }, [token, load]);

    const ids = useMemo(() => new Set(items.map((p) => p.id)), [items]);

    /** Saved state: the user's own change first, then the loaded list, then the product's own flag. */
    const isWishlisted = useCallback(
        (product) => {
            const id = product?.id;
            if (overrides.has(id)) return overrides.get(id);
            return loaded ? ids.has(id) : !!product?.wishlisted;
        },
        [overrides, loaded, ids]
    );

    const add = useCallback(async (product) => {
        const id = product.id;
        if (pending.current.has(id)) return false;
        pending.current.add(id);
        const at = session.current;
        const previous = overridesRef.current.get(id);
        known.current.set(id, product);
        setOverride(id, true);
        setItems((list) => (list.some((p) => p.id === id) ? list : [{ ...product, wishlisted: true }, ...list]));
        try {
            await axios.put(`/api/v1/wishlist/${id}`);
            return true;
        } catch (err) {
            if (session.current === at) {
                setOverride(id, previous);
                setItems((list) => list.filter((p) => p.id !== id));
                toast.error(errorMessage(err, "Couldn't save that to your wishlist."));
            }
            return false;
        } finally {
            pending.current.delete(id);
        }
    }, [toast, setOverride]);

    const remove = useCallback(async (productId) => {
        if (pending.current.has(productId)) return false;
        pending.current.add(productId);
        const at = session.current;
        const previous = overridesRef.current.get(productId);
        const index = itemsRef.current.findIndex((p) => p.id === productId);
        const removed = index === -1 ? null : itemsRef.current[index];
        setItems((list) => list.filter((p) => p.id !== productId));
        setOverride(productId, false);
        try {
            await axios.delete(`/api/v1/wishlist/${productId}`);
            return true;
        } catch (err) {
            if (session.current === at) {
                setOverride(productId, previous);
                const back = removed;
                if (back) {
                    setItems((list) => {
                        if (list.some((p) => p.id === back.id)) return list;
                        const next = [...list];
                        next.splice(Math.min(index, next.length), 0, back);
                        return next;
                    });
                }
                toast.error(errorMessage(err, "Couldn't remove that from your wishlist."));
            }
            return false;
        } finally {
            pending.current.delete(productId);
        }
    }, [toast, setOverride]);

    const toggle = useCallback(
        (product) => (isWishlisted(product) ? remove(product.id) : add(product)),
        [isWishlisted, add, remove]
    );

    const value = useMemo(() => ({
        items,
        count: items.length,
        loaded,
        loading,
        error,
        isWishlisted,
        toggle,
        add,
        remove,
        reload: load,
    }), [items, loaded, loading, error, isWishlisted, toggle, add, remove, load]);

    return <WishlistContext.Provider value={value}>{children}</WishlistContext.Provider>;
}

export function useWishlist() {
    const ctx = useContext(WishlistContext);
    if (!ctx) throw new Error("useWishlist must be used within a WishlistProvider");
    return ctx;
}
