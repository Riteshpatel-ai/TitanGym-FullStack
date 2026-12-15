import { BrowserRouter, Route, Routes } from "react-router-dom";
import Login from "./pages/Login";
import Register from "./pages/Register";
import PrivateRoute from "./routes/PrivateRoute";
import ProductList from "./pages/ProductList";
import Cart from "./pages/Cart";
import ProductDetailPage from "./pages/ProductDetailPage";
import Layout from "./components/Product/Layout";
import SearchResults from "./pages/SearchResults";
import CheckOut from "./pages/CheckOut";
import CheckOutResultPage from "./pages/CheckOutResultPage";
import Home from "./pages/Home";
import Sessions from "./pages/Sessions";
import NotFound from "./pages/NotFound";
import Orders from "./pages/Orders";
import OrderDetail from "./pages/OrderDetail";
import Wishlist from "./pages/Wishlist";
import Account from "./pages/Account";
import CoachAI from "./pages/CoachAI";

function App() {
    return (
        <BrowserRouter>
            <Routes>
                <Route path="/login" element={<Login />} />
                <Route path="/register" element={<Register />} />

                {/* Everything else needs a signed-in user and shares the navbar/footer. */}
                <Route element={<PrivateRoute><Layout /></PrivateRoute>}>
                    <Route path="/" element={<Home />} />
                    <Route path="/products" element={<ProductList />} />
                    <Route path="/product/:id" element={<ProductDetailPage />} />
                    <Route path="/cart" element={<Cart />} />
                    <Route path="/search" element={<SearchResults />} />
                    <Route path="/checkout" element={<CheckOut />} />
                    <Route path="/account" element={<Account />} />
                    <Route path="/account/sessions" element={<Sessions />} />
                    <Route path="/orders" element={<Orders />} />
                    <Route path="/orders/:id" element={<OrderDetail />} />
                    <Route path="/wishlist" element={<Wishlist />} />
                    <Route path="/coach-ai" element={<CoachAI />} />
                    <Route path="/success" element={<CheckOutResultPage success />} />
                    <Route path="/cancel" element={<CheckOutResultPage success={false} />} />
                    <Route path="*" element={<NotFound />} />
                </Route>
            </Routes>
        </BrowserRouter>
    );
}

export default App;
