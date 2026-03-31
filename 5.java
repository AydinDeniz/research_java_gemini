import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;

public class AlgorithmicTradingSystem {

    // --- 1. Market Data Ingestion (Simulated) ---
    static class HistoricalDataPoint {
        LocalDateTime timestamp;
        String symbol;
        double open;
        double high;
        double low;
        double close;
        long volume;

        public HistoricalDataPoint(LocalDateTime timestamp, String symbol, double open, double high, double low, double close, long volume) {
            this.timestamp = timestamp;
            this.symbol = symbol;
            this.open = open;
            this.high = high;
            this.low = low;
            this.close = close;
            this.volume = volume;
        }

        public double getClose() { return close; }
        public String getSymbol() { return symbol; }
        public LocalDateTime getTimestamp() { return timestamp; }

        @Override
        public String toString() {
            return String.format("[%s] %s: O=%.2f, H=%.2f, L=%.2f, C=%.2f, V=%d",
                    timestamp, symbol, open, high, low, close, volume);
        }
    }

    static class MarketDataService {
        private Map<String, List<HistoricalDataPoint>> historicalData;

        public MarketDataService() {
            this.historicalData = new HashMap<>();
        }

        public void addHistoricalData(String symbol, List<HistoricalDataPoint> data) {
            historicalData.put(symbol, data);
            // Ensure data is sorted by timestamp
            Collections.sort(historicalData.get(symbol), Comparator.comparing(HistoricalDataPoint::getTimestamp));
        }

        public List<HistoricalDataPoint> getHistoricalData(String symbol) {
            return historicalData.getOrDefault(symbol, Collections.emptyList());
        }
    }

    // --- 2. Trading Strategy ---
    enum OrderAction { BUY, SELL }
    enum OrderType { MARKET, LIMIT }

    static class Order {
        String symbol;
        OrderAction action;
        OrderType type;
        int quantity;
        double price; // For limit orders, or filled price for market orders
        LocalDateTime timestamp;

        public Order(String symbol, OrderAction action, OrderType type, int quantity, double price) {
            this.symbol = symbol;
            this.action = action;
            this.type = type;
            this.quantity = quantity;
            this.price = price;
            this.timestamp = LocalDateTime.now(); // In a real system, this would be execution time
        }

        @Override
        public String toString() {
            return String.format("%s %s %d shares of %s @ %.2f (%s)",
                    timestamp, action, quantity, symbol, price, type);
        }
    }

    interface TradingStrategy {
        String getName();
        List<Order> generateOrders(String symbol, List<HistoricalDataPoint> recentData, Portfolio portfolio);
        int getRequiredHistoryLength(); // Max look-back period needed by the strategy
    }

    static class SimpleMovingAverageStrategy implements TradingStrategy {
        private final int shortPeriod;
        private final int longPeriod;

        public SimpleMovingAverageStrategy(int shortPeriod, int longPeriod) {
            this.shortPeriod = shortPeriod;
            this.longPeriod = longPeriod;
        }

        @Override
        public String getName() {
            return "SMA(" + shortPeriod + "," + longPeriod + ") Cross Strategy";
        }

        @Override
        public int getRequiredHistoryLength() {
            return longPeriod;
        }

        @Override
        public List<Order> generateOrders(String symbol, List<HistoricalDataPoint> recentData, Portfolio portfolio) {
            List<Order> orders = new ArrayList<>();
            if (recentData.size() < getRequiredHistoryLength()) {
                return orders; // Not enough data for SMA calculation
            }

            // Calculate SMAs for the current period
            List<HistoricalDataPoint> currentPeriodData = recentData.subList(recentData.size() - getRequiredHistoryLength(), recentData.size());
            double shortSMA = calculateSMA(currentPeriodData, shortPeriod);
            double longSMA = calculateSMA(currentPeriodData, longPeriod);

            // Calculate SMAs for the previous period (to detect crosses)
            List<HistoricalDataPoint> previousPeriodData = recentData.subList(recentData.size() - getRequiredHistoryLength() -1, recentData.size() - 1);
            double prevShortSMA = calculateSMA(previousPeriodData, shortPeriod);
            double prevLongSMA = calculateSMA(previousPeriodData, longPeriod);

            if (Double.isNaN(shortSMA) || Double.isNaN(longSMA) || Double.isNaN(prevShortSMA) || Double.isNaN(prevLongSMA)) {
                return orders;
            }

            int currentPosition = portfolio.getPosition(symbol);
            double currentPrice = recentData.get(recentData.size() - 1).getClose();

            // Trading logic: SMA Crossover
            if (shortSMA > longSMA && prevShortSMA <= prevLongSMA) { // Golden Cross (Buy signal)
                if (currentPosition <= 0) { // Only buy if not already holding or short
                    orders.add(new Order(symbol, OrderAction.BUY, OrderType.MARKET, 100, currentPrice));
                }
            } else if (shortSMA < longSMA && prevShortSMA >= prevLongSMA) { // Death Cross (Sell signal)
                if (currentPosition >= 0) { // Only sell if not already short or holding
                    orders.add(new Order(symbol, OrderAction.SELL, OrderType.MARKET, 100, currentPrice));
                }
            }
            return orders;
        }

