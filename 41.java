import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

// --- 1. Core Data Models ---

/**
 * Represents a user of the health monitoring system.
 * In a real app, this would include more detailed health history, goals, etc.
 */
class User {
    private String name;
    private int age;
    private double weightKg;
    private double heightCm;

    public User(String name, int age, double weightKg, double heightCm) {
        this.name = name;
        this.age = age;
        this.weightKg = weightKg;
        this.heightCm = heightCm;
    }

    public String getName() { return name; }
    public int getAge() { return age; }
    public double getWeightKg() { return weightKg; }
    public double getHeightCm() { return heightCm; }

    // Basic BMI calculation for potential advice
    public double getBMI() {
        if (heightCm == 0) return 0;
        double heightM = heightCm / 100.0;
        return weightKg / (heightM * heightM);
    }

    @Override
    public String toString() {
        return String.format("User: %s (Age: %d, Weight: %.1f kg, Height: %.1f cm, BMI: %.1f)",
                name, age, weightKg, heightCm, getBMI());
    }
}

/**
 * Enum for different types of health metrics.
 */
enum MetricType {
    HEART_RATE,
    STEPS,
    SLEEP_HOURS
}

/**
 * Abstract base class for all health metrics.
 */
abstract class HealthMetric {
    protected LocalDateTime timestamp;
    protected MetricType type;
    protected double value;

    public HealthMetric(LocalDateTime timestamp, MetricType type, double value) {
        this.timestamp = timestamp;
        this.type = type;
        this.value = value;
    }

    public LocalDateTime getTimestamp() { return timestamp; }
    public MetricType getType() { return type; }
    public double getValue() { return value; }

    @Override
    public String toString() {
        return String.format("[%s] %.1f", type.name(), value);
    }
}

/**
 * Represents a Heart Rate metric (beats per minute).
 */
class HeartRateMetric extends HealthMetric {
    public HeartRateMetric(LocalDateTime timestamp, double bpm) {
        super(timestamp, MetricType.HEART_RATE, bpm);
    }

    public double getBpm() { return value; }

    @Override
    public String toString() {
        return String.format("Heart Rate: %.0f bpm", value);
    }
}

/**
 * Represents a Steps metric (count).
 */
class StepsMetric extends HealthMetric {
    public StepsMetric(LocalDateTime timestamp, double count) {
        super(timestamp, MetricType.STEPS, count);
    }

    public int getCount() { return (int) value; }

    @Override
    public String toString() {
        return String.format("Steps: %d", (int) value);
    }
}

/**
 * Represents a Sleep metric (hours).
 */
class SleepMetric extends HealthMetric {
    public SleepMetric(LocalDateTime timestamp, double hours) {
        super(timestamp, MetricType.SLEEP_HOURS, hours);
    }

    public double getHours() { return value; }

    @Override
    public String toString() {
        return String.format("Sleep: %.1f hours", value);
    }
}

/**
 * A collection of health metrics recorded at a specific timestamp.
 */
class HealthRecord {
    private LocalDateTime timestamp;
    private Map<MetricType, HealthMetric> metrics;

    public HealthRecord(LocalDateTime timestamp) {
        this.timestamp = timestamp;
        this.metrics = new EnumMap<>(MetricType.class);
    }

    public void addMetric(HealthMetric metric) {
        metrics.put(metric.getType(), metric);
    }

    public HealthMetric getMetric(MetricType type) {
        return metrics.get(type);
    }

    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append(" - ");
        metrics.values().forEach(metric -> sb.append(metric.toString()).append(" | "));
        return sb.toString();
    }
}

// --- 2. Recommendation Output ---

/**
 * Enum for the type of recommendation.
 */
enum RecommendationType {
    ADVICE,
    ALERT
}

/**
 * Base class for all health recommendations.
 */
abstract class HealthRecommendation {
    protected RecommendationType type;
    protected String message;
    protected LocalDateTime timestamp;

    public HealthRecommendation(RecommendationType type, String message, LocalDateTime timestamp) {
        this.type = type;
        this.message = message;
        this.timestamp = timestamp;
    }

    public RecommendationType getType() { return type; }
    public String getMessage() { return message; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("[%s] %s: %s",
                timestamp.format(DateTimeFormatter.ofPattern("HH:mm")), type.name(), message);
    }
}

/**
 * Represents a health alert, indicating a potential issue.
 */
class HealthAlert extends HealthRecommendation {
    private String priority; // e.g., "High", "Medium", "Low"

