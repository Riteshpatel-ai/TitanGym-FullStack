import { act, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import axios from "../../api/axios";
import { WishlistProvider } from "../../context/WishlistContext";
import Layout from "./Layout";

// CRA's Jest 27 ignores package "exports", react-router-dom 7's "main" (dist/main.js) does not exist,
// and React Router 7 needs TextEncoder, which this jsdom lacks. Map to the real CJS builds.
jest.mock("react-router/dom", () => {
    const { TextEncoder, TextDecoder } = jest.requireActual("util");
    if (!global.TextEncoder) Object.assign(global, { TextEncoder, TextDecoder });
    return jest.requireActual("react-router/dist/development/dom-export.js");
}, { virtual: true });
jest.mock("react-router-dom", () => jest.requireActual("react-router-dom/dist/index.js"), { virtual: true });

jest.mock("../../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), put: jest.fn(), delete: jest.fn() },
}));

jest.mock("../../context/AuthContext", () => ({
    useAuth: () => ({ token: "test-token" }),
}));

jest.mock("../Navbar", () => ({ __esModule: true, default: () => <nav aria-label="Main" /> }));

function renderAt(path) {
    return render(
        <WishlistProvider>
            <MemoryRouter initialEntries={[path]}>
                <Routes>
                    <Route element={<Layout />}>
                        <Route path="/wishlist" element={<p>wishlist page</p>} />
                        <Route path="/products" element={<p>products page</p>} />
                    </Route>
                </Routes>
            </MemoryRouter>
        </WishlistProvider>
    );
}

afterEach(() => {
    jest.useRealTimers();
});

test("a failed load on /wishlist does not also raise the global alert", async () => {
    axios.get.mockRejectedValueOnce(new Error("Network Error"));
    renderAt("/wishlist");
    await act(async () => {});
    expect(screen.getByText("wishlist page")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).toBeNull();
});

test("a failed load elsewhere shows the alert, and it does not auto-dismiss", async () => {
    jest.useFakeTimers();
    axios.get.mockRejectedValueOnce(new Error("Network Error"));
    renderAt("/products");
    await act(async () => {});
    expect(screen.getByRole("alert")).toHaveTextContent(/couldn't load your wishlist/i);

    act(() => {
        jest.advanceTimersByTime(10000);
    });
    expect(screen.getByRole("alert")).toBeInTheDocument();
});
