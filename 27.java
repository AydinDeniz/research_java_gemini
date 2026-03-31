import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

public class AIFinanceManager {

    public static void main(String[] args) {
        FinanceSystem system = new FinanceSystem();
        
        // Setup initial user data
        system.setBudget("Food", 500.0);
        system.setBudget("Entertainment", 200.0);
        system.setBudget("Utilities", 300.0);

        // Simulate expense tracking
        system.addExpense("Food", 50.0, "Grocery Store");
        system.addExpense("Food", 30.0, "Restaurant");
        system.addExpense("Entertainment", 150.0, "Cinema");
        
        System.out.println("--- AI Financial Dashboard ---");
        system.printStatus();

        System.out.println("\n--- AI Financial Advice ---");
        System.out.println(system.getAIAdvice());

        System.out.println("\n--- Real-time Market Data (Mock API) ---");
        system.fetchMarketData().forEach((ticker, price) -> 
            System.out.printf("%s: $%.2f\n", ticker, price));

        System.out.println("\n--- AI Investment Recommendations ---");
        system.getInvestmentAdvice().forEach(System.out::println);
    }

    // --- Data Models ---
    record Expense(String category, double amount, LocalDateTime timestamp, String description) {}

    static class Budget {
        double limit;
        double spent;

        Budget(double limit) { this.limit = limit; this.spent = 0; }
        double getRemaining() { return limit - spent; }
    }

    // --- Core System ---
    static class FinanceSystem {
        private final Map<String, Budget> budgets = new ConcurrentHashMap<>();
        private final List<Expense> expenses = new CopyOnWriteArrayList<>();
        private final AIEngine aiEngine = new AIEngine();
        private final FinancialApiService apiService = new FinancialApiService();

        public void setBudget(String category, double limit) {
            budgets.put(category, new Budget(limit));
        }

        public void addExpense(String category, double amount, String description) {
            expenses.add(new Expense(category, amount, LocalDateTime.now(), description));
            Budget b = budgets.get(category);
            if (b != null) {
                b.spent += amount;
            }
        }

        public void printStatus() {
            budgets.forEach((cat, b) -> {
                double percent = (b.spent / b.limit) * 100;
                System.out.printf("Category: %-15s | Spent: %8.2f / %8.2f (%5.1f%%) | Remaining: %8.2f\n",
                        cat, b.spent, b.limit, percent, b.getRemaining());
            });
        }

        public String getAIAdvice() {
            return aiEngine.analyzeSpending(budgets, expenses);
        }

        public Map<String, Double> fetchMarketData() {
            return apiService.getLatestPrices();
        }

        public List<String> getInvestmentAdvice() {
            double totalSavings = budgets.values().stream().mapToDouble(Budget::getRemaining).sum();
            return aiEngine.suggestInvestments(totalSavings, apiService.getLatestPrices());
        }
    }

    // --- AI Logic Component ---
    static class AIEngine {
        public String analyzeSpending(Map<String, Budget> budgets, List<Expense> expenses) {
            StringBuilder advice = new StringBuilder();
            for (Map.Entry<String, Budget> entry : budgets.entrySet()) {
                double ratio = entry.getValue().spent / entry.getValue().limit;
                if (ratio > 0.9) {
                    advice.append("[CRITICAL] You have exhausted ").append(String.format("%.1f%%", ratio * 100))
                          .append(" of your ").append(entry.getKey()).append(" budget. Stop non-essential spending!\n");
                } else if (ratio > 0.7) {
                    advice.append("[WARNING] ").append(entry.getKey()).append(" spending is high. Consider cutting back.\n");
                }
            }
            if (advice.isEmpty()) advice.append("[GOOD] Your spending is well within your budget limits. Keep it up!");
            return advice.toString();
        }

        public List<String> suggestInvestments(double savings, Map<String, Double> marketData) {
            List<String> suggestions = new ArrayList<>();
            if (savings <= 0) {
                suggestions.add("Focus on building an emergency fund before investing.");
                return suggestions;
            }

            double btcPrice = marketData.getOrDefault("BTC", 0.0);
            double spyPrice = marketData.getOrDefault("SPY", 0.0);

            if (savings > 1000) {
                suggestions.add("Diversify: Allocate 70% to Index Funds (SPY at $" + spyPrice + ") and 20% to Bonds.");
            }
            if (savings > 5000) {
                suggestions.add("High Risk/Reward: Consider allocating 5-10% to Digital Assets (BTC at $" + btcPrice + ").");
            }
            suggestions.add("Current Recommendation: Dollar-cost average into the market to mitigate volatility.");
            return suggestions;
        }
    }

    // --- Mock External API Service ---
    static class FinancialApiService {
        public Map<String, Double> getLatestPrices() {
            // Simulating an API call to a financial data provider
            Map<String, Double> prices = new HashMap<>();
            prices.put("AAPL", 185.40 + ThreadLocalRandom.current().nextDouble(-2, 2));
            prices.put("SPY", 510.12 + ThreadLocalRandom.current().nextDouble(-5, 5));
            prices.put("BTC", 65000.0 + ThreadLocalRandom.current().nextDouble(-1000, 1000));
            prices.put("GOLD", 2300.50 + ThreadLocalRandom.current().nextDouble(-10, 10));
            return prices;
        }
    }
}