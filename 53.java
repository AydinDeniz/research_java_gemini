import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

// --- 1. Core Data Model: TradeOrder ---

/**
 * Represents a single stock trade order.
 */
class TradeOrder {
    private final long orderId;
    private final String stockSymbol;
    private final int quantity;
    private final double price;
    private final OrderType orderType;
    private final LocalDateTime timestamp;

    public enum OrderType {
        BUY, SELL
    }

    public TradeOrder(long orderId, String stockSymbol, int quantity, double price, OrderType orderType, LocalDateTime timestamp) {
        this.orderId = orderId;
        this.stockSymbol = stockSymbol;
        this.quantity = quantity;
        this.price = price;
        this.orderType = orderType;
        this.timestamp = timestamp;
    }

    public long getOrderId() { return orderId; }
    public String getStockSymbol() { return stockSymbol; }
    public int getQuantity() { return quantity; }
    public double getPrice() { return price; }
    public OrderType getOrderType() { return orderType; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
        return String.format("[%s] Order #%d: %s %d shares of %s @ %.2f",
                timestamp.format(formatter), orderId, orderType, quantity, stockSymbol, price);
    }
}

// --- 2. Producer Thread: OrderProducer ---

/**
 * Simulates a market participant generating trade orders and placing them into a queue.
 */
class OrderProducer implements Runnable {
    private final BlockingQueue<TradeOrder> orderQueue;
    private final int producerId;
    private final int ordersToGenerate;
    private final AtomicLong globalOrderIdCounter;
    private final Random random = new Random();

    private static final String[] STOCK_SYMBOLS = {"SIEMENS", "GOOG", "AAPL", "MSFT", "AMZN", "TSLA", "NVDA"};
    private static final int MIN_QUANTITY = 10;
    private static final int MAX_QUANTITY = 1000;
    private static final double MIN_PRICE = 50.0;
    private static final double MAX_PRICE = 2000.0;

    public OrderProducer(BlockingQueue<TradeOrder> orderQueue, int producerId, int ordersToGenerate, AtomicLong globalOrderIdCounter) {
        this.orderQueue = orderQueue;
        this.producerId = producerId;
        this.ordersToGenerate = ordersToGenerate;
        this.globalOrderIdCounter = globalOrderIdCounter;
    }

    @Override
    public void run() {
        System.out.println(String.format("Producer-%d started. Will generate %d orders.", producerId, ordersToGenerate));
        try {
            for (int i = 0; i < ordersToGenerate; i++) {
                TradeOrder order = generateRandomOrder();
                orderQueue.put(order); // This will block if the queue is full
                System.out.println(String.format("Producer-%d generated: %s (Queue size: %d)", producerId, order, orderQueue.size()));
                Thread.sleep(random.nextInt(100) + 50); // Simulate delay between orders
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println(String.format("Producer-%d interrupted while generating orders.", producerId));
        }
        System.out.println(String.format("Producer-%d finished generating %d orders.", producerId, ordersToGenerate));
    }

    private TradeOrder generateRandomOrder() {
        long orderId = globalOrderIdCounter.incrementAndGet();
        String symbol = STOCK_SYMBOLS[random.nextInt(STOCK_SYMBOLS.length)];
        int quantity = random.nextInt(MAX_QUANTITY - MIN_QUANTITY + 1) + MIN_QUANTITY;
        double price = MIN_PRICE + (MAX_PRICE - MIN_PRICE) * random.nextDouble();
        TradeOrder.OrderType type = random.nextBoolean() ? TradeOrder.OrderType.BUY : TradeOrder.OrderType.SELL;
        return new TradeOrder(orderId, symbol, quantity, price, type, LocalDateTime.now());
    }
}

// --- 3. Consumer Thread: OrderConsumer ---

/**
 * Simulates a trading engine processing trade orders from the queue.
 */
class OrderConsumer implements Runnable {
    private final BlockingQueue<TradeOrder> orderQueue;
    private final int consumerId;
    private volatile boolean running = true; // Flag to control consumer's lifecycle

    public OrderConsumer(BlockingQueue<TradeOrder> orderQueue, int consumerId) {
        this.orderQueue = orderQueue;
        this.consumerId = consumerId;
    }

    public void stopRunning() {
        running = false;
    }

