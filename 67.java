import java.time.Instant;

public class MachineTelemetry {
    private final String assetId;
    private final double vibrationRms; // in mm/s
    private final double temperature;  // in Celsius
    private final Instant timestamp;

    public MachineTelemetry(String assetId, double vibrationRms, double temperature) {
        this.assetId = assetId;
        this.vibrationRms = vibrationRms;
        this.temperature = temperature;
        this.timestamp = Instant.now();
    }

    // Getters
    public double getVibrationRms() { return vibrationRms; }
    public double getTemperature() { return temperature; }
    public String getAssetId() { return assetId; }

    @Override
    public String toString() {
        return String.format("[%s] Asset: %s | Vib: %.2f mm/s | Temp: %.1f°C", 
                             timestamp, assetId, vibrationRms, temperature);
    }
}
import java.util.ArrayList;
import java.util.List;

public class PredictiveMaintenanceService {
    
    // Thresholds based on Siemens "Best Practices" for small-medium motors
    private static final double VIBRATION_CRITICAL_THRESHOLD = 4.5; // mm/s
    private static final double TEMP_WARNING_THRESHOLD = 85.0;      // °C

    public void analyzeHealth(MachineTelemetry data) {
        System.out.println(">>> [SIEMENS EDGE] Processing telemetry for: " + data.getAssetId());
        
        boolean isVibrationHigh = data.getVibrationRms() > VIBRATION_CRITICAL_THRESHOLD;
        boolean isTempHigh = data.getTemperature() > TEMP_WARNING_THRESHOLD;

        if (isVibrationHigh && isTempHigh) {
            triggerAlert(data, "CRITICAL: Potential Bearing Failure Detected!");
        } else if (isVibrationHigh) {
            triggerAlert(data, "WARNING: High Vibration - Schedule Inspection.");
        } else if (isTempHigh) {
            triggerAlert(data, "ADVISORY: Temperature rising - Check cooling system.");
        } else {
            System.out.println(">>> [STATUS] Asset health is OPTIMAL.");
        }
    }

    private void triggerAlert(MachineTelemetry data, String message) {
        System.err.println("!!! [MAINTENANCE ALERT] " + message);
        System.err.println("!!! Details: " + data.toString());
        // In a real app, this would send a JSON payload to Siemens Insights Hub
    }
}
public class IndustrialEdgeApp {
    public static void main(String[] args) throws InterruptedException {
        PredictiveMaintenanceService service = new PredictiveMaintenanceService();
        
        System.out.println(">>> Siemens Predictive Maintenance App Starting...");
        
        // Simulating a stream of data from a SIMATIC PLC
        String motorId = "MOTOR_LINE_01_AXIS_A";
        
        // Simulated data points
        double[] vibSamples = {1.2, 1.5, 4.8, 5.2};
        double[] tempSamples = {45.0, 48.0, 82.0, 88.0};

        for (int i = 0; i < vibSamples.length; i++) {
            MachineTelemetry reading = new MachineTelemetry(motorId, vibSamples[i], tempSamples[i]);
            service.analyzeHealth(reading);
            Thread.sleep(1000); // Wait for next sample
        }
    }
}