import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;

import graphql.schema.DataFetchingEnvironment;
import org.dataloader.DataLoader;
import org.dataloader.DataLoaderRegistry;
import org.dataloader.BatchLoader;

import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.function.Function;

// Main Spring Boot Application
// This is the entry point for the Spring Boot application.
@SpringBootApplication
public class ProductServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ProductServiceApplication.class, args);
    }
}

// JPA Entity for Product
// Represents a product in the database.
@Entity
class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String description;
    private Double price;
    // Storing manufacturerId directly to facilitate DataLoader usage
    private Long manufacturerId;

    // Default constructor required by JPA
    public Product() {}

    // Constructor for creating new Product instances
    public Product(String name, String description, Double price, Long manufacturerId) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.manufacturerId = manufacturerId;
    }

    // Getters and Setters for all fields
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Double getPrice() { return price; }
    public void setPrice(Double price) { this.price = price; }
    public Long getManufacturerId() { return manufacturerId; }
    public void setManufacturerId(Long manufacturerId) { this.manufacturerId = manufacturerId; }
}

// JPA Entity for Manufacturer
// Represents a manufacturer in the database.
@Entity
class Manufacturer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;

    // Default constructor required by JPA
    public Manufacturer() {}

    // Constructor for creating new Manufacturer instances
    public Manufacturer(String name) {
        this.name = name;
    }

    // Getters and Setters for all fields
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}

// Spring Data JPA Repository for Product
// Provides standard CRUD operations for Product entities.
@Repository
interface ProductRepository extends JpaRepository<Product, Long> {}

// Spring Data JPA Repository for Manufacturer
// Provides standard CRUD operations for Manufacturer entities.
@Repository
interface ManufacturerRepository extends JpaRepository<Manufacturer, Long> {}

// Service Layer for Product and Manufacturer operations
// Encapsulates business logic and interacts with repositories.
@Service
class ProductService {
    private final ProductRepository productRepository;
    private final ManufacturerRepository manufacturerRepository;

    public ProductService(ProductRepository productRepository, ManufacturerRepository manufacturerRepository) {
        this.productRepository = productRepository;
        this.manufacturerRepository = manufacturerRepository;
    }

    // Retrieves all products.
    public List<Product> findAllProducts() {
        return productRepository.findAll();
    }

    // Retrieves a product by its ID.
    public Optional<Product> findProductById(Long id) {
        return productRepository.findById(id);
    }

    // Creates a new product.
    public Product createProduct(String name, String description, Double price, Long manufacturerId) {
        Product product = new Product(name, description, price, manufacturerId);
        return productRepository.save(product);
    }

    // Updates an existing product.
    public Product updateProduct(Long id, String name, String description, Double price, Long manufacturerId) {
        return productRepository.findById(id).map(existingProduct -> {
            if (name != null) existingProduct.setName(name);
            if (description != null) existingProduct.setDescription(description);
            if (price != null) existingProduct.setPrice(price);
            existingProduct.setManufacturerId(manufacturerId); // Set manufacturerId, can be null
            return productRepository.save(existingProduct);
        }).orElse(null); // Returns null if product not found, consider throwing an exception
    }

    // Deletes a product by its ID.
    public boolean deleteProduct(Long id) {
        if (productRepository.existsById(id)) {
            productRepository.deleteById(id);
            return true;
        }
        return false;
    }

    // Retrieves a list of manufacturers by their IDs.
    // This method is crucial for the DataLoader's batching capability.
    public List<Manufacturer> findManufacturersByIds(List<Long> ids) {
        return manufacturerRepository.findAllById(ids);
    }

    // Retrieves all manufacturers.
    public List<Manufacturer> findAllManufacturers() {
        return manufacturerRepository.findAll();
    }

    // Retrieves a manufacturer by its ID.
    public Optional<Manufacturer> findManufacturerById(Long id) {
        return manufacturerRepository.findById(id);
    }

    // Creates a new manufacturer.
    public Manufacturer createManufacturer(String name) {
        return manufacturerRepository.save(new Manufacturer(name));
    }
}

// GraphQL Controller
// Handles incoming GraphQL queries and mutations.
@Controller
class ProductGraphQLController {

    private final ProductService productService;

    public ProductGraphQLController(ProductService productService) {
        this.productService = productService;
    }

    // GraphQL Query: Fetches all products.
    @QueryMapping
    public List<Product> allProducts() {
        return productService.findAllProducts();
    }

    // GraphQL Query: Fetches a product by its ID.
    @QueryMapping
    public Product productById(@Argument Long id) {
        return productService.findProductById(id).orElse(null);
    }

    // GraphQL Query: Fetches all manufacturers.
    @QueryMapping
    public List<Manufacturer> allManufacturers() {
        return productService.findAllManufacturers();
    }

    // GraphQL Query: Fetches a manufacturer by its ID.
    @QueryMapping
    public Manufacturer manufacturerById(@Argument Long id) {
        return productService.findManufacturerById(id).orElse(null);
    }

    // GraphQL Mutation: Creates a new product.
    @MutationMapping
    public Product createProduct(@Argument ProductInput input) {
        return productService.createProduct(input.name, input.description, input.price, input.manufacturerId);
    }

    // GraphQL Mutation: Updates an existing product.
    @MutationMapping
    public Product updateProduct(@Argument UpdateProductInput input) {
        return productService.updateProduct(input.id, input.name, input.description, input.price, input.manufacturerId);
    }

