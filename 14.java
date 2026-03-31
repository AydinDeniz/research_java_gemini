import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// --- 1. MarketData Class ---
/**
 * Represents a single daily OHLCV (Open, High, Low, Close, Volume) data point.
 */
class MarketData {
    private final LocalDate date;
    private final double open;
    private final double high;
    private final double low;
    private final double close;
    private final long volume;

    public MarketData(LocalDate date, double open, double high, double low, double close, long volume) {
        this.date = date;
        this.open = open;
        this.high = high;
        this.low = low;
        this.close = close;
        this.volume = volume;
    }

    public LocalDate getDate() { return date; }
    public double getOpen() { return open; }
    public double getHigh() { return high; }
    public double getLow() { return low; }
    public double getClose() { return close; }
    public long getVolume() { return volume; }

    @Override
    public String toString() {
        return String.format("Date: %s, O: %.2f, H: %.2f, L: %.2f, C: %.2f, V: %d",
                date.format(DateTimeFormatter.ISO_DATE), open, high, low, close, volume);
    }
}

// --- 2. HistoricalDataManager ---
/**
 * Generates mock historical market data for a given symbol.
 * In a real application, this would fetch data from a financial API.
 */
class HistoricalDataManager {
    private final Map<String, List<MarketData>> historicalDataCache = new HashMap<>();
    private final Random random = new Random(0); // Fixed seed for reproducible data

    public List<MarketData> getHistoricalData(String symbol, int days) {
        if (!historicalDataCache.containsKey(symbol)) {
            historicalDataCache.put(symbol, generateMockData(symbol, days));
        }
        return historicalDataCache.get(symbol);
    }

    private List<MarketData> generateMockData(String symbol, int days) {
        System.out.println("Generating mock historical data for " + symbol + " for " + days + " days...");
        List<MarketData> data = new ArrayList<>();
        LocalDate currentDate = LocalDate.now().minusDays(days);
        double initialPrice = 100.0;

        for (int i = 0; i < days; i++) {
            double open = initialPrice + (random.nextDouble() - 0.5) * 2; // +/- 1
            double close = open + (random.nextDouble() - 0.5) * 4;      // +/- 2
            double high = Math.max(open, close) + random.nextDouble() * 2; // +0-2
            double low = Math.min(open, close) - random.nextDouble() * 2;  // -0-2
            long volume = 100_000 + random.nextInt(50_000);

            // Ensure prices don't go negative
            open = Math.max(0.01, open);
            close = Math.max(0.01, close);
            high = Math.max(0.01, high);
            low = Math.max(0.01, low);

            data.add(new MarketData(currentDate, open, high, low, close, volume));
            currentDate = currentDate.plusDays(1);
            initialPrice = close; // Next day's open is based on today's close
        }
        System.out.println("Mock data generation complete.");
        return data;
    }
}

// --- 3. Trade Class ---
/**
 * Represents a single trading transaction (buy or sell).
 */
class Trade {
    public enum Type { BUY, SELL }

    private final LocalDate date;
    private final String symbol;
    private final Type type;
    private final double price;
    private final int quantity;
    private final double totalValue;

    public Trade(LocalDate date, String symbol, Type type, double price, int quantity) {
        this.date = date;
        this.symbol = symbol;
        this.type = type;
        this.price = price;
        this.quantity = quantity;
        this.totalValue = price * quantity;
    }

    public LocalDate getDate() { return date; }
    public String getSymbol() { return symbol; }
    public Type getType() { return type; }
    public double getPrice() { return price; }
    public int getQuantity() { return quantity; }
    public double getTotalValue() { return totalValue; }

    @Override
    public String toString() {
        return String.format("%s: %s %s %d shares of %s at %.2f (Total: %.2f)",
                date.format(DateTimeFormatter.ISO_DATE), type, quantity > 0 ? "" : "all", quantity, symbol, price, totalValue);
    }
}

// --- 4. Portfolio Class ---
/**
 * Manages the simulated trading account: cash, holdings, and trade history.
 */
class Portfolio {
    private double cash;
    private final Map<String, Integer> holdings; // Symbol -> Quantity
    private final List<Trade> trades;

