import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// --- Custom Exception for Smart Home System ---
class SmartHomeException extends RuntimeException {
    public SmartHomeException(String message) {
        super(message);
    }
    public SmartHomeException(String message, Throwable cause) {
        super(message, cause);
    }
}

// --- Package: devices ---

// SmartDevice.java (Interface)
interface SmartDevice {
    String getId();
    String getName();
    String getLocation();
    boolean isOn();
    void turnOn();
    void turnOff();
    void toggle();
    String getStatus();
    String getType();

    // For GUI updates and rule engine observation
    void addPropertyChangeListener(PropertyChangeListener listener);
    void removePropertyChangeListener(PropertyChangeListener listener);
}

// AbstractSmartDevice.java (Abstract Base Class)
abstract class AbstractSmartDevice implements SmartDevice {
    protected final String id;
    protected String name;
    protected String location;
    protected boolean isOn;
    protected final PropertyChangeSupport support;

    public AbstractSmartDevice(String id, String name, String location) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.isOn = false; // Default off
        this.support = new PropertyChangeSupport(this);
    }

    @Override
    public String getId() { return id; }
    @Override
    public String getName() { return name; }
    @Override
    public String getLocation() { return location; }
    @Override
    public boolean isOn() { return isOn; }

    @Override
    public void turnOn() {
        if (!this.isOn) {
            boolean oldState = this.isOn;
            this.isOn = true;
            support.firePropertyChange("isOn", oldState, this.isOn);
            System.out.println(name + " in " + location + " turned ON.");
        }
    }

    @Override
    public void turnOff() {
        if (this.isOn) {
            boolean oldState = this.isOn;
            this.isOn = false;
            support.firePropertyChange("isOn", oldState, this.isOn);
            System.out.println(name + " in " + location + " turned OFF.");
        }
    }

    @Override
    public void toggle() {
        if (this.isOn) {
            turnOff();
        } else {
            turnOn();
        }
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        support.addPropertyChangeListener(listener);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener listener) {
        support.removePropertyChangeListener(listener);
    }

    @Override
    public String toString() {
        return name + " (" + location + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AbstractSmartDevice that = (AbstractSmartDevice) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// SmartLight.java
class SmartLight extends AbstractSmartDevice {
    private int brightness; // 0-100%

    public SmartLight(String id, String name, String location) {
        super(id, name, location);
        this.brightness = 0; // Default off
    }

    public int getBrightness() { return brightness; }

    public void setBrightness(int brightness) {
        if (brightness < 0 || brightness > 100) {
            throw new IllegalArgumentException("Brightness must be between 0 and 100.");
        }
        int oldBrightness = this.brightness;
        this.brightness = brightness;
        support.firePropertyChange("brightness", oldBrightness, this.brightness);
        if (brightness > 0 && !isOn) {
            turnOn(); // Automatically turn on if brightness > 0
        } else if (brightness == 0 && isOn) {
            turnOff(); // Automatically turn off if brightness is 0
        }
        System.out.println(name + " brightness set to " + brightness + "%.");
    }

    @Override
    public void turnOn() {
        super.turnOn();
        if (brightness == 0) {
            setBrightness(50); // Default brightness when turned on
        }
    }

    @Override
    public void turnOff() {
        super.turnOff();
        setBrightness(0); // Set brightness to 0 when turned off
    }

    @Override
    public String getStatus() {
        return (isOn ? "On" : "Off") + (isOn ? " (" + brightness + "%)" : "");
    }

    @Override
    public String getType() { return "Light"; }
}

// SmartThermostat.java
class SmartThermostat extends AbstractSmartDevice {
    private double targetTemperature; // in Celsius
    private double currentTemperature; // simulated

    public SmartThermostat(String id, String name, String location) {
        super(id, name, location);
        this.targetTemperature = 20.0; // Default target
        this.currentTemperature = 22.0; // Simulated initial current temp
    }

    public double getTargetTemperature() { return targetTemperature; }
    public double getCurrentTemperature() { return currentTemperature; }

    public void setTargetTemperature(double targetTemperature) {
        double oldTarget = this.targetTemperature;
        this.targetTemperature = targetTemperature;
        support.firePropertyChange("targetTemperature", oldTarget, this.targetTemperature);
        System.out.println(name + " target temperature set to " + targetTemperature + "°C.");
    }

    // Simulate temperature changes
    public void simulateTemperatureChange(double delta) {
        double oldCurrent = this.currentTemperature;
        this.currentTemperature += delta;
        support.firePropertyChange("currentTemperature", oldCurrent, this.currentTemperature);
    }

    @Override
    public String turnOn() { // Thermostat "on" means it's actively trying to reach target
        super.turnOn();
        return "Heating/Cooling activated.";
    }

    @Override
    public String turnOff() { // Thermostat "off" means it's not actively heating/cooling
        super.turnOff();
        return "Heating/Cooling deactivated.";
    }

    @Override
    public String getStatus() {
        String operatingMode = "Off";
        if (isOn) {
            if (currentTemperature < targetTemperature - 0.5) { // Hysteresis
                operatingMode = "Heating";
            } else if (currentTemperature > targetTemperature + 0.5) {
                operatingMode = "Cooling";
            } else {
                operatingMode = "Idle";
            }
        }
        return String.format("%s (Current: %.1f°C, Target: %.1f°C)", operatingMode, currentTemperature, targetTemperature);
    }

    @Override
    public String getType() { return "Thermostat"; }
}

// SmartMotionSensor.java
class SmartMotionSensor extends AbstractSmartDevice {
    private boolean motionDetected;

    public SmartMotionSensor(String id, String name, String location) {
        super(id, name, location);
        this.motionDetected = false;
        // Sensors are always "on" in terms of monitoring
        this.isOn = true;
    }

    public boolean isMotionDetected() { return motionDetected; }

    // This method would be called by a hardware simulation or external event
    public void setMotionDetected(boolean motionDetected) {
        if (this.motionDetected != motionDetected) {
            boolean oldState = this.motionDetected;
            this.motionDetected = motionDetected;
            support.firePropertyChange("motionDetected", oldState, this.motionDetected);
            System.out.println(name + " in " + location + ": Motion " + (motionDetected ? "DETECTED" : "CLEARED") + ".");
        }
    }

    @Override
    public void turnOn() { /* Sensors are always monitoring */ }
    @Override
    public void turnOff() { /* Sensors are always monitoring */ }
    @Override
    public void toggle() { /* Sensors are always monitoring */ }

    @Override
    public String getStatus() {
        return "Monitoring " + (motionDetected ? "(Motion Detected)" : "(No Motion)");
    }

    @Override
    public String getType() { return "Motion Sensor"; }
}

// --- Package: smarthome ---

// AutomationRule.java
class AutomationRule {
    private static final AtomicInteger ID_COUNTER = new AtomicInteger(1);
    private final String id;
    private String name;
    private String condition; // e.g., "light_livingRoom.brightness < 50"
    private String action;    // e.g., "light_livingRoom.turnOn()"
    private boolean enabled;

    public AutomationRule(String name, String condition, String action) {
        this.id = "rule_" + ID_COUNTER.getAndIncrement();
        this.name = name;
        this.condition = condition;
        this.action = action;
        this.enabled = true; // Rules are enabled by default
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCondition() { return condition; }
    public String getAction() { return action; }
    public boolean isEnabled() { return enabled; }

    public void setName(String name) { this.name = name; }
    public void setCondition(String condition) { this.condition = condition; }
    public void setAction(String action) { this.action = action; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    @Override
    public String toString() {
        return (enabled ? "[Enabled] " : "[Disabled] ") + name + " (ID: " + id + ")";
    }
}

// SmartHomeSystem.java (The Hub)
class SmartHomeSystem {
    private final Map<String, SmartDevice> devices;
    private final Map<String, AutomationRule> rules;
    private final ScheduledExecutorService automationScheduler;
    private final RuleEvaluator ruleEvaluator;

    public SmartHomeSystem() {
        this.devices = new HashMap<>();
        this.rules = new HashMap<>();
        this.automationScheduler = Executors.newSingleThreadScheduledExecutor();
        this.ruleEvaluator = new RuleEvaluator(this);
        startAutomationEngine();
    }

    public void addDevice(SmartDevice device) {
        if (devices.containsKey(device.getId())) {
            throw new SmartHomeException("Device with ID " + device.getId() + " already exists.");
        }
        devices.put(device.getId(), device);
        System.out.println("Added device: " + device.getName() + " (" + device.getId() + ")");
    }

    public void removeDevice(String deviceId) {
        if (!devices.containsKey(deviceId)) {
            throw new SmartHomeException("Device with ID " + deviceId + " not found.");
        }
        SmartDevice removed = devices.remove(deviceId);
        System.out.println("Removed device: " + removed.getName() + " (" + removed.getId() + ")");
    }

    public SmartDevice getDevice(String deviceId) {
        return devices.get(deviceId);
    }

    public List<SmartDevice> getAllDevices() {
        return new ArrayList<>(devices.values());
    }

    public void addRule(AutomationRule rule) {
        if (rules.containsKey(rule.getId())) {
            throw new SmartHomeException("Rule with ID " + rule.getId() + " already exists.");
        }
        rules.put(rule.getId(), rule);
        System.out.println("Added rule: " + rule.getName() + " (" + rule.getId() + ")");
    }

    public void removeRule(String ruleId) {
        if (!rules.containsKey(ruleId)) {
            throw new SmartHomeException("Rule with ID " + ruleId + " not found.");
        }
        AutomationRule removed = rules.remove(ruleId);
        System.out.println("Removed rule: " + removed.getName() + " (" + removed.getId() + ")");
    }

    public AutomationRule getRule(String ruleId) {
        return rules.get(ruleId);
    }

    public List<AutomationRule> getAllRules() {
        return new ArrayList<>(rules.values());
    }

    private void startAutomationEngine() {
        // Simulate sensor updates and run rules every 5 seconds
        automationScheduler.scheduleAtFixedRate(() -> {
            Platform.runLater(this::simulateSensorUpdates); // Simulate on JavaFX thread for UI consistency
            Platform.runLater(this::runAutomationRules);
        }, 0, 5, TimeUnit.SECONDS);

        System.out.println("Automation engine started.");
    }

    private void simulateSensorUpdates() {
        // Simulate temperature fluctuations for thermostats
        for (SmartDevice device : devices.values()) {
            if (device instanceof SmartThermostat) {
                SmartThermostat thermostat = (SmartThermostat) device;
                double delta = (Math.random() - 0.5) * 0.5; // +/- 0.25 C
                thermostat.simulateTemperatureChange(delta);
            }
            // Simulate motion sensor randomly
            if (device instanceof SmartMotionSensor) {
                SmartMotionSensor sensor = (SmartMotionSensor) device;
                // 10% chance to detect motion, 10% chance to clear if detected
                if (Math.random() < 0.1) {
                    sensor.setMotionDetected(true);
                } else if (Math.random() < 0.1 && sensor.isMotionDetected()) {
                    sensor.setMotionDetected(false);
                }
            }
        }
    }

    private void runAutomationRules() {
        // System.out.println("--- Running Automation Rules ---"); // Can be noisy
        for (AutomationRule rule : rules.values()) {
            if (rule.isEnabled()) {
                try {
                    if (ruleEvaluator.evaluateCondition(rule.getCondition())) {
                        System.out.println("Rule Triggered: " + rule.getName());
                        ruleEvaluator.executeAction(rule.getAction());
                    }
                } catch (SmartHomeException e) {
                    System.err.println("Error evaluating rule '" + rule.getName() + "': " + e.getMessage());
                }
            }
        }
    }

    public void shutdown() {
        automationScheduler.shutdown();
        System.out.println("Smart Home System shut down.");
    }
}

// RuleEvaluator.java (Handles parsing and execution of rules)
class RuleEvaluator {
    private final SmartHomeSystem system;

    // Regex for condition: deviceId.propertyName operator value
    private static final Pattern CONDITION_PATTERN = Pattern.compile("(\\w+)\\.(\\w+)\\s*([=!<>]+)\\s*(.+)", Pattern.CASE_INSENSITIVE);
    // Regex for action: deviceId.methodName(value) or deviceId.methodName()
    private static final Pattern ACTION_PATTERN = Pattern.compile("(\\w+)\\.(\\w+)\$(.*)\$", Pattern.CASE_INSENSITIVE);

    public RuleEvaluator(SmartHomeSystem system) {
        this.system = system;
    }

    public boolean evaluateCondition(String conditionString) {
        Matcher matcher = CONDITION_PATTERN.matcher(conditionString.trim());
        if (!matcher.matches()) {
            throw new SmartHomeException("Invalid condition format: " + conditionString);
        }

        String deviceId = matcher.group(1);
        String propertyName = matcher.group(2);
        String operator = matcher.group(3);
        String valueString = matcher.group(4);

        SmartDevice device = system.getDevice(deviceId);
        if (device == null) {
            throw new SmartHomeException("Device '" + deviceId + "' not found for condition.");
        }

        try {
            // Get the getter method for the property
            String getterMethodName = "get" + propertyName.substring(0, 1).toUpperCase() + propertyName.substring(1);
            if (propertyName.startsWith("is")) { // Handle boolean properties like 'isOn', 'isMotionDetected'
                getterMethodName = propertyName;
            }

            Method getter = device.getClass().getMethod(getterMethodName);
            Object actualValue = getter.invoke(device);

            Object expectedValue = parseValue(valueString, actualValue.getClass());

            // Compare values based on operator
            if (actualValue instanceof Comparable && expectedValue instanceof Comparable) {
                @SuppressWarnings("unchecked")
                int comparison = ((Comparable<Object>) actualValue).compareTo(expectedValue);
                switch (operator) {
                    case "==": return comparison == 0;
                    case "!=": return comparison != 0;
                    case ">": return comparison > 0;
                    case "<": return comparison < 0;
                    case ">=": return comparison >= 0;
                    case "<=": return comparison <= 0;
                    default: throw new SmartHomeException("Unsupported operator: " + operator);
                }
            } else {
                // Fallback for non-comparable types, e.g., booleans
                switch (operator) {
                    case "==": return actualValue.equals(expectedValue);
                    case "!=": return !actualValue.equals(expectedValue);
                    default: throw new SmartHomeException("Unsupported operator for non-comparable types: " + operator);
                }
            }
        } catch (NoSuchMethodException e) {
            throw new SmartHomeException("Property '" + propertyName + "' not found on device '" + deviceId + "'. Check getter method.", e);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new SmartHomeException("Error accessing property '" + propertyName + "' on device '" + deviceId + "'.", e);
        } catch (NumberFormatException e) {
            throw new SmartHomeException("Value '" + valueString + "' cannot be parsed to expected type.", e);
        }
    }

    public void executeAction(String actionString) {
        Matcher matcher = ACTION_PATTERN.matcher(actionString.trim());
        if (!matcher.matches()) {
            throw new SmartHomeException("Invalid action format: " + actionString);
        }

        String deviceId = matcher.group(1);
        String methodName = matcher.group(2);
        String paramString = matcher.group(3); // Can be empty

        SmartDevice device = system.getDevice(deviceId);
        if (device == null) {
            throw new SmartHomeException("Device '" + deviceId + "' not found for action.");
        }

        try {
            if (paramString.isEmpty()) {
                // No parameters, e.g., turnOn()
                Method method = device.getClass().getMethod(methodName);
                method.invoke(device);
            } else {
                // With parameter, e.g., setBrightness(50)
                // Try to infer parameter type (int, double, boolean)
                Object param = null;
                Class<?> paramType = null;

                // Attempt to parse as int
                try {
                    param = Integer.parseInt(paramString);
                    paramType = int.class;
                } catch (NumberFormatException e1) {
                    // Attempt to parse as double
                    try {
                        param = Double.parseDouble(paramString);
                        paramType = double.class;
                    } catch (NumberFormatException e2) {
                        // Attempt to parse as boolean
                        if ("true".equalsIgnoreCase(paramString) || "false".equalsIgnoreCase(paramString)) {
                            param = Boolean.parseBoolean(paramString);
                            paramType = boolean.class;
                        } else {
                            // Default to String if nothing else matches
                            param = paramString;
                            paramType = String.class;
                        }
                    }
                }

                Method method = device.getClass().getMethod(methodName, paramType);
                method.invoke(device, param);
            }
        } catch (NoSuchMethodException e) {
            throw new SmartHomeException("Action method '" + methodName + "' not found on device '" + deviceId + "' with given parameters.", e);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new SmartHomeException("Error executing action '" + methodName + "' on device '" + deviceId + "'.", e);
        }
    }

    // Helper to parse value string to the correct type for comparison
    private Object parseValue(String valueString, Class<?> targetType) {
        if (targetType == int.class || targetType == Integer.class) {
            return Integer.parseInt(valueString);
        } else if (targetType == double.class || targetType == Double.class) {
            return Double.parseDouble(valueString);
        } else if (targetType == boolean.class || targetType == Boolean.class) {
            return Boolean.parseBoolean(valueString);
        } else if (targetType == String.class) {
            // Remove quotes if present
            if (valueString.startsWith("\"") && valueString.endsWith("\"")) {
                return valueString.substring(1, valueString.length() - 1);
            }
            return valueString;
        }
        return valueString; // Fallback
    }
}

// --- Package: gui ---

// SmartHomeApp.java (Main JavaFX Application)
public class SmartHomeApp extends Application {

    private SmartHomeSystem smartHomeSystem;
    private ObservableList<SmartDevice> deviceList;
    private ObservableList<AutomationRule> ruleList;

    private ListView<SmartDevice> deviceListView;
    private VBox deviceDetailPanel;
    private VBox ruleManagementPanel;
    private Label statusLabel;

    @Override
    public void start(Stage primaryStage) {
        smartHomeSystem = new SmartHomeSystem();
        initializeDevices();
        initializeRules();

        deviceList = FXCollections.observableArrayList(smartHomeSystem.getAllDevices());
        ruleList = FXCollections.observableArrayList(smartHomeSystem.getAllRules());

        // --- Main Layout ---
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        // --- Left: Device List ---
        deviceListView = new ListView<>(deviceList);
        deviceListView.setPrefWidth(200);
        deviceListView.setCellFactory(lv -> new ListCell<SmartDevice>() {
            @Override
            protected void updateItem(SmartDevice device, boolean empty) {
                super.updateItem(device, empty);
                if (empty || device == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(device.getName() + " (" + device.getLocation() + ")");
                    Circle statusIndicator = new Circle(5);
                    statusIndicator.setFill(device.isOn() ? Color.LIMEGREEN : Color.RED);
                    setGraphic(statusIndicator);
                }
            }
        });

        // Add listener to update UI when device changes
        deviceListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                showDeviceDetails(newVal);
            } else {
                deviceDetailPanel.getChildren().clear();
                deviceDetailPanel.getChildren().add(new Label("Select a device to view details."));
            }
        });
        root.setLeft(deviceListView);

        // --- Center: Device Details ---
        deviceDetailPanel = new VBox(10);
        deviceDetailPanel.setPadding(new Insets(10));
        deviceDetailPanel.setAlignment(Pos.TOP_LEFT);
        deviceDetailPanel.getChildren().add(new Label("Select a device to view details."));
        root.setCenter(deviceDetailPanel);

        // --- Right: Rule Management ---
        ruleManagementPanel = createRuleManagementPanel();
        root.setRight(ruleManagementPanel);

        // --- Bottom: Status Bar ---
        statusLabel = new Label("Smart Home System Ready.");
        HBox statusBar = new HBox(statusLabel);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(5, 0, 0, 0));
        root.setBottom(statusBar);

        // --- Scene and Stage ---
        Scene scene = new Scene(root, 1000, 600);
        primaryStage.setTitle("Siemens Smart Home Simulator");
        primaryStage.setScene(scene);
        primaryStage.show();

        // Select the first device by default
        if (!deviceList.isEmpty()) {
            deviceListView.getSelectionModel().selectFirst();
        }
    }

    private void initializeDevices() {
        smartHomeSystem.addDevice(new SmartLight("light_livingRoom", "Living Room Light", "Living Room"));
        smartHomeSystem.addDevice(new SmartLight("light_kitchen", "Kitchen Light", "Kitchen"));
        smartHomeSystem.addDevice(new SmartThermostat("thermostat_bedroom", "Bedroom Thermostat", "Bedroom"));
        smartHomeSystem.addDevice(new SmartMotionSensor("sensor_hallway", "Hallway Motion Sensor", "Hallway"));
    }

    private void initializeRules() {
        // Example Rule: Turn on kitchen light if motion detected in hallway
        smartHomeSystem.addRule(new AutomationRule(
                "Motion in Hallway -> Kitchen Light On",
                "sensor_hallway.motionDetected == true",
                "light_kitchen.turnOn()"
        ));
        // Example Rule: Turn off kitchen light if no motion detected in hallway
        smartHomeSystem.addRule(new AutomationRule(
                "No Motion in Hallway -> Kitchen Light Off",
                "sensor_hallway.motionDetected == false",
                "light_kitchen.turnOff()"
        ));
        // Example Rule: Adjust bedroom thermostat if too cold
        smartHomeSystem.addRule(new AutomationRule(
                "Bedroom Too Cold -> Heat On",
                "thermostat_bedroom.currentTemperature < 20.0",
                "thermostat_bedroom.setTargetTemperature(22.0)"
        ));
    }

    private void showDeviceDetails(SmartDevice device) {
        deviceDetailPanel.getChildren().clear();
        deviceDetailPanel.getChildren().add(new Label("Device ID: " + device.getId()));
        deviceDetailPanel.getChildren().add(new Label("Name: " + device.getName()));
        deviceDetailPanel.getChildren().add(new Label("Location: " + device.getLocation()));
        deviceDetailPanel.getChildren().add(new Label("Type: " + device.getType()));

        // Status indicator
        HBox statusBox = new HBox(5);
        Label statusLabel = new Label("Status: ");
        Circle statusIndicator = new Circle(8);
        statusIndicator.setFill(device.isOn() ? Color.LIMEGREEN : Color.RED);
        Label statusText = new Label(device.getStatus());
        statusBox.getChildren().addAll(statusLabel, statusIndicator, statusText);
        deviceDetailPanel.getChildren().add(statusBox);

        // Common controls: On/Off button
        Button toggleButton = new Button("Toggle Power");
        toggleButton.setOnAction(e -> {
            device.toggle();
            updateDeviceUI(device);
        });
        deviceDetailPanel.getChildren().add(toggleButton);

        // Specific controls based on device type
        if (device instanceof SmartLight) {
            SmartLight light = (SmartLight) device;
            Slider brightnessSlider = new Slider(0, 100, light.getBrightness());
            brightnessSlider.setShowTickLabels(true);
            brightnessSlider.setShowTickMarks(true);
            brightnessSlider.setMajorTickUnit(25);
            brightnessSlider.setBlockIncrement(10);
            brightnessSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
                light.setBrightness(newVal.intValue());
                updateDeviceUI(light);
            });
            deviceDetailPanel.getChildren().addAll(new Label("Brightness:"), brightnessSlider);
        } else if (device instanceof SmartThermostat) {
            SmartThermostat thermostat = (SmartThermostat) device;
            Spinner<Double> tempSpinner = new Spinner<>(10.0, 30.0, thermostat.getTargetTemperature(), 0.5);
            tempSpinner.setEditable(true);
            tempSpinner.valueProperty().addListener((obs, oldVal, newVal) -> {
                thermostat.setTargetTemperature(newVal);
                updateDeviceUI(thermostat);
            });
            deviceDetailPanel.getChildren().addAll(new Label("Target Temperature (°C):"), tempSpinner);
        } else if (device instanceof SmartMotionSensor) {
            SmartMotionSensor sensor = (SmartMotionSensor) device;
            // For simulation, add a manual trigger button
            Button detectMotionButton = new Button("Simulate Motion");
            detectMotionButton.setOnAction(e -> {
                sensor.setMotionDetected(!sensor.isMotionDetected());
                updateDeviceUI(sensor);
            });
            deviceDetailPanel.getChildren().add(detectMotionButton);
        }

        // Add a listener to this specific device to update its panel
        device.addPropertyChangeListener(evt -> Platform.runLater(() -> {
            // Only update if this device is currently selected
            if (deviceListView.getSelectionModel().getSelectedItem() == device) {
                updateDeviceUI(device);
            }
            // Also update the list view item (e.g., status indicator)
            deviceListView.refresh();
        }));
    }

    private void updateDeviceUI(SmartDevice device) {
        // Re-render the details for the selected device
        showDeviceDetails(device);
        // Refresh the list view to update status indicators
        deviceListView.refresh();
    }

    private VBox createRuleManagementPanel() {
        VBox panel = new VBox(10);
        panel.setPadding(new Insets(10));
        panel.setPrefWidth(350);
        panel.setAlignment(Pos.TOP_LEFT);

        Label title = new Label("Automation Rules");
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        panel.getChildren().add(title);

        ListView<AutomationRule> ruleListView = new ListView<>(ruleList);
        ruleListView.setPrefHeight(200);
        ruleListView.setCellFactory(lv -> new ListCell<AutomationRule>() {
            @Override
            protected void updateItem(AutomationRule rule, boolean empty) {
                super.updateItem(rule, empty);
                if (empty || rule == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(rule.toString());
                }
            }
        });
        panel.getChildren().add(ruleListView);

        // Rule Editor Form
        TextField ruleNameField = new TextField();
        ruleNameField.setPromptText("Rule Name");
        TextArea conditionArea = new TextArea();
        conditionArea.setPromptText("Condition (e.g., light_id.brightness < 50)");
        conditionArea.setPrefRowCount(2);
        TextArea actionArea = new TextArea();
        actionArea.setPromptText("Action (e.g., light_id.turnOn())");
        actionArea.setPrefRowCount(2);
        CheckBox enabledCheckBox = new CheckBox("Enabled");
        enabledCheckBox.setSelected(true);

        Button addRuleButton = new Button("Add Rule");
        Button updateRuleButton = new Button("Update Selected Rule");
        Button deleteRuleButton = new Button("Delete Selected Rule");
        Button clearFormButton = new Button("Clear Form");

        addRuleButton.setMaxWidth(Double.MAX_VALUE);
        updateRuleButton.setMaxWidth(Double.MAX_VALUE);
        deleteRuleButton.setMaxWidth(Double.MAX_VALUE);
        clearFormButton.setMaxWidth(Double.MAX_VALUE);

        panel.getChildren().addAll(
                new Separator(),
                new Label("Edit/Add Rule:"),
                ruleNameField,
                conditionArea,
                actionArea,
                enabledCheckBox,
                new HBox(5, addRuleButton, updateRuleButton, deleteRuleButton, clearFormButton)
        );

        // Actions
        addRuleButton.setOnAction(e -> {
            try {
                AutomationRule newRule = new AutomationRule(
                        ruleNameField.getText(),
                        conditionArea.getText(),
                        actionArea.getText()
                );
                newRule.setEnabled(enabledCheckBox.isSelected());
                smartHomeSystem.addRule(newRule);
                ruleList.add(newRule);
                clearRuleForm(ruleNameField, conditionArea, actionArea, enabledCheckBox);
                statusLabel.setText("Rule '" + newRule.getName() + "' added.");
            } catch (SmartHomeException ex) {
                statusLabel.setText("Error adding rule: " + ex.getMessage());
            }
        });

        updateRuleButton.setOnAction(e -> {
            AutomationRule selectedRule = ruleListView.getSelectionModel().getSelectedItem();
            if (selectedRule != null) {
                try {
                    selectedRule.setName(ruleNameField.getText());
                    selectedRule.setCondition(conditionArea.getText());
                    selectedRule.setAction(actionArea.getText());
                    selectedRule.setEnabled(enabledCheckBox.isSelected());
                    ruleListView.refresh();
                    statusLabel.setText("Rule '" + selectedRule.getName() + "' updated.");
                } catch (SmartHomeException ex) {
                    statusLabel.setText("Error updating rule: " + ex.getMessage());
                }
            } else {
                statusLabel.setText("No rule selected to update.");
            }
        });

        deleteRuleButton.setOnAction(e -> {
            AutomationRule selectedRule = ruleListView.getSelectionModel().getSelectedItem();
            if (selectedRule != null) {
                smartHomeSystem.removeRule(selectedRule.getId());
                ruleList.remove(selectedRule);
                clearRuleForm(ruleNameField, conditionArea, actionArea, enabledCheckBox);
                statusLabel.setText("Rule '" + selectedRule.getName() + "' deleted.");
            } else {
                statusLabel.setText("No rule selected to delete.");
            }
        });

        clearFormButton.setOnAction(e -> clearRuleForm(ruleNameField, conditionArea, actionArea, enabledCheckBox));

        // Populate form when a rule is selected
        ruleListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                ruleNameField.setText(newVal.getName());
                conditionArea.setText(newVal.getCondition());
                actionArea.setText(newVal.getAction());
                enabledCheckBox.setSelected(newVal.isEnabled());
            } else {
                clearRuleForm(ruleNameField, conditionArea, actionArea, enabledCheckBox);
            }
        });

        return panel;
    }

    private void clearRuleForm(TextField name, TextArea condition, TextArea action, CheckBox enabled) {
        name.clear();
        condition.clear();
        action.clear();
        enabled.setSelected(true);
    }

    @Override
    public void stop() {
        if (smartHomeSystem != null) {
            smartHomeSystem.shutdown();
        }
        System.out.println("Application stopped.");
    }

    public static void main(String[] args) {
        launch(args);
    }
}