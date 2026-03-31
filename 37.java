import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// --- 1. Asset Classes (Stocks, Bonds, Commodities) ---

/**
 * Represents a generic financial asset in the market.
 */
abstract class Asset {
    protected String name;
    protected String symbol;
    protected double currentPrice;
    protected double initialPrice;
    protected String type; // e.g., "STOCK", "BOND", "COMMODITY"

    public Asset(String name, String symbol, double initialPrice, String type) {
        this.name = name;
        this.symbol = symbol;
        this.currentPrice = initialPrice;
        this.initialPrice = initialPrice;
        this.type = type;
    }

    public String getName() { return name; }
    public String getSymbol() { return symbol; }
    public double getCurrentPrice() { return currentPrice; }
    public String getType() { return type; }

    /**
     * Updates the asset's price based on market conditions.
     * @param marketFactor A global factor influencing all assets.
     * @param random A Random instance for stochastic price movements.
     */
    public abstract void updatePrice(double marketFactor, Random random);

    @Override
    public String toString() {
        return String.format("%s (%s) - Type: %s, Price: $%.2f", name, symbol, type, currentPrice);
    }
}

/**
 * Represents a stock asset.
 * Price movement is influenced by a general market factor and some volatility.
 */
class Stock extends Asset {
    private double beta; // Measures volatility relative to the market
    private double dividendYield; // Simplified, not actively used for payments in this sim

    public Stock(String name, String symbol, double initialPrice, double beta, double dividendYield) {
        super(name, symbol, initialPrice, "STOCK");
        this.beta = beta;
        this.dividendYield = dividendYield;
    }

    @Override
    public void updatePrice(double marketFactor, Random random) {
        // Price change based on market factor, beta, and some random noise
        double dailyChange = (marketFactor * beta * 0.01) + (random.nextGaussian() * 0.005);
        currentPrice *= (1 + dailyChange);
        currentPrice = Math.max(0.01, currentPrice); // Price cannot go below 1 cent
    }
}

/**
 * Represents a bond asset.
 * Price movement is simplified and inversely related to a simulated interest rate.
 */
class Bond extends Asset {
    private double couponRate; // Simplified, not actively used for payments in this sim
    private int maturityYears; // Simplified, not actively used for maturity in this sim

    public Bond(String name, String symbol, double initialPrice, double couponRate, int maturityYears) {
        super(name, symbol, initialPrice, "BOND");
        this.couponRate = couponRate;
        this.maturityYears = maturityYears;
    }

    @Override
    public void updatePrice(double marketFactor, Random random) {
        // Simplified: Bond price moves inversely with a general interest rate proxy
        // For this demo, we'll use marketFactor as a proxy for interest rate changes
        double interestRateImpact = -marketFactor * 0.005; // Inverse relationship
        double randomNoise = random.nextGaussian() * 0.001;
        currentPrice *= (1 + interestRateImpact + randomNoise);
        currentPrice = Math.max(0.01, currentPrice);
    }
}

/**
 * Represents a commodity asset.
 * Price movement is influenced by supply/demand factors and random events.
 */
class Commodity extends Asset {
    private String category; // e.g., "Energy", "Metals", "Agriculture"

    public Commodity(String name, String symbol, double initialPrice, String category) {
        super(name, symbol, initialPrice, "COMMODITY");
        this.category = category;
    }

    @Override
    public void updatePrice(double marketFactor, Random random) {
        // Price change based on a general market factor and higher volatility
        double dailyChange = (marketFactor * 0.005) + (random.nextGaussian() * 0.01);
        currentPrice *= (1 + dailyChange);
        currentPrice = Math.max(0.01, currentPrice);
    }
}

// --- 2. Market and Market Events ---

/**
 * Represents a significant event that can affect asset prices.
 */
class MarketEvent {
    private String description;
    private String assetSymbol; // Which asset is primarily affected (optional)
    private double priceImpactFactor; // Multiplier for price change (e.g., 1.05 for +5%, 0.95 for -5%)

    public MarketEvent(String description, String assetSymbol, double priceImpactFactor) {
        this.description = description;
        this.assetSymbol = assetSymbol;
        this.priceImpactFactor = priceImpactFactor;
    }

    public String getDescription() { return description; }
    public String getAssetSymbol() { return assetSymbol; }
    public double getPriceImpactFactor() { return priceImpactFactor; }

