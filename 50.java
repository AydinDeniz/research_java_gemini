import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

// --- 1. Core Data Models ---

/**
 * Represents a single sensor reading from a vehicle.
 */
class VehicleSensorData {
    private String vehicleId;
    private LocalDateTime timestamp;
    private String sensorType; // e.g., "ENGINE_TEMP", "TIRE_PRESSURE", "RPM"
    private double value;
    private String unit; // e.g., "C", "psi", "rpm"

    public VehicleSensorData(String vehicleId, LocalDateTime timestamp, String sensorType, double value, String unit) {
        this.vehicleId = vehicleId;
        this.timestamp = timestamp;
        this.sensorType = sensorType;
        this.value = value;
        this.unit = unit;
    }

    // Getters
    public String getVehicleId() { return vehicleId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getSensorType() { return sensorType; }
    public double getValue() { return value; }
    public String getUnit() { return unit; }

    @Override
    public String toString() {
        return String.format("%s: %.1f %s", sensorType, value, unit);
    }
}

/**
 * Represents an aggregated set of sensor readings for a vehicle at a specific time.
 */
class TelemetryData {
    private String vehicleId;
    private LocalDateTime timestamp;
    private Map<String, Double> sensorReadings; // SensorType -> Value

    public TelemetryData(String vehicleId, LocalDateTime timestamp, Map<String, Double> sensorReadings) {
        this.vehicleId = vehicleId;
        this.timestamp = timestamp;
        this.sensorReadings = Collections.unmodifiableMap(new HashMap<>(sensorReadings));
    }

    // Getters
    public String getVehicleId() { return vehicleId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public Map<String, Double> getSensorReadings() { return sensorReadings; }

    public Optional<Double> getSensorValue(String sensorType) {
        return Optional.ofNullable(sensorReadings.get(sensorType));
    }

    @Override
    public String toString() {
        String readings = sensorReadings.entrySet().stream()
                .map(e -> String.format("%s: %.1f", e.getKey(), e.getValue()))
                .collect(Collectors.joining(", "));
        return String.format("[%s] Vehicle %s | %s", timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss")), vehicleId, readings);
    }
}

/**
 * Represents a predicted failure for a vehicle component.
 */
class FailurePrediction {
    private String vehicleId;
    private LocalDateTime predictionTime;
    private String component; // e.g., "Engine", "Tire", "Brakes"
    private double probability; // 0.0 - 1.0
    private LocalDateTime predictedTimeOfFailure;
    private String reason;

    public FailurePrediction(String vehicleId, LocalDateTime predictionTime, String component,
                             double probability, LocalDateTime predictedTimeOfFailure, String reason) {
        this.vehicleId = vehicleId;
        this.predictionTime = predictionTime;
        this.component = component;
        this.probability = probability;
        this.predictedTimeOfFailure = predictedTimeOfFailure;
        this.reason = reason;
    }

    // Getters
    public String getVehicleId() { return vehicleId; }
    public LocalDateTime getPredictionTime() { return predictionTime; }
    public String getComponent() { return component; }
    public double getProbability() { return probability; }
    public LocalDateTime getPredictedTimeOfFailure() { return predictedTimeOfFailure; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return String.format("Vehicle %s | Component: %s | Prob: %.1f%% | ToF: %s | Reason: %s",
                vehicleId, component, probability * 100, predictedTimeOfFailure.format(formatter), reason);
    }
}

/**
 * Represents an anomaly detected in sensor data.
 */
class AnomalyAlert {
    private String vehicleId;
    private LocalDateTime detectionTime;
    private String sensorType;
    private double currentValue;
    private double threshold;
    private String message;

    public AnomalyAlert(String vehicleId, LocalDateTime detectionTime, String sensorType,
                        double currentValue, double threshold, String message) {
        this.vehicleId = vehicleId;
        this.detectionTime = detectionTime;
        this.sensorType = sensorType;
        this.currentValue = currentValue;
        this.threshold = threshold;
        this.message = message;
    }

    // Getters
    public String getVehicleId() { return vehicleId; }
    public LocalDateTime getDetectionTime() { return detectionTime; }
    public String getSensorType() { return sensorType; }
    public double getCurrentValue() { return currentValue; }
    public double getThreshold() { return threshold; }
    public String getMessage() { return message; }

    @Override
    public String toString() {
        return String.format("ALERT for Vehicle %s | Sensor: %s | Value: %.1f (Threshold: %.1f) | Msg: %s",
                vehicleId, sensorType, currentValue, threshold, message);
    }
}

/**
 * Represents a scheduled maintenance task for a vehicle.
 */
class MaintenanceSchedule {
    private String scheduleId;
    private String vehicleId;
    private LocalDateTime scheduledDate;
    private String component;
    private String reason; // e.g., "PREDICTED_FAILURE", "ANOMALY", "ROUTINE"
    private boolean completed;

    public MaintenanceSchedule(String scheduleId, String vehicleId, LocalDateTime scheduledDate, String component, String reason) {
        this.scheduleId = scheduleId;
        this.vehicleId = vehicleId;
        this.scheduledDate = scheduledDate;
        this.component = component;
        this.reason = reason;
        this.completed = false;
    }

    // Getters
    public String getScheduleId() { return scheduleId; }
    public String getVehicleId() { return vehicleId; }
    public LocalDateTime getScheduledDate() { return scheduledDate; }
    public String getComponent() { return component; }
    public String getReason() { return reason; }
    public boolean isCompleted() { return completed; }

    // Setter
    public void setCompleted(boolean completed) { this.completed = completed; }

    @Override
    public String toString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return String.format("Schedule %s | Vehicle %s | Component: %s | Date: %s | Reason: %s | Status: %s",
                scheduleId, vehicleId, component, scheduledDate.format(formatter), reason, completed ? "COMPLETED" : "PENDING");
    }
}

// --- 2. Simulated MQTT Broker ---

/**
 * A mock in-memory MQTT broker.
 * It uses a BlockingQueue to simulate message passing between publishers and subscribers.
 */
class MockMQTTBroker {
    private BlockingQueue<TelemetryData> messageQueue;

