import { Outlet, useLocation } from 'react-router-dom';
import Navbar from "../Navbar";
import Alert from "../Alert";
import { useWishlist } from "../../context/WishlistContext";

function Layout() {
    const {
        error: wishlistError,
        errorSource: wishlistErrorSource,
        count: wishlistCount,
        clearError: clearWishlistError,
    } = useWishlist();
    const { pathname } = useLocation();
    // On /wishlist an empty failed load already shows the page's "didn't load / Try again" panel.
    const shownByWishlistPage = wishlistErrorSource === "load" && wishlistCount === 0
        && pathname.replace(/\/+$/, "") === "/wishlist";
    return (
        <>
            <Navbar />
            {wishlistError && !shownByWishlistPage && (
                <div className="max-w-2xl mx-auto">
                    <Alert type="error" message={wishlistError} onClose={clearWishlistError} autoDismiss={false} />
                </div>
            )}
            <main className="min-h-screen bg-gray-100 dark:bg-gray-900 text-gray-800 dark:text-gray-200">
                <Outlet />
            </main>
        </>
    )
}
export default Layout;