    @Override
    public String toString() {
        return String.format("EVENT: %s (Impact: %.2fx on %s)", description, priceImpactFactor, (assetSymbol != null ? assetSymbol : "Global"));
    }
}

/**
 * Manages all assets, their prices, and generates market fluctuations and events.
 */
class Market {
    private Map<String, Asset> assets; // Symbol -> Asset
    private double globalMarketTrend; // A factor that influences all asset prices (e.g., 0 for flat, >0 for bull, <0 for bear)
    private Random random;
    private List<MarketEvent> upcomingEvents;

    public Market() {
        this.assets = new HashMap<>();
        this.globalMarketTrend = 0.0; // Start neutral
        this.random = new Random();
        this.upcomingEvents = new ArrayList<>();
        initializeAssets();
    }

    private void initializeAssets() {
        // Stocks
        assets.put("AAPL", new Stock("Apple Inc.", "AAPL", 170.0, 1.2, 0.005));
        assets.put("GOOG", new Stock("Alphabet Inc.", "GOOG", 150.0, 1.1, 0.0));
        assets.put("MSFT", new Stock("Microsoft Corp.", "MSFT", 400.0, 1.0, 0.007));
        assets.put("TSLA", new Stock("Tesla Inc.", "TSLA", 200.0, 1.8, 0.0));
        assets.put("SPS", new Stock("Siemens AG", "SPS", 180.0, 0.9, 0.01)); // Example Siemens stock

        // Bonds (simplified)
        assets.put("TBD10Y", new Bond("10-Year Treasury Bond", "TBD10Y", 1000.0, 0.04, 10));
        assets.put("CORPB", new Bond("Corporate Bond Fund", "CORPB", 50.0, 0.05, 5));

        // Commodities
        assets.put("OIL", new Commodity("Crude Oil", "OIL", 75.0, "Energy"));
        assets.put("GOLD", new Commodity("Gold", "GOLD", 2000.0, "Metals"));
        assets.put("WHEAT", new Commodity("Wheat Futures", "WHEAT", 6.0, "Agriculture"));
    }

    public List<Asset> getAllAssets() {
        return new ArrayList<>(assets.values());
    }

    public Asset getAsset(String symbol) {
        return assets.get(symbol.toUpperCase());
    }

    /**
     * Generates a random market event with a certain probability.
     */
    public MarketEvent generateMarketEvent() {
        if (random.nextDouble() < 0.2) { // 20% chance of an event each day
            String[] eventDescriptions = {
                "Strong quarterly earnings report!",
                "Unexpected geopolitical tension!",
                "New technology breakthrough announced!",
                "Supply chain disruption reported.",
                "Interest rate hike expected.",
                "Commodity production surplus.",
                "Major company acquisition.",
                "Economic recession fears.",
                "Positive economic outlook.",
                "Natural disaster strikes key region."
            };
            String description = eventDescriptions[random.nextInt(eventDescriptions.length)];
            String affectedSymbol = null;
            double impactFactor = 1.0;

            // Decide if it's a global event or asset-specific
            if (random.nextDouble() < 0.6) { // 60% chance to be asset-specific
                List<String> symbols = new ArrayList<>(assets.keySet());
                affectedSymbol = symbols.get(random.nextInt(symbols.size()));
            }

            // Determine impact (positive or negative)
            if (random.nextBoolean()) { // Positive impact
                impactFactor = 1.0 + (random.nextDouble() * 0.05 + 0.01); // +1% to +6%
            } else { // Negative impact
                impactFactor = 1.0 - (random.nextDouble() * 0.05 + 0.01); // -1% to -6%
            }
            return new MarketEvent(description, affectedSymbol, impactFactor);
        }
        return null;
    }

