import java.beans.PropertyChangeSupport;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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

/**
 * Interface for all smart home devices.
 */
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
}

/**
 * Abstract base class for smart home devices, providing common functionality.
 */
abstract class AbstractSmartDevice implements SmartDevice {
    protected final String id;
    protected String name;
    protected String location;
    protected boolean isOn;
    protected final PropertyChangeSupport support; // For notifying changes (not used in this CLI example, but good practice)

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

/**
 * Represents a smart light device.
 */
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

/**
 * Represents a smart thermostat device.
 */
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

    // Simulate temperature changes (for a more dynamic environment)
    public void simulateTemperatureChange(double delta) {
        double oldCurrent = this.currentTemperature;
        this.currentTemperature += delta;
        support.firePropertyChange("currentTemperature", oldCurrent, this.currentTemperature);
    }

    @Override
    public void turnOn() { // Thermostat "on" means it's actively trying to reach target
        super.turnOn();
        System.out.println("Heating/Cooling activated for " + name + ".");
    }

    @Override
    public void turnOff() { // Thermostat "off" means it's not actively heating/cooling
        super.turnOff();
        System.out.println("Heating/Cooling deactivated for " + name + ".");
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

// --- Package: smarthome ---

/**
 * The central hub for managing smart home devices.
 */
class SmartHomeSystem {
    private final Map<String, SmartDevice> devices; // Device ID -> Device Object

    public SmartHomeSystem() {
        this.devices = new HashMap<>();
    }

    public void addDevice(SmartDevice device) {
        if (devices.containsKey(device.getId())) {
            throw new SmartHomeException("Device with ID " + device.getId() + " already exists.");
        }
        devices.put(device.getId(), device);
        System.out.println("SmartHomeSystem: Added device: " + device.getName() + " (" + device.getId() + ")");
    }

    public SmartDevice getDeviceById(String id) {
        return devices.get(id);
    }

    /**
     * Finds devices by name or location (case-insensitive, partial match).
     * Returns a list because multiple devices might match (e.g., "light" could match "living room light" and "kitchen light").
     */
    public List<SmartDevice> findDevices(String nameOrLocation) {
        String lowerCaseSearch = nameOrLocation.toLowerCase();
        return devices.values().stream()
                .filter(d -> d.getName().toLowerCase().contains(lowerCaseSearch) ||
                             d.getLocation().toLowerCase().contains(lowerCaseSearch))
                .collect(Collectors.toList());
    }

    public List<SmartDevice> getAllDevices() {
        return new ArrayList<>(devices.values());
    }
}

// --- Package: speech ---

/**
 * Interface for speech recognition.
 */
interface ISpeechRecognizer {
    String recognizeSpeech();
}

/**
 * Mock implementation of ISpeechRecognizer that reads from console.
 * In a real application, this would interface with a speech-to-text API.
 */
class MockSpeechRecognizer implements ISpeechRecognizer {
    private final Scanner scanner;

    public MockSpeechRecognizer(Scanner scanner) {
        this.scanner = scanner;
    }

    @Override
    public String recognizeSpeech() {
        System.out.print("You say: ");
        return scanner.nextLine();
    }
}

/*
// Example of how to integrate Google Cloud Speech-to-Text (conceptual, requires setup)
// This would be a much more involved setup with API keys, dependencies, etc.
import com.google.cloud.speech.v1p1beta1.*;
import com.google.api.gax.rpc.ClientStream;
import com.google.api.gax.rpc.ResponseObserver;
import com.google.api.gax.rpc.StreamController;

import javax.sound.sampled.*;
import java.io.IOException;

class GoogleCloudSpeechRecognizer implements ISpeechRecognizer {
    private final SpeechClient speechClient;
    private final AudioFormat audioFormat;

    public GoogleCloudSpeechRecognizer() throws IOException {
        this.speechClient = SpeechClient.create();
        this.audioFormat = new AudioFormat(16000.0f, 16, 1, true, false); // 16kHz, 16-bit, mono, signed, little-endian
    }

    @Override
    public String recognizeSpeech() {
        try {
            System.out.println("Listening... (Press Enter to stop)");
            ResponseObserver<StreamingRecognizeResponse> responseObserver = new ResponseObserver<StreamingRecognizeResponse>() {
                private final StringBuilder transcriptBuilder = new StringBuilder();
                private StreamController controller;

                @Override
                public void onStart(StreamController controller) {
                    this.controller = controller;
                }

                @Override
                public void onResponse(StreamingRecognizeResponse response) {
                    StreamingRecognitionResult result = response.getResultsList().get(0);
                    SpeechRecognitionAlternative alternative = result.getAlternativesList().get(0);
                    transcriptBuilder.append(alternative.getTranscript()).append(" ");
                }

                @Override
                public void onComplete() {
                    // System.out.println("Recognition complete.");
                }

                @Override
                public void onError(Throwable t) {
                    System.err.println("Speech recognition error: " + t.getMessage());
                }

                public String getTranscript() {
                    return transcriptBuilder.toString().trim();
                }
            };

            ClientStream<StreamingRecognizeRequest> clientStream = speechClient.streamingRecognizeCallable().splitCall(responseObserver);

            RecognitionConfig recognitionConfig = RecognitionConfig.newBuilder()
                    .setEncoding(RecognitionConfig.AudioEncoding.LINEAR16)
                    .setLanguageCode("en-US")
                    .setSampleRateHertz((int) audioFormat.getSampleRate())
                    .build();
            StreamingRecognitionConfig streamingRecognitionConfig = StreamingRecognitionConfig.newBuilder()
                    .setConfig(recognitionConfig)
                    .setInterimResults(true)
                    .build();

            clientStream.send(StreamingRecognizeRequest.newBuilder().setStreamingConfig(streamingRecognitionConfig).build());

            TargetDataLine line = AudioSystem.getTargetDataLine(audioFormat);
            line.open(audioFormat);
            line.start();

            byte[] data = new byte[6400]; // 0.2 seconds of audio
            int numBytesRead;

            // Listen for user to press Enter to stop
            Thread inputThread = new Thread(() -> {
                try {
                    System.in.read(); // Blocks until Enter is pressed
                } catch (IOException e) {
                    e.printStackTrace();
                } finally {
                    clientStream.closeSend(); // Signal end of audio
                }
            });
            inputThread.start();

            while (inputThread.isAlive() && (numBytesRead = line.read(data, 0, data.length)) != -1) {
                if (numBytesRead > 0) {
                    clientStream.send(StreamingRecognizeRequest.newBuilder()
                            .setAudioContent(com.google.protobuf.ByteString.copyFrom(data, 0, numBytesRead))
                            .build());
                }
            }

            line.stop();
            line.close();
            inputThread.join(); // Wait for input thread to finish

            // Wait for the response observer to complete processing
            responseObserver.onComplete();

            return ((GoogleCloudSpeechRecognizer.1) responseObserver).getTranscript(); // Ugly but works for anonymous class
        } catch (Exception e) {
            System.err.println("Error during speech recognition: " + e.getMessage());
            return "";
        }
    }
}
*/

// --- Package: nlp ---

/**
 * Enum representing the recognized intent from a voice command.
 */
enum Intent {
    TURN_ON,
    TURN_OFF,
    SET_BRIGHTNESS,
    SET_TEMPERATURE,
    GET_STATUS,
    LIST_DEVICES,
    UNKNOWN
}

/**
 * Represents a parsed command with its intent and extracted parameters.
 */
class Command {
    private final Intent intent;
    private final Map<String, String> parameters;

    public Command(Intent intent, Map<String, String> parameters) {
        this.intent = intent;
        this.parameters = parameters;
    }

    public Intent getIntent() { return intent; }
    public Map<String, String> getParameters() { return parameters; }

    @Override
    public String toString() {
        return "Command{" +
               "intent=" + intent +
               ", parameters=" + parameters +
               '}';
    }
}

/**
 * Processes natural language commands to extract intent and entities.
 * Uses simple regex patterns for demonstration.
 */
class VoiceCommandProcessor {

    // Regex patterns for different intents
    private static final Pattern TURN_ON_PATTERN = Pattern.compile("turn on (the )?(?<device>.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern TURN_OFF_PATTERN = Pattern.compile("turn off (the )?(?<device>.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SET_BRIGHTNESS_PATTERN = Pattern.compile("set (the )?(?<device>.+) to (?<brightness>\\d+)( percent)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern SET_TEMPERATURE_PATTERN = Pattern.compile("set (the )?(?<device>.+) temperature to (?<temperature>\\d+(\\.\\d+)?)( degrees)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern GET_STATUS_PATTERN = Pattern.compile("what is the status of (the )?(?<device>.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LIST_DEVICES_PATTERN = Pattern.compile("list (all )?devices", Pattern.CASE_INSENSITIVE);


    public Command process(String commandText) {
        String lowerCaseCommand = commandText.toLowerCase().trim();
        Map<String, String> params = new HashMap<>();
        Matcher matcher;

        // Try to match patterns for different intents
        matcher = TURN_ON_PATTERN.matcher(lowerCaseCommand);
        if (matcher.matches()) {
            params.put("device", matcher.group("device").trim());
            return new Command(Intent.TURN_ON, params);
        }

        matcher = TURN_OFF_PATTERN.matcher(lowerCaseCommand);
        if (matcher.matches()) {
            params.put("device", matcher.group("device").trim());
            return new Command(Intent.TURN_OFF, params);
        }

        matcher = SET_BRIGHTNESS_PATTERN.matcher(lowerCaseCommand);
        if (matcher.matches()) {
            params.put("device", matcher.group("device").trim());
            params.put("brightness", matcher.group("brightness").trim());
            return new Command(Intent.SET_BRIGHTNESS, params);
        }

        matcher = SET_TEMPERATURE_PATTERN.matcher(lowerCaseCommand);
        if (matcher.matches()) {
            params.put("device", matcher.group("device").trim());
            params.put("temperature", matcher.group("temperature").trim());
            return new Command(Intent.SET_TEMPERATURE, params);
        }

        matcher = GET_STATUS_PATTERN.matcher(lowerCaseCommand);
        if (matcher.matches()) {
            params.put("device", matcher.group("device").trim());
            return new Command(Intent.GET_STATUS, params);
        }

        matcher = LIST_DEVICES_PATTERN.matcher(lowerCaseCommand);
        if (matcher.matches()) {
            return new Command(Intent.LIST_DEVICES, params);
        }

        return new Command(Intent.UNKNOWN, params);
    }
}

// --- Package: app ---

/**
 * Main application for voice-controlled smart home.
 */
public class SmartHomeVoiceControlApp {

    private final SmartHomeSystem smartHomeSystem;
    private final ISpeechRecognizer speechRecognizer;
    private final VoiceCommandProcessor commandProcessor;

    public SmartHomeVoiceControlApp(SmartHomeSystem smartHomeSystem, ISpeechRecognizer speechRecognizer, VoiceCommandProcessor commandProcessor) {
        this.smartHomeSystem = smartHomeSystem;
        this.speechRecognizer = speechRecognizer;
        this.commandProcessor = commandProcessor;
    }

    public void start() {
        System.out.println("Welcome to Siemens Smart Home Voice Control!");
        System.out.println("Say 'exit' to quit.");

        // Initialize some devices
        smartHomeSystem.addDevice(new SmartLight("light_living", "Living Room Light", "Living Room"));
        smartHomeSystem.addDevice(new SmartLight("light_kitchen", "Kitchen Light", "Kitchen"));
        smartHomeSystem.addDevice(new SmartThermostat("thermo_bed", "Bedroom Thermostat", "Bedroom"));
        smartHomeSystem.addDevice(new SmartThermostat("thermo_living", "Living Room Thermostat", "Living Room"));

        while (true) {
            String speechInput = speechRecognizer.recognizeSpeech();
            System.out.println("Recognized: \"" + speechInput + "\"");

            if (speechInput.equalsIgnoreCase("exit")) {
                System.out.println("Goodbye!");
                break;
            }

            Command command = commandProcessor.process(speechInput);
            executeCommand(command);
        }
    }

    private void executeCommand(Command command) {
        try {
            switch (command.getIntent()) {
                case TURN_ON:
                case TURN_OFF:
                    handlePowerCommand(command);
                    break;
                case SET_BRIGHTNESS:
                    handleSetBrightnessCommand(command);
                    break;
                case SET_TEMPERATURE:
                    handleSetTemperatureCommand(command);
                    break;
                case GET_STATUS:
                    handleGetStatusCommand(command);
                    break;
                case LIST_DEVICES:
                    handleListDevicesCommand();
                    break;
                case UNKNOWN:
                    System.out.println("I didn't understand that command. Please try again.");
                    break;
            }
        } catch (SmartHomeException | IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        } catch (Exception e) {
            System.out.println("An unexpected error occurred: " + e.getMessage());
            e.printStackTrace();
        }
        System.out.println(); // Newline for readability
    }

    private SmartDevice findAndValidateDevice(String deviceIdentifier) {
        List<SmartDevice> foundDevices = smartHomeSystem.findDevices(deviceIdentifier);

        if (foundDevices.isEmpty()) {
            throw new SmartHomeException("Device '" + deviceIdentifier + "' not found.");
        }
        if (foundDevices.size() > 1) {
            String deviceNames = foundDevices.stream().map(SmartDevice::getName).collect(Collectors.joining(", "));
            throw new SmartHomeException("Multiple devices match '" + deviceIdentifier + "': " + deviceNames + ". Please be more specific.");
        }
        return foundDevices.get(0);
    }

    private void handlePowerCommand(Command command) {
        String deviceIdentifier = command.getParameters().get("device");
        SmartDevice device = findAndValidateDevice(deviceIdentifier);

        if (command.getIntent() == Intent.TURN_ON) {
            device.turnOn();
            System.out.println("OK, turning on " + device.getName() + ".");
        } else { // Intent.TURN_OFF
            device.turnOff();
            System.out.println("OK, turning off " + device.getName() + ".");
        }
    }

    private void handleSetBrightnessCommand(Command command) {
        String deviceIdentifier = command.getParameters().get("device");
        SmartDevice device = findAndValidateDevice(deviceIdentifier);

        if (!(device instanceof SmartLight)) {
            throw new SmartHomeException(device.getName() + " is not a light. Cannot set brightness.");
        }

        SmartLight light = (SmartLight) device;
        int brightness = Integer.parseInt(command.getParameters().get("brightness"));
        light.setBrightness(brightness);
        System.out.println("OK, set " + light.getName() + " brightness to " + brightness + "%.");
    }

    private void handleSetTemperatureCommand(Command command) {
        String deviceIdentifier = command.getParameters().get("device");
        SmartDevice device = findAndValidateDevice(deviceIdentifier);

        if (!(device instanceof SmartThermostat)) {
            throw new SmartHomeException(device.getName() + " is not a thermostat. Cannot set temperature.");
        }

        SmartThermostat thermostat = (SmartThermostat) device;
        double temperature = Double.parseDouble(command.getParameters().get("temperature"));
        thermostat.setTargetTemperature(temperature);
        System.out.println("OK, set " + thermostat.getName() + " target temperature to " + temperature + " degrees Celsius.");
    }

    private void handleGetStatusCommand(Command command) {
        String deviceIdentifier = command.getParameters().get("device");
        SmartDevice device = findAndValidateDevice(deviceIdentifier);

        System.out.println(device.getName() + " status: " + device.getStatus() + ".");
    }

    private void handleListDevicesCommand() {
        System.out.println("Here are the devices in your smart home:");
        if (smartHomeSystem.getAllDevices().isEmpty()) {
            System.out.println("  No devices configured.");
            return;
        }
        smartHomeSystem.getAllDevices().forEach(d ->
                System.out.println("  - " + d.getName() + " (" + d.getLocation() + ", " + d.getType() + "): " + d.getStatus()));
    }

    public static void main(String[] args) {
        // Setup dependencies
        SmartHomeSystem smartHomeSystem = new SmartHomeSystem();
        Scanner consoleScanner = new Scanner(System.in);
        ISpeechRecognizer speechRecognizer = new MockSpeechRecognizer(consoleScanner);
        VoiceCommandProcessor commandProcessor = new VoiceCommandProcessor();

        // Create and start the app
        SmartHomeVoiceControlApp app = new SmartHomeVoiceControlApp(smartHomeSystem, speechRecognizer, commandProcessor);
        app.start();

        consoleScanner.close();
    }
}