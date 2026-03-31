// --- src/main/java/com/siemens/gpt/portfolio/model/Asset.java ---
package com.siemens.gpt.portfolio.model;

import java.util.Objects;

public class Asset {
    private String symbol;
    private String name;
    private AssetType type;
    private volatile double currentPrice; // Volatile for thread safety in price updates

    public enum AssetType {
        STOCK, BOND, MUTUAL_FUND, ETF, CRYPTO
    }

    public Asset(String symbol, String name, AssetType type, double initialPrice) {
        this.symbol = symbol;
        this.name = name;
        this.type = type;
        this.currentPrice = initialPrice;
    }

    public String getSymbol() { return symbol; }
    public String getName() { return name; }
    public AssetType getType() { return type; }
    public double getCurrentPrice() { return currentPrice; }

    public synchronized void setCurrentPrice(double currentPrice) {
        if (currentPrice > 0) {
            this.currentPrice = currentPrice;
        } else {
            System.err.println("Attempted to set non-positive price for " + symbol);
        }
    }

    @Override
    public String toString() {
        return String.format("%s (%s) - %.2f", symbol, name, currentPrice);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Asset asset = (Asset) o;
        return Objects.equals(symbol, asset.symbol);
    }

    @Override
    public int hashCode() {
        return Objects.hash(symbol);
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/model/Holding.java ---
package com.siemens.gpt.portfolio.model;

import java.time.LocalDateTime;

public class Holding {
    private Asset asset;
    private int quantity;
    private double averageCost; // Average cost per share/unit
    private LocalDateTime acquisitionDate;

    public Holding(Asset asset, int quantity, double averageCost, LocalDateTime acquisitionDate) {
        this.asset = asset;
        this.quantity = quantity;
        this.averageCost = averageCost;
        this.acquisitionDate = acquisitionDate;
    }

    public Asset getAsset() { return asset; }
    public int getQuantity() { return quantity; }
    public double getAverageCost() { return averageCost; }
    public LocalDateTime getAcquisitionDate() { return acquisitionDate; }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public void setAverageCost(double averageCost) {
        this.averageCost = averageCost;
    }

    public double getCurrentValue() {
        return asset.getCurrentPrice() * quantity;
    }

    public double getProfitLoss() {
        return (asset.getCurrentPrice() - averageCost) * quantity;
    }

    @Override
    public String toString() {
        return String.format("Holding: %d x %s @ %.2f (Current: %.2f)",
                quantity, asset.getSymbol(), averageCost, asset.getCurrentPrice());
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/model/Portfolio.java ---
package com.siemens.gpt.portfolio.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class Portfolio {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private long id;
    private String name;
    private String owner;
    private final Map<String, Holding> holdings; // Key: Asset symbol

    public Portfolio(String name, String owner) {
        this.id = ID_COUNTER.incrementAndGet();
        this.name = name;
        this.owner = owner;
        this.holdings = new ConcurrentHashMap<>(); // Thread-safe for concurrent access
    }

    public long getId() { return id; }
    public String getName() { return name; }
    public String getOwner() { return owner; }
    public Map<String, Holding> getHoldings() {
        return Collections.unmodifiableMap(holdings); // Return unmodifiable view
    }

    public void addHolding(Holding holding) {
        holdings.put(holding.getAsset().getSymbol(), holding);
    }

    public Optional<Holding> getHolding(String symbol) {
        return Optional.ofNullable(holdings.get(symbol));
    }

    public void removeHolding(String symbol) {
        holdings.remove(symbol);
    }

    public double getTotalValue() {
        return holdings.values().stream()
                .mapToDouble(Holding::getCurrentValue)
                .sum();
    }

    @Override
    public String toString() {
        return String.format("Portfolio '%s' (Owner: %s, Value: %.2f)", name, owner, getTotalValue());
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/model/Transaction.java ---
package com.siemens.gpt.portfolio.model;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

public class Transaction {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private long id;
    private String portfolioId; // Reference to portfolio
    private String assetSymbol;
    private TransactionType type;
    private int quantity;
    private double pricePerUnit;
    private LocalDateTime timestamp;

    public enum TransactionType {
        BUY, SELL
    }

    public Transaction(String portfolioId, String assetSymbol, TransactionType type, int quantity, double pricePerUnit) {
        this.id = ID_COUNTER.incrementAndGet();
        this.portfolioId = portfolioId;
        this.assetSymbol = assetSymbol;
        this.type = type;
        this.quantity = quantity;
        this.pricePerUnit = pricePerUnit;
        this.timestamp = LocalDateTime.now();
    }

    public long getId() { return id; }
    public String getPortfolioId() { return portfolioId; }
    public String getAssetSymbol() { return assetSymbol; }
    public TransactionType getType() { return type; }
    public int getQuantity() { return quantity; }
    public double getPricePerUnit() { return pricePerUnit; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("Transaction #%d: %s %d of %s @ %.2f in Portfolio %s at %s",
                id, type, quantity, assetSymbol, pricePerUnit, portfolioId, timestamp.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/service/MarketDataService.java ---
package com.siemens.gpt.portfolio.service;

import com.siemens.gpt.portfolio.model.Asset;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Service
public class MarketDataService {
    private final Map<String, Asset> assets = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private Consumer<Asset> priceUpdateListener; // Callback for price updates

    public MarketDataService() {
        // Initialize some sample assets
        addAsset(new Asset("SIEMENS", "Siemens AG", Asset.AssetType.STOCK, 150.0));
        addAsset(new Asset("GOOG", "Alphabet Inc.", Asset.AssetType.STOCK, 140.0));
        addAsset(new Asset("AAPL", "Apple Inc.", Asset.AssetType.STOCK, 180.0));
        addAsset(new Asset("TSLA", "Tesla Inc.", Asset.AssetType.STOCK, 220.0));
        addAsset(new Asset("BND", "Total Bond Market ETF", Asset.AssetType.ETF, 80.0));
        addAsset(new Asset("BTC", "Bitcoin", Asset.AssetType.CRYPTO, 35000.0));
    }

    public void addAsset(Asset asset) {
        assets.put(asset.getSymbol(), asset);
    }

    public Asset getAsset(String symbol) {
        return assets.get(symbol);
    }

    public Collection<Asset> getAllAssets() {
        return Collections.unmodifiableCollection(assets.values());
    }

    public void startPriceUpdates(long intervalSeconds, Consumer<Asset> listener) {
        this.priceUpdateListener = listener;
        scheduler.scheduleAtFixedRate(this::simulatePriceChange, 0, intervalSeconds, TimeUnit.SECONDS);
        System.out.println("MarketDataService: Started simulating real-time price updates every " + intervalSeconds + " seconds.");
    }

    private void simulatePriceChange() {
        for (Asset asset : assets.values()) {
            double currentPrice = asset.getCurrentPrice();
            // Simulate a random price change (e.g., +/- 1% to 2% for stocks, less for bonds)
            double changePercentage = (random.nextDouble() * 0.04 - 0.02); // -2% to +2%
            if (asset.getType() == Asset.AssetType.BOND) {
                changePercentage = (random.nextDouble() * 0.002 - 0.001); // -0.1% to +0.1% for bonds
            } else if (asset.getType() == Asset.AssetType.CRYPTO) {
                changePercentage = (random.nextDouble() * 0.1 - 0.05); // -5% to +5% for crypto
            }

            double newPrice = currentPrice * (1 + changePercentage);
            asset.setCurrentPrice(newPrice);
            if (priceUpdateListener != null) {
                priceUpdateListener.accept(asset);
            }
        }
    }

    public void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            scheduler.shutdownNow();
        }
        System.out.println("MarketDataService: Price update scheduler shut down.");
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/service/PortfolioService.java ---
package com.siemens.gpt.portfolio.service;

import com.siemens.gpt.portfolio.model.Asset;
import com.siemens.gpt.portfolio.model.Holding;
import com.siemens.gpt.portfolio.model.Portfolio;
import com.siemens.gpt.portfolio.model.Transaction;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PortfolioService {
    private final Map<Long, Portfolio> portfolios = new ConcurrentHashMap<>(); // In-memory storage
    private final MarketDataService marketDataService;

    public PortfolioService(MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    public Portfolio createPortfolio(String name, String owner) {
        Portfolio portfolio = new Portfolio(name, owner);
        portfolios.put(portfolio.getId(), portfolio);
        System.out.println("PortfolioService: Created new portfolio: " + portfolio.getName());
        return portfolio;
    }

    public Optional<Portfolio> getPortfolio(long id) {
        return Optional.ofNullable(portfolios.get(id));
    }

    public Collection<Portfolio> getAllPortfolios() {
        return Collections.unmodifiableCollection(portfolios.values());
    }

    public Transaction buyAsset(long portfolioId, String assetSymbol, int quantity) {
        Portfolio portfolio = portfolios.get(portfolioId);
        Asset asset = marketDataService.getAsset(assetSymbol);

        if (portfolio == null || asset == null) {
            System.err.println("Buy failed: Portfolio or Asset not found.");
            return null;
        }

        double currentPrice = asset.getCurrentPrice();
        Holding existingHolding = portfolio.getHolding(assetSymbol).orElse(null);

        if (existingHolding != null) {
            // Update existing holding: recalculate average cost
            int newQuantity = existingHolding.getQuantity() + quantity;
            double newAverageCost = ((existingHolding.getAverageCost() * existingHolding.getQuantity()) + (currentPrice * quantity)) / newQuantity;
            existingHolding.setQuantity(newQuantity);
            existingHolding.setAverageCost(newAverageCost);
        } else {
            // Add new holding
            portfolio.addHolding(new Holding(asset, quantity, currentPrice, LocalDateTime.now()));
        }

        Transaction transaction = new Transaction(String.valueOf(portfolioId), assetSymbol, Transaction.TransactionType.BUY, quantity, currentPrice);
        System.out.println("PortfolioService: " + transaction);
        return transaction;
    }

    public Transaction sellAsset(long portfolioId, String assetSymbol, int quantity) {
        Portfolio portfolio = portfolios.get(portfolioId);
        Asset asset = marketDataService.getAsset(assetSymbol);

        if (portfolio == null || asset == null) {
            System.err.println("Sell failed: Portfolio or Asset not found.");
            return null;
        }

        Optional<Holding> holdingOpt = portfolio.getHolding(assetSymbol);
        if (holdingOpt.isEmpty()) {
            System.err.println("Sell failed: Asset not held in portfolio.");
            return null;
        }

        Holding holding = holdingOpt.get();
        if (holding.getQuantity() < quantity) {
            System.err.println("Sell failed: Not enough quantity to sell. Available: " + holding.getQuantity());
            return null;
        }

        double currentPrice = asset.getCurrentPrice();
        holding.setQuantity(holding.getQuantity() - quantity);

        if (holding.getQuantity() == 0) {
            portfolio.removeHolding(assetSymbol);
        }

        Transaction transaction = new Transaction(String.valueOf(portfolioId), assetSymbol, Transaction.TransactionType.SELL, quantity, currentPrice);
        System.out.println("PortfolioService: " + transaction);
        return transaction;
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/service/OptimizationService.java ---
package com.siemens.gpt.portfolio.service;

import com.siemens.gpt.portfolio.model.Asset;
import com.siemens.gpt.portfolio.model.Holding;
import com.siemens.gpt.portfolio.model.Portfolio;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

@Service
public class OptimizationService {

    // For a real system, this would involve complex mathematical models (e.g., Markowitz, Black-Litterman)
    // and historical data (returns, covariances).
    // This is a highly simplified conceptual example.

    private final Random random = new Random();

    /**
     * Represents a suggested rebalance action for a specific asset.
     */
    public static class RebalanceSuggestion {
        public String assetSymbol;
        public Action action;
        public int suggestedQuantity; // Quantity to buy/sell

        public enum Action {
            BUY, SELL, HOLD
        }

        public RebalanceSuggestion(String assetSymbol, Action action, int suggestedQuantity) {
            this.assetSymbol = assetSymbol;
            this.action = action;
            this.suggestedQuantity = suggestedQuantity;
        }

        @Override
        public String toString() {
            return String.format("%s %d shares of %s", action, suggestedQuantity, assetSymbol);
        }
    }

    /**
     * Simulates a portfolio optimization algorithm.
     * In this conceptual example, it suggests rebalancing based on simplified target weights
     * and a bit of randomness to simulate market dynamics.
     *
     * @param portfolio The portfolio to optimize.
     * @param targetWeights A map of asset symbols to their desired percentage weights (e.g., {"GOOG": 0.3, "AAPL": 0.2}).
     * @return A map of asset symbol to suggested rebalance actions.
     */
    public Map<String, RebalanceSuggestion> optimizePortfolio(Portfolio portfolio, Map<String, Double> targetWeights) {
        System.out.println("OptimizationService: Running optimization for portfolio '" + portfolio.getName() + "'...");
        Map<String, RebalanceSuggestion> suggestions = new HashMap<>();
        double totalPortfolioValue = portfolio.getTotalValue();

        if (totalPortfolioValue == 0) {
            System.out.println("OptimizationService: Portfolio value is zero, no rebalancing possible.");
            return suggestions;
        }

        // Calculate current weights
        Map<String, Double> currentWeights = new HashMap<>();
        for (Holding holding : portfolio.getHoldings().values()) {
            currentWeights.put(holding.getAsset().getSymbol(), holding.getCurrentValue() / totalPortfolioValue);
        }

        // Compare current weights to target weights and suggest actions
        for (Map.Entry<String, Double> targetEntry : targetWeights.entrySet()) {
            String symbol = targetEntry.getKey();
            double targetWeight = targetEntry.getValue();
            double currentWeight = currentWeights.getOrDefault(symbol, 0.0);
            Asset asset = portfolio.getHolding(symbol).map(Holding::getAsset).orElse(null);

            if (asset == null || asset.getCurrentPrice() <= 0) {
                System.out.println("OptimizationService: Cannot optimize for " + symbol + " - asset not found or price is invalid.");
                continue;
            }

            double desiredValue = totalPortfolioValue * targetWeight;
            double currentValue = portfolio.getHolding(symbol).map(Holding::getCurrentValue).orElse(0.0);

            double deviation = targetWeight - currentWeight;
            double threshold = 0.02 + (random.nextDouble() * 0.03); // Simulate dynamic threshold (e.g., 2-5%)

            if (deviation > threshold) { // Current weight is too low, suggest BUY
                double amountToBuy = desiredValue - currentValue;
                int quantityToBuy = (int) (amountToBuy / asset.getCurrentPrice());
                if (quantityToBuy > 0) {
                    suggestions.put(symbol, new RebalanceSuggestion(symbol, RebalanceSuggestion.Action.BUY, quantityToBuy));
                }
            } else if (deviation < -threshold) { // Current weight is too high, suggest SELL
                double amountToSell = currentValue - desiredValue;
                int quantityToSell = (int) (amountToSell / asset.getCurrentPrice());
                if (quantityToSell > 0 && portfolio.getHolding(symbol).map(Holding::getQuantity).orElse(0) >= quantityToSell) {
                    suggestions.put(symbol, new RebalanceSuggestion(symbol, RebalanceSuggestion.Action.SELL, quantityToSell));
                }
            } else {
                // Within acceptable bounds, suggest HOLD
                suggestions.put(symbol, new RebalanceSuggestion(symbol, RebalanceSuggestion.Action.HOLD, 0));
            }
        }
        return suggestions;
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/service/RiskService.java ---
package com.siemens.gpt.portfolio.service;

import com.siemens.gpt.portfolio.model.Holding;
import com.siemens.gpt.portfolio.model.Portfolio;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

@Service
public class RiskService {

    // This is a highly simplified conceptual example for risk assessment.
    // Real-world risk assessment involves historical data, covariance matrices, VaR, CVaR, stress testing, etc.

    private final Random random = new Random();

    /**
     * Calculates a simplified portfolio volatility (standard deviation of returns).
     * In a real scenario, this would require historical price data and covariance calculations.
     * Here, we simulate a "volatility score" based on asset types and a bit of randomness.
     *
     * @param portfolio The portfolio to assess.
     * @return A conceptual volatility score.
     */
    public double calculatePortfolioVolatility(Portfolio portfolio) {
        if (portfolio.getHoldings().isEmpty()) {
            return 0.0;
        }

        double totalRiskScore = 0.0;
        double totalValue = portfolio.getTotalValue();

        if (totalValue == 0) return 0.0;

        for (Holding holding : portfolio.getHoldings().values()) {
            double assetRiskFactor = 0.0;
            switch (holding.getAsset().getType()) {
                case STOCK:
                    assetRiskFactor = 0.05 + random.nextDouble() * 0.05; // 5-10% volatility
                    break;
                case BOND:
                    assetRiskFactor = 0.01 + random.nextDouble() * 0.01; // 1-2% volatility
                    break;
                case ETF:
                case MUTUAL_FUND:
                    assetRiskFactor = 0.03 + random.nextDouble() * 0.03; // 3-6% volatility
                    break;
                case CRYPTO:
                    assetRiskFactor = 0.15 + random.nextDouble() * 0.15; // 15-30% volatility
                    break;
            }
            // Weight the asset's risk by its proportion in the portfolio
            totalRiskScore += (holding.getCurrentValue() / totalValue) * assetRiskFactor;
        }

        // Add some overall market noise
        totalRiskScore += (random.nextDouble() * 0.01 - 0.005); // +/- 0.5%
        return Math.max(0, totalRiskScore * 100); // Return as a percentage
    }

    /**
     * Provides a simplified risk assessment summary.
     * @param portfolio The portfolio to assess.
     * @return A string summarizing the risk.
     */
    public String getRiskAssessmentSummary(Portfolio portfolio) {
        double volatility = calculatePortfolioVolatility(portfolio);
        String assessment;
        if (volatility > 15.0) {
            assessment = "High Risk (Very Volatile)";
        } else if (volatility > 8.0) {
            assessment = "Medium-High Risk (Volatile)";
        } else if (volatility > 3.0) {
            assessment = "Medium Risk (Moderate Volatility)";
        } else {
            assessment = "Low Risk (Stable)";
        }
        return String.format("Risk Assessment: %s (Estimated Volatility: %.2f%%)", assessment, volatility);
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/service/ReportingService.java ---
package com.siemens.gpt.portfolio.service;

import com.siemens.gpt.portfolio.model.Holding;
import com.siemens.gpt.portfolio.model.Portfolio;
import com.siemens.gpt.portfolio.model.Transaction;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ReportingService {

    private final RiskService riskService;

    public ReportingService(RiskService riskService) {
        this.riskService = riskService;
    }

    public String generatePortfolioReport(Portfolio portfolio) {
        StringBuilder report = new StringBuilder();
        String separator = "=".repeat(80);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        report.append(separator).append("\n");
        report.append(String.format("Portfolio Report for '%s' (Owner: %s)\n", portfolio.getName(), portfolio.getOwner()));
        report.append(String.format("Generated: %s\n", java.time.LocalDateTime.now().format(formatter)));
        report.append(separator).append("\n\n");

        if (portfolio.getHoldings().isEmpty()) {
            report.append("No holdings in this portfolio.\n");
            report.append(separator).append("\n");
            return report.toString();
        }

        report.append("Holdings:\n");
        report.append(String.format("%-10s %-15s %-10s %-15s %-15s %-15s\n",
                "Symbol", "Quantity", "Avg Cost", "Current Price", "Current Value", "P/L"));
        report.append("-".repeat(80)).append("\n");

        double totalPortfolioValue = 0;
        double totalProfitLoss = 0;

        // Sort holdings by symbol for consistent reporting
        List<Holding> sortedHoldings = portfolio.getHoldings().values().stream()
                .sorted(Comparator.comparing(h -> h.getAsset().getSymbol()))
                .collect(Collectors.toList());

        for (Holding holding : sortedHoldings) {
            double currentValue = holding.getCurrentValue();
            double profitLoss = holding.getProfitLoss();
            totalPortfolioValue += currentValue;
            totalProfitLoss += profitLoss;

            report.append(String.format("%-10s %-15d %-10.2f %-15.2f %-15.2f %-15.2f\n",
                    holding.getAsset().getSymbol(),
                    holding.getQuantity(),
                    holding.getAverageCost(),
                    holding.getAsset().getCurrentPrice(),
                    currentValue,
                    profitLoss));
        }
        report.append("-".repeat(80)).append("\n");
        report.append(String.format("%-51s %-15.2f %-15.2f\n", "TOTAL:", totalPortfolioValue, totalProfitLoss));
        report.append(separator).append("\n\n");

        report.append(riskService.getRiskAssessmentSummary(portfolio)).append("\n");
        report.append(separator).append("\n");

        return report.toString();
    }

    public String generateTransactionReport(Collection<Transaction> transactions) {
        StringBuilder report = new StringBuilder();
        String separator = "=".repeat(80);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        report.append(separator).append("\n");
        report.append(String.format("Transaction Report\n"));
        report.append(String.format("Generated: %s\n", java.time.LocalDateTime.now().format(formatter)));
        report.append(separator).append("\n\n");

        if (transactions.isEmpty()) {
            report.append("No transactions recorded.\n");
            report.append(separator).append("\n");
            return report.toString();
        }

        report.append(String.format("%-5s %-10s %-10s %-8s %-10s %-15s %-20s\n",
                "ID", "Port ID", "Asset", "Type", "Quantity", "Price", "Timestamp"));
        report.append("-".repeat(80)).append("\n");

        // Sort transactions by timestamp
        List<Transaction> sortedTransactions = transactions.stream()
                .sorted(Comparator.comparing(Transaction::getTimestamp))
                .collect(Collectors.toList());

        for (Transaction tx : sortedTransactions) {
            report.append(String.format("%-5d %-10s %-10s %-8s %-10d %-15.2f %-20s\n",
                    tx.getId(),
                    tx.getPortfolioId(),
                    tx.getAssetSymbol(),
                    tx.getType(),
                    tx.getQuantity(),
                    tx.getPricePerUnit(),
                    tx.getTimestamp().format(formatter)));
        }
        report.append(separator).append("\n");

        return report.toString();
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/config/AppConfig.java ---
package com.siemens.gpt.portfolio.config;

import com.siemens.gpt.portfolio.service.MarketDataService;
import com.siemens.gpt.portfolio.service.OptimizationService;
import com.siemens.gpt.portfolio.service.PortfolioService;
import com.siemens.gpt.portfolio.service.ReportingService;
import com.siemens.gpt.portfolio.service.RiskService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public MarketDataService marketDataService() {
        return new MarketDataService();
    }

    @Bean
    public PortfolioService portfolioService(MarketDataService marketDataService) {
        return new PortfolioService(marketDataService);
    }

    @Bean
    public RiskService riskService() {
        return new RiskService();
    }

    @Bean
    public ReportingService reportingService(RiskService riskService) {
        return new ReportingService(riskService);
    }

    @Bean
    public OptimizationService optimizationService() {
        return new OptimizationService();
    }
}

// --- src/main/java/com/siemens/gpt/portfolio/FinancialPortfolioApp.java ---
package com.siemens.gpt.portfolio;

import com.siemens.gpt.portfolio.config.AppConfig;
import com.siemens.gpt.portfolio.model.Asset;
import com.siemens.gpt.portfolio.model.Portfolio;
import com.siemens.gpt.portfolio.service.MarketDataService;
import com.siemens.gpt.portfolio.service.OptimizationService;
import com.siemens.gpt.portfolio.service.PortfolioService;
import com.siemens.gpt.portfolio.service.ReportingService;
import com.siemens.gpt.portfolio.service.RiskService;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class FinancialPortfolioApp {

    private static final long MARKET_DATA_UPDATE_INTERVAL_SECONDS = 5;
    private static final long REPORT_GENERATION_INTERVAL_SECONDS = 15;
    private static final long OPTIMIZATION_INTERVAL_SECONDS = 30;

    public static void main(String[] args) {
        System.out.println("--- Starting Financial Portfolio Management System ---");

        // Initialize Spring context
        ApplicationContext context = new AnnotationConfigApplicationContext(AppConfig.class);

        // Get services from context
        MarketDataService marketDataService = context.getBean(MarketDataService.class);
        PortfolioService portfolioService = context.getBean(PortfolioService.class);
        ReportingService reportingService = context.getBean(ReportingService.class);
        OptimizationService optimizationService = context.getBean(OptimizationService.class);
        RiskService riskService = context.getBean(RiskService.class); // Although injected into ReportingService, good to have directly

        // --- 1. Setup Portfolios and Initial Holdings ---
        Portfolio myPortfolio = portfolioService.createPortfolio("My Growth Portfolio", "John Doe");
        Portfolio etfPortfolio = portfolioService.createPortfolio("ETF Only", "Jane Smith");

        // Initial buys
        portfolioService.buyAsset(myPortfolio.getId(), "SIEMENS", 100);
        portfolioService.buyAsset(myPortfolio.getId(), "GOOG", 50);
        portfolioService.buyAsset(myPortfolio.getId(), "AAPL", 75);
        portfolioService.buyAsset(myPortfolio.getId(), "BTC", 0.5); // Fractional shares for crypto

        portfolioService.buyAsset(etfPortfolio.getId(), "BND", 200);
        portfolioService.buyAsset(etfPortfolio.getId(), "AAPL", 20); // ETFs can hold stocks

        // --- 2. Start Real-time Market Data Updates ---
        // MarketDataService will notify us of price changes, which can trigger re-evaluations
        marketDataService.startPriceUpdates(MARKET_DATA_UPDATE_INTERVAL_SECONDS, updatedAsset -> {
            // In a real system, this might trigger a more granular update or event for affected portfolios
            // For this example, we just acknowledge the update.
            // System.out.println(String.format("Real-time update: %s now at %.2f", updatedAsset.getSymbol(), updatedAsset.getCurrentPrice()));
        });

        // --- 3. Schedule Periodic Reporting and Optimization ---
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2); // One for reports, one for optimization

        // Schedule Portfolio Reports
        scheduler.scheduleAtFixedRate(() -> {
            System.out.println("\n" + "=".repeat(80));
            System.out.println("               GENERATING PERIODIC REPORTS");
            System.out.println("=".repeat(80));
            portfolioService.getAllPortfolios().forEach(portfolio -> {
                System.out.println(reportingService.generatePortfolioReport(portfolio));
            });
        }, 0, REPORT_GENERATION_INTERVAL_SECONDS, TimeUnit.SECONDS);

        // Schedule Portfolio Optimization and Dynamic Asset Allocation suggestions
        scheduler.scheduleAtFixedRate(() -> {
            System.out.println("\n" + "#".repeat(80));
            System.out.println("               RUNNING PORTFOLIO OPTIMIZATION");
            System.out.println("#".repeat(80));

            // Define target weights for myPortfolio (conceptual)
            Map<String, Double> targetWeights = Map.of(
                    "SIEMENS", 0.20,
                    "GOOG", 0.30,
                    "AAPL", 0.25,
                    "TSLA", 0.10, // Introduce a new target asset
                    "BTC", 0.15
            );

            portfolioService.getPortfolio(myPortfolio.getId()).ifPresent(portfolio -> {
                System.out.println(String.format("Optimizing '%s' (Current Value: %.2f)", portfolio.getName(), portfolio.getTotalValue()));
                Map<String, OptimizationService.RebalanceSuggestion> suggestions = optimizationService.optimizePortfolio(portfolio, targetWeights);

                if (suggestions.isEmpty() || suggestions.values().stream().allMatch(s -> s.action == OptimizationService.RebalanceSuggestion.Action.HOLD)) {
                    System.out.println("  No significant rebalancing suggestions for " + portfolio.getName() + " at this time.");
                } else {
                    System.out.println("  Rebalancing Suggestions for " + portfolio.getName() + ":");
                    suggestions.entrySet().stream()
                            .filter(entry -> entry.getValue().action != OptimizationService.RebalanceSuggestion.Action.HOLD)
                            .forEach(entry -> System.out.println("    - " + entry.getValue()));

                    // --- Dynamic Asset Allocation (Conceptual Application) ---
                    // In a real system, these suggestions would be presented to a user for approval
                    // or automatically executed based on pre-defined rules.
                    System.out.println("\n  Applying some suggested rebalances (for simulation purposes):");
                    suggestions.forEach((symbol, suggestion) -> {
                        if (suggestion.action == OptimizationService.RebalanceSuggestion.Action.BUY && suggestion.suggestedQuantity > 0) {
                            portfolioService.buyAsset(portfolio.getId(), symbol, suggestion.suggestedQuantity);
                        } else if (suggestion.action == OptimizationService.RebalanceSuggestion.Action.SELL && suggestion.suggestedQuantity > 0) {
                            portfolioService.sellAsset(portfolio.getId(), symbol, suggestion.suggestedQuantity);
                        }
                    });
                }
            });

        }, 0, OPTIMIZATION_INTERVAL_SECONDS, TimeUnit.SECONDS);


        // --- 4. Shutdown Hook ---
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n--- Shutting down Financial Portfolio Management System ---");
            marketDataService.shutdown();
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                scheduler.shutdownNow();
            }
            System.out.println("System shut down gracefully.");
        }));

        System.out.println("\nApplication running. Market data updates, reports, and optimization suggestions will appear periodically.");
        System.out.println("Press Ctrl+C to stop the application.");
    }
}