    public MockMQTTBroker() {
        this.messageQueue = new LinkedBlockingQueue<>();
        System.out.println("[MQTT Broker] Initialized.");
    }

    public void publish(TelemetryData data) {
        try {
            messageQueue.put(data);
            // System.out.println(String.format("[MQTT Broker] Published: %s", data.getVehicleId()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("[MQTT Broker] Publish interrupted.");
        }
    }

    public Optional<TelemetryData> consume() {
        return Optional.ofNullable(messageQueue.poll()); // Non-blocking poll
    }

    public TelemetryData take() throws InterruptedException {
        return messageQueue.take(); // Blocking take for ingestor
    }
}

// --- 3. Connected Vehicle (Data Producer) ---

/**
 * Simulates a connected vehicle that generates sensor data and publishes it.
 */
class ConnectedVehicle {
    private String id;
    private MockMQTTPublisher publisher;
    private Random random;

    // Simulated sensor states
    private double engineTemp = 90.0; // Base Celsius
    private double tirePressure = 32.0; // Base psi
    private double rpm = 1500.0; // Base rpm
    private double fuelLevel = 80.0; // Base percentage

    public ConnectedVehicle(String id, MockMQTTPublisher publisher) {
        this.id = id;
        this.publisher = publisher;
        this.random = new Random(id.hashCode()); // Seed random for reproducible "vehicle behavior"
        System.out.println(String.format("[Vehicle %s] Initialized.", id));
    }

    public String getId() { return id; }

