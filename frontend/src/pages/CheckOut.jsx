import { useState } from "react";
import { Link } from "react-router-dom";
import { LuCircleAlert, LuLock, LuShoppingBag } from "react-icons/lu";
import { useCart } from "../context/CartContext";
import { useToast } from "../context/ToastContext";
import axios, { errorMessage } from "../api/axios";
import OrderSummary from "../components/Cart/OrderSummary";
import EmptyState from "../components/EmptyState";
import Spinner from "../components/Spinner";
import { formatPrice } from "../lib/format";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

// Indian market: delivery within India only. States and union territories, alphabetical.
const STATES = [
    "Andaman and Nicobar Islands", "Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chandigarh",
    "Chhattisgarh", "Dadra and Nagar Haveli and Daman and Diu", "Delhi", "Goa", "Gujarat", "Haryana",
    "Himachal Pradesh", "Jammu and Kashmir", "Jharkhand", "Karnataka", "Kerala", "Ladakh", "Lakshadweep",
    "Madhya Pradesh", "Maharashtra", "Manipur", "Meghalaya", "Mizoram", "Nagaland", "Odisha", "Puducherry",
    "Punjab", "Rajasthan", "Sikkim", "Tamil Nadu", "Telangana", "Tripura", "Uttar Pradesh", "Uttarakhand",
    "West Bengal",
];

const FIELDS = {
    name: { label: "Full name", autoComplete: "name", placeholder: "Priya Sharma" },
    email: { label: "Email", type: "email", autoComplete: "email", placeholder: "priya@example.com" },
    phone: { label: "Mobile number", type: "tel", autoComplete: "tel-national", placeholder: "98765 43210", inputMode: "numeric", prefix: "+91" },
    address: { label: "Flat, house no., street, area", autoComplete: "street-address", placeholder: "Flat 12, MG Road, Indiranagar" },
    city: { label: "City", autoComplete: "address-level2", placeholder: "Bengaluru" },
    postal: { label: "PIN code", autoComplete: "postal-code", placeholder: "560001", inputMode: "numeric", maxLength: 6 },
};

// Field order on screen, so focus goes to the first wrong field.
const ORDER = ["name", "email", "phone", "address", "city", "postal", "state"];

function validate(values) {
    const errors = {};
    Object.entries({ ...FIELDS, state: { label: "State" } }).forEach(([key, f]) => {
        if (!values[key]?.trim()) errors[key] = `Enter your ${f.label.toLowerCase()}.`;
    });
    const mobile = (values.phone || "").replace(/[\s-]/g, "").replace(/^(\+91|0)/, "");
    if (values.phone && !/^[6-9]\d{9}$/.test(mobile)) errors.phone = "Enter a 10-digit Indian mobile number, like 98765 43210.";
    if (values.postal && !/^[1-9]\d{5}$/.test(values.postal.trim())) errors.postal = "Enter a 6-digit PIN code, like 560001.";
    if (values.email && !/^\S+@\S+\.\S+$/.test(values.email)) errors.email = "Enter an email like name@example.com.";
    if (!values.state) errors.state = "Choose your state.";
    return Object.fromEntries(ORDER.filter((k) => errors[k]).map((k) => [k, errors[k]]));
}

function Field({ name, errors, className = "" }) {
    const f = FIELDS[name];
    const errorId = `${name}-error`;
    return (
        <div className={className}>
            <label htmlFor={name} className="field-label">{f.label}</label>
            <div className="relative">
            {f.prefix && (
                <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-[15px] text-ink-soft dark:text-ink-soft-dark" aria-hidden>
                    {f.prefix}
                </span>
            )}
            <input
                id={name}
                name={name}
                type={f.type || "text"}
                autoComplete={f.autoComplete}
                placeholder={f.placeholder}
                inputMode={f.inputMode}
                maxLength={f.maxLength}
                className={`field ${f.prefix ? "pl-12" : ""}`}
                aria-required="true"
                aria-invalid={!!errors[name]}
                aria-describedby={errors[name] ? errorId : undefined}
            />
            </div>
            {errors[name] && <p id={errorId} className="field-error">{errors[name]}</p>}
        </div>
    );
}

