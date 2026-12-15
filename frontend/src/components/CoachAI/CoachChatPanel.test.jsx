import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import CoachChatPanel from "./CoachChatPanel";
import api from "../../api/axios";

// CRA's Jest 27 ignores package "exports", and react-router-dom 7's "main" is missing. It only re-exports react-router.
jest.mock("react-router-dom", () => jest.requireActual("react-router"), { virtual: true });

jest.mock("../../api/axios", () => ({
    __esModule: true,
    default: { post: jest.fn() },
    errorMessage: (err, fallback) => err?.response?.data?.error ?? fallback,
}));

const renderPanel = () => render(<MemoryRouter><CoachChatPanel /></MemoryRouter>);

beforeEach(() => jest.clearAllMocks());

test("sends the typed question through the app's API client and shows the reply with product links", async () => {
    api.post.mockResolvedValue({ data: { reply: "Start with a kettlebell.", recommendations: ["Kettlebell 16 kg"] } });
    renderPanel();

    await userEvent.type(screen.getByLabelText("Ask Coach AI"), "Home workout gear?{enter}");

    // No hand-made Authorization header: the shared axios instance adds the token.
    expect(api.post).toHaveBeenCalledWith("/api/v1/coach/chat", { message: "Home workout gear?" });
    const log = screen.getByRole("log", { name: "Conversation with Coach AI" });
    expect(await within(log).findByText("Start with a kettlebell.")).toBeInTheDocument();
    expect(within(log).getByRole("link", { name: "Kettlebell 16 kg" })).toHaveAttribute("href", "/search?q=Kettlebell%2016%20kg");
    expect(screen.getByLabelText("Ask Coach AI")).toHaveValue("");
});

test("a failed request shows the reason in the conversation and gives the question back", async () => {
    api.post.mockRejectedValue({ response: { status: 502, data: { error: "Coach AI is busy." } } });
    renderPanel();

    await userEvent.type(screen.getByLabelText("Ask Coach AI"), "Best creatine?");
    await userEvent.click(screen.getByRole("button", { name: /ask/i }));

    expect(await screen.findByText("Coach AI is busy.")).toBeInTheDocument();
    await waitFor(() => expect(screen.getByLabelText("Ask Coach AI")).toHaveValue("Best creatine?"));
});

test("an example question can be sent from the keyboard", async () => {
    api.post.mockResolvedValue({ data: { reply: "Try resistance bands.", recommendations: [] } });
    renderPanel();

    const prompt = screen.getByRole("button", { name: "What should I buy for home workouts?" });
    prompt.focus();
    await userEvent.keyboard("{enter}");

    expect(api.post).toHaveBeenCalledWith("/api/v1/coach/chat", { message: "What should I buy for home workouts?" });
    expect(await screen.findByText("Try resistance bands.")).toBeInTheDocument();
});

test("an unexpected failure shows one plain message, not the server's raw text", async () => {
    api.post.mockRejectedValue({ response: { status: 404, data: { error: "Not found" } } });
    renderPanel();

    await userEvent.type(screen.getByLabelText("Ask Coach AI"), "Best creatine?");
    await userEvent.click(screen.getByRole("button", { name: /ask/i }));

    expect(await screen.findByText("Coach AI is unavailable right now. Try again in a moment.")).toBeInTheDocument();
    expect(screen.queryByText("Not found")).not.toBeInTheDocument();
});