    /**
     * Generates a new set of sensor readings and publishes them.
     */
    public void generateAndPublishTelemetry() {
        LocalDateTime now = LocalDateTime.now();

        // Simulate fluctuations and potential anomalies
        engineTemp += (random.nextDouble() - 0.5) * 2.0; // +/- 1.0
        tirePressure += (random.nextDouble() - 0.5) * 0.5; // +/- 0.25
        rpm += (random.nextDouble() - 0.5) * 50.0; // +/- 25.0
        fuelLevel -= random.nextDouble() * 0.1; // Slowly decrease fuel

        // Introduce occasional "faults" for prediction/anomaly detection
        if (random.nextDouble() < 0.02) { // 2% chance of engine spike
            engineTemp += 10.0 + random.nextDouble() * 5.0;
        }
        if (random.nextDouble() < 0.01) { // 1% chance of tire drop
            tirePressure -= 5.0 + random.nextDouble() * 2.0;
        }

        // Clamp values to realistic ranges
        engineTemp = Math.max(70.0, Math.min(120.0, engineTemp));
        tirePressure = Math.max(20.0, Math.min(40.0, tirePressure));
        rpm = Math.max(800.0, Math.min(3000.0, rpm));
        fuelLevel = Math.max(0.0, Math.min(100.0, fuelLevel));

        Map<String, Double> readings = new HashMap<>();
        readings.put("ENGINE_TEMP", engineTemp);
        readings.put("TIRE_PRESSURE", tirePressure);
        readings.put("RPM", rpm);
        readings.put("FUEL_LEVEL", fuelLevel);

        TelemetryData telemetry = new TelemetryData(id, now, readings);
        publisher.publish(telemetry);
        // System.out.println(String.format("[Vehicle %s] Published telemetry.", id));
    }
}

/**
 * A mock MQTT publisher that sends data to the in-memory broker.
 */
class MockMQTTPublisher {
    private MockMQTTBroker broker;

    public MockMQTTPublisher(MockMQTTBroker broker) {
        this.broker = broker;
    }

    public void publish(TelemetryData data) {
        broker.publish(data);
    }
}

// --- 4. Data Ingestion & Storage ---

/**
 * A mock time-series database storing telemetry data in-memory.
 */
class MockTimeSeriesDatabase {
    // vehicleId -> List of TelemetryData (sorted by timestamp)
    private Map<String, List<TelemetryData>> dataStore;
    private static final int MAX_HISTORY_POINTS = 100; // Keep last 100 data points per vehicle

    public MockTimeSeriesDatabase() {
        this.dataStore = new ConcurrentHashMap<>();
        System.out.println("[Time-Series DB] Initialized.");
    }

    public void addTelemetry(TelemetryData data) {
        dataStore.computeIfAbsent(data.getVehicleId(), k -> Collections.synchronizedList(new ArrayList<>()))
                .add(data);
        // Prune old data
        List<TelemetryData> vehicleHistory = dataStore.get(data.getVehicleId());
        if (vehicleHistory.size() > MAX_HISTORY_POINTS) {
            vehicleHistory.subList(0, vehicleHistory.size() - MAX_HISTORY_POINTS).clear();
        }
    }

    /**
     * Retrieves historical telemetry data for a specific vehicle.
     * @param vehicleId The ID of the vehicle.
     * @param numPoints The maximum number of latest data points to retrieve.
     * @return A list of TelemetryData, sorted by timestamp (oldest first).
     */
    public List<TelemetryData> getHistoricalData(String vehicleId, int numPoints) {
        List<TelemetryData> history = dataStore.getOrDefault(vehicleId, Collections.emptyList());
        if (history.isEmpty()) {
            return Collections.emptyList();
        }
        int startIndex = Math.max(0, history.size() - numPoints);
        return new ArrayList<>(history.subList(startIndex, history.size()));
    }

    public Map<String, TelemetryData> getLatestTelemetryForAllVehicles() {
        Map<String, TelemetryData> latest = new ConcurrentHashMap<>();
        dataStore.forEach((vehicleId, history) -> {
            if (!history.isEmpty()) {
                latest.put(vehicleId, history.get(history.size() - 1));
            }
        });
        return latest;
    }

    public Set<String> getAllVehicleIds() {
        return dataStore.keySet();
    }
}

/**
 * Subscribes to the MQTT broker, ingests data, and feeds it to analytics components.
 */
class TelemetryIngestor implements Runnable {
    private MockMQTTBroker broker;
    private MockTimeSeriesDatabase db;
    private AnomalyDetector anomalyDetector;
    private MaintenanceScheduler maintenanceScheduler;
    private volatile boolean running = true;

    public TelemetryIngestor(MockMQTTBroker broker, MockTimeSeriesDatabase db,
                              AnomalyDetector anomalyDetector, MaintenanceScheduler maintenanceScheduler) {
        this.broker = broker;
        this.db = db;
        this.anomalyDetector = anomalyDetector;
        this.maintenanceScheduler = maintenanceScheduler;
        System.out.println("[Telemetry Ingestor] Initialized and ready to consume data.");
    }

