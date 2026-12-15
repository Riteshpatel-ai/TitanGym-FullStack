import { useState } from "react";
import { LuEye, LuEyeOff } from "react-icons/lu";
import Logo from "./Logo";
import PriceTag from "./PriceTag";

/** Two-panel frame for sign-in and register: brand panel on large screens, form on the right. */
export function AuthShell({ title, subtitle, children, footer }) {
    return (
        <div className="grid min-h-screen lg:grid-cols-[1fr_minmax(0,560px)]">
            <aside className="relative hidden overflow-hidden bg-ink p-12 text-white lg:flex lg:flex-col">
                <Logo inverted />
                <div className="mt-auto max-w-md">
                    <p className="font-display text-5xl font-extrabold leading-[1.05]">
                        Every price on the tag. Nothing added at the till.
                    </p>
                    <p className="mt-5 text-lg text-white/70">
                        Sign in to pick up your cart where you left it.
                    </p>
                </div>
                {/* Decorative hanging tags */}
                <div className="pointer-events-none absolute right-40 top-0 flex gap-24" aria-hidden>
                    {[[1499, "h-28"], [8999, "h-48"]].map(([value, len]) => (
                        <span key={value} className="relative self-start">
                            <span className={`block w-px bg-white/30 ${len}`} />
                            {/* Rotate around the punched hole (9px in, half height) so the tag hangs off the string. */}
                            <PriceTag
                                value={value}
                                size="md"
                                holeClass="bg-ink"
                                className="absolute -left-[9px] -bottom-[18px] ![transform-origin:9px_50%] rotate-[96deg]"
                            />
                        </span>
                    ))}
                </div>
            </aside>

            <main id="main" className="flex flex-col justify-center px-6 py-12 sm:px-12">
                <div className="mx-auto w-full max-w-sm">
                    <div className="lg:hidden">
                        <Logo />
                    </div>
                    <h1 className="mt-10 text-4xl font-extrabold lg:mt-0">{title}</h1>
                    {subtitle && <p className="mt-2 text-ink-soft dark:text-slate-400">{subtitle}</p>}
                    <div className="mt-8">{children}</div>
                    {footer && <p className="mt-8 text-sm text-ink-soft dark:text-slate-400">{footer}</p>}
                </div>
            </main>
        </div>
    );
}

export function FormError({ message }) {
    if (!message) return null;
    return (
        <div role="alert" className="mb-5 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 dark:border-red-900 dark:bg-red-950/50 dark:text-red-300">
            {message}
        </div>
    );
}

export function PasswordInput({ id, value, onChange, autoComplete, invalid, describedBy }) {
    const [show, setShow] = useState(false);
    return (
        <div className="relative">
            <input
                id={id}
                type={show ? "text" : "password"}
                value={value}
                onChange={onChange}
                autoComplete={autoComplete}
                required
                className="field pr-11"
                aria-invalid={invalid || undefined}
                aria-describedby={describedBy}
            />
            <button
                type="button"
                onClick={() => setShow((s) => !s)}
                className="absolute right-1 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-md text-ink-faint hover:text-ink dark:hover:text-white"
                aria-label={show ? "Hide password" : "Show password"}
                aria-pressed={show}
            >
                {show ? <LuEyeOff className="h-4 w-4" /> : <LuEye className="h-4 w-4" />}
            </button>
        </div>
    );
}
