import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

// --- 1. IoT Device Abstraction ---
/**
 * Represents a generic smart home device.
 * Devices can report their status and receive commands.
 */
interface SmartDevice {
    String getId();
    String getType();
    String getStatus(); // Returns a string representation of current state
    void sendCommand(String command); // Processes a command (e.g., "ON", "OFF", "SET_TEMP:72")
    void simulateStatusChange(); // For simulation: device changes its internal state
    void startReporting(SmartHomeHub hub); // Device starts reporting its status to the hub periodically
    void stopReporting(); // Stops the device's reporting thread
}

// --- 2. Concrete Device Implementations ---

/**
 * Simulates a smart light device with ON/OFF and brightness control.
 */
class SmartLight implements SmartDevice {
    private String id;
    private boolean isOn;
    private int brightness; // 0-100%
    private Random random;
    private ScheduledExecutorService scheduler;
    private SmartHomeHub hub; // Reference to the hub for reporting

    public SmartLight(String id) {
        this.id = id;
        this.isOn = false; // Default off
        this.brightness = 50; // Default brightness
        this.random = new Random();
    }

    @Override
    public String getId() { return id; }

    @Override
    public String getType() { return "Light"; }

    @Override
    public String getStatus() {
        return "Light " + id + " is " + (isOn ? "ON" : "OFF") + " (Brightness: " + brightness + "%)";
    }

    @Override
    public void sendCommand(String command) {
        System.out.println("  [Device " + id + "] Received command: " + command);
        if ("ON".equalsIgnoreCase(command)) {
            isOn = true;
            if (brightness == 0) brightness = 50; // If turning on from 0 brightness, set to default
            System.out.println("  [Device " + id + "] Turned ON.");
        } else if ("OFF".equalsIgnoreCase(command)) {
            isOn = false;
            brightness = 0; // Set brightness to 0 when off
            System.out.println("  [Device " + id + "] Turned OFF.");
        } else if (command.startsWith("SET_BRIGHTNESS:")) {
            try {
                int newBrightness = Integer.parseInt(command.substring("SET_BRIGHTNESS:".length()));
                if (newBrightness >= 0 && newBrightness <= 100) {
                    brightness = newBrightness;
                    if (brightness > 0 && !isOn) isOn = true; // Turn on if brightness set > 0
                    if (brightness == 0 && isOn) isOn = false; // Turn off if brightness set to 0
                    System.out.println("  [Device " + id + "] Brightness set to " + brightness + "%.");
                } else {
                    System.err.println("  [Device " + id + "] Invalid brightness value: " + newBrightness);
                }
            } catch (NumberFormatException e) {
                System.err.println("  [Device " + id + "] Invalid brightness command format.");
            }
        } else {
            System.err.println("  [Device " + id + "] Unknown command: " + command);
        }
        // Report status change back to hub
        if (hub != null) {
            hub.reportDeviceStatus(id, getStatus());
        }
    }

    @Override
    public void simulateStatusChange() {
        // Occasionally flicker or change brightness slightly for realism
        if (random.nextDouble() < 0.1) { // 10% chance to change
            if (isOn) {
                brightness = random.nextInt(101); // Random brightness
                if (brightness == 0) isOn = false;
            } else {
                if (random.nextDouble() < 0.05) { // 5% chance to turn on if off
                    isOn = true;
                    brightness = random.nextInt(100) + 1;
                }
            }
            // System.out.println("  [Device " + id + "] Simulated status change: " + getStatus()); // Too chatty
            if (hub != null) {
                hub.reportDeviceStatus(id, getStatus());
            }
        }
    }

    @Override
    public void startReporting(SmartHomeHub hub) {
        this.hub = hub;
        scheduler = Executors.newSingleThreadScheduledExecutor();
        // Devices simulate internal changes and report their current status periodically
        scheduler.scheduleAtFixedRate(() -> {
            simulateStatusChange(); // Simulate internal change
            hub.reportDeviceStatus(id, getStatus()); // Report current status
        }, 5, 5, TimeUnit.SECONDS); // Report every 5 seconds
    }

