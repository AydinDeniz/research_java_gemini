import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

// --- 1. Data Structures for Natural Disasters ---

/**
 * Abstract base class for all natural disaster data.
 * In a real system, this would have more complex geographical data,
 * and potentially links to satellite imagery, seismic sensor data, etc.
 */
abstract class DisasterData {
    protected String id;
    protected String type;
    protected LocalDateTime timestamp;
    protected double latitude;
    protected double longitude;
    protected double intensity; // e.g., Saffir-Simpson category for hurricane, Magnitude for earthquake
    protected String locationDescription;

    public DisasterData(String id, String type, LocalDateTime timestamp, double latitude, double longitude, double intensity, String locationDescription) {
        this.id = id;
        this.type = type;
        this.timestamp = timestamp;
        this.latitude = latitude;
        this.longitude = longitude;
        this.intensity = intensity;
        this.locationDescription = locationDescription;
    }

    public String getId() { return id; }
    public String getType() { return type; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public double getIntensity() { return intensity; }
    public String getLocationDescription() { return locationDescription; }

    @Override
    public String toString() {
        return String.format("[%s] ID: %s, Time: %s, Loc: (%.2f, %.2f) %s, Intensity: %.1f",
                type, id, timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                latitude, longitude, locationDescription, intensity);
    }
}

/**
 * Represents data for a Hurricane event.
 */
class HurricaneData extends DisasterData {
    private double windSpeedMph;
    private double centralPressureMb;
    private String category; // Saffir-Simpson Category

    public HurricaneData(String id, LocalDateTime timestamp, double latitude, double longitude, double intensity, String locationDescription, double windSpeedMph, double centralPressureMb, String category) {
        super(id, "Hurricane", timestamp, latitude, longitude, intensity, locationDescription);
        this.windSpeedMph = windSpeedMph;
        this.centralPressureMb = centralPressureMb;
        this.category = category;
    }

    public double getWindSpeedMph() { return windSpeedMph; }
    public double getCentralPressureMb() { return centralPressureMb; }
    public String getCategory() { return category; }

    @Override
    public String toString() {
        return String.format("%s, Wind: %.1f mph, Pressure: %.1f mb, Category: %s",
                super.toString(), windSpeedMph, centralPressureMb, category);
    }
}

/**
 * Represents data for an Earthquake event.
 */
class EarthquakeData extends DisasterData {
    private double depthKm;
    private String magnitudeType; // e.g., "Mw", "ML"

    public EarthquakeData(String id, LocalDateTime timestamp, double latitude, double longitude, double intensity, String locationDescription, double depthKm, String magnitudeType) {
        super(id, "Earthquake", timestamp, latitude, longitude, intensity, locationDescription);
        this.depthKm = depthKm;
        this.magnitudeType = magnitudeType;
    }

    public double getDepthKm() { return depthKm; }
    public String getMagnitudeType() { return magnitudeType; }

    @Override
    public String toString() {
        return String.format("%s, Depth: %.1f km, MagType: %s",
                super.toString(), depthKm, magnitudeType);
    }
}

// --- 2. Data Ingestion Service (Simulated) ---

/**
 * Simulates a service that ingests historical natural disaster data.
 * In a real system, this would fetch data from external APIs (e.g., NOAA, USGS).
 */
class DataIngestionService {
    private List<DisasterData> historicalData;

    public DataIngestionService() {
        this.historicalData = new ArrayList<>();
        loadSimulatedHistoricalData();
    }

