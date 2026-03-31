import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // 1. Define a whitelist of allowed sort columns to prevent SQL Injection
    private static final Set<String> ALLOWED_SORT_COLUMNS = Set.of("id", "name", "category", "price", "created_at");

    @GetMapping("/products")
    public SearchResponse searchProducts(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        StringBuilder sql = new StringBuilder("SELECT * FROM products WHERE 1=1");
        List<Object> params = new ArrayList<>();

        // 2. Dynamically build the WHERE clause
        if (query != null && !query.isBlank()) {
            sql.append(" AND (name LIKE ? OR description LIKE ?)");
            String searchPattern = "%" + query + "%";
            params.add(searchPattern);
            params.add(searchPattern);
        }

        if (category != null && !category.isBlank()) {
            sql.append(" AND category = ?");
            params.add(category);
        }

        // 3. Handle Sorting (Strict Whitelisting)
        // Note: ORDER BY clauses cannot be parameterized with '?', so we must validate manually.
        String sortColumn = ALLOWED_SORT_COLUMNS.contains(sortBy.toLowerCase()) ? sortBy : "id";
        String sortDir = direction.equalsIgnoreCase("desc") ? "DESC" : "ASC";
        sql.append(" ORDER BY ").append(sortColumn).append(" ").append(sortDir);

        // 4. Handle Pagination
        int offset = page * size;
        sql.append(" LIMIT ? OFFSET ?");
        params.add(size);
        params.add(offset);

        // 5. Execute and Map Results
        List<Product> results = jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new Product(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("category"),
                rs.getDouble("price")
        ), params.toArray());

        return new SearchResponse(results, page, size);
    }
}

// --- Data Models ---

class Product {
    private Long id;
    private String name;
    private String category;
    private Double price;

    public Product(Long id, String name, String category, Double price) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
    }

    // Getters
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public Double getPrice() { return price; }
}

class SearchResponse {
    private List<Product> content;
    private int page;
    private int size;

    public SearchResponse(List<Product> content, int page, int size) {
        this.content = content;
        this.page = page;
        this.size = size;
    }

    // Getters
    public List<Product> getContent() { return content; }
    public int getPage() { return page; }
    public int getSize() { return size; }
}