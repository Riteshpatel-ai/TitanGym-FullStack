import { createContext, useCallback, useContext, useMemo, useRef, useState } from "react";
import { LuCircleCheck, LuCircleAlert, LuX } from "react-icons/lu";

const ToastContext = createContext(null);

export function ToastProvider({ children }) {
    const [toasts, setToasts] = useState([]);
    const nextId = useRef(0);

    const dismiss = useCallback((id) => {
        setToasts((list) => list.filter((t) => t.id !== id));
    }, []);

    const show = useCallback((message, type = "success", duration = 4000) => {
        const id = ++nextId.current;
        setToasts((list) => [...list.slice(-2), { id, message, type }]);
        if (duration) setTimeout(() => dismiss(id), duration);
    }, [dismiss]);

    const value = useMemo(() => ({
        success: (m) => show(m, "success"),
        error: (m) => show(m, "error", 0), // errors stay until dismissed (WCAG 2.2.1)
        dismiss,
    }), [show, dismiss]);

    return (
        <ToastContext.Provider value={value}>
            {children}
            <div
                className="pointer-events-none fixed inset-x-0 top-3 z-[100] flex flex-col items-center gap-2 px-4 sm:items-end sm:px-6"
                aria-live="polite"
                aria-atomic="false"
            >
                {toasts.map((t) => (
                    <div
                        key={t.id}
                        className="pointer-events-auto flex w-full max-w-sm animate-toast-in items-start gap-3 rounded-xl border border-line bg-surface px-4 py-3 shadow-[0_8px_30px_-12px_rgba(24,32,51,0.35)] dark:border-line-dark dark:bg-surface-dark"
                    >
                        {t.type === "error" ? (
                            <LuCircleAlert className="mt-0.5 h-5 w-5 shrink-0 text-red-600 dark:text-red-400" aria-hidden />
                        ) : (
                            <LuCircleCheck className="mt-0.5 h-5 w-5 shrink-0 text-emerald-600 dark:text-emerald-400" aria-hidden />
                        )}
                        <p className="flex-1 text-sm text-ink dark:text-slate-100">{t.message}</p>
                        <button
                            type="button"
                            onClick={() => dismiss(t.id)}
                            className="-m-1 rounded p-1 text-ink-faint hover:text-ink dark:hover:text-white"
                            aria-label="Dismiss message"
                        >
                            <LuX className="h-4 w-4" />
                        </button>
                    </div>
                ))}
            </div>
        </ToastContext.Provider>
    );
}

export function useToast() {
    const ctx = useContext(ToastContext);
    if (!ctx) throw new Error("useToast must be used within a ToastProvider");
    return ctx;
}