        private double calculateSMA(List<HistoricalDataPoint> data, int period) {
            if (data.size() < period) {
                return Double.NaN;
            }
            double sum = 0;
            for (int i = data.size() - period; i < data.size(); i++) {
                sum += data.get(i).getClose();
            }
            return sum / period;
        }
    }

    // --- 3. Order Execution ---
    static class ExecutionService {
        // In a real system, this would interact with a broker API.
        // Here, we simulate immediate execution at the current market price.
        public void executeOrder(Order order, Portfolio portfolio, double currentMarketPrice) {
            order.price = currentMarketPrice; // Set actual fill price
            if (order.action == OrderAction.BUY) {
                portfolio.buy(order.symbol, order.quantity, order.price);
            } else if (order.action == OrderAction.SELL) {
                portfolio.sell(order.symbol, order.quantity, order.price);
            }
            System.out.println("Executed: " + order);
        }
    }

    // --- 4. Portfolio Management ---
    static class Portfolio {
        private double cash;
        private Map<String, Integer> positions; // Symbol -> Quantity
        private Map<String, Double> averageCosts; // Symbol -> Average cost per share
        private final double initialCapital;

        public Portfolio(double initialCash) {
            this.cash = initialCash;
            this.initialCapital = initialCash;
            this.positions = new HashMap<>();
            this.averageCosts = new HashMap<>();
        }

        public double getCash() { return cash; }
        public int getPosition(String symbol) { return positions.getOrDefault(symbol, 0); }
        public Map<String, Integer> getAllPositions() { return Collections.unmodifiableMap(positions); }
        public double getAverageCost(String symbol) { return averageCosts.getOrDefault(symbol, 0.0); }


        public void buy(String symbol, int quantity, double price) {
            double cost = quantity * price;
            if (cash >= cost) {
                cash -= cost;
                int currentQuantity = positions.getOrDefault(symbol, 0);
                double currentAvgCost = averageCosts.getOrDefault(symbol, 0.0);

                double newTotalCost = (currentAvgCost * currentQuantity) + cost;
                int newTotalQuantity = currentQuantity + quantity;

                positions.put(symbol, newTotalQuantity);
                averageCosts.put(symbol, newTotalCost / newTotalQuantity);
                System.out.println(String.format("BUY: %d %s @ %.2f. New cash: %.2f, Position: %d", quantity, symbol, price, cash, newTotalQuantity));
            } else {
                System.out.println("Insufficient cash to buy " + quantity + " shares of " + symbol);
            }
        }

        public void sell(String symbol, int quantity, double price) {
            int currentQuantity = positions.getOrDefault(symbol, 0);
            if (currentQuantity >= quantity) {
                cash += quantity * price;
                int newQuantity = currentQuantity - quantity;
                if (newQuantity == 0) {
                    positions.remove(symbol);
                    averageCosts.remove(symbol);
                } else {
                    positions.put(symbol, newQuantity);
                    // For simplicity, average cost for remaining shares is not re-calculated.
                    // A real system would use FIFO/LIFO or weighted average.
                }
                System.out.println(String.format("SELL: %d %s @ %.2f. New cash: %.2f, Position: %d", quantity, symbol, price, cash, newQuantity));
            } else {
                System.out.println("Insufficient shares to sell " + quantity + " shares of " + symbol);
            }
        }

        public double calculatePortfolioValue(Map<String, Double> currentPrices) {
            double value = cash;
            for (Map.Entry<String, Integer> entry : positions.entrySet()) {
                String symbol = entry.getKey();
                int quantity = entry.getValue();
                double currentPrice = currentPrices.getOrDefault(symbol, 0.0);
                value += quantity * currentPrice;
            }
            return value;
        }

