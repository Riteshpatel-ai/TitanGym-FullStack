import { useState } from "react";
import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import StarPicker from "./StarPicker";

function Harness({ initial = 0 }) {
    const [value, setValue] = useState(initial);
    return (
        <>
            <p id="lbl">Your rating</p>
            <StarPicker value={value} onChange={setValue} labelledBy="lbl" />
            <output data-testid="value">{value}</output>
        </>
    );
}

const radio = (n) => screen.getByRole("radio", { name: new RegExp(`^${n} stars?,`) });

test("is a labelled radio group with a single tab stop", () => {
    render(<Harness />);
    expect(screen.getByRole("radiogroup", { name: "Your rating" })).toBeInTheDocument();
    const tabbable = screen.getAllByRole("radio").filter((r) => r.tabIndex === 0);
    expect(tabbable).toHaveLength(1);
    expect(tabbable[0]).toBe(radio(1));
});

test("arrow keys move and select, wrapping at the ends; focus follows", () => {
    render(<Harness initial={4} />);
    fireEvent.keyDown(radio(4), { key: "ArrowRight" });
    expect(screen.getByTestId("value")).toHaveTextContent("5");
    expect(radio(5)).toHaveAttribute("aria-checked", "true");
    expect(radio(5)).toHaveFocus();

    fireEvent.keyDown(radio(5), { key: "ArrowRight" });
    expect(screen.getByTestId("value")).toHaveTextContent("1");

    fireEvent.keyDown(radio(1), { key: "ArrowLeft" });
    expect(screen.getByTestId("value")).toHaveTextContent("5");

    fireEvent.keyDown(radio(5), { key: "ArrowDown" });
    expect(screen.getByTestId("value")).toHaveTextContent("4");
    expect(radio(4)).toHaveAttribute("tabindex", "0");
    expect(radio(5)).toHaveAttribute("tabindex", "-1");
});

test("Home and End jump to 1 and 5", () => {
    render(<Harness initial={3} />);
    fireEvent.keyDown(radio(3), { key: "End" });
    expect(screen.getByTestId("value")).toHaveTextContent("5");
    fireEvent.keyDown(radio(5), { key: "Home" });
    expect(screen.getByTestId("value")).toHaveTextContent("1");
});

test("clicking a star selects it", async () => {
    render(<Harness />);
    await userEvent.click(radio(3));
    expect(screen.getByTestId("value")).toHaveTextContent("3");
    expect(radio(3)).toHaveAttribute("aria-checked", "true");
});