    private void loadSimulatedHistoricalData() {
        // --- Simulated Hurricane Data ---
        // Hurricane "Alpha"
        historicalData.add(new HurricaneData("H001_1", LocalDateTime.now().minusDays(10).minusHours(24), 20.5, -80.1, 1.0, "Caribbean Sea", 80, 990, "Cat 1"));
        historicalData.add(new HurricaneData("H001_2", LocalDateTime.now().minusDays(10).minusHours(12), 21.0, -79.5, 2.0, "Near Cuba", 100, 975, "Cat 2"));
        historicalData.add(new HurricaneData("H001_3", LocalDateTime.now().minusDays(10).minusHours(0), 22.1, -78.0, 3.0, "Florida Straits", 115, 960, "Cat 3"));
        historicalData.add(new HurricaneData("H001_4", LocalDateTime.now().minusDays(9).minusHours(12), 24.0, -76.5, 4.0, "Bahamas", 130, 945, "Cat 4"));
        historicalData.add(new HurricaneData("H001_5", LocalDateTime.now().minusDays(9).minusHours(0), 26.5, -74.0, 3.0, "Atlantic Ocean", 110, 965, "Cat 3"));

        // Hurricane "Beta" (more recent, still active for prediction)
        historicalData.add(new HurricaneData("H002_1", LocalDateTime.now().minusDays(2).minusHours(18), 15.0, -60.0, 0.0, "Mid-Atlantic", 35, 1005, "Tropical Storm"));
        historicalData.add(new HurricaneData("H002_2", LocalDateTime.now().minusDays(2).minusHours(6), 15.5, -61.5, 1.0, "Eastern Caribbean", 75, 995, "Cat 1"));
        historicalData.add(new HurricaneData("H002_3", LocalDateTime.now().minusDays(1).minusHours(12), 16.2, -63.0, 2.0, "Near Puerto Rico", 95, 980, "Cat 2"));
        historicalData.add(new HurricaneData("H002_4", LocalDateTime.now().minusHours(6), 17.0, -64.5, 2.0, "Dominican Republic", 100, 970, "Cat 2"));

        // --- Simulated Earthquake Data ---
        historicalData.add(new EarthquakeData("E001", LocalDateTime.now().minusMonths(6), 34.0, -118.0, 6.2, "Los Angeles, CA", 15.0, "Mw"));
        historicalData.add(new EarthquakeData("E002", LocalDateTime.now().minusMonths(3), 35.5, 139.5, 7.1, "Tokyo, Japan", 30.0, "Mw"));
        historicalData.add(new EarthquakeData("E003", LocalDateTime.now().minusDays(5), -10.0, -75.0, 5.5, "Peru", 50.0, "Mw"));
        historicalData.add(new EarthquakeData("E004", LocalDateTime.now().minusDays(1), 38.0, -122.0, 3.1, "San Francisco Bay Area", 10.0, "ML")); // Recent small quake
        historicalData.add(new EarthquakeData("E005", LocalDateTime.now().minusHours(12), 38.1, -122.1, 3.5, "San Francisco Bay Area", 12.0, "ML")); // Another recent small quake
        historicalData.add(new EarthquakeData("E006", LocalDateTime.now().minusHours(6), 38.2, -122.2, 3.8, "San Francisco Bay Area", 11.0, "ML")); // Precursor activity?

        System.out.println("[DataIngestionService] Loaded " + historicalData.size() + " simulated historical disaster records.");
    }

    /**
     * Retrieves historical data for a specific disaster type.
     * @param type The type of disaster (e.g., "Hurricane", "Earthquake").
     * @return A list of relevant historical data.
     */
    public List<DisasterData> getHistoricalData(String type) {
        return historicalData.stream()
                .filter(d -> d.getType().equalsIgnoreCase(type))
                .collect(Collectors.toList());
    }

    /**
     * Retrieves all historical data.
     * @return A list of all historical disaster data.
     */
    public List<DisasterData> getAllHistoricalData() {
        return new ArrayList<>(historicalData);
    }
}

// --- 3. Prediction Engine (Conceptual Deep Learning Simulation) ---

/**
 * Represents the output of a prediction.
 */
class PredictionResult {
    private DisasterData predictedEvent;
    private double confidenceScore; // 0.0 to 1.0
    private String timeWindow; // e.g., "Next 24 hours", "Next 7 days"
    private String affectedAreas;
    private String modelUsed;

    public PredictionResult(DisasterData predictedEvent, double confidenceScore, String timeWindow, String affectedAreas, String modelUsed) {
        this.predictedEvent = predictedEvent;
        this.confidenceScore = confidenceScore;
        this.timeWindow = timeWindow;
        this.affectedAreas = affectedAreas;
        this.modelUsed = modelUsed;
    }

    public DisasterData getPredictedEvent() { return predictedEvent; }
    public double getConfidenceScore() { return confidenceScore; }
    public String getTimeWindow() { return timeWindow; }
    public String getAffectedAreas() { return affectedAreas; }
    public String getModelUsed() { return modelUsed; }

    @Override
    public String toString() {
        return String.format("--- Prediction Result ---\n" +
                        "  Model: %s\n" +
                        "  Predicted Event: %s\n" +
                        "  Confidence: %.2f (High: %.2f)\n" + // Placeholder for high confidence threshold
                        "  Time Window: %s\n" +
                        "  Affected Areas: %s",
                modelUsed, predictedEvent.toString(), confidenceScore, 0.75, timeWindow, affectedAreas);
    }
}

/**
 * Abstract base for prediction engines.
 * In a real system, this would interact with actual deep learning frameworks.
 */
abstract class PredictionEngine {
    protected String modelName;
    protected Random random = new Random();