    @Override
    public void run() {
        while (running) {
            try {
                TelemetryData data = broker.take(); // Blocking call
                db.addTelemetry(data);
                // System.out.println(String.format("[Ingestor] Ingested: %s", data.getVehicleId()));

                // Feed to anomaly detector
                List<TelemetryData> historicalData = db.getHistoricalData(data.getVehicleId(), 10); // Last 10 points for context
                anomalyDetector.detectAnomaly(data, historicalData).ifPresent(alert -> {
                    System.out.println(String.format("  !!! %s !!!", alert));
                    maintenanceScheduler.scheduleMaintenance(
                            data.getVehicleId(),
                            alert.getSensorType(), // Component related to sensor
                            "ANOMALY: " + alert.getMessage(),
                            LocalDateTime.now().plusDays(1) // Schedule for tomorrow
                    );
                });

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("[Telemetry Ingestor] Interrupted during data consumption.");
                running = false;
            }
        }
    }

    public void stop() {
        running = false;
    }
}

// --- 5. Machine Learning for Failure Prediction (Simulation) ---

/**
 * A simple, rules-based "ML" model for predicting component failures.
 * In a real system, this would be a trained deep learning model.
 */
class SimpleFailurePredictor {
    private Random random = new Random();

    /**
     * Predicts potential failures based on historical telemetry data.
     * @param vehicleId The ID of the vehicle.
     * @param historicalData Recent telemetry data for the vehicle.
     * @return An Optional containing a FailurePrediction if a potential failure is detected.
     */
    public Optional<FailurePrediction> predictFailure(String vehicleId, List<TelemetryData> historicalData) {
        if (historicalData.size() < 5) { // Need at least a few data points for trend analysis
            return Optional.empty();
        }

        TelemetryData latest = historicalData.get(historicalData.size() - 1);
        TelemetryData prev = historicalData.get(historicalData.size() - 2);

        // Rule 1: Consistently high engine temperature
        Optional<Double> latestEngineTemp = latest.getSensorValue("ENGINE_TEMP");
        if (latestEngineTemp.isPresent() && latestEngineTemp.get() > 105.0) { // High threshold
            long highTempCount = historicalData.stream()
                    .filter(td -> td.getSensorValue("ENGINE_TEMP").orElse(0.0) > 100.0)
                    .count();
            if (highTempCount >= 3) { // High for at least 3 consecutive readings
                double probability = 0.6 + random.nextDouble() * 0.3; // 60-90%
                LocalDateTime predictedToF = LocalDateTime.now().plusHours(12 + random.nextInt(24));
                return Optional.of(new FailurePrediction(vehicleId, LocalDateTime.now(), "Engine", probability, predictedToF, "Consistent high engine temperature"));
            }
        }

        // Rule 2: Rapid drop in tire pressure
        Optional<Double> latestTirePressure = latest.getSensorValue("TIRE_PRESSURE");
        Optional<Double> prevTirePressure = prev.getSensorValue("TIRE_PRESSURE");
        if (latestTirePressure.isPresent() && prevTirePressure.isPresent() &&
            latestTirePressure.get() < 28.0 && (prevTirePressure.get() - latestTirePressure.get()) > 3.0) { // Significant drop
            double probability = 0.7 + random.nextDouble() * 0.2; // 70-90%
            LocalDateTime predictedToF = LocalDateTime.now().plusHours(random.nextInt(6));
            return Optional.of(new FailurePrediction(vehicleId, LocalDateTime.now(), "Tire", probability, predictedToF, "Rapid tire pressure drop"));
        }

        // Rule 3: Unusually high RPM for extended period (simulated by latest value)
        Optional<Double> latestRpm = latest.getSensorValue("RPM");
        if (latestRpm.isPresent() && latestRpm.get() > 2800.0 && random.nextDouble() < 0.05) { // High RPM with low chance
             double probability = 0.4 + random.nextDouble() * 0.2; // 40-60%
             LocalDateTime predictedToF = LocalDateTime.now().plusDays(3 + random.nextInt(7));
             return Optional.of(new FailurePrediction(vehicleId, LocalDateTime.now(), "Transmission", probability, predictedToF, "Sustained high RPM"));
        }

        return Optional.empty();
    }
}

/**
 * Detects anomalies in incoming sensor data based on thresholds or simple statistical deviations.
 */
class AnomalyDetector {
    /**
     * Detects anomalies in the latest telemetry data.
     * @param latestData The most recent telemetry data point.
     * @param historicalData Recent historical data for context.
     * @return An Optional containing an AnomalyAlert if an anomaly is detected.
     */
    public Optional<AnomalyAlert> detectAnomaly(TelemetryData latestData, List<TelemetryData> historicalData) {
        // Simple threshold-based anomaly detection
        if (latestData.getSensorValue("ENGINE_TEMP").orElse(0.0) > 110.0) {
            return Optional.of(new AnomalyAlert(latestData.getVehicleId(), latestData.getTimestamp(),
                    "ENGINE_TEMP", latestData.getSensorReadings().get("ENGINE_TEMP"), 110.0, "Engine temperature critically high!"));
        }
        if (latestData.getSensorValue("TIRE_PRESSURE").orElse(0.0) < 25.0) {
            return Optional.of(new AnomalyAlert(latestData.getVehicleId(), latestData.getTimestamp(),
                    "TIRE_PRESSURE", latestData.getSensorReadings().get("TIRE_PRESSURE"), 25.0, "Tire pressure critically low!"));
        }
        if (latestData.getSensorValue("FUEL_LEVEL").orElse(0.0) < 10.0) {
            return Optional.of(new AnomalyAlert(latestData.getVehicleId(), latestData.getTimestamp(),
                    "FUEL_LEVEL", latestData.getSensorReadings().get("FUEL_LEVEL"), 10.0, "Fuel level very low!"));
        }

        // More complex: deviation from recent average (for RPM)
        if (historicalData.size() >= 5) {
            double averageRpm = historicalData.subList(Math.max(0, historicalData.size() - 5), historicalData.size() - 1).stream()
                    .mapToDouble(td -> td.getSensorValue("RPM").orElse(0.0))
                    .average().orElse(0.0);
            double currentRpm = latestData.getSensorValue("RPM").orElse(0.0);

            if (averageRpm > 0 && Math.abs(currentRpm - averageRpm) / averageRpm > 0.5) { // 50% deviation
                return Optional.of(new AnomalyAlert(latestData.getVehicleId(), latestData.getTimestamp(),
                        "RPM", currentRpm, averageRpm * 1.5, "RPM significantly deviated from recent average!"));
            }
        }

        return Optional.empty();
    }
}

// --- 6. Maintenance Scheduling ---

/**
 * Manages maintenance schedules for vehicles.
 */
class MaintenanceScheduler {
    private Map<String, List<MaintenanceSchedule>> vehicleMaintenance; // vehicleId -> List of schedules
    private AtomicLong scheduleIdCounter = new AtomicLong();

