import { act, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import Layout from "./Layout";
import { AuthProvider } from "../../context/AuthContext";
import { ToastProvider } from "../../context/ToastContext";
import { WishlistProvider } from "../../context/WishlistContext";
import api from "../../api/axios";

// CRA's Jest 27 ignores package "exports", and react-router-dom 7's "main" is missing. It only re-exports react-router.
jest.mock("react-router-dom", () => jest.requireActual("react-router"), { virtual: true });

jest.mock("../../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), put: jest.fn(), delete: jest.fn() },
    LEGACY_TOKEN_KEY: "authToken",
    AUTH_EXPIRED_EVENT: "auth:expired",
    CSRF_HEADER: {},
    setAccessToken: jest.fn(),
    refreshAccessToken: jest.fn(),
    withRefreshLock: (fn) => fn(),
    errorMessage: (_err, fallback) => fallback,
}));

jest.mock("../Navbar", () => ({ __esModule: true, default: () => <nav aria-label="Main" /> }));

function renderAt(path) {
    return render(
        <MemoryRouter initialEntries={[path]}>
            <ToastProvider>
                <AuthProvider>
                    <WishlistProvider>
                        <Routes>
                            <Route element={<Layout />}>
                                <Route path="/wishlist" element={<p>wishlist page</p>} />
                                <Route path="/products" element={<p>products page</p>} />
                            </Route>
                        </Routes>
                    </WishlistProvider>
                </AuthProvider>
            </ToastProvider>
        </MemoryRouter>
    );
}

beforeEach(() => {
    jest.clearAllMocks();
    window.scrollTo = jest.fn();
    jest.requireMock("../../api/axios").refreshAccessToken.mockImplementation(() => Promise.resolve("access-token"));
    api.get.mockRejectedValue(new Error("Network Error"));
});

afterEach(() => {
    jest.useRealTimers();
});

// Ported from main's wishlist: a failed load is announced, except on /wishlist, which shows its own panel.
test("a failed wishlist load on /wishlist does not also raise a toast", async () => {
    renderAt("/wishlist");
    expect(await screen.findByText("wishlist page")).toBeInTheDocument();
    await act(async () => {});
    expect(screen.queryByText(/couldn't load your wishlist/i)).toBeNull();
});

test("a failed wishlist load elsewhere shows an error that does not auto-dismiss", async () => {
    renderAt("/products");
    expect(await screen.findByText(/couldn't load your wishlist/i)).toBeInTheDocument();

    jest.useFakeTimers();
    act(() => {
        jest.advanceTimersByTime(10000);
    });
    expect(screen.getByText(/couldn't load your wishlist/i)).toBeInTheDocument();
    expect(screen.getAllByText(/couldn't load your wishlist/i)).toHaveLength(1);
});
