import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import Wishlist from "./Wishlist";
import { AuthProvider } from "../context/AuthContext";
import { CartProvider } from "../context/CartContext";
import { ToastProvider } from "../context/ToastContext";
import { WishlistProvider } from "../context/WishlistContext";
import api from "../api/axios";

// CRA's Jest 27 ignores package "exports", and react-router-dom 7's "main" is missing. It only re-exports react-router.
jest.mock("react-router-dom", () => jest.requireActual("react-router"), { virtual: true });

jest.mock("../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), patch: jest.fn(), put: jest.fn(), delete: jest.fn() },
    LEGACY_TOKEN_KEY: "authToken",
    AUTH_EXPIRED_EVENT: "auth:expired",
    CSRF_HEADER: {},
    setAccessToken: jest.fn(),
    refreshAccessToken: jest.fn(),
    withRefreshLock: (fn) => fn(),
    errorMessage: (_err, fallback) => fallback,
}));

const creatine = { id: 3, name: "Creatine Monohydrate", price: 1299, quantity: 0, wishlisted: true };
const mat = { id: 5, name: "Yoga Mat", price: 899, quantity: 12, wishlisted: true };

function renderWishlist(saved) {
    api.get.mockImplementation((url) => {
        if (url === "/api/v1/wishlist") return Promise.resolve({ data: saved });
        if (url === "/api/v1/cart") return Promise.resolve({ data: [] });
        return Promise.reject(new Error(`unexpected ${url}`));
    });
    return render(
        <MemoryRouter>
            <ToastProvider>
                <AuthProvider>
                    <CartProvider>
                        <WishlistProvider>
                            <Wishlist />
                        </WishlistProvider>
                    </CartProvider>
                </AuthProvider>
            </ToastProvider>
        </MemoryRouter>
    );
}

beforeEach(() => {
    jest.clearAllMocks();
    jest.requireMock("../api/axios").refreshAccessToken.mockImplementation(() => Promise.resolve("access-token"));
});

// Wishlist FR-010 (ported from main): out-of-stock products stay, are marked, and cannot be moved to the cart.
test("a sold-out product stays in the wishlist, is marked Sold out and cannot be moved to the cart", async () => {
    renderWishlist([creatine, mat]);

    expect(await screen.findByRole("link", { name: "Creatine Monohydrate" })).toBeInTheDocument();
    expect(screen.getByText("Sold out")).toBeInTheDocument();

    const moveSoldOut = screen.getByRole("button", { name: "Move Creatine Monohydrate to cart" });
    expect(moveSoldOut).toBeDisabled();
    expect(moveSoldOut).toHaveAccessibleDescription("Sold out");
    // It can still be removed.
    expect(screen.getByRole("button", { name: "Remove Creatine Monohydrate from wishlist" })).toBeEnabled();

    // The in-stock product is not affected.
    expect(await screen.findByRole("button", { name: "Move Yoga Mat to cart" })).toBeEnabled();
});
