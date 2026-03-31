import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.time.format.DateTimeFormatter;

// --- 1. Core Data Models ---

/**
 * Represents the status of a certificate.
 */
enum CertStatus {
    ISSUED,
    REVOKED,
    EXPIRED,
    PENDING_RENEWAL // Custom status for internal management
}

/**
 * Represents an SSL/TLS certificate managed by the system.
 */
class Certificate {
    private String id; // Internal ID for the management system
    private String serialNumber; // Unique ID assigned by the CA
    private String domainName;
    private String publicKey;  // Simulated public key content
    private String privateKey; // Simulated private key content (VERY sensitive in real systems)
    private LocalDateTime issueDate;
    private LocalDateTime expiryDate;
    private String issuer; // Simulated CA issuer name
    private CertStatus status;
    private int validityDays;

    public Certificate(String id, String serialNumber, String domainName, String publicKey, String privateKey,
                       LocalDateTime issueDate, LocalDateTime expiryDate, String issuer, CertStatus status, int validityDays) {
        this.id = id;
        this.serialNumber = serialNumber;
        this.domainName = domainName;
        this.publicKey = publicKey;
        this.privateKey = privateKey;
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
        this.issuer = issuer;
        this.status = status;
        this.validityDays = validityDays;
    }

    // Getters
    public String getId() { return id; }
    public String getSerialNumber() { return serialNumber; }
    public String getDomainName() { return domainName; }
    public String getPublicKey() { return publicKey; }
    public String getPrivateKey() { return privateKey; }
    public LocalDateTime getIssueDate() { return issueDate; }
    public LocalDateTime getExpiryDate() { return expiryDate; }
    public String getIssuer() { return issuer; }
    public CertStatus getStatus() { return status; }
    public int getValidityDays() { return validityDays; }

    // Setters (for status updates)
    public void setStatus(CertStatus status) { this.status = status; }

    /**
     * Checks if the certificate is due for renewal within a specified window.
     * @param renewalWindowDays Number of days before expiry to trigger renewal.
     * @return true if due for renewal, false otherwise.
     */
    public boolean isDueForRenewal(int renewalWindowDays) {
        return status == CertStatus.ISSUED &&
               expiryDate.isBefore(LocalDateTime.now().plusDays(renewalWindowDays));
    }

    /**
     * Checks if the certificate has expired.
     * @return true if expired, false otherwise.
     */
    public boolean isExpired() {
        return expiryDate.isBefore(LocalDateTime.now());
    }

    @Override
    public String toString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return String.format(
                "  ID: %s\n  Domain: %s\n  Serial: %s\n  Issuer: %s\n  Status: %s\n  Issued: %s\n  Expires: %s (in %d days)\n  Validity: %d days",
                id, domainName, serialNumber, issuer, status,
                issueDate.format(formatter), expiryDate.format(formatter),
                ChronoUnit.DAYS.between(LocalDateTime.now(), expiryDate), validityDays
        );
    }
}

/**
 * Represents the status of a certificate request.
 */
enum RequestStatus {
    PENDING,
    APPROVED,
    REJECTED
}

/**
 * Represents a request to the Certificate Authority.
 */
class CertificateRequest {
    private String id; // Internal ID for the request
    private String domainName;
    private String csr; // Simulated Certificate Signing Request content
    private LocalDateTime requestDate;
    private RequestStatus status;
    private String message; // For rejection reasons or additional info

    public CertificateRequest(String id, String domainName, String csr, LocalDateTime requestDate) {
        this.id = id;
        this.domainName = domainName;
        this.csr = csr;
        this.requestDate = requestDate;
        this.status = RequestStatus.PENDING;
    }

    // Getters
    public String getId() { return id; }
    public String getDomainName() { return domainName; }
    public String getCsr() { return csr; }
    public LocalDateTime getRequestDate() { return requestDate; }
    public RequestStatus getStatus() { return status; }
    public String getMessage() { return message; }

    // Setters (for CA processing)
    public void setStatus(RequestStatus status) { this.status = status; }
    public void setMessage(String message) { this.message = message; }

    @Override
    public String toString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return String.format(
                "Request ID: %s, Domain: %s, Status: %s, Requested: %s, Message: %s",
                id, domainName, status, requestDate.format(formatter), message != null ? message : "N/A"
        );
    }
}

// --- 2. Simulated Certificate Authority (CA) ---

/**
 * A mock implementation of a Certificate Authority.
 * It simulates issuing and revoking certificates.
 */
class MockCertificateAuthority {
    private Map<String, Certificate> issuedCertificates; // serialNumber -> Certificate
    private AtomicLong serialCounter;
    private Random random;
    private String caName;

