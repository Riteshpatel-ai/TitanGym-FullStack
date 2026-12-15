import { Link } from "react-router-dom";
import { useCart } from "../../context/CartContext";
import { formatPrice } from "../../lib/format";
import ProductImage from "../ProductImage";
import QuantityStepper from "./QuantityStepper";

/** One cart line. Used by the cart drawer and the cart page. */
function CartLine({ item, onNavigate, compact = false }) {
    const { updateCartItemQuantity, removeCartItem, isPending } = useCart();
    const { product } = item;
    const stock = typeof product.quantity === "number" ? product.quantity : Infinity;
    const busy = isPending(item.id);

    return (
        <li className={`flex gap-4 py-4 ${busy ? "opacity-60" : ""}`}>
            <Link to={`/product/${product.id}`} onClick={onNavigate} className="shrink-0 rounded-lg">
                <ProductImage
                    src={product.imageUrl}
                    alt={product.name}
                    className={`${compact ? "h-20 w-20" : "h-24 w-24 sm:h-28 sm:w-28"} rounded-lg border border-line dark:border-line-dark`}
                    imgClassName=""
                />
            </Link>
            <div className="flex min-w-0 flex-1 flex-col">
                <div className="flex items-start justify-between gap-3">
                    <Link
                        to={`/product/${product.id}`}
                        onClick={onNavigate}
                        className="line-clamp-2 font-semibold leading-snug hover:text-cobalt dark:hover:text-cobalt-light"
                    >
                        {product.name}
                    </Link>
                    <span className="price shrink-0 font-semibold">
                        {formatPrice(Number(product.price) * item.quantity)}
                    </span>
                </div>
                <p className="mt-0.5 text-sm text-ink-faint">{formatPrice(product.price)} each</p>
                <div className="mt-auto flex items-center justify-between pt-3">
                    <QuantityStepper
                        size="sm"
                        label={product.name}
                        quantity={item.quantity}
                        disabled={busy}
                        maxReached={item.quantity >= stock}
                        onDecrease={() => updateCartItemQuantity(item.id, item.quantity - 1)}
                        onIncrease={() => updateCartItemQuantity(item.id, item.quantity + 1)}
                    />
                    {!compact && (
                        <button
                            type="button"
                            onClick={() => removeCartItem(item.id)}
                            disabled={busy}
                            className="text-sm font-medium text-ink-soft underline-offset-4 hover:text-red-600 hover:underline dark:text-slate-400 dark:hover:text-red-400"
                        >
                            Remove
                        </button>
                    )}
                </div>
            </div>
        </li>
    );
}

export default CartLine;
