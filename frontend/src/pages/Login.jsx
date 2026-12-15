import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import axios, { errorMessage } from "../api/axios";
import { useAuth } from "../context/AuthContext";
import { AuthShell, FormError, PasswordInput } from "../components/AuthShell";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

function Login() {
    useDocumentTitle("Sign in");
    const location = useLocation();
    const navigate = useNavigate();
    const { login, isAuthenticated } = useAuth();

    const [identifier, setIdentifier] = useState(location.state?.identifier || "");
    const [password, setPassword] = useState("");
    const [error, setError] = useState("");
    const [submitting, setSubmitting] = useState(false);

    // Send people back to the page that asked them to sign in.
    const from = location.state?.from?.pathname
        ? `${location.state.from.pathname}${location.state.from.search || ""}`
        : "/";

    if (isAuthenticated) return <Navigate to={from} replace />;

    async function handleSubmit(e) {
        e.preventDefault();
        setError("");
        setSubmitting(true);
        try {
            const { data } = await axios.post("/api/v1/auth/login", { identifier: identifier.trim(), password });
            login(data.token);
            navigate(from, { replace: true });
        } catch (err) {
            setError(
                err.response?.status === 401 || err.response?.status === 403
                    ? "That email, username or password isn't right."
                    : errorMessage(err, "Sign-in didn't work. Try again.")
            );
            setSubmitting(false);
        }
    }

    return (
        <AuthShell
            title="Sign in"
            subtitle={location.state?.registered ? "Your account is ready. Sign in to start shopping." : "Welcome back."}
            footer={<>New to TitanGym? <Link to="/register" className="font-semibold text-cobalt hover:underline dark:text-cobalt-light">Create an account</Link></>}
        >
            <FormError message={error} />
            <form onSubmit={handleSubmit} className="space-y-5">
                <div>
                    <label htmlFor="identifier" className="field-label">Email or username</label>
                    <input
                        id="identifier"
                        className="field"
                        autoComplete="username"
                        autoFocus
                        required
                        value={identifier}
                        onChange={(e) => setIdentifier(e.target.value)}
                    />
                </div>
                <div>
                    <label htmlFor="password" className="field-label">Password</label>
                    <PasswordInput id="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" />
                </div>
                <button type="submit" disabled={submitting} className="btn-primary h-12 w-full text-base">
                    {submitting ? "Signing in…" : "Sign in"}
                </button>
            </form>
        </AuthShell>
    );
}

export default Login;