    public MaintenanceScheduler() {
        this.vehicleMaintenance = new ConcurrentHashMap<>();
        System.out.println("[Maintenance Scheduler] Initialized.");
    }

    /**
     * Schedules maintenance for a vehicle, avoiding duplicates for the same component/reason.
     * @param vehicleId The ID of the vehicle.
     * @param component The component requiring maintenance.
     * @param reason The reason for maintenance (e.g., "PREDICTED_FAILURE", "ANOMALY").
     * @param suggestedDate The suggested date for maintenance.
     */
    public void scheduleMaintenance(String vehicleId, String component, String reason, LocalDateTime suggestedDate) {
        List<MaintenanceSchedule> schedules = vehicleMaintenance.computeIfAbsent(vehicleId, k -> Collections.synchronizedList(new ArrayList<>()));

        // Check for existing pending schedule for the same component and reason
        boolean alreadyScheduled = schedules.stream()
                .filter(s -> !s.isCompleted())
                .anyMatch(s -> s.getComponent().equalsIgnoreCase(component) && s.getReason().contains(reason));

        if (alreadyScheduled) {
            System.out.println(String.format("[Maintenance Scheduler] Maintenance for Vehicle %s, Component %s, Reason '%s' already scheduled.", vehicleId, component, reason));
            return;
        }

        String scheduleId = "MS-" + scheduleIdCounter.getAndIncrement();
        MaintenanceSchedule newSchedule = new MaintenanceSchedule(scheduleId, vehicleId, suggestedDate, component, reason);
        schedules.add(newSchedule);
        System.out.println(String.format("[Maintenance Scheduler] NEW SCHEDULED: %s", newSchedule));
    }

