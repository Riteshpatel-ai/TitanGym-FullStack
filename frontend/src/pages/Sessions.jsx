import { useCallback, useEffect, useState } from "react";
import { LuLaptop, LuSmartphone } from "react-icons/lu";
import axios, { errorMessage } from "../api/axios";
import { useToast } from "../context/ToastContext";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

const dateTime = new Intl.DateTimeFormat("en-IN", { dateStyle: "medium", timeStyle: "short" });

function when(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "" : dateTime.format(date);
}

function DeviceIcon({ device }) {
    const Icon = /android|iphone|ipad|mobile/i.test(device || "") ? LuSmartphone : LuLaptop;
    return <Icon className="h-5 w-5 shrink-0 text-ink-soft dark:text-slate-400" aria-hidden />;
}

/** Every place this account is signed in, with a way to end each one. */
function Sessions() {
    useDocumentTitle("Signed-in devices");
    const toast = useToast();
    const [sessions, setSessions] = useState([]);
    const [status, setStatus] = useState("loading");
    const [busy, setBusy] = useState(null);

    const load = useCallback(async () => {
        try {
            const { data } = await axios.get("/api/v1/auth/sessions");
            setSessions(Array.isArray(data) ? data : []);
            setStatus("ready");
        } catch (err) {
            setStatus(errorMessage(err, "Couldn't load your devices."));
        }
    }, []);

    useEffect(() => {
        load();
    }, [load]);

    const endOne = async (session) => {
        setBusy(session.id);
        try {
            await axios.delete(`/api/v1/auth/sessions/${encodeURIComponent(session.id)}`);
            setSessions((list) => list.filter((s) => s.id !== session.id));
            toast.success(`Signed out of ${session.device || "that device"}.`);
        } catch (err) {
            toast.error(errorMessage(err, "Couldn't sign out that device. Try again."));
        }
        setBusy(null);
    };

    const endOthers = async () => {
        setBusy("others");
        try {
            await axios.post("/api/v1/auth/logout-others");
            setSessions((list) => list.filter((s) => s.current));
            toast.success("Signed out everywhere else.");
        } catch (err) {
            toast.error(errorMessage(err, "Couldn't sign out the other devices. Try again."));
        }
        setBusy(null);
    };

    const others = sessions.filter((s) => !s.current);
    const ordered = [...sessions.filter((s) => s.current), ...others];

    return (
        <div className="container-page max-w-3xl pt-10">
            <h1 className="text-4xl font-extrabold sm:text-5xl">Signed-in devices</h1>
            <p className="mt-3 text-ink-soft dark:text-slate-400">
                Places where your TitanGym account is signed in. If you don't recognise one, sign it out.
            </p>

            {status === "loading" && (
                <div className="mt-8 space-y-3" aria-hidden>
                    <div className="skeleton h-20 rounded-xl" />
                    <div className="skeleton h-20 rounded-xl" />
                </div>
            )}

            {status !== "loading" && status !== "ready" && (
                <div className="panel mt-8 p-6">
                    <p className="text-red-700 dark:text-red-400">{status}</p>
                    <button type="button" className="btn-secondary mt-4" onClick={() => { setStatus("loading"); load(); }}>
                        Try again
                    </button>
                </div>
            )}

            {status === "ready" && (
                <>
                    <ul className="mt-8 space-y-3">
                        {ordered.map((s) => (
                            <li key={s.id} className="panel flex flex-wrap items-center gap-4 p-5">
                                <DeviceIcon device={s.device} />
                                <div className="min-w-0 flex-1">
                                    <p className="font-semibold">
                                        {s.device || "Unknown device"}
                                        {s.current && (
                                            <span className="ml-2 rounded-full bg-tag/30 px-2 py-0.5 text-xs font-semibold text-ink dark:text-slate-100">
                                                This device
                                            </span>
                                        )}
                                    </p>
                                    <p className="mt-1 text-sm text-ink-soft dark:text-slate-400">
                                        Signed in {when(s.createdAt)}
                                        {s.lastUsedAt && <>. Last active {when(s.lastUsedAt)}</>}
                                    </p>
                                </div>
                                {!s.current && (
                                    <button
                                        type="button"
                                        className="btn-secondary"
                                        onClick={() => endOne(s)}
                                        disabled={busy !== null}
                                        aria-label={`Sign out ${s.device || "this device"}`}
                                    >
                                        {busy === s.id ? "Signing out…" : "Sign out"}
                                    </button>
                                )}
                            </li>
                        ))}
                    </ul>
                    {others.length > 0 && (
                        <button type="button" className="btn-primary mt-6" onClick={endOthers} disabled={busy !== null}>
                            {busy === "others" ? "Signing out…" : "Sign out all other devices"}
                        </button>
                    )}
                    {others.length === 0 && (
                        <p className="mt-6 text-sm text-ink-faint">You're only signed in here.</p>
                    )}
                </>
            )}
        </div>
    );
}

export default Sessions;
