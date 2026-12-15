import { render, screen, waitFor } from "@testing-library/react";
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
    errorMessage: () => "error",
}));

const product = { id: 7, name: "Bose QC45", price: 329, quantity: 10 };

function renderControls(cart) {
    api.get.mockResolvedValue({ data: cart });
    return render(
        <ToastProvider>
            <AuthProvider>
                <CartProvider>
                    <AddToCartControls product={product} />
                </CartProvider>
            </AuthProvider>
        </ToastProvider>
    );
}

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
