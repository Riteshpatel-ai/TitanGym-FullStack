import { useCallback, useEffect, useId, useRef, useState } from "react";
import { LuMessageSquareText, LuPencil, LuTrash2 } from "react-icons/lu";
import axios, { errorMessage } from "../../api/axios";
import { useApi } from "../../hooks/useApi";
import { useToast } from "../../context/ToastContext";
import { formatDate } from "../../lib/format";
import Pagination from "../Pagination";
import StarPicker from "./StarPicker";
import StarRating, { Stars, ratingLabel } from "./StarRating";

const PAGE_SIZE = 5;
const MAX_COMMENT = 1000;
const NOT_ELIGIBLE = "Only customers who bought this can review it.";

function RatingBars({ counts = {}, total }) {
    return (
        <ul className="mt-6 space-y-1.5">
            {[5, 4, 3, 2, 1].map((n) => {
                const c = Number(counts[n] ?? counts[String(n)] ?? 0);
                const pct = total > 0 ? Math.round((c / total) * 100) : 0;
                return (
                    <li key={n} className="flex items-center gap-3 text-sm">
                        <span className="w-12 shrink-0 tabular-nums text-ink-soft dark:text-ink-soft-dark">
                            {n} {n === 1 ? "star" : "stars"}
                        </span>
                        <span className="h-2 flex-1 overflow-hidden rounded-full bg-ink/[0.08] dark:bg-white/10" aria-hidden>
                            <span className="block h-full rounded-full bg-tag-deep dark:bg-tag" style={{ width: `${pct}%` }} />
                        </span>
                        <span className="w-8 shrink-0 text-right tabular-nums text-ink-soft dark:text-ink-soft-dark">
                            {c}
                            <span className="sr-only"> {c === 1 ? "review" : "reviews"}</span>
                        </span>
                    </li>
                );
            })}
        </ul>
    );
}

function ReviewForm({ productId, initial, onSaved, onCancel }) {
    const toast = useToast();
    const [rating, setRating] = useState(initial?.rating || 0);
    const [comment, setComment] = useState(initial?.comment || "");
    const [errors, setErrors] = useState({});
    const [saving, setSaving] = useState(false);
    const ratingLabelId = useId();
    const ratingErrorId = useId();
    const commentId = useId();
    const counterId = useId();
    const commentErrorId = useId();
    const formErrorRef = useRef(null);
    const formRef = useRef(null);
    const commentRef = useRef(null);
    // Put the keyboard on the first field with an error, so it's announced with its message.
    const focusField = (field) =>
        setTimeout(() => {
            if (field === "rating") formRef.current?.querySelector('[role="radio"][tabindex="0"]')?.focus();
            else if (field === "comment") commentRef.current?.focus();
        }, 0);

    const submit = async (e) => {
        e.preventDefault();
        if (!rating) {
            setErrors({ rating: "Choose a rating from 1 to 5 stars." });
            focusField("rating");
            return;
        }
        setSaving(true);
        setErrors({});
        try {
            const { data } = await axios.put(`/api/v1/products/${productId}/reviews/mine`, {
                rating,
                comment: comment.trim() || null,
            });
            toast.success(initial ? "Review updated." : "Review posted.");
            onSaved(data);
        } catch (err) {
            const data = err.response?.data;
            if (err.response?.status === 400 && data && typeof data === "object" && !data.error) {
                setErrors({ rating: data.rating, comment: data.comment, form: data.rating || data.comment ? "" : errorMessage(err) });
                if (data.rating) focusField("rating");
                else if (data.comment) focusField("comment");
            } else {
                setErrors({ form: errorMessage(err, "Couldn't save your review.") });
                setTimeout(() => formErrorRef.current?.focus(), 0);
            }
        } finally {
            setSaving(false);
        }
    };

    const left = MAX_COMMENT - comment.length;
    return (
        <form ref={formRef} onSubmit={submit} noValidate className="space-y-5">
            {errors.form && (
                <p ref={formErrorRef} tabIndex={-1} role="alert" className="rounded-lg bg-danger-soft px-3 py-2 text-sm text-danger-strong outline-none dark:bg-danger-vivid/10 dark:text-danger-pale">
                    {errors.form}
                </p>
            )}
            <div>
                <p id={ratingLabelId} className="field-label">Your rating</p>
                <StarPicker
                    value={rating}
                    onChange={(n) => {
                        setRating(n);
                        if (errors.rating) setErrors((x) => ({ ...x, rating: undefined }));
                    }}
                    labelledBy={ratingLabelId}
                    describedBy={errors.rating ? ratingErrorId : undefined}
                    invalid={!!errors.rating}
                />
                {errors.rating && <p id={ratingErrorId} className="field-error">{errors.rating}</p>}
            </div>
            <div>
                <label htmlFor={commentId} className="field-label">
                    Comment <span className="font-normal text-ink-faint">(optional)</span>
                </label>
                <textarea
                    ref={commentRef}
                    id={commentId}
                    value={comment}
                    onChange={(e) => setComment(e.target.value.slice(0, MAX_COMMENT))}
                    maxLength={MAX_COMMENT}
                    rows={4}
                    aria-describedby={`${counterId}${errors.comment ? ` ${commentErrorId}` : ""}`}
                    aria-invalid={errors.comment ? "true" : undefined}
                    className="field h-auto py-2.5 leading-relaxed"
                    placeholder="How did it hold up in your training?"
                />
                <div className="mt-1.5 flex justify-between gap-4">
                    {errors.comment ? <p id={commentErrorId} className="field-error mt-0">{errors.comment}</p> : <span />}
                    <p id={counterId} className={`shrink-0 text-sm tabular-nums ${left < 50 ? "text-warning dark:text-warning-light" : "text-ink-faint"}`}>
                        {comment.length} of {MAX_COMMENT} characters
                    </p>
                </div>
            </div>
            <div className="flex flex-wrap gap-3">
                <button type="submit" className="btn-primary" disabled={saving}>
                    {saving ? "Saving…" : initial ? "Save changes" : "Post review"}
                </button>
                {onCancel && (
                    <button type="button" className="btn-ghost" onClick={onCancel} disabled={saving}>Cancel</button>
                )}
            </div>
        </form>
    );
}

