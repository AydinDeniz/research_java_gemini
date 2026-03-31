import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class LogAnalyzer {

    public static void main(String[] args) {
        List<LogEntry> logs = new ArrayList<>();
        logs.add(new LogEntry(LocalDateTime.now(), "SRV-01", "HTTP_500", "Internal Server Error"));
        logs.add(new LogEntry(LocalDateTime.now().minusMinutes(5), "SRV-02", "HTTP_500", "Internal Server Error"));
        logs.add(new LogEntry(LocalDateTime.now().minusHours(1), "SRV-01", "AUTH_FAIL", "Invalid credentials"));
        logs.add(new LogEntry(LocalDateTime.now().minusHours(1).plusMinutes(10), "SRV-03", "HTTP_500", "Internal Server Error"));

        Map<String, Long> aggregatedData = logs.stream()
                .collect(Collectors.groupingBy(
                        log -> log.getErrorType() + "|" + log.getTimestamp().truncatedTo(ChronoUnit.HOURS),
                        Collectors.counting()
                ));

        try {
            exportToCSV(aggregatedData, "error_report.csv");
            exportToJSON(aggregatedData, "error_report.json");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    static class LogEntry {
        private final LocalDateTime timestamp;
        private final String serverId;
        private final String errorType;
        private final String message;

        public LogEntry(LocalDateTime timestamp, String serverId, String errorType, String message) {
            this.timestamp = timestamp;
            this.serverId = serverId;
            this.errorType = errorType;
            this.message = message;
        }

        public LocalDateTime getTimestamp() { return timestamp; }
        public String getErrorType() { return errorType; }
    }

    private static void exportToCSV(Map<String, Long> data, String fileName) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(fileName))) {
            writer.println("ErrorType,TimeWindow,OccurrenceCount");
            for (Map.Entry<String, Long> entry : data.entrySet()) {
                String[] parts = entry.getKey().split("\\|");
                writer.printf("%s,%s,%d%n", parts[0], parts[1], entry.getValue());
            }
        }
    }

    private static void exportToJSON(Map<String, Long> data, String fileName) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(fileName))) {
            writer.println("[");
            List<String> jsonEntries = data.entrySet().stream()
                    .map(e -> {
                        String[] parts = e.getKey().split("\\|");
                        return String.format("  {\n    \"errorType\": \"%s\",\n    \"timeWindow\": \"%s\",\n    \"count\": %d\n  }",
                                parts[0], parts[1], e.getValue());
                    })
                    .collect(Collectors.toList());
            writer.println(String.join(",\n", jsonEntries));
            writer.println("]");
        }
    }
}