    public PredictionEngine(String modelName) {
        this.modelName = modelName;
    }

    public String getModelName() { return modelName; }

    /**
     * Simulates the deep learning model making a prediction.
     * @param historicalData Relevant historical data for the prediction.
     * @return A PredictionResult, or Optional.empty() if no prediction is made.
     */
    public abstract Optional<PredictionResult> predict(List<DisasterData> historicalData);
}

/**
 * Simulates a Deep Learning model for Hurricane prediction.
 * Logic: If there's a recent active hurricane, predict its next state.
 */
class HurricanePredictionEngine extends PredictionEngine {
    public HurricanePredictionEngine() {
        super("HurricanePathPredictor_DL");
    }

    @Override
    public Optional<PredictionResult> predict(List<DisasterData> historicalData) {
        // Filter for recent hurricanes that might still be active
        List<HurricaneData> recentHurricanes = historicalData.stream()
                .filter(d -> d.getTimestamp().isAfter(LocalDateTime.now().minusDays(3))) // Look at last 3 days
                .map(d -> (HurricaneData) d)
                .sorted(Comparator.comparing(DisasterData::getTimestamp).reversed())
                .collect(Collectors.toList());

        if (recentHurricanes.isEmpty()) {
            // System.out.println("  [HurricanePredictor] No recent hurricane data to predict from."); // Too chatty
            return Optional.empty();
        }

        // Focus on the most recent hurricane's path
        Map<String, List<HurricaneData>> hurricanesById = recentHurricanes.stream()
                .collect(Collectors.groupingBy(DisasterData::getId, Collectors.toList()));

        for (Map.Entry<String, List<HurricaneData>> entry : hurricanesById.entrySet()) {
            List<HurricaneData> path = entry.getValue().stream()
                    .sorted(Comparator.comparing(DisasterData::getTimestamp))
                    .collect(Collectors.toList());

            if (path.isEmpty()) continue;

            HurricaneData lastKnown = path.get(path.size() - 1);

            // Simulate DL prediction: Project next 24-48 hours
            // Simplified: move it slightly, change intensity
            double newLat = lastKnown.getLatitude() + (random.nextDouble() * 2.0 - 1.0) * 0.5; // +/- 0.5 deg
            double newLon = lastKnown.getLongitude() + (random.nextDouble() * 2.0 - 1.0) * 0.7; // +/- 0.7 deg
            double newWindSpeed = lastKnown.getWindSpeedMph() + (random.nextDouble() * 30 - 15); // +/- 15 mph
            newWindSpeed = Math.max(30, Math.min(180, newWindSpeed)); // Keep within reasonable bounds

            double newIntensity = 0.0;
            String newCategory = "Tropical Depression";
            if (newWindSpeed >= 157) { newIntensity = 5.0; newCategory = "Cat 5"; }
            else if (newWindSpeed >= 130) { newIntensity = 4.0; newCategory = "Cat 4"; }
            else if (newWindSpeed >= 111) { newIntensity = 3.0; newCategory = "Cat 3"; }
            else if (newWindSpeed >= 96) { newIntensity = 2.0; newCategory = "Cat 2"; }
            else if (newWindSpeed >= 74) { newIntensity = 1.0; newCategory = "Cat 1"; }
            else if (newWindSpeed >= 39) { newIntensity = 0.0; newCategory = "Tropical Storm"; }


            HurricaneData predictedHurricane = new HurricaneData(
                    "P_" + lastKnown.getId(),
                    LocalDateTime.now().plusHours(24 + random.nextInt(24)), // Prediction for next 24-48h
                    newLat,
                    newLon,
                    newIntensity,
                    "Projected near " + formatLocation(newLat, newLon),
                    newWindSpeed,
                    lastKnown.getCentralPressureMb() + (random.nextDouble() * 20 - 10), // Simulate pressure change
                    newCategory
            );

            double confidence = 0.6 + (random.nextDouble() * 0.3); // 60-90% confidence
            String affected = "Coastal regions near " + formatLocation(newLat, newLon) + ", potentially " + lastKnown.getLocationDescription();

            return Optional.of(new PredictionResult(predictedHurricane, confidence, "Next 24-48 hours", affected, modelName));
        }
        return Optional.empty();
    }

    private String formatLocation(double lat, double lon) {
        // Simple heuristic for demo
        if (lat > 25 && lon < -70 && lon > -90) return "Florida/Gulf Coast";
        if (lat > 10 && lat < 25 && lon < -60 && lon > -85) return "Caribbean Islands";
        return "Open Ocean";
    }
}

/**
 * Simulates a Deep Learning model for Earthquake prediction.
 * Logic: Earthquakes are notoriously hard to predict. This will primarily
 * predict *probabilities* for regions based on recent activity.
 */
class EarthquakePredictionEngine extends PredictionEngine {
    public EarthquakePredictionEngine() {
        super("EarthquakeRiskAssessor_DL");
    }

