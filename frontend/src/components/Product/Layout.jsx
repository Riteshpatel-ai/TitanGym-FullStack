import { useEffect } from "react";
import { Outlet, useLocation } from "react-router-dom";
import { LuLock } from "react-icons/lu";
import Navbar from "../Navbar";
import Logo from "../Logo";

function Layout() {
    const { pathname } = useLocation();
    // Each page starts at the top; the old app kept the previous scroll position.
    useEffect(() => {
        window.scrollTo(0, 0);
    }, [pathname]);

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