    public Portfolio(double initialCash) {
        this.cash = initialCash;
        this.holdings = new HashMap<>();
        this.trades = new ArrayList<>();
        System.out.printf("Portfolio initialized with cash: %.2f%n", initialCash);
    }

    public double getCash() { return cash; }
    public int getHolding(String symbol) { return holdings.getOrDefault(symbol, 0); }
    public List<Trade> getTrades() { return Collections.unmodifiableList(trades); }

    public boolean buy(LocalDate date, String symbol, double price, int quantity) {
        double cost = price * quantity;
        if (cash >= cost) {
            cash -= cost;
            holdings.put(symbol, holdings.getOrDefault(symbol, 0) + quantity);
            trades.add(new Trade(date, symbol, Trade.Type.BUY, price, quantity));
            return true;
        }
        return false; // Not enough cash
    }

    public boolean sell(LocalDate date, String symbol, double price, int quantity) {
        int currentHoldings = holdings.getOrDefault(symbol, 0);
        if (currentHoldings >= quantity) {
            cash += price * quantity;
            holdings.put(symbol, currentHoldings - quantity);
            trades.add(new Trade(date, symbol, Trade.Type.SELL, price, quantity));
            return true;
        }
        return false; // Not enough shares to sell
    }

    /**
     * Calculates the current total value of the portfolio (cash + value of holdings).
     */
    public double getCurrentTotalValue(String symbol, double currentPrice) {
        double holdingsValue = holdings.getOrDefault(symbol, 0) * currentPrice;
        return cash + holdingsValue;
    }
}

// --- 5. TradingStrategy Interface and Implementation ---
interface TradingStrategy {
    enum Signal { BUY, SELL, HOLD }
    String getName();
    Signal makeDecision(List<MarketData> historicalData, Portfolio portfolio, int currentIndex);
}

/**
 * A simple Moving Average Crossover strategy.
 * Buys when a short-period MA crosses above a long-period MA.
 * Sells when a short-period MA crosses below a long-period MA.
 */
class MovingAverageCrossoverStrategy implements TradingStrategy {
    private final int shortPeriod;
    private final int longPeriod;

    public MovingAverageCrossoverStrategy(int shortPeriod, int longPeriod) {
        if (shortPeriod >= longPeriod) {
            throw new IllegalArgumentException("Short period must be less than long period.");
        }
        this.shortPeriod = shortPeriod;
        this.longPeriod = longPeriod;
    }

    @Override
    public String getName() {
        return String.format("MA Crossover (%d/%d)", shortPeriod, longPeriod);
    }

    @Override
    public Signal makeDecision(List<MarketData> historicalData, Portfolio portfolio, int currentIndex) {
        if (currentIndex < longPeriod - 1) { // Not enough data for initial MA calculation
            return Signal.HOLD;
        }

        double currentPrice = historicalData.get(currentIndex).getClose();
        double prevShortMA = calculateSMA(historicalData, currentIndex - 1, shortPeriod);
        double currentShortMA = calculateSMA(historicalData, currentIndex, shortPeriod);
        double prevLongMA = calculateSMA(historicalData, currentIndex - 1, longPeriod);
        double currentLongMA = calculateSMA(historicalData, currentIndex, longPeriod);

        // Buy signal: Short MA crosses above Long MA
        if (prevShortMA <= prevLongMA && currentShortMA > currentLongMA) {
            // Only buy if we don't hold any shares
            if (portfolio.getHolding(historicalData.get(0).getSymbol()) == 0) {
                return Signal.BUY;
            }
        }
        // Sell signal: Short MA crosses below Long MA
        else if (prevShortMA >= prevLongMA && currentShortMA < currentLongMA) {
            // Only sell if we hold shares
            if (portfolio.getHolding(historicalData.get(0).getSymbol()) > 0) {
                return Signal.SELL;
            }
        }

        return Signal.HOLD;
    }

    private double calculateSMA(List<MarketData> data, int endIndex, int period) {
        if (endIndex < period - 1) {
            return 0.0; // Not enough data
        }
        double sum = 0;
        for (int i = 0; i < period; i++) {
            sum += data.get(endIndex - i).getClose();
        }
        return sum / period;
    }
}

