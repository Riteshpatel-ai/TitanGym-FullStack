import { Link } from "react-router-dom";
import CoachChatPanel from "../components/CoachAI/CoachChatPanel";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

function CoachAI() {
    useDocumentTitle("Coach AI");
    return (
        <div className="container-page grid gap-8 pt-10 lg:grid-cols-[1fr_1.4fr] lg:items-start lg:gap-12">
            <div className="max-w-md">
                <h1 className="text-4xl font-extrabold sm:text-5xl">Ask Coach AI</h1>
                <p className="mt-4 text-lg text-ink-soft dark:text-ink-soft-dark">
                    Tell it your goal or your workout and it suggests gear from the shop. Tap a suggestion to see the product.
                </p>
                <p className="mt-4 text-sm text-ink-soft dark:text-ink-soft-dark">
                    Coach AI gives general fitness and product advice, not medical advice.
                </p>
                <Link to="/products" className="mt-6 inline-block font-semibold text-cobalt underline-offset-4 hover:underline dark:text-cobalt-light">
                    Or browse every product
                </Link>
            </div>
            <CoachChatPanel />
        </div>
    );
}

export default CoachAI;