function CheckOut() {
    useDocumentTitle("Checkout");
    const { cartItems, subTotalNumber, itemCount, loading, refreshCart } = useCart();
    const toast = useToast();
    const [errors, setErrors] = useState({});
    const [submitting, setSubmitting] = useState(false);
    // A problem with the whole order (e.g. 409 "Only 2 left of …"), shown next to the pay button.
    const [payError, setPayError] = useState(null);

    if (loading && cartItems.length === 0) return <Spinner label="Loading your cart" />;

    if (cartItems.length === 0) {
        return (
            <EmptyState icon={LuShoppingBag} title="Nothing to check out" action={<Link to="/products" className="btn-primary">Browse products</Link>}>
                Your cart is empty. Add a product first.
            </EmptyState>
        );
    }

    const handleSubmit = async (e) => {
        e.preventDefault();
        const values = Object.fromEntries(new FormData(e.currentTarget).entries());
        const found = validate(values);
        setErrors(found);
        const firstInvalid = Object.keys(found)[0];
        if (firstInvalid) {
            document.getElementById(firstInvalid)?.focus();
            return;
        }

        setSubmitting(true);
        setPayError(null);
        try {
            // The server prices the cart from its own database and builds the return addresses itself;
            // the browser only sends who and where to deliver to.
            const { name, email, phone, address, city, state, postal } = values;
            const { data } = await axios.post("/api/v1/stripe/create-checkout-session", {
                name, email, phone, address, city, state, postal,
            });
            if (data?.url) {
                window.location.assign(data.url);
                return;
            }
            toast.error("Checkout didn't start. Try again.");
        } catch (err) {
            // Field errors from the server come back as { field: message }: show them on the form.
            const body = err.response?.status === 400 ? err.response.data : null;
            const fieldErrors = body && !body.error ? body : null;
            if (fieldErrors) {
                setErrors(fieldErrors);
                const first = ORDER.find((k) => fieldErrors[k]);
                if (first) document.getElementById(first)?.focus();
            } else {
                const stockProblem = err.response?.status === 409;
                setPayError({ message: errorMessage(err, "Checkout didn't start. Try again."), stockProblem });
                // Stock changed since the cart loaded: fetch it again so the lines show current quantities.
                if (stockProblem) refreshCart();
            }
        }
        setSubmitting(false);
    };

    return (
        <div className="container-page pt-10">
            <h1 className="mb-8 text-4xl font-extrabold sm:text-5xl">Checkout</h1>
            <div className="grid items-start gap-8 lg:grid-cols-[1fr_380px]">
                <form id="checkout-form" onSubmit={handleSubmit} noValidate className="space-y-8">
                    <p className="text-sm text-ink-soft dark:text-ink-soft-dark">All fields are required.</p>
                    <fieldset className="panel p-6">
                        <legend className="float-left mb-5 w-full font-display text-xl font-bold">Contact</legend>
                        <div className="clear-both grid gap-5 sm:grid-cols-2">
                            <Field name="name" errors={errors} className="sm:col-span-2" />
                            <Field name="email" errors={errors} />
                            <Field name="phone" errors={errors} />
                        </div>
                    </fieldset>

                    <fieldset className="panel p-6">
                        <legend className="float-left mb-5 w-full font-display text-xl font-bold">Delivery address</legend>
                        <p className="clear-both -mt-2 mb-5 text-sm text-ink-soft dark:text-ink-soft-dark">We deliver within India.</p>
                        <input type="hidden" name="country" value="India" />
                        <div className="clear-both grid gap-5 sm:grid-cols-2">
                            <Field name="address" errors={errors} className="sm:col-span-2" />
                            <Field name="city" errors={errors} />
                            <Field name="postal" errors={errors} />
                            <div className="sm:col-span-2">
                                <label htmlFor="state" className="field-label">State</label>
                                <select
                                    id="state"
                                    name="state"
                                    autoComplete="address-level1"
                                    defaultValue=""
                                    aria-required="true"
                                    className="field"
                                    aria-invalid={!!errors.state}
                                    aria-describedby={errors.state ? "state-error" : undefined}
                                >
                                    <option value="" disabled>Choose a state</option>
                                    {STATES.map((st) => <option key={st} value={st}>{st}</option>)}
                                </select>
                                {errors.state && <p id="state-error" className="field-error">{errors.state}</p>}
                            </div>
                        </div>
                    </fieldset>
                </form>

                <div className="lg:sticky lg:top-24">
                    <OrderSummary itemCount={itemCount} subTotal={subTotalNumber} lines={cartItems}>
                        <button type="submit" form="checkout-form" disabled={submitting} className="btn-primary h-12 w-full text-base">
                            <LuLock className="h-4 w-4" aria-hidden />
                            {submitting ? "Opening Stripe…" : `Pay ${formatPrice(subTotalNumber)}`}
                        </button>
                        {payError && (
                            <div role="alert" className="mt-3 flex items-start gap-2 rounded-lg bg-danger-soft px-3 py-2.5 text-sm text-danger-strong dark:bg-danger-vivid/10 dark:text-danger-pale">
                                <LuCircleAlert className="mt-0.5 h-4 w-4 shrink-0" aria-hidden />
                                <p>
                                    {payError.message}
                                    {payError.stockProblem && (
                                        <>
                                            {" "}
                                            <Link to="/cart" className="font-semibold underline underline-offset-2">Go to your cart</Link>
                                        </>
                                    )}
                                </p>
                            </div>
                        )}
                        <p className="mt-3 text-center text-sm text-ink-faint">
                            You'll enter your card on Stripe's secure page.
                        </p>
                    </OrderSummary>
                </div>
            </div>
        </div>
    );
}

export default CheckOut;