    @Override
    public Optional<PredictionResult> predict(List<DisasterData> historicalData) {
        // Filter for recent small earthquakes that might indicate precursor activity
        List<EarthquakeData> recentSmallQuakes = historicalData.stream()
                .filter(d -> d.getTimestamp().isAfter(LocalDateTime.now().minusDays(7))) // Last 7 days
                .filter(d -> d.getIntensity() >= 3.0 && d.getIntensity() < 5.0) // Small to moderate quakes
                .map(d -> (EarthquakeData) d)
                .collect(Collectors.toList());

        if (recentSmallQuakes.isEmpty()) {
            // System.out.println("  [EarthquakePredictor] No recent precursor activity detected."); // Too chatty
            return Optional.empty();
        }

        // Group by region (simplified: just use location description)
        Map<String, Long> quakeCountsByRegion = recentSmallQuakes.stream()
                .collect(Collectors.groupingBy(DisasterData::getLocationDescription, Collectors.counting()));

        // For each region with recent activity, assess risk
        for (Map.Entry<String, Long> entry : quakeCountsByRegion.entrySet()) {
            String region = entry.getKey();
            long count = entry.getValue();

            // Simulate DL logic: More recent small quakes in a region -> higher probability of larger quake
            double probability = 0.05 + (count * 0.05) + (random.nextDouble() * 0.1); // 5% base + 5% per quake + random
            probability = Math.min(0.9, probability); // Cap probability

            if (probability > 0.2) { // Only issue a prediction if probability is significant
                // Find average location of recent quakes in this region
                OptionalDouble avgLat = recentSmallQuakes.stream()
                        .filter(d -> d.getLocationDescription().equals(region))
                        .mapToDouble(DisasterData::getLatitude)
                        .average();
                OptionalDouble avgLon = recentSmallQuakes.stream()
                        .filter(d -> d.getLocationDescription().equals(region))
                        .mapToDouble(DisasterData::getLongitude)
                        .average();

                double predictedLat = avgLat.orElse(0.0) + (random.nextDouble() * 0.2 - 0.1);
                double predictedLon = avgLon.orElse(0.0) + (random.nextDouble() * 0.2 - 0.1);

                // Predict a potential magnitude range (e.g., 5.0 to 7.5)
                double predictedMagnitude = 5.0 + (random.nextDouble() * 2.5);

                EarthquakeData predictedQuake = new EarthquakeData(
                        "P_EQ_" + region.replaceAll("\\s+", ""),
                        LocalDateTime.now().plusHours(random.nextInt(72)), // Prediction within next 72 hours
                        predictedLat,
                        predictedLon,
                        predictedMagnitude,
                        region + " (Projected Epicenter)",
                        random.nextDouble() * 50 + 10, // Random depth 10-60km
                        "Mw"
                );

                return Optional.of(new PredictionResult(predictedQuake, probability, "Next 24-72 hours", region + " and surrounding areas", modelName));
            }
        }
        return Optional.empty();
    }
}

// --- 4. Prediction Service ---

/**
 * Manages the execution of prediction engines and stores active predictions.
 */
class PredictionService {
    private DataIngestionService dataIngestionService;
    private List<PredictionEngine> predictionEngines;
    private List<PredictionResult> activePredictions; // Predictions currently considered active/relevant

    public PredictionService(DataIngestionService dataIngestionService) {
        this.dataIngestionService = dataIngestionService;
        this.predictionEngines = new ArrayList<>();
        this.activePredictions = Collections.synchronizedList(new ArrayList<>()); // Thread-safe list
        initializePredictionEngines();
    }

    private void initializePredictionEngines() {
        predictionEngines.add(new HurricanePredictionEngine());
        predictionEngines.add(new EarthquakePredictionEngine());
        System.out.println("[PredictionService] Initialized " + predictionEngines.size() + " prediction engines.");
    }

