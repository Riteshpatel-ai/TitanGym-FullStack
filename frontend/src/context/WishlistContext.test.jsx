import { StrictMode } from "react";
import { act, renderHook, screen, waitFor } from "@testing-library/react";
import axios from "../api/axios";
import { WishlistProvider, useWishlist } from "./WishlistContext";

jest.mock("../api/axios", () => ({
    __esModule: true,
    default: { get: jest.fn(), put: jest.fn(), delete: jest.fn() },
}));

let mockToken = "test-token";
jest.mock("./AuthContext", () => ({
    useAuth: () => ({ token: mockToken }),
}));

const bench = { id: 1, name: "Flat bench", price: 4999, imageUrl: "bench.png", quantity: 3 };
const rope = { id: 2, name: "Jump rope", price: 499, imageUrl: "rope.png", quantity: 0 };
const itemFor = (product, addedAt = "2026-12-12T10:00:00Z") => ({ productId: product.id, addedAt, product });

function deferred() {
    let resolve;
    let reject;
    const promise = new Promise((res, rej) => {
        resolve = res;
        reject = rej;
    });
    return { promise, resolve, reject };
}

const wrapper = ({ children }) => <WishlistProvider>{children}</WishlistProvider>;

async function renderLoaded(initialItems = []) {
    axios.get.mockResolvedValueOnce({ data: initialItems });
    const hook = renderHook(() => useWishlist(), { wrapper });
    await waitFor(() => expect(hook.result.current.loading).toBe(false));
    return hook;
}

beforeEach(() => {
    jest.clearAllMocks();
    mockToken = "test-token";
    localStorage.setItem("authToken", "test-token");
});

test("loads the wishlist and exposes isSaved and count", async () => {
    const { result } = await renderLoaded([itemFor(rope), itemFor(bench)]);

    expect(axios.get).toHaveBeenCalledWith("/api/v1/wishlist", expect.objectContaining({
        headers: expect.objectContaining({ Authorization: "Bearer test-token" }),
    }));
    expect(result.current.count).toBe(2);
    expect(result.current.isSaved(1)).toBe(true);
    expect(result.current.isSaved(2)).toBe(true);
    expect(result.current.isSaved(99)).toBe(false);
    expect(result.current.items.map(i => i.productId)).toEqual([2, 1]);
});

test("does not fetch and stays empty without a token", async () => {
    mockToken = null;
    const { result } = renderHook(() => useWishlist(), { wrapper });

    expect(axios.get).not.toHaveBeenCalled();
    expect(result.current.count).toBe(0);
    expect(result.current.loading).toBe(false);
});

test("toggle saves optimistically, then keeps the server item", async () => {
    const { result } = await renderLoaded([]);
    const put = deferred();
    axios.put.mockReturnValueOnce(put.promise);

    let pendingCall;
    act(() => {
        pendingCall = result.current.toggle(bench);
    });

    expect(result.current.isSaved(1)).toBe(true);
    expect(result.current.count).toBe(1);
    expect(result.current.isPending(1)).toBe(true);
    expect(axios.put).toHaveBeenCalledWith("/api/v1/wishlist/1", null, expect.any(Object));

    const serverItem = itemFor(bench, "2026-12-12T11:00:00Z");
    await act(async () => {
        put.resolve({ data: serverItem });
        await pendingCall;
    });

    expect(result.current.items).toEqual([serverItem]);
    expect(result.current.isPending(1)).toBe(false);
    expect(result.current.error).toBeNull();
});

