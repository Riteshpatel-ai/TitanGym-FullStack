import { useEffect, useRef } from "react";
import { Link, useNavigate } from "react-router-dom";
import { LuLock, LuShoppingBag, LuX } from "react-icons/lu";
import { useCart } from "../../context/CartContext";
import { formatPrice } from "../../lib/format";
import CartLine from "./CartLine";

/** Slide-over cart. Modal: backdrop click and Escape close it, focus moves in and back out. */
function CartDrawer({ open, onClose }) {
    const { cartItems, subTotalNumber, itemCount, loading, error, refreshCart } = useCart();
    const navigate = useNavigate();
    const closeRef = useRef(null);
    const dialogRef = useRef(null);

    useEffect(() => {
        if (!open) return undefined;
        const previouslyFocused = document.activeElement;
        const prevOverflow = document.body.style.overflow;
        document.body.style.overflow = "hidden";
        closeRef.current?.focus();
        const onKey = (e) => {
            if (e.key === "Escape") onClose();
            if (e.key !== "Tab" || !dialogRef.current) return;
            const focusable = [...dialogRef.current.querySelectorAll(
                'a[href], button:not([disabled]), input:not([disabled]), [tabindex]:not([tabindex="-1"])'
            )];
            if (focusable.length === 0) return;
            const first = focusable[0];
            const last = focusable[focusable.length - 1];
            if (!dialogRef.current.contains(document.activeElement)) {
                e.preventDefault();
                first.focus();
            } else if (e.shiftKey && document.activeElement === first) {
                e.preventDefault();
                last.focus();
            } else if (!e.shiftKey && document.activeElement === last) {
                e.preventDefault();
                first.focus();
            }
        };
        document.addEventListener("keydown", onKey);
        return () => {
            document.body.style.overflow = prevOverflow;
            document.removeEventListener("keydown", onKey);
            previouslyFocused?.focus?.();
        };
    }, [open, onClose]);

    // Removing a line unmounts the button that had focus; put focus back inside the dialog.
    useEffect(() => {
        if (open && dialogRef.current && !dialogRef.current.contains(document.activeElement)) {
            closeRef.current?.focus();
        }
    }, [open, cartItems.length]);

    if (!open) return null;

    const go = (path) => {
        onClose();
        navigate(path);
    };

    return (
        <div className="fixed inset-0 z-[60]">
            <div className="absolute inset-0 animate-fade-in bg-ink/40 backdrop-blur-[2px]" onClick={onClose} aria-hidden />
            <aside
                ref={dialogRef}
                role="dialog"
                aria-modal="true"
                aria-labelledby="cart-drawer-title"
                className="absolute inset-y-0 right-0 flex w-full max-w-md animate-drawer-in flex-col bg-surface shadow-2xl dark:bg-surface-dark"
            >
                <header className="flex items-center justify-between border-b border-line px-5 py-4 dark:border-line-dark">
                    <h2 id="cart-drawer-title" className="text-xl font-bold">
                        Your cart{itemCount > 0 && <span className="ml-2 font-sans text-base font-medium text-ink-faint">{itemCount} {itemCount === 1 ? "item" : "items"}</span>}
                    </h2>
                    <button ref={closeRef} type="button" onClick={onClose} className="icon-btn" aria-label="Close cart">
                        <LuX className="h-5 w-5" />
                    </button>
                </header>

                <div className="flex-1 overflow-y-auto px-5">
                    {error ? (
                        <div className="py-10 text-center">
                            <p className="text-ink-soft dark:text-slate-400">{error}</p>
                            <button type="button" onClick={refreshCart} className="btn-secondary mt-4">Try again</button>
                        </div>
                    ) : loading && cartItems.length === 0 ? (
                        <div className="space-y-4 py-4">
                            {[0, 1].map((i) => (
                                <div key={i} className="flex gap-4">
                                    <div className="skeleton h-20 w-20" />
                                    <div className="flex-1 space-y-2 pt-1">
                                        <div className="skeleton h-4 w-3/4" />
                                        <div className="skeleton h-4 w-1/3" />
                                    </div>
                                </div>
                            ))}
                        </div>
                    ) : cartItems.length === 0 ? (
                        <div className="flex flex-col items-center py-16 text-center">
                            <LuShoppingBag className="h-10 w-10 text-ink-faint" aria-hidden />
                            <p className="mt-4 font-semibold">Your cart is empty</p>
                            <p className="mt-1 text-sm text-ink-soft dark:text-slate-400">Products you add will show up here.</p>
                            <button type="button" onClick={() => go("/products")} className="btn-primary mt-6">Browse products</button>
                        </div>
                    ) : (
                        <ul className="divide-y divide-line dark:divide-line-dark">
                            {cartItems.map((item) => (
                                <CartLine key={item.id} item={item} onNavigate={onClose} compact />
                            ))}
                        </ul>
                    )}
                </div>

                {cartItems.length > 0 && (
                    <footer className="border-t border-line px-5 py-5 dark:border-line-dark">
                        <div className="flex items-baseline justify-between">
                            <span className="font-medium">Subtotal</span>
                            <span className="price text-2xl font-bold">{formatPrice(subTotalNumber)}</span>
                        </div>
                        <button type="button" onClick={() => go("/checkout")} className="btn-primary mt-4 w-full">
                            <LuLock className="h-4 w-4" aria-hidden />
                            Check out
                        </button>
                        <Link to="/cart" onClick={onClose} className="btn-ghost mt-2 w-full">View full cart</Link>
                    </footer>
                )}
            </aside>
        </div>
    );
}

export default CartDrawer;