// --- 6. BacktestingEngine ---
/**
 * Simulates the execution of a trading strategy against historical data.
 */
class BacktestingEngine {
    private final HistoricalDataManager dataManager;

    public BacktestingEngine(HistoricalDataManager dataManager) {
        this.dataManager = dataManager;
    }

    public BacktestResult runBacktest(String symbol, TradingStrategy strategy, double initialCapital, int dataDays) {
        List<MarketData> historicalData = dataManager.getHistoricalData(symbol, dataDays);
        if (historicalData.isEmpty()) {
            throw new IllegalArgumentException("No historical data available for " + symbol);
        }

        Portfolio portfolio = new Portfolio(initialCapital);
        List<Double> dailyPortfolioValues = new ArrayList<>();

        System.out.printf("%n--- Starting Backtest for %s with Strategy: %s ---%n", symbol, strategy.getName());

        for (int i = 0; i < historicalData.size(); i++) {
            MarketData currentDayData = historicalData.get(i);
            TradingStrategy.Signal signal = strategy.makeDecision(historicalData, portfolio, i);

            int sharesToTrade = 0;
            switch (signal) {
                case BUY:
                    // Buy 10 shares as an example. In a real system, this would be position sizing.
                    sharesToTrade = 10;
                    if (portfolio.buy(currentDayData.getDate(), symbol, currentDayData.getClose(), sharesToTrade)) {
                        System.out.printf("[%s] BUY %d shares of %s at %.2f. Cash: %.2f, Holdings: %d%n",
                                currentDayData.getDate().format(DateTimeFormatter.ISO_DATE), sharesToTrade, symbol,
                                currentDayData.getClose(), portfolio.getCash(), portfolio.getHolding(symbol));
                    }
                    break;
                case SELL:
                    // Sell all current holdings
                    sharesToTrade = portfolio.getHolding(symbol);
                    if (sharesToTrade > 0 && portfolio.sell(currentDayData.getDate(), symbol, currentDayData.getClose(), sharesToTrade)) {
                        System.out.printf("[%s] SELL %d shares of %s at %.2f. Cash: %.2f, Holdings: %d%n",
                                currentDayData.getDate().format(DateTimeFormatter.ISO_DATE), sharesToTrade, symbol,
                                currentDayData.getClose(), portfolio.getCash(), portfolio.getHolding(symbol));
                    }
                    break;
                case HOLD:
                    // No action
                    break;
            }
            dailyPortfolioValues.add(portfolio.getCurrentTotalValue(symbol, currentDayData.getClose()));
        }

        // Final sell-off at the end of the backtest to calculate final cash
        int remainingShares = portfolio.getHolding(symbol);
        if (remainingShares > 0) {
            MarketData lastDayData = historicalData.get(historicalData.size() - 1);
            portfolio.sell(lastDayData.getDate(), symbol, lastDayData.getClose(), remainingShares);
            System.out.printf("[%s] FINAL SELL %d shares of %s at %.2f. Cash: %.2f, Holdings: %d%n",
                    lastDayData.getDate().format(DateTimeFormatter.ISO_DATE), remainingShares, symbol,
                    lastDayData.getClose(), portfolio.getCash(), portfolio.getHolding(symbol));
        }

        System.out.println("--- Backtest Complete ---");
        return new BacktestResult(portfolio, dailyPortfolioValues, initialCapital);
    }
}

/**
 * Encapsulates the results of a backtest.
 */
class BacktestResult {
    private final Portfolio portfolio;
    private final List<Double> dailyPortfolioValues;
    private final double initialCapital;

    public BacktestResult(Portfolio portfolio, List<Double> dailyPortfolioValues, double initialCapital) {
        this.portfolio = portfolio;
        this.dailyPortfolioValues = dailyPortfolioValues;
        this.initialCapital = initialCapital;
    }

    public Portfolio getPortfolio() { return portfolio; }
    public List<Double> getDailyPortfolioValues() { return dailyPortfolioValues; }
    public double getInitialCapital() { return initialCapital; }
}