    /**
     * Updates all asset prices and the global market trend.
     */
    public void updateMarket() {
        // Update global market trend (random walk with some mean reversion)
        globalMarketTrend += (random.nextGaussian() * 0.01 - globalMarketTrend * 0.05);
        globalMarketTrend = Math.max(-0.05, Math.min(0.05, globalMarketTrend)); // Keep trend within bounds

        // Apply any market events
        MarketEvent event = generateMarketEvent();
        if (event != null) {
            System.out.println("\n*** MARKET ALERT *** " + event.toString());
            if (event.getAssetSymbol() != null) {
                Asset affectedAsset = assets.get(event.getAssetSymbol());
                if (affectedAsset != null) {
                    affectedAsset.currentPrice *= event.getPriceImpactFactor();
                }
            } else { // Global event
                for (Asset asset : assets.values()) {
                    asset.currentPrice *= event.getPriceImpactFactor();
                }
            }
            upcomingEvents.add(event); // Store for display if needed
        }

        // Update individual asset prices
        for (Asset asset : assets.values()) {
            asset.updatePrice(globalMarketTrend, random);
        }
    }

    public double getGlobalMarketTrend() {
        return globalMarketTrend;
    }
}

// --- 3. Portfolio Management ---

/**
 * Manages a player's cash and asset holdings.
 */
class Portfolio {
    private double cash;
    private Map<String, Integer> holdings; // Asset Symbol -> Quantity

    public Portfolio(double initialCash) {
        this.cash = initialCash;
        this.holdings = new HashMap<>();
    }

    public double getCash() { return cash; }
    public Map<String, Integer> getHoldings() { return holdings; }

    /**
     * Buys a specified quantity of an asset.
     * @param asset The asset to buy.
     * @param quantity The number of units to buy.
     * @return true if the purchase was successful, false otherwise (e.g., not enough cash).
     */
    public boolean buy(Asset asset, int quantity) {
        double cost = asset.getCurrentPrice() * quantity;
        if (cash >= cost) {
            cash -= cost;
            holdings.put(asset.getSymbol(), holdings.getOrDefault(asset.getSymbol(), 0) + quantity);
            return true;
        }
        return false;
    }

    /**
     * Sells a specified quantity of an asset.
     * @param asset The asset to sell.
     * @param quantity The number of units to sell.
     * @return true if the sale was successful, false otherwise (e.g., not enough holdings).
     */
    public boolean sell(Asset asset, int quantity) {
        int currentQuantity = holdings.getOrDefault(asset.getSymbol(), 0);
        if (currentQuantity >= quantity) {
            cash += asset.getCurrentPrice() * quantity;
            holdings.put(asset.getSymbol(), currentQuantity - quantity);
            if (holdings.get(asset.getSymbol()) == 0) {
                holdings.remove(asset.getSymbol()); // Remove if quantity becomes zero
            }
            return true;
        }
        return false;
    }

    /**
     * Calculates the total net worth (cash + value of holdings).
     * @param market The current market to get asset prices.
     * @return The total net worth.
     */
    public double getNetWorth(Market market) {
        double netWorth = cash;
        for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
            Asset asset = market.getAsset(entry.getKey());
            if (asset != null) {
                netWorth += asset.getCurrentPrice() * entry.getValue();
            }
        }
        return netWorth;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Cash: $%.2f\n", cash));
        if (holdings.isEmpty()) {
            sb.append("Holdings: None\n");
        } else {
            sb.append("Holdings:\n");
            holdings.forEach((symbol, quantity) -> sb.append(String.format("  %s: %d units\n", symbol, quantity)));
        }
        return sb.toString();
    }
}

// --- 4. Player Classes (Human and AI) ---

/**
 * Abstract base class for players in the game.
 */
abstract class Player {
    protected String name;
    protected Portfolio portfolio;

    public Player(String name, double initialCash) {
        this.name = name;
        this.portfolio = new Portfolio(initialCash);
    }

    public String getName() { return name; }
    public Portfolio getPortfolio() { return portfolio; }

    /**
     * Makes trading decisions based on market conditions.
     * @param market The current market.
     */
    public abstract void makeTrade(Market market);
}

/**
 * Represents the human player, interacting via command-line.
 */
class HumanPlayer extends Player {
    private Scanner scanner;

    public HumanPlayer(String name, double initialCash, Scanner scanner) {
        super(name, initialCash);
        this.scanner = scanner;
    }

    @Override
    public void makeTrade(Market market) {
        // Human player trades are handled by direct user input in the main loop
        // This method is mostly a placeholder for consistency.
    }