test("toggle rolls back the optimistic save and shows an error when the request fails", async () => {
    const { result } = await renderLoaded([itemFor(rope)]);
    const put = deferred();
    axios.put.mockReturnValueOnce(put.promise);

    let pendingCall;
    act(() => {
        pendingCall = result.current.toggle(bench);
    });
    expect(result.current.isSaved(1)).toBe(true);
    expect(result.current.count).toBe(2);

    await act(async () => {
        put.reject(new Error("Network Error"));
        await pendingCall;
    });

    expect(result.current.isSaved(1)).toBe(false);
    expect(result.current.items.map(i => i.productId)).toEqual([2]);
    expect(result.current.error).toMatch(/couldn't save flat bench/i);
    expect(result.current.isPending(1)).toBe(false);
});

test("uses the server error message when the product no longer exists", async () => {
    const { result } = await renderLoaded([]);
    axios.put.mockRejectedValueOnce({ response: { status: 404, data: { error: "Product not found" } } });

    await act(async () => {
        await result.current.toggle(bench);
    });

    expect(result.current.isSaved(1)).toBe(false);
    expect(result.current.error).toBe("Product not found");
});

test("remove takes the item out optimistically and restores it in place on failure", async () => {
    const third = { ...bench, id: 3, name: "Kettlebell" };
    const { result } = await renderLoaded([itemFor(third), itemFor(bench), itemFor(rope)]);
    const del = deferred();
    axios.delete.mockReturnValueOnce(del.promise);

    let pendingCall;
    act(() => {
        pendingCall = result.current.remove(1);
    });
    expect(result.current.isSaved(1)).toBe(false);
    expect(result.current.count).toBe(2);
    expect(axios.delete).toHaveBeenCalledWith("/api/v1/wishlist/1", expect.any(Object));

    await act(async () => {
        del.reject(new Error("Network Error"));
        await pendingCall;
    });

    expect(result.current.items.map(i => i.productId)).toEqual([3, 1, 2]);
    expect(result.current.error).toMatch(/couldn't remove flat bench/i);
});

test("toggle on a saved product removes it", async () => {
    const { result } = await renderLoaded([itemFor(bench)]);
    axios.delete.mockResolvedValueOnce({ status: 204 });

    await act(async () => {
        await result.current.toggle(bench);
    });

    expect(axios.delete).toHaveBeenCalledTimes(1);
    expect(axios.put).not.toHaveBeenCalled();
    expect(result.current.isSaved(1)).toBe(false);
    expect(result.current.count).toBe(0);
});

test("ignores a second click on the same product while the first is pending", async () => {
    const { result } = await renderLoaded([]);
    const put = deferred();
    axios.put.mockReturnValueOnce(put.promise);

    let first;
    act(() => {
        first = result.current.toggle(bench);
        // Same tick: the second click must not turn into a remove or a second save.
        result.current.toggle(bench);
    });
    act(() => {
        result.current.toggle(bench);
        result.current.remove(1);
    });

    expect(axios.put).toHaveBeenCalledTimes(1);
    expect(axios.delete).not.toHaveBeenCalled();
    expect(result.current.count).toBe(1);

    await act(async () => {
        put.resolve({ data: itemFor(bench) });
        await first;
    });
    expect(result.current.count).toBe(1);
    expect(result.current.isPending(1)).toBe(false);
});

test("clears the wishlist when the user signs out", async () => {
    const hook = await renderLoaded([itemFor(bench)]);
    expect(hook.result.current.count).toBe(1);

    mockToken = null;
    hook.rerender();

    await waitFor(() => expect(hook.result.current.count).toBe(0));
    expect(hook.result.current.isSaved(1)).toBe(false);
});

test("flags a failed load so the page can offer a retry", async () => {
    axios.get.mockRejectedValueOnce(new Error("Network Error"));
    const { result } = renderHook(() => useWishlist(), { wrapper });

    await waitFor(() => expect(result.current.loadFailed).toBe(true));
    expect(result.current.error).toMatch(/couldn't load your wishlist/i);

    axios.get.mockResolvedValueOnce({ data: [itemFor(bench)] });
    await act(async () => {
        await result.current.reload();
    });
    expect(result.current.loadFailed).toBe(false);
    expect(result.current.error).toBeNull();
    expect(result.current.count).toBe(1);
});

test("a GET that started before a save does not undo it when it returns later", async () => {
    const get = deferred();
    axios.get.mockReturnValueOnce(get.promise);
    const { result } = renderHook(() => useWishlist(), { wrapper });
    expect(result.current.loading).toBe(true);

    axios.put.mockResolvedValueOnce({ data: itemFor(bench, "2026-12-12T11:00:00Z") });
    await act(async () => {
        await result.current.toggle(bench);
    });
    expect(result.current.isSaved(1)).toBe(true);

    // The GET was answered by the server before the PUT landed: it does not contain the bench.
    await act(async () => {
        get.resolve({ data: [] });
        await get.promise;
    });

    expect(result.current.loading).toBe(false);
    expect(result.current.isSaved(1)).toBe(true);
    expect(result.current.count).toBe(1);
});

test("a GET that returns while a save is pending keeps the optimistic row, and the PUT upserts it", async () => {
    const get = deferred();
    axios.get.mockReturnValueOnce(get.promise);
    const { result } = renderHook(() => useWishlist(), { wrapper });

    const put = deferred();
    axios.put.mockReturnValueOnce(put.promise);
    let call;
    act(() => {
        call = result.current.toggle(bench);
    });

    await act(async () => {
        get.resolve({ data: [itemFor(rope)] });
        await get.promise;
    });
    expect(result.current.items.map(i => i.productId)).toEqual([1, 2]);

    const serverItem = itemFor(bench, "2026-12-12T11:00:00Z");
    await act(async () => {
        put.resolve({ data: serverItem });
        await call;
    });
    expect(result.current.items).toEqual([serverItem, itemFor(rope)]);
});

test("sign-out while a remove is pending: the later failure writes nothing into the new session", async () => {
    const hook = await renderLoaded([itemFor(bench)]);
    const del = deferred();
    axios.delete.mockReturnValueOnce(del.promise);

    let call;
    act(() => {
        call = hook.result.current.remove(1);
    });

    mockToken = null;
    hook.rerender();
    await waitFor(() => expect(hook.result.current.count).toBe(0));

    await act(async () => {
        del.reject({ response: { status: 500, data: {} } });
        await call;
    });

    expect(hook.result.current.items).toEqual([]);
    expect(hook.result.current.error).toBeNull();
    expect(hook.result.current.isPending(1)).toBe(false);
});

test("a load from the previous user is dropped after a user switch", async () => {
    const first = deferred();
    axios.get.mockReturnValueOnce(first.promise);
    const hook = renderHook(() => useWishlist(), { wrapper });

    mockToken = "other-user-token";
    axios.get.mockResolvedValueOnce({ data: [itemFor(rope)] });
    hook.rerender();
    await waitFor(() => expect(hook.result.current.count).toBe(1));

    await act(async () => {
        first.resolve({ data: [itemFor(bench)] });
        await first.promise;
    });
    expect(hook.result.current.items.map(i => i.productId)).toEqual([2]);
});

test("two products in flight: one fails, the other is kept", async () => {
    const { result } = await renderLoaded([]);
    const putBench = deferred();
    const putRope = deferred();
    axios.put.mockReturnValueOnce(putBench.promise).mockReturnValueOnce(putRope.promise);

    let a;
    let b;
    act(() => {
        a = result.current.toggle(bench);
        b = result.current.toggle(rope);
    });
    expect(result.current.count).toBe(2);

    await act(async () => {
        putBench.reject(new Error("Network Error"));
        putRope.resolve({ data: itemFor(rope) });
        await Promise.all([a, b]);
    });

    expect(result.current.isSaved(1)).toBe(false);
    expect(result.current.isSaved(2)).toBe(true);
    expect(result.current.error).toMatch(/couldn't save flat bench/i);
});

test("works under StrictMode (double effects): loads once into state and toggles", async () => {
    axios.get.mockResolvedValue({ data: [itemFor(rope)] });
    const strictWrapper = ({ children }) => (
        <StrictMode><WishlistProvider>{children}</WishlistProvider></StrictMode>
    );
    const { result } = renderHook(() => useWishlist(), { wrapper: strictWrapper });
    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.items.map(i => i.productId)).toEqual([2]);

    axios.put.mockResolvedValueOnce({ data: itemFor(bench) });
    await act(async () => {
        await result.current.toggle(bench);
    });
    expect(result.current.items.map(i => i.productId)).toEqual([1, 2]);
    expect(axios.put).toHaveBeenCalledTimes(1);
    axios.get.mockReset();
});

test("401 and 403 show the session-expired message", async () => {
    const { result } = await renderLoaded([]);
    axios.put.mockRejectedValueOnce({ response: { status: 401, data: {} } });
    await act(async () => {
        await result.current.toggle(bench);
    });
    expect(result.current.error).toBe("Your session has expired. Please sign in again.");

    axios.put.mockRejectedValueOnce({
        response: { status: 403, data: { status: 403, error: "Forbidden", path: "/api/v1/wishlist/2" } },
    });
    await act(async () => {
        await result.current.toggle(rope);
    });
    expect(result.current.error).toBe("Your session has expired. Please sign in again.");
});

test("Spring default error bodies are not shown; the friendly fallback is", async () => {
    const { result } = await renderLoaded([]);
    axios.put.mockRejectedValueOnce({
        response: { status: 500, data: { status: 500, error: "Internal Server Error", path: "/api/v1/wishlist/1" } },
    });
    await act(async () => {
        await result.current.toggle(bench);
    });
    expect(result.current.error).toBe("Couldn't save Flat bench to your wishlist. Try again.");
});

test("a load failure is tagged as a load error", async () => {
    axios.get.mockRejectedValueOnce(new Error("Network Error"));
    const { result } = renderHook(() => useWishlist(), { wrapper });
    await waitFor(() => expect(result.current.loadFailed).toBe(true));
    expect(result.current.errorSource).toBe("load");
});

test("announces confirmed saves and removes in a polite status region", async () => {
    const { result } = await renderLoaded([]);
    axios.put.mockResolvedValueOnce({ data: itemFor(bench) });
    await act(async () => {
        await result.current.toggle(bench);
    });
    expect(screen.getByRole("status")).toHaveTextContent("Flat bench saved to wishlist");

    axios.delete.mockResolvedValueOnce({ status: 204 });
    await act(async () => {
        await result.current.toggle(bench);
    });
    expect(screen.getByRole("status")).toHaveTextContent("Flat bench removed from wishlist");
});
