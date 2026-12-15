/**
 * Read the username (`sub` claim) from a JWT access token for display only. The server never trusts this;
 * it just saves a request. Returns "" for anything that isn't a readable token.
 */
export function usernameFromToken(token) {
    try {
        const payload = String(token || "").split(".")[1];
        if (!payload) return "";
        const b64 = payload.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(payload.length / 4) * 4, "=");
        const bytes = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
        const claims = JSON.parse(new TextDecoder().decode(bytes));
        return typeof claims.sub === "string" ? claims.sub : "";
    } catch {
        return "";
    }
}
