package com.siemens.gpt.taskscheduler;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

// --- TaskConfig.java ---
/**
 * Represents the configuration for a single scheduled task, loaded from JSON.
 */
class TaskConfig {
    private String name;
    private String command; // Placeholder for command to execute
    private long initialDelay;
    private long period;
    private TimeUnit timeUnit;

    @JsonCreator
    public TaskConfig(
            @JsonProperty(value = "name", required = true) String name,
            @JsonProperty(value = "command", required = true) String command,
            @JsonProperty(value = "initialDelay", defaultValue = "0") long initialDelay,
            @JsonProperty(value = "period", required = true) long period,
            @JsonProperty(value = "timeUnit", defaultValue = "SECONDS") String timeUnit) {
        this.name = name;
        this.command = command;
        this.initialDelay = initialDelay;
        this.period = period;
        try {
            this.timeUnit = TimeUnit.valueOf(timeUnit.toUpperCase());
        } catch (IllegalArgumentException e) {
            System.err.println("Invalid TimeUnit specified for task " + name + ": " + timeUnit + ". Defaulting to SECONDS.");
            this.timeUnit = TimeUnit.SECONDS;
        }
    }

    // Getters
    public String getName() { return name; }
    public String getCommand() { return command; }
    public long getInitialDelay() { return initialDelay; }
    public long getPeriod() { return period; }
    public TimeUnit getTimeUnit() { return timeUnit; }

    @Override
    public String toString() {
        return "TaskConfig{" +
               "name='" + name + '\'' +
               ", command='" + command + '\'' +
               ", initialDelay=" + initialDelay +
               ", period=" + period +
               ", timeUnit=" + timeUnit +
               '}';
    }
}

// --- ConfigurableTask.java ---
/**
 * A Runnable task that simulates work and logs its execution status.
 * It uses a TaskConfig to get its name and simulated command.
 */
class ConfigurableTask implements Runnable {
    private final TaskConfig config;
    private final Logger logger;
    private final Random random = new Random();

    public ConfigurableTask(TaskConfig config, Logger logger) {
        this.config = config;
        this.logger = logger;
    }

    @Override
    public void run() {
        String taskName = config.getName();
        logger.info(String.format("Task '%s' started. (Command: %s)", taskName, config.getCommand()));
        try {
            // Simulate work being done by the command
            // In a real scenario, you might execute a shell command, call a service, etc.
            long workDuration = 1000 + random.nextInt(2000); // Simulate 1-3 seconds of work
            Thread.sleep(workDuration);

            // Simulate occasional failures
            if (random.nextDouble() < 0.1) { // 10% chance of failure
                throw new RuntimeException("Simulated failure during task execution.");
            }

            logger.info(String.format("Task '%s' completed successfully in %d ms.", taskName, workDuration));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warning(String.format("Task '%s' was interrupted: %s", taskName, e.getMessage()));
        } catch (Exception e) {
            logger.severe(String.format("Task '%s' failed: %s", taskName, e.getMessage()));
        }
    }
}

// --- JsonConfigLoader.java ---
/**
 * Utility class to load a list of TaskConfig objects from a JSON file.
 * Uses Jackson for JSON deserialization.
 */
class JsonConfigLoader {
    private static final Logger LOGGER = Logger.getLogger(JsonConfigLoader.class.getName());
    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Loads task configurations from the specified JSON file path.
     * @param filePath The path to the JSON configuration file.
     * @return A list of TaskConfig objects, or an empty list if an error occurs.
     */
    public static List<TaskConfig> loadTasks(String filePath) {
        File configFile = new File(filePath);
        if (!configFile.exists()) {
            LOGGER.severe("Configuration file not found: " + filePath);
            return Collections.emptyList();
        }

        try {
            return objectMapper.readValue(configFile, new TypeReference<List<TaskConfig>>() {});
        } catch (IOException e) {
            LOGGER.severe("Error reading or parsing JSON configuration file " + filePath + ": " + e.getMessage());
            return Collections.emptyList();
        }
    }
}

// --- TaskSchedulerApp.java (Main Application) ---
/**
 * Main application class for the Task Scheduler.
 * It reads task configurations from a JSON file, schedules them using
 * ScheduledExecutorService, and logs execution results to rotating log files.
 */
public class TaskSchedulerApp {

