import "@testing-library/jest-dom";
import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import axios from "../../api/axios";
import { CartProvider } from "../../context/CartContext";
import AddToCartControls from "./AddToCartControls";

jest.mock("../../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), patch: jest.fn(), delete: jest.fn() },
}));
jest.mock("../../context/AuthContext", () => ({ useAuth: () => ({ token: "test-token" }) }));

const product = (id, stock = 10) => ({ id, name: `Test Product ${id}`, price: 1, quantity: stock });
const cartItem = (cartId, productId, quantity, stock = 10) => ({ id: cartId, product: product(productId, stock), quantity });
const httpError = (status, error) => Object.assign(new Error("request failed"), { response: { status, data: { error } } });

function deferred() {
    let resolve;
    let reject;
    const promise = new Promise((res, rej) => { resolve = res; reject = rej; });
    return { promise, resolve, reject };
}

async function renderControls(productId, cart = []) {
    axios.get.mockResolvedValue({ data: cart });
    render(<CartProvider><AddToCartControls id={productId} /></CartProvider>);
    await waitFor(() => expect(axios.get).toHaveBeenCalled());
    await act(async () => {});
}

const quantityShown = () => screen.queryByTestId("cart-quantity")?.textContent ?? null;

beforeEach(() => jest.clearAllMocks());

test("out-of-stock add keeps 'Add to Cart', shows the server reason and never shows a quantity", async () => {
    await renderControls(3);
    axios.post.mockRejectedValue(httpError(400, "Not enough product in stock"));

    fireEvent.click(screen.getByRole("button", { name: /add to cart/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Not enough product in stock");
    expect(quantityShown()).toBeNull();
    expect(screen.getByRole("button", { name: /add to cart/i })).toBeInTheDocument();
});

test("minus at quantity 1 sends only DELETE (no PATCH to 0) and returns to 'Add to Cart'", async () => {
    await renderControls(1, [cartItem(6, 1, 1)]);
    axios.delete.mockResolvedValue({ data: "Item deleted from cart" });

    fireEvent.click(screen.getByRole("button", { name: /decrease quantity/i }));

    await waitFor(() => expect(screen.getByRole("button", { name: /add to cart/i })).toBeInTheDocument());
    expect(axios.delete).toHaveBeenCalledWith("/api/v1/cart/6", expect.anything());
    expect(axios.patch).not.toHaveBeenCalled();
    expect(screen.queryByRole("alert")).toBeNull();
});

test("plus and minus on an item in the cart PATCH the cart item and show the server quantity", async () => {
    await renderControls(2, [cartItem(7, 2, 1)]);
    axios.patch.mockResolvedValue({ data: {} });

    fireEvent.click(screen.getByRole("button", { name: /increase quantity/i }));
    await waitFor(() => expect(quantityShown()).toBe("2"));
    expect(axios.patch).toHaveBeenLastCalledWith("/api/v1/cart/7", { quantity: 2 }, expect.anything());

    fireEvent.click(screen.getByRole("button", { name: /decrease quantity/i }));
    await waitFor(() => expect(quantityShown()).toBe("1"));
    expect(axios.patch).toHaveBeenLastCalledWith("/api/v1/cart/7", { quantity: 1 }, expect.anything());
    expect(axios.post).not.toHaveBeenCalled();
});

test("a failed update keeps the old quantity and shows the error", async () => {
    await renderControls(2, [cartItem(7, 2, 1)]);
    axios.patch.mockRejectedValue(httpError(400, "Not enough product in stock"));

    fireEvent.click(screen.getByRole("button", { name: /increase quantity/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Not enough product in stock");
    expect(quantityShown()).toBe("1");
});

test("plus is disabled when the quantity reaches the stock", async () => {
    await renderControls(2, [cartItem(7, 2, 3, 3)]);
    expect(screen.getByRole("button", { name: /increase quantity/i })).toBeDisabled();
});

test("add always sends the product id, and the buttons are locked while a request is running", async () => {
    await renderControls(2);
    const pending = deferred();
    axios.post.mockReturnValue(pending.promise);

    fireEvent.click(screen.getByRole("button", { name: /add to cart/i }));
    expect(screen.getByRole("button", { name: /add to cart/i })).toBeDisabled();
    fireEvent.click(screen.getByRole("button", { name: /add to cart/i }));
    expect(axios.post).toHaveBeenCalledTimes(1);
    expect(axios.post).toHaveBeenCalledWith("/api/v1/cart/add", { productId: 2, quantity: 1 }, expect.anything());

    await act(async () => pending.resolve({ data: cartItem(7, 2, 1) }));
    expect(quantityShown()).toBe("1");
});

test("adding a product the server already has replaces the row instead of duplicating it", async () => {
    await renderControls(2, [cartItem(7, 2, 1)]);
    axios.patch.mockResolvedValue({ data: {} });
    axios.post.mockResolvedValue({ data: cartItem(7, 2, 1) });
    axios.delete.mockResolvedValue({ data: "ok" });

    fireEvent.click(screen.getByRole("button", { name: /decrease quantity/i }));
    await waitFor(() => expect(screen.getByRole("button", { name: /add to cart/i })).toBeInTheDocument());
    fireEvent.click(screen.getByRole("button", { name: /add to cart/i }));
    await waitFor(() => expect(quantityShown()).toBe("1"));
});
