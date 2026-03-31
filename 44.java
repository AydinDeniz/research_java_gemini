import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.stream.Collectors;

// --- 1. Common Models & Utilities ---

/**
 * Represents a product in the catalog.
 */
class Product {
    private String id;
    private String name;
    private String description;
    private double price;
    private int stock;

    public Product(String id, String name, String description, double price, int stock) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.stock = stock;
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public double getPrice() { return price; }
    public int getStock() { return stock; }

    // Setters (for updates)
    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setPrice(double price) { this.price = price; }
    public void setStock(int stock) { this.stock = stock; }

    @Override
    public String toString() {
        return String.format("ID: %s, Name: %s, Price: $%.2f, Stock: %d", id, name, price, stock);
    }
}

/**
 * Represents a user of the platform.
 */
class User {
    private String id;
    private String username;
    private String passwordHash; // In real app, this would be hashed and salted
    private String email;

    public User(String id, String username, String passwordHash, String email) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
    }

    // Getters
    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getEmail() { return email; }

    // Setters (for profile updates)
    public void setUsername(String username) { this.username = username; }
    public void setEmail(String email) { this.email = email; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    @Override
    public String toString() {
        return String.format("ID: %s, Username: %s, Email: %s", id, username, email);
    }
}

/**
 * Represents an item in a shopping cart.
 */
class CartItem {
    private String productId;
    private int quantity;

    public CartItem(String productId, int quantity) {
        this.productId = productId;
        this.quantity = quantity;
    }

    public String getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    @Override
    public String toString() {
        return String.format("Product ID: %s, Quantity: %d", productId, quantity);
    }
}

/**
 * Represents a shopping cart belonging to a user.
 */
class Cart {
    private String userId;
    private Map<String, CartItem> items; // Product ID -> CartItem

    public Cart(String userId) {
        this.userId = userId;
        this.items = new ConcurrentHashMap<>();
    }

    public String getUserId() { return userId; }
    public Map<String, CartItem> getItems() { return Collections.unmodifiableMap(items); }

    public void addItem(String productId, int quantity) {
        items.compute(productId, (k, v) -> {
            if (v == null) {
                return new CartItem(productId, quantity);
            } else {
                v.setQuantity(v.getQuantity() + quantity);
                return v;
            }
        });
    }

    public void removeItem(String productId) {
        items.remove(productId);
    }

    public void updateItemQuantity(String productId, int quantity) {
        if (items.containsKey(productId)) {
            items.get(productId).setQuantity(quantity);
        }
    }

    public void clear() {
        items.clear();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Cart for User %s:\n", userId));
        if (items.isEmpty()) {
            sb.append("  (Empty)");
        } else {
            items.values().forEach(item -> sb.append("  ").append(item).append("\n"));
        }
        return sb.toString();
    }
}

/**
 * Represents an item within an order.
 */
class OrderItem {
    private String productId;
    private String productName;
    private double price;
    private int quantity;

    public OrderItem(String productId, String productName, double price, int quantity) {
        this.productId = productId;
        this.productName = productName;
        this.price = price;
        this.quantity = quantity;
    }

    // Getters
    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public double getPrice() { return price; }
    public int getQuantity() { return quantity; }

    @Override
    public String toString() {
        return String.format("  - Product: %s (ID: %s), Price: $%.2f, Quantity: %d, Total: $%.2f",
                productName, productId, price, quantity, price * quantity);
    }
}

/**
 * Represents an order placed by a user.
 */
class Order {
    enum OrderStatus { PENDING, PROCESSING, SHIPPED, DELIVERED, CANCELLED }

    private String id;
    private String userId;
    private LocalDateTime orderDate;
    private List<OrderItem> items;
    private double totalAmount;
    private OrderStatus status;
    private String paymentId; // Link to payment transaction

