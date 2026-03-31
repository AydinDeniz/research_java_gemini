import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// --- 1. Core Data Structures ---

/**
 * Represents a legal document.
 */
class LegalDocument {
    private String id;
    private String title;
    private String type; // e.g., "Contract", "Policy", "Agreement"
    private String content;

    public LegalDocument(String title, String type, String content) {
        this.id = UUID.randomUUID().toString().substring(0, 8); // Short UUID for display
        this.title = title;
        this.type = type;
        this.content = content;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getType() { return type; }
    public String getContent() { return content; }

    @Override
    public String toString() {
        return String.format("ID: %s | Title: '%s' | Type: %s | Content Length: %d chars", id, title, type, content.length());
    }
}

/**
 * Represents a key legal term extracted from a document.
 */
class LegalTerm {
    private String term;
    private int frequency;
    private String contextSnippet; // A small piece of text where the term was found

    public LegalTerm(String term, int frequency, String contextSnippet) {
        this.term = term;
        this.frequency = frequency;
        this.contextSnippet = contextSnippet;
    }

    public String getTerm() { return term; }
    public int getFrequency() { return frequency; }
    public String getContextSnippet() { return contextSnippet; }

    @Override
    public String toString() {
        return String.format("  - Term: '%s' (Freq: %d)\n    Context: \"%s...\"", term, frequency, contextSnippet.substring(0, Math.min(contextSnippet.length(), 80)));
    }
}

/**
 * Represents a potential compliance issue or flagged problem.
 */
class ComplianceIssue {
    enum RiskLevel { HIGH, MEDIUM, LOW, ADVICE }
    private String description;
    private RiskLevel riskLevel;
    private List<String> relatedTerms; // Terms that triggered or are related to this issue
    private String suggestedAction;

    public ComplianceIssue(String description, RiskLevel riskLevel, List<String> relatedTerms, String suggestedAction) {
        this.description = description;
        this.riskLevel = riskLevel;
        this.relatedTerms = relatedTerms;
        this.suggestedAction = suggestedAction;
    }

    public String getDescription() { return description; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public List<String> getRelatedTerms() { return relatedTerms; }
    public String getSuggestedAction() { return suggestedAction; }

    @Override
    public String toString() {
        return String.format("  - [%s] %s\n    Related Terms: %s\n    Action: %s",
                riskLevel, description, relatedTerms.isEmpty() ? "N/A" : String.join(", ", relatedTerms), suggestedAction);
    }
}

/**
 * Encapsulates the full analysis result for a legal document.
 */
class AnalysisResult {
    private String documentId;
    private LocalDateTime timestamp;
    private List<LegalTerm> extractedTerms;
    private List<ComplianceIssue> complianceIssues;
    private double overallRiskScore; // A calculated score based on issues

    public AnalysisResult(String documentId, List<LegalTerm> extractedTerms, List<ComplianceIssue> complianceIssues) {
        this.documentId = documentId;
        this.timestamp = LocalDateTime.now();
        this.extractedTerms = new ArrayList<>(extractedTerms);
        this.complianceIssues = new ArrayList<>(complianceIssues);
        this.overallRiskScore = calculateOverallRisk();
    }