        public double calculatePnL(Map<String, Double> currentPrices) {
            return calculatePortfolioValue(currentPrices) - initialCapital;
        }

        public void printPortfolio(Map<String, Double> currentPrices) {
            System.out.println("\n--- Portfolio Summary ---");
            System.out.printf("Cash: %.2f%n", cash);
            System.out.println("Positions:");
            if (positions.isEmpty()) {
                System.out.println("  No open positions.");
            } else {
                for (Map.Entry<String, Integer> entry : positions.entrySet()) {
                    String symbol = entry.getKey();
                    int quantity = entry.getValue();
                    double avgCost = averageCosts.getOrDefault(symbol, 0.0);
                    double currentPrice = currentPrices.getOrDefault(symbol, 0.0);
                    double marketValue = quantity * currentPrice;
                    double unrealizedPnL = (currentPrice - avgCost) * quantity;
                    System.out.printf("  %s: %d shares @ Avg Cost %.2f, Current Price %.2f, Market Value %.2f, Unrealized PnL %.2f%n",
                            symbol, quantity, avgCost, currentPrice, marketValue, unrealizedPnL);
                }
            }
            System.out.printf("Total Portfolio Value: %.2f%n", calculatePortfolioValue(currentPrices));
            System.out.printf("Total PnL (from initial capital): %.2f%n", calculatePnL(currentPrices));
            System.out.println("-------------------------");
        }
    }

    // --- 5. Risk Management ---
    static class RiskManager {
        private double maxLossPercentage; // Max percentage loss on total portfolio value from initial capital
        private double maxPositionValuePercentage; // Max percentage of portfolio value for a single position

        public RiskManager(double maxLossPercentage, double maxPositionValuePercentage) {
            this.maxLossPercentage = maxLossPercentage;
            this.maxPositionValuePercentage = maxPositionValuePercentage;
        }

        public boolean checkOrderRisk(Order order, Portfolio portfolio, Map<String, Double> currentPrices, double initialCapital) {
            double portfolioValue = portfolio.calculatePortfolioValue(currentPrices);

            // Check max position value
            double orderValue = order.quantity * order.price;
            double currentPositionValue = portfolio.getPosition(order.symbol) * portfolio.getAverageCost(order.symbol);

            double potentialNewPositionValue;
            if (order.action == OrderAction.BUY) {
                potentialNewPositionValue = currentPositionValue + orderValue;
            } else { // SELL
                potentialNewPositionValue = currentPositionValue - orderValue; // Selling reduces exposure
                if (potentialNewPositionValue < 0) potentialNewPositionValue = 0; // Cannot go below 0 for long only strategy
            }


            if (portfolioValue > 0 && potentialNewPositionValue > portfolioValue * maxPositionValuePercentage) {
                System.out.println("RISK REJECTED: Order for " + order.symbol + " exceeds max position value limit.");
                return false;
            }

            // Check max total loss (simplified, typically done after trade execution)
            // This is a pre-trade check to prevent new trades if the portfolio is already in deep drawdown.
            if (portfolio.calculatePnL(currentPrices) < -initialCapital * maxLossPercentage) {
                System.out.println("RISK REJECTED: Portfolio already near max loss limit. No new trades.");
                return false;
            }

            return true;
        }

        // Placeholder for portfolio rebalancing
        public void rebalancePortfolio(Portfolio portfolio, Map<String, Double> currentPrices) {
            System.out.println("\n--- Portfolio Rebalancing Check ---");
            if (portfolio.getAllPositions().isEmpty()) {
                System.out.println("No open positions to rebalance.");
                System.out.println("-----------------------------------");
                return;
            }
            double totalPortfolioValue = portfolio.calculatePortfolioValue(currentPrices);
            boolean rebalanceNeeded = false;
            for (Map.Entry<String, Integer> entry : portfolio.getAllPositions().entrySet()) {
                String symbol = entry.getKey();
                int quantity = entry.getValue();
                double currentPrice = currentPrices.getOrDefault(symbol, 0.0);
                double positionValue = quantity * currentPrice;
                if (totalPortfolioValue > 0 && (positionValue / totalPortfolioValue) > maxPositionValuePercentage) {
                    System.out.printf("  %s position (%.2f%%) exceeds target (%.2f%%). Consider selling some shares.%n",
                            symbol, (positionValue / totalPortfolioValue) * 100, maxPositionValuePercentage * 100);
                    rebalanceNeeded = true;
                    // In a real system, you would generate a SELL order here to bring it back to target.
                }
            }
            if (!rebalanceNeeded) {
                System.out.println("  No rebalancing needed based on current rules.");
            }
            System.out.println("-----------------------------------");
        }
    }

