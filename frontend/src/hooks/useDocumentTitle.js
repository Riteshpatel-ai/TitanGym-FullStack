import { useEffect } from "react";

/** Give each page its own browser-tab title (WCAG 2.4.2). */
export function useDocumentTitle(title) {
    useEffect(() => {
        document.title = title ? `${title} | TitanGym` : "TitanGym";
    }, [title]);
}
