import { useEffect, useRef } from "react";
import { Outlet, useLocation } from "react-router-dom";
import { LuLock } from "react-icons/lu";
import Navbar from "../Navbar";
import Logo from "../Logo";
import { useWishlist } from "../../context/WishlistContext";
import { useToast } from "../../context/ToastContext";

function Layout() {
    const { pathname } = useLocation();
    // Each page starts at the top; the old app kept the previous scroll position.
    useEffect(() => {
        window.scrollTo(0, 0);
    }, [pathname]);

    // A failed wishlist load would otherwise only show as an empty heart count. The wishlist page shows its own
    // "didn't load / Try again" panel, so elsewhere it becomes an error toast, which stays until dismissed.
    const { error: wishlistError, loaded: wishlistLoaded } = useWishlist();
    const toast = useToast();
    const announced = useRef(null);
    useEffect(() => {
        if (!wishlistError || wishlistLoaded) {
            announced.current = null;
            return;
        }
        if (announced.current === wishlistError || pathname.replace(/\/+$/, "") === "/wishlist") return;
        announced.current = wishlistError;
        toast.error(wishlistError);
    }, [wishlistError, wishlistLoaded, pathname, toast]);

    return (
        <div className="flex min-h-screen flex-col">
            <Navbar />
            <main id="main" className="flex-1">
                <Outlet />
            </main>
            <footer className="mt-20 border-t border-line dark:border-line-dark">
                <div className="container-page flex flex-col gap-4 py-8 text-sm text-ink-soft sm:flex-row sm:items-center sm:justify-between dark:text-slate-400">
                    <Logo />
                    <p className="flex items-center gap-2">
                        <LuLock className="h-4 w-4" aria-hidden />
                        Payments are processed securely by Stripe.
                    </p>
                    <p>© {new Date().getFullYear()} TitanGym</p>
                </div>
            </footer>
        </div>
    );
}

export default Layout;
