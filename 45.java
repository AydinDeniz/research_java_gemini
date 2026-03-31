import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

// --- 1. Data Models ---

/**
 * Represents a single weather observation at a specific time and location.
 */
class WeatherData {
    private LocalDateTime timestamp;
    private String location;
    private double temperatureCelsius;
    private double humidityPercent;
    private double windSpeedKmh;
    private double precipitationChancePercent; // Probability of rain/snow

    public WeatherData(LocalDateTime timestamp, String location, double temperatureCelsius,
                       double humidityPercent, double windSpeedKmh, double precipitationChancePercent) {
        this.timestamp = timestamp;
        this.location = location;
        this.temperatureCelsius = temperatureCelsius;
        this.humidityPercent = humidityPercent;
        this.windSpeedKmh = windSpeedKmh;
        this.precipitationChancePercent = precipitationChancePercent;
    }

    // Getters
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getLocation() { return location; }
    public double getTemperatureCelsius() { return temperatureCelsius; }
    public double getHumidityPercent() { return humidityPercent; }
    public double getWindSpeedKmh() { return windSpeedKmh; }
    public double getPrecipitationChancePercent() { return precipitationChancePercent; }

    @Override
    public String toString() {
        return String.format("%s - %s: %.1f°C, Humidity: %.0f%%, Wind: %.0f km/h, Precip: %.0f%%",
                timestamp.format(DateTimeFormatter.ofPattern("HH:mm")), location,
                temperatureCelsius, humidityPercent, windSpeedKmh, precipitationChancePercent);
    }
}

/**
 * Represents a weather forecast for a future time.
 */
class Forecast {
    private LocalDateTime forecastTime; // When this forecast is valid for
    private LocalDateTime generatedTime; // When this forecast was generated
    private String location;
    private double predictedTemperatureCelsius;
    private double predictedHumidityPercent;
    private double predictedWindSpeedKmh;
    private double predictedPrecipitationChancePercent;
    private String conditionsSummary; // e.g., "Partly Cloudy", "Heavy Rain"

    public Forecast(LocalDateTime forecastTime, LocalDateTime generatedTime, String location,
                    double predictedTemperatureCelsius, double predictedHumidityPercent,
                    double predictedWindSpeedKmh, double predictedPrecipitationChancePercent,
                    String conditionsSummary) {
        this.forecastTime = forecastTime;
        this.generatedTime = generatedTime;
        this.location = location;
        this.predictedTemperatureCelsius = predictedTemperatureCelsius;
        this.predictedHumidityPercent = predictedHumidityPercent;
        this.predictedWindSpeedKmh = predictedWindSpeedKmh;
        this.predictedPrecipitationChancePercent = predictedPrecipitationChancePercent;
        this.conditionsSummary = conditionsSummary;
    }

    // Getters
    public LocalDateTime getForecastTime() { return forecastTime; }
    public LocalDateTime getGeneratedTime() { return generatedTime; }
    public String getLocation() { return location; }
    public double getPredictedTemperatureCelsius() { return predictedTemperatureCelsius; }
    public double getPredictedHumidityPercent() { return predictedHumidityPercent; }
    public double getPredictedWindSpeedKmh() { return predictedWindSpeedKmh; }
    public double getPredictedPrecipitationChancePercent() { return predictedPrecipitationChancePercent; }
    public String getConditionsSummary() { return conditionsSummary; }

    @Override
    public String toString() {
        return String.format("%s - %s: %.1f°C, Humidity: %.0f%%, Wind: %.0f km/h, Precip: %.0f%%, Conditions: %s",
                forecastTime.format(DateTimeFormatter.ofPattern("HH:mm")), location,
                predictedTemperatureCelsius, predictedHumidityPercent, predictedWindSpeedKmh,
                predictedPrecipitationChancePercent, conditionsSummary);
    }
}

/**
 * Represents an insight or trend identified through climate change analysis.
 */
class ClimateInsight {
    enum ImpactLevel { LOW, MEDIUM, HIGH, CRITICAL }

    private String title;
    private String description;
    private ImpactLevel impact;
    private LocalDateTime analysisDate;
    private String region;

    public ClimateInsight(String title, String description, ImpactLevel impact, String region) {
        this.title = title;
        this.description = description;
        this.impact = impact;
        this.analysisDate = LocalDateTime.now();
        this.region = region;
    }

    // Getters
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public ImpactLevel getImpact() { return impact; }
    public LocalDateTime getAnalysisDate() { return analysisDate; }
    public String getRegion() { return region; }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s, %s): %s",
                impact, title, region, analysisDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")), description);
    }
}