    /**
     * Runs all configured prediction engines and updates active predictions.
     */
    public void runAllPredictions() {
        System.out.println("\n--- Running Prediction Cycle --- " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        List<PredictionResult> newPredictions = new ArrayList<>();

        for (PredictionEngine engine : predictionEngines) {
            List<DisasterData> historicalDataForEngine = dataIngestionService.getHistoricalData(
                    engine instanceof HurricanePredictionEngine ? "Hurricane" : "Earthquake"
            );
            Optional<PredictionResult> result = engine.predict(historicalDataForEngine);
            result.ifPresent(pred -> {
                if (pred.getConfidenceScore() > 0.5) { // Only add predictions with reasonable confidence
                    newPredictions.add(pred);
                    System.out.println("  [PredictionService] New prediction generated by " + engine.getModelName() + ":");
                    System.out.println(pred);
                }
            });
        }

        // Update active predictions (simple replacement for demo; real system would track validity, expiry, etc.)
        activePredictions.clear();
        activePredictions.addAll(newPredictions);
        System.out.println("--- Prediction Cycle Finished. " + activePredictions.size() + " active predictions. ---");
    }

    public List<PredictionResult> getActivePredictions() {
        return new ArrayList<>(activePredictions);
    }
}

// --- 5. Main Platform Class ---

/**
 * The main application for the Natural Disaster Predictive Analytics Platform.
 * Orchestrates data ingestion, prediction, and user interaction.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world natural disaster
 * prediction platform would involve:
 * - Vast amounts of real-time sensor data (satellite, seismic, weather stations).
 * - Sophisticated feature engineering and data preprocessing.
 * - Actual deep learning frameworks (TensorFlow, PyTorch, Deeplearning4j) running complex models.
 * - High-performance computing infrastructure.
 * - Expert domain knowledge (meteorology, seismology) for model design and interpretation.
 * - A robust graphical user interface for visualization and alerts.
 * This simulation focuses on the logical structure and interaction flow.
 */
public class NaturalDisasterPredictorPlatform {
    private DataIngestionService dataIngestionService;
    private PredictionService predictionService;
    private ScheduledExecutorService scheduler;
    private Scanner scanner;
    private volatile boolean running = true;

    public NaturalDisasterPredictorPlatform() {
        this.dataIngestionService = new DataIngestionService();
        this.predictionService = new PredictionService(dataIngestionService);
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.scanner = new Scanner(System.in);
    }

    public void startPlatform() {
        System.out.println("--- Starting Natural Disaster Predictive Analytics Platform ---");
        System.out.println("Type 'help' for available commands.");

        // Schedule periodic prediction cycles
        scheduler.scheduleAtFixedRate(predictionService::runAllPredictions, 0, 15, TimeUnit.SECONDS); // Run every 15 seconds

        handleUserInput(); // Handle user input concurrently
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("\nPlatform> ");
            String command = scanner.nextLine().trim();

            switch (command.toLowerCase()) {
                case "history all":
                    displayHistoricalData(dataIngestionService.getAllHistoricalData());
                    break;
                case "history hurricane":
                    displayHistoricalData(dataIngestionService.getHistoricalData("Hurricane"));
                    break;
                case "history earthquake":
                    displayHistoricalData(dataIngestionService.getHistoricalData("Earthquake"));
                    break;
                case "predict now":
                    predictionService.runAllPredictions(); // Trigger an immediate prediction cycle
                    break;
                case "predictions":
                    displayActivePredictions();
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

    private void displayHistoricalData(List<DisasterData> data) {
        System.out.println("\n--- Historical Data (" + data.size() + " records) ---");
        if (data.isEmpty()) {
            System.out.println("No historical data found for this type.");
            return;
        }
        data.forEach(System.out::println);
        System.out.println("------------------------------------");
    }

    private void displayActivePredictions() {
        System.out.println("\n--- Active Predictions (" + predictionService.getActivePredictions().size() + " forecasts) ---");
        List<PredictionResult> predictions = predictionService.getActivePredictions();
        if (predictions.isEmpty()) {
            System.out.println("No active predictions at this time.");
            return;
        }
        predictions.forEach(System.out::println);
        System.out.println("------------------------------------");
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  history all         - Display all simulated historical disaster data.");
        System.out.println("  history hurricane   - Display simulated historical hurricane data.");
        System.out.println("  history earthquake  - Display simulated historical earthquake data.");
        System.out.println("  predict now         - Force an immediate prediction cycle.");
        System.out.println("  predictions         - View all currently active predictions.");
        System.out.println("  help                - Show this help message.");
        System.out.println("  exit                - Shut down the platform.");
        System.out.println("--------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Natural Disaster Predictive Analytics Platform ---");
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
        System.out.println("Platform shut down successfully.");
    }

    public static void main(String[] args) {
        NaturalDisasterPredictorPlatform platform = new NaturalDisasterPredictorPlatform();
        try {
            platform.startPlatform();
        } finally {
            platform.shutdown(); // Ensure graceful shutdown even on unexpected termination
        }
    }
}