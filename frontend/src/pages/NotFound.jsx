import { Link } from "react-router-dom";
import { LuMapPinOff } from "react-icons/lu";
import EmptyState from "../components/EmptyState";
import { useDocumentTitle } from "../hooks/useDocumentTitle";

function NotFound() {
    useDocumentTitle("Page not found");
    return (
        <EmptyState icon={LuMapPinOff} title="Page not found" action={<Link to="/" className="btn-primary">Go to the home page</Link>}>
            The link may be broken, or the page may have moved.
        </EmptyState>
    );
}

export default NotFound;