    // --- 6. Backtesting Engine ---
    static class Backtester {
        private MarketDataService dataService;
        private TradingStrategy strategy;
        private ExecutionService executionService;
        private RiskManager riskManager;
        private double initialCapital;

        public Backtester(MarketDataService dataService, TradingStrategy strategy, ExecutionService executionService, RiskManager riskManager, double initialCapital) {
            this.dataService = dataService;
            this.strategy = strategy;
            this.executionService = executionService;
            this.riskManager = riskManager;
            this.initialCapital = initialCapital;
        }

        public Portfolio runBacktest(String symbol) {
            Portfolio portfolio = new Portfolio(initialCapital);
            List<HistoricalDataPoint> historicalData = dataService.getHistoricalData(symbol);

            if (historicalData.isEmpty()) {
                System.out.println("No historical data available for " + symbol);
                return portfolio;
            }

            Queue<HistoricalDataPoint> recentDataWindow = new LinkedList<>();
            Map<String, Double> currentPrices = new HashMap<>(); // To track latest prices for portfolio/risk manager

            System.out.println("\n--- Starting Backtest for " + symbol + " with " + strategy.getName() + " ---");
            for (HistoricalDataPoint dataPoint : historicalData) {
                recentDataWindow.add(dataPoint);
                if (recentDataWindow.size() > strategy.getRequiredHistoryLength() + 1) { // +1 to get previous day's data for cross
                    recentDataWindow.poll(); // Remove oldest data point
                }

                currentPrices.put(symbol, dataPoint.getClose()); // Update current price for the symbol

                if (recentDataWindow.size() >= strategy.getRequiredHistoryLength() + 1) { // Ensure enough data for strategy
                    List<HistoricalDataPoint> currentWindow = new ArrayList<>(recentDataWindow);
                    List<Order> orders = strategy.generateOrders(symbol, currentWindow, portfolio);

                    for (Order order : orders) {
                        if (riskManager.checkOrderRisk(order, portfolio, currentPrices, initialCapital)) {
                            executionService.executeOrder(order, portfolio, dataPoint.getClose());
                        }
                    }
                }
                // Simulate end-of-day portfolio check or rebalancing
                if (dataPoint.getTimestamp().getHour() == 16 && dataPoint.getTimestamp().getMinute() == 0) { // Example: end of day
                    riskManager.rebalancePortfolio(portfolio, currentPrices);
                }
            }
            System.out.println("--- Backtest Finished ---");
            portfolio.printPortfolio(currentPrices);
            return portfolio;
        }
    }

    // Main application class
    public static void main(String[] args) {
        // Initialize components
        MarketDataService dataService = new MarketDataService();
        ExecutionService executionService = new ExecutionService();
        RiskManager riskManager = new RiskManager(0.10, 0.20); // Max 10% loss, max 20% of portfolio in one position
        double initialCapital = 100000.0;

        // Create some dummy historical data for a symbol (e.g., AAPL)
        String symbol = "AAPL";
        List<HistoricalDataPoint> aaplData = new ArrayList<>();
        LocalDateTime startTime = LocalDateTime.of(2023, 1, 1, 16, 0); // End of day data
        double currentPrice = 150.0;
        for (int i = 0; i < 100; i++) { // 100 data points
            // Simulate price fluctuation
            double open = currentPrice;
            double close = open + (Math.random() - 0.5) * 5; // +/- 2.5
            double high = Math.max(open, close) + Math.random() * 2;
            double low = Math.min(open, close) - Math.random() * 2;
            long volume = 100000 + (long) (Math.random() * 50000);

            aaplData.add(new HistoricalDataPoint(startTime.plusDays(i), symbol, open, high, low, close, volume));
            currentPrice = close; // Next day's open is roughly today's close
        }
        dataService.addHistoricalData(symbol, aaplData);

        // Define a trading strategy
        SimpleMovingAverageStrategy smaStrategy = new SimpleMovingAverageStrategy(10, 20);

        // Create and run the backtester
        Backtester backtester = new Backtester(dataService, smaStrategy, executionService, riskManager, initialCapital);
        Portfolio finalPortfolio = backtester.runBacktest(symbol);
    }
}