import { useEffect, useState } from "react";
import { LuDumbbell } from "react-icons/lu";

/**
 * Product photo that fills its frame ("contain" shows the whole photo), with a quiet fallback.
 * With alt="" (decorative) the fallback is hidden from assistive tech too, so its text never joins a link name.
 */
function ProductImage({ src, alt, className = "", imgClassName = "", eager = false, fit = "cover" }) {
    const [failed, setFailed] = useState(false);
    // A new photo gets a fresh try (rows and cards are reused when lists change).
    useEffect(() => {
        setFailed(false);
    }, [src]);
    const missing = !src || failed;
    return (
        <div className={`flex items-center justify-center overflow-hidden bg-white ${className}`}>
            {missing ? (
                <div className="flex h-full w-full flex-col items-center justify-center gap-2 bg-ink/[0.03] text-ink-faint" {...(alt ? { role: "img", "aria-label": alt } : { "aria-hidden": true })}>
                    <LuDumbbell className="h-10 w-10" aria-hidden />
                    <span className="text-xs">Photo coming soon</span>
                </div>
            ) : (
                <img
                    src={src}
                    alt={alt}
                    loading={eager ? "eager" : "lazy"}
                    decoding="async"
                    onError={() => setFailed(true)}
                    className={`h-full w-full ${fit === "contain" ? "object-contain" : "object-cover"} ${imgClassName}`}
                />
            )}
        </div>
    );
}

export default ProductImage;