    private static final String CONFIG_FILE_PATH = "tasks.json";
    private static final String LOG_FILE_PATTERN = "task_scheduler_%g.log"; // %g is for generation number (rotation)
    private static final int LOG_FILE_LIMIT_BYTES = 1 * 1024 * 1024; // 1 MB per log file
    private static final int LOG_FILE_COUNT = 5; // Keep 5 rotated log files

    private static final Logger APP_LOGGER = Logger.getLogger(TaskSchedulerApp.class.getName());

    private ScheduledExecutorService scheduler;

    public static void main(String[] args) {
        TaskSchedulerApp app = new TaskSchedulerApp();
        app.start();
    }

    /**
     * Initializes logging, loads tasks, schedules them, and sets up a shutdown hook.
     */
    public void start() {
        setupLogging();
        APP_LOGGER.info("Task Scheduler Application starting...");

        List<TaskConfig> tasks = JsonConfigLoader.loadTasks(CONFIG_FILE_PATH);

        if (tasks.isEmpty()) {
            APP_LOGGER.severe("No tasks loaded from " + CONFIG_FILE_PATH + ". Exiting.");
            return;
        }

        // Create a scheduled thread pool with enough threads for all tasks + some buffer
        scheduler = Executors.newScheduledThreadPool(tasks.size() + 2);
        APP_LOGGER.info(String.format("Initialized ScheduledExecutorService with %d threads.", tasks.size() + 2));

        for (TaskConfig config : tasks) {
            APP_LOGGER.info("Scheduling task: " + config.getName());
            scheduler.scheduleAtFixedRate(
                    new ConfigurableTask(config, APP_LOGGER),
                    config.getInitialDelay(),
                    config.getPeriod(),
                    config.getTimeUnit()
            );
        }

        // Add a shutdown hook for graceful termination
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));

        APP_LOGGER.info("All tasks scheduled. Application is running. Press Ctrl+C to stop.");
    }

    /**
     * Configures Java's built-in logging to use a rotating FileHandler and a ConsoleHandler.
     */
    private void setupLogging() {
        // Remove default console handler to avoid duplicate output if root logger has one
        Logger rootLogger = Logger.getLogger("");
        for (java.util.logging.Handler handler : rootLogger.getHandlers()) {
            rootLogger.removeHandler(handler);
        }

        try {
            // Configure FileHandler for rotating logs
            FileHandler fileHandler = new FileHandler(LOG_FILE_PATTERN, LOG_FILE_LIMIT_BYTES, LOG_FILE_COUNT, true);
            fileHandler.setFormatter(new SimpleFormatter()); // SimpleFormatter provides basic, readable output
            APP_LOGGER.addHandler(fileHandler);
            APP_LOGGER.setLevel(Level.INFO); // Set logging level for our application logger

            // Also add a console handler for immediate feedback
            java.util.logging.ConsoleHandler consoleHandler = new java.util.logging.ConsoleHandler();
            consoleHandler.setFormatter(new SimpleFormatter());
            APP_LOGGER.addHandler(consoleHandler);
            APP_LOGGER.setUseParentHandlers(false); // Prevent logs from going to root logger's handlers (if any remain)

            APP_LOGGER.info("Logging configured to " + LOG_FILE_PATTERN + " with rotation.");
        } catch (IOException e) {
            System.err.println("Error setting up logging: " + e.getMessage());
            // Fallback to console logging if file logging fails
            APP_LOGGER.setLevel(Level.INFO);
        }
    }

    /**
     * Shuts down the ScheduledExecutorService gracefully.
     */
    public void shutdown() {
        APP_LOGGER.info("Shutting down Task Scheduler Application...");
        if (scheduler != null) {
            scheduler.shutdown(); // Disable new tasks from being submitted
            try {
                // Wait a while for existing tasks to terminate
                if (!scheduler.awaitTermination(30, TimeUnit.SECONDS)) {
                    APP_LOGGER.warning("Scheduler did not terminate in time, forcing shutdown.");
                    scheduler.shutdownNow(); // Cancel currently executing tasks
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                APP_LOGGER.severe("Shutdown interrupted: " + e.getMessage());
                scheduler.shutdownNow();
            }
        }
        APP_LOGGER.info("Task Scheduler Application shut down successfully.");
    }
}