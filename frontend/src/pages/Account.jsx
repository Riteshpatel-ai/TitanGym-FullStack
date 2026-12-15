import { Link, useNavigate } from "react-router-dom";
import { LuChevronRight, LuHeart, LuLaptop, LuLogOut, LuReceipt, LuRotateCcw } from "react-icons/lu";
import { useAuth } from "../context/AuthContext";
import { useToast } from "../context/ToastContext";
import { useWishlist } from "../context/WishlistContext";
import { useDocumentTitle } from "../hooks/useDocumentTitle";
import { usernameFromToken } from "../lib/token";
import EmptyState from "../components/EmptyState";
import OrderRow from "../components/OrderRow";
import { useOrders } from "../hooks/useOrders";

const RECENT = 3;

const cardClass =
    "panel group flex min-h-[4.5rem] w-full items-center gap-4 p-4 text-left transition-colors hover:border-ink-faint dark:hover:border-ink-soft-dark";

function CardBody({ icon: Icon, title, detail }) {
    return (
        <>
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-ink/5 text-ink-soft dark:bg-white/10 dark:text-slate-300">
                <Icon className="h-5 w-5" aria-hidden />
            </span>
            <span className="min-w-0 flex-1">
                <span className="block font-semibold text-ink group-hover:text-cobalt dark:text-white dark:group-hover:text-cobalt-light">{title}</span>
                {detail && <span className="block text-sm text-ink-soft dark:text-ink-soft-dark">{detail}</span>}
            </span>
            <LuChevronRight className="h-5 w-5 shrink-0 text-ink-faint" aria-hidden />
        </>
    );
}

/** The customer's home: who is signed in, the latest orders, and links to the wishlist, devices and sign out. */
function Account() {
    const { token, logout } = useAuth();
    const { count: wishCount, loaded: wishLoaded } = useWishlist();
    const toast = useToast();
    const navigate = useNavigate();
    const username = usernameFromToken(token);
    useDocumentTitle("Your account");

    const { orders, totalItems, loading, error, reload } = useOrders({ page: 0, size: RECENT });

    const signOut = async () => {
        await logout();
        toast.success("You're signed out.");
        navigate("/login");
    };

    let recent;
    if (error) {
        recent = (
            <EmptyState
                icon={LuRotateCcw}
                title="Your orders didn't load"
                action={<button type="button" onClick={reload} className="btn-secondary">Try again</button>}
            >
                {error}
            </EmptyState>
        );
    } else if (loading) {
        recent = (
            <ul aria-hidden className="space-y-3">
                {[0, 1].map((i) => (
                    <li key={i} className="panel flex items-center gap-4 p-4">
                        <div className="skeleton h-16 w-16 rounded-lg" />
                        <div className="flex-1 space-y-2">
                            <div className="skeleton h-4 w-32" />
                            <div className="skeleton h-3.5 w-40" />
                        </div>
                    </li>
                ))}
            </ul>
        );
    } else if (orders.length === 0) {
        recent = (
            <div className="panel">
                <EmptyState icon={LuReceipt} title="No orders yet" action={<Link to="/products" className="btn-primary">Browse products</Link>}>
                    When you buy something, it shows up here.
                </EmptyState>
            </div>
        );
    } else {
        recent = (
            <ul className="space-y-3">
                {orders.map((o) => (
                    <li key={o.id}>
                        <OrderRow order={o} />
                    </li>
                ))}
            </ul>
        );
    }

    return (
        <div className="container-page max-w-5xl pt-10">
            <header className="mb-8 border-b border-line pb-6 dark:border-line-dark">
                <h1 className="break-words text-4xl font-extrabold sm:text-5xl">{username || "Your account"}</h1>
                <p className="mt-2 text-ink-soft dark:text-ink-soft-dark">Your orders, saved products and signed-in devices.</p>
            </header>

            <div className="grid gap-10 lg:grid-cols-[1fr_20rem]">
                <section className="min-w-0" aria-labelledby="recent-orders-title" aria-busy={loading}>
                    <div className="mb-4 flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
                        <h2 id="recent-orders-title" className="text-2xl font-bold">Recent orders</h2>
                        {!loading && !error && totalItems > 0 && (
                            <Link to="/orders" className="inline-flex min-h-[2.75rem] items-center font-semibold text-cobalt underline-offset-4 hover:underline dark:text-cobalt-light">
                                See all orders{totalItems > RECENT ? ` (${totalItems})` : ""}
                            </Link>
                        )}
                    </div>
                    {recent}
                </section>

                <section className="min-w-0" aria-labelledby="account-links-title">
                    <h2 id="account-links-title" className="mb-4 text-2xl font-bold">Account</h2>
                    <ul className="space-y-3">
                        <li>
                            <Link to="/wishlist" className={cardClass}>
                                <CardBody
                                    icon={LuHeart}
                                    title="Wishlist"
                                    detail={wishLoaded ? `${wishCount} ${wishCount === 1 ? "product" : "products"} saved` : "Products you saved"}
                                />
                            </Link>
                        </li>
                        <li>
                            <Link to="/account/sessions" className={cardClass}>
                                <CardBody icon={LuLaptop} title="Signed-in devices" detail="See where you're signed in" />
                            </Link>
                        </li>
                        <li>
                            <button type="button" onClick={signOut} className={cardClass}>
                                <CardBody icon={LuLogOut} title="Sign out" detail="On this device" />
                            </button>
                        </li>
                    </ul>
                </section>
            </div>
        </div>
    );
}

export default Account;