    public HealthAlert(String message, LocalDateTime timestamp, String priority) {
        super(RecommendationType.ALERT, message, timestamp);
        this.priority = priority;
    }

    public String getPriority() { return priority; }

    @Override
    public String toString() {
        return String.format("[%s] ALERT (%s): %s",
                timestamp.format(DateTimeFormatter.ofPattern("HH:mm")), priority, message);
    }
}

/**
 * Represents a piece of health advice.
 */
class HealthAdvice extends HealthRecommendation {
    private String category; // e.g., "Activity", "Sleep", "Nutrition"

    public HealthAdvice(String message, LocalDateTime timestamp, String category) {
        super(RecommendationType.ADVICE, message, timestamp);
        this.category = category;
    }

    public String getCategory() { return category; }

    @Override
    public String toString() {
        return String.format("[%s] ADVICE (%s): %s",
                timestamp.format(DateTimeFormatter.ofPattern("HH:mm")), category, message);
    }
}

// --- 3. Data Management ---

/**
 * Stores and manages historical health records.
 */
class HealthDataStore {
    private List<HealthRecord> history;
    private int maxRecords; // To keep history manageable

    public HealthDataStore(int maxRecords) {
        this.history = new ArrayList<>();
        this.maxRecords = maxRecords;
    }

    public void addRecord(HealthRecord record) {
        history.add(record);
        // Keep history size limited
        if (history.size() > maxRecords) {
            history.remove(0);
        }
        // Sort by timestamp to ensure correct order for analysis
        history.sort(Comparator.comparing(HealthRecord::getTimestamp));
    }

    /**
     * Retrieves recent health records, up to a specified count.
     */
    public List<HealthRecord> getRecentRecords(int count) {
        if (history.size() <= count) {
            return new ArrayList<>(history);
        }
        return new ArrayList<>(history.subList(history.size() - count, history.size()));
    }

    /**
     * Retrieves the history of a specific metric.
     */
    public List<Double> getMetricHistory(MetricType type, int count) {
        return getRecentRecords(count).stream()
                .map(record -> record.getMetric(type))
                .filter(Objects::nonNull)
                .map(HealthMetric::getValue)
                .collect(Collectors.toList());
    }

    public List<HealthRecord> getAllRecords() {
        return new ArrayList<>(history);
    }
}

// --- 4. Wearable Device Simulation ---

/**
 * Simulates a wearable device generating health data.
 */
class WearableDeviceSimulator {
    private Random random = new Random();
    private User user;

    public WearableDeviceSimulator(User user) {
        this.user = user;
    }

    /**
     * Generates a simulated HealthRecord for the current time.
     * Data is somewhat randomized but within plausible ranges.
     */
    public HealthRecord generateHealthRecord() {
        LocalDateTime now = LocalDateTime.now();
        HealthRecord record = new HealthRecord(now);

        // Simulate Heart Rate (resting, active, etc. simplified)
        double baseHeartRate = 60 + random.nextGaussian() * 5; // Around 60-70 bpm resting
        if (random.nextDouble() < 0.3) { // Simulate some activity
            baseHeartRate += 20 + random.nextGaussian() * 10; // Higher HR
        }
        // Introduce occasional anomalies
        if (random.nextDouble() < 0.02) { // 2% chance of very high/low HR
            baseHeartRate = random.nextBoolean() ? (120 + random.nextDouble() * 40) : (35 + random.nextDouble() * 10);
        }
        record.addMetric(new HeartRateMetric(now, baseHeartRate));

        // Simulate Steps (daily count, accumulates)
        // For simplicity, each "record" adds a small number of steps
        double stepsAdded = 50 + random.nextDouble() * 200;
        record.addMetric(new StepsMetric(now, stepsAdded));

        // Simulate Sleep (daily total, assumes one "sleep record" per day)
        // For simulation, we'll assume this record represents a full night's sleep if generated at appropriate time
        double sleepHours = 7.0 + random.nextGaussian() * 1.5; // Around 7 hours
        // Introduce occasional anomalies
        if (random.nextDouble() < 0.05) { // 5% chance of very low sleep
            sleepHours = 3.0 + random.nextDouble() * 2;
        }
        record.addMetric(new SleepMetric(now, sleepHours));

        return record;
    }
}

// --- 5. AI/Recommendation Components ---

/**
 * Interface for analyzing a specific health metric and generating recommendations.
 */
interface MetricAnalyzer {
    List<HealthRecommendation> analyze(User user, List<HealthRecord> recentHistory);
}

/**
 * Analyzes heart rate data and generates recommendations.
 */