    public Order(String id, String userId, List<OrderItem> items, double totalAmount) {
        this.id = id;
        this.userId = userId;
        this.orderDate = LocalDateTime.now();
        this.items = new ArrayList<>(items);
        this.totalAmount = totalAmount;
        this.status = OrderStatus.PENDING;
    }

    // Getters
    public String getId() { return id; }
    public String getUserId() { return userId; }
    public LocalDateTime getOrderDate() { return orderDate; }
    public List<OrderItem> getItems() { return Collections.unmodifiableList(items); }
    public double getTotalAmount() { return totalAmount; }
    public OrderStatus getStatus() { return status; }
    public String getPaymentId() { return paymentId; }

    // Setters
    public void setStatus(OrderStatus status) { this.status = status; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Order ID: %s, User ID: %s, Date: %s\n",
                id, userId, orderDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        sb.append(String.format("  Status: %s, Total: $%.2f\n", status, totalAmount));
        sb.append("  Items:\n");
        items.forEach(sb::append);
        if (paymentId != null) {
            sb.append(String.format("  Payment ID: %s\n", paymentId));
        }
        return sb.toString();
    }
}

/**
 * Represents a payment transaction.
 */
class Payment {
    enum PaymentStatus { PENDING, COMPLETED, FAILED, REFUNDED }

    private String id;
    private String orderId;
    private double amount;
    private LocalDateTime transactionDate;
    private PaymentStatus status;
    private String paymentMethod; // e.g., "Credit Card", "PayPal"

    public Payment(String id, String orderId, double amount, String paymentMethod) {
        this.id = id;
        this.orderId = orderId;
        this.amount = amount;
        this.transactionDate = LocalDateTime.now();
        this.status = PaymentStatus.PENDING;
        this.paymentMethod = paymentMethod;
    }

    // Getters
    public String getId() { return id; }
    public String getOrderId() { return orderId; }
    public double getAmount() { return amount; }
    public LocalDateTime getTransactionDate() { return transactionDate; }
    public PaymentStatus getStatus() { return status; }
    public String getPaymentMethod() { return paymentMethod; }

    // Setters
    public void setStatus(PaymentStatus status) { this.status = status; }

    @Override
    public String toString() {
        return String.format("Payment ID: %s, Order ID: %s, Amount: $%.2f, Status: %s, Method: %s",
                id, orderId, amount, status, paymentMethod);
    }
}

/**
 * Represents an event published when an order is placed.
 * In a real system, this would be a message in a queue like Kafka.
 */
class OrderPlacedEvent {
    private String orderId;
    private String userId;
    private double totalAmount;
    private List<CartItem> items; // For inventory updates, etc.

    public OrderPlacedEvent(String orderId, String userId, double totalAmount, Collection<CartItem> items) {
        this.orderId = orderId;
        this.userId = userId;
        this.totalAmount = totalAmount;
        this.items = new ArrayList<>(items);
    }

    public String getOrderId() { return orderId; }
    public String getUserId() { return userId; }
    public double getTotalAmount() { return totalAmount; }
    public List<CartItem> getItems() { return Collections.unmodifiableList(items); }

    @Override
    public String toString() {
        return String.format("OrderPlacedEvent: Order ID %s, User ID %s, Total $%.2f, Items: %d",
                orderId, userId, totalAmount, items.size());
    }
}

/**
 * A simple in-memory event bus to simulate message queue behavior.
 * In a real microservices setup, this would be Kafka, RabbitMQ, etc.
 */
class EventBus {
    private final Map<Class<?>, List<Consumer<Object>>> subscribers = new ConcurrentHashMap<>();

    public <T> void subscribe(Class<T> eventType, Consumer<T> listener) {
        subscribers.computeIfAbsent(eventType, k -> new ArrayList<>())
                .add((Consumer<Object>) listener);
        System.out.println(String.format("[EventBus] Subscribed to %s", eventType.getSimpleName()));
    }

