import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

public class RecruitmentPlatform {

    public static void main(String[] args) {
        RecruitmentEngine engine = new RecruitmentEngine();

        // 1. Define Job Descriptions
        Job softwareEngineer = new Job("Senior Java Developer", 
            Set.of("Java", "Spring Boot", "Microservices", "Docker", "AWS"));
        
        // 2. Sample Resumes
        String resume1 = "Experienced developer proficient in Java, Spring Boot, and Docker. Worked on AWS cloud.";
        String resume2 = "Frontend specialist focusing on React and CSS. Some basic Java knowledge.";

        // 3. Process Candidates
        Candidate c1 = engine.processApplication("Alice Smith", resume1, "Alice is a very strong communicator and showed great technical depth.");
        Candidate c2 = engine.processApplication("Bob Jones", resume2, "Bob seemed disinterested and struggled with basic Java questions.");

        // 4. Matching and Ranking
        System.out.println("--- Job: " + softwareEngineer.title() + " ---");
        List<MatchResult> results = engine.findBestMatches(softwareEngineer, List.of(c1, c2));
        
        results.forEach(res -> System.out.printf("Candidate: %-12s | Match Score: %.2f%% | Sentiment: %.2f | Status: %s\n",
            res.candidate().name(), res.score() * 100, res.candidate().sentimentScore(), res.recommendation()));
    }

    // --- Data Models ---
    record Candidate(String name, Set<String> skills, double sentimentScore) {}
    record Job(String title, Set<String> requiredSkills) {}
    record MatchResult(Candidate candidate, double score, String recommendation) {}

    // --- Core Engine ---
    static class RecruitmentEngine {
        private final NLPProcessor nlp = new NLPProcessor();
        private final MLOptimizer ml = new MLOptimizer();

        public Candidate processApplication(String name, String resumeText, String interviewNotes) {
            Set<String> extractedSkills = nlp.parseResume(resumeText);
            double sentiment = nlp.analyzeSentiment(interviewNotes);
            return new Candidate(name, extractedSkills, sentiment);
        }

        public List<MatchResult> findBestMatches(Job job, List<Candidate> candidates) {
            return candidates.stream()
                .map(c -> {
                    double rawScore = calculateJaccardSimilarity(c.skills(), job.requiredSkills());
                    double optimizedScore = ml.optimizeScore(rawScore, c.sentimentScore());
                    String rec = getRecommendation(optimizedScore, c.sentimentScore());
                    return new MatchResult(c, optimizedScore, rec);
                })
                .sorted(Comparator.comparingDouble(MatchResult::score).reversed())
                .collect(Collectors.toList());
        }

        private double calculateJaccardSimilarity(Set<String> s1, Set<String> s2) {
            Set<String> intersection = new HashSet<>(s1);
            intersection.retainAll(s2);
            Set<String> union = new HashSet<>(s1);
            union.addAll(s2);
            return union.isEmpty() ? 0 : (double) intersection.size() / union.size();
        }

        private String getRecommendation(double score, double sentiment) {
            if (score > 0.6 && sentiment > 0.5) return "Strong Hire";
            if (score > 0.4 || sentiment > 0.7) return "Consider";
            return "Reject";
        }
    }

    // --- Simulated NLP Component ---
    static class NLPProcessor {
        private static final Set<String> SKILL_DICTIONARY = Set.of(
            "Java", "Spring Boot", "Microservices", "Docker", "AWS", "React", "CSS", "Python", "SQL"
        );

        private static final Set<String> POSITIVE_WORDS = Set.of("strong", "great", "excellent", "proficient", "depth");
        private static final Set<String> NEGATIVE_WORDS = Set.of("struggled", "disinterested", "weak", "basic", "poor");

        public Set<String> parseResume(String text) {
            return SKILL_DICTIONARY.stream()
                .filter(skill -> Pattern.compile("\\b" + Pattern.quote(skill) + "\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(text).find())
                .collect(Collectors.toSet());
        }

        public double analyzeSentiment(String notes) {
            String[] words = notes.toLowerCase().split("\\W+");
            long pos = Arrays.stream(words).filter(POSITIVE_WORDS::contains).count();
            long neg = Arrays.stream(words).filter(NEGATIVE_WORDS::contains).count();
            double total = pos + neg;
            return total == 0 ? 0.5 : (double) pos / total;
        }
    }

    // --- Simulated ML Optimization Component ---
    static class MLOptimizer {
        /**
         * Uses a weighted formula to adjust scores based on historical "success" patterns.
         * In a real system, this would be a trained model (e.g., Logistic Regression).
         */
        public double optimizeScore(double skillMatch, double sentiment) {
            // Weighting: 70% Skill Match, 30% Cultural/Sentiment Fit
            double weighted = (skillMatch * 0.7) + (sentiment * 0.3);
            
            // Apply non-linear boost for high-performers (simulating ML bias correction)
            if (skillMatch > 0.8 && sentiment > 0.8) {
                weighted = Math.min(1.0, weighted * 1.1);
            }
            return weighted;
        }
    }
}