function MyReview({ review, productId, onChanged }) {
    const toast = useToast();
    const [editing, setEditing] = useState(false);
    const [confirming, setConfirming] = useState(false);
    const [deleting, setDeleting] = useState(false);
    const editRef = useRef(null);
    const confirmRef = useRef(null);
    useEffect(() => {
        if (confirming) confirmRef.current?.focus();
    }, [confirming]);

    const remove = async () => {
        setDeleting(true);
        try {
            await axios.delete(`/api/v1/products/${productId}/reviews/mine`);
            toast.success("Review deleted.");
            onChanged();
        } catch (err) {
            toast.error(errorMessage(err, "Couldn't delete your review."));
            setDeleting(false);
            setConfirming(false);
        }
    };

    if (editing) {
        return (
            <ReviewForm
                productId={productId}
                initial={review}
                onSaved={() => {
                    setEditing(false);
                    onChanged();
                }}
                onCancel={() => {
                    setEditing(false);
                    setTimeout(() => editRef.current?.focus(), 0);
                }}
            />
        );
    }

    return (
        <div>
            <StarRating rating={review.rating} size="md" />
            {review.comment && <p className="mt-2 whitespace-pre-line text-ink-soft [text-wrap:pretty] dark:text-slate-300">{review.comment}</p>}
            {confirming ? (
                <div className="mt-4 flex flex-wrap items-center gap-3" role="group" aria-label="Confirm delete">
                    <span className="text-sm font-medium">Delete your review?</span>
                    <button type="button" className="btn-secondary h-10 px-4 text-sm" onClick={remove} disabled={deleting}>
                        {deleting ? "Deleting…" : "Delete"}
                    </button>
                    <button ref={confirmRef} type="button" className="btn-ghost h-10 px-4 text-sm" onClick={() => {
                            setConfirming(false);
                            setTimeout(() => editRef.current?.focus(), 0);
                        }} disabled={deleting}>
                        Keep it
                    </button>
                </div>
            ) : (
                <div className="mt-4 flex flex-wrap gap-2">
                    <button ref={editRef} type="button" className="btn-secondary h-10 px-4 text-sm" onClick={() => setEditing(true)}>
                        <LuPencil className="h-4 w-4" aria-hidden />
                        Edit review
                    </button>
                    <button type="button" className="btn-ghost h-10 px-4 text-sm" onClick={() => setConfirming(true)}>
                        <LuTrash2 className="h-4 w-4" aria-hidden />
                        Delete
                    </button>
                </div>
            )}
        </div>
    );
}

function ReviewsSkeleton() {
    return (
        <div aria-hidden className="space-y-8">
            {[0, 1, 2].map((i) => (
                <div key={i} className="space-y-2">
                    <div className="skeleton h-4 w-28" />
                    <div className="skeleton h-4 w-full" />
                    <div className="skeleton h-4 w-2/3" />
                </div>
            ))}
        </div>
    );
}

/**
 * Reviews on the product page: summary with rating bars, a paged list (newest first) and the buyer's own
 * review (write, edit, delete). `onSummary` passes the latest average and count up to the page header.
 */