class HeartRateAnalyzer implements MetricAnalyzer {
    @Override
    public List<HealthRecommendation> analyze(User user, List<HealthRecord> recentHistory) {
        List<HealthRecommendation> recommendations = new ArrayList<>();
        if (recentHistory.isEmpty()) return recommendations;

        HealthRecord latestRecord = recentHistory.get(recentHistory.size() - 1);
        HeartRateMetric latestHr = (HeartRateMetric) latestRecord.getMetric(MetricType.HEART_RATE);

        if (latestHr == null) return recommendations;

        // Simplified age-based max heart rate for alerts
        int maxHrTarget = 220 - user.getAge();
        double restingHrThresholdLow = 45; // Below this is concerning
        double restingHrThresholdHigh = 90; // Above this is concerning for resting

        // For simplicity, we'll assume the latest HR is representative of "current state"
        // In a real system, you'd differentiate resting vs. active HR using activity data.

        if (latestHr.getBpm() < restingHrThresholdLow) {
            recommendations.add(new HealthAlert("Extremely low heart rate detected (" + (int) latestHr.getBpm() + " bpm). Seek medical advice if persistent.", latestRecord.getTimestamp(), "High"));
        } else if (latestHr.getBpm() > 100 && latestHr.getBpm() < maxHrTarget * 0.8) { // High but not dangerously high, could be activity
            recommendations.add(new HealthAdvice("Your heart rate is elevated (" + (int) latestHr.getBpm() + " bpm). Ensure you are well-hydrated and take breaks.", latestRecord.getTimestamp(), "Cardio"));
        } else if (latestHr.getBpm() > maxHrTarget * 0.8) { // Potentially very high
            recommendations.add(new HealthAlert("Very high heart rate detected (" + (int) latestHr.getBpm() + " bpm). Rest immediately and consult a doctor if it doesn't normalize.", latestRecord.getTimestamp(), "High"));
        } else if (latestHr.getBpm() > restingHrThresholdHigh) {
            recommendations.add(new HealthAdvice("Your resting heart rate seems a bit high (" + (int) latestHr.getBpm() + " bpm). Regular exercise and stress reduction can help.", latestRecord.getTimestamp(), "Cardio"));
        }

        // Analyze trend over last few records (e.g., last 5 records)
        List<Double> recentBpm = recentHistory.stream()
                .filter(r -> r.getMetric(MetricType.HEART_RATE) != null)
                .map(r -> r.getMetric(MetricType.HEART_RATE).getValue())
                .collect(Collectors.toList());

        if (recentBpm.size() >= 5) {
            double averageRecent = recentBpm.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            if (averageRecent > 85) {
                recommendations.add(new HealthAdvice("Your average heart rate over the last few periods is elevated. Consider stress management techniques.", latestRecord.getTimestamp(), "Stress"));
            }
        }
        return recommendations;
    }
}

/**
 * Analyzes steps data and generates recommendations.
 */
class StepsAnalyzer implements MetricAnalyzer {
    @Override
    public List<HealthRecommendation> analyze(User user, List<HealthRecord> recentHistory) {
        List<HealthRecommendation> recommendations = new ArrayList<>();
        if (recentHistory.isEmpty()) return recommendations;

        // Get daily step totals (simplified: sum up steps from records within a "day")
        Map<LocalDateTime, Integer> dailySteps = new HashMap<>();
        for (HealthRecord record : recentHistory) {
            StepsMetric steps = (StepsMetric) record.getMetric(MetricType.STEPS);
            if (steps != null) {
                LocalDateTime dayKey = record.getTimestamp().toLocalDate().atStartOfDay();
                dailySteps.merge(dayKey, steps.getCount(), Integer::sum);
            }
        }

        // Analyze the most recent "day"
        Optional<Map.Entry<LocalDateTime, Integer>> latestDayEntry = dailySteps.entrySet().stream()
                .max(Comparator.comparing(Map.Entry::getKey));

        if (latestDayEntry.isPresent()) {
            int latestDaySteps = latestDayEntry.get().getValue();
            if (latestDaySteps < 3000) {
                recommendations.add(new HealthAdvice("Your daily step count is quite low (" + latestDaySteps + " steps). Try to incorporate more movement into your day.", latestDayEntry.get().getKey(), "Activity"));
            } else if (latestDaySteps >= 3000 && latestDaySteps < 7000) {
                recommendations.add(new HealthAdvice("Good effort on steps (" + latestDaySteps + " steps)! Aim for 7,000-10,000 for optimal health.", latestDayEntry.get().getKey(), "Activity"));
            } else if (latestDaySteps >= 10000) {
                recommendations.add(new HealthAdvice("Excellent job reaching over 10,000 steps today! Keep up the great work!", latestDayEntry.get().getKey(), "Activity"));
            }
        }

        // Analyze trend over last 3 "days"
        if (dailySteps.size() >= 3) {
            List<Integer> last3DaysSteps = dailySteps.entrySet().stream()
                    .sorted(Comparator.comparing(Map.Entry::getKey).reversed())
                    .limit(3)
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());

            double avgLast3Days = last3DaysSteps.stream().mapToDouble(Integer::doubleValue).average().orElse(0.0);
            if (avgLast3Days < 4000) {
                recommendations.add(new HealthAdvice("Your activity levels have been consistently low over the past few days. Small changes can make a big difference!", latestDayEntry.get().getKey(), "Activity"));
            }
        }