    public MockCertificateAuthority(String caName) {
        this.caName = caName;
        this.issuedCertificates = new ConcurrentHashMap<>();
        this.serialCounter = new AtomicLong(1000000000L);
        this.random = new Random();
        System.out.println(String.format("[CA] %s is ready to issue certificates.", caName));
    }

    /**
     * Simulates the CA issuing a new certificate.
     * @param request The certificate request.
     * @param validityDays The desired validity period in days.
     * @return An Optional containing the issued Certificate if successful, empty otherwise.
     */
    public Optional<Certificate> issueCertificate(CertificateRequest request, int validityDays) {
        System.out.println(String.format("[CA] Receiving request for domain: %s (Request ID: %s)", request.getDomainName(), request.getId()));

        // Simulate CA processing delay
        try {
            TimeUnit.MILLISECONDS.sleep(500 + random.nextInt(1000));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }

        // Simulate some failure conditions (e.g., 10% chance of rejection)
        if (random.nextDouble() < 0.1) {
            request.setStatus(RequestStatus.REJECTED);
            request.setMessage("Domain validation failed or policy violation.");
            System.out.println(String.format("[CA] Request %s for %s REJECTED.", request.getId(), request.getDomainName()));
            return Optional.empty();
        }

        // Generate certificate details
        String serialNumber = "SN-" + serialCounter.getAndIncrement();
        LocalDateTime issueDate = LocalDateTime.now();
        LocalDateTime expiryDate = issueDate.plusDays(validityDays);
        String publicKey = "PUBKEY-" + request.getDomainName() + "-" + UUID.randomUUID().toString().substring(0, 4);
        String privateKey = "PRIVKEY-" + request.getDomainName() + "-" + UUID.randomUUID().toString().substring(0, 4); // In real life, this is client-side

        Certificate newCert = new Certificate(
                UUID.randomUUID().toString().substring(0, 8), // Internal ID for our system
                serialNumber,
                request.getDomainName(),
                publicKey,
                privateKey,
                issueDate,
                expiryDate,
                caName,
                CertStatus.ISSUED,
                validityDays
        );

        issuedCertificates.put(serialNumber, newCert);
        request.setStatus(RequestStatus.APPROVED);
        request.setMessage("Certificate issued successfully.");
        System.out.println(String.format("[CA] Certificate %s for %s ISSUED. Expires: %s", serialNumber, request.getDomainName(), expiryDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))));
        return Optional.of(newCert);
    }

    /**
     * Simulates the CA revoking a certificate.
     * @param serialNumber The serial number of the certificate to revoke.
     * @return true if revocation was successful, false otherwise.
     */
    public boolean revokeCertificate(String serialNumber) {
        System.out.println(String.format("[CA] Receiving revocation request for serial: %s", serialNumber));

        // Simulate CA processing delay
        try {
            TimeUnit.MILLISECONDS.MILLISECONDS.sleep(300 + random.nextInt(500));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }

        Certificate cert = issuedCertificates.get(serialNumber);
        if (cert != null) {
            cert.setStatus(CertStatus.REVOKED);
            System.out.println(String.format("[CA] Certificate %s for %s REVOKED.", serialNumber, cert.getDomainName()));
            return true;
        }
        System.out.println(String.format("[CA] Certificate with serial %s not found for revocation.", serialNumber));
        return false;
    }

    // Helper methods to simulate key and CSR generation (highly simplified)
    public String generateCsr(String domainName, String publicKey) {
        return "CSR_FOR_" + domainName + "_WITH_" + publicKey;
    }

    public String generatePublicKey(String domainName) {
        return "RSA_PUBKEY_" + domainName + "_" + UUID.randomUUID().toString().substring(0, 6);
    }

    public String generatePrivateKey(String domainName) {
        return "RSA_PRIVKEY_" + domainName + "_" + UUID.randomUUID().toString().substring(0, 6);
    }
}

// --- 3. Certificate Management Service ---

/**
 * Manages the lifecycle of certificates, interacting with the CA and internal storage.
 */
class CertificateManagementService {
    private MockCertificateAuthority ca;
    private Map<String, Certificate> managedCertificates; // Internal ID -> Certificate
    private Map<String, CertificateRequest> certificateRequests; // Request ID -> Request

    // Configuration for automated checks
    private static final int DEFAULT_VALIDITY_DAYS = 90;
    private static final int RENEWAL_WINDOW_DAYS = 30; // Renew if expires within this many days