function ProductReviews({ productId, onSummary }) {
    const [page, setPage] = useState(0);
    const { data, loading, error: loadError, reload } = useApi(`/api/v1/products/${productId}/reviews`, { page, size: PAGE_SIZE });
    const error = loadError ? errorMessage(loadError, "Couldn't load the reviews.") : null;
    const listRef = useRef(null);
    // After the user saves or deletes, focus moves to the box heading once the fresh data is in.
    const boxHeadingRef = useRef(null);
    const focusBoxAfterLoad = useRef(false);

    useEffect(() => {
        if (data && onSummary) onSummary({ productId, averageRating: data.averageRating, reviewCount: data.reviewCount });
    }, [data, onSummary, productId]);

    useEffect(() => {
        if (!loading && focusBoxAfterLoad.current) {
            focusBoxAfterLoad.current = false;
            boxHeadingRef.current?.focus();
        }
    }, [loading, data]);

    const refresh = useCallback(() => {
        focusBoxAfterLoad.current = true;
        setPage(0);
        reload();
    }, [reload]);

    const goToPage = (p) => {
        setPage(p);
        listRef.current?.focus({ preventScroll: true });
        listRef.current?.scrollIntoView({ block: "start", behavior: "smooth" });
    };

    const total = data?.reviewCount ?? 0;
    const reviews = data?.reviews || [];

    return (
        <section id="reviews" aria-labelledby="reviews-title" className="mt-20 border-t border-line pt-12 dark:border-line-dark">
            <h2 id="reviews-title" className="text-3xl font-extrabold">Reviews</h2>

            {error && !data ? (
                <div className="mt-6">
                    <p className="text-ink-soft dark:text-ink-soft-dark">{error}</p>
                    <button type="button" onClick={reload} className="btn-secondary mt-4">Try again</button>
                </div>
            ) : (
                <div className="mt-8 grid gap-12 md:grid-cols-[minmax(0,20rem)_1fr] lg:gap-16">
                    <div>
                        {data ? (
                            <>
                                {total > 0 ? (
                                    <>
                                        <p className="flex items-baseline gap-3">
                                            <span className="font-display text-5xl font-extrabold tabular-nums text-ink dark:text-white" aria-hidden>
                                                {Number(data.averageRating).toFixed(1)}
                                            </span>
                                            <span className="sr-only">{ratingLabel(data.averageRating, total)}</span>
                                            <span className="flex flex-col gap-1" aria-hidden>
                                                <Stars rating={data.averageRating} size="md" />
                                                <span className="text-sm text-ink-soft dark:text-ink-soft-dark">
                                                    {total} {total === 1 ? "review" : "reviews"}
                                                </span>
                                            </span>
                                        </p>
                                        <RatingBars counts={data.ratingCounts} total={total} />
                                    </>
                                ) : (
                                    <p className="text-ink-soft dark:text-ink-soft-dark">No reviews yet.</p>
                                )}

                                <div className="mt-8 rounded-xl border border-line bg-surface p-5 dark:border-line-dark dark:bg-surface-dark">
                                    <h3 ref={boxHeadingRef} tabIndex={-1} className="font-sans text-base font-semibold outline-none">
                                        {data.myReview ? "Your review" : "Write a review"}
                                    </h3>
                                    <div className="mt-4">
                                        {data.myReview ? (
                                            <MyReview review={data.myReview} productId={productId} onChanged={refresh} />
                                        ) : data.canReview ? (
                                            <ReviewForm productId={productId} onSaved={refresh} />
                                        ) : (
                                            <p className="text-sm text-ink-soft dark:text-ink-soft-dark">{NOT_ELIGIBLE}</p>
                                        )}
                                    </div>
                                </div>
                            </>
                        ) : (
                            <div aria-hidden className="space-y-3">
                                <div className="skeleton h-12 w-40" />
                                <div className="skeleton h-24 w-full" />
                            </div>
                        )}
                    </div>

                    <div ref={listRef} tabIndex={-1} className="scroll-mt-32 outline-none" aria-busy={loading}>
                        {loading && !data ? (
                            <ReviewsSkeleton />
                        ) : reviews.length === 0 ? (
                            <div className="flex flex-col items-start gap-3 text-ink-soft dark:text-ink-soft-dark">
                                <LuMessageSquareText className="h-8 w-8 text-ink-faint" aria-hidden />
                                <p>{data?.canReview ? "Be the first to say how it holds up." : "When customers review this product, their reviews show up here."}</p>
                            </div>
                        ) : (
                            <>
                                <ul className={`divide-y divide-line dark:divide-line-dark ${loading ? "opacity-60" : ""}`}>
                                    {reviews.map((r) => (
                                        <li key={r.id} className="py-6 first:pt-0">
                                            <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                                                <StarRating rating={r.rating} size="sm" />
                                                <span className="font-semibold text-ink dark:text-white">{r.author}</span>
                                                {r.mine && (
                                                    <span className="rounded-full bg-tag px-2 py-0.5 text-xs font-bold text-ink">You</span>
                                                )}
                                                <time dateTime={r.createdAt} className="text-sm text-ink-faint">{formatDate(r.createdAt)}</time>
                                            </div>
                                            {r.comment && (
                                                <p className="mt-2 max-w-prose whitespace-pre-line text-ink-soft [text-wrap:pretty] dark:text-slate-300">{r.comment}</p>
                                            )}
                                        </li>
                                    ))}
                                </ul>
                                <Pagination page={page} totalPages={data?.totalPages || 0} onChange={goToPage} />
                            </>
                        )}
                    </div>
                </div>
            )}
        </section>
    );
}

export default ProductReviews;
