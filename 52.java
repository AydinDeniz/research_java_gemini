import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

// --- 1. Core Data Model ---

/**
 * Represents a single record parsed from a CSV file.
 * Assumed CSV format: Timestamp (ISO-8601), Category (String), Value1 (double), Value2 (int)
 */
class CsvRecord {
    private LocalDateTime timestamp;
    private String category;
    private double value1;
    private int value2;
    private String sourceFile; // To track which file it came from

    public CsvRecord(LocalDateTime timestamp, String category, double value1, int value2, String sourceFile) {
        this.timestamp = timestamp;
        this.category = category;
        this.value1 = value1;
        this.value2 = value2;
        this.sourceFile = sourceFile;
    }

    public LocalDateTime getTimestamp() { return timestamp; }
    public String getCategory() { return category; }
    public double getValue1() { return value1; }
    public int getValue2() { return value2; }
    public String getSourceFile() { return sourceFile; }

    @Override
    public String toString() {
        return String.format("CsvRecord{timestamp=%s, category='%s', value1=%.2f, value2=%d, sourceFile='%s'}",
                timestamp, category, value1, value2, sourceFile);
    }
}

// --- 2. In-Memory Database ---

/**
 * An in-memory database to store CsvRecord objects.
 * Uses a ConcurrentLinkedQueue for thread-safe additions and iterations.
 * In a real application, this would be replaced by a persistent database.
 */
class InMemoryDatabase {
    private final ConcurrentLinkedQueue<CsvRecord> records = new ConcurrentLinkedQueue<>();

    /**
     * Adds a single CsvRecord to the database.
     * @param record The CsvRecord to add.
     */
    public void addRecord(CsvRecord record) {
        records.add(record);
        System.out.println(String.format("[DB] Added record from %s, Category: %s", record.getSourceFile(), record.getCategory()));
    }

    /**
     * Retrieves all records currently in the database.
     * @return A new list containing all CsvRecord objects.
     */
    public List<CsvRecord> getAllRecords() {
        return new ArrayList<>(records);
    }

    /**
     * Retrieves records that have a timestamp after the specified 'since' time.
     * This is useful for generating reports for a specific interval.
     * @param since The LocalDateTime from which to retrieve records.
     * @return A list of CsvRecord objects within the specified time frame.
     */
    public List<CsvRecord> getRecordsSince(LocalDateTime since) {
        return records.stream()
                .filter(record -> record.getTimestamp().isAfter(since))
                .collect(Collectors.toList());
    }

    /**
     * Returns the total number of records currently stored.
     * @return The count of records.
     */
    public int getRecordCount() {
        return records.size();
    }
}

// --- 3. CSV Parser ---

/**
 * Parses a CSV file into a list of CsvRecord objects.
 * It expects a header row and specific column order: Timestamp,Category,Value1,Value2.
 * Handles basic parsing errors for individual lines.
 */
class CsvParser {
    /**
     * Parses the given CSV file.
     * @param filePath The path to the CSV file.
     * @return A list of CsvRecord objects parsed from the file.
     * @throws IOException If an I/O error occurs reading the file.
     */
    public List<CsvRecord> parseFile(Path filePath) throws IOException {
        List<CsvRecord> parsedRecords = new ArrayList<>();
        String sourceFileName = filePath.getFileName().toString();

        try (var lines = Files.lines(filePath)) {
            // Skip the header row and then process each subsequent line
            lines.skip(1)
                 .forEach(line -> {
                     String[] parts = line.split(",");
                     if (parts.length == 4) { // Expecting exactly 4 columns
                         try {
                             LocalDateTime timestamp = LocalDateTime.parse(parts[0].trim());
                             String category = parts[1].trim();
                             double value1 = Double.parseDouble(parts[2].trim());
                             int value2 = Integer.parseInt(parts[3].trim());
                             parsedRecords.add(new CsvRecord(timestamp, category, value1, value2, sourceFileName));
                         } catch (DateTimeParseException e) {
                             System.err.println(String.format("[Parser] Error parsing timestamp in file %s, line: '%s' - %s", sourceFileName, line, e.getMessage()));
                         } catch (NumberFormatException e) {
                             System.err.println(String.format("[Parser] Error parsing numeric value in file %s, line: '%s' - %s", sourceFileName, line, e.getMessage()));
                         }
                     } else {
                         System.err.println(String.format("[Parser] Invalid line format in file %s: '%s' (Expected 4 parts, got %d)", sourceFileName, line, parts.length));
                     }
                 });
        }
        System.out.println(String.format("[Parser] Successfully parsed %d records from %s", parsedRecords.size(), sourceFileName));
        return parsedRecords;
    }
}

// --- 4. Data Aggregator ---

/**
 * Aggregates parsed CsvRecord objects by adding them to the InMemoryDatabase.
 */
class DataAggregator {
    private final InMemoryDatabase database;

    public DataAggregator(InMemoryDatabase database) {
        this.database = database;
    }