    public void publish(Object event) {
        System.out.println(String.format("[EventBus] Publishing event: %s", event.getClass().getSimpleName()));
        subscribers.getOrDefault(event.getClass(), Collections.emptyList())
                .forEach(listener -> listener.accept(event));
    }
}


// --- 2. Microservices ---

/**
 * Microservice: Product Catalog Management
 * Manages product information.
 */
class ProductCatalogService {
    private Map<String, Product> products = new ConcurrentHashMap<>();
    private AtomicLong idCounter = new AtomicLong();

    public ProductCatalogService() {
        // Seed some initial products
        addProduct(new Product(generateId(), "Siemens SIMATIC PLC", "Programmable Logic Controller for industrial automation.", 1200.00, 50));
        addProduct(new Product(generateId(), "Siemens S7-1500 CPU", "High-performance CPU for SIMATIC S7-1500 controllers.", 2500.00, 30));
        addProduct(new Product(generateId(), "Siemens SINAMICS G120", "Modular drive system for industrial applications.", 850.00, 75));
        addProduct(new Product(generateId(), "Siemens LOGO! 8", "Intelligent logic module for small automation tasks.", 150.00, 120));
        System.out.println("[ProductCatalogService] Initialized with " + products.size() + " products.");
    }

    private String generateId() {
        return "PROD-" + idCounter.incrementAndGet();
    }

    public Optional<Product> getProductById(String id) {
        return Optional.ofNullable(products.get(id));
    }

    public List<Product> getAllProducts() {
        return new ArrayList<>(products.values());
    }

    public Product addProduct(Product product) {
        products.put(product.getId(), product);
        System.out.println("[ProductCatalogService] Added product: " + product.getName());
        return product;
    }

    public Optional<Product> updateProduct(String id, String name, String description, double price, int stock) {
        return Optional.ofNullable(products.get(id)).map(product -> {
            product.setName(name);
            product.setDescription(description);
            product.setPrice(price);
            product.setStock(stock);
            System.out.println("[ProductCatalogService] Updated product: " + product.getName());
            return product;
        });
    }

    public boolean deleteProduct(String id) {
        if (products.remove(id) != null) {
            System.out.println("[ProductCatalogService] Deleted product ID: " + id);
            return true;
        }
        return false;
    }

    /**
     * Simulates updating stock after an order.
     * In a real system, this would be part of an inventory service, potentially reacting to events.
     */
    public boolean updateStock(String productId, int quantityChange) {
        return Optional.ofNullable(products.get(productId)).map(product -> {
            int newStock = product.getStock() + quantityChange;
            if (newStock < 0) {
                System.err.println("[ProductCatalogService] ERROR: Not enough stock for product " + productId);
                return false;
            }
            product.setStock(newStock);
            System.out.println("[ProductCatalogService] Updated stock for " + productId + ". New stock: " + newStock);
            return true;
        }).orElse(false);
    }
}

/**
 * Microservice: User Management and Authentication
 * Handles user registration, login, and profile.
 */
class UserService {
    private Map<String, User> users = new ConcurrentHashMap<>(); // userId -> User
    private Map<String, String> usernameToId = new ConcurrentHashMap<>(); // username -> userId
    private AtomicLong idCounter = new AtomicLong();

    public UserService() {
        // Seed some initial users
        registerUser("alice", "password123", "alice@example.com");
        registerUser("bob", "securepass", "bob@example.com");
        System.out.println("[UserService] Initialized with " + users.size() + " users.");
    }

    private String generateId() {
        return "USER-" + idCounter.incrementAndGet();
    }

    public Optional<User> registerUser(String username, String password, String email) {
        if (usernameToId.containsKey(username)) {
            System.err.println("[UserService] Registration failed: Username " + username + " already exists.");
            return Optional.empty();
        }
        String userId = generateId();
        User newUser = new User(userId, username, hashPassword(password), email);
        users.put(userId, newUser);
        usernameToId.put(username, userId);
        System.out.println("[UserService] Registered new user: " + username);
        return Optional.of(newUser);
    }