    @Override
    public void stopReporting() {
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(1, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}

/**
 * Simulates a smart thermostat device with temperature and mode control.
 */
class SmartThermostat implements SmartDevice {
    private String id;
    private double currentTemperature;
    private double targetTemperature;
    private String mode; // "OFF", "HEAT", "COOL"
    private Random random;
    private ScheduledExecutorService scheduler;
    private SmartHomeHub hub;

    public SmartThermostat(String id, double initialTemp) {
        this.id = id;
        this.currentTemperature = initialTemp;
        this.targetTemperature = initialTemp;
        this.mode = "OFF";
        this.random = new Random();
    }

    @Override
    public String getId() { return id; }

    @Override
    public String getType() { return "Thermostat"; }

    @Override
    public String getStatus() {
        return "Thermostat " + id + " is " + mode + " (Current: " + String.format("%.1f", currentTemperature) + "°F, Target: " + String.format("%.1f", targetTemperature) + "°F)";
    }

    @Override
    public void sendCommand(String command) {
        System.out.println("  [Device " + id + "] Received command: " + command);
        if ("OFF".equalsIgnoreCase(command)) {
            mode = "OFF";
            System.out.println("  [Device " + id + "] Mode set to OFF.");
        } else if ("HEAT".equalsIgnoreCase(command)) {
            mode = "HEAT";
            System.out.println("  [Device " + id + "] Mode set to HEAT.");
        } else if ("COOL".equalsIgnoreCase(command)) {
            mode = "COOL";
            System.out.println("  [Device " + id + "] Mode set to COOL.");
        } else if (command.startsWith("SET_TEMP:")) {
            try {
                double newTemp = Double.parseDouble(command.substring("SET_TEMP:".length()));
                if (newTemp >= 60 && newTemp <= 85) { // Reasonable range for target temp
                    targetTemperature = newTemp;
                    System.out.println("  [Device " + id + "] Target temperature set to " + String.format("%.1f", targetTemperature) + "°F.");
                } else {
                    System.err.println("  [Device " + id + "] Invalid temperature value: " + newTemp);
                }
            } catch (NumberFormatException e) {
                System.err.println("  [Device " + id + "] Invalid temperature command format.");
            }
        } else {
            System.err.println("  [Device " + id + "] Unknown command: " + command);
        }
        if (hub != null) {
            hub.reportDeviceStatus(id, getStatus());
        }
    }

    @Override
    public void simulateStatusChange() {
        // Simulate temperature fluctuation based on mode and target
        double delta = (random.nextDouble() - 0.5) * 0.5; // +/- 0.25 degree fluctuation
        if ("HEAT".equals(mode) && currentTemperature < targetTemperature) {
            currentTemperature += (0.1 + random.nextDouble() * 0.2); // Heat up
        } else if ("COOL".equals(mode) && currentTemperature > targetTemperature) {
            currentTemperature -= (0.1 + random.nextDouble() * 0.2); // Cool down
        } else {
            currentTemperature += delta; // Drift when off or at target
        }
        // Keep within reasonable bounds
        currentTemperature = Math.max(50, Math.min(90, currentTemperature));
        // System.out.println("  [Device " + id + "] Simulated temperature change: " + String.format("%.1f", currentTemperature) + "°F."); // Too chatty
        if (hub != null) {
            hub.reportDeviceStatus(id, getStatus());
        }
    }

    @Override
    public void startReporting(SmartHomeHub hub) {
        this.hub = hub;
        scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(() -> {
            simulateStatusChange();
            hub.reportDeviceStatus(id, getStatus());
        }, 7, 7, TimeUnit.SECONDS); // Report every 7 seconds
    }

    @Override
    public void stopReporting() {
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(1, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}

// --- 3. Automation Rule ---
/**
 * Represents an automation rule with a condition and an action.
 * Conditions are simplified for this demo (e.g., "Light-1 isOn false").
 */
class AutomationRule {
    private String name;
    private String condition; // e.g., "Light-1 isOn false", "Thermostat-1 CurrentTemp < 70"
    private String actionDeviceId;
    private String actionCommand; // e.g., "ON", "SET_TEMP:72"

    public AutomationRule(String name, String condition, String actionDeviceId, String actionCommand) {
        this.name = name;
        this.condition = condition;
        this.actionDeviceId = actionDeviceId;
        this.actionCommand = actionCommand;
    }

    public String getName() { return name; }

    /**
     * Evaluates the rule's condition against the current cached state of devices in the hub.
     * This is a simplified parser for demonstration purposes.
     *
     * @param hub The SmartHomeHub containing device states.
     * @return true if the condition is met, false otherwise.
     */
    public boolean checkCondition(SmartHomeHub hub) {
        // Basic condition parsing: "DeviceId Property Operator Value"
        // Example: "Light-1 isOn false"
        // Example: "Thermostat-1 CurrentTemp < 70"
        try {
            String[] parts = condition.split(" ", 4); // Split into at most 4 parts
            if (parts.length < 3) {
                System.err.println("  [Automation] Invalid rule condition format: " + condition);
                return false;
            }

            String deviceId = parts[0];
            String property = parts[1];
            String operator = parts[2];
            String value = (parts.length > 3) ? parts[3] : ""; // Value might be empty for boolean checks

            String deviceStatus = hub.getCachedDeviceStatus(deviceId);
            if ("Status not available".equals(deviceStatus)) {
                // System.out.println("  [Automation] Rule '" + name + "': Device " + deviceId + " status not available."); // Too chatty
                return false;
            }

            // Simplified logic for light conditions
            if (deviceStatus.startsWith("Light")) {
                if ("isOn".equalsIgnoreCase(property)) {
                    boolean expected = Boolean.parseBoolean(operator); // operator is actually the value here
                    return deviceStatus.contains("is " + (expected ? "ON" : "OFF"));
                }
            }
            // Simplified logic for thermostat conditions
            else if (deviceStatus.startsWith("Thermostat")) {
                if ("CurrentTemp".equalsIgnoreCase(property)) {
                    // Extract current temperature from status string: "Current: XX.X°F"
                    String tempStr = deviceStatus.split("Current: ")[1].split("°F")[0];
                    double currentTemp = Double.parseDouble(tempStr);
                    double threshold = Double.parseDouble(value);
                    switch (operator) {
                        case "<": return currentTemp < threshold;
                        case ">": return currentTemp > threshold;
                        case "=": return currentTemp == threshold;
                        default: System.err.println("  [Automation] Unknown operator for thermostat rule: " + operator); return false;
                    }
                }
            }
            // Add more device types and properties as needed
        } catch (Exception e) {
            System.err.println("  [Automation] Error evaluating rule condition '" + condition + "': " + e.getMessage());
            return false;
        }
        return false;
    }

    /**
     * Executes the action associated with this rule.
     * @param hub The SmartHomeHub to send commands to.
     */
    public void executeAction(SmartHomeHub hub) {
        SmartDevice device = hub.getDevice(actionDeviceId);
        if (device != null) {
            System.out.println("  [Automation] Rule '" + name + "' triggered. Executing action on " + actionDeviceId + ": " + actionCommand);
            device.sendCommand(actionCommand);
        } else {
            System.err.println("  [Automation] Rule '" + name + "': Action device " + actionDeviceId + " not found.");
        }
    }

    @Override
    public String toString() {
        return "Rule '" + name + "': IF (" + condition + ") THEN Control " + actionDeviceId + " with '" + actionCommand + "'";
    }
}


// --- 4. Smart Home Hub (Central Brain) ---
/**
 * The central hub managing all smart devices and automation rules.
 * It collects device status and runs the automation engine.
 */
class SmartHomeHub {
    private Map<String, SmartDevice> devices;
    private List<AutomationRule> rules;
    private Map<String, String> deviceStatusCache; // Cache for quick status lookups, updated by devices
    private ScheduledExecutorService automationScheduler;

    public SmartHomeHub() {
        devices = new HashMap<>();
        rules = new ArrayList<>();
        deviceStatusCache = new ConcurrentHashMap<>(); // Thread-safe for updates from devices
        automationScheduler = Executors.newSingleThreadScheduledExecutor();
    }

    /**
     * Registers a new smart device with the hub and starts its reporting.
     * @param device The SmartDevice to register.
     */
    public void registerDevice(SmartDevice device) {
        devices.put(device.getId(), device);
        device.startReporting(this); // Start device reporting to this hub
        System.out.println("[Hub] Registered device: " + device.getId() + " (" + device.getType() + ")");
    }

    /**
     * Retrieves a registered device by its ID.
     * @param id The ID of the device.
     * @return The SmartDevice, or null if not found.
     */
    public SmartDevice getDevice(String id) {
        return devices.get(id);
    }

    /**
     * Returns a list of all registered devices.
     * @return A list of SmartDevice objects.
     */
    public List<SmartDevice> getAllDevices() {
        return new ArrayList<>(devices.values());
    }

    /**
     * Called by devices to report their current status to the hub.
     * This updates the hub's internal status cache.
     * @param deviceId The ID of the reporting device.
     * @param status The current status string of the device.
     */
    public void reportDeviceStatus(String deviceId, String status) {
        deviceStatusCache.put(deviceId, status);
        // System.out.println("[Hub] Received status update for " + deviceId + ": " + status); // Too chatty
    }

    /**
     * Retrieves the last reported status of a device from the cache.
     * @param deviceId The ID of the device.
     * @return The cached status string, or "Status not available" if not found.
     */
    public String getCachedDeviceStatus(String deviceId) {
        return deviceStatusCache.getOrDefault(deviceId, "Status not available");
    }

    /**
     * Adds a new automation rule to the hub.
     * @param rule The AutomationRule to add.
     */
    public void addAutomationRule(AutomationRule rule) {
        rules.add(rule);
        System.out.println("[Hub] Added automation rule: " + rule.getName());
    }

    /**
     * Returns a list of all defined automation rules.
     * @return A list of AutomationRule objects.
     */
    public List<AutomationRule> getAllRules() {
        return new ArrayList<>(rules);
    }

    /**
     * Starts the automation engine, which periodically checks and executes rules.
     */
    public void startAutomationEngine() {
        System.out.println("[Hub] Starting automation engine...");
        automationScheduler.scheduleAtFixedRate(this::runAutomation, 10, 10, TimeUnit.SECONDS); // Check rules every 10 seconds
    }

    /**
     * Iterates through all rules, checks their conditions, and executes actions if conditions are met.
     */
    private void runAutomation() {
        System.out.println("\n--- " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + " - Running Automation Rules ---");
        for (AutomationRule rule : rules) {
            if (rule.checkCondition(this)) {
                System.out.println("  [Hub] Condition met for rule: " + rule.getName());
                rule.executeAction(this);
            }
        }
        System.out.println("--- End Automation Run ---");
    }

    /**
     * Shuts down all registered devices and the automation engine gracefully.
     */
    public void shutdown() {
        System.out.println("\n[Hub] Shutting down all devices and automation engine...");
        for (SmartDevice device : devices.values()) {
            device.stopReporting();
        }
        if (automationScheduler != null) {
            automationScheduler.shutdown();
            try {
                if (!automationScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    automationScheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        System.out.println("[Hub] Shutdown complete.");
    }
}

// --- 5. Main Application / Remote Interface Simulator ---
/**
 * The main application class for the Smart Home Platform.
 * It sets up the hub, registers devices, defines rules, and provides a command-line
 * interface to simulate remote user interaction.
 */
public class SmartHomePlatform {
    private SmartHomeHub hub;
    private Scanner scanner;

    public SmartHomePlatform() {
        hub = new SmartHomeHub();
        scanner = new Scanner(System.in);
    }

    /**
     * Sets up a demo environment with predefined devices and automation rules.
     */
    public void setupDemoDevicesAndRules() {
        // Register devices
        SmartLight livingRoomLight = new SmartLight("Light-1");
        SmartLight kitchenLight = new SmartLight("Light-2");
        SmartThermostat mainThermostat = new SmartThermostat("Thermostat-1", 72.0);

        hub.registerDevice(livingRoomLight);
        hub.registerDevice(kitchenLight);
        hub.registerDevice(mainThermostat);

        // Add some automation rules
        // Rule 1: If living room light is off, turn it on (simple demo, might loop if not careful)
        hub.addAutomationRule(new AutomationRule(
            "Auto-On Living Room", "Light-1 isOn false", "Light-1", "ON"
        ));
        // Rule 2: If main thermostat temp drops below 68, turn on heat
        hub.addAutomationRule(new AutomationRule(
            "Winter Heating", "Thermostat-1 CurrentTemp < 68.0", "Thermostat-1", "HEAT"
        ));
        // Rule 3: If main thermostat temp rises above 75, turn on cool
        hub.addAutomationRule(new AutomationRule(
            "Summer Cooling", "Thermostat-1 CurrentTemp > 75.0", "Thermostat-1", "COOL"
        ));
        // Rule 4: If kitchen light is on, set brightness to 80 (example for another action)
        hub.addAutomationRule(new AutomationRule(
            "Kitchen Brightness", "Light-2 isOn true", "Light-2", "SET_BRIGHTNESS:80"
        ));

        hub.startAutomationEngine();
    }

    /**
     * Starts the command-line interface for user interaction, simulating a mobile app.
     */
    public void startRemoteInterface() {
        System.out.println("\n--- Smart Home Remote Management Interface ---");
        System.out.println("Type 'help' for available commands.");

        String commandLine;
        while (true) {
            System.out.print("\nSmartHome> ");
            commandLine = scanner.nextLine().trim();

            if ("exit".equalsIgnoreCase(commandLine)) {
                break;
            } else if ("help".equalsIgnoreCase(commandLine)) {
                printHelp();
            } else if ("list_devices".equalsIgnoreCase(commandLine)) {
                listDevices();
            } else if (commandLine.startsWith("status ")) {
                getDeviceStatus(commandLine.substring("status ".length()));
            } else if (commandLine.startsWith("control ")) {
                controlDevice(commandLine.substring("control ".length()));
            } else if ("list_rules".equalsIgnoreCase(commandLine)) {
                listRules();
            } else {
                System.out.println("Unknown command. Type 'help' for commands.");
            }
        }
    }

    /**
     * Prints the list of available commands.
     */
    private void printHelp() {
        System.out.println("\nAvailable Commands:");
        System.out.println("  list_devices                  - List all registered smart devices.");
        System.out.println("  status <device_id>            - Get the current status of a specific device.");
        System.out.println("  control <device_id> <command> - Send a command to a device.");
        System.out.println("                                    Examples:");
        System.out.println("                                      control Light-1 ON");
        System.out.println("                                      control Light-2 OFF");
        System.out.println("                                      control Light-1 SET_BRIGHTNESS:75");
        System.out.println("                                      control Thermostat-1 SET_TEMP:70");
        System.out.println("                                      control Thermostat-1 HEAT");
        System.out.println("  list_rules                    - List all active automation rules.");
        System.out.println("  exit                          - Shut down the platform.");
    }

    /**
     * Lists all devices currently registered with the hub.
     */
    private void listDevices() {
        System.out.println("\n--- Registered Devices ---");
        if (hub.getAllDevices().isEmpty()) {
            System.out.println("No devices registered.");
        } else {
            for (SmartDevice device : hub.getAllDevices()) {
                System.out.println("- " + device.getId() + " (" + device.getType() + ")");
            }
        }
    }

    /**
     * Retrieves and prints the current status of a specified device.
     * @param deviceId The ID of the device.
     */
    private void getDeviceStatus(String deviceId) {
        SmartDevice device = hub.getDevice(deviceId);
        if (device != null) {
            System.out.println("Status for " + deviceId + ": " + hub.getCachedDeviceStatus(deviceId));
        } else {
            System.out.println("Device '" + deviceId + "' not found.");
        }
    }

    /**
     * Sends a command to a specified device.
     * @param args A string containing the device ID and the command (e.g., "Light-1 ON").
     */
    private void controlDevice(String args) {
        String[] parts = args.split(" ", 2);
        if (parts.length < 2) {
            System.out.println("Usage: control <device_id> <command>");
            return;
        }
        String deviceId = parts[0];
        String command = parts[1];

        SmartDevice device = hub.getDevice(deviceId);
        if (device != null) {
            device.sendCommand(command);
        } else {
            System.out.println("Device '" + deviceId + "' not found.");
        }
    }

    /**
     * Lists all automation rules currently defined in the hub.
     */
    private void listRules() {
        System.out.println("\n--- Automation Rules ---");
        if (hub.getAllRules().isEmpty()) {
            System.out.println("No automation rules defined.");
        } else {
            for (AutomationRule rule : hub.getAllRules()) {
                System.out.println("- " + rule);
            }
        }
    }

    /**
     * Shuts down the entire smart home platform, including devices and automation engine.
     */
    public void shutdown() {
        hub.shutdown();
        scanner.close();
        System.out.println("Smart Home Platform shut down.");
    }

    /**
     * Main method to run the Smart Home Platform application.
     * @param args Command line arguments (not used).
     */
    public static void main(String[] args) {
        SmartHomePlatform platform = new SmartHomePlatform();
        platform.setupDemoDevicesAndRules(); // Initialize devices and rules
        platform.startRemoteInterface();     // Start the interactive command-line interface
        platform.shutdown();                 // Cleanly shut down when the user exits
    }
}