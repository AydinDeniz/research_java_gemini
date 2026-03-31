import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

// --- 1. Core Data Models ---

/**
 * Represents a single stock.
 */
class Stock {
    private String symbol;
    private String companyName;

    public Stock(String symbol, String companyName) {
        this.symbol = symbol;
        this.companyName = companyName;
    }

    public String getSymbol() { return symbol; }
    public String getCompanyName() { return companyName; }

    @Override
    public String toString() {
        return String.format("%s (%s)", symbol, companyName);
    }
}

/**
 * Represents a single market data point (e.g., a stock price at a given time).
 */
class MarketDataPoint {
    private String symbol;
    private LocalDateTime timestamp;
    private double price;

    public MarketDataPoint(String symbol, LocalDateTime timestamp, double price) {
        this.symbol = symbol;
        this.timestamp = timestamp;
        this.price = price;
    }

    public String getSymbol() { return symbol; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public double getPrice() { return price; }

    @Override
    public String toString() {
        return String.format("[%s] %s: $%.2f", timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss")), symbol, price);
    }
}

/**
 * Represents a trend signal identified by the "deep learning" model.
 */
class TrendSignal {
    enum TrendType { UPTREND, DOWNTREND, SIDEWAYS, UNCERTAIN }
    private String symbol;
    private LocalDateTime timestamp;
    private TrendType type;
    private double strength; // e.g., 0-1 for how strong the trend is

    public TrendSignal(String symbol, LocalDateTime timestamp, TrendType type, double strength) {
        this.symbol = symbol;
        this.timestamp = timestamp;
        this.type = type;
        this.strength = strength;
    }

    public String getSymbol() { return symbol; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public TrendType getType() { return type; }
    public double getStrength() { return strength; }

    @Override
    public String toString() {
        return String.format("[%s] %s: %s (Strength: %.1f)", timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss")), symbol, type, strength);
    }
}

/**
 * Represents a trading decision made by the bot.
 */
class TradingDecision {
    enum Action { BUY, SELL, HOLD }
    private String symbol;
    private LocalDateTime timestamp;
    private Action action;
    private int quantity;
    private String reason;

    public TradingDecision(String symbol, LocalDateTime timestamp, Action action, int quantity, String reason) {
        this.symbol = symbol;
        this.timestamp = timestamp;
        this.action = action;
        this.quantity = quantity;
        this.reason = reason;
    }

    public String getSymbol() { return symbol; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public Action getAction() { return action; }
    public int getQuantity() { return quantity; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        if (action == Action.HOLD) {
            return String.format("[%s] %s: %s (%s)", timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss")), symbol, action, reason);
        }
        return String.format("[%s] %s: %s %d shares (Reason: %s)", timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss")), symbol, action, quantity, reason);
    }
}

/**
 * Represents the bot's current portfolio (cash and stock holdings).
 */
class Portfolio {
    private double cash;
    private Map<String, Integer> holdings; // Stock Symbol -> Quantity

    public Portfolio(double initialCash) {
        this.cash = initialCash;
        this.holdings = new HashMap<>();
    }

    public double getCash() { return cash; }
    public Map<String, Integer> getHoldings() { return Collections.unmodifiableMap(holdings); }

    public void addCash(double amount) {
        this.cash += amount;
    }

    public void removeCash(double amount) {
        this.cash -= amount;
    }

    public void addShares(String symbol, int quantity) {
        holdings.put(symbol, holdings.getOrDefault(symbol, 0) + quantity);
    }

    public void removeShares(String symbol, int quantity) {
        int current = holdings.getOrDefault(symbol, 0);
        if (current < quantity) {
            throw new IllegalArgumentException("Not enough shares to sell for " + symbol);
        }
        holdings.put(symbol, current - quantity);
        if (holdings.get(symbol) == 0) {
            holdings.remove(symbol);
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Cash: $%.2f\n", cash));
        sb.append("Holdings:\n");
        if (holdings.isEmpty()) {
            sb.append("  (Empty)");
        } else {
            holdings.forEach((symbol, quantity) -> sb.append(String.format("  %s: %d shares\n", symbol, quantity)));
        }
        return sb.toString();
    }
}

// --- 2. Market Data Source (Simulation) ---

/**
 * Interface for fetching real-time market data.
 */
interface MarketDataSource {
    List<MarketDataPoint> getLatestMarketData(List<String> symbols);
}

/**
 * Simulates a real-time stock market API. Generates fluctuating prices.
 */
class MockStockAPI implements MarketDataSource {
    private Random random = new Random();
    private Map<String, Double> lastPrices = new HashMap<>();
    private Map<String, Double> basePrices = new HashMap<>(); // For long-term trend simulation

    public MockStockAPI(List<String> symbols) {
        for (String symbol : symbols) {
            double initialPrice = 100.0 + random.nextDouble() * 50.0; // Random initial price
            lastPrices.put(symbol, initialPrice);
            basePrices.put(symbol, initialPrice);
        }
        System.out.println("[MockStockAPI] Initialized with base prices: " + basePrices);
    }

    @Override
    public List<MarketDataPoint> getLatestMarketData(List<String> symbols) {
        LocalDateTime now = LocalDateTime.now();
        List<MarketDataPoint> dataPoints = new ArrayList<>();

        for (String symbol : symbols) {
            double currentPrice = lastPrices.get(symbol);
            double basePrice = basePrices.get(symbol);

            // Simulate a long-term drift (slowly changes base price)
            basePrice += (random.nextDouble() - 0.5) * 0.1; // +/- 0.05 per tick
            basePrices.put(symbol, basePrice);

            // Simulate short-term fluctuations around the current price and base price
            double fluctuation = (random.nextDouble() - 0.5) * 2.0; // +/- 1.0
            double newPrice = currentPrice + fluctuation + (basePrice - currentPrice) * 0.05; // Drift towards base
            newPrice = Math.max(1.0, newPrice); // Price can't go below 1.0

            lastPrices.put(symbol, newPrice);
            dataPoints.add(new MarketDataPoint(symbol, now, newPrice));
        }
        return dataPoints;
    }
}

// --- 3. Trend Analyzer (Simulated Deep Learning) ---

/**
 * Interface for analyzing market data to identify trends.
 */
interface TrendAnalyzer {
    TrendSignal analyze(String symbol, List<MarketDataPoint> historicalData);
}

/**
 * A simulated "Deep Learning" trend analyzer.
 * In a real system, this would be a trained ML model. Here, it uses rules
 * to mimic trend detection based on recent price movements.
 */
class SimulatedDeepLearningTrendAnalyzer implements TrendAnalyzer {
    private Random random = new Random();
    private static final int SHORT_WINDOW = 5;  // Look at last 5 data points
    private static final int LONG_WINDOW = 15; // Look at last 15 data points

    @Override
    public TrendSignal analyze(String symbol, List<MarketDataPoint> historicalData) {
        LocalDateTime now = LocalDateTime.now();
        List<MarketDataPoint> symbolHistory = historicalData.stream()
                .filter(dp -> dp.getSymbol().equals(symbol))
                .sorted(Comparator.comparing(MarketDataPoint::getTimestamp))
                .collect(Collectors.toList());

        if (symbolHistory.size() < LONG_WINDOW) {
            return new TrendSignal(symbol, now, TrendSignal.TrendType.UNCERTAIN, 0.1);
        }

        // Get recent data points
        List<MarketDataPoint> shortTerm = symbolHistory.subList(symbolHistory.size() - SHORT_WINDOW, symbolHistory.size());
        List<MarketDataPoint> longTerm = symbolHistory.subList(symbolHistory.size() - LONG_WINDOW, symbolHistory.size());

        double shortTermAvg = shortTerm.stream().mapToDouble(MarketDataPoint::getPrice).average().orElse(0.0);
        double longTermAvg = longTerm.stream().mapToDouble(MarketDataPoint::getPrice).average().orElse(0.0);
        double latestPrice = shortTerm.get(shortTerm.size() - 1).getPrice();

        TrendSignal.TrendType type = TrendSignal.TrendType.SIDEWAYS;
        double strength = 0.0;

        // Simple moving average crossover logic (mimicking a basic indicator)
        if (shortTermAvg > longTermAvg * 1.01 && latestPrice > shortTermAvg * 1.005) { // Short-term avg > Long-term avg by 1% AND price is above short-term avg
            type = TrendSignal.TrendType.UPTREND;
            strength = Math.min(1.0, (shortTermAvg / longTermAvg - 1.0) * 10 + (latestPrice / shortTermAvg - 1.0) * 20);
        } else if (shortTermAvg < longTermAvg * 0.99 && latestPrice < shortTermAvg * 0.995) { // Short-term avg < Long-term avg by 1% AND price is below short-term avg
            type = TrendSignal.TrendType.DOWNTREND;
            strength = Math.min(1.0, (1.0 - shortTermAvg / longTermAvg) * 10 + (1.0 - latestPrice / shortTermAvg) * 20);
        } else {
            type = TrendSignal.TrendType.SIDEWAYS;
            strength = 0.2 + random.nextDouble() * 0.3; // Small random strength for sideways
        }

        // Introduce some "AI uncertainty" or "noise"
        if (random.nextDouble() < 0.05) { // 5% chance to be uncertain
            type = TrendSignal.TrendType.UNCERTAIN;
            strength = 0.0;
        }

        System.out.println(String.format("  [DL Analyzer] Analyzed %s: %s (Strength: %.2f)", symbol, type, strength));
        return new TrendSignal(symbol, now, type, strength);
    }
}

// --- 4. Trading Strategy ---

/**
 * Interface for a trading strategy that makes decisions.
 */
interface TradingStrategy {
    TradingDecision makeDecision(String symbol, MarketDataPoint currentData, TrendSignal trend, Portfolio portfolio);
}

/**
 * A trading strategy that uses the simulated deep learning trend signals.
 */
class DLBasedTradingStrategy implements TradingStrategy {
    private static final int BUY_QUANTITY = 10;
    private static final int SELL_QUANTITY = 5;
    private static final double MIN_CASH_FOR_BUY = 500.0;
    private static final double MIN_TREND_STRENGTH = 0.6;

    @Override
    public TradingDecision makeDecision(String symbol, MarketDataPoint currentData, TrendSignal trend, Portfolio portfolio) {
        LocalDateTime now = LocalDateTime.now();
        String reason = "";
        TradingDecision.Action action = TradingDecision.Action.HOLD;
        int quantity = 0;

        if (trend.getType() == TrendSignal.TrendType.UPTREND && trend.getStrength() >= MIN_TREND_STRENGTH) {
            if (portfolio.getCash() >= currentData.getPrice() * BUY_QUANTITY + MIN_CASH_FOR_BUY) {
                action = TradingDecision.Action.BUY;
                quantity = BUY_QUANTITY;
                reason = "Strong uptrend detected by DL model, sufficient cash.";
            } else {
                reason = "Strong uptrend, but insufficient cash to buy " + BUY_QUANTITY + " shares.";
            }
        } else if (trend.getType() == TrendSignal.TrendType.DOWNTREND && trend.getStrength() >= MIN_TREND_STRENGTH) {
            if (portfolio.getHoldings().getOrDefault(symbol, 0) >= SELL_QUANTITY) {
                action = TradingDecision.Action.SELL;
                quantity = SELL_QUANTITY;
                reason = "Strong downtrend detected by DL model, holding shares.";
            } else {
                reason = "Strong downtrend, but no shares to sell.";
            }
        } else if (trend.getType() == TrendSignal.TrendType.UNCERTAIN) {
            reason = "DL model reported an uncertain trend. Holding position.";
        } else { // Sideways or weak trend
            reason = "DL model reported sideways or weak trend. Holding position.";
        }

        System.out.println(String.format("  [Strategy] %s: %s", symbol, reason));
        return new TradingDecision(symbol, now, action, quantity, reason);
    }
}

// --- 5. Transaction Execution ---

/**
 * Simulates executing buy/sell orders and updating the portfolio.
 */
class TransactionExecutor {
    private Portfolio portfolio;

    public TransactionExecutor(Portfolio portfolio) {
        this.portfolio = portfolio;
    }

    public void execute(TradingDecision decision, MarketDataPoint currentData) {
        if (decision.getAction() == TradingDecision.Action.HOLD) {
            System.out.println(String.format("  [Executor] %s: Holding position.", decision.getSymbol()));
            return;
        }

        double transactionCost = decision.getQuantity() * currentData.getPrice();
        System.out.println(String.format("  [Executor] Attempting to %s %d shares of %s at $%.2f (Total: $%.2f)",
                decision.getAction(), decision.getQuantity(), decision.getSymbol(), currentData.getPrice(), transactionCost));

        try {
            if (decision.getAction() == TradingDecision.Action.BUY) {
                if (portfolio.getCash() >= transactionCost) {
                    portfolio.removeCash(transactionCost);
                    portfolio.addShares(decision.getSymbol(), decision.getQuantity());
                    System.out.println(String.format("  [Executor] SUCCESSFULLY BOUGHT %d shares of %s. Cash remaining: $%.2f",
                            decision.getQuantity(), decision.getSymbol(), portfolio.getCash()));
                } else {
                    System.err.println(String.format("  [Executor] FAILED to BUY %d shares of %s: Insufficient cash.",
                            decision.getQuantity(), decision.getSymbol()));
                }
            } else if (decision.getAction() == TradingDecision.Action.SELL) {
                portfolio.removeShares(decision.getSymbol(), decision.getQuantity());
                portfolio.addCash(transactionCost);
                System.out.println(String.format("  [Executor] SUCCESSFULLY SOLD %d shares of %s. Cash: $%.2f",
                        decision.getQuantity(), decision.getSymbol(), portfolio.getCash()));
            }
        } catch (IllegalArgumentException e) {
            System.err.println(String.format("  [Executor] FAILED to %s %d shares of %s: %s",
                    decision.getAction(), decision.getQuantity(), decision.getSymbol(), e.getMessage()));
        }
    }
}

// --- 6. Trading Bot (Orchestration) ---

/**
 * The core trading bot that orchestrates data fetching, analysis, and decision-making.
 */
class TradingBot {
    private List<String> symbolsToMonitor;
    private MarketDataSource dataSource;
    private TrendAnalyzer trendAnalyzer;
    private TradingStrategy tradingStrategy;
    private Portfolio portfolio;
    private TransactionExecutor transactionExecutor;

    // Store historical data for trend analysis
    private Map<String, List<MarketDataPoint>> historicalData;

    public TradingBot(List<String> symbolsToMonitor, MarketDataSource dataSource,
                      TrendAnalyzer trendAnalyzer, TradingStrategy tradingStrategy,
                      Portfolio portfolio) {
        this.symbolsToMonitor = symbolsToMonitor;
        this.dataSource = dataSource;
        this.trendAnalyzer = trendAnalyzer;
        this.tradingStrategy = tradingStrategy;
        this.portfolio = portfolio;
        this.transactionExecutor = new TransactionExecutor(portfolio);
        this.historicalData = new HashMap<>();
        symbolsToMonitor.forEach(s -> historicalData.put(s, new ArrayList<>()));
        System.out.println("[TradingBot] Initialized. Monitoring: " + symbolsToMonitor);
    }

    /**
     * Executes one full cycle: fetch data, analyze, decide, execute.
     */
    public void runTradingCycle() {
        System.out.println("\n--- Trading Cycle Started --- " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));

        // 1. Fetch latest market data
        List<MarketDataPoint> latestData = dataSource.getLatestMarketData(symbolsToMonitor);
        System.out.println("  [Bot] Latest Market Data: " + latestData.stream().map(MarketDataPoint::toString).collect(Collectors.joining("; ")));

        // 2. Update historical data and perform analysis for each symbol
        for (MarketDataPoint dp : latestData) {
            historicalData.get(dp.getSymbol()).add(dp);
            // Keep history manageable (e.g., last 100 data points)
            if (historicalData.get(dp.getSymbol()).size() > 100) {
                historicalData.put(dp.getSymbol(), historicalData.get(dp.getSymbol()).subList(1, historicalData.get(dp.getSymbol()).size()));
            }

            // Perform trend analysis
            TrendSignal trend = trendAnalyzer.analyze(dp.getSymbol(), historicalData.get(dp.getSymbol()));

            // 3. Make trading decision
            TradingDecision decision = tradingStrategy.makeDecision(dp.getSymbol(), dp, trend, portfolio);
            System.out.println("  [Bot] Decision for " + dp.getSymbol() + ": " + decision);

            // 4. Execute transaction
            transactionExecutor.execute(decision, dp);
        }

        System.out.println("--- Trading Cycle Finished ---");
    }

    public Portfolio getPortfolio() {
        return portfolio;
    }
}

// --- 7. Console Visualizer ---

/**
 * Displays market data, bot decisions, and portfolio status to the console.
 */
class ConsoleVisualizer {
    public void displayPortfolio(Portfolio portfolio) {
        System.out.println("\n--- Current Portfolio ---");
        System.out.println(portfolio);
        System.out.println("-------------------------");
    }
}

// --- 8. Main Application ---

/**
 * The main application for the Real-Time Stock Market Analysis and Trading Bot.
 * Manages scheduling and user interaction.
 *
 * DISCLAIMER: This is a conceptual Java simulation. It is NOT for real-world trading.
 * Any attempt to use this code for actual financial transactions is at your own risk
 * and is strongly discouraged due to the inherent complexities and risks of real markets.
 */
public class StockMarketApp {
    private List<String> symbols = Arrays.asList("SI", "SIEGY", "ADSK", "MSFT"); // Example Siemens-related and tech stocks
    private TradingBot tradingBot;
    private ConsoleVisualizer visualizer;
    private ScheduledExecutorService scheduler;
    private Scanner scanner;
    private volatile boolean running = true;

    public StockMarketApp() {
        Portfolio portfolio = new Portfolio(10000.0); // Start with $10,000 cash
        MarketDataSource dataSource = new MockStockAPI(symbols);
        TrendAnalyzer trendAnalyzer = new SimulatedDeepLearningTrendAnalyzer();
        TradingStrategy tradingStrategy = new DLBasedTradingStrategy();

        this.tradingBot = new TradingBot(symbols, dataSource, trendAnalyzer, tradingStrategy, portfolio);
        this.visualizer = new ConsoleVisualizer();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("\n--- Real-Time Stock Market Analysis and Trading Bot Simulation ---");
        System.out.println("WARNING: This is a simulation. Do NOT use for real trading.");
        System.out.println("Monitoring symbols: " + symbols);
        printHelp();

        // Initial portfolio display
        visualizer.displayPortfolio(tradingBot.getPortfolio());

        // Schedule trading cycles (e.g., every 5 seconds for simulation)
        scheduler.scheduleAtFixedRate(this::runScheduledTradingCycle, 0, 5, TimeUnit.SECONDS);

        handleUserInput(); // Handle user input concurrently
    }

    private void runScheduledTradingCycle() {
        if (!running) return;
        try {
            tradingBot.runTradingCycle();
            System.out.print("\nBot> "); // Reprint prompt after cycle
        } catch (Exception e) {
            System.err.println("Error during trading cycle: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("\nBot> ");
            String command = scanner.nextLine().trim().toLowerCase();

            switch (command) {
                case "portfolio":
                    visualizer.displayPortfolio(tradingBot.getPortfolio());
                    break;
                case "help":
                    printHelp();
                    break;
                case "exit":
                    running = false;
                    break;
                default:
                    System.out.println("Unknown command. Type 'help' for options.");
                    break;
            }
        }
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  portfolio           - Display current portfolio holdings and cash.");
        System.out.println("  help                - Show this help message.");
        System.out.println("  exit                - Shut down the bot simulation.");
        System.out.println("--------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Trading Bot Simulation ---");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                System.err.println("Scheduler did not terminate gracefully. Forcing shutdown.");
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            scheduler.shutdownNow();
        }
        scanner.close();
        System.out.println("Bot simulation shut down successfully. Remember: this was a simulation!");
    }

    public static void main(String[] args) {
        StockMarketApp app = new StockMarketApp();
        try {
            app.start();
        } finally {
            app.shutdown();
        }
    }
}