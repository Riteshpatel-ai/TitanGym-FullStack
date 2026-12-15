import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import axios, { errorMessage } from "../api/axios";
import { useAuth } from "../context/AuthContext";
import { AuthShell, FormError, PasswordInput } from "../components/AuthShell";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

function Register() {
    useDocumentTitle("Create your account");
    const navigate = useNavigate();
    const { isAuthenticated } = useAuth();

    const [values, setValues] = useState({ username: "", email: "", password: "" });
    const [fieldErrors, setFieldErrors] = useState({});
    const [error, setError] = useState("");
    const [submitting, setSubmitting] = useState(false);

    if (isAuthenticated) return <Navigate to="/" replace />;

    const set = (key) => (e) => setValues((v) => ({ ...v, [key]: e.target.value }));

    async function handleSubmit(e) {
        e.preventDefault();
        setError("");
        setFieldErrors({});
        setSubmitting(true);
        try {
            await axios.post("/api/v1/auth/register", { ...values, username: values.username.trim(), email: values.email.trim() });
            // The API doesn't return a token on register, so go to sign-in with the username filled in
            // (the old page sent people to /products, which bounced them straight to /login with no message).
            navigate("/login", { replace: true, state: { registered: true, identifier: values.username.trim() } });
        } catch (err) {
            const data = err.response?.data;
            // Validation errors come back as { field: message }
            if (data && !data.error && typeof data === "object" && ["username", "email", "password"].some((k) => k in data)) {
                setFieldErrors(data);
                const first = ["username", "email", "password"].find((k) => data[k]);
                setTimeout(() => document.getElementById(first)?.focus(), 0);
            } else {
                setError(errorMessage(err, "Couldn't create your account. Try again."));
            }
            setSubmitting(false);
        }
    }

    const fieldProps = (key) => ({
        id: key,
        "aria-invalid": fieldErrors[key] ? true : undefined,
        "aria-describedby": fieldErrors[key] ? `${key}-error` : undefined,
    });

    return (
        <AuthShell
            title="Create your account"
            subtitle="It takes a few seconds. Your cart is saved to it."
            footer={<>Already have an account? <Link to="/login" className="font-semibold text-cobalt hover:underline dark:text-cobalt-light">Sign in</Link></>}
        >
            <FormError message={error} />
            <form onSubmit={handleSubmit} className="space-y-5">
                <div>
                    <label htmlFor="username" className="field-label">Username</label>
                    <input {...fieldProps("username")} className="field" autoComplete="username" autoFocus required value={values.username} onChange={set("username")} />
                    {fieldErrors.username && <p id="username-error" className="field-error">{fieldErrors.username}</p>}
                </div>
                <div>
                    <label htmlFor="email" className="field-label">Email</label>
                    <input {...fieldProps("email")} type="email" className="field" autoComplete="email" required value={values.email} onChange={set("email")} />
                    {fieldErrors.email && <p id="email-error" className="field-error">{fieldErrors.email}</p>}
                </div>
                <div>
                    <label htmlFor="password" className="field-label">Password</label>
                    <PasswordInput
                        id="password"
                        value={values.password}
                        onChange={set("password")}
                        autoComplete="new-password"
                        invalid={!!fieldErrors.password}
                        describedBy={fieldErrors.password ? "password-error" : undefined}
                    />
                    {fieldErrors.password && <p id="password-error" className="field-error">{fieldErrors.password}</p>}
                </div>
                <button type="submit" disabled={submitting} className="btn-primary h-12 w-full text-base">
                    {submitting ? "Creating account…" : "Create account"}
                </button>
            </form>
        </AuthShell>
    );
}

export default Register;
