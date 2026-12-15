import { useCallback, useEffect, useState } from "react";
import axios from "../api/axios";

/**
 * GET `url` with `params` and keep the answer. A new url/params (or reload) cancels the request in flight.
 * The last data stays while the next request loads, so lists can dim instead of flashing empty.
 * `error` is the raw axios error (turn it into text with errorMessage); `status` is its HTTP status.
 */
export function useApi(url, params) {
    const key = JSON.stringify(params ?? null);
    const [state, setState] = useState({ data: null, loading: !!url, error: null, status: null });
    const [reloadKey, setReloadKey] = useState(0);

    useEffect(() => {
        if (!url) return undefined;
        const controller = new AbortController();
        setState((s) => ({ ...s, loading: true, error: null, status: null }));
        axios
            .get(url, { params: JSON.parse(key) ?? undefined, signal: controller.signal })
            .then(({ data }) => setState({ data, loading: false, error: null, status: 200 }))
            .catch((err) => {
                if (controller.signal.aborted) return;
                setState((s) => ({ ...s, loading: false, error: err, status: err.response?.status ?? null }));
            });
        return () => controller.abort();
    }, [url, key, reloadKey]);

    const reload = useCallback(() => setReloadKey((k) => k + 1), []);
    return { ...state, reload };
}