    public List<MaintenanceSchedule> getUpcomingMaintenance(String vehicleId) {
        return vehicleMaintenance.getOrDefault(vehicleId, Collections.emptyList()).stream()
                .filter(s -> !s.isCompleted() && s.getScheduledDate().isAfter(LocalDateTime.now()))
                .sorted(Comparator.comparing(MaintenanceSchedule::getScheduledDate))
                .collect(Collectors.toList());
    }

    public List<MaintenanceSchedule> getAllPendingMaintenance() {
        return vehicleMaintenance.values().stream()
                .flatMap(Collection::stream)
                .filter(s -> !s.isCompleted())
                .sorted(Comparator.comparing(MaintenanceSchedule::getScheduledDate))
                .collect(Collectors.toList());
    }

    public void markMaintenanceCompleted(String scheduleId) {
        vehicleMaintenance.values().stream()
                .flatMap(Collection::stream)
                .filter(s -> s.getScheduleId().equals(scheduleId))
                .findFirst()
                .ifPresent(s -> {
                    s.setCompleted(true);
                    System.out.println(String.format("[Maintenance Scheduler] Marked schedule %s for Vehicle %s as COMPLETED.", scheduleId, s.getVehicleId()));
                });
    }
}

// --- 7. Console Dashboard (Visualization) ---

/**
 * A text-based console dashboard to display live data, alerts, predictions, and schedules.
 */
class ConsoleDashboard {
    private MockTimeSeriesDatabase db;
    private MaintenanceScheduler maintenanceScheduler;
    private List<AnomalyAlert> activeAlerts; // Keep track of recent alerts
    private List<FailurePrediction> activePredictions; // Keep track of recent predictions

    public ConsoleDashboard(MockTimeSeriesDatabase db, MaintenanceScheduler maintenanceScheduler) {
        this.db = db;
        this.maintenanceScheduler = maintenanceScheduler;
        this.activeAlerts = Collections.synchronizedList(new ArrayList<>());
        this.activePredictions = Collections.synchronizedList(new ArrayList<>());
    }

    public void addAlert(AnomalyAlert alert) {
        activeAlerts.add(alert);
        // Keep a limited number of alerts for display
        if (activeAlerts.size() > 5) {
            activeAlerts.remove(0);
        }
    }

    public void addPrediction(FailurePrediction prediction) {
        activePredictions.add(prediction);
        // Keep a limited number of predictions for display
        if (activePredictions.size() > 5) {
            activePredictions.remove(0);
        }
    }

