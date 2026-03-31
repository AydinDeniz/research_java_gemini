import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

// --- User Domain Object ---
enum UserRole {
    CUSTOMER,
    ADMIN
}

class User {
    private String id;
    private String username;
    private String passwordHash; // In a real system, this would be a proper hash
    private UserRole role;

    public User(String username, String passwordHash, UserRole role) {
        this.id = UUID.randomUUID().toString();
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public UserRole getRole() { return role; }

    // For simplicity, setters are omitted or package-private for controlled updates
    void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    void setRole(UserRole role) { this.role = role; }

    @Override
    public String toString() {
        return "User{" +
               "id='" + id + '\'' +
               ", username='" + username + '\'' +
               ", role=" + role +
               '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- Product Domain Object ---
class Product {
    private String id;
    private String name;
    private String description;
    private BigDecimal price;
    private int stock;

    public Product(String name, String description, BigDecimal price, int stock) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.description = description;
        this.price = price;
        this.stock = stock;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }

    // For simplicity, setters are omitted or package-private for controlled updates
    void setName(String name) { this.name = name; }
    void setDescription(String description) { this.description = description; }
    void setPrice(BigDecimal price) { this.price = price; }
    void setStock(int stock) { this.stock = stock; }

    @Override
    public String toString() {
        return "Product{" +
               "id='" + id + '\'' +
               ", name='" + name + '\'' +
               ", price=" + price +
               ", stock=" + stock +
               '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Product product = (Product) o;
        return Objects.equals(id, product.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- Order Item Domain Object ---
class OrderItem {
    private String productId;
    private String productName; // Snapshot of product name at time of order
    private BigDecimal priceAtOrder; // Snapshot of price at time of order
    private int quantity;

    public OrderItem(String productId, String productName, BigDecimal priceAtOrder, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.priceAtOrder = priceAtOrder;
        this.quantity = quantity;
    }

    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public BigDecimal getPriceAtOrder() { return priceAtOrder; }
    public int getQuantity() { return quantity; }

    @Override
    public String toString() {
        return "OrderItem{" +
               "productId='" + productId + '\'' +
               ", productName='" + productName + '\'' +
               ", priceAtOrder=" + priceAtOrder +
               ", quantity=" + quantity +
               '}';
    }
}

// --- Order Domain Object ---
enum OrderStatus {
    PENDING,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED
}

class Order {
    private String id;
    private String userId;
    private List<OrderItem> items;
    private BigDecimal totalAmount;
    private OrderStatus status;
    private LocalDateTime orderDate;

    public Order(String userId, List<OrderItem> items, BigDecimal totalAmount) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.items = new ArrayList<>(items); // Defensive copy
        this.totalAmount = totalAmount;
        this.status = OrderStatus.PENDING;
        this.orderDate = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(items); } // Immutable view
    public BigDecimal getTotalAmount() { return totalAmount; }
    public OrderStatus getStatus() { return status; }
    public LocalDateTime getOrderDate() { return orderDate; }

    // For simplicity, setters are omitted or package-private for controlled updates
    void setStatus(OrderStatus status) { this.status = status; }

    @Override
    public String toString() {
        return "Order{" +
               "id='" + id + '\'' +
               ", userId='" + userId + '\'' +
               ", totalAmount=" + totalAmount +
               ", status=" + status +
               ", orderDate=" + orderDate +
               ", items=" + items +
               '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Order order = (Order) o;
        return Objects.equals(id, order.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
// --- Custom Exceptions ---
class AuthenticationException extends RuntimeException {
    public AuthenticationException(String message) { super(message); }
}

class AuthorizationException extends RuntimeException {
    public AuthorizationException(String message) { super(message); }
}

class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }
}

class InvalidInputException extends RuntimeException {
    public InvalidInputException(String message) { super(message); }
}

class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(String message) { super(message); }
}
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// --- Generic Repository Interface ---
interface Repository<T, ID> {
    Optional<T> findById(ID id);
    Collection<T> findAll();
    T save(T entity); // Creates or updates
    void deleteById(ID id);
}

// --- User Repository ---
interface UserRepository extends Repository<User, String> {
    Optional<User> findByUsername(String username);
}

class InMemoryUserRepository implements UserRepository {
    private final Map<String, User> users = new ConcurrentHashMap<>(); // Use ConcurrentHashMap for thread safety

    @Override
    public Optional<User> findById(String id) {
        return Optional.ofNullable(users.get(id));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return users.values().stream()
                    .filter(u -> u.getUsername().equals(username))
                    .findFirst();
    }

    @Override
    public Collection<User> findAll() {
        return users.values();
    }

    @Override
    public User save(User user) {
        // In a real DB, this would handle inserts and updates.
        // For in-memory, we just put it. If ID exists, it's an update.
        users.put(user.getId(), user);
        return user;
    }

    @Override
    public void deleteById(String id) {
        users.remove(id);
    }
}

// --- Product Repository ---
interface ProductRepository extends Repository<Product, String> {
    // Specific methods for product management if needed
}

class InMemoryProductRepository implements ProductRepository {
    private final Map<String, Product> products = new ConcurrentHashMap<>();

    @Override
    public Optional<Product> findById(String id) {
        return Optional.ofNullable(products.get(id));
    }

    @Override
    public Collection<Product> findAll() {
        return products.values();
    }

    @Override
    public Product save(Product product) {
        products.put(product.getId(), product);
        return product;
    }

    @Override
    public void deleteById(String id) {
        products.remove(id);
    }
}

// --- Order Repository ---
interface OrderRepository extends Repository<Order, String> {
    List<Order> findByUserId(String userId);
}

class InMemoryOrderRepository implements OrderRepository {
    private final Map<String, Order> orders = new ConcurrentHashMap<>();

    @Override
    public Optional<Order> findById(String id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public Collection<Order> findAll() {
        return orders.values();
    }

    @Override
    public List<Order> findByUserId(String userId) {
        return orders.values().stream()
                     .filter(order -> order.getUserId().equals(userId))
                     .collect(java.util.Collections.toList());
    }

    @Override
    public Order save(Order order) {
        orders.put(order.getId(), order);
        return order;
    }

    @Override
    public void deleteById(String id) {
        orders.remove(id);
    }
}
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

// --- Authentication Service ---
class AuthService {
    private static final Logger LOGGER = Logger.getLogger(AuthService.class.getName());
    private final UserRepository userRepository;
    private final Map<String, User> loggedInUsers = new ConcurrentHashMap<>(); // Simulate active sessions

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User login(String username, String password) {
        LOGGER.log(Level.INFO, "Attempting login for user: {0}", username);
        Optional<User> userOptional = userRepository.findByUsername(username);

        if (userOptional.isEmpty()) {
            LOGGER.log(Level.WARNING, "Login failed: User {0} not found.", username);
            throw new AuthenticationException("Invalid username or password.");
        }

        User user = userOptional.get();
        // In a real system, use a strong password hashing library (e.g., BCrypt)
        if (!user.getPasswordHash().equals(password)) {
            LOGGER.log(Level.WARNING, "Login failed: Incorrect password for user {0}.", username);
            throw new AuthenticationException("Invalid username or password.");
        }

        loggedInUsers.put(user.getId(), user); // Mark as logged in
        LOGGER.log(Level.INFO, "User {0} logged in successfully.", username);
        return user;
    }

    public void logout(String userId) {
        loggedInUsers.remove(userId);
        LOGGER.log(Level.INFO, "User {0} logged out.", userId);
    }

    public User getLoggedInUser(String userId) {
        return loggedInUsers.get(userId);
    }

    public boolean isLoggedIn(String userId) {
        return loggedInUsers.containsKey(userId);
    }

    public void checkAdminAccess(String userId) {
        User user = getLoggedInUser(userId);
        if (user == null || user.getRole() != UserRole.ADMIN) {
            throw new AuthorizationException("Access denied: Admin privileges required.");
        }
    }

    public void checkCustomerAccess(String userId) {
        User user = getLoggedInUser(userId);
        if (user == null || user.getRole() != UserRole.CUSTOMER) {
            throw new AuthorizationException("Access denied: Customer privileges required.");
        }
    }
}

// --- User Management Service ---
class UserService {
    private static final Logger LOGGER = Logger.getLogger(UserService.class.getName());
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User registerUser(String username, String password, UserRole role) {
        LOGGER.log(Level.INFO, "Registering new user: {0} with role {1}", new Object[]{username, role});
        if (userRepository.findByUsername(username).isPresent()) {
            LOGGER.log(Level.WARNING, "Registration failed: Username {0} already exists.", username);
            throw new InvalidInputException("Username already exists.");
        }
        // In a real system, hash the password before storing
        User newUser = new User(username, password, role);
        userRepository.save(newUser);
        LOGGER.log(Level.INFO, "User {0} registered successfully.", username);
        return newUser;
    }

    public Optional<User> getUserById(String userId) {
        return userRepository.findById(userId);
    }

    public List<User> getAllUsers(String requestingUserId, AuthService authService) {
        authService.checkAdminAccess(requestingUserId);
        return new ArrayList<>(userRepository.findAll());
    }

    public void updateUserRole(String requestingUserId, String targetUserId, UserRole newRole, AuthService authService) {
        authService.checkAdminAccess(requestingUserId);
        User targetUser = userRepository.findById(targetUserId)
                                        .orElseThrow(() -> new NotFoundException("User not found: " + targetUserId));
        targetUser.setRole(newRole);
        userRepository.save(targetUser);
        LOGGER.log(Level.INFO, "User {0} role updated to {1} by admin {2}.", new Object[]{targetUserId, newRole, requestingUserId});
    }
}

// --- Product Management Service ---
class ProductService {
    private static final Logger LOGGER = Logger.getLogger(ProductService.class.getName());
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public Product addProduct(String requestingUserId, String name, String description, BigDecimal price, int stock, AuthService authService) {
        authService.checkAdminAccess(requestingUserId);
        if (price.compareTo(BigDecimal.ZERO) <= 0 || stock < 0) {
            throw new InvalidInputException("Price must be positive and stock non-negative.");
        }
        Product product = new Product(name, description, price, stock);
        productRepository.save(product);
        LOGGER.log(Level.INFO, "Product '{0}' added by admin {1}.", new Object[]{name, requestingUserId});
        return product;
    }

    public Optional<Product> getProductById(String productId) {
        return productRepository.findById(productId);
    }

    public List<Product> getAllProducts() {
        return new ArrayList<>(productRepository.findAll());
    }

    public Product updateProduct(String requestingUserId, String productId, String name, String description, BigDecimal price, int stock, AuthService authService) {
        authService.checkAdminAccess(requestingUserId);
        Product product = productRepository.findById(productId)
                                           .orElseThrow(() -> new NotFoundException("Product not found: " + productId));

        if (price.compareTo(BigDecimal.ZERO) <= 0 || stock < 0) {
            throw new InvalidInputException("Price must be positive and stock non-negative.");
        }

        product.setName(name);
        product.setDescription(description);
        product.setPrice(price);
        product.setStock(stock);
        productRepository.save(product);
        LOGGER.log(Level.INFO, "Product '{0}' updated by admin {1}.", new Object[]{product.getName(), requestingUserId});
        return product;
    }

    public void deleteProduct(String requestingUserId, String productId, AuthService authService) {
        authService.checkAdminAccess(requestingUserId);
        if (productRepository.findById(productId).isEmpty()) {
            throw new NotFoundException("Product not found: " + productId);
        }
        productRepository.deleteById(productId);
        LOGGER.log(Level.INFO, "Product {0} deleted by admin {1}.", new Object[]{productId, requestingUserId});
    }

    /**
     * Atomically decrements product stock.
     * @param productId The ID of the product.
     * @param quantity The quantity to decrement.
     * @return The updated product.
     * @throws InsufficientStockException if stock is too low.
     * @throws NotFoundException if product does not exist.
     */
    public synchronized Product decrementStock(String productId, int quantity) { // Synchronized for basic concurrency control
        Product product = productRepository.findById(productId)
                                           .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        if (product.getStock() < quantity) {
            throw new InsufficientStockException("Insufficient stock for product " + product.getName() + ". Available: " + product.getStock() + ", Requested: " + quantity);
        }
        product.setStock(product.getStock() - quantity);
        productRepository.save(product); // Persist the change
        LOGGER.log(Level.INFO, "Stock for product '{0}' decremented by {1}. New stock: {2}", new Object[]{product.getName(), quantity, product.getStock()});
        return product;
    }

    /**
     * Atomically increments product stock.
     */
    public synchronized Product incrementStock(String productId, int quantity) { // Synchronized for basic concurrency control
        Product product = productRepository.findById(productId)
                                           .orElseThrow(() -> new NotFoundException("Product not found: " + productId));
        product.setStock(product.getStock() + quantity);
        productRepository.save(product);
        LOGGER.log(Level.INFO, "Stock for product '{0}' incremented by {1}. New stock: {2}", new Object[]{product.getName(), quantity, product.getStock()});
        return product;
    }
}

// --- Order Processing Service ---
class OrderService {
    private static final Logger LOGGER = Logger.getLogger(OrderService.class.getName());
    private final OrderRepository orderRepository;
    private final ProductService productService; // Dependency on ProductService to manage stock

    public OrderService(OrderRepository orderRepository, ProductService productService) {
        this.orderRepository = orderRepository;
        this.productService = productService;
    }

    public Order createOrder(String userId, Map<String, Integer> productQuantities, AuthService authService) {
        authService.checkCustomerAccess(userId); // Only customers can create orders

        List<OrderItem> orderItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        // Validate products and check/decrement stock
        for (Map.Entry<String, Integer> entry : productQuantities.entrySet()) {
            String productId = entry.getKey();
            Integer quantity = entry.getValue();

            if (quantity <= 0) {
                throw new InvalidInputException("Quantity for product " + productId + " must be positive.");
            }

            Product product = productService.getProductById(productId)
                                            .orElseThrow(() -> new NotFoundException("Product not found: " + productId));

            // Decrement stock in a transactional manner (simulated with synchronized)
            // In a real system, this would be part of a distributed transaction or Saga pattern
            productService.decrementStock(productId, quantity); // This method is synchronized

            OrderItem item = new OrderItem(product.getId(), product.getName(), product.getPrice(), quantity);
            orderItems.add(item);
            totalAmount = totalAmount.add(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
        }

        Order order = new Order(userId, orderItems, totalAmount);
        orderRepository.save(order);
        LOGGER.log(Level.INFO, "Order {0} created for user {1}. Total: {2}", new Object[]{order.getId(), userId, totalAmount});
        return order;
    }

    public Optional<Order> getOrderById(String orderId) {
        return orderRepository.findById(orderId);
    }

    public List<Order> getOrdersByUserId(String userId, AuthService authService) {
        // A user can only view their own orders
        if (!authService.isLoggedIn(userId)) {
             throw new AuthorizationException("Access denied: User not logged in.");
        }
        return orderRepository.findByUserId(userId);
    }

    public List<Order> getAllOrders(String requestingUserId, AuthService authService) {
        authService.checkAdminAccess(requestingUserId); // Only admins can view all orders
        return new ArrayList<>(orderRepository.findAll());
    }

    public Order updateOrderStatus(String requestingUserId, String orderId, OrderStatus newStatus, AuthService authService) {
        authService.checkAdminAccess(requestingUserId); // Only admins can update order status
        Order order = orderRepository.findById(orderId)
                                     .orElseThrow(() -> new NotFoundException("Order not found: " + orderId));

        // Basic state transition validation (can be more complex)
        if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidInputException("Cannot change status of a delivered or cancelled order.");
        }

        // If cancelling, restock items (simple rollback)
        if (newStatus == OrderStatus.CANCELLED && order.getStatus() != OrderStatus.CANCELLED) {
            for (OrderItem item : order.getItems()) {
                productService.incrementStock(item.getProductId(), item.getQuantity());
            }
            LOGGER.log(Level.INFO, "Order {0} cancelled, items restocked.", orderId);
        }

        order.setStatus(newStatus);
        orderRepository.save(order);
        LOGGER.log(Level.INFO, "Order {0} status updated to {1} by admin {2}.", new Object[]{orderId, newStatus, requestingUserId});
        return order;
    }
}
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.logging.ConsoleHandler;
import java.util.logging.Level;
import java.util.logging.Logger;

// --- Main E-Commerce Application ---
public class ECommerceApp {

    private static final Logger LOGGER = Logger.getLogger(ECommerceApp.class.getName());

    private final AuthService authService;
    private final UserService userService;
    private final ProductService productService;
    private final OrderService orderService;

    private String currentUserId = null; // Represents the ID of the currently logged-in user

    public ECommerceApp(AuthService authService, UserService userService, ProductService productService, OrderService orderService) {
        this.authService = authService;
        this.userService = userService;
        this.productService = productService;
        this.orderService = orderService;
    }

    public static void main(String[] args) {
        // Configure logging for better visibility
        Logger rootLogger = Logger.getLogger("");
        rootLogger.setLevel(Level.INFO);
        ConsoleHandler handler = new ConsoleHandler();
        handler.setLevel(Level.INFO);
        rootLogger.addHandler(handler);
        rootLogger.setUseParentHandlers(false); // Prevent duplicate console output

        // --- Initialize Repositories ---
        UserRepository userRepository = new InMemoryUserRepository();
        ProductRepository productRepository = new InMemoryProductRepository();
        OrderRepository orderRepository = new InMemoryOrderRepository();

        // --- Initialize Services with Dependencies (Manual Dependency Injection) ---
        AuthService authService = new AuthService(userRepository);
        UserService userService = new UserService(userRepository);
        ProductService productService = new ProductService(productRepository);
        OrderService orderService = new OrderService(orderRepository, productService); // OrderService depends on ProductService

        // --- Create Application Instance ---
        ECommerceApp app = new ECommerceApp(authService, userService, productService, orderService);

        // --- Setup initial data ---
        app.setupInitialData();

        // --- Start CLI ---
        app.startCli();
    }

    private void setupInitialData() {
        System.out.println("Setting up initial data...");
        try {
            // Register Admin
            userService.registerUser("admin", "adminpass", UserRole.ADMIN);
            // Register Customer
            userService.registerUser("customer1", "custpass", UserRole.CUSTOMER);
            userService.registerUser("customer2", "custpass", UserRole.CUSTOMER);

            // Login as admin to add products
            User adminUser = authService.login("admin", "adminpass");
            currentUserId = adminUser.getId();

            productService.addProduct(currentUserId, "Laptop Pro", "High-performance laptop", new BigDecimal("1200.00"), 10);
            productService.addProduct(currentUserId, "Mechanical Keyboard", "RGB gaming keyboard", new BigDecimal("150.00"), 25);
            productService.addProduct(currentUserId, "Wireless Mouse", "Ergonomic mouse", new BigDecimal("50.00"), 50);
            productService.addProduct(currentUserId, "Monitor 27-inch", "QHD IPS monitor", new BigDecimal("300.00"), 15);

            authService.logout(currentUserId);
            currentUserId = null; // Clear current user after setup
            System.out.println("Initial data setup complete.");
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Error during initial data setup: {0}", e.getMessage());
        }
    }

    private void startCli() {
        Scanner scanner = new Scanner(System.in);
        System.out.println("\n--- Welcome to the E-Commerce System CLI ---");
        printHelp();

        while (true) {
            String prompt = (currentUserId != null && authService.isLoggedIn(currentUserId))
                            ? authService.getLoggedInUser(currentUserId).getUsername() + "@ecom> "
                            : "guest@ecom> ";
            System.out.print(prompt);
            String commandLine = scanner.nextLine().trim();

            if (commandLine.equalsIgnoreCase("exit")) {
                if (currentUserId != null) {
                    authService.logout(currentUserId);
                }
                System.out.println("Exiting E-Commerce System. Goodbye!");
                break;
            }

            try {
                executeCommand(commandLine);
            } catch (AuthenticationException | AuthorizationException | NotFoundException |
                     InvalidInputException | InsufficientStockException e) {
                System.err.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "An unexpected error occurred: {0}", e.getMessage());
                System.err.println("An unexpected error occurred. Please try again.");
            }
        }
        scanner.close();
    }

    private void executeCommand(String commandLine) {
        String[] parts = commandLine.split("\\s+", 2);
        String command = parts[0].toLowerCase();
        String args = parts.length > 1 ? parts[1] : "";

        switch (command) {
            case "help":
                printHelp();
                break;
            case "register":
                handleRegister(args);
                break;
            case "login":
                handleLogin(args);
                break;
            case "logout":
                handleLogout();
                break;
            case "whoami":
                handleWhoami();
                break;
            case "products":
                handleListProducts();
                break;
            case "addproduct":
                handleAddProduct(args);
                break;
            case "updateproduct":
                handleUpdateProduct(args);
                break;
            case "deleteproduct":
                handleDeleteProduct(args);
                break;
            case "buy":
                handleBuyProduct(args);
                break;
            case "myorders":
                handleListMyOrders();
                break;
            case "allorders":
                handleListAllOrders();
                break;
            case "updateorderstatus":
                handleUpdateOrderStatus(args);
                break;
            case "users":
                handleListUsers();
                break;
            case "updateuserrole":
                handleUpdateUserRole(args);
                break;
            default:
                System.out.println("Unknown command: " + command + ". Type 'help' for available commands.");
                break;
        }
    }

    private void printHelp() {
        System.out.println("\n--- Commands ---");
        System.out.println("help                                - Show this help message");
        System.out.println("register <username> <password> <role> - Register a new user (role: CUSTOMER/ADMIN)");
        System.out.println("login <username> <password>         - Log in to the system");
        System.out.println("logout                              - Log out current user");
        System.out.println("whoami                              - Show current logged-in user");
        System.out.println("products                            - List all available products");
        System.out.println("addproduct <name> <desc> <price> <stock> - (Admin) Add a new product");
        System.out.println("updateproduct <id> <name> <desc> <price> <stock> - (Admin) Update product details");
        System.out.println("deleteproduct <id>                  - (Admin) Delete a product");
        System.out.println("buy <product_id> <quantity>         - (Customer) Buy a product");
        System.out.println("myorders                            - (Customer) List your orders");
        System.out.println("allorders                           - (Admin) List all orders in the system");
        System.out.println("updateorderstatus <order_id> <status> - (Admin) Update order status (PENDING, PROCESSING, SHIPPED, DELIVERED, CANCELLED)");
        System.out.println("users                               - (Admin) List all users");
        System.out.println("updateuserrole <user_id> <role>     - (Admin) Update a user's role");
        System.out.println("exit                                - Exit the application");
        System.out.println("----------------\n");
    }

    private void handleRegister(String args) {
        String[] p = args.split("\\s+", 3);
        if (p.length == 3) {
            UserRole role = UserRole.valueOf(p[2].toUpperCase());
            userService.registerUser(p[0], p[1], role);
            System.out.println("User '" + p[0] + "' registered successfully.");
        } else {
            System.out.println("Usage: register <username> <password> <role>");
        }
    }

    private void handleLogin(String args) {
        String[] p = args.split("\\s+", 2);
        if (p.length == 2) {
            User user = authService.login(p[0], p[1]);
            currentUserId = user.getId();
            System.out.println("Logged in as " + user.getUsername() + " (" + user.getRole() + ").");
        } else {
            System.out.println("Usage: login <username> <password>");
        }
    }

    private void handleLogout() {
        if (currentUserId != null) {
            authService.logout(currentUserId);
            System.out.println("Logged out.");
            currentUserId = null;
        } else {
            System.out.println("No user is currently logged in.");
        }
    }

    private void handleWhoami() {
        if (currentUserId != null) {
            User user = authService.getLoggedInUser(currentUserId);
            System.out.println("You are logged in as: " + user.getUsername() + " (Role: " + user.getRole() + ")");
        } else {
            System.out.println("You are not logged in.");
        }
    }

    private void handleListProducts() {
        System.out.println("\n--- Available Products ---");
        productService.getAllProducts().forEach(p ->
                System.out.printf("ID: %s | Name: %-20s | Price: %-8.2f | Stock: %d%n",
                        p.getId().substring(0, 8), p.getName(), p.getPrice(), p.getStock()));
        System.out.println("--------------------------");
    }

    private void handleAddProduct(String args) {
        String[] p = args.split("\\s+", 4);
        if (p.length == 4) {
            productService.addProduct(currentUserId, p[0], p[1], new BigDecimal(p[2]), Integer.parseInt(p[3]));
            System.out.println("Product added successfully.");
        } else {
            System.out.println("Usage: addproduct <name> <description> <price> <stock>");
        }
    }

    private void handleUpdateProduct(String args) {
        String[] p = args.split("\\s+", 5);
        if (p.length == 5) {
            productService.updateProduct(currentUserId, p[0], p[1], p[2], new BigDecimal(p[3]), Integer.parseInt(p[4]));
            System.out.println("Product updated successfully.");
        } else {
            System.out.println("Usage: updateproduct <id> <name> <description> <price> <stock>");
        }
    }

    private void handleDeleteProduct(String args) {
        if (!args.isEmpty()) {
            productService.deleteProduct(currentUserId, args);
            System.out.println("Product deleted successfully.");
        } else {
            System.out.println("Usage: deleteproduct <id>");
        }
    }

    private void handleBuyProduct(String args) {
        String[] p = args.split("\\s+", 2);
        if (p.length == 2) {
            String productId = p[0];
            int quantity = Integer.parseInt(p[1]);
            Map<String, Integer> items = new HashMap<>();
            items.put(productId, quantity);
            orderService.createOrder(currentUserId, items, authService);
            System.out.println("Order placed successfully!");
        } else {
            System.out.println("Usage: buy <product_id> <quantity>");
        }
    }

    private void handleListMyOrders() {
        System.out.println("\n--- Your Orders ---");
        orderService.getOrdersByUserId(currentUserId, authService).forEach(o -> {
            System.out.printf("Order ID: %s | Total: %.2f | Status: %s | Date: %s%n",
                    o.getId().substring(0, 8), o.getTotalAmount(), o.getStatus(), o.getOrderDate());
            o.getItems().forEach(item ->
                    System.out.printf("    - %d x %s (%.2f each)%n", item.getQuantity(), item.getProductName(), item.getPriceAtOrder()));
        });
        System.out.println("-------------------");
    }

    private void handleListAllOrders() {
        System.out.println("\n--- All Orders ---");
        orderService.getAllOrders(currentUserId, authService).forEach(o ->
                System.out.printf("User ID: %s | Order ID: %s | Total: %.2f | Status: %s | Date: %s%n",
                        o.getUserId().substring(0, 8), o.getId().substring(0, 8), o.getTotalAmount(), o.getStatus(), o.getOrderDate()));
        System.out.println("------------------");
    }

    private void handleUpdateOrderStatus(String args) {
        String[] p = args.split("\\s+", 2);
        if (p.length == 2) {
            OrderStatus status = OrderStatus.valueOf(p[1].toUpperCase());
            orderService.updateOrderStatus(currentUserId, p[0], status, authService);
            System.out.println("Order status updated successfully.");
        } else {
            System.out.println("Usage: updateorderstatus <order_id> <status>");
        }
    }

    private void handleListUsers() {
        System.out.println("\n--- All Users ---");
        userService.getAllUsers(currentUserId, authService).forEach(u ->
                System.out.printf("ID: %s | Username: %-15s | Role: %s%n",
                        u.getId().substring(0, 8), u.getUsername(), u.getRole()));
        System.out.println("-----------------");
    }

    private void handleUpdateUserRole(String args) {
        String[] p = args.split("\\s+", 2);
        if (p.length == 2) {
            UserRole role = UserRole.valueOf(p[1].toUpperCase());
            userService.updateUserRole(currentUserId, p[0], role, authService);
            System.out.println("User role updated successfully.");
        } else {
            System.out.println("Usage: updateuserrole <user_id> <role>");
        }
    }
}