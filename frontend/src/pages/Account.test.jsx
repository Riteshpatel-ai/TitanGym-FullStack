import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import Account from "./Account";
import { AuthProvider } from "../context/AuthContext";
import { ToastProvider } from "../context/ToastContext";
import { WishlistProvider } from "../context/WishlistContext";
import api from "../api/axios";
import { usernameFromToken } from "../lib/token";

// CRA's Jest 27 ignores package "exports", and react-router-dom 7's "main" is missing. It only re-exports react-router.
jest.mock("react-router-dom", () => jest.requireActual("react-router"), { virtual: true });

jest.mock("../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), delete: jest.fn() },
    LEGACY_TOKEN_KEY: "authToken",
    AUTH_EXPIRED_EVENT: "auth:expired",
    CSRF_HEADER: {},
    setAccessToken: jest.fn(),
    refreshAccessToken: jest.fn(),
    withRefreshLock: (fn) => fn(),
    errorMessage: (_err, fallback) => fallback,
}));

const b64url = (obj) => btoa(JSON.stringify(obj)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const TOKEN = `h.${b64url({ sub: "arjun_lifts", exp: 9999999999 })}.sig`;

const order = (id, total, itemCount, name, lineCount = 1) => ({
    id, createdAt: "2026-12-03T00:00:00Z", status: "PAID", total, itemCount, lineCount, firstImageUrl: null, firstItemName: name,
});

function renderAccount(ordersPage, wishlist = []) {
    api.get.mockImplementation((url) => {
        if (url === "/api/v1/orders") return Promise.resolve({ data: ordersPage });
        if (url === "/api/v1/wishlist") return Promise.resolve({ data: wishlist });
        return Promise.reject(new Error(`unexpected ${url}`));
    });
    return render(
        <MemoryRouter>
            <ToastProvider>
                <AuthProvider>
                    <WishlistProvider>
                        <Account />
                    </WishlistProvider>
                </AuthProvider>
            </ToastProvider>
        </MemoryRouter>
    );
}

beforeEach(() => {
    jest.clearAllMocks();
    jest.requireMock("../api/axios").refreshAccessToken.mockImplementation(() => Promise.resolve(TOKEN));
});

test("reads the username from the token's sub claim and ignores junk", () => {
    expect(usernameFromToken(TOKEN)).toBe("arjun_lifts");
    expect(usernameFromToken("not-a-token")).toBe("");
    expect(usernameFromToken(null)).toBe("");
});

test("shows the username, the 3 latest orders and a link to all orders", async () => {
    renderAccount(
        { orders: [order(1044, 4998, 2, "Whey Protein"), order(1042, 14146, 4, "Dumbbells"), order(1041, 1897, 3, "Yoga Mat")], totalItems: 5, totalPages: 2, currentPage: 0 },
        [{ id: 3, name: "Training Shoes", price: 3999 }]
    );

    expect(await screen.findByRole("heading", { level: 1, name: "arjun_lifts" })).toBeInTheDocument();
    const recent = screen.getByRole("region", { name: "Recent orders" });
    const links = await within(recent).findAllByRole("link", { name: /^Order \d+/ });
    expect(links.map((a) => a.getAttribute("href"))).toEqual(["/orders/1044", "/orders/1042", "/orders/1041"]);
    expect(within(recent).getByText("₹14,146")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "See all orders (5)" })).toHaveAttribute("href", "/orders");
    expect(api.get).toHaveBeenCalledWith("/api/v1/orders", expect.objectContaining({ params: { page: 0, size: 3 } }));

    expect(await screen.findByText("1 product saved")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Signed-in devices/ })).toHaveAttribute("href", "/account/sessions");
    expect(screen.getByRole("button", { name: /Sign out/ })).toBeInTheDocument();
});

test("with no orders, shows the empty state with a way to the shop", async () => {
    renderAccount({ orders: [], totalItems: 0, totalPages: 0, currentPage: 0 });

    expect(await screen.findByRole("heading", { name: "No orders yet" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Browse products" })).toHaveAttribute("href", "/products");
    expect(screen.queryByRole("link", { name: /See all orders/ })).not.toBeInTheDocument();
});