// --- 2. Data Source (API Simulation) ---

/**
 * Interface for fetching raw weather data.
 */
interface WeatherDataSource {
    WeatherData getCurrentWeather(String location);
    List<WeatherData> getHistoricalWeather(String location, int days); // For model training/analysis
}

/**
 * Simulates an external weather API. Generates random but plausible data.
 */
class MockWeatherAPI implements WeatherDataSource {
    private Random random = new Random();
    private String[] conditions = {"Clear Sky", "Partly Cloudy", "Cloudy", "Light Rain", "Heavy Rain", "Thunderstorms", "Snow"};

    @Override
    public WeatherData getCurrentWeather(String location) {
        LocalDateTime now = LocalDateTime.now();
        double temp = 15.0 + (random.nextDouble() * 10.0 - 5.0); // Base 15C, +/- 5C
        double humidity = 60.0 + (random.nextDouble() * 20.0 - 10.0); // Base 60%, +/- 10%
        double wind = 10.0 + (random.nextDouble() * 15.0); // Base 10km/h, up to 25km/h
        double precipChance = random.nextDouble() * 100.0; // 0-100%

        // Make data slightly more coherent
        if (precipChance > 70) temp -= random.nextDouble() * 3; // Colder with high precip
        if (precipChance < 20) humidity -= random.nextDouble() * 10; // Drier with low precip

        return new WeatherData(now, location, temp, humidity, wind, precipChance);
    }

    @Override
    public List<WeatherData> getHistoricalWeather(String location, int days) {
        List<WeatherData> historical = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < days; i++) {
            // Simulate daily average data for simplicity
            LocalDateTime day = now.minusDays(days - 1 - i);
            double temp = 10.0 + (random.nextDouble() * 15.0);
            double humidity = 70.0 + (random.nextDouble() * 15.0 - 7.5);
            double wind = 15.0 + (random.nextDouble() * 10.0);
            double precipChance = random.nextDouble() * 100.0;
            historical.add(new WeatherData(day, location, temp, humidity, wind, precipChance));
        }
        return historical;
    }
}

// --- 3. Prediction Model (ML Simulation) ---

/**
 * Interface for a weather prediction model.
 */
interface WeatherPredictionModel {
    Forecast predict(String location, List<WeatherData> historicalData, int hoursAhead);
}

/**
 * A very simple, rules-based "ML" model.
 * It predicts based on recent averages and adds some randomness,
 * simulating a basic regression model's output.
 */
class SimpleRegressionModel implements WeatherPredictionModel {
    private Random random = new Random();
    private String[] conditions = {"Clear Sky", "Partly Cloudy", "Cloudy", "Light Rain", "Heavy Rain", "Thunderstorms", "Snow"};

    @Override
    public Forecast predict(String location, List<WeatherData> historicalData, int hoursAhead) {
        if (historicalData.isEmpty()) {
            // Fallback if no historical data
            return new Forecast(LocalDateTime.now().plusHours(hoursAhead), LocalDateTime.now(), location,
                    18.0, 65.0, 15.0, 30.0, "Partly Cloudy");
        }

        // Use the last few data points for a "trend"
        List<WeatherData> recentData = historicalData.stream()
                .sorted(Comparator.comparing(WeatherData::getTimestamp).reversed())
                .limit(5) // Consider last 5 observations
                .collect(Collectors.toList());

        double avgTemp = recentData.stream().mapToDouble(WeatherData::getTemperatureCelsius).average().orElse(15.0);
        double avgHumidity = recentData.stream().mapToDouble(WeatherData::getHumidityPercent).average().orElse(60.0);
        double avgWind = recentData.stream().mapToDouble(WeatherData::getWindSpeedKmh).average().orElse(10.0);
        double avgPrecip = recentData.stream().mapToDouble(WeatherData::getPrecipitationChancePercent).average().orElse(30.0);

        // Apply some "prediction logic" and randomness
        double predictedTemp = avgTemp + (random.nextDouble() * 4.0 - 2.0); // +/- 2C
        double predictedHumidity = avgHumidity + (random.nextDouble() * 10.0 - 5.0); // +/- 5%
        double predictedWind = avgWind + (random.nextDouble() * 8.0 - 4.0); // +/- 4km/h
        double predictedPrecip = avgPrecip + (random.nextDouble() * 20.0 - 10.0); // +/- 10%

        // Clamp values
        predictedHumidity = Math.max(0, Math.min(100, predictedHumidity));
        predictedPrecip = Math.max(0, Math.min(100, predictedPrecip));
        predictedWind = Math.max(0, predictedWind);

        String predictedConditions = getConditionsFromPrecipitation(predictedPrecip);

        System.out.println(String.format("  [ML Model] Generated forecast for %s in %d hours.", location, hoursAhead));
        return new Forecast(LocalDateTime.now().plusHours(hoursAhead), LocalDateTime.now(), location,
                predictedTemp, predictedHumidity, predictedWind, predictedPrecip, predictedConditions);
    }