    public String getDocumentId() { return documentId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public List<LegalTerm> getExtractedTerms() { return Collections.unmodifiableList(extractedTerms); }
    public List<ComplianceIssue> getComplianceIssues() { return Collections.unmodifiableList(complianceIssues); }
    public double getOverallRiskScore() { return overallRiskScore; }

    private double calculateOverallRisk() {
        double score = 0;
        for (ComplianceIssue issue : complianceIssues) {
            switch (issue.getRiskLevel()) {
                case HIGH: score += 10; break;
                case MEDIUM: score += 5; break;
                case LOW: score += 2; break;
                case ADVICE: score += 0.5; break;
            }
        }
        return score;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("--- Analysis Result for Document ID: %s ---\n", documentId));
        sb.append(String.format("  Analysis Timestamp: %s\n", timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        sb.append(String.format("  Overall Risk Score: %.1f\n", overallRiskScore));
        sb.append("\n  Extracted Key Terms (%d):\n", extractedTerms.size());
        if (extractedTerms.isEmpty()) {
            sb.append("    No key terms extracted.\n");
        } else {
            extractedTerms.forEach(sb::append);
        }
        sb.append("\n  Compliance Issues & Advice (%d):\n", complianceIssues.size());
        if (complianceIssues.isEmpty()) {
            sb.append("    No specific issues flagged. Document appears standard.\n");
        } else {
            complianceIssues.forEach(sb::append);
        }
        sb.append("---------------------------------------------------\n");
        return sb.toString();
    }
}

// --- 2. Document Ingestion Service (Simulated) ---

/**
 * Simulates a service that ingests legal documents.
 * In a real system, this would fetch documents from external sources (e.g., DMS, file shares).
 */
class DocumentIngestionService {
    private List<LegalDocument> documents;

    public DocumentIngestionService() {
        this.documents = new ArrayList<>();
        loadSimulatedDocuments();
    }

    private void loadSimulatedDocuments() {
        documents.add(new LegalDocument("Software License Agreement v1.2", "Contract",
                "This Software License Agreement (\"Agreement\") is entered into by and between Siemens AG (\"Licensor\") and Customer. " +
                "The Licensor grants to the Customer a non-exclusive, non-transferable license to use the Software. " +
                "The Customer shall not reverse engineer, decompile, or disassemble the Software. " +
                "Liability of the Licensor is limited to the direct damages incurred by the Customer, not exceeding the license fees paid. " +
                "This Agreement shall be governed by and construed in accordance with the laws of Germany. " +
                "Any dispute arising out of or in connection with this Agreement shall be finally settled under the Rules of Arbitration of the International Chamber of Commerce by one arbitrator appointed in accordance with the said Rules. " +
                "Confidentiality: All information exchanged hereunder shall be kept confidential. Data privacy regulations, including GDPR, shall be strictly adhered to."));

        documents.add(new LegalDocument("Standard Employment Contract", "Contract",
                "This Employment Contract (\"Contract\") is made between Employer Inc. and Employee. " +
                "The Employee's duties include software development and project management. " +
                "The term of employment shall commence on January 1, 2024, and continue indefinitely until terminated by either party. " +
                "Either party may terminate this Contract by providing thirty (30) days' written notice. " +
                "No cause is required for such termination. " +
                "The Employee agrees to protect the confidential information of the Employer. " +
                "This Contract is governed by the laws of California."));

        documents.add(new LegalDocument("Privacy Policy for IoT Devices", "Policy",
                "This Privacy Policy describes how Siemens collects, uses, and shares information when you use our IoT devices. " +
                "We collect device data, usage data, and location data. " +
                "All data collection and processing activities comply with GDPR and CCPA. " +
                "We implement appropriate technical and organizational measures to ensure the security of your personal data. " +
                "Your data will not be shared with third parties without your explicit consent. " +
                "For any questions regarding this policy, please contact our Data Protection Officer."));

        documents.add(new LegalDocument("Service Level Agreement (SLA) Draft", "Contract",
                "This Service Level Agreement (\"SLA\") outlines the services provided by Provider to Client. " +
                "Service availability target is 99.9% uptime per month. " +
                "In the event of service unavailability below 99.9%, the Client shall be entitled to service credits. " +
                "Neither party shall be liable for any indirect, incidental, special, consequential or punitive damages. " +
                "This SLA is subject to the terms of the Master Services Agreement. " +
                "Governing law is not explicitly stated."));

        System.out.println("[DocumentIngestionService] Loaded " + documents.size() + " simulated legal documents.");
    }

    public List<LegalDocument> getAllDocuments() {
        return new ArrayList<>(documents);
    }

    public Optional<LegalDocument> getDocumentById(String id) {
        return documents.stream().filter(d -> d.getId().equals(id)).findFirst();
    }
}

// --- 3. Document Processor (Conceptual AI Simulation) ---

/**
 * Interface for a legal document processor.
 * In a real system, this would be the interface to your NLP/ML models.
 */
interface DocumentProcessor {
    AnalysisResult process(LegalDocument document);
}

/**
 * A mock implementation of a legal document processor.
 * This simulates NLP/ML by using keyword matching and predefined rules.
 */
class MockLegalNLPProcessor implements DocumentProcessor {
    private static final Set<String> KEY_LEGAL_TERMS = new HashSet<>(Arrays.asList(
            "agreement", "contract", "licensor", "licensee", "customer", "software",
            "liability", "indemnification", "governing law", "jurisdiction",
            "termination", "confidentiality", "data privacy", "gdpr", "ccpa",
            "dispute resolution", "arbitration", "warranty", "damages", "force majeure"
    ));
    private Random random = new Random();

    @Override
    public AnalysisResult process(LegalDocument document) {
        System.out.println(String.format("  [NLP/ML] Analyzing document '%s' (ID: %s)...", document.getTitle(), document.getId()));
        List<LegalTerm> extractedTerms = extractKeyTerms(document.getContent());
        List<ComplianceIssue> complianceIssues = assessComplianceRisk(document, extractedTerms);

        // Simulate processing time
        try {
            TimeUnit.MILLISECONDS.sleep(500 + random.nextInt(1000));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println(String.format("  [NLP/ML] Analysis complete for '%s'.", document.getTitle()));
        return new AnalysisResult(document.getId(), extractedTerms, complianceIssues);
    }

    private List<LegalTerm> extractKeyTerms(String content) {
        Map<String, Integer> termFrequencies = new HashMap<>();
        List<LegalTerm> terms = new ArrayList<>();
        String lowerCaseContent = content.toLowerCase();

        for (String term : KEY_LEGAL_TERMS) {
            Pattern pattern = Pattern.compile("\\b" + Pattern.quote(term) + "\\b"); // Word boundary
            Matcher matcher = pattern.matcher(lowerCaseContent);
            int count = 0;
            String firstContext = null;

            while (matcher.find()) {
                count++;
                if (firstContext == null) {
                    int start = Math.max(0, matcher.start() - 40); // 40 chars before
                    int end = Math.min(content.length(), matcher.end() + 40); // 40 chars after
                    firstContext = content.substring(start, end).replace("\n", " ").trim();
                }
            }
            if (count > 0) {
                terms.add(new LegalTerm(term, count, firstContext));
            }
        }
        return terms;
    }

    private List<ComplianceIssue> assessComplianceRisk(LegalDocument document, List<LegalTerm> extractedTerms) {
        List<ComplianceIssue> issues = new ArrayList<>();
        String content = document.getContent().toLowerCase();
        Set<String> foundTerms = extractedTerms.stream().map(LegalTerm::getTerm).collect(Collectors.toSet());

        // Rule 1: Missing Governing Law (High Risk for Contracts)
        if (document.getType().equalsIgnoreCase("Contract") && !foundTerms.contains("governing law")) {
            issues.add(new ComplianceIssue(
                    "Governing law clause is missing or unclear.",
                    ComplianceIssue.RiskLevel.HIGH,
                    Arrays.asList("governing law"),
                    "Add a clear governing law clause to avoid jurisdictional ambiguities."
            ));
        }

        // Rule 2: Unilateral Termination without Cause (Medium Risk for Employment Contracts)
        if (document.getType().equalsIgnoreCase("Contract") && document.getTitle().toLowerCase().contains("employment")) {
            if (content.contains("terminate") && content.contains("without cause") && !content.contains("severance")) {
                issues.add(new ComplianceIssue(
                        "Employment contract allows termination without cause, but severance terms are not explicit.",
                        ComplianceIssue.RiskLevel.MEDIUM,
                        Arrays.asList("termination", "without cause"),
                        "Review termination clauses, especially severance pay and notice periods, to ensure fairness and compliance with labor laws."
                ));
            }
        }

        // Rule 3: Broad Liability Limitation (Medium Risk for Licensor/Provider)
        if (foundTerms.contains("liability") && !content.contains("limitation of liability")) {
            issues.add(new ComplianceIssue(
                    "Liability clause is present but explicit 'limitation of liability' language is not clearly defined.",
                    ComplianceIssue.RiskLevel.MEDIUM,
                    Arrays.asList("liability"),
                    "Ensure a clear and enforceable limitation of liability clause is included to mitigate risks."
            ));
        }

        // Rule 4: Data Privacy Compliance Check (Advice for Policies/Contracts involving data)
        if (foundTerms.contains("data privacy") || foundTerms.contains("gdpr") || foundTerms.contains("ccpa")) {
            issues.add(new ComplianceIssue(
                    "Document mentions data privacy. Ensure all data handling practices align with current regulations.",
                    ComplianceIssue.RiskLevel.ADVICE,
                    Arrays.asList("data privacy", "gdpr", "ccpa"),
                    "Conduct a thorough review of data processing activities and privacy notices for full compliance."
            ));
        } else if (document.getType().equalsIgnoreCase("Policy") && document.getTitle().toLowerCase().contains("privacy")) {
            issues.add(new ComplianceIssue(
                    "Privacy policy identified. Verify all data collection, usage, and sharing practices are accurately reflected.",
                    ComplianceIssue.RiskLevel.ADVICE,
                    Arrays.asList("privacy policy"),
                    "Regularly update privacy policy to reflect changes in data practices and legal requirements."
            ));
        }

        // Rule 5: Dispute Resolution Mechanism (Low Risk if present, High if missing for Contracts)
        if (document.getType().equalsIgnoreCase("Contract") && !foundTerms.contains("dispute resolution") && !foundTerms.contains("arbitration")) {
            issues.add(new ComplianceIssue(
                    "No explicit dispute resolution mechanism found in the contract.",
                    ComplianceIssue.RiskLevel.HIGH,
                    Arrays.asList("dispute resolution", "arbitration"),
                    "Add a clear clause outlining the process for resolving disputes (e.g., mediation, arbitration, litigation)."
            ));
        }

        // Simulate some random "potential issues" or "insights" to mimic AI's non-deterministic nature
        if (random.nextDouble() < 0.2) { // 20% chance of a random low-risk observation
            issues.add(new ComplianceIssue(
                    "Document complexity is high; consider simplifying language for broader understanding.",
                    ComplianceIssue.RiskLevel.LOW,
                    Collections.emptyList(),
                    "Use plain language principles to enhance readability."
            ));
        }
        if (random.nextDouble() < 0.05 && document.getType().equalsIgnoreCase("Contract")) { // 5% chance of a subtle medium-risk
            issues.add(new ComplianceIssue(
                    "Potential for ambiguity in definitions of 'force majeure' events.",
                    ComplianceIssue.RiskLevel.MEDIUM,
                    Arrays.asList("force majeure"),
                    "Clarify and expand the definition of force majeure events to cover all foreseeable circumstances."
            ));
        }

        return issues;
    }
}

// --- 4. Analysis Service ---

/**
 * Manages the processing and analysis of legal documents.
 */
class AnalysisService {
    private DocumentProcessor documentProcessor;
    private Map<String, AnalysisResult> cachedResults; // Store results to avoid re-analysis

    public AnalysisService(DocumentProcessor documentProcessor) {
        this.documentProcessor = documentProcessor;
        this.cachedResults = new HashMap<>();
    }

    /**
     * Analyzes a single legal document.
     * @param document The document to analyze.
     * @return The analysis result.
     */
    public AnalysisResult analyzeDocument(LegalDocument document) {
        if (cachedResults.containsKey(document.getId())) {
            System.out.println(String.format("  [AnalysisService] Returning cached analysis for '%s' (ID: %s).", document.getTitle(), document.getId()));
            return cachedResults.get(document.getId());
        }

        AnalysisResult result = documentProcessor.process(document);
        cachedResults.put(document.getId(), result);
        return result;
    }

    /**
     * Analyzes a list of legal documents.
     * @param documents The list of documents to analyze.
     * @return A map of document IDs to their analysis results.
     */
    public Map<String, AnalysisResult> analyzeAllDocuments(List<LegalDocument> documents) {
        Map<String, AnalysisResult> allResults = new HashMap<>();
        for (LegalDocument doc : documents) {
            allResults.put(doc.getId(), analyzeDocument(doc));
        }
        return allResults;
    }

    public Optional<AnalysisResult> getCachedResult(String documentId) {
        return Optional.ofNullable(cachedResults.get(documentId));
    }
}

// --- 5. Main Application ---

/**
 * The main application for the AI-Powered Legal Document Analysis Tool.
 * Provides a command-line interface for user interaction.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world legal document analysis tool
 * would involve:
 * - Integration with advanced NLP libraries (e.g., Apache OpenNLP, Stanford CoreNLP) or cloud AI services (e.g., Google Cloud NLP, AWS Comprehend).
 * - Sophisticated machine learning models (e.g., deep learning for named entity recognition, text classification, sentiment analysis).
 * - Domain-specific legal ontologies and knowledge graphs.
 * - Robust error handling, scalability for large document volumes, and secure data handling.
 * - A rich graphical user interface for document upload, visualization of findings, and interactive review.
 * - Legal expert validation and continuous model training.
 * This simulation focuses on the logical structure and interaction flow within a Java context.
 */
public class LegalDocumentAnalysisPlatform {
    private DocumentIngestionService ingestionService;
    private AnalysisService analysisService;
    private Scanner scanner;
    private volatile boolean running = true;

    public LegalDocumentAnalysisPlatform() {
        this.ingestionService = new DocumentIngestionService();
        this.analysisService = new AnalysisService(new MockLegalNLPProcessor());
        this.scanner = new Scanner(System.in);
    }

    public void startPlatform() {
        System.out.println("--- Starting AI-Powered Legal Document Analysis Platform ---");
        System.out.println("Type 'help' for available commands.");

        handleUserInput();
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("\nLegalAI> ");
            String commandLine = scanner.nextLine().trim();
            String[] parts = commandLine.split(" ", 2);
            String command = parts[0].toLowerCase();
            String arg = parts.length > 1 ? parts[1] : "";

            switch (command) {
                case "list":
                    listDocuments();
                    break;
                case "analyze":
                    handleAnalyzeCommand(arg);
                    break;
                case "view":
                    viewResults(arg);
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

    private void listDocuments() {
        System.out.println("\n--- Available Legal Documents ---");
        List<LegalDocument> documents = ingestionService.getAllDocuments();
        if (documents.isEmpty()) {
            System.out.println("No documents loaded.");
            return;
        }
        documents.forEach(System.out::println);
        System.out.println("---------------------------------");
    }

    private void handleAnalyzeCommand(String arg) {
        if (arg.equalsIgnoreCase("all")) {
            System.out.println("\n--- Analyzing All Documents ---");
            analysisService.analyzeAllDocuments(ingestionService.getAllDocuments());
            System.out.println("All documents analyzed. Use 'view <document_id>' to see results.");
        } else if (!arg.isEmpty()) {
            Optional<LegalDocument> docOpt = ingestionService.getDocumentById(arg);
            if (docOpt.isPresent()) {
                System.out.println(String.format("\n--- Analyzing Document ID: %s ---", arg));
                analysisService.analyzeDocument(docOpt.get());
                System.out.println(String.format("Analysis complete for ID: %s. Use 'view %s' to see results.", arg, arg));
            } else {
                System.out.println("Document with ID '" + arg + "' not found.");
            }
        } else {
            System.out.println("Usage: analyze <document_id> | analyze all");
        }
    }

    private void viewResults(String documentId) {
        if (documentId.isEmpty()) {
            System.out.println("Usage: view <document_id>");
            return;
        }
        Optional<AnalysisResult> resultOpt = analysisService.getCachedResult(documentId);
        if (resultOpt.isPresent()) {
            System.out.println(resultOpt.get());
        } else {
            System.out.println("No analysis results found for Document ID '" + documentId + "'. Please 'analyze' it first.");
        }
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  list                - Display all simulated legal documents.");
        System.out.println("  analyze <doc_id>    - Process and analyze a specific document by its ID.");
        System.out.println("  analyze all         - Process and analyze all loaded documents.");
        System.out.println("  view <doc_id>       - Display the analysis results for a document.");
        System.out.println("  help                - Show this help message.");
        System.out.println("  exit                - Shut down the platform.");
        System.out.println("--------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Legal Document Analysis Platform ---");
        scanner.close();
        System.out.println("Platform shut down successfully.");
    }

    public static void main(String[] args) {
        LegalDocumentAnalysisPlatform platform = new LegalDocumentAnalysisPlatform();
        try {
            platform.startPlatform();
        } finally {
            platform.shutdown();
        }
    }
}