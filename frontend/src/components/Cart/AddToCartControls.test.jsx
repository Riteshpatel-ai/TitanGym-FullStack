import { act, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import AddToCartControls from "./AddToCartControls";
import { CartProvider } from "../../context/CartContext";
import { AuthProvider } from "../../context/AuthContext";
import { ToastProvider } from "../../context/ToastContext";
import api from "../../api/axios";

jest.mock("../../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), patch: jest.fn(), delete: jest.fn() },
    LEGACY_TOKEN_KEY: "authToken",
    AUTH_EXPIRED_EVENT: "auth:expired",
    CSRF_HEADER: {},
    setAccessToken: jest.fn(),
    // The page-load session check succeeds, so AuthProvider treats the user as signed in.
    refreshAccessToken: jest.fn(() => Promise.resolve("access-token")),
    // Same rule as the real helper: the server's own message wins over the fallback.
    errorMessage: (err, fallback) => err?.response?.data?.error ?? fallback,
}));

const product = { id: 7, name: "Bose QC45", price: 329, quantity: 10 };
const httpError = (status, error) => Object.assign(new Error("request failed"), { response: { status, data: { error } } });

function deferred() {
    let resolve;
    const promise = new Promise((res) => {
        resolve = res;
    });
    return { promise, resolve };
}

function renderControls(cart, item = product) {
    api.get.mockResolvedValue({ data: cart });
    return render(
        <ToastProvider>
            <AuthProvider>
                <CartProvider>
                    <AddToCartControls product={item} />
                </CartProvider>
            </AuthProvider>
        </ToastProvider>
    );
}

/** The quantity shown in the stepper, or null when the product is not in the cart. */
const quantityShown = () => {
    const group = screen.queryByRole("group", { name: /quantity of/i });
    return group ? within(group).getByText(/^\d+$/).textContent : null;
};

beforeEach(() => {
    jest.clearAllMocks();
    jest.requireMock("../../api/axios").refreshAccessToken.mockImplementation(() => Promise.resolve("access-token"));
});

test("decreasing from 1 deletes the line and does not PATCH quantity 0", async () => {
    api.delete.mockResolvedValue({});
    renderControls([{ id: 55, product, quantity: 1 }]);

    await userEvent.click(await screen.findByRole("button", { name: /remove from cart/i }));

    await waitFor(() => expect(api.delete).toHaveBeenCalledWith("/api/v1/cart/55"));
    expect(api.patch).not.toHaveBeenCalled();
    expect(await screen.findByRole("button", { name: /add to cart/i })).toBeInTheDocument();
});

test("adding sends the product id, not a cart line id", async () => {
    api.post.mockResolvedValue({ data: { id: 99, product, quantity: 1 } });
    renderControls([]);

    // Disabled until the cart has loaded (the API sets, not increments, the quantity).
    const add = await screen.findByRole("button", { name: /add to cart/i });
    await waitFor(() => expect(add).toBeEnabled());
    await userEvent.click(add);

    await waitFor(() =>
        expect(api.post).toHaveBeenCalledWith("/api/v1/cart/add", { productId: 7, quantity: 1 })
    );
    expect(await screen.findByText("1")).toBeInTheDocument();
});

test("adding a product already in the cart updates the line instead of duplicating it", async () => {
    api.post.mockResolvedValue({ data: { id: 55, product, quantity: 1 } });
    api.get.mockResolvedValue({ data: [] });

    function Probe() {
        // eslint-disable-next-line global-require
        const { useCart } = require("../../context/CartContext");
        const { cartItems, addCartItem } = useCart();
        return (
            <>
                <span data-testid="lines">{cartItems.length}</span>
                <button onClick={() => addCartItem(7)}>add</button>
            </>
        );
    }
    render(
        <ToastProvider>
            <AuthProvider>
                <CartProvider>
                    <Probe />
                </CartProvider>
            </AuthProvider>
        </ToastProvider>
    );
    await waitFor(() => expect(api.get).toHaveBeenCalled());
    await userEvent.click(screen.getByText("add"));
    await userEvent.click(screen.getByText("add"));
    await waitFor(() => expect(screen.getByTestId("lines")).toHaveTextContent("1"));
});

// Ported from main's PR #2 (cart quantity fix) to this branch's API.

test("a refused add keeps 'Add to cart', shows the server's reason and never shows a quantity", async () => {
    api.post.mockRejectedValue(httpError(400, "Not enough product in stock"));
    renderControls([]);

    const add = await screen.findByRole("button", { name: /add to cart/i });
    await waitFor(() => expect(add).toBeEnabled());
    await userEvent.click(add);

    expect(await screen.findByText("Not enough product in stock")).toBeInTheDocument();
    expect(quantityShown()).toBeNull();
    expect(screen.getByRole("button", { name: /add to cart/i })).toBeInTheDocument();
});

test("plus and minus PATCH the cart line and show the new quantity", async () => {
    api.patch.mockResolvedValue({ data: {} });
    renderControls([{ id: 55, product, quantity: 1 }]);

    await userEvent.click(await screen.findByRole("button", { name: /increase quantity/i }));
    await waitFor(() => expect(quantityShown()).toBe("2"));
    expect(api.patch).toHaveBeenLastCalledWith("/api/v1/cart/55", { quantity: 2 });

    await userEvent.click(screen.getByRole("button", { name: /decrease quantity/i }));
    await waitFor(() => expect(quantityShown()).toBe("1"));
    expect(api.patch).toHaveBeenLastCalledWith("/api/v1/cart/55", { quantity: 1 });
    expect(api.post).not.toHaveBeenCalled();
});

test("a failed update keeps the old quantity and shows the error", async () => {
    api.patch.mockRejectedValue(httpError(400, "Not enough product in stock"));
    renderControls([{ id: 55, product, quantity: 1 }]);

    await userEvent.click(await screen.findByRole("button", { name: /increase quantity/i }));

    expect(await screen.findByText("Not enough product in stock")).toBeInTheDocument();
    expect(quantityShown()).toBe("1");
});

test("plus is disabled when the quantity reaches the stock", async () => {
    const lowStock = { ...product, quantity: 3 };
    renderControls([{ id: 55, product: lowStock, quantity: 3 }], lowStock);
    expect(await screen.findByRole("button", { name: /increase quantity/i })).toBeDisabled();
});

test("the add button is locked while its request runs, so a double press sends one request", async () => {
    const pending = deferred();
    api.post.mockReturnValue(pending.promise);
    renderControls([]);

    const add = await screen.findByRole("button", { name: /add to cart/i });
    await waitFor(() => expect(add).toBeEnabled());
    await userEvent.click(add);
    expect(screen.getByRole("button", { name: /adding/i })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: /adding/i }));
    expect(api.post).toHaveBeenCalledTimes(1);
    expect(api.post).toHaveBeenCalledWith("/api/v1/cart/add", { productId: 7, quantity: 1 });

    await act(async () => pending.resolve({ data: { id: 55, product, quantity: 1 } }));
    expect(quantityShown()).toBe("1");
});