    public void displayDashboard() {
        System.out.println("\n" + "=".repeat(80));
        System.out.println(String.format("         IoT Connected Vehicle System Dashboard - %s", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        System.out.println("=".repeat(80));

        // --- Live Data Streams ---
        System.out.println("\n--- Live Telemetry Data (Latest per Vehicle) ---");
        Map<String, TelemetryData> latestData = db.getLatestTelemetryForAllVehicles();
        if (latestData.isEmpty()) {
            System.out.println("  No live data available yet.");
        } else {
            latestData.forEach((vehicleId, data) -> {
                String readings = data.getSensorReadings().entrySet().stream()
                        .map(e -> String.format("%s: %.1f", e.getKey().replace("_", ""), e.getValue()))
                        .collect(Collectors.joining(", "));
                System.out.println(String.format("  Vehicle %s: %s", vehicleId, readings));
            });
        }

        // --- Anomaly Alerts ---
        System.out.println("\n--- Active Anomaly Alerts ---");
        if (activeAlerts.isEmpty()) {
            System.out.println("  No active anomaly alerts.");
        } else {
            activeAlerts.stream()
                    .sorted(Comparator.comparing(AnomalyAlert::getDetectionTime).reversed())
                    .forEach(alert -> System.out.println(String.format("  [%s] %s | %s",
                            alert.getDetectionTime().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                            alert.getVehicleId(), alert.getMessage())));
        }

        // --- Failure Predictions ---
        System.out.println("\n--- Failure Predictions ---");
        if (activePredictions.isEmpty()) {
            System.out.println("  No active failure predictions.");
        } else {
            activePredictions.stream()
                    .sorted(Comparator.comparing(FailurePrediction::getPredictedTimeOfFailure))
                    .forEach(pred -> System.out.println(String.format("  [%s] %s | %s (Prob: %.0f%%, ToF: %s)",
                            pred.getPredictionTime().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                            pred.getVehicleId(), pred.getComponent(), pred.getProbability() * 100,
                            pred.getPredictedTimeOfFailure().format(DateTimeFormatter.ofPattern("HH:mm")))));
        }

        // --- Maintenance Schedule ---
        System.out.println("\n--- Upcoming Maintenance Schedule ---");
        List<MaintenanceSchedule> pendingSchedules = maintenanceScheduler.getAllPendingMaintenance();
        if (pendingSchedules.isEmpty()) {
            System.out.println("  No pending maintenance tasks.");
        } else {
            pendingSchedules.stream()
                    .sorted(Comparator.comparing(MaintenanceSchedule::getScheduledDate))
                    .limit(5) // Show top 5 upcoming
                    .forEach(schedule -> System.out.println(String.format("  %s | %s | %s",
                            schedule.getScheduledDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                            schedule.getVehicleId(), schedule.getReason())));
        }

        System.out.println("=".repeat(80));
    }
}

// --- 8. IoT System Orchestrator (Main Application) ---

/**
 * The main application class for the IoT Connected Vehicle System Simulation.
 * Orchestrates all components and manages the simulation loop.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world system would involve:
 * - A real MQTT broker (e.g., Mosquitto, HiveMQ) for message passing.
 * - A real time-series database (e.g., InfluxDB, TimescaleDB) for telemetry storage.
 * - Advanced machine learning frameworks (e.g., TensorFlow for Java) for failure prediction.
 * - A robust web dashboard with real-time graphical visualizations (e.g., Spring Boot + React/Angular).
 * - Scalability, security, and resilience features for a production environment.
 * This simulation focuses on the logical structure and interaction flow within a Java context.
 */
public class IoTSystemOrchestrator {
    private List<ConnectedVehicle> vehicles;
    private MockMQTTBroker broker;
    private MockMQTTPublisher publisher;
    private MockTimeSeriesDatabase db;
    private TelemetryIngestor ingestor;
    private SimpleFailurePredictor mlPredictor;
    private AnomalyDetector anomalyDetector;
    private MaintenanceScheduler maintenanceScheduler;
    private ConsoleDashboard dashboard;

    private ScheduledExecutorService vehicleScheduler;
    private ScheduledExecutorService analyticsScheduler;
    private ScheduledExecutorService dashboardScheduler;
    private ExecutorService ingestorExecutor; // For the blocking ingestor thread

    private volatile boolean running = true;
    private Scanner scanner;

    public IoTSystemOrchestrator() {
        // Initialize core components
        this.broker = new MockMQTTBroker();
        this.publisher = new MockMQTTPublisher(broker);
        this.db = new MockTimeSeriesDatabase();
        this.mlPredictor = new SimpleFailurePredictor();
        this.anomalyDetector = new AnomalyDetector();
        this.maintenanceScheduler = new MaintenanceScheduler();
        this.dashboard = new ConsoleDashboard(db, maintenanceScheduler);

        // Initialize vehicles
        this.vehicles = new ArrayList<>();
        for (int i = 1; i <= 3; i++) { // Simulate 3 vehicles
            vehicles.add(new ConnectedVehicle("V" + i, publisher));
        }

        // Initialize ingestor (runs in its own thread)
        this.ingestor = new TelemetryIngestor(broker, db, anomalyDetector, maintenanceScheduler);
        this.ingestorExecutor = Executors.newSingleThreadExecutor();

        // Schedulers for periodic tasks
        this.vehicleScheduler = Executors.newScheduledThreadPool(vehicles.size()); // One thread per vehicle publisher
        this.analyticsScheduler = Executors.newSingleThreadScheduledExecutor();
        this.dashboardScheduler = Executors.newSingleThreadScheduledExecutor();

        this.scanner = new Scanner(System.in);

        System.out.println("[Orchestrator] System components initialized.");
    }

    public void startSimulation() {
        System.out.println("\n--- Starting IoT Connected Vehicle System Simulation ---");
        System.out.println("Type 'help' for commands. Type 'exit' to stop.");

        // Start ingestor thread
        ingestorExecutor.submit(ingestor);

        // Schedule vehicles to publish telemetry every 1 second
        vehicles.forEach(v -> vehicleScheduler.scheduleAtFixedRate(
                v::generateAndPublishTelemetry, 0, 1, TimeUnit.SECONDS));

        // Schedule ML predictions and dashboard updates
        analyticsScheduler.scheduleAtFixedRate(this::runAnalyticsAndPredictions, 5, 5, TimeUnit.SECONDS); // Every 5 seconds
        dashboardScheduler.scheduleAtFixedRate(dashboard::displayDashboard, 10, 10, TimeUnit.SECONDS); // Every 10 seconds

        handleUserInput(); // Allow user interaction
    }

    private void runAnalyticsAndPredictions() {
        if (!running) return;
        // System.out.println("\n[Orchestrator] Running analytics and predictions...");
        db.getAllVehicleIds().forEach(vehicleId -> {
            List<TelemetryData> historicalData = db.getHistoricalData(vehicleId, 20); // Last 20 points for ML
            mlPredictor.predictFailure(vehicleId, historicalData).ifPresent(prediction -> {
                System.out.println(String.format("  *** PREDICTION: %s ***", prediction));
                dashboard.addPrediction(prediction);
                maintenanceScheduler.scheduleMaintenance(
                        vehicleId,
                        prediction.getComponent(),
                        "PREDICTED_FAILURE: " + prediction.getReason(),
                        prediction.getPredictedTimeOfFailure()
                );
            });
        });
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("\nIoTSystem> ");
            String commandLine = scanner.nextLine().trim();
            String[] parts = commandLine.split(" ", 2);
            String command = parts[0].toLowerCase();
            String arg = parts.length > 1 ? parts[1] : "";

            switch (command) {
                case "dashboard":
                    dashboard.displayDashboard();
                    break;
                case "complete_maintenance":
                    handleCompleteMaintenance(arg);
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

    private void handleCompleteMaintenance(String scheduleId) {
        if (scheduleId.isEmpty()) {
            System.out.println("Usage: complete_maintenance <schedule_id>");
            return;
        }
        maintenanceScheduler.markMaintenanceCompleted(scheduleId);
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  dashboard             - Display the current state of the system dashboard.");
        System.out.println("  complete_maintenance <id> - Mark a maintenance schedule as completed.");
        System.out.println("  help                  - Show this help message.");
        System.out.println("  exit                  - Shut down the simulation.");
        System.out.println("--------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down IoT Connected Vehicle System ---");
        running = false; // Signal ingestor to stop
        ingestor.stop(); // Explicitly stop the ingestor's loop
        ingestorExecutor.shutdownNow(); // Interrupt if blocking

        vehicleScheduler.shutdown();
        analyticsScheduler.shutdown();
        dashboardScheduler.shutdown();

        try {
            if (!vehicleScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                System.err.println("Vehicle scheduler did not terminate gracefully.");
                vehicleScheduler.shutdownNow();
            }
            if (!analyticsScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                System.err.println("Analytics scheduler did not terminate gracefully.");
                analyticsScheduler.shutdownNow();
            }
            if (!dashboardScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                System.err.println("Dashboard scheduler did not terminate gracefully.");
                dashboardScheduler.shutdownNow();
            }
            if (!ingestorExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                 System.err.println("Ingestor executor did not terminate gracefully.");
                 ingestorExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Shutdown interrupted.");
        }
        scanner.close();
        System.out.println("System shut down successfully.");
    }

    public static void main(String[] args) {
        IoTSystemOrchestrator app = new IoTSystemOrchestrator();
        try {
            app.startSimulation();
        } finally {
            app.shutdown();
        }
    }
}