    public CertificateManagementService(MockCertificateAuthority ca) {
        this.ca = ca;
        this.managedCertificates = new ConcurrentHashMap<>();
        this.certificateRequests = new ConcurrentHashMap<>();
        System.out.println("[CertService] Certificate Management Service initialized.");
    }

    /**
     * Requests a new certificate for a given domain.
     * @param domainName The domain for which to request the certificate.
     * @return An Optional containing the newly issued Certificate if successful, empty otherwise.
     */
    public Optional<Certificate> requestCertificate(String domainName) {
        System.out.println(String.format("[CertService] Requesting new certificate for domain: %s", domainName));

        // In a real system, generate a new private key here and then a CSR.
        String publicKey = ca.generatePublicKey(domainName);
        String privateKey = ca.generatePrivateKey(domainName); // Store securely!
        String csr = ca.generateCsr(domainName, publicKey);

        String requestId = UUID.randomUUID().toString().substring(0, 8);
        CertificateRequest request = new CertificateRequest(requestId, domainName, csr, LocalDateTime.now());
        certificateRequests.put(requestId, request);

        Optional<Certificate> issuedCert = ca.issueCertificate(request, DEFAULT_VALIDITY_DAYS);

        if (issuedCert.isPresent()) {
            Certificate cert = issuedCert.get();
            // Assign the private key generated earlier to the managed certificate
            // (In a real system, the private key would never leave the secure environment where it was generated)
            Certificate managedCert = new Certificate(
                    cert.getId(), cert.getSerialNumber(), cert.getDomainName(),
                    cert.getPublicKey(), privateKey, // Use our generated private key
                    cert.getIssueDate(), cert.getExpiryDate(), cert.getIssuer(),
                    cert.getStatus(), cert.getValidityDays()
            );
            managedCertificates.put(managedCert.getId(), managedCert);
            System.out.println(String.format("[CertService] Successfully issued and managing certificate for %s (ID: %s)", domainName, managedCert.getId()));
            return Optional.of(managedCert);
        } else {
            System.err.println(String.format("[CertService] Failed to issue certificate for %s. Request Status: %s", domainName, request.getStatus()));
            return Optional.empty();
        }
    }

    /**
     * Renews an existing certificate. This involves requesting a new certificate
     * and replacing the old one in the managed inventory.
     * @param certificateId The internal ID of the certificate to renew.
     * @return true if renewal was successful, false otherwise.
     */
    public boolean renewCertificate(String certificateId) {
        Certificate oldCert = managedCertificates.get(certificateId);
        if (oldCert == null) {
            System.err.println(String.format("[CertService] Certificate with ID %s not found for renewal.", certificateId));
            return false;
        }
        if (oldCert.getStatus() == CertStatus.REVOKED) {
            System.err.println(String.format("[CertService] Certificate %s is already revoked, cannot renew.", certificateId));
            return false;
        }
        if (oldCert.getStatus() == CertStatus.PENDING_RENEWAL) {
             System.out.println(String.format("[CertService] Certificate %s is already pending renewal.", certificateId));
             return false;
        }

        System.out.println(String.format("[CertService] Initiating renewal for certificate ID: %s (Domain: %s)", certificateId, oldCert.getDomainName()));
        oldCert.setStatus(CertStatus.PENDING_RENEWAL); // Mark as pending to avoid duplicate renewals

        // Request a new certificate for the same domain
        Optional<Certificate> newCertOpt = requestCertificate(oldCert.getDomainName());

        if (newCertOpt.isPresent()) {
            Certificate newCert = newCertOpt.get();
            // Mark the old certificate as revoked (or expired, depending on policy)
            ca.revokeCertificate(oldCert.getSerialNumber()); // Inform CA to revoke old one
            oldCert.setStatus(CertStatus.REVOKED); // Update local status

            // Replace the old certificate with the new one in our managed list
            // Note: The new certificate will have a different internal ID.
            // We might want to remove the old one from the map, or keep it for history.
            // For simplicity, we'll just add the new one.
            managedCertificates.put(newCert.getId(), newCert);
            System.out.println(String.format("[CertService] Successfully renewed certificate for %s. New Cert ID: %s, Old Cert ID: %s revoked.",
                    oldCert.getDomainName(), newCert.getId(), oldCert.getId()));
            return true;
        } else {
            System.err.println(String.format("[CertService] Renewal failed for certificate ID: %s. Old certificate status reverted to ISSUED (or EXPIRED if applicable).", certificateId));
            // If renewal fails, revert status or handle appropriately
            if (oldCert.isExpired()) {
                oldCert.setStatus(CertStatus.EXPIRED);
            } else {
                oldCert.setStatus(CertStatus.ISSUED);
            }
            return false;
        }
    }

