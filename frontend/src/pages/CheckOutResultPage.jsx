import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { LuCircleCheck, LuCircleX, LuClock } from "react-icons/lu";
import axios, { errorMessage } from "../api/axios";
import { useCart } from "../context/CartContext";
import { useDocumentTitle } from "../hooks/useDocumentTitle";
import Spinner from "../components/Spinner";

const COPY = {
    paid: {
        title: "Payment received",
        body: "Thanks for your order. We'll get it ready to ship.",
    },
    pending: {
        title: "Payment not confirmed yet",
        body: "Stripe hasn't confirmed this payment. If you were charged, your order is safe: refresh this page in a minute.",
    },
    cancelled: {
        title: "Checkout cancelled",
        body: "You haven't been charged. Your cart is still saved.",
    },
};

/**
 * Stripe sends the customer back here. On success the server checks the session with Stripe
 * (never trusting the URL alone) and empties the cart once the payment is confirmed.
 */
function CheckOutResultPage({ success }) {
    const [params] = useSearchParams();
    const sessionId = params.get("session_id");
    const { refreshCart } = useCart();
    const [state, setState] = useState(success ? "checking" : "cancelled");
    const [problem, setProblem] = useState("");
    const [orderId, setOrderId] = useState(null);

    useEffect(() => {
        if (!success) {
            refreshCart();
            return undefined;
        }
        if (!sessionId) {
            setState("pending");
            return undefined;
        }
        let active = true;
        axios
            .post("/api/v1/stripe/confirm", { sessionId })
            .then(({ data }) => {
                if (!active) return;
                setOrderId(data?.orderId ?? null);
                setState("paid");
            })
            .catch((err) => {
                if (!active) return;
                setProblem(errorMessage(err, ""));
                setState("pending");
            })
            .finally(() => active && refreshCart());
        return () => {
            active = false;
        };
    }, [success, sessionId, refreshCart]);

    const copy = COPY[state] ?? COPY.pending;
    useDocumentTitle(state === "checking" ? "Confirming payment" : copy.title);

    if (state === "checking") return <Spinner label="Confirming your payment" />;

    const Icon = state === "paid" ? LuCircleCheck : state === "pending" ? LuClock : LuCircleX;
    const iconColour = state === "paid" ? "text-emerald-600 dark:text-emerald-400" : "text-ink-faint";

    return (
        <div className="container-page flex flex-col items-center py-20 text-center">
            <Icon className={`h-14 w-14 ${iconColour}`} aria-hidden />
            <h1 className="mt-6 text-4xl font-extrabold sm:text-5xl">{copy.title}</h1>
            <p className="mt-4 max-w-md text-lg text-ink-soft dark:text-slate-400">{copy.body}</p>
            {state === "pending" && problem && (
                <p className="mt-2 max-w-md text-sm text-ink-faint">{problem}</p>
            )}
            <div className="mt-8 flex flex-wrap justify-center gap-3">
                {state === "paid" && (
                    <>
                        {orderId != null && <Link to={`/orders/${orderId}`} className="btn-primary">View your order</Link>}
                        <Link to="/products" className={orderId != null ? "btn-secondary" : "btn-primary"}>Keep shopping</Link>
                    </>
                )}
                {state === "pending" && (
                    <>
                        <button type="button" className="btn-primary" onClick={() => window.location.reload()}>
                            Check again
                        </button>
                        <Link to="/cart" className="btn-secondary">View cart</Link>
                    </>
                )}
                {state === "cancelled" && (
                    <>
                        <Link to="/checkout" className="btn-primary">Return to checkout</Link>
                        <Link to="/cart" className="btn-secondary">View cart</Link>
                    </>
                )}
            </div>
        </div>
    );
}

export default CheckOutResultPage;
