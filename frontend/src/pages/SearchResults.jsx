import { useSearchParams } from "react-router-dom";
import ProductList from "./ProductList";

function SearchResults() {
    const [params] = useSearchParams();
    const query = (params.get("q") || "").trim();
    // key resets pagination when the query changes
    return <ProductList key={query} search={query} />;
}

export default SearchResults;