    public Optional<User> authenticateUser(String username, String password) {
        String userId = usernameToId.get(username);
        if (userId == null) {
            System.err.println("[UserService] Authentication failed: User " + username + " not found.");
            return Optional.empty();
        }
        User user = users.get(userId);
        if (user != null && user.getPasswordHash().equals(hashPassword(password))) {
            System.out.println("[UserService] User " + username + " authenticated successfully.");
            return Optional.of(user);
        }
        System.err.println("[UserService] Authentication failed: Invalid password for " + username);
        return Optional.empty();
    }

    public Optional<User> getUserById(String id) {
        return Optional.ofNullable(users.get(id));
    }

    private String hashPassword(String password) {
        // Simplified hashing for simulation. Use proper hashing (e.g., BCrypt) in production.
        return "HASH_" + password;
    }
}

/**
 * Microservice: Shopping Cart Management
 * Manages items in a user's shopping cart.
 */
class CartService {
    private Map<String, Cart> carts = new ConcurrentHashMap<>(); // userId -> Cart

    public CartService() {
        System.out.println("[CartService] Initialized.");
    }

    public Cart getCart(String userId) {
        return carts.computeIfAbsent(userId, Cart::new);
    }

    public void addItemToCart(String userId, String productId, int quantity) {
        Cart cart = getCart(userId);
        cart.addItem(productId, quantity);
        System.out.println(String.format("[CartService] User %s added %d of product %s to cart.", userId, quantity, productId));
    }

    public void removeItemFromCart(String userId, String productId) {
        Cart cart = getCart(userId);
        cart.removeItem(productId);
        System.out.println(String.format("[CartService] User %s removed product %s from cart.", userId, productId));
    }

    public void updateItemQuantity(String userId, String productId, int quantity) {
        Cart cart = getCart(userId);
        cart.updateItemQuantity(productId, quantity);
        System.out.println(String.format("[CartService] User %s updated product %s quantity to %d.", userId, productId, quantity));
    }

    public void clearCart(String userId) {
        Cart cart = getCart(userId);
        cart.clear();
        System.out.println(String.format("[CartService] User %s's cart cleared.", userId));
    }
}

/**
 * Microservice: Order Processing
 * Handles creation and management of orders. Interacts with other services.
 */
class OrderService {
    private Map<String, Order> orders = new ConcurrentHashMap<>();
    private AtomicLong idCounter = new AtomicLong();
    private ProductCatalogService productCatalogService; // Dependency injection (simulated)
    private CartService cartService; // Dependency injection (simulated)
    private EventBus eventBus; // Dependency injection (simulated)

    public OrderService(ProductCatalogService productCatalogService, CartService cartService, EventBus eventBus) {
        this.productCatalogService = productCatalogService;
        this.cartService = cartService;
        this.eventBus = eventBus;
        System.out.println("[OrderService] Initialized.");
    }

    private String generateId() {
        return "ORDER-" + idCounter.incrementAndGet();
    }

