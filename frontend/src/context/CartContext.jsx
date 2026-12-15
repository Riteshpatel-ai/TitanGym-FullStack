import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import axios, { errorMessage } from "../api/axios";
import { useAuth } from "./AuthContext";
import { useToast } from "./ToastContext";

const CartContext = createContext(null);

export const CartProvider = ({ children }) => {
    const [cartItems, setCartItems] = useState([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState(null);
    // Cart line ids / product ids with a request in flight, so buttons can't race each other.
    const [pending, setPending] = useState(() => new Set());

    const { token } = useAuth();
    const toast = useToast();
    // Bumped on every sign-in/sign-out; responses from an older session are dropped.
    const session = useRef(0);
    const guard = useCallback((fn) => {
        const at = session.current;
        return (...args) => {
            if (session.current === at) fn(...args);
        };
    }, []);

    const track = useCallback(async (key, fn) => {
        setPending((s) => new Set(s).add(key));
        try {
            return await fn();
        } finally {
            setPending((s) => {
                const next = new Set(s);
                next.delete(key);
                return next;
            });
        }
    }, []);

    const fetchCartItems = useCallback(async () => {
        setLoading(true);
        setError(null);
        try {
            const set = guard((data) => setCartItems(Array.isArray(data) ? data : []));
            const response = await axios.get("/api/v1/cart");
            set(response.data);
        } catch (err) {
            guard(setError)(errorMessage(err, "Couldn't load your cart."));
        } finally {
            setLoading(false);
        }
    }, [guard]);

    /** Add one unit of a product. Upserts: the API returns the existing line when the product is already in the cart. */
    const addCartItem = useCallback((productId, quantity = 1) =>
        track(`p${productId}`, async () => {
            try {
                const apply = guard(setCartItems);
                const { data } = await axios.post("/api/v1/cart/add", { productId, quantity });
                apply((items) =>
                    items.some((i) => i.id === data.id)
                        ? items.map((i) => (i.id === data.id ? data : i))
                        : [...items, data]
                );
                return true;
            } catch (err) {
                toast.error(errorMessage(err, "Couldn't add that to your cart."));
                return false;
            }
        }), [track, toast, guard]);

    const removeCartItem = useCallback((id) =>
        track(id, async () => {
            try {
                await axios.delete(`/api/v1/cart/${id}`);
                setCartItems((items) => items.filter((i) => i.id !== id));
            } catch (err) {
                toast.error(errorMessage(err, "Couldn't remove that item."));
            }
        }), [track, toast]);

    /** Set a line's quantity. Quantity below 1 removes the line (the API clamps PATCH to >= 1). */
    const updateCartItemQuantity = useCallback((id, quantity) => {
        if (quantity < 1) return removeCartItem(id);
        return track(id, async () => {
            try {
                await axios.patch(`/api/v1/cart/${id}`, { quantity });
                setCartItems((items) => items.map((i) => (i.id === id ? { ...i, quantity } : i)));
            } catch (err) {
                toast.error(errorMessage(err, "Couldn't update the quantity."));
            }
        });
    }, [track, toast, removeCartItem]);

    // Load the cart for the signed-in user; forget it on sign-out so the next user never sees it.
    useEffect(() => {
        session.current += 1;
        if (token) {
            fetchCartItems();
        } else {
            setCartItems([]);
            setError(null);
        }
    }, [token, fetchCartItems]);

    const value = useMemo(() => {
        const subTotalNumber = cartItems.reduce(
            (total, item) => total + Number(item.product?.price || 0) * item.quantity, 0);
        return {
            cartItems,
            loading,
            error,
            subTotal: subTotalNumber.toFixed(2),
            subTotalNumber,
            itemCount: cartItems.reduce((n, item) => n + item.quantity, 0),
            isPending: (key) => pending.has(key),
            addCartItem,
            removeCartItem,
            updateCartItemQuantity,
            refreshCart: fetchCartItems,
        };
    }, [cartItems, loading, error, pending, addCartItem, removeCartItem, updateCartItemQuantity, fetchCartItems]);

    return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
};

export const useCart = () => {
    const context = useContext(CartContext);
    if (!context) {
        throw new Error("useCart must be used within a CartProvider");
    }
    return context;
};
