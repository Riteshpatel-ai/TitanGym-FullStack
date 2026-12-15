import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import OrderRow, { orderItemsSummary } from "./OrderRow";

// CRA's Jest 27 ignores package "exports", and react-router-dom 7's "main" is missing. It only re-exports react-router.
jest.mock("react-router-dom", () => jest.requireActual("react-router"), { virtual: true });

test("one product bought several times is not called 'and more'", () => {
    expect(orderItemsSummary({ firstItemName: "Creatine Monohydrate, 250 g", lineCount: 1 })).toBe("Creatine Monohydrate, 250 g");
});

test("several products name the first and count the rest", () => {
    expect(orderItemsSummary({ firstItemName: "Whey Protein", lineCount: 3 })).toBe("Whey Protein and 2 more");
    expect(orderItemsSummary({ firstItemName: "Whey Protein", lineCount: 2 })).toBe("Whey Protein and 1 more");
});

test("without lineCount it shows just the name; without a name, nothing", () => {
    expect(orderItemsSummary({ firstItemName: "Yoga Mat" })).toBe("Yoga Mat");
    expect(orderItemsSummary({ lineCount: 2 })).toBe("");
});

test("the row reads '3 items: <name>' for a single product and links to the order", () => {
    render(
        <MemoryRouter>
            <OrderRow order={{ id: 1043, createdAt: "2026-12-15T10:00:00Z", status: "PAID", total: 2997, itemCount: 3, lineCount: 1, firstImageUrl: null, firstItemName: "Creatine Monohydrate, 250 g" }} />
        </MemoryRouter>
    );
    const link = screen.getByRole("link");
    expect(link).toHaveAttribute("href", "/orders/1043");
    expect(link).toHaveTextContent("3 items: Creatine Monohydrate, 250 g");
    expect(link).not.toHaveTextContent("more");
    expect(link).toHaveTextContent("₹2,997");
});

test("the row reads '<n> items: <name> and <m> more' for several products", () => {
    render(
        <MemoryRouter>
            <OrderRow order={{ id: 1042, createdAt: "2026-12-03T00:00:00Z", status: "PAID", total: 14146, itemCount: 4, lineCount: 3, firstImageUrl: null, firstItemName: "Whey Protein" }} />
        </MemoryRouter>
    );
    expect(screen.getByRole("link")).toHaveTextContent("4 items: Whey Protein and 2 more");
});
