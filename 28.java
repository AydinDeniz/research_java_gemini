import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class CyberSecurityMonitor {

    public static void main(String[] args) {
        SecurityOperationsCenter soc = new SecurityOperationsCenter();
        soc.startMonitoring();
    }

    // --- Data Models ---
    record Packet(String sourceIp, String destIp, int port, int size, String protocol, long timestamp) {}

    enum ThreatLevel { LOW, MEDIUM, HIGH, CRITICAL }

    record Alert(LocalDateTime time, String sourceIp, String type, ThreatLevel level, String details) {
        @Override
        public String toString() {
            return String.format("[%s] %s | IP: %s | Level: %s | %s", 
                time.format(DateTimeFormatter.ofPattern("HH:mm:ss")), type, sourceIp, level, details);
        }
    }

    // --- Core System ---
    static class SecurityOperationsCenter {
        private final TrafficAnalyzer analyzer = new TrafficAnalyzer();
        private final ThreatIntelDB intelDB = new ThreatIntelDB();
        private final List<Alert> alerts = new CopyOnWriteArrayList<>();
        private final AtomicInteger totalPackets = new AtomicInteger(0);
        private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(3);

        public void startMonitoring() {
            System.out.println("--- Siemens SOC Network Monitor Initialized ---");
            
            // 1. Simulate Network Traffic
            scheduler.scheduleAtFixedRate(this::simulateTraffic, 0, 100, TimeUnit.MILLISECONDS);

            // 2. Real-time Anomaly Detection Loop
            scheduler.scheduleAtFixedRate(this::processDetection, 0, 1, TimeUnit.SECONDS);

            // 3. Dashboard Refresh
            scheduler.scheduleAtFixedRate(this::renderDashboard, 0, 3, TimeUnit.SECONDS);
        }

        private void simulateTraffic() {
            String[] commonIps = {"192.168.1.10", "10.0.0.5", "172.16.0.20", "192.168.1.15"};
            String src = ThreadLocalRandom.current().nextDouble() < 0.05 ? 
                         intelDB.getRandomMaliciousIp() : 
                         commonIps[ThreadLocalRandom.current().nextInt(commonIps.length)];
            
            Packet p = new Packet(src, "10.128.0.1", 
                                 ThreadLocalRandom.current().nextInt(20, 1024), 
                                 ThreadLocalRandom.current().nextInt(64, 1500), 
                                 "TCP", System.currentTimeMillis());
            
            analyzer.ingest(p);
            totalPackets.incrementAndGet();
        }

        private void processDetection() {
            // Signature Matching
            analyzer.getRecentIps().forEach(ip -> {
                if (intelDB.isBlacklisted(ip)) {
                    addAlert(new Alert(LocalDateTime.now(), ip, "KNOWN_THREAT", ThreatLevel.CRITICAL, "IP found in Threat Intel Database"));
                }
            });

            // Anomaly Detection: Volume Spikes (DDoS Simulation)
            analyzer.getTrafficVolumeByIp().forEach((ip, count) -> {
                if (count > 50) {
                    addAlert(new Alert(LocalDateTime.now(), ip, "DOS_ANOMALY", ThreatLevel.HIGH, "High traffic volume detected: " + count + " pkts/sec"));
                }
            });
        }

        private void addAlert(Alert alert) {
            if (alerts.size() > 50) alerts.remove(0);
            alerts.add(alert);
        }

        private void renderDashboard() {
            System.out.print("\033[H\033[2J"); 
            System.out.flush();
            System.out.println("================================================================================");
            System.out.println(" SIEMENS SECURITY OPERATIONS CENTER (SOC) - REAL-TIME DASHBOARD ");
            System.out.println("================================================================================");
            System.out.printf(" Status: ACTIVE | Total Packets Processed: %d | Active Threats: %d\n", 
                               totalPackets.get(), alerts.stream().filter(a -> a.level == ThreatLevel.CRITICAL || a.level == ThreatLevel.HIGH).count());
            System.out.println("--------------------------------------------------------------------------------");
            System.out.println("RECENT ALERTS:");
            if (alerts.isEmpty()) System.out.println(" > No threats detected.");
            else {
                List<Alert> recent = new ArrayList<>(alerts);
                Collections.reverse(recent);
                recent.stream().limit(10).forEach(System.out::println);
            }
            System.out.println("--------------------------------------------------------------------------------");
            System.out.println("NETWORK LOAD (Top IPs):");
            analyzer.getTrafficVolumeByIp().entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(5)
                .forEach(e -> System.out.printf(" IP: %-15s | Packets/sec: %d\n", e.getKey(), e.getValue()));
            System.out.println("================================================================================");
        }
    }

    // --- Detection Logic ---
    static class TrafficAnalyzer {
        private final Map<String, Integer> ipCounts = new ConcurrentHashMap<>();
        private final Set<String> recentIps = ConcurrentHashMap.newKeySet();

        public void ingest(Packet p) {
            recentIps.add(p.sourceIp());
            ipCounts.merge(p.sourceIp(), 1, Integer::sum);
        }

        public Set<String> getRecentIps() {
            Set<String> copy = new HashSet<>(recentIps);
            recentIps.clear();
            return copy;
        }

        public Map<String, Integer> getTrafficVolumeByIp() {
            Map<String, Integer> snapshot = new HashMap<>(ipCounts);
            ipCounts.clear(); // Reset for next interval
            return snapshot;
        }
    }

    // --- Threat Intelligence Database (Mock) ---
    static class ThreatIntelDB {
        private final Set<String> blacklist = Set.of("185.220.101.5", "45.14.224.11", "103.203.57.10");

        public boolean isBlacklisted(String ip) {
            return blacklist.contains(ip);
        }

        public String getRandomMaliciousIp() {
            List<String> list = new ArrayList<>(blacklist);
            return list.get(ThreadLocalRandom.current().nextInt(list.size()));
        }
    }
}