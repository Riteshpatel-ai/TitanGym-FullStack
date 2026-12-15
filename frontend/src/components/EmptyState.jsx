function EmptyState({ icon: Icon, title, children, action }) {
    return (
        <div className="mx-auto flex max-w-md flex-col items-center px-4 py-16 text-center">
            {Icon && (
                <div className="mb-5 flex h-14 w-14 items-center justify-center rounded-full bg-ink/5 text-ink-soft dark:bg-white/10 dark:text-slate-300">
                    <Icon className="h-6 w-6" aria-hidden />
                </div>
            )}
            <h2 className="text-2xl font-bold">{title}</h2>
            {children && <p className="mt-2 text-ink-soft dark:text-slate-400">{children}</p>}
            {action && <div className="mt-6">{action}</div>}
        </div>
    );
}

export default EmptyState;
