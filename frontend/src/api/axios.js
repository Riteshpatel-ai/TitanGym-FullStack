import axios from "axios";

/** Old key: tokens were kept in localStorage before 15-Dec-2026. Only used to delete leftovers. */
export const LEGACY_TOKEN_KEY = "authToken";
export const AUTH_EXPIRED_EVENT = "auth:expired";
/** Sent on cookie-based auth calls; the server rejects them without it (CSRF defence). */
export const CSRF_HEADER = { "X-Requested-With": "titangym" };

const axiosInstance = axios.create({
    baseURL: process.env.REACT_APP_API_URL || "http://localhost:8082",
    headers: {
        "Content-Type": "application/json",
    },
    // The refresh token lives in an HttpOnly cookie scoped to /api/v1/auth; the browser sends it, scripts never see it.
    withCredentials: true,
});

const API_ORIGIN = new URL(axiosInstance.defaults.baseURL, window.location.href).origin;

// The short-lived access token is kept in memory only, so a script injected into the page can't read it from storage.
let accessToken = null;
export function setAccessToken(token) {
    accessToken = token || null;
}
export function getAccessToken() {
    return accessToken;
}

// One refresh at a time. Within a tab, parallel 401s share one call. Across tabs, a browser lock makes them take
// turns: the refresh cookie is single-use, and two tabs sending the same one at once would look like a stolen token
// to the server, which then ends the session.
let refreshing = null;
function callRefresh() {
    return axiosInstance
        .post("/api/v1/auth/refresh", null, { headers: CSRF_HEADER, skipAuthRetry: true })
        .then(({ data }) => {
            setAccessToken(data.token);
            return data.token;
        });
}
/** Runs fn while no tab is refreshing, so a sign-out can't race a token rotation in another tab. */
export function withRefreshLock(fn) {
    return typeof navigator !== "undefined" && navigator.locks?.request
        ? navigator.locks.request("titangym-refresh", fn)
        : fn();
}

export function refreshAccessToken() {
    if (!refreshing) {
        refreshing = withRefreshLock(callRefresh).finally(() => {
            refreshing = null;
        });
    }
    return refreshing;
}

// Attach the token once here instead of in every call site, and only for our own API,
// so an absolute URL to another host can never receive it.
axiosInstance.interceptors.request.use((config) => {
    const target = new URL(config.url || "", new URL(config.baseURL || API_ORIGIN, window.location.href));
    if (target.origin !== API_ORIGIN) {
        config.withCredentials = false;
    } else if (accessToken && !config.headers.Authorization) {
        config.headers.Authorization = `Bearer ${accessToken}`;
    }
    return config;
});

// A 401 on a normal call: get a new access token once and retry. If that fails, the session is over.
axiosInstance.interceptors.response.use(
    (response) => response,
    async (error) => {
        const config = error.config;
        const isAuthCall = config?.url?.includes("/api/v1/auth/") && !config.url.includes("/api/v1/auth/sessions") && !config.url.includes("/logout-others");
        if (error.response?.status === 401 && config && !config.skipAuthRetry && !isAuthCall && !config._retried) {
            config._retried = true;
            try {
                const token = await refreshAccessToken();
                config.headers.Authorization = `Bearer ${token}`;
                return axiosInstance(config);
            } catch {
                window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
            }
        }
        return Promise.reject(error);
    }
);

/** Turn any API error into one readable sentence. */
export function errorMessage(err, fallback = "Something went wrong. Try again.") {
    const data = err?.response?.data;
    const raw = data?.error ?? data?.message;
    if (typeof raw === "string" && raw.trim()) return raw;
    if (raw && typeof raw === "object") {
        const first = Object.values(raw).find((v) => typeof v === "string");
        if (first) return first;
    }
    if (!err?.response) return "Can't reach the server. Check your connection and try again.";
    return fallback;
}

export default axiosInstance;
