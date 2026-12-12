import { act, fireEvent, render, screen } from "@testing-library/react";
import axios from "../../api/axios";
import { WishlistProvider } from "../../context/WishlistContext";
import WishlistHeartButton from "./WishlistHeartButton";

jest.mock("../../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), put: jest.fn(), delete: jest.fn() },
}));

jest.mock("../../context/AuthContext", () => ({
    useAuth: () => ({ token: "test-token" }),
}));

const bench = { id: 1, name: "Flat bench", price: 4999, imageUrl: "bench.png", quantity: 3 };

beforeEach(() => {
    jest.clearAllMocks();
    localStorage.setItem("authToken", "test-token");
});

test("keeps one constant name while aria-pressed carries the saved state", async () => {
    axios.get.mockResolvedValueOnce({ data: [] });
    render(<WishlistProvider><WishlistHeartButton product={bench} /></WishlistProvider>);
    await act(async () => {}); // let the initial GET settle

    const button = screen.getByRole("button", { name: "Save Flat bench to wishlist" });
    expect(button).toHaveAttribute("aria-pressed", "false");
    expect(button).toHaveAttribute("title", "Save to wishlist");

    axios.put.mockResolvedValueOnce({ data: { productId: 1, addedAt: "2026-12-12T10:00:00Z", product: bench } });
    await act(async () => {
        fireEvent.click(button);
    });

    const after = screen.getByRole("button", { name: "Save Flat bench to wishlist" });
    expect(after).toBe(button);
    expect(after).toHaveAttribute("aria-pressed", "true");
    expect(after).toHaveAttribute("title", "Save to wishlist");

    axios.delete.mockResolvedValueOnce({ status: 204 });
    await act(async () => {
        fireEvent.click(after);
    });
    expect(screen.getByRole("button", { name: "Save Flat bench to wishlist" }))
        .toHaveAttribute("aria-pressed", "false");
});

test("renders nothing without a product id", async () => {
    axios.get.mockResolvedValueOnce({ data: [] });
    render(<WishlistProvider><WishlistHeartButton product={{ name: "No id" }} /></WishlistProvider>);
    await act(async () => {});
    expect(screen.queryByRole("button")).toBeNull();
});
