import { useCallback, useEffect, useState } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import { LuHeart, LuLogOut, LuMenu, LuMoon, LuShoppingBag, LuSun, LuUser, LuX } from "react-icons/lu";
import SearchBar from "./SearchBar";
import CartDrawer from "./Cart/CartDrawer";
import Logo from "./Logo";
import { useCart } from "../context/CartContext";
import { useWishlist } from "../context/WishlistContext";
import { useAuth } from "../context/AuthContext";
import { useToast } from "../context/ToastContext";
import { useTheme } from "../hooks/useTheme";

const navLinkClass = ({ isActive }) =>
    `rounded-lg px-3 py-2 text-[15px] font-medium transition-colors ${
        isActive
            ? "text-ink underline decoration-tag decoration-[3px] underline-offset-[10px] dark:text-white"
            : "text-ink-soft hover:text-ink dark:text-slate-400 dark:hover:text-white"
    }`;

function Navbar() {
    const [cartOpen, setCartOpen] = useState(false);
    const [menuOpen, setMenuOpen] = useState(false);
    const { itemCount } = useCart();
    const { count: wishCount } = useWishlist();
    const { logout } = useAuth();
    const toast = useToast();
    const { dark, toggle } = useTheme();
    const navigate = useNavigate();
    const location = useLocation();

    const closeCart = useCallback(() => setCartOpen(false), []);

    useEffect(() => {
        setMenuOpen(false);
    }, [location.pathname]);

    const signOut = async () => {
        await logout();
        toast.success("You're signed out.");
        navigate("/login");
    };

    const ThemeIcon = dark ? LuSun : LuMoon;
    const themeLabel = dark ? "Switch to light theme" : "Switch to dark theme";

    return (
        <>
            <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-[70] focus:rounded-lg focus:bg-surface focus:px-4 focus:py-2">
                Skip to content
            </a>
            <header className="sticky top-0 z-40 border-b border-line bg-paper/85 backdrop-blur-md dark:border-line-dark dark:bg-paper-dark/85">
                <div className="container-page flex h-16 items-center gap-4">
                    <Logo />

                    <nav className="ml-4 hidden items-center gap-1 md:flex" aria-label="Main">
                        <NavLink to="/" end className={navLinkClass}>Home</NavLink>
                        <NavLink to="/products" className={navLinkClass}>Shop all</NavLink>
                        <NavLink to="/orders" className={navLinkClass}>Orders</NavLink>
                        <NavLink to="/coach-ai" className={navLinkClass}>Coach AI</NavLink>
                    </nav>

                    <SearchBar className="ml-auto hidden w-full max-w-sm sm:block" />

                    <div className="ml-auto flex items-center gap-1 sm:ml-2">
                        <button type="button" onClick={toggle} className="icon-btn hidden md:inline-flex" aria-label={themeLabel} title={themeLabel}>
                            <ThemeIcon className="h-5 w-5" />
                        </button>
                        <Link
                            to="/wishlist"
                            className="icon-btn hidden md:inline-flex"
                            aria-label={`Wishlist, ${wishCount} ${wishCount === 1 ? "product" : "products"}`}
                            title="Wishlist"
                        >
                            <LuHeart className="h-5 w-5" />
                            {wishCount > 0 && (
                                <span className="absolute -right-0.5 -top-0.5 flex h-5 min-w-[1.25rem] items-center justify-center rounded-full bg-ink px-1 text-[11px] font-bold text-white tabular-nums dark:bg-white dark:text-ink">
                                    {wishCount > 99 ? "99+" : wishCount}
                                </span>
                            )}
                        </Link>
                        <Link to="/account" className="icon-btn hidden md:inline-flex" aria-label="Your account" title="Your account">
                            <LuUser className="h-5 w-5" />
                        </Link>
                        <button type="button" onClick={signOut} className="icon-btn hidden md:inline-flex" aria-label="Sign out" title="Sign out">
                            <LuLogOut className="h-5 w-5" />
                        </button>
                        <button
                            type="button"
                            onClick={() => setCartOpen(true)}
                            className="icon-btn"
                            aria-label={`Open cart, ${itemCount} ${itemCount === 1 ? "item" : "items"}`}
                        >
                            <LuShoppingBag className="h-5 w-5" />
                            {itemCount > 0 && (
                                <span className="absolute -right-0.5 -top-0.5 flex h-5 min-w-[1.25rem] items-center justify-center rounded-full bg-tag px-1 text-[11px] font-bold text-ink tabular-nums">
                                    {itemCount > 99 ? "99+" : itemCount}
                                </span>
                            )}
                        </button>
                        <button
                            type="button"
                            onClick={() => setMenuOpen((o) => !o)}
                            className="icon-btn md:hidden"
                            aria-label={menuOpen ? "Close menu" : "Open menu"}
                            aria-expanded={menuOpen}
                            aria-controls="mobile-menu"
                        >
                            {menuOpen ? <LuX className="h-5 w-5" /> : <LuMenu className="h-5 w-5" />}
                        </button>
                    </div>
                </div>

                {/* Search stays visible on phones: it's the main way into the catalogue. */}
                <div className="container-page pb-3 sm:hidden">
                    <SearchBar />
                </div>

                {menuOpen && (
                    <nav id="mobile-menu" aria-label="Main" className="animate-fade-in border-t border-line md:hidden dark:border-line-dark">
                        <div className="container-page flex flex-col py-2">
                            <NavLink to="/" end className={navLinkClass}>Home</NavLink>
                            <NavLink to="/products" className={navLinkClass}>Shop all</NavLink>
                            <NavLink to="/orders" className={navLinkClass}>Orders</NavLink>
                            <NavLink to="/coach-ai" className={navLinkClass}>Coach AI</NavLink>
                            <NavLink to="/wishlist" className={navLinkClass}>
                                Wishlist
                                {wishCount > 0 && (
                                    <span className="ml-2 inline-flex h-5 min-w-[1.25rem] items-center justify-center rounded-full bg-ink px-1.5 text-xs font-bold text-white tabular-nums no-underline dark:bg-white dark:text-ink">
                                        {wishCount}
                                        <span className="sr-only"> {wishCount === 1 ? "product" : "products"}</span>
                                    </span>
                                )}
                            </NavLink>
                            <NavLink to="/cart" className={navLinkClass}>Cart</NavLink>
                            <NavLink to="/account" end className={navLinkClass}>Your account</NavLink>
                            <NavLink to="/account/sessions" className={navLinkClass}>Signed-in devices</NavLink>
                            <button type="button" onClick={toggle} className="flex items-center gap-2 rounded-lg px-3 py-2 text-left text-[15px] font-medium text-ink-soft dark:text-slate-400">
                                <ThemeIcon className="h-4 w-4" aria-hidden />
                                {dark ? "Light theme" : "Dark theme"}
                            </button>
                            <button type="button" onClick={signOut} className="flex items-center gap-2 rounded-lg px-3 py-2 text-left text-[15px] font-medium text-ink-soft dark:text-slate-400">
                                <LuLogOut className="h-4 w-4" aria-hidden />
                                Sign out
                            </button>
                        </div>
                    </nav>
                )}
            </header>
            <CartDrawer open={cartOpen} onClose={closeCart} />
        </>
    );
}

export default Navbar;
