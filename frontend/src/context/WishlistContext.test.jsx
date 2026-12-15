import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { AuthProvider } from "./AuthContext";
import { ToastProvider } from "./ToastContext";
import { WishlistProvider, applyOverrides, useWishlist } from "./WishlistContext";
import WishlistButton from "../components/WishlistButton";
import api from "../api/axios";

jest.mock("../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), put: jest.fn(), delete: jest.fn(), post: jest.fn() },
    LEGACY_TOKEN_KEY: "authToken",
    AUTH_EXPIRED_EVENT: "auth:expired",
    CSRF_HEADER: {},
    setAccessToken: jest.fn(),
    refreshAccessToken: jest.fn(() => Promise.resolve("access-token")),
    withRefreshLock: (fn) => fn(),
    errorMessage: (_err, fallback) => fallback,
}));

const whey = { id: 2, name: "Whey Protein", price: 2499, wishlisted: false };
const mat = { id: 5, name: "Yoga Mat", price: 899, wishlisted: true };

function Count() {
    const { count } = useWishlist();
    return <span data-testid="count">{count}</span>;
}

function renderWith(product, saved) {
    api.get.mockResolvedValue({ data: saved });
    return render(
        <ToastProvider>
            <AuthProvider>
                <WishlistProvider>
                    <WishlistButton product={product} />
                    <Count />
                </WishlistProvider>
            </AuthProvider>
        </ToastProvider>
    );
}

beforeEach(() => {
    jest.clearAllMocks();
    jest.requireMock("../api/axios").refreshAccessToken.mockImplementation(() => Promise.resolve("access-token"));
});

test("saving shows the pressed heart at once and keeps it when the server agrees", async () => {
    let resolvePut;
    api.put.mockImplementation(() => new Promise((r) => (resolvePut = r)));
    renderWith(whey, []);
    await waitFor(() => expect(api.get).toHaveBeenCalledWith("/api/v1/wishlist"));
    await waitFor(() => expect(screen.getByTestId("count")).toHaveTextContent("0"));

    await userEvent.click(screen.getByRole("button", { name: "Save to wishlist" }));

    // Optimistic: pressed before the server answers.
    const heart = screen.getByRole("button", { name: "Remove from wishlist" });
    expect(heart).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByTestId("count")).toHaveTextContent("1");
    expect(api.put).toHaveBeenCalledWith("/api/v1/wishlist/2");

    resolvePut({});
    await waitFor(() => expect(heart).toHaveAttribute("aria-pressed", "true"));
});

test("a failed save rolls the heart back and shows an error", async () => {
    api.put.mockRejectedValue(new Error("boom"));
    renderWith(whey, []);
    await waitFor(() => expect(api.get).toHaveBeenCalled());

    await userEvent.click(await screen.findByRole("button", { name: "Save to wishlist" }));

    expect(await screen.findByText("Couldn't save that to your wishlist.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save to wishlist" })).toHaveAttribute("aria-pressed", "false");
    expect(screen.getByTestId("count")).toHaveTextContent("0");
});

test("a failed remove puts the product back", async () => {
    api.delete.mockRejectedValue(new Error("boom"));
    renderWith(mat, [mat]);
    await waitFor(() => expect(screen.getByTestId("count")).toHaveTextContent("1"));

    await userEvent.click(screen.getByRole("button", { name: "Remove from wishlist" }));

    expect(await screen.findByText("Couldn't remove that from your wishlist.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Remove from wishlist" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByTestId("count")).toHaveTextContent("1");
    expect(api.delete).toHaveBeenCalledWith("/api/v1/wishlist/5");
});

test("hearts flip at once even while the list is still loading", async () => {
    api.get.mockImplementation(() => new Promise(() => {})); // never answers
    api.put.mockResolvedValue({});
    render(
        <ToastProvider>
            <AuthProvider>
                <WishlistProvider>
                    <WishlistButton product={whey} />
                </WishlistProvider>
            </AuthProvider>
        </ToastProvider>
    );
    await waitFor(() => expect(api.get).toHaveBeenCalled());

    await userEvent.click(screen.getByRole("button", { name: "Save to wishlist" }));
    expect(screen.getByRole("button", { name: "Remove from wishlist" })).toHaveAttribute("aria-pressed", "true");
    await waitFor(() => expect(api.put).toHaveBeenCalledWith("/api/v1/wishlist/2"));
});

test("hearts still work after the list failed to load, and a refused change rolls back", async () => {
    api.get.mockRejectedValue(new Error("down"));
    api.delete.mockRejectedValue(new Error("boom"));
    renderWithoutDefaultGet(mat);
    await waitFor(() => expect(api.get).toHaveBeenCalled());

    // mat.wishlisted is true; the list never loaded, so the product's own flag is used.
    await userEvent.click(await screen.findByRole("button", { name: "Remove from wishlist" }));

    expect(await screen.findByText("Couldn't remove that from your wishlist.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Remove from wishlist" })).toHaveAttribute("aria-pressed", "true");
});

test("a slow first load does not undo a save made while it was loading", async () => {
    let answerGet;
    api.get.mockImplementation(() => new Promise((r) => (answerGet = r)));
    let answerPut;
    api.put.mockImplementation(() => new Promise((r) => (answerPut = r)));
    renderWithoutDefaultGet(whey);
    await waitFor(() => expect(api.get).toHaveBeenCalled());

    await userEvent.click(screen.getByRole("button", { name: "Save to wishlist" }));
    // The server list was read before the save reached it.
    await act(async () => answerGet({ data: [] }));
    expect(screen.getByRole("button", { name: "Remove from wishlist" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByTestId("count")).toHaveTextContent("1");

    await act(async () => answerPut({}));
    expect(screen.getByRole("button", { name: "Remove from wishlist" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByTestId("count")).toHaveTextContent("1");
});

test("applyOverrides adds saved and drops unsaved products", () => {
    const known = new Map([[2, whey]]);
    const out = applyOverrides([mat, { id: 9, name: "Gloves" }], new Map([[2, true], [9, false]]), known);
    expect(out.map((p) => p.id)).toEqual([2, 5]);
});

function renderWithoutDefaultGet(product) {
    return render(
        <ToastProvider>
            <AuthProvider>
                <WishlistProvider>
                    <WishlistButton product={product} />
                    <Count />
                </WishlistProvider>
            </AuthProvider>
        </ToastProvider>
    );
}