    private String getConditionsFromPrecipitation(double precipChance) {
        if (precipChance > 80) return "Heavy Rain";
        if (precipChance > 50) return "Light Rain";
        if (precipChance > 30) return "Cloudy";
        if (precipChance > 10) return "Partly Cloudy";
        return "Clear Sky";
    }
}

// --- 4. Climate Analysis (Simulation) ---

/**
 * Interface for climate change analysis.
 */
interface ClimateAnalyzer {
    List<ClimateInsight> analyzeClimateTrends(String location, List<WeatherData> historicalData);
}

/**
 * A mock climate analyzer that provides predefined insights or simple trend detection.
 */
class MockClimateAnalyzer implements ClimateAnalyzer {
    private Random random = new Random();

    @Override
    public List<ClimateInsight> analyzeClimateTrends(String location, List<WeatherData> historicalData) {
        List<ClimateInsight> insights = new ArrayList<>();
        System.out.println(String.format("  [Climate Analyzer] Analyzing climate trends for %s...", location));

        // Simulate some long-term trends based on historical data
        if (historicalData.size() > 30) { // Need at least a month of data for basic trends
            double avgTempLast30Days = historicalData.stream()
                    .filter(d -> d.getTimestamp().isAfter(LocalDateTime.now().minusDays(30)))
                    .mapToDouble(WeatherData::getTemperatureCelsius)
                    .average()
                    .orElse(0.0);

            double avgTempLastYear = historicalData.stream()
                    .filter(d -> d.getTimestamp().isAfter(LocalDateTime.now().minusDays(365)))
                    .mapToDouble(WeatherData::getTemperatureCelsius)
                    .average()
                    .orElse(0.0);

            if (avgTempLastYear > 18.0 && random.nextDouble() < 0.7) { // If generally warm
                insights.add(new ClimateInsight(
                        "Increased Average Temperatures",
                        String.format("Average temperature in %s over the last year was %.1f°C, indicating a warming trend.", location, avgTempLastYear),
                        ClimateInsight.ImpactLevel.MEDIUM, location
                ));
            }

            if (historicalData.stream().filter(d -> d.getPrecipitationChancePercent() > 70).count() > historicalData.size() * 0.3 && random.nextDouble() < 0.5) {
                insights.add(new ClimateInsight(
                        "Higher Precipitation Frequency",
                        String.format("%s has experienced an unusually high number of rainy days (%.0f%% of days) in recent months.", location, (double)historicalData.stream().filter(d -> d.getPrecipitationChancePercent() > 70).count() / historicalData.size() * 100),
                        ClimateInsight.ImpactLevel.LOW, location
                ));
            }
        }

        // Add some generic, but plausible, climate insights
        if (random.nextDouble() < 0.3) {
            insights.add(new ClimateInsight(
                    "Potential for Extreme Weather Events",
                    "Data suggests a slight increase in the variability of weather patterns, potentially leading to more extreme events.",
                    ClimateInsight.ImpactLevel.HIGH, location
            ));
        }
        if (random.nextDouble() < 0.2) {
            insights.add(new ClimateInsight(
                    "Local Ecosystem Impact",
                    "Long-term temperature shifts may be impacting local flora and fauna, requiring ecological monitoring.",
                    ClimateInsight.ImpactLevel.MEDIUM, location
            ));
        }

        System.out.println(String.format("  [Climate Analyzer] Analysis complete. Found %d insights.", insights.size()));
        return insights;
    }
}

// --- 5. Visualization (Text-based) ---

/**
 * Handles the display of weather information to the console.
 */
class TextVisualizationEngine {