    /**
     * Places a new order based on the user's cart.
     */
    public Optional<Order> placeOrder(String userId) {
        Cart cart = cartService.getCart(userId);
        if (cart.getItems().isEmpty()) {
            System.err.println("[OrderService] Cannot place order: Cart is empty for user " + userId);
            return Optional.empty();
        }

        List<OrderItem> orderItems = new ArrayList<>();
        double totalAmount = 0;

        // Validate stock and prepare order items
        for (CartItem cartItem : cart.getItems().values()) {
            Optional<Product> productOpt = productCatalogService.getProductById(cartItem.getProductId());
            if (productOpt.isEmpty()) {
                System.err.println("[OrderService] Product " + cartItem.getProductId() + " not found. Cannot place order.");
                return Optional.empty();
            }
            Product product = productOpt.get();
            if (product.getStock() < cartItem.getQuantity()) {
                System.err.println("[OrderService] Not enough stock for " + product.getName() + ". Available: " + product.getStock() + ", Requested: " + cartItem.getQuantity());
                return Optional.empty();
            }
            orderItems.add(new OrderItem(product.getId(), product.getName(), product.getPrice(), cartItem.getQuantity()));
            totalAmount += product.getPrice() * cartItem.getQuantity();
        }

        // Create the order
        String orderId = generateId();
        Order newOrder = new Order(orderId, userId, orderItems, totalAmount);
        orders.put(orderId, newOrder);

        System.out.println("[OrderService] Order " + orderId + " placed for user " + userId + ". Total: $" + totalAmount);

        // Publish OrderPlacedEvent (for payment, inventory, etc.)
        eventBus.publish(new OrderPlacedEvent(orderId, userId, totalAmount, cart.getItems().values()));

        // Clear the user's cart
        cartService.clearCart(userId);

        return Optional.of(newOrder);
    }

    public Optional<Order> getOrderById(String orderId) {
        return Optional.ofNullable(orders.get(orderId));
    }

    public List<Order> getOrdersByUserId(String userId) {
        return orders.values().stream()
                .filter(order -> order.getUserId().equals(userId))
                .collect(Collectors.toList());
    }

    public void updateOrderStatus(String orderId, Order.OrderStatus newStatus) {
        Optional.ofNullable(orders.get(orderId)).ifPresent(order -> {
            order.setStatus(newStatus);
            System.out.println(String.format("[OrderService] Order %s status updated to %s.", orderId, newStatus));
        });
    }

    public void linkPaymentToOrder(String orderId, String paymentId) {
        Optional.ofNullable(orders.get(orderId)).ifPresent(order -> {
            order.setPaymentId(paymentId);
            System.out.println(String.format("[OrderService] Order %s linked to Payment %s.", orderId, paymentId));
        });
    }
}

/**
 * Microservice: Payment Processing
 * Handles payment transactions. Subscribes to OrderPlacedEvent.
 */
class PaymentService {
    private Map<String, Payment> payments = new ConcurrentHashMap<>();
    private AtomicLong idCounter = new AtomicLong();
    private OrderService orderService; // Dependency injection (simulated)
    private ProductCatalogService productCatalogService; // For inventory updates

    public PaymentService(OrderService orderService, ProductCatalogService productCatalogService, EventBus eventBus) {
        this.orderService = orderService;
        this.productCatalogService = productCatalogService;
        // Subscribe to OrderPlacedEvent
        eventBus.subscribe(OrderPlacedEvent.class, this::handleOrderPlacedEvent);
        System.out.println("[PaymentService] Initialized.");
    }

    private String generateId() {
        return "PAY-" + idCounter.incrementAndGet();
    }

    /**
     * Handles an OrderPlacedEvent, triggering payment processing.
     * This simulates an event listener in a real microservice.
     */
    private void handleOrderPlacedEvent(OrderPlacedEvent event) {
        System.out.println(String.format("[PaymentService] Received OrderPlacedEvent for Order ID: %s. Initiating payment...", event.getOrderId()));
        // Simulate payment processing
        boolean paymentSuccessful = processPayment(event.getOrderId(), event.getTotalAmount(), "Credit Card");

        if (paymentSuccessful) {
            // Update inventory (this would ideally be another service, e.g., InventoryService)
            event.getItems().forEach(cartItem ->
                    productCatalogService.updateStock(cartItem.getProductId(), -cartItem.getQuantity()));

            // Update order status
            orderService.updateOrderStatus(event.getOrderId(), Order.OrderStatus.PROCESSING);
        } else {
            orderService.updateOrderStatus(event.getOrderId(), Order.OrderStatus.CANCELLED);
            System.err.println(String.format("[PaymentService] Payment failed for Order %s. Order cancelled.", event.getOrderId()));
        }
    }

