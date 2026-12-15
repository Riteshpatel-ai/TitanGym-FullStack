import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import Spinner from "../components/Spinner";

/** Signed-out visitors go to /login, which sends them back here afterwards. */
const PrivateRoute = ({ children }) => {
    const { isAuthenticated, loading } = useAuth();
    const location = useLocation();
    // Wait for the session check on page load, so a signed-in user isn't bounced to /login on reload.
    if (loading) return <Spinner label="Checking your sign-in" />;
    return isAuthenticated ? children : <Navigate to="/login" replace state={{ from: location }} />;
};

export default PrivateRoute;
