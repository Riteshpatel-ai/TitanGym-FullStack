import {createContext, useCallback, useContext, useEffect, useState} from "react";
import axios from "../api/axios";
import {useAuth} from "./AuthContext";
import Alert from "../components/Alert";

// Show the app's own 4xx message (e.g. "Not enough product in stock"); otherwise the fallback text.
function cartErrorMessage(error, fallback) {
    const status = error?.response?.status;
    const data = error?.response?.data;
    if (status === 401 || status === 403) return "Your session has expired. Please sign in again.";
    if (status >= 400 && status < 500 && typeof data?.error === "string" && data.status === undefined) return data.error;
    return fallback;
}

const CartContext = createContext();


export const CartProvider = ({ children }) => {
    const [cartItems, setCartItems] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState(null);

    const {token} = useAuth();

        const fetchCartItems = async () => {
            setLoading(true);
            try {
                const response = await axios.get("/api/v1/cart", {
                    headers: {
                        Authorization: `Bearer ${localStorage.getItem("authToken")}`,
                        "Content-Type": "application/json",
                    },
                });
                setCartItems(response.data || []);
            }
            catch (error) {
                setError("Failed to fetch cart items. Please try again later.");
            }
            finally {
                setLoading(false);
            }
        };
        
        const addCartItem = async (productId) => {
            try {
                const response = await axios.post("/api/v1/cart/add",
                    { productId: productId, quantity: 1 }, {
                    headers: {
                        Authorization: `Bearer ${localStorage.getItem("authToken")}`,
                        "Content-Type": "application/json",
                    },
                })
                const saved = response.data;
                setCartItems((prevItems) => prevItems.some(item => item.id === saved.id)
                    ? prevItems.map(item => item.id === saved.id ? saved : item)
                    : [...prevItems, saved]);
                return true;
            }
            catch (error) {
                setError(cartErrorMessage(error, "Failed to add item to cart. Please try again later."));
                return false;
            }
        }

        const removeCartItem = async (id) => {
            try {
                await axios.delete(`/api/v1/cart/${id}`, {
                    headers: {
                        Authorization: `Bearer ${localStorage.getItem("authToken")}`,
                        "Content-Type": "application/json",
                    },
                });
                setCartItems((prevItems) => prevItems.filter(item => item.id !== id));
                return true;
            }
            catch (error) {
                setError(cartErrorMessage(error, "Failed to remove item from cart. Please try again later."));
                return false;
            }
        }

        const updateCartItemQuantity = async (id, quantity) => {
            try {
                await axios.patch(`/api/v1/cart/${id}`, { quantity }, {
                    headers: {
                        Authorization: `Bearer ${localStorage.getItem("authToken")}`,
                        "Content-Type": "application/json",
                    },
                });
                setCartItems(prevItems =>
                    prevItems.map(item =>
                        item.id === id ? { ...item, quantity } : item
                    )
                );
                return true;
            }
            catch (error) {
                setError(cartErrorMessage(error, "Failed to update item quantity. Please try again later."));
                return false;
            }
        }

        const clearError = useCallback(() => setError(null), []);

        const subTotal = cartItems.reduce((total, item) => total + item.product.price * item.quantity, 0).toFixed(2);

    useEffect(() => {
        if (token) {
            fetchCartItems();
        }
    }
    , [token]);
    return (
        <CartContext.Provider value={{
            cartItems,
            loading,
            error,
            subTotal,
            addCartItem,
            removeCartItem,
            updateCartItemQuantity,
            clearError
        }}>
            {error && <Alert message={error} onClose={clearError} />}
            {children}
        </CartContext.Provider>
    );

}

export const useCart = () => {
    const context = useContext(CartContext);
    if (!context) {
        throw new Error("useCart must be used within a CartProvider");
    }
    return context;
}