    /**
     * Simulates processing a payment.
     * @return true if payment is successful, false otherwise.
     */
    public boolean processPayment(String orderId, double amount, String paymentMethod) {
        String paymentId = generateId();
        Payment payment = new Payment(paymentId, orderId, amount, paymentMethod);
        payments.put(paymentId, payment);

        // Simulate success/failure
        boolean success = new Random().nextDouble() > 0.1; // 90% chance of success
        payment.setStatus(success ? Payment.PaymentStatus.COMPLETED : Payment.PaymentStatus.FAILED);

        System.out.println(String.format("[PaymentService] Payment %s for Order %s (Amount: $%.2f) %s.",
                paymentId, orderId, amount, success ? "COMPLETED" : "FAILED"));

        // Link payment to order in OrderService
        orderService.linkPaymentToOrder(orderId, paymentId);

        return success;
    }

    public Optional<Payment> getPaymentById(String paymentId) {
        return Optional.ofNullable(payments.get(paymentId));
    }
}

// --- 3. Main Application / API Gateway Simulation ---

/**
 * The main application class that simulates an API Gateway or orchestrator.
 * It provides a CLI for user interaction and calls the appropriate microservices.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world microservices platform
 * would involve:
 * - Separate JARs/Docker containers for each service.
 * - Network communication (HTTP/gRPC) between services.
 * - Service discovery, API Gateway, Load Balancers, etc.
 * - Robust error handling, retry mechanisms, circuit breakers.
 * - Real databases, message brokers (Kafka), and security (OAuth2).
 * - A proper frontend (web/mobile).
 * This simulation focuses on the logical separation and interaction flow of microservices.
 */
public class ECommercePlatformApp {
    private UserService userService;
    private ProductCatalogService productCatalogService;
    private CartService cartService;
    private OrderService orderService;
    private PaymentService paymentService;
    private EventBus eventBus;

    private Scanner scanner;
    private User currentUser; // Represents the currently logged-in user

    public ECommercePlatformApp() {
        this.eventBus = new EventBus();
        this.productCatalogService = new ProductCatalogService();
        this.userService = new UserService();
        this.cartService = new CartService();
        this.orderService = new OrderService(productCatalogService, cartService, eventBus);
        this.paymentService = new PaymentService(orderService, productCatalogService, eventBus); // PaymentService subscribes to events from OrderService

        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("\n--- Welcome to the Distributed E-commerce Platform Simulator ---");
        System.out.println("Each feature (Product, User, Cart, Order, Payment) is a separate microservice.");
        printHelp();

        String command;
        while (true) {
            System.out.print("\nE-Commerce> ");
            command = scanner.nextLine().trim().toLowerCase();

            if ("exit".equalsIgnoreCase(command)) {
                break;
            } else if ("help".equalsIgnoreCase(command)) {
                printHelp();
            } else if ("login".equalsIgnoreCase(command)) {
                handleLogin();
            } else if ("logout".equalsIgnoreCase(command)) {
                handleLogout();
            } else if ("register".equalsIgnoreCase(command)) {
                handleRegister();
            } else if ("products".equalsIgnoreCase(command)) {
                listProducts();
            } else if ("add_to_cart".equalsIgnoreCase(command)) {
                handleAddToCart();
            } else if ("view_cart".equalsIgnoreCase(command)) {
                viewCart();
            } else if ("place_order".equalsIgnoreCase(command)) {
                handlePlaceOrder();
            } else if ("my_orders".equalsIgnoreCase(command)) {
                viewMyOrders();
            } else {
                System.out.println("Unknown command. Type 'help' for options.");
            }
        }
        System.out.println("Shutting down E-commerce Platform. Goodbye!");
        scanner.close();
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        if (currentUser == null) {
            System.out.println("  login                   - Log in to your account.");
            System.out.println("  register                - Create a new account.");
        } else {
            System.out.println("  (Logged in as: " + currentUser.getUsername() + ")");
            System.out.println("  logout                  - Log out from your account.");
            System.out.println("  products                - View all available products.");
            System.out.println("  add_to_cart             - Add a product to your cart.");
            System.out.println("  view_cart               - See items in your cart.");
            System.out.println("  place_order             - Finalize your purchase.");
            System.out.println("  my_orders               - View your past orders.");
        }
        System.out.println("  help                    - Display this help message.");
        System.out.println("  exit                    - Exit the application.");
        System.out.println("--------------------------");
    }