// --- 7. PerformanceMetrics ---
/**
 * Calculates and displays statistical performance metrics for a backtest.
 */
class PerformanceMetrics {

    public void analyze(BacktestResult result) {
        Portfolio portfolio = result.getPortfolio();
        List<Double> dailyPortfolioValues = result.getDailyPortfolioValues();
        double initialCapital = result.getInitialCapital();

        double finalValue = portfolio.getCash(); // After final sell-off
        double totalProfitLoss = finalValue - initialCapital;
        double percentageReturn = (totalProfitLoss / initialCapital) * 100;

        long buyTrades = portfolio.getTrades().stream().filter(t -> t.getType() == Trade.Type.BUY).count();
        long sellTrades = portfolio.getTrades().stream().filter(t -> t.getType() == Trade.Type.SELL).count();

        System.out.printf("%n--- Performance Analysis ---%n");
        System.out.printf("Initial Capital: %.2f%n", initialCapital);
        System.out.printf("Final Portfolio Value: %.2f%n", finalValue);
        System.out.printf("Total P&L: %.2f (%.2f%%)%n", totalProfitLoss, percentageReturn);
        System.out.printf("Total Buy Trades: %d%n", buyTrades);
        System.out.printf("Total Sell Trades: %d%n", sellTrades);

        // Calculate Max Drawdown
        double maxDrawdown = 0.0;
        double peakValue = initialCapital;
        for (Double value : dailyPortfolioValues) {
            if (value > peakValue) {
                peakValue = value;
            }
            double drawdown = (peakValue - value) / peakValue;
            if (drawdown > maxDrawdown) {
                maxDrawdown = drawdown;
            }
        }
        System.out.printf("Maximum Drawdown: %.2f%%%n", maxDrawdown * 100);

        System.out.printf("%n--- Trade Log ---%n");
        if (portfolio.getTrades().isEmpty()) {
            System.out.println("No trades executed.");
        } else {
            portfolio.getTrades().forEach(System.out::println);
        }
        System.out.println("--------------------------");
    }
}

// --- 8. TradingSimulatorApp (Main Application) ---
public class TradingSimulatorApp {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        HistoricalDataManager dataManager = new HistoricalDataManager();
        BacktestingEngine backtestingEngine = new BacktestingEngine(dataManager);
        PerformanceMetrics performanceMetrics = new PerformanceMetrics();

        System.out.println("Welcome to the Siemens Trading Strategy Simulator!");

        try {
            // 1. Get Simulation Parameters
            System.out.print("Enter asset symbol (e.g., STOCK_A): ");
            String symbol = scanner.nextLine().toUpperCase();

            System.out.print("Enter number of historical days to simulate (e.g., 200): ");
            int dataDays = Integer.parseInt(scanner.nextLine());

            System.out.print("Enter initial capital for simulation (e.g., 10000.0): ");
            double initialCapital = Double.parseDouble(scanner.nextLine());

            // 2. Configure Strategy (Moving Average Crossover)
            System.out.println("\n--- Configure Moving Average Crossover Strategy ---");
            System.out.print("Enter short period for MA (e.g., 10): ");
            int shortPeriod = Integer.parseInt(scanner.nextLine());

            System.out.print("Enter long period for MA (e.g., 50): ");
            int longPeriod = Integer.parseInt(scanner.nextLine());

            TradingStrategy strategy = new MovingAverageCrossoverStrategy(shortPeriod, longPeriod);

            // 3. Run Backtest
            BacktestResult result = backtestingEngine.runBacktest(symbol, strategy, initialCapital, dataDays);

            // 4. Analyze and Display Results
            performanceMetrics.analyze(result);

        } catch (InputMismatchException | NumberFormatException e) {
            System.err.println("Invalid input. Please enter valid numbers for periods and capital.");
        } catch (IllegalArgumentException e) {
            System.err.println("Configuration Error: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("An unexpected error occurred: " + e.getMessage());
            e.printStackTrace();
        } finally {
            scanner.close();
            System.out.println("Simulator finished. Goodbye!");
        }
    }
}