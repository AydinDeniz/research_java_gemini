import java.util.*;
import java.util.stream.Collectors;

/**
 * Siemens AI Music Composition & Emotional Analysis Suite
 * Integrates Neural-inspired heuristics for real-time musical feedback and generation.
 */
public class AIMusicComposer {

    public static void main(String[] args) {
        MusicWorkstation workstation = new MusicWorkstation();
        
        System.out.println("--- Siemens AI Music Composition Tool ---");
        System.out.println("Initializing Deep Learning Models and Harmonic Analyzers...");

        // 1. Start a new composition
        workstation.addNote(new Note("C4", 0.5, 80));
        workstation.addNote(new Note("E4", 0.5, 85));
        workstation.addNote(new Note("G4", 0.5, 90));
        workstation.addNote(new Note("B4", 1.0, 70));

        // 2. Get Real-time AI Feedback
        workstation.requestAIFeedback();

        // 3. Generate a personalized track based on "Melancholic" preference
        System.out.println("\n[AI] Generating personalized track based on user history (Style: Cinematic/Sad)...");
        Composition generated = workstation.generatePersonalizedTrack("Melancholic");
        
        System.out.println("\n--- Generated Track Details ---");
        generated.getNotes().forEach(System.out::println);
    }

    // --- Core Data Models ---

    record Note(String pitch, double duration, int velocity) {
        @Override
        public String toString() {
            return String.format("Note[Pitch: %-3s | Dur: %.1fs | Vel: %d]", pitch, duration, velocity);
        }
    }

    static class Composition {
        private final List<Note> notes = new ArrayList<>();
        private String key = "C Major";

        public void add(Note note) { notes.add(note); }
        public List<Note> getNotes() { return notes; }
        public int size() { return notes.size(); }
    }

    // --- AI & Analysis Engines ---

    static class MusicWorkstation {
        private final Composition currentComposition = new Composition();
        private final AIEngine aiEngine = new AIEngine();

        public void addNote(Note note) {
            currentComposition.add(note);
            System.out.println("[Input] Added: " + note);
        }

        public void requestAIFeedback() {
            System.out.println("\n--- AI Real-time Analysis ---");
            
            // Emotional Analysis
            String emotion = aiEngine.analyzeEmotion(currentComposition);
            System.out.println("[Emotion] Detected Mood: " + emotion);

            // Suggestions
            List<String> suggestions = aiEngine.getHarmonicSuggestions(currentComposition);
            System.out.println("[Suggestion] Next possible chords: " + suggestions);

            // Technical Feedback
            double complexity = aiEngine.calculateComplexity(currentComposition);
            System.out.printf("[Feedback] Harmonic Complexity: %.2f%%\n", complexity * 100);
        }

        public Composition generatePersonalizedTrack(String preference) {
            return aiEngine.generateTrack(preference);
        }
    }

    /**
     * Simulated Deep Learning Engine for Music Theory and Generation
     */
    static class AIEngine {
        private final Random random = new Random();

        public String analyzeEmotion(Composition comp) {
            // Simulated Neural Net classification logic
            long highVelocity = comp.getNotes().stream().filter(n -> n.velocity > 80).count();
            boolean isMajor = comp.notes.stream().anyMatch(n -> n.pitch.contains("E4"));

            if (highVelocity > 2 && isMajor) return "Energetic / Joyful";
            if (!isMajor) return "Contemplative / Somber";
            return "Neutral / Balanced";
        }

        public List<String> getHarmonicSuggestions(Composition comp) {
            // Simulated Markov Chain for chord progression
            return List.of("F Major (IV)", "G Dominant 7 (V7)", "A Minor (vi)");
        }

        public double calculateComplexity(Composition comp) {
            // Entropy-based complexity simulation
            return Math.min(1.0, comp.size() * 0.15);
        }

        public Composition generateTrack(String preference) {
            Composition generated = new Composition();
            String[] scale = preference.equals("Melancholic") 
                ? new String[]{"A3", "C4", "E4", "F4", "G4"} 
                : new String[]{"C4", "D4", "E4", "G4", "A4"};

            for (int i = 0; i < 8; i++) {
                String pitch = scale[random.nextInt(scale.length)];
                int vel = preference.equals("Melancholic") ? 50 + random.nextInt(20) : 80 + random.nextInt(30);
                generated.add(new Note(pitch, 0.5, vel));
            }
            return generated;
        }
    }
}