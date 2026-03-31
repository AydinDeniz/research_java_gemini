import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;
import java.util.UUID;
import java.util.stream.Collectors;

// --- 1. Utility for Hashing ---
class StringUtil {
    // Applies Sha256 to a string and returns the result.
    public static String applySha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            // Applies sha256 to our input,
            byte[] hash = digest.digest(input.getBytes("UTF-8"));
            StringBuffer hexString = new StringBuffer(); // This will contain hash as hexidecimal
            for (int i = 0; i < hash.length; i++) {
                String hex = Integer.toHexString(0xff & hash[i]);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

// --- 2. Product Definition ---
class Product {
    private String productId;
    private String name;
    private String currentLocation; // Current known location from the latest event

    public Product(String productId, String name) {
        this.productId = productId;
        this.name = name;
        this.currentLocation = "Unknown";
    }

    public String getProductId() { return productId; }
    public String getName() { return name; }
    public String getCurrentLocation() { return currentLocation; }

    public void setCurrentLocation(String currentLocation) {
        this.currentLocation = currentLocation;
    }

    @Override
    public String toString() {
        return String.format("Product ID: %s, Name: %s, Current Location: %s", productId, name, currentLocation);
    }
}

// --- 3. Product Event (Data stored in Blocks) ---
enum EventType {
    MANUFACTURED, SHIPPED, RECEIVED, INSPECTED, SOLD, RETURNED, CUSTOM
}

class ProductEvent {
    private String eventId;
    private String productId;
    private EventType eventType;
    private String location;
    private LocalDateTime timestamp;
    private String participant; // e.g., "Manufacturer A", "Distributor B", "Customer C"
    private String details; // Optional additional information

    public ProductEvent(String productId, EventType eventType, String location, String participant, String details) {
        this.eventId = UUID.randomUUID().toString();
        this.productId = productId;
        this.eventType = eventType;
        this.location = location;
        this.timestamp = LocalDateTime.now();
        this.participant = participant;
        this.details = details;
    }

    // Getters
    public String getEventId() { return eventId; }
    public String getProductId() { return productId; }
    public EventType getEventType() { return eventType; }
    public String getLocation() { return location; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getParticipant() { return participant; }
    public String getDetails() { return details; }

    /**
     * Returns a string representation of the event for hashing.
     * Important: The order of concatenation must be consistent.
     */
    public String toHashString() {
        return eventId + productId + eventType.name() + location + timestamp.toString() + participant + details;
    }

    @Override
    public String toString() {
        return String.format("  Event ID: %s\n  Product ID: %s\n  Type: %s\n  Location: %s\n  Timestamp: %s\n  Participant: %s\n  Details: %s",
                eventId, productId, eventType, location, timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")), participant, details);
    }
}

// --- 4. Block Definition ---
class Block {
    private int index;
    private long timestamp;
    private List<ProductEvent> events; // Data for this block
    private String previousHash;
    private String hash;
    private int nonce; // Used for Proof-of-Work

    public Block(int index, String previousHash, List<ProductEvent> events) {
        this.index = index;
        this.timestamp = System.currentTimeMillis();
        this.events = events;
        this.previousHash = previousHash;
        this.nonce = 0;
        this.hash = calculateHash(); // Calculate the initial hash
    }

    // Getters
    public int getIndex() { return index; }
    public long getTimestamp() { return timestamp; }
    public List<ProductEvent> getEvents() { return Collections.unmodifiableList(events); }
    public String getPreviousHash() { return previousHash; }
    public String getHash() { return hash; }
    public int getNonce() { return nonce; }

    /**
     * Calculates the hash of the block's contents.
     * The hash is based on index, timestamp, events (their hash strings), previous hash, and nonce.
     */
    public String calculateHash() {
        StringBuilder eventsHashString = new StringBuilder();
        for (ProductEvent event : events) {
            eventsHashString.append(event.toHashString());
        }
        String calculatedhash = StringUtil.applySha256(
                index +
                        Long.toString(timestamp) +
                        eventsHashString.toString() +
                        previousHash +
                        Integer.toString(nonce)
        );
        return calculatedhash;
    }

    /**
     * Mines the block by finding a hash that meets the difficulty requirement (starts with leading zeros).
     * This simulates Proof-of-Work.
     * @param difficulty The number of leading zeros required.
     */
    public void mineBlock(int difficulty) {
        String target = new String(new char[difficulty]).replace('\0', '0'); // Create a string with `difficulty` leading zeros
        System.out.println("  Mining block " + index + "... (Difficulty: " + difficulty + ")");
        while (!hash.substring(0, difficulty).equals(target)) {
            nonce++;
            hash = calculateHash();
            // Optional: Print progress for very high difficulty, but can be chatty
            // if (nonce % 100000 == 0) System.out.print(".");
        }
        System.out.println("  Block " + index + " Mined!!! Hash: " + hash);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Block #").append(index).append("\n");
        sb.append("  Timestamp: ").append(LocalDateTime.ofEpochSecond(timestamp / 1000, 0, java.time.ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n");
        sb.append("  Previous Hash: ").append(previousHash).append("\n");
        sb.append("  Hash: ").append(hash).append("\n");
        sb.append("  Nonce: ").append(nonce).append("\n");
        sb.append("  Events (").append(events.size()).append("):\n");
        if (events.isEmpty()) {
            sb.append("    No events in this block.\n");
        } else {
            for (ProductEvent event : events) {
                sb.append("    - Type: ").append(event.getEventType()).append(", Product: ").append(event.getProductId()).append(", Loc: ").append(event.getLocation()).append("\n");
            }
        }
        return sb.toString();
    }
}

// --- 5. Blockchain Definition ---
class Blockchain {
    private List<Block> chain;
    private int difficulty;

    public Blockchain(int difficulty) {
        this.difficulty = difficulty;
        this.chain = new ArrayList<>();
        chain.add(createGenesisBlock()); // Add the first block
    }

    private Block createGenesisBlock() {
        List<ProductEvent> genesisEvents = new ArrayList<>();
        genesisEvents.add(new ProductEvent("GENESIS", EventType.CUSTOM, "Blockchain Start", "System", "Initial block of the supply chain ledger."));
        Block genesis = new Block(0, "0", genesisEvents);
        genesis.mineBlock(difficulty); // Mine the genesis block
        return genesis;
    }

    public Block getLatestBlock() {
        return chain.get(chain.size() - 1);
    }

    public void addBlock(Block newBlock) {
        newBlock.mineBlock(difficulty);
        chain.add(newBlock);
    }

    /**
     * Checks if the entire blockchain is valid.
     * Verifies hashes and previous hashes for each block.
     */
    public boolean isChainValid() {
        Block currentBlock;
        Block previousBlock;
        String hashTarget = new String(new char[difficulty]).replace('\0', '0');

        for (int i = 1; i < chain.size(); i++) {
            currentBlock = chain.get(i);
            previousBlock = chain.get(i - 1);

            // Compare registered hash and calculated hash
            if (!currentBlock.getHash().equals(currentBlock.calculateHash())) {
                System.out.println("Block " + currentBlock.getIndex() + ": Current hashes not equal!");
                return false;
            }
            // Compare previous hash and registered previous hash
            if (!previousBlock.getHash().equals(currentBlock.getPreviousHash())) {
                System.out.println("Block " + currentBlock.getIndex() + ": Previous hashes not equal!");
                return false;
            }
            // Check if block is mined
            if (!currentBlock.getHash().substring(0, difficulty).equals(hashTarget)) {
                System.out.println("Block " + currentBlock.getIndex() + ": This block hasn't been mined!");
                return false;
            }
        }
        return true;
    }

    public List<Block> getChain() {
        return Collections.unmodifiableList(chain);
    }

    public int getChainSize() {
        return chain.size();
    }
}

// --- 6. Supply Chain Ledger Application Layer ---
class SupplyChainLedger {
    private Blockchain blockchain;
    private Map<String, Product> products; // Stores all registered products
    private List<ProductEvent> pendingEvents; // Events waiting to be added to the next block

    public SupplyChainLedger(int difficulty) {
        this.blockchain = new Blockchain(difficulty);
        this.products = new HashMap<>();
        this.pendingEvents = new ArrayList<>();
        System.out.println("[Ledger] Blockchain initialized with difficulty " + difficulty + ".");
    }

    /**
     * Registers a new product in the supply chain.
     * @param productId Unique identifier for the product.
     * @param name Name or description of the product.
     * @return true if product was added, false if ID already exists.
     */
    public boolean addProduct(String productId, String name) {
        if (products.containsKey(productId)) {
            System.out.println("Error: Product ID " + productId + " already exists.");
            return false;
        }
        products.put(productId, new Product(productId, name));
        System.out.println("Product '" + name + "' (ID: " + productId + ") registered.");
        return true;
    }

    /**
     * Records a new event for a product, adding it to the list of pending events.
     * @param productId The ID of the product the event relates to.
     * @param eventType The type of event.
     * @param location The location where the event occurred.
     * @param participant The entity responsible for the event.
     * @param details Optional additional details.
     * @return true if the event was recorded, false if the product does not exist.
     */
    public boolean recordEvent(String productId, EventType eventType, String location, String participant, String details) {
        if (!products.containsKey(productId)) {
            System.out.println("Error: Product ID " + productId + " not found. Please register the product first.");
            return false;
        }

        ProductEvent event = new ProductEvent(productId, eventType, location, participant, details);
        pendingEvents.add(event);
        products.get(productId).setCurrentLocation(location); // Update product's current location
        System.out.println("Event recorded for Product " + productId + ": " + eventType + " at " + location + ". " + pendingEvents.size() + " pending events.");
        return true;
    }

    /**
     * Mines a new block, including all pending events.
     * After mining, pending events are cleared.
     */
    public void minePendingEvents() {
        if (pendingEvents.isEmpty()) {
            System.out.println("No pending events to mine.");
            return;
        }
        System.out.println("\n[Ledger] Starting to mine a new block with " + pendingEvents.size() + " pending events...");
        Block newBlock = new Block(blockchain.getChainSize(), blockchain.getLatestBlock().getHash(), new ArrayList<>(pendingEvents));
        blockchain.addBlock(newBlock);
        pendingEvents.clear(); // Clear events after they are added to a block
        System.out.println("[Ledger] New block mined and added to the chain.");
    }

    /**
     * Retrieves the complete history of events for a given product.
     * @param productId The ID of the product.
     * @return A list of ProductEvent objects, ordered by timestamp.
     */
    public List<ProductEvent> getProductHistory(String productId) {
        List<ProductEvent> history = new ArrayList<>();
        for (Block block : blockchain.getChain()) {
            for (ProductEvent event : block.getEvents()) {
                if (event.getProductId().equals(productId)) {
                    history.add(event);
                }
            }
        }
        // Also include pending events that haven't been mined yet
        for (ProductEvent event : pendingEvents) {
            if (event.getProductId().equals(productId)) {
                history.add(event);
            }
        }
        history.sort((e1, e2) -> e1.getTimestamp().compareTo(e2.getTimestamp()));
        return history;
    }

    public Map<String, Product> getAllProducts() {
        return Collections.unmodifiableMap(products);
    }

    public Blockchain getBlockchain() {
        return blockchain;
    }

    public List<ProductEvent> getPendingEvents() {
        return Collections.unmodifiableList(pendingEvents);
    }
}

// --- 7. Main Application / User Interface ---
public class SupplyChainBlockchainApp {
    private SupplyChainLedger ledger;
    private Scanner scanner;

    public SupplyChainBlockchainApp() {
        this.ledger = new SupplyChainLedger(3); // Difficulty of 3 (e.g., hash must start with "000")
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("\n--- Supply Chain Blockchain Tracker ---");
        System.out.println("Welcome! This simulates a transparent and immutable ledger for product tracking.");
        printHelp();

        String command;
        while (true) {
            System.out.print("\nSCB> ");
            command = scanner.nextLine().trim();

            if ("exit".equalsIgnoreCase(command)) {
                break;
            } else if ("help".equalsIgnoreCase(command)) {
                printHelp();
            } else if ("add_product".equalsIgnoreCase(command)) {
                handleAddProduct();
            } else if ("record_event".equalsIgnoreCase(command)) {
                handleRecordEvent();
            } else if ("mine".equalsIgnoreCase(command)) {
                ledger.minePendingEvents();
            } else if ("view_chain".equalsIgnoreCase(command)) {
                handleViewChain();
            } else if ("verify_chain".equalsIgnoreCase(command)) {
                handleVerifyChain();
            } else if ("product_history".equalsIgnoreCase(command)) {
                handleProductHistory();
            } else if ("list_products".equalsIgnoreCase(command)) {
                handleListProducts();
            } else if ("pending_events".equalsIgnoreCase(command)) {
                handlePendingEvents();
            }
            else {
                System.out.println("Unknown command. Type 'help' for options.");
            }
        }
        System.out.println("Shutting down Supply Chain Blockchain Tracker. Goodbye!");
        scanner.close();
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  add_product             - Register a new product.");
        System.out.println("  record_event            - Record a new event for a product.");
        System.out.println("  mine                    - Mine all pending events into a new block.");
        System.out.println("  view_chain              - Display the entire blockchain.");
        System.out.println("  verify_chain            - Check the integrity of the blockchain.");
        System.out.println("  product_history         - View all events for a specific product.");
        System.out.println("  list_products           - List all registered products.");
        System.out.println("  pending_events          - Show events waiting to be mined.");
        System.out.println("  help                    - Display this help message.");
        System.out.println("  exit                    - Exit the application.");
        System.out.println("--------------------------");
    }

    private void handleAddProduct() {
        System.out.print("Enter Product ID: ");
        String productId = scanner.nextLine().trim();
        System.out.print("Enter Product Name: ");
        String productName = scanner.nextLine().trim();
        if (!productId.isEmpty() && !productName.isEmpty()) {
            ledger.addProduct(productId, productName);
        } else {
            System.out.println("Product ID and Name cannot be empty.");
        }
    }

    private void handleRecordEvent() {
        System.out.print("Enter Product ID: ");
        String productId = scanner.nextLine().trim();
        if (!ledger.getAllProducts().containsKey(productId)) {
            System.out.println("Error: Product ID " + productId + " not found. Please register it first.");
            return;
        }

        System.out.println("Available Event Types: " + Arrays.toString(EventType.values()));
        System.out.print("Enter Event Type (e.g., MANUFACTURED, SHIPPED): ");
        String eventTypeStr = scanner.nextLine().trim().toUpperCase();
        EventType eventType;
        try {
            eventType = EventType.valueOf(eventTypeStr);
        } catch (IllegalArgumentException e) {
            System.out.println("Invalid Event Type.");
            return;
        }

        System.out.print("Enter Location: ");
        String location = scanner.nextLine().trim();
        System.out.print("Enter Participant (who performed the action): ");
        String participant = scanner.nextLine().trim();
        System.out.print("Enter Details (optional): ");
        String details = scanner.nextLine().trim();

        if (!location.isEmpty() && !participant.isEmpty()) {
            ledger.recordEvent(productId, eventType, location, participant, details);
        } else {
            System.out.println("Location and Participant cannot be empty.");
        }
    }

    private void handleViewChain() {
        System.out.println("\n--- Current Blockchain ---");
        for (Block block : ledger.getBlockchain().getChain()) {
            System.out.println(block);
            System.out.println("--------------------------");
        }
    }

    private void handleVerifyChain() {
        System.out.println("\n--- Verifying Blockchain Integrity ---");
        if (ledger.getBlockchain().isChainValid()) {
            System.out.println("Blockchain is VALID and untampered!");
        } else {
            System.out.println("Blockchain is INVALID! Tampering detected!");
        }
    }

    private void handleProductHistory() {
        System.out.print("Enter Product ID to view history: ");
        String productId = scanner.nextLine().trim();
        if (productId.isEmpty()) {
            System.out.println("Product ID cannot be empty.");
            return;
        }

        List<ProductEvent> history = ledger.getProductHistory(productId);
        if (history.isEmpty()) {
            System.out.println("No history found for Product ID: " + productId);
        } else {
            System.out.println("\n--- History for Product ID: " + productId + " ---");
            for (ProductEvent event : history) {
                System.out.println(event);
                System.out.println("  --------------------");
            }
            System.out.println("Current Location: " + ledger.getAllProducts().get(productId).getCurrentLocation());
        }
    }

    private void handleListProducts() {
        System.out.println("\n--- Registered Products ---");
        if (ledger.getAllProducts().isEmpty()) {
            System.out.println("No products registered yet.");
        } else {
            ledger.getAllProducts().values().forEach(System.out::println);
        }
    }

    private void handlePendingEvents() {
        System.out.println("\n--- Pending Events (not yet mined) ---");
        List<ProductEvent> pending = ledger.getPendingEvents();
        if (pending.isEmpty()) {
            System.out.println("No pending events.");
        } else {
            for (ProductEvent event : pending) {
                System.out.println(event);
                System.out.println("  --------------------");
            }
        }
    }

    public static void main(String[] args) {
        SupplyChainBlockchainApp app = new SupplyChainBlockchainApp();
        app.start();
    }
}