import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import CheckOut from "./CheckOut";
import { AuthProvider } from "../context/AuthContext";
import { CartProvider } from "../context/CartContext";
import { ToastProvider } from "../context/ToastContext";
import api from "../api/axios";

// CRA's Jest 27 ignores package "exports", and react-router-dom 7's "main" is missing. It only re-exports react-router.
jest.mock("react-router-dom", () => jest.requireActual("react-router"), { virtual: true });

jest.mock("../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), post: jest.fn(), patch: jest.fn(), delete: jest.fn() },
    LEGACY_TOKEN_KEY: "authToken",
    AUTH_EXPIRED_EVENT: "auth:expired",
    CSRF_HEADER: {},
    setAccessToken: jest.fn(),
    refreshAccessToken: jest.fn(),
    withRefreshLock: (fn) => fn(),
    errorMessage: (err, fallback) => err?.response?.data?.error || fallback,
}));

const creatine = { id: 8, name: "Creatine Monohydrate, 250 g", price: 999, quantity: 3 };

beforeEach(() => {
    jest.clearAllMocks();
    jest.requireMock("../api/axios").refreshAccessToken.mockImplementation(() => Promise.resolve("access-token"));
    api.get.mockResolvedValue({ data: [{ id: 101, product: creatine, quantity: 3 }] });
});

async function fillAndPay() {
    render(
        <MemoryRouter>
            <ToastProvider>
                <AuthProvider>
                    <CartProvider>
                        <CheckOut />
                    </CartProvider>
                </AuthProvider>
            </ToastProvider>
        </MemoryRouter>
    );
    await userEvent.type(await screen.findByLabelText("Full name"), "Test Customer");
    await userEvent.type(screen.getByLabelText("Email"), "test@example.com");
    await userEvent.type(screen.getByLabelText("Mobile number"), "9876543210");
    await userEvent.type(screen.getByLabelText("Flat, house no., street, area"), "Flat 1, Test Road");
    await userEvent.type(screen.getByLabelText("City"), "Pune");
    await userEvent.type(screen.getByLabelText("PIN code"), "411001");
    await userEvent.selectOptions(screen.getByLabelText("State"), "Maharashtra");
    await userEvent.click(screen.getByRole("button", { name: /^Pay / }));
}

test("a 409 stock message from the server is shown next to the pay button and the cart is reloaded", async () => {
    const message = "Only 1 left of Creatine Monohydrate, 250 g. Update your cart.";
    api.post.mockRejectedValue({ response: { status: 409, data: { error: message } } });

    await fillAndPay();

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent(message);
    expect(screen.getByRole("link", { name: "Go to your cart" })).toHaveAttribute("href", "/cart");
    await waitFor(() => expect(api.get.mock.calls.filter(([u]) => u === "/api/v1/cart").length).toBeGreaterThanOrEqual(2));
    // Ready to try again once the cart is fixed.
    expect(screen.getByRole("button", { name: /^Pay / })).toBeEnabled();
});

test("field errors from the server still go on the form, not in the pay alert", async () => {
    api.post.mockRejectedValue({ response: { status: 400, data: { postal: "Enter a valid 6-digit PIN code." } } });

    await fillAndPay();

    expect(await screen.findByText("Enter a valid 6-digit PIN code.")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
});
