import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

// Main class for the Smart Building Energy Management System
public class SmartBuildingEnergyManager {

    private static final int NUM_DEVICES = 5;
    private static final long COLLECTION_INTERVAL_SECONDS = 5; // Collect data every 5 seconds
    private static final double OPTIMIZATION_THRESHOLD_KWH = 0.7; // If avg usage > 0.7 kWh/device, suggest optimization

    private List<IoTDevice> devices;
    private DataCollector dataCollector;
    private EnergyOptimizer optimizer;
    private ScheduledExecutorService scheduler;

    public SmartBuildingEnergyManager() {
        devices = new ArrayList<>();
        // Initialize simulated IoT devices
        for (int i = 0; i < NUM_DEVICES; i++) {
            String deviceType = (i % 2 == 0) ? "HVAC" : "Lighting";
            if (i % 3 == 0) deviceType = "Appliance"; // Add another type
            devices.add(new SimulatedIoTDevice("Device-" + (i + 1), deviceType));
        }

        dataCollector = new DataCollector(devices);
        optimizer = new EnergyOptimizer();
        scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    public void startMonitoring() {
        System.out.println("Starting Smart Building Energy Monitoring System...");
        scheduler.scheduleAtFixedRate(this::monitorAndOptimize, 0, COLLECTION_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    private void monitorAndOptimize() {
        System.out.println("\n--- " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + " ---");
        List<SensorData> currentData = dataCollector.collectData();
        System.out.println("Collected data from " + currentData.size() + " devices.");

        // Simulate predictive analytics and optimization
        optimizer.analyzeAndSuggest(currentData);
    }

    public void shutdown() {
        System.out.println("\nShutting down Smart Building Energy Monitoring System...");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public static void main(String[] args) {
        SmartBuildingEnergyManager manager = new SmartBuildingEnergyManager();
        manager.startMonitoring();

        // Let it run for a while (e.g., 30 seconds for demonstration), then shut down
        try {
            Thread.sleep(30000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            manager.shutdown();
        }
    }
}

// Represents a piece of data collected from an IoT device
class SensorData {
    private String deviceId;
    private String deviceType;
    private double energyConsumptionKWH; // Kilowatt-hours
    private long timestamp;

    public SensorData(String deviceId, String deviceType, double energyConsumptionKWH) {
        this.deviceId = deviceId;
        this.deviceType = deviceType;
        this.energyConsumptionKWH = energyConsumptionKWH;
        this.timestamp = System.currentTimeMillis();
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public double getEnergyConsumptionKWH() {
        return energyConsumptionKWH;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "Device: " + deviceId + " (" + deviceType + "), Consumption: " + String.format("%.2f", energyConsumptionKWH) + " kWh";
    }
}

// Interface for an IoT device
interface IoTDevice {
    String getId();
    String getType();
    SensorData collectData();
}

// Simulated IoT device generating random energy consumption data
class SimulatedIoTDevice implements IoTDevice {
    private String id;
    private String type;
    private Random random;

    public SimulatedIoTDevice(String id, String type) {
        this.id = id;
        this.type = type;
        this.random = new Random();
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public String getType() {
        return type;
    }

    @Override
    public SensorData collectData() {
        // Simulate energy consumption between 0.1 and 1.2 kWh, with some spikes
        double consumption = 0.1 + (random.nextDouble() * 1.1); // Base consumption
        // Introduce occasional higher spikes
        if (random.nextInt(10) == 0) { // 10% chance of a spike
            consumption += random.nextDouble() * 0.5; // Add up to 0.5 kWh more
        }
        return new SensorData(id, type, consumption);
    }
}

// Collects data from all registered IoT devices
class DataCollector {
    private List<IoTDevice> devices;

    public DataCollector(List<IoTDevice> devices) {
        this.devices = devices;
    }

    public List<SensorData> collectData() {
        List<SensorData> collectedData = new ArrayList<>();
        for (IoTDevice device : devices) {
            collectedData.add(device.collectData());
        }
        return collectedData;
    }
}

// Applies predictive analytics (simplified) and suggests optimizations
class EnergyOptimizer {

    public void analyzeAndSuggest(List<SensorData> data) {
        if (data.isEmpty()) {
            System.out.println("No data to analyze.");
            return;
        }

        double totalConsumption = data.stream().mapToDouble(SensorData::getEnergyConsumptionKWH).sum();
        double averageConsumptionPerDevice = totalConsumption / data.size();

        System.out.println("Total current consumption: " + String.format("%.2f", totalConsumption) + " kWh");
        System.out.println("Average consumption per device: " + String.format("%.2f", averageConsumptionPerDevice) + " kWh");

        // Simple predictive heuristic: If overall consumption is high, suggest general optimization
        if (averageConsumptionPerDevice > SmartBuildingEnergyManager.OPTIMIZATION_THRESHOLD_KWH) {
            System.out.println("OPTIMIZATION SUGGESTION: Overall energy usage is high. Consider adjusting building-wide settings (e.g., thermostat setpoints, general lighting levels).");
        }

        // More specific optimization based on time of day (simplified)
        LocalTime now = LocalTime.now();
        // Assume "off-peak" for this simulation is between 10 PM and 6 AM
        boolean isOffPeakHours = now.isAfter(LocalTime.of(22, 0)) || now.isBefore(LocalTime.of(6, 0));

        if (isOffPeakHours) {
            System.out.println("OPTIMIZATION SUGGESTION (Off-Peak Hours): It's currently off-peak. Ensure non-essential systems are minimized or turned off in unoccupied zones.");
            // Identify specific high-consumption devices during off-peak
            data.stream()
                .filter(sd -> sd.getEnergyConsumptionKWH() > 0.8) // Devices consuming > 0.8 kWh
                .forEach(sd -> System.out.println("  - Consider reducing " + sd.getDeviceType() + " usage for " + sd.getDeviceId() + " during off-peak. Current: " + String.format("%.2f", sd.getEnergyConsumptionKWH()) + " kWh"));
        } else {
            // During peak hours, focus on efficiency
            System.out.println("OPTIMIZATION SUGGESTION (Peak Hours): Focus on optimizing efficiency. Utilize natural light, adjust HVAC based on occupancy, and schedule heavy loads during off-peak if possible.");
        }

        // Example of device-specific optimization based on type
        data.stream()
            .filter(sd -> "HVAC".equals(sd.getDeviceType()) && sd.getEnergyConsumptionKWH() > 0.9)
            .forEach(sd -> System.out.println("  - HVAC device " + sd.getDeviceId() + " is using significant energy. Check temperature setpoints or maintenance schedule."));

        data.stream()
            .filter(sd -> "Lighting".equals(sd.getDeviceType()) && sd.getEnergyConsumptionKWH() > 0.85)
            .forEach(sd -> System.out.println("  - Lighting device " + sd.getDeviceId() + " is using significant energy. Consider dimming or occupancy-based control."));

        data.stream()
            .filter(sd -> "Appliance".equals(sd.getDeviceType()) && sd.getEnergyConsumptionKWH() > 1.0)
            .forEach(sd -> System.out.println("  - Appliance " + sd.getDeviceId() + " is using significant energy. Check for idle consumption or consider scheduling its operation."));

        System.out.println("--- End of Analysis ---");
    }
}