    /**
     * Processes a user's trade command.
     * @param command The raw command string (e.g., "buy AAPL 10").
     * @param market The current market.
     * @return A message indicating the result of the trade.
     */
    public String processTradeCommand(String command, Market market) {
        String[] parts = command.split(" ");
        if (parts.length != 3) {
            return "Invalid trade command. Usage: buy <symbol> <quantity> or sell <symbol> <quantity>";
        }

        String action = parts[0].toLowerCase();
        String symbol = parts[1].toUpperCase();
        int quantity;
        try {
            quantity = Integer.parseInt(parts[2]);
            if (quantity <= 0) return "Quantity must be positive.";
        } catch (NumberFormatException e) {
            return "Invalid quantity. Must be a number.";
        }

        Asset asset = market.getAsset(symbol);
        if (asset == null) {
            return "Asset with symbol '" + symbol + "' not found.";
        }

        if ("buy".equals(action)) {
            if (portfolio.buy(asset, quantity)) {
                return String.format("Bought %d units of %s for $%.2f. Cash remaining: $%.2f",
                        quantity, symbol, asset.getCurrentPrice() * quantity, portfolio.getCash());
            } else {
                return String.format("Not enough cash to buy %d units of %s at $%.2f (Cost: $%.2f). You have $%.2f.",
                        quantity, symbol, asset.getCurrentPrice(), asset.getCurrentPrice() * quantity, portfolio.getCash());
            }
        } else if ("sell".equals(action)) {
            if (portfolio.sell(asset, quantity)) {
                return String.format("Sold %d units of %s for $%.2f. Cash: $%.2f",
                        quantity, symbol, asset.getCurrentPrice() * quantity, portfolio.getCash());
            } else {
                return String.format("You don't own %d units of %s. You have %d.",
                        quantity, symbol, portfolio.getHoldings().getOrDefault(symbol, 0));
            }
        } else {
            return "Unknown action. Use 'buy' or 'sell'.";
        }
    }
}

/**
 * Represents an AI player with a simple trading strategy.
 */
class AIPlayer extends Player {
    private Random random;

    public AIPlayer(String name, double initialCash) {
        super(name, initialCash);
        this.random = new Random();
    }

    @Override
    public void makeTrade(Market market) {
        // Simple AI strategy:
        // 1. Occasionally buy a random asset if market trend is positive or neutral.
        // 2. Occasionally sell a random holding if market trend is negative or neutral.
        // 3. Try to keep some cash for future opportunities.

        List<Asset> allAssets = market.getAllAssets();
        if (allAssets.isEmpty()) return;

        // Decide to trade (e.g., 50% chance each day)
        if (random.nextDouble() < 0.5) {
            // Check if AI has holdings to sell or cash to buy
            boolean canSell = !portfolio.getHoldings().isEmpty();
            boolean canBuy = portfolio.getCash() > 100; // Needs at least $100 to consider buying

            if (canBuy && (market.getGlobalMarketTrend() > -0.01 || random.nextDouble() < 0.3)) { // Buy if market isn't too bad or randomly
                Asset assetToBuy = allAssets.get(random.nextInt(allAssets.size()));
                int quantity = random.nextInt(5) + 1; // Buy 1-5 units
                if (portfolio.buy(assetToBuy, quantity)) {
                    System.out.printf("  [AI %s] Bought %d units of %s.\n", name, quantity, assetToBuy.getSymbol());
                }
            } else if (canSell && (market.getGlobalMarketTrend() < 0.01 || random.nextDouble() < 0.3)) { // Sell if market isn't too good or randomly
                List<String> ownedSymbols = new ArrayList<>(portfolio.getHoldings().keySet());
                if (!ownedSymbols.isEmpty()) {
                    String symbolToSell = ownedSymbols.get(random.nextInt(ownedSymbols.size()));
                    Asset assetToSell = market.getAsset(symbolToSell);
                    int ownedQuantity = portfolio.getHoldings().get(symbolToSell);
                    if (ownedQuantity > 0) {
                        int quantity = random.nextInt(ownedQuantity) + 1; // Sell 1 to ownedQuantity units
                        if (portfolio.sell(assetToSell, quantity)) {
                            System.out.printf("  [AI %s] Sold %d units of %s.\n", name, quantity, assetToSell.getSymbol());
                        }
                    }
                }
            }
        }
    }
}

// --- 5. Game Engine ---

/**
 * The main class that orchestrates the simulation game.
 */
