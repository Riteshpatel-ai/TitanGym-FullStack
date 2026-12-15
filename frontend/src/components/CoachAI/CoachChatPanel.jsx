import { useEffect, useId, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { LuCircleAlert, LuDumbbell, LuSend } from "react-icons/lu";
import axios, { errorMessage } from "../../api/axios";

const UNAVAILABLE = "Coach AI is unavailable right now. Try again in a moment.";

const QUICK_PROMPTS = [
    "What should I buy for home workouts?",
    "Recommend a beginner strength stack.",
    "Which products help recovery after leg day?",
];

const GREETING = {
    role: "assistant",
    content: "Hi, I'm Coach AI. Ask which gear fits your workout, compare products, or check what's in stock.",
    recommendations: [],
};

// Keeps one prompt affordable for the AI provider; long enough for any real question.
const MAX_LENGTH = 500;

function Message({ message }) {
    const mine = message.role === "user";
    return (
        <li className={`flex ${mine ? "justify-end" : "justify-start"}`}>
            <div
                className={`max-w-[85%] rounded-2xl px-4 py-3 text-[15px] leading-relaxed ${
                    mine
                        ? "rounded-br-md bg-ink text-white dark:bg-cobalt"
                        : message.failed
                            ? "rounded-bl-md border border-danger/30 bg-danger-soft text-danger-strong dark:border-danger-light/30 dark:bg-danger-vivid/10 dark:text-danger-pale"
                            : "rounded-bl-md bg-ink/5 text-ink dark:bg-white/10 dark:text-slate-100"
                }`}
            >
                <span className="sr-only">{mine ? "You said: " : "Coach AI said: "}</span>
                {message.failed && <LuCircleAlert className="mr-1.5 inline h-4 w-4 align-[-2px]" aria-hidden />}
                <span className="whitespace-pre-line">{message.content}</span>
                {message.recommendations?.length > 0 && (
                    <ul className="mt-3 flex flex-wrap gap-2" aria-label="Suggested products">
                        {message.recommendations.map((name) => (
                            <li key={name}>
                                <Link
                                    to={`/search?q=${encodeURIComponent(name)}`}
                                    className="inline-flex min-h-[2.75rem] items-center rounded-full border border-line bg-surface px-3.5 text-sm font-semibold text-ink hover:border-ink dark:border-line-dark dark:bg-surface-dark dark:text-white dark:hover:border-white"
                                >
                                    {name}
                                </Link>
                            </li>
                        ))}
                    </ul>
                )}
            </div>
        </li>
    );
}

/**
 * Coach AI chat: a product-aware assistant backed by POST /api/v1/coach/chat ({message} -> {reply, recommendations}).
 * Uses the app's axios instance, so the signed-in user's token and refresh are handled there.
 */
function CoachChatPanel({ className = "" }) {
    const [messages, setMessages] = useState([GREETING]);
    const [input, setInput] = useState("");
    const [loading, setLoading] = useState(false);
    const logRef = useRef(null);
    const inputRef = useRef(null);
    const headingId = useId();
    const inputId = useId();

    // Keep the newest message in view; an instant jump, so reduced-motion users get no animation.
    useEffect(() => {
        const log = logRef.current;
        if (log) log.scrollTop = log.scrollHeight;
    }, [messages, loading]);

    const send = async (text, fromInput) => {
        const message = text.trim();
        if (!message || loading) return;
        setLoading(true);
        setMessages((prev) => [...prev, { role: "user", content: message, recommendations: [] }]);
        if (fromInput) setInput("");
        try {
            const { data } = await axios.post("/api/v1/coach/chat", { message });
            setMessages((prev) => [
                ...prev,
                {
                    role: "assistant",
                    content: data?.reply || "I don't have an answer for that yet. Try asking about a product or workout.",
                    recommendations: Array.isArray(data?.recommendations) ? data.recommendations : [],
                },
            ]);
        } catch (err) {
            setMessages((prev) => [
                ...prev,
                {
                    role: "assistant",
                    failed: true,
                    // The API's own answers (400 bad question, 502/503 provider down) carry a readable reason;
                    // anything else (network, 404 from an old API) gets one plain message.
                    content: [400, 502, 503].includes(err?.response?.status)
                        ? errorMessage(err, UNAVAILABLE)
                        : UNAVAILABLE,
                    recommendations: [],
                },
            ]);
            // Give the question back so it can be sent again without retyping.
            if (fromInput) setInput(message);
        } finally {
            setLoading(false);
            inputRef.current?.focus();
        }
    };

    return (
        <section aria-labelledby={headingId} className={`panel flex flex-col overflow-hidden ${className}`}>
            <header className="flex items-center gap-3 border-b border-line px-4 py-4 sm:px-6 dark:border-line-dark">
                <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-tag text-ink" aria-hidden>
                    <LuDumbbell className="h-5 w-5" />
                </span>
                <div className="min-w-0">
                    <h2 id={headingId} className="text-xl font-bold">Coach AI</h2>
                    <p className="text-sm text-ink-soft dark:text-ink-soft-dark">Answers from the TitanGym catalogue</p>
                </div>
            </header>

            <ol
                ref={logRef}
                role="log"
                aria-live="polite"
                aria-relevant="additions"
                aria-label="Conversation with Coach AI"
                aria-busy={loading}
                tabIndex={0}
                className="flex max-h-[28rem] min-h-[16rem] flex-1 flex-col gap-3 overflow-y-auto px-4 py-5 sm:px-6"
            >
                {messages.map((m, i) => (
                    // Messages are only ever appended, so the index is a stable key.
                    <Message key={i} message={m} />
                ))}
                {loading && (
                    <li className="flex justify-start">
                        <span className="rounded-2xl rounded-bl-md bg-ink/5 px-4 py-3 text-[15px] text-ink-soft dark:bg-white/10 dark:text-ink-soft-dark">
                            Coach AI is thinking…
                        </span>
                    </li>
                )}
            </ol>

            <div className="border-t border-line px-4 py-4 sm:px-6 dark:border-line-dark">
                <ul className="mb-3 flex flex-wrap gap-2" aria-label="Example questions">
                    {QUICK_PROMPTS.map((prompt) => (
                        <li key={prompt}>
                            <button
                                type="button"
                                onClick={() => send(prompt, false)}
                                disabled={loading}
                                className="inline-flex min-h-[2.75rem] items-center rounded-full border border-line bg-surface px-3.5 text-left text-sm font-medium text-ink-soft transition-colors hover:border-ink hover:text-ink disabled:cursor-not-allowed disabled:opacity-60 dark:border-line-dark dark:bg-surface-dark dark:text-slate-300 dark:hover:border-white dark:hover:text-white"
                            >
                                {prompt}
                            </button>
                        </li>
                    ))}
                </ul>
                <form
                    className="flex gap-2"
                    onSubmit={(e) => {
                        e.preventDefault();
                        send(input, true);
                    }}
                >
                    <label htmlFor={inputId} className="sr-only">Ask Coach AI</label>
                    <input
                        ref={inputRef}
                        id={inputId}
                        type="text"
                        value={input}
                        onChange={(e) => setInput(e.target.value)}
                        maxLength={MAX_LENGTH}
                        autoComplete="off"
                        placeholder="Ask about gear, supplements or a workout…"
                        className="field min-w-0 flex-1"
                    />
                    <button type="submit" disabled={loading || !input.trim()} className="btn-primary shrink-0 px-4">
                        <LuSend className="h-4 w-4" aria-hidden />
                        <span className="hidden sm:inline">{loading ? "Asking…" : "Ask"}</span>
                        <span className="sr-only sm:hidden">Ask</span>
                    </button>
                </form>
            </div>
        </section>
    );
}

export default CoachChatPanel;