    // GraphQL Mutation: Deletes a product by its ID.
    @MutationMapping
    public Boolean deleteProduct(@Argument Long id) {
        return productService.deleteProduct(id);
    }

    // GraphQL Mutation: Creates a new manufacturer.
    @MutationMapping
    public Manufacturer createManufacturer(@Argument ManufacturerInput input) {
        return productService.createManufacturer(input.name);
    }

    // Schema Mapping for the 'manufacturer' field within the 'Product' type.
    // This uses DataLoader to efficiently fetch manufacturer data, avoiding N+1 problems.
    @SchemaMapping
    public CompletableFuture<Manufacturer> manufacturer(Product product, DataLoaderRegistry dataLoaderRegistry) {
        if (product.getManufacturerId() == null) {
            return CompletableFuture.completedFuture(null);
        }
        // Retrieve the DataLoader for manufacturers and load the associated manufacturer.
        DataLoader<Long, Manufacturer> manufacturerDataLoader = dataLoaderRegistry.getDataLoader("manufacturerDataLoader");
        return manufacturerDataLoader.load(product.getManufacturerId());
    }

    // Input DTO for creating a product via GraphQL mutation.
    static class ProductInput {
        private String name;
        private String description;
        private Double price;
        private Long manufacturerId;

        // Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public Double getPrice() { return price; }
        public void setPrice(Double price) { this.price = price; }
        public Long getManufacturerId() { return manufacturerId; }
        public void setManufacturerId(Long manufacturerId) { this.manufacturerId = manufacturerId; }
    }

    // Input DTO for updating a product via GraphQL mutation.
    static class UpdateProductInput {
        private Long id;
        private String name;
        private String description;
        private Double price;
        private Long manufacturerId;

        // Getters and Setters
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public Double getPrice() { return price; }
        public void setPrice(Double price) { this.price = price; }
        public Long getManufacturerId() { return manufacturerId; }
        public void setManufacturerId(Long manufacturerId) { this.manufacturerId = manufacturerId; }
    }

    // Input DTO for creating a manufacturer via GraphQL mutation.
    static class ManufacturerInput {
        private String name;

        // Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}

// DataLoader Configuration
// Configures the DataLoaderRegistry which manages DataLoaders for batching.
@Configuration
class DataLoaderRegistryFactory {

    private final ProductService productService;

    public DataLoaderRegistryFactory(ProductService productService) {
        this.productService = productService;
    }

    // Provides the DataLoaderRegistry bean to Spring's application context.
    @Bean
    public DataLoaderRegistry dataLoaderRegistry() {
        DataLoaderRegistry registry = new DataLoaderRegistry();
        // Register the DataLoader for Manufacturers under the name "manufacturerDataLoader".
        registry.register("manufacturerDataLoader", createManufacturerDataLoader());
        return registry;
    }

    // Creates and configures the BatchLoader for Manufacturers.
    // This BatchLoader will be responsible for fetching multiple manufacturers in a single call.
    private DataLoader<Long, Manufacturer> createManufacturerDataLoader() {
        BatchLoader<Long, Manufacturer> manufacturerBatchLoader = manufacturerIds ->
                CompletableFuture.supplyAsync(() -> {
                    // Fetch all requested manufacturers in a single database call
                    List<Manufacturer> manufacturers = productService.findManufacturersByIds(new ArrayList<>(manufacturerIds));
                    // Create a map for efficient lookup of manufacturers by their ID
                    Map<Long, Manufacturer> manufacturerMap = manufacturers.stream()
                            .collect(Collectors.toMap(Manufacturer::getId, Function.identity()));
                    // Return manufacturers in the same order as the requested IDs
                    return manufacturerIds.stream()
                            .map(manufacturerMap::get)
                            .collect(Collectors.toList());
                });
        return DataLoader.newDataLoader(manufacturerBatchLoader);
    }
}

// GraphQL Schema Definition Configuration
// Provides the GraphQL schema definition to Spring GraphQL.
@Configuration
class GraphQLSchemaConfig {
    // The GraphQL Schema Definition Language (SDL) as a String.
    // In a real-world application, this would typically be in a .graphqls file.
    private static final String SCHEMA_DEFINITION = """
        type Product {
            id: ID!
            name: String!
            description: String
            price: Float!
            manufacturer: Manufacturer
        }

        type Manufacturer {
            id: ID!
            name: String!
        }

        type Query {
            allProducts: [Product!]!
            productById(id: ID!): Product
            allManufacturers: [Manufacturer!]!
            manufacturerById(id: ID!): Manufacturer
        }

        input ProductInput {
            name: String!
            description: String
            price: Float!
            manufacturerId: ID
        }

        input UpdateProductInput {
            id: ID!
            name: String
            description: String
            price: Float
            manufacturerId: ID
        }

        input ManufacturerInput {
            name: String!
        }

        type Mutation {
            createProduct(input: ProductInput!): Product!
            updateProduct(input: UpdateProductInput!): Product
            deleteProduct(id: ID!): Boolean!
            createManufacturer(input: ManufacturerInput!): Manufacturer!
        }
    """;

    // Customizes the GraphQLSource.Builder to include the schema definition.
    @Bean
    public org.springframework.graphql.execution.GraphQlSource.BuilderCustomizer schemaBuilderCustomizer() {
        return builder -> builder.schemaResources(resource -> resource.add(new org.springframework.core.io.ByteArrayResource(SCHEMA_DEFINITION.getBytes())));
    }
}