        return recommendations;
    }
}

/**
 * Analyzes sleep data and generates recommendations.
 */
class SleepAnalyzer implements MetricAnalyzer {
    @Override
    public List<HealthRecommendation> analyze(User user, List<HealthRecord> recentHistory) {
        List<HealthRecommendation> recommendations = new ArrayList<>();
        if (recentHistory.isEmpty()) return recommendations;

        // Get sleep hours from records that are likely representing a "night's sleep"
        // For simplicity, we'll just take the latest sleep metric as the most recent full sleep
        List<Double> recentSleepHours = recentHistory.stream()
                .filter(r -> r.getMetric(MetricType.SLEEP_HOURS) != null)
                .map(r -> r.getMetric(MetricType.SLEEP_HOURS).getValue())
                .collect(Collectors.toList());

        if (recentSleepHours.isEmpty()) return recommendations;

        double latestSleepHours = recentSleepHours.get(recentSleepHours.size() - 1);
        LocalDateTime latestSleepTimestamp = recentHistory.get(recentHistory.size() - 1).getTimestamp();

        if (latestSleepHours < 4.0) {
            recommendations.add(new HealthAlert("Critically low sleep detected (" + latestSleepHours + " hours). Chronic sleep deprivation can seriously impact health.", latestSleepTimestamp, "High"));
        } else if (latestSleepHours < 6.0) {
            recommendations.add(new HealthAdvice("You slept " + latestSleepHours + " hours. Aim for 7-9 hours of sleep for optimal recovery and cognitive function.", latestSleepTimestamp, "Sleep"));
        } else if (latestSleepHours >= 7.0 && latestSleepHours <= 9.0) {
            recommendations.add(new HealthAdvice("Great job on getting " + latestSleepHours + " hours of sleep! Consistency is key for good sleep hygiene.", latestSleepTimestamp, "Sleep"));
        }

        // Analyze trend over last 3 sleep periods
        if (recentSleepHours.size() >= 3) {
            double averageLast3Sleep = recentSleepHours.subList(Math.max(0, recentSleepHours.size() - 3), recentSleepHours.size())
                    .stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            if (averageLast3Sleep < 6.5) {
                recommendations.add(new HealthAdvice("Your average sleep over the last few days has been below recommended levels. Review your sleep routine.", latestSleepTimestamp, "Sleep"));
            }
        }
        return recommendations;
    }
}

/**
 * The central recommendation engine that orchestrates metric analysis.
 * This simulates the "AI" by applying a set of rules and analyzing trends.
 */
class RecommendationEngine {
    private List<MetricAnalyzer> analyzers;

    public RecommendationEngine() {
        this.analyzers = new ArrayList<>();
        // Register all specific metric analyzers
        analyzers.add(new HeartRateAnalyzer());
        analyzers.add(new StepsAnalyzer());
        analyzers.add(new SleepAnalyzer());
    }

    /**
     * Generates a list of health recommendations based on user data and historical records.
     * @param user The user profile.
     * @param dataStore The historical health data.
     * @return A list of generated HealthRecommendation objects.
     */
    public List<HealthRecommendation> generateRecommendations(User user, HealthDataStore dataStore) {
        List<HealthRecommendation> allRecommendations = new ArrayList<>();
        // For simplicity, we'll pass all available history to each analyzer.
        // In a real system, you might fetch specific time windows per analyzer.
        List<HealthRecord> fullHistory = dataStore.getAllRecords();

        for (MetricAnalyzer analyzer : analyzers) {
            allRecommendations.addAll(analyzer.analyze(user, fullHistory));
        }

        // Remove duplicate messages (if different analyzers generate similar advice)
        return allRecommendations.stream()
                .collect(Collectors.groupingBy(HealthRecommendation::getMessage))
                .values().stream()
                .map(list -> list.get(0)) // Take the first one if messages are identical
                .sorted(Comparator.comparing(HealthRecommendation::getTimestamp).reversed()) // Sort by most recent first
                .collect(Collectors.toList());
    }
}