public class FinancialMarketGame {
    private Market market;
    private HumanPlayer humanPlayer;
    private List<AIPlayer> aiPlayers;
    private ScheduledExecutorService scheduler;
    private Scanner scanner;
    private int gameDay;
    private volatile boolean running = true;

    public FinancialMarketGame() {
        this.market = new Market();
        this.scanner = new Scanner(System.in);
        this.humanPlayer = new HumanPlayer("You", 10000.0, scanner); // Starting with $10,000
        this.aiPlayers = new ArrayList<>();
        aiPlayers.add(new AIPlayer("AI Trader 1", 9500.0));
        aiPlayers.add(new AIPlayer("AI Trader 2", 10500.0));
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.gameDay = 0;
    }

    public void startGame() {
        System.out.println("--- Welcome to the Financial Market Simulation Game! ---");
        System.out.println("Your goal is to grow your portfolio and outperform the AI traders.");
        System.out.println("You start with $" + String.format("%.2f", humanPlayer.getPortfolio().getCash()) + " cash.");
        printHelp();

        // Start the game loop
        scheduler.scheduleAtFixedRate(this::gameLoop, 0, 5, TimeUnit.SECONDS); // Update every 5 seconds
        handleUserInput(); // Handle user input concurrently
    }

    private void gameLoop() {
        if (!running) return;

        gameDay++;
        System.out.println("\n--- Day " + gameDay + " --- " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));

        market.updateMarket(); // Update all asset prices and generate events
        aiPlayers.forEach(ai -> ai.makeTrade(market)); // AI players make their moves

        displayMarketSummary();
        displayPlayerPortfolio();
        displayAIPlayerNetWorths();

        System.out.print("\n> "); // Reprint prompt after market update
    }

    private void handleUserInput() {
        while (running) {
            String command = scanner.nextLine().trim();
            if ("exit".equalsIgnoreCase(command)) {
                running = false;
                break;
            } else if ("help".equalsIgnoreCase(command)) {
                printHelp();
            } else if ("market".equalsIgnoreCase(command)) {
                displayMarketSummary();
            } else if ("portfolio".equalsIgnoreCase(command)) {
                displayPlayerPortfolio();
            } else if (command.startsWith("buy") || command.startsWith("sell")) {
                String result = humanPlayer.processTradeCommand(command, market);
                System.out.println(result);
            } else {
                System.out.println("Unknown command. Type 'help' for options.");
            }
            if (running) System.out.print("> ");
        }
    }

    private void displayMarketSummary() {
        System.out.println("\n--- Market Summary (Day " + gameDay + ") ---");
        System.out.printf("Global Market Trend: %+.2f%%\n", market.getGlobalMarketTrend() * 100);
        System.out.println("Assets:");
        market.getAllAssets().forEach(asset ->
            System.out.printf("  %s (%s): $%.2f\n", asset.getName(), asset.getSymbol(), asset.getCurrentPrice())
        );
    }

    private void displayPlayerPortfolio() {
        System.out.println("\n--- Your Portfolio ---");
        System.out.println(humanPlayer.getPortfolio());
        System.out.printf("Net Worth: $%.2f\n", humanPlayer.getPortfolio().getNetWorth(market));
    }

    private void displayAIPlayerNetWorths() {
        System.out.println("\n--- AI Competitors ---");
        aiPlayers.forEach(ai ->
            System.out.printf("  %s Net Worth: $%.2f\n", ai.getName(), ai.getPortfolio().getNetWorth(market))
        );
    }

    private void printHelp() {
        System.out.println("\n--- Commands ---");
        System.out.println("  buy <symbol> <quantity>   - Purchase assets (e.g., buy AAPL 10)");
        System.out.println("  sell <symbol> <quantity>  - Sell assets (e.g., sell GOOG 5)");
        System.out.println("  market                    - View current market prices and trend.");
        System.out.println("  portfolio                 - View your current cash and holdings.");
        System.out.println("  help                      - Display this help message.");
        System.out.println("  exit                      - Quit the game.");
        System.out.println("----------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Financial Market Game ---");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        scanner.close();
        System.out.println("Game over. Thanks for playing!");
    }

    public static void main(String[] args) {
        FinancialMarketGame game = new FinancialMarketGame();
        try {
            game.startGame();
        } finally {
            game.shutdown(); // Ensure proper shutdown even if exceptions occur
        }
    }
}