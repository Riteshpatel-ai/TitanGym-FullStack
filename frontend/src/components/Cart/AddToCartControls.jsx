import { useEffect, useRef } from "react";
import { LuShoppingBag } from "react-icons/lu";
import { useCart } from "../../context/CartContext";
import QuantityStepper from "./QuantityStepper";

/**
 * Add-to-cart button that becomes a quantity stepper once the product is in the cart.
 * The quantity always comes from the cart itself, so it can't drift out of sync.
 */
function AddToCartControls({ product, size = "md", block = false }) {
    const { cartItems, addCartItem, updateCartItemQuantity, isPending, loading: cartLoading, error: cartError } = useCart();
    const wrapRef = useRef(null);
    const moveFocus = useRef(false);
    const line = product?.id ? cartItems.find((item) => item.product?.id === product.id) : undefined;
    const inCart = !!line;

    // Only after the user's own press, so page loads never steal focus.
    useEffect(() => {
        if (!moveFocus.current || !wrapRef.current) return;
        moveFocus.current = false;
        const target = wrapRef.current.querySelector('[aria-label="Increase quantity"]') || wrapRef.current.querySelector("button");
        target?.focus();
    }, [inCart]);

    if (!product?.id) return null;

    const stock = typeof product.quantity === "number" ? product.quantity : Infinity;
    const soldOut = stock <= 0;
    const busy = isPending(`p${product.id}`) || (line && isPending(line.id));

    if (line) {
        return (
            <span ref={wrapRef} className="inline-flex">
            <QuantityStepper
                size={size}
                label={product.name}
                quantity={line.quantity}
                disabled={busy}
                maxReached={line.quantity >= stock}
                onDecrease={() => {
                    if (line.quantity === 1) moveFocus.current = true;
                    updateCartItemQuantity(line.id, line.quantity - 1);
                }}
                onIncrease={() => updateCartItemQuantity(line.id, line.quantity + 1)}
            />
            </span>
        );
    }

    return (
        <span ref={wrapRef} className={block ? "flex" : "inline-flex"}>
        <button
            type="button"
            onClick={() => {
                moveFocus.current = true;
                addCartItem(product.id);
            }}
            // The API sets (not increments) the quantity, so wait until we know what is already in the cart.
            disabled={busy || soldOut || cartLoading || !!cartError}
            title={cartError ? "Your cart didn't load. Reload the page to add items." : undefined}
            className={`btn-primary ${size === "sm" ? "h-9 px-3 text-sm" : ""} ${block ? "w-full" : ""}`}
        >
            <LuShoppingBag className="h-4 w-4" aria-hidden />
            {soldOut ? "Sold out" : busy ? "Adding…" : "Add to cart"}
        </button>
        </span>
    );
}

export default AddToCartControls;
