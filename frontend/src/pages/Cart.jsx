import { Link } from "react-router-dom";
import { LuLock, LuRotateCcw, LuShoppingBag } from "react-icons/lu";
import { useCart } from "../context/CartContext";
import CartLine from "../components/Cart/CartLine";
import OrderSummary from "../components/Cart/OrderSummary";
import EmptyState from "../components/EmptyState";
import Spinner from "../components/Spinner";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

function Cart() {
    useDocumentTitle("Your cart");
    const { cartItems, loading, error, refreshCart, subTotalNumber, itemCount } = useCart();

    if (loading && cartItems.length === 0) return <Spinner label="Loading your cart" />;

    if (error) {
        return (
            <EmptyState icon={LuRotateCcw} title="Your cart didn't load" action={<button type="button" onClick={refreshCart} className="btn-secondary">Try again</button>}>
                {error}
            </EmptyState>
        );
    }

    if (cartItems.length === 0) {
        return (
            <EmptyState icon={LuShoppingBag} title="Your cart is empty" action={<Link to="/products" className="btn-primary">Browse products</Link>}>
                Find something you like and add it here.
            </EmptyState>
        );
    }

    return (
        <div className="container-page pt-10">
            <h1 className="mb-8 text-4xl font-extrabold sm:text-5xl">Your cart</h1>
            <div className="grid items-start gap-8 lg:grid-cols-[1fr_380px]">
                <ul className="panel divide-y divide-line px-5 dark:divide-line-dark">
                    {cartItems.map((item) => (
                        <CartLine key={item.id} item={item} />
                    ))}
                </ul>
                <div className="lg:sticky lg:top-24">
                    <OrderSummary itemCount={itemCount} subTotal={subTotalNumber}>
                        <Link to="/checkout" className="btn-primary w-full">
                            <LuLock className="h-4 w-4" aria-hidden />
                            Check out
                        </Link>
                        <Link to="/products" className="btn-ghost mt-2 w-full">Keep shopping</Link>
                    </OrderSummary>
                </div>
            </div>
        </div>
    );
}

export default Cart;
