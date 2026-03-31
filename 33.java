import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

// Represents an authorized individual with a simulated face ID
class AuthorizedPerson {
    private String name;
    private String simulatedFaceId; // In a real app, this would be a complex feature vector or biometric data

    public AuthorizedPerson(String name, String simulatedFaceId) {
        this.name = name;
        this.simulatedFaceId = simulatedFaceId;
    }

    public String getName() {
        return name;
    }

    public String getSimulatedFaceId() {
        return simulatedFaceId;
    }

    @Override
    public String toString() {
        return name + " (" + simulatedFaceId + ")";
    }
}

// Simulates a machine learning model for facial recognition
class FacialRecognitionModel {
    private List<AuthorizedPerson> authorizedPersons;
    private Random random;
    private static final double RECOGNITION_ACCURACY_RATE = 0.85; // Simulate accuracy

    public FacialRecognitionModel() {
        this.authorizedPersons = new ArrayList<>();
        // Pre-populate with some authorized individuals
        authorizedPersons.add(new AuthorizedPerson("Alice Smith", "face_alice_123"));
        authorizedPersons.add(new AuthorizedPerson("Bob Johnson", "face_bob_456"));
        authorizedPersons.add(new AuthorizedPerson("Charlie Brown", "face_charlie_789"));
        this.random = new Random();
    }

    /**
     * Simulates recognizing a face from image data.
     * In a real application, 'imageData' would be actual image bytes,
     * and this method would use a complex ML model to extract features and compare.
     * Here, 'simulatedFaceId' acts as a placeholder for the recognized features.
     *
     * @param simulatedFaceId A string representing the "face" detected in the current frame.
     * @return An Optional containing the name of the recognized person if authorized, otherwise empty.
     */
    public Optional<String> recognizeFace(String simulatedFaceId) {
        // Simulate ML model processing time
        try {
            Thread.sleep(random.nextInt(50) + 10); // 10-60 ms processing
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Simulate recognition accuracy and false negatives/positives
        if (random.nextDouble() > RECOGNITION_ACCURACY_RATE) {
            System.out.println("  [ML Model] Recognition failed (simulated error/noise).");
            return Optional.empty(); // Simulated failure to recognize
        }

        for (AuthorizedPerson person : authorizedPersons) {
            if (person.getSimulatedFaceId().equals(simulatedFaceId)) {
                System.out.println("  [ML Model] Recognized: " + person.getName());
                return Optional.of(person.getName());
            }
        }
        System.out.println("  [ML Model] Face not recognized as authorized.");
        return Optional.empty(); // Not found in authorized list
    }

    public void addAuthorizedPerson(AuthorizedPerson person) {
        this.authorizedPersons.add(person);
        System.out.println("  [ML Model] Added new authorized person: " + person.getName());
    }
}

// Manages access decisions for secure areas
class AccessControlSystem {
    public void grantAccess(String personName) {
        System.out.println("  [Access Control] ACCESS GRANTED for " + personName + ".");
        // In a real system, this would trigger door unlock, log entry, etc.
    }

    public void denyAccess(String reason) {
        System.out.println("  [Access Control] ACCESS DENIED: " + reason + ".");
        // In a real system, this might trigger an alarm, log attempt, etc.
    }
}

// Simulates a real-time video feed from a camera
class CameraFeedSimulator {
    private List<String> simulatedFaceSequence;
    private int sequenceIndex;
    private Random random;

    public CameraFeedSimulator() {
        // Simulate a sequence of faces appearing in front of the camera
        // Some authorized, some unauthorized, some unknown
        this.simulatedFaceSequence = Arrays.asList(
            "face_alice_123",    // Alice (authorized)
            "face_unknown_001",  // Unknown person
            "face_bob_456",      // Bob (authorized)
            "face_unauth_999",   // Unauthorized person
            "face_alice_123",    // Alice again
            "face_charlie_789",  // Charlie (authorized)
            "face_unknown_002",  // Another unknown
            "face_bob_456"       // Bob again
        );
        this.sequenceIndex = 0;
        this.random = new Random();
    }

    /**
     * Simulates capturing a new frame from the camera.
     * In a real system, this would read from a webcam or IP camera.
     * Here, it returns a simulated face ID from a predefined sequence.
     * @return A string representing the simulated face ID in the current frame.
     */
    public String getNextFrame() {
        String currentFace = simulatedFaceSequence.get(sequenceIndex);
        sequenceIndex = (sequenceIndex + 1) % simulatedFaceSequence.size(); // Loop through sequence
        System.out.println("\n[Camera] New frame captured. Detected face: " + currentFace);
        return currentFace;
    }
}

// Main application class
public class SecureAreaAccessApp {

    private FacialRecognitionModel recognizer;
    private AccessControlSystem accessControl;
    private CameraFeedSimulator camera;
    private ScheduledExecutorService scheduler;

    public SecureAreaAccessApp() {
        this.recognizer = new FacialRecognitionModel();
        this.accessControl = new AccessControlSystem();
        this.camera = new CameraFeedSimulator();
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    public void startMonitoring() {
        System.out.println("--- Starting Secure Area Access Monitoring ---");
        // Simulate real-time monitoring by processing frames every few seconds
        scheduler.scheduleAtFixedRate(this::processCameraFrame, 0, 3, TimeUnit.SECONDS);
    }

    private void processCameraFrame() {
        String simulatedFaceId = camera.getNextFrame();

        Optional<String> recognizedPerson = recognizer.recognizeFace(simulatedFaceId);

        if (recognizedPerson.isPresent()) {
            accessControl.grantAccess(recognizedPerson.get());
        } else {
            accessControl.denyAccess("Face not recognized or not authorized.");
        }
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Secure Area Access Monitoring ---");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public static void main(String[] args) {
        SecureAreaAccessApp app = new SecureAreaAccessApp();
        app.startMonitoring();

        // Let the application run for a demonstration period (e.g., 20 seconds)
        try {
            Thread.sleep(20000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            app.shutdown();
        }
    }
}