    private void handleLogin() {
        System.out.print("Enter username: ");
        String username = scanner.nextLine();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();
        userService.authenticateUser(username, password).ifPresentOrElse(
                user -> {
                    currentUser = user;
                    System.out.println("Login successful! Welcome, " + user.getUsername() + ".");
                },
                () -> System.out.println("Login failed.")
        );
    }

    private void handleLogout() {
        if (currentUser != null) {
            System.out.println("Goodbye, " + currentUser.getUsername() + "!");
            currentUser = null;
        } else {
            System.out.println("Not logged in.");
        }
    }

    private void handleRegister() {
        System.out.print("Enter desired username: ");
        String username = scanner.nextLine();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();
        System.out.print("Enter email: ");
        String email = scanner.nextLine();
        userService.registerUser(username, password, email).ifPresent(
                user -> System.out.println("Registration successful! You can now log in.")
        );
    }

    private void listProducts() {
        System.out.println("\n--- Available Products ---");
        List<Product> products = productCatalogService.getAllProducts();
        if (products.isEmpty()) {
            System.out.println("No products in catalog.");
        } else {
            products.forEach(System.out::println);
        }
    }

    private void handleAddToCart() {
        if (ensureLoggedIn()) return;

        System.out.print("Enter Product ID: ");
        String productId = scanner.nextLine();
        System.out.print("Enter Quantity: ");
        int quantity = Integer.parseInt(scanner.nextLine());

        if (quantity <= 0) {
            System.out.println("Quantity must be positive.");
            return;
        }

        Optional<Product> productOpt = productCatalogService.getProductById(productId);
        if (productOpt.isEmpty()) {
            System.out.println("Product with ID " + productId + " not found.");
            return;
        }
        if (productOpt.get().getStock() < quantity) {
            System.out.println("Not enough stock for " + productOpt.get().getName() + ". Available: " + productOpt.get().getStock());
            return;
        }

        cartService.addItemToCart(currentUser.getId(), productId, quantity);
        System.out.println("Added " + quantity + " of " + productOpt.get().getName() + " to your cart.");
    }

    private void viewCart() {
        if (ensureLoggedIn()) return;
        System.out.println(cartService.getCart(currentUser.getId()));
    }

    private void handlePlaceOrder() {
        if (ensureLoggedIn()) return;

        Cart cart = cartService.getCart(currentUser.getId());
        if (cart.getItems().isEmpty()) {
            System.out.println("Your cart is empty. Please add items before placing an order.");
            return;
        }

        System.out.println("Attempting to place order for user: " + currentUser.getUsername());
        orderService.placeOrder(currentUser.getId()).ifPresent(order ->
                System.out.println("Order successfully initiated: " + order.getId() + ". Check 'my_orders' for status updates.")
        );
    }

    private void viewMyOrders() {
        if (ensureLoggedIn()) return;
        System.out.println("\n--- Your Orders ---");
        List<Order> userOrders = orderService.getOrdersByUserId(currentUser.getId());
        if (userOrders.isEmpty()) {
            System.out.println("You have no orders yet.");
        } else {
            userOrders.forEach(System.out::println);
        }
    }

    private boolean ensureLoggedIn() {
        if (currentUser == null) {
            System.out.println("You must be logged in to perform this action. Please 'login' first.");
            return true;
        }
        return false;
    }

    public static void main(String[] args) {
        ECommercePlatformApp app = new ECommercePlatformApp();
        app.start();
    }
}