    /**
     * Adds a list of new CsvRecord objects to the database.
     * @param newRecords The list of records to aggregate.
     */
    public void aggregate(List<CsvRecord> newRecords) {
        if (newRecords != null && !newRecords.isEmpty()) {
            newRecords.forEach(database::addRecord);
            System.out.println(String.format("[Aggregator] Aggregated %d new records into the database.", newRecords.size()));
        }
    }
}

// --- 5. Report Generator ---

/**
 * Generates summary reports based on data in the InMemoryDatabase.
 * This class is designed to be run periodically by a scheduler.
 */
class ReportGenerator implements Runnable {
    private final InMemoryDatabase database;
    private LocalDateTime lastReportTime; // Tracks the start of the current reporting interval

    public ReportGenerator(InMemoryDatabase database) {
        this.database = database;
        this.lastReportTime = LocalDateTime.now(); // Initialize to current time
    }

    @Override
    public void run() {
        generateReport();
    }

    /**
     * Generates and prints a summary report for records processed since the last report.
     */
    public void generateReport() {
        LocalDateTime currentTime = LocalDateTime.now();
        // Get only the records that have been added since the last report was generated
        List<CsvRecord> recordsInInterval = database.getRecordsSince(lastReportTime);

        System.out.println("\n" + "=".repeat(80));
        System.out.println(String.format("                   Data Report (%s - %s)",
                lastReportTime.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                currentTime.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        System.out.println("=".repeat(80));

        if (recordsInInterval.isEmpty()) {
            System.out.println("No new records processed in the last interval.");
        } else {
            System.out.println(String.format("Total new records processed in this interval: %d", recordsInInterval.size()));
            System.out.println(String.format("Total records in database: %d", database.getRecordCount()));

            // Group records by category for detailed statistics
            Map<String, List<CsvRecord>> recordsByCategory = recordsInInterval.stream()
                    .collect(Collectors.groupingBy(CsvRecord::getCategory));

            System.out.println("\n--- Category-wise Statistics (Last Interval) ---");
            recordsByCategory.forEach((category, categoryRecords) -> {
                double avgValue1 = categoryRecords.stream().mapToDouble(CsvRecord::getValue1).average().orElse(0.0);
                int sumValue2 = categoryRecords.stream().mapToInt(CsvRecord::getValue2).sum();
                System.out.println(String.format("  Category '%s': Count=%d, Avg Value1=%.2f, Sum Value2=%d",
                        category, categoryRecords.size(), avgValue1, sumValue2));
            });

            // Calculate overall min/max for Value1 across all new records
            OptionalDouble overallMinValue1 = recordsInInterval.stream().mapToDouble(CsvRecord::getValue1).min();
            OptionalDouble overallMaxValue1 = recordsInInterval.stream().mapToDouble(CsvRecord::getValue1).max();

            if (overallMinValue1.isPresent() && overallMaxValue1.isPresent()) {
                System.out.println(String.format("\nOverall Value1 in interval: Min=%.2f, Max=%.2f",
                        overallMinValue1.getAsDouble(), overallMaxValue1.getAsDouble()));
            }
        }
        System.out.println("=".repeat(80));
        lastReportTime = currentTime; // Update the start time for the next reporting interval
    }
}

// --- 6. Directory Monitor (File Watcher) ---

/**
 * Monitors a specified directory for new .csv file creation events using WatchService.
 * When a new CSV is detected, it's parsed, aggregated, and then deleted.
 */
class CsvFileWatcher implements Runnable {
    private final Path watchDirectory;
    private final CsvParser parser;
    private final DataAggregator aggregator;
    private volatile boolean running = true; // Flag to control the watcher's loop

    public CsvFileWatcher(Path watchDirectory, CsvParser parser, DataAggregator aggregator) {
        this.watchDirectory = watchDirectory;
        this.parser = parser;
        this.aggregator = aggregator;
        System.out.println(String.format("[Watcher] Monitoring directory: %s", watchDirectory.toAbsolutePath()));
    }

    @Override
    public void run() {
        try (WatchService watchService = FileSystems.getDefault().newWatchService()) {
            // Register the directory for ENTRY_CREATE events
            watchDirectory.register(watchService, StandardWatchEventKinds.ENTRY_CREATE);

            while (running) {
                WatchKey key;
                try {
                    key = watchService.take(); // Blocks until an event occurs or interrupted
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.out.println("[Watcher] Watcher interrupted. Shutting down.");
                    return; // Exit the run method
                }

                // Process all events for the retrieved key
                for (WatchEvent<?> event : key.pollEvents()) {
                    WatchEvent.Kind<?> kind = event.kind();

                    if (kind == StandardWatchEventKinds.OVERFLOW) {
                        System.err.println("[Watcher] Event overflow detected. Some events might have been lost.");
                        continue;
                    }

                    // A new file/directory has been created
                    Path fileName = (Path) event.context();
                    Path childPath = watchDirectory.resolve(fileName); // Full path to the new item

                    // Check if it's a regular file and ends with .csv (case-insensitive)
                    if (Files.isRegularFile(childPath) && fileName.toString().toLowerCase().endsWith(".csv")) {
                        System.out.println(String.format("[Watcher] New CSV file detected: %s", fileName));
                        try {
                            // Give a small moment for the file to be fully written to disk
                            // This is a common workaround for race conditions on some OS/file systems
                            TimeUnit.MILLISECONDS.sleep(500);
                            List<CsvRecord> records = parser.parseFile(childPath);
                            aggregator.aggregate(records);
                            
                            // After successful processing, delete the file
                            Files.delete(childPath); 
                            System.out.println(String.format("[Watcher] Processed and deleted: %s", fileName));
                        } catch (IOException e) {
                            System.err.println(String.format("[Watcher] Error processing file %s: %s", fileName, e.getMessage()));
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            System.err.println("[Watcher] File processing interrupted during sleep.");
                        }
                    }
                }

                // Reset the key to receive further events for this directory
                boolean valid = key.reset();
                if (!valid) {
                    System.err.println("[Watcher] Watch key is no longer valid. Directory might be inaccessible. Shutting down.");
                    running = false; // Exit the loop
                }
            }
        } catch (IOException e) {
            System.err.println(String.format("[Watcher] Error setting up watch service for %s: %s", watchDirectory, e.getMessage()));
        }
    }

    /**
     * Stops the file watcher's execution loop.
     */
    public void stop() {
        running = false;
    }
}

// --- 7. Main Application ---

/**
 * Main application class to orchestrate the CSV file monitoring, parsing, aggregation, and reporting.
 * This is the entry point for the entire system.
 */
public class CsvMonitorApp {
    // The directory that will be monitored for new CSV files
    private static final Path WATCH_DIRECTORY = Paths.get("csv_data");
    // The interval at which summary reports will be generated (in minutes)
    private static final long REPORT_INTERVAL_MINUTES = 1; // Set to 60 for hourly, 1 for testing purposes

    public static void main(String[] args) {
        System.out.println("--- Starting CSV Monitoring Application ---");

        // 1. Ensure the watch directory exists. If not, create it.
        try {
            Files.createDirectories(WATCH_DIRECTORY);
            System.out.println(String.format("Watch directory '%s' ensured to exist.", WATCH_DIRECTORY.toAbsolutePath()));
        } catch (IOException e) {
            System.err.println(String.format("Failed to create watch directory %s: %s", WATCH_DIRECTORY.toAbsolutePath(), e.getMessage()));
            System.err.println("Exiting application due to critical error.");
            return; // Exit if directory cannot be created
        }

        // 2. Initialize all core components of the system
        InMemoryDatabase database = new InMemoryDatabase();
        CsvParser parser = new CsvParser();
        DataAggregator aggregator = new DataAggregator(database);
        ReportGenerator reportGenerator = new ReportGenerator(database);
        CsvFileWatcher fileWatcher = new CsvFileWatcher(WATCH_DIRECTORY, parser, aggregator);

        // 3. Setup and start the file watcher in a dedicated single thread.
        // This ensures file monitoring runs continuously without blocking the main thread.
        ExecutorService watcherExecutor = Executors.newSingleThreadExecutor();
        watcherExecutor.submit(fileWatcher);
        System.out.println("File watcher thread started.");

        // 4. Setup and start the report scheduler.
        // This scheduler will periodically execute the ReportGenerator.
        ScheduledExecutorService reportScheduler = Executors.newSingleThreadScheduledExecutor();
        reportScheduler.scheduleAtFixedRate(reportGenerator, 
                                            0, // Initial delay (run immediately)
                                            REPORT_INTERVAL_MINUTES, 
                                            TimeUnit.MINUTES);
        System.out.println(String.format("Report scheduler started, generating reports every %d minutes.", REPORT_INTERVAL_MINUTES));

        // 5. Add a shutdown hook to ensure graceful termination of all threads
        // when the application is stopped (e.g., Ctrl+C).
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n--- Shutting down CSV Monitoring Application ---");
            fileWatcher.stop(); // Signal the watcher to stop its loop

            // Shut down the executor services gracefully
            watcherExecutor.shutdown();
            reportScheduler.shutdown();

            try {
                // Wait for the watcher thread to terminate
                if (!watcherExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    System.err.println("Watcher thread did not terminate gracefully within 5 seconds.");
                    watcherExecutor.shutdownNow(); // Force shutdown if it doesn't stop
                }
                // Wait for the report scheduler to terminate
                if (!reportScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    System.err.println("Report scheduler did not terminate gracefully within 5 seconds.");
                    reportScheduler.shutdownNow(); // Force shutdown
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt(); // Restore the interrupted status
                System.err.println("Shutdown process interrupted.");
            }
            System.out.println("Application shut down successfully.");
        }));

        System.out.println("\nApplication is running. To test, create or copy .csv files into the 'csv_data' directory.");
        System.out.println(String.format("Reports will be generated on the console every %d minutes.", REPORT_INTERVAL_MINUTES));
        System.out.println("Press Ctrl+C to stop the application.");
    }
}