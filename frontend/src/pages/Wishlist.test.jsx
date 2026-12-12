import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import axios from "../api/axios";
import { WishlistProvider } from "../context/WishlistContext";
import Wishlist from "./Wishlist";

// CRA's Jest 27 ignores package "exports", react-router-dom 7's "main" (dist/main.js) does not exist,
// and React Router 7 needs TextEncoder, which this jsdom lacks. Map to the real CJS builds.
jest.mock("react-router/dom", () => {
    const { TextEncoder, TextDecoder } = jest.requireActual("util");
    if (!global.TextEncoder) Object.assign(global, { TextEncoder, TextDecoder });
    return jest.requireActual("react-router/dist/development/dom-export.js");
}, { virtual: true });
jest.mock("react-router-dom", () => jest.requireActual("react-router-dom/dist/index.js"), { virtual: true });

jest.mock("../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), put: jest.fn(), delete: jest.fn() },
}));

jest.mock("../context/AuthContext", () => ({
    useAuth: () => ({ token: "test-token" }),
}));

// The cart controls have their own context and tests; the page only decides whether they show.
jest.mock("../components/Cart/AddToCartControls", () => ({
    __esModule: true,
    default: ({ id }) => <button type="button">Add product {id} to cart</button>,
}));

jest.mock("../components/Spinner", () => ({
    __esModule: true,
    default: () => <div>Loading wishlist</div>,
}));

const product = (id, name, quantity = 5) => ({ id, name, price: 1000 * id, imageUrl: `${id}.png`, quantity });
const itemFor = (p) => ({ productId: p.id, addedAt: "2026-12-12T10:00:00Z", product: p });
const bench = product(1, "Flat bench");
const rope = product(2, "Jump rope", 0);
const bell = product(3, "Kettlebell");

function deferred() {
    let resolve;
    let reject;
    const promise = new Promise((res, rej) => {
        resolve = res;
        reject = rej;
    });
    return { promise, resolve, reject };
}

function renderPage() {
    return render(
        <WishlistProvider>
            <MemoryRouter>
                <Wishlist />
            </MemoryRouter>
        </WishlistProvider>
    );
}

beforeEach(() => {
    jest.clearAllMocks();
    localStorage.setItem("authToken", "test-token");
});

test("shows the spinner while the first load runs", () => {
    axios.get.mockReturnValueOnce(new Promise(() => {}));
    renderPage();
    expect(screen.getByText("Loading wishlist")).toBeInTheDocument();
    expect(screen.queryByText(/your wishlist is empty/i)).toBeNull();
});

test("a failed load shows the retry panel, and Try again loads the list", async () => {
    axios.get.mockRejectedValueOnce(new Error("Network Error"));
    renderPage();

    expect(await screen.findByRole("heading", { name: /your wishlist didn't load/i })).toBeInTheDocument();
    expect(screen.queryByText(/your wishlist is empty/i)).toBeNull();

    axios.get.mockResolvedValueOnce({ data: [itemFor(bench)] });
    await act(async () => {
        fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    });
    expect(await screen.findByRole("link", { name: "Flat bench" })).toBeInTheDocument();
});

test("an empty wishlist links to the products", async () => {
    axios.get.mockResolvedValueOnce({ data: [] });
    renderPage();
    expect(await screen.findByRole("heading", { name: /your wishlist is empty/i })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Browse products" })).toHaveAttribute("href", "/products");
});

test("lists saved products with one link each, stock state and cart controls", async () => {
    axios.get.mockResolvedValueOnce({ data: [itemFor(bench), itemFor(rope)] });
    renderPage();

    expect(await screen.findByText("2 saved products")).toBeInTheDocument();
    const list = screen.getByRole("list", { name: "Saved products" });
    expect(list.querySelectorAll("li")).toHaveLength(2);
    // The image is decorative, not a second link to the same product.
    expect(screen.getAllByRole("link", { name: "Flat bench" })).toHaveLength(1);
    expect(screen.getAllByRole("link")).toHaveLength(2);
    expect(screen.getByRole("button", { name: "Add product 1 to cart" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Out of stock" })).toBeDisabled();
});

test("after Remove, focus moves to the next row, then the previous, then the heading", async () => {
    axios.get.mockResolvedValueOnce({ data: [itemFor(bench), itemFor(bell), itemFor(rope)] });
    axios.delete.mockResolvedValue({ status: 204 });
    renderPage();
    await screen.findByText("3 saved products");

    await act(async () => {
        fireEvent.click(screen.getByRole("button", { name: "Remove Kettlebell from wishlist" }));
    });
    expect(screen.getByRole("link", { name: "Jump rope" })).toHaveFocus();

    await act(async () => {
        fireEvent.click(screen.getByRole("button", { name: "Remove Jump rope from wishlist" }));
    });
    expect(screen.getByRole("link", { name: "Flat bench" })).toHaveFocus();

    await act(async () => {
        fireEvent.click(screen.getByRole("button", { name: "Remove Flat bench from wishlist" }));
    });
    expect(screen.getByRole("heading", { level: 1, name: "My wishlist" })).toHaveFocus();
    expect(screen.getByRole("heading", { name: /your wishlist is empty/i })).toBeInTheDocument();
});

test("if the remove fails, the row returns and focus goes back to its Remove button", async () => {
    axios.get.mockResolvedValueOnce({ data: [itemFor(bench), itemFor(bell)] });
    const del = deferred();
    axios.delete.mockReturnValueOnce(del.promise);
    renderPage();
    await screen.findByText("2 saved products");

    act(() => {
        fireEvent.click(screen.getByRole("button", { name: "Remove Flat bench from wishlist" }));
    });
    expect(screen.getByRole("link", { name: "Kettlebell" })).toHaveFocus();

    await act(async () => {
        del.reject(new Error("Network Error"));
        await del.promise.catch(() => {});
    });

    await waitFor(() => expect(screen.getByRole("button", { name: "Remove Flat bench from wishlist" })).toHaveFocus());
});