// --- 6. Main Application ---

/**
 * The main application for the Health Monitoring Platform.
 * Orchestrates data simulation, storage, and recommendation generation.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world health monitoring
 * platform would involve:
 * - Direct integration with actual wearable devices via APIs (Bluetooth, cloud services).
 * - Real-time data streaming and processing.
 * - Advanced machine learning models (e.g., neural networks) for more nuanced predictions and personalization.
 * - Secure storage of sensitive health data (HIPAA/GDPR compliance).
 * - A rich graphical user interface for data visualization and interaction.
 * - Medical professional oversight for alert interpretation.
 * This simulation focuses on the logical structure and interaction flow within a Java context.
 */
public class HealthMonitorApp {
    private User user;
    private WearableDeviceSimulator deviceSimulator;
    private HealthDataStore dataStore;
    private RecommendationEngine recommendationEngine;
    private ScheduledExecutorService scheduler;
    private Scanner scanner;
    private volatile boolean running = true;

    public HealthMonitorApp() {
        // Initialize user profile
        this.user = new User("John Doe", 35, 75.0, 175.0); // Example user
        this.deviceSimulator = new WearableDeviceSimulator(user);
        this.dataStore = new HealthDataStore(100); // Keep last 100 health records
        this.recommendationEngine = new RecommendationEngine();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.scanner = new Scanner(System.in);
    }

    public void startMonitoring() {
        System.out.println("--- Starting Health Monitoring Platform ---");
        System.out.println(user);
        System.out.println("Type 'help' for available commands.");

        // Schedule periodic data collection and analysis
        scheduler.scheduleAtFixedRate(this::collectAndAnalyzeData, 0, 5, TimeUnit.SECONDS); // Every 5 seconds

        handleUserInput(); // Handle user input concurrently
    }

    private void collectAndAnalyzeData() {
        if (!running) return;

        System.out.println("\n--- Data Collection Cycle --- " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        HealthRecord newRecord = deviceSimulator.generateHealthRecord();
        dataStore.addRecord(newRecord);
        System.out.println("  New record: " + newRecord);

        // Run recommendation engine
        List<HealthRecommendation> recommendations = recommendationEngine.generateRecommendations(user, dataStore);
        if (!recommendations.isEmpty()) {
            System.out.println("--- New Recommendations/Alerts ---");
            recommendations.forEach(System.out::println);
        } else {
            System.out.println("  No new recommendations or alerts at this time.");
        }
        System.out.print("\nMonitor> "); // Reprint prompt after cycle
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("Monitor> ");
            String command = scanner.nextLine().trim();

            switch (command.toLowerCase()) {
                case "history":
                    displayHealthHistory();
                    break;
                case "recommendations":
                    displayCurrentRecommendations();
                    break;
                case "user":
                    System.out.println(user);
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

    private void displayHealthHistory() {
        System.out.println("\n--- Recent Health History ---");
        List<HealthRecord> records = dataStore.getAllRecords();
        if (records.isEmpty()) {
            System.out.println("No historical data yet.");
        } else {
            records.forEach(System.out::println);
        }
    }

    private void displayCurrentRecommendations() {
        System.out.println("\n--- Current Recommendations ---");
        List<HealthRecommendation> recommendations = recommendationEngine.generateRecommendations(user, dataStore);
        if (recommendations.isEmpty()) {
            System.out.println("No recommendations or alerts at this moment.");
        } else {
            recommendations.forEach(System.out::println);
        }
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  history             - Display all stored health records.");
        System.out.println("  recommendations     - Generate and display current health recommendations/alerts.");
        System.out.println("  user                - Display user profile information.");
        System.out.println("  help                - Show this help message.");
        System.out.println("  exit                - Shut down the platform.");
        System.out.println("--------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Health Monitoring Platform ---");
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
        System.out.println("Platform shut down successfully. Stay healthy!");
    }

    public static void main(String[] args) {
        HealthMonitorApp app = new HealthMonitorApp();
        try {
            app.startMonitoring();
        } finally {
            app.shutdown(); // Ensure graceful shutdown even on unexpected termination
        }
    }
}