    @Override
    public void run() {
        System.out.println(String.format("Consumer-%d started.", consumerId));
        try {
            while (running || !orderQueue.isEmpty()) { // Continue processing even if `running` is false, until queue is empty
                TradeOrder order = orderQueue.poll(100, TimeUnit.MILLISECONDS); // Poll with timeout
                if (order != null) {
                    processOrder(order);
                } else if (!running && orderQueue.isEmpty()) {
                    // If not running and queue is empty, exit loop
                    break;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println(String.format("Consumer-%d interrupted while processing orders.", consumerId));
        }
        System.out.println(String.format("Consumer-%d finished processing orders.", consumerId));
    }

    private void processOrder(TradeOrder order) throws InterruptedException {
        // Simulate real-time processing (e.g., matching, validation, logging to database)
        Thread.sleep(new Random().nextInt(200) + 100); // Simulate 100-300ms processing time
        System.out.println(String.format("Consumer-%d processed: %s", consumerId, order));
        // In a real system, this would involve more complex logic
    }
}

// --- 4. Main Application: TradingSystemSimulator ---

/**
 * Orchestrates the stock trading system simulation.
 */
public class TradingSystemSimulator {

    private static final int QUEUE_CAPACITY = 20;
    private static final int NUM_PRODUCERS = 3;
    private static final int NUM_CONSUMERS = 2;
    private static final int ORDERS_PER_PRODUCER = 10; // Each producer generates this many orders

    public static void main(String[] args) {
        System.out.println("--- Starting Stock Trading System Simulation ---");

        // Shared BlockingQueue for orders
        BlockingQueue<TradeOrder> orderQueue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);

        // Global counter for unique order IDs
        AtomicLong globalOrderIdCounter = new AtomicLong(0);

        // ExecutorService for producers
        ExecutorService producerExecutor = Executors.newFixedThreadPool(NUM_PRODUCERS);
        // ExecutorService for consumers
        ExecutorService consumerExecutor = Executors.newFixedThreadPool(NUM_CONSUMERS);

        // List to hold consumer instances for graceful shutdown
        List<OrderConsumer> consumers = new ArrayList<>();

        // Start Producers
        System.out.println("\n--- Starting Producers ---");
        for (int i = 0; i < NUM_PRODUCERS; i++) {
            producerExecutor.submit(new OrderProducer(orderQueue, i + 1, ORDERS_PER_PRODUCER, globalOrderIdCounter));
        }

        // Start Consumers
        System.out.println("\n--- Starting Consumers ---");
        for (int i = 0; i < NUM_CONSUMERS; i++) {
            OrderConsumer consumer = new OrderConsumer(orderQueue, i + 1);
            consumers.add(consumer);
            consumerExecutor.submit(consumer);
        }

        // --- Graceful Shutdown Logic ---
        try {
            // 1. Shut down producers: No new tasks will be accepted.
            producerExecutor.shutdown();
            System.out.println("\n--- Shutting down Producers ---");

            // 2. Wait for all producers to finish generating their orders.
            // This allows all generated orders to be put into the queue.
            if (!producerExecutor.awaitTermination(30, TimeUnit.SECONDS)) {
                System.err.println("Producers did not terminate in time, forcing shutdown.");
                producerExecutor.shutdownNow();
            }

            // 3. Signal consumers to stop accepting new orders once the queue is empty.
            // We wait for a short period to allow consumers to pick up any remaining orders.
            // The consumer's `while` loop condition `running || !orderQueue.isEmpty()` handles this.
            System.out.println("\n--- Signalling Consumers to finish remaining orders ---");
            consumers.forEach(OrderConsumer::stopRunning);

            // 4. Shut down consumers: No new tasks will be accepted.
            consumerExecutor.shutdown();

            // 5. Wait for all consumers to finish processing all orders in the queue.
            if (!consumerExecutor.awaitTermination(30, TimeUnit.SECONDS)) {
                System.err.println("Consumers did not terminate in time, forcing shutdown.");
                consumerExecutor.shutdownNow(); // Interrupt any blocked consumers
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Simulation interrupted during shutdown.");
        } finally {
            System.out.println("\n--- Stock Trading System Simulation Finished ---");
            System.out.println(String.format("Total orders generated: %d", globalOrderIdCounter.get()));
            System.out.println(String.format("Orders remaining in queue (should be 0): %d", orderQueue.size()));
        }
    }
}