    /**
     * Revokes a certificate.
     * @param certificateId The internal ID of the certificate to revoke.
     * @return true if revocation was successful, false otherwise.
     */
    public boolean revokeCertificate(String certificateId) {
        Certificate cert = managedCertificates.get(certificateId);
        if (cert == null) {
            System.err.println(String.format("[CertService] Certificate with ID %s not found for revocation.", certificateId));
            return false;
        }
        if (cert.getStatus() == CertStatus.REVOKED) {
            System.out.println(String.format("[CertService] Certificate %s is already revoked.", certificateId));
            return true;
        }

        System.out.println(String.format("[CertService] Initiating revocation for certificate ID: %s (Domain: %s)", certificateId, cert.getDomainName()));
        boolean caRevoked = ca.revokeCertificate(cert.getSerialNumber());

        if (caRevoked) {
            cert.setStatus(CertStatus.REVOKED);
            System.out.println(String.format("[CertService] Certificate %s successfully revoked.", certificateId));
            return true;
        } else {
            System.err.println(String.format("[CertService] CA failed to revoke certificate %s. Local status NOT updated.", certificateId));
            return false;
        }
    }

    /**
     * Retrieves a certificate by its internal ID.
     * @param id The internal ID of the certificate.
     * @return An Optional containing the Certificate if found, empty otherwise.
     */
    public Optional<Certificate> getCertificateById(String id) {
        return Optional.ofNullable(managedCertificates.get(id));
    }

    /**
     * Retrieves all currently managed certificates.
     * @return A list of all managed Certificates.
     */
    public List<Certificate> getAllCertificates() {
        return new ArrayList<>(managedCertificates.values());
    }

    /**
     * Performs automated checks for certificate expiry and triggers renewals.
     */
    public void performAutomatedChecks() {
        System.out.println("\n[CertService:AUTO] Running automated certificate checks...");
        List<Certificate> activeCerts = managedCertificates.values().stream()
                .filter(c -> c.getStatus() == CertStatus.ISSUED || c.getStatus() == CertStatus.PENDING_RENEWAL)
                .collect(Collectors.toList());

        if (activeCerts.isEmpty()) {
            System.out.println("[CertService:AUTO] No active certificates to check.");
            return;
        }

        for (Certificate cert : activeCerts) {
            if (cert.isExpired()) {
                if (cert.getStatus() != CertStatus.EXPIRED) {
                    cert.setStatus(CertStatus.EXPIRED);
                    System.out.println(String.format("[CertService:AUTO] Certificate %s for %s has EXPIRED. Status updated.", cert.getId(), cert.getDomainName()));
                }
            } else if (cert.isDueForRenewal(RENEWAL_WINDOW_DAYS)) {
                if (cert.getStatus() != CertStatus.PENDING_RENEWAL) { // Only renew if not already pending
                    System.out.println(String.format("[CertService:AUTO] Certificate %s for %s is due for renewal! (Expires in %d days)",
                            cert.getId(), cert.getDomainName(), ChronoUnit.DAYS.between(LocalDateTime.now(), cert.getExpiryDate())));
                    renewCertificate(cert.getId()); // Trigger renewal
                }
            }
        }
        System.out.println("[CertService:AUTO] Automated checks complete.");
    }
}

// --- 4. Certificate Lifecycle Manager (Scheduler) ---

/**
 * Manages the scheduled execution of automated certificate lifecycle tasks.
 */
class CertificateLifecycleManager {
    private CertificateManagementService certService;
    private ScheduledExecutorService scheduler;
    private long checkIntervalSeconds;

    public CertificateLifecycleManager(CertificateManagementService certService, long checkIntervalSeconds) {
        this.certService = certService;
        this.checkIntervalSeconds = checkIntervalSeconds;
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        System.out.println(String.format("[LifecycleManager] Automated checks scheduled every %d seconds.", checkIntervalSeconds));
    }

    /**
     * Starts the scheduled automated checks.
     */
    public void start() {
        scheduler.scheduleAtFixedRate(certService::performAutomatedChecks,
                                      0, // Initial delay
                                      checkIntervalSeconds,
                                      TimeUnit.SECONDS);
    }

    /**
     * Stops the scheduled automated checks and shuts down the scheduler.
     */
    public void stop() {
        System.out.println("[LifecycleManager] Shutting down scheduler...");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                System.err.println("[LifecycleManager] Scheduler did not terminate gracefully. Forcing shutdown.");
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            scheduler.shutdownNow();
        }
        System.out.println("[LifecycleManager] Scheduler shut down.");
    }
}