    public void displayCurrentWeather(WeatherData current) {
        System.out.println("\n--- Current Weather ---");
        System.out.println(String.format("Location: %s", current.getLocation()));
        System.out.println(String.format("Time: %s", current.getTimestamp().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        System.out.println(String.format("Temperature: %.1f°C", current.getTemperatureCelsius()));
        System.out.println(String.format("Humidity: %.0f%%", current.getHumidityPercent()));
        System.out.println(String.format("Wind Speed: %.0f km/h", current.getWindSpeedKmh()));
        System.out.println(String.format("Precipitation Chance: %.0f%%", current.getPrecipitationChancePercent()));
        System.out.println("-----------------------");
    }

    public void displayForecasts(List<Forecast> forecasts) {
        System.out.println("\n--- Weather Forecasts ---");
        if (forecasts.isEmpty()) {
            System.out.println("No forecasts available.");
            return;
        }
        forecasts.forEach(forecast -> {
            System.out.println(String.format("  %s for %s:",
                    forecast.getForecastTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                    forecast.getLocation()));
            System.out.println(String.format("    Temp: %.1f°C, Humidity: %.0f%%, Wind: %.0f km/h",
                    forecast.getPredictedTemperatureCelsius(), forecast.getPredictedHumidityPercent(),
                    forecast.getPredictedWindSpeedKmh()));
            System.out.println(String.format("    Precip: %.0f%%, Conditions: %s",
                    forecast.getPredictedPrecipitationChancePercent(), forecast.getConditionsSummary()));
            System.out.println("    (Generated: " + forecast.getGeneratedTime().format(DateTimeFormatter.ofPattern("HH:mm")) + ")");
        });
        System.out.println("-------------------------");
    }

    public void displayClimateAnalysis(List<ClimateInsight> insights) {
        System.out.println("\n--- Climate Change Analysis ---");
        if (insights.isEmpty()) {
            System.out.println("No specific climate insights at this time.");
            return;
        }
        insights.forEach(insight -> {
            System.out.println(insight);
            System.out.println("-------------------------------");
        });
    }

    public void displayHistoricalData(List<WeatherData> historicalData) {
        System.out.println("\n--- Historical Weather Data ---");
        if (historicalData.isEmpty()) {
            System.out.println("No historical data available.");
            return;
        }
        historicalData.stream()
                .sorted(Comparator.comparing(WeatherData::getTimestamp))
                .forEach(System.out::println);
        System.out.println("-------------------------------");
    }
}

// --- 6. Orchestration Service ---

/**
 * Orchestrates the fetching, prediction, and analysis of weather data.
 */
class WeatherService {
    private WeatherDataSource dataSource;
    private WeatherPredictionModel predictionModel;
    private ClimateAnalyzer climateAnalyzer;
    private String location;

    // In-memory storage for current and historical data
    private WeatherData currentWeatherData;
    private List<WeatherData> historicalData; // Stores data for climate analysis and model training
    private List<Forecast> currentForecasts;
    private List<ClimateInsight> currentClimateInsights;

    public WeatherService(String location, WeatherDataSource dataSource,
                          WeatherPredictionModel predictionModel, ClimateAnalyzer climateAnalyzer) {
        this.location = location;
        this.dataSource = dataSource;
        this.predictionModel = predictionModel;
        this.climateAnalyzer = climateAnalyzer;
        this.historicalData = new ArrayList<>();
        this.currentForecasts = new ArrayList<>();
        this.currentClimateInsights = new ArrayList<>();
        System.out.println(String.format("[WeatherService] Initialized for location: %s", location));
    }

    /**
     * Fetches new data, updates historical records, and triggers predictions/analysis.
     */
    public void updateAllData() {
        System.out.println("\n[WeatherService] Starting data update cycle...");

        // 1. Fetch current weather
        currentWeatherData = dataSource.getCurrentWeather(location);
        System.out.println(String.format("  [WeatherService] Fetched current weather: %s", currentWeatherData.toString()));

        // 2. Update historical data (keep a rolling window, e.g., 30 days of hourly data)
        historicalData.add(currentWeatherData);
        // Prune old data (e.g., keep last 720 records for 30 days * 24 hours)
        if (historicalData.size() > 720) {
            historicalData = historicalData.subList(historicalData.size() - 720, historicalData.size());
        }
        System.out.println(String.format("  [WeatherService] Historical data size: %d", historicalData.size()));


        // 3. Generate forecasts (e.g., for next 6, 12, 24 hours)
        currentForecasts.clear();
        currentForecasts.add(predictionModel.predict(location, historicalData, 6));
        currentForecasts.add(predictionModel.predict(location, historicalData, 12));
        currentForecasts.add(predictionModel.predict(location, historicalData, 24));

        // 4. Run climate analysis (less frequently, only if enough historical data)
        if (historicalData.size() >= 30) { // At least 30 data points (e.g., 30 hours)
            currentClimateInsights = climateAnalyzer.analyzeClimateTrends(location, historicalData);
        } else {
            System.out.println("  [WeatherService] Not enough historical data for climate analysis yet.");
            currentClimateInsights.clear();
        }

        System.out.println("[WeatherService] Data update cycle complete.");
    }

    public WeatherData getCurrentWeatherData() {
        return currentWeatherData;
    }

    public List<Forecast> getCurrentForecasts() {
        return Collections.unmodifiableList(currentForecasts);
    }

    public List<ClimateInsight> getCurrentClimateInsights() {
        return Collections.unmodifiableList(currentClimateInsights);
    }

    public List<WeatherData> getHistoricalData() {
        return Collections.unmodifiableList(historicalData);
    }
}

// --- 7. Main Application ---

/**
 * The main application for the Advanced Weather Prediction System.
 * Provides a command-line interface and schedules live updates.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world system would involve:
 * - Integration with actual weather APIs (e.g., OpenWeatherMap, AccuWeather).
 * - Advanced machine learning frameworks (e.g., TensorFlow for Java, Deeplearning4j) for prediction.
 * - Robust data storage (e.g., time-series databases like InfluxDB) for historical data.
 * - A rich graphical user interface (e.g., JavaFX, web frontend) for visualizations.
 * - Scalability for multiple locations and real-time data streams.
 * This simulation focuses on the logical structure and interaction flow within a Java context.
 */
public class WeatherApp {
    private WeatherService weatherService;
    private TextVisualizationEngine visualizationEngine;
    private ScheduledExecutorService scheduler;
    private Scanner scanner;
    private volatile boolean running = true;

    public WeatherApp(String location) {
        this.weatherService = new WeatherService(location, new MockWeatherAPI(), new SimpleRegressionModel(), new MockClimateAnalyzer());
        this.visualizationEngine = new TextVisualizationEngine();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("\n--- Advanced Weather Prediction System ---");
        System.out.println("Welcome! Providing detailed forecasts and climate insights.");
        printHelp();

        // Initial data fetch
        weatherService.updateAllData();
        visualizationEngine.displayCurrentWeather(weatherService.getCurrentWeatherData());
        visualizationEngine.displayForecasts(weatherService.getCurrentForecasts());

        // Schedule periodic updates (e.g., every 10 seconds for simulation)
        scheduler.scheduleAtFixedRate(this::scheduledUpdate, 10, 10, TimeUnit.SECONDS);

        handleUserInput(); // Handle user input concurrently
    }

    private void scheduledUpdate() {
        if (!running) return;
        System.out.println("\n[SYSTEM] Auto-updating weather data...");
        weatherService.updateAllData();
        System.out.println("[SYSTEM] Auto-update complete. Use 'current', 'forecast', 'climate' to view.");
        System.out.print("\nWeatherApp> "); // Reprint prompt after update
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("\nWeatherApp> ");
            String command = scanner.nextLine().trim().toLowerCase();

            switch (command) {
                case "current":
                    if (weatherService.getCurrentWeatherData() != null) {
                        visualizationEngine.displayCurrentWeather(weatherService.getCurrentWeatherData());
                    } else {
                        System.out.println("No current weather data available yet. Please wait for an update.");
                    }
                    break;
                case "forecast":
                    visualizationEngine.displayForecasts(weatherService.getCurrentForecasts());
                    break;
                case "climate":
                    visualizationEngine.displayClimateAnalysis(weatherService.getCurrentClimateInsights());
                    break;
                case "history":
                    visualizationEngine.displayHistoricalData(weatherService.getHistoricalData());
                    break;
                case "update":
                    System.out.println("[USER] Manually triggering update...");
                    weatherService.updateAllData();
                    System.out.println("[USER] Manual update complete.");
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
        System.out.println("  current             - Display current weather conditions.");
        System.out.println("  forecast            - Show short-term weather forecasts.");
        System.out.println("  climate             - View climate change analysis and insights.");
        System.out.println("  history             - Display recent historical weather data.");
        System.out.println("  update              - Manually trigger a data update cycle.");
        System.out.println("  help                - Show this help message.");
        System.out.println("  exit                - Shut down the application.");
        System.out.println("--------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Weather Prediction System ---");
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
        System.out.println("System shut down successfully. Stay informed!");
    }

    public static void main(String[] args) {
        String defaultLocation = "Munich, Germany";
        if (args.length > 0) {
            defaultLocation = args[0];
        }
        WeatherApp app = new WeatherApp(defaultLocation);
        try {
            app.start();
        } finally {
            app.shutdown();
        }
    }
}