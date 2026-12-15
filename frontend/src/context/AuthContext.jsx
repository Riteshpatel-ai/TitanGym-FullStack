import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import axios, {
    AUTH_EXPIRED_EVENT,
    CSRF_HEADER,
    LEGACY_TOKEN_KEY,
    refreshAccessToken,
    setAccessToken,
    withRefreshLock,
} from "../api/axios";

const AuthContext = createContext(null);
const CHANNEL = "titangym-auth";

/**
 * Login state. The access token lives in memory (see api/axios.js); the refresh token is an HttpOnly cookie.
 * On page load we ask the server for a fresh access token, so a reload keeps the user signed in.
 * status: "checking" until that first answer, then "in" or "out".
 */
export const AuthProvider = ({ children }) => {
    const [token, setToken] = useState(null);
    const [status, setStatus] = useState("checking");
    const channel = useRef(null);

    const signedOut = useCallback(() => {
        setAccessToken(null);
        setToken(null);
        setStatus("out");
    }, []);

    const login = useCallback((newToken) => {
        setAccessToken(newToken);
        setToken(newToken);
        setStatus("in");
    }, []);

    // Ends the session on the server too, and tells the other open tabs.
    const logout = useCallback(async () => {
        try {
            await withRefreshLock(() =>
                axios.post("/api/v1/auth/logout", null, { headers: CSRF_HEADER, skipAuthRetry: true })
            );
        } catch {
            // Signed out locally either way; the server session expires on its own.
        }
        channel.current?.postMessage("logout");
        signedOut();
    }, [signedOut]);

    // Restore the session once on load. Tokens kept in localStorage by older versions are deleted.
    useEffect(() => {
        localStorage.removeItem(LEGACY_TOKEN_KEY);
        let active = true;
        refreshAccessToken()
            .then((fresh) => active && login(fresh))
            .catch(() => active && signedOut());
        return () => {
            active = false;
        };
    }, [login, signedOut]);

    // Sign-out in one tab signs out every tab.
    useEffect(() => {
        if (typeof BroadcastChannel === "undefined") return undefined;
        const bc = new BroadcastChannel(CHANNEL);
        bc.onmessage = (event) => {
            if (event.data === "logout") signedOut();
        };
        channel.current = bc;
        return () => bc.close();
    }, [signedOut]);

    // The API client fires this when a refresh fails: the session was ended or expired.
    useEffect(() => {
        window.addEventListener(AUTH_EXPIRED_EVENT, signedOut);
        return () => window.removeEventListener(AUTH_EXPIRED_EVENT, signedOut);
    }, [signedOut]);

    const value = useMemo(
        () => ({
            token,
            login,
            logout,
            isAuthenticated: status === "in",
            loading: status === "checking",
        }),
        [token, login, logout, status]
    );

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export const useAuth = () => {
    const context = useContext(AuthContext);
    if (!context) {
        throw new Error("useAuth must be used within an AuthProvider");
    }
    return context;
};