// --- 5. Main Application ---

/**
 * The main application for the Automated Cryptographic Certificate Management System.
 * Provides a command-line interface for user interaction.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world certificate management system
 * would involve:
 * - Integration with actual Certificate Authorities (e.g., via ACME protocol).
 * - Secure generation and storage of private keys (e.g., Hardware Security Modules, Vaults).
 * - Robust error handling, logging, and auditing for compliance.
 * - Scalability for managing thousands of certificates across various services.
 * - Advanced security practices (e.g., least privilege, secure coding, vulnerability scanning).
 * - A rich graphical user interface or API for integration with other systems.
 * This simulation focuses on the logical structure and interaction flow within a Java context.
 */
public class CertManagementApp {
    private CertificateManagementService certService;
    private CertificateLifecycleManager lifecycleManager;
    private Scanner scanner;
    private volatile boolean running = true;

    public CertManagementApp() {
        MockCertificateAuthority ca = new MockCertificateAuthority("SiemensCA");
        this.certService = new CertificateManagementService(ca);
        // Automated checks every 10 seconds for simulation purposes
        this.lifecycleManager = new CertificateLifecycleManager(certService, 10);
        this.scanner = new Scanner(System.in);
    }

    public void startApp() {
        System.out.println("\n--- Automated Cryptographic Certificate Management System ---");
        System.out.println("Welcome! Managing SSL/TLS certificates for your domains.");
        printHelp();

        lifecycleManager.start(); // Start automated checks

        handleUserInput(); // Handle user commands
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("\nCertManager> ");
            String commandLine = scanner.nextLine().trim();
            String[] parts = commandLine.split(" ", 2);
            String command = parts[0].toLowerCase();
            String arg = parts.length > 1 ? parts[1] : "";

            switch (command) {
                case "request":
                    handleRequestCertificate(arg);
                    break;
                case "renew":
                    handleRenewCertificate(arg);
                    break;
                case "revoke":
                    handleRevokeCertificate(arg);
                    break;
                case "list":
                    listCertificates();
                    break;
                case "view":
                    viewCertificateDetails(arg);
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

    private void handleRequestCertificate(String domainName) {
        if (domainName.isEmpty()) {
            System.out.println("Usage: request <domain_name>");
            return;
        }
        certService.requestCertificate(domainName);
    }

    private void handleRenewCertificate(String certId) {
        if (certId.isEmpty()) {
            System.out.println("Usage: renew <certificate_id>");
            return;
        }
        certService.renewCertificate(certId);
    }

    private void handleRevokeCertificate(String certId) {
        if (certId.isEmpty()) {
            System.out.println("Usage: revoke <certificate_id>");
            return;
        }
        certService.revokeCertificate(certId);
    }

    private void listCertificates() {
        System.out.println("\n--- Managed Certificates ---");
        List<Certificate> certificates = certService.getAllCertificates();
        if (certificates.isEmpty()) {
            System.out.println("No certificates currently managed.");
            return;
        }
        certificates.forEach(cert -> System.out.printf("ID: %s | Domain: %s | Status: %s | Expires: %s\n",
                cert.getId(), cert.getDomainName(), cert.getStatus(),
                cert.getExpiryDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))));
        System.out.println("----------------------------");
    }

    private void viewCertificateDetails(String certId) {
        if (certId.isEmpty()) {
            System.out.println("Usage: view <certificate_id>");
            return;
        }
        Optional<Certificate> certOpt = certService.getCertificateById(certId);
        if (certOpt.isPresent()) {
            System.out.println("\n--- Certificate Details ---");
            System.out.println(certOpt.get());
            System.out.println("---------------------------");
        } else {
            System.out.println("Certificate with ID '" + certId + "' not found.");
        }
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  request <domain>    - Request a new certificate for a domain.");
        System.out.println("  renew <cert_id>     - Manually trigger renewal for a certificate.");
        System.out.println("  revoke <cert_id>    - Revoke an existing certificate.");
        System.out.println("  list                - List all managed certificates.");
        System.out.println("  view <cert_id>      - Display detailed information for a certificate.");
        System.out.println("  help                - Show this help message.");
        System.out.println("  exit                - Shut down the application.");
        System.out.println("--------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down Certificate Management System ---");
        lifecycleManager.stop();
        scanner.close();
        System.out.println("System shut down successfully.");
    }

    public static void main(String[] args) {
        CertManagementApp app = new CertManagementApp();
        try {
            app.startApp();
        } finally {
            app.shutdown();
        }
    }
}