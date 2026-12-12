import { useState } from "react";
import { useCart } from "../../context/CartContext";

// The quantity shown always comes from the cart (server state), never from a local counter,
// so a failed request can't leave the button showing a quantity the cart doesn't have.
function AddToCartControls({ id }) {
    const { cartItems, addCartItem, updateCartItemQuantity, removeCartItem } = useCart();
    const [busy, setBusy] = useState(false);

    const existingCartItem = cartItems.find(item => item.product?.id === id);
    const quantity = existingCartItem?.quantity ?? 0;
    const stock = existingCartItem?.product?.quantity;
    const atStockLimit = stock != null && quantity >= stock;

    const run = async (action) => {
        if (busy) return;
        setBusy(true);
        try {
            await action();
        }
        finally {
            setBusy(false);
        }
    };

    const handleAddToCart = () => run(() => addCartItem(id));

    const decreaseQty = () => run(() => (quantity <= 1
        ? removeCartItem(existingCartItem.id)
        : updateCartItemQuantity(existingCartItem.id, quantity - 1)));

    const increaseQty = () => run(() => updateCartItemQuantity(existingCartItem.id, quantity + 1));

    return (
        <div className="h-10 flex justify-center items-center gap-1">
            {existingCartItem ? (
                <div className="flex items-center">
                    <button
                        className="h-10 w-10 text-red-500  rounded-l hover:text-red-400 font-bold text-lg disabled:opacity-50"
                        onClick={decreaseQty}
                        disabled={busy}
                        aria-label="Decrease quantity"
                    >
                        −
                    </button>
                    <span className="h-10 w-10 flex items-center justify-center " data-testid="cart-quantity">
                        {quantity}
                    </span>
                    <button
                        className="h-10 w-10 text-blue-500  rounded-r hover:text-blue-400 font-bold text-lg disabled:opacity-50"
                        onClick={increaseQty}
                        disabled={busy || atStockLimit}
                        aria-label="Increase quantity"
                        title={atStockLimit ? "No more in stock" : undefined}
                    >
                        +
                    </button>
                </div>
            ) : (
                <button
                    className="h-10 px-6 bg-blue-500 text-white rounded hover:bg-blue-600 disabled:opacity-50"
                    onClick={handleAddToCart}
                    disabled={busy}
                >
                    Add to Cart
                </button>
            )}
        </div>

    );
}

export default AddToCartControls;
