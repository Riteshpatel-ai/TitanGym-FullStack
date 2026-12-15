import { useCallback, useState } from "react";

/** Reads the class index.html set before first paint, so the icon is right from the first render. */
export function useTheme() {
    const [dark, setDark] = useState(() => document.documentElement.classList.contains("dark"));
    const toggle = useCallback(() => {
        setDark((prev) => {
            const next = !prev;
            document.documentElement.classList.toggle("dark", next);
            localStorage.setItem("theme", next ? "dark" : "light");
            return next;
        });
    }, []);
    return { dark, toggle };
}
