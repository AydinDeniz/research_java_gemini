<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <property name="LOG_PATH" value="./logs" />

    <appender name="ROLLING_FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>${LOG_PATH}/app-current.log</file>
        
        <!-- Rolling Policy: Rotate daily and keep 30 days of history -->
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>${LOG_PATH}/app-%d{yyyy-MM-dd}.log</fileNamePattern>
            <maxHistory>30</maxHistory>
            <totalSizeCap>1GB</totalSizeCap>
        </rollingPolicy>

        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>

    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss} %-5level - %msg%n</pattern>
        </encoder>
    </appender>

    <root level="INFO">
        <appender-ref ref="CONSOLE" />
        <appender-ref ref="ROLLING_FILE" />
    </root>
</configuration>
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
public class LogController {

    private static final Logger logger = LoggerFactory.getLogger(LogController.class);
    private final String logDirectory = "./logs";

    @GetMapping("/logs")
    public ResponseEntity<List<String>> getLogsByDate(@RequestParam("date") String date) {
        // 1. Validate the date format (expecting yyyy-MM-dd)
        try {
            LocalDate.parse(date);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(List.of("Invalid date format. Use yyyy-MM-dd."));
        }

        // 2. Construct the file path
        // Note: Today's logs are in 'app-current.log', older ones follow the pattern
        String fileName = date.equals(LocalDate.now().toString()) 
                          ? "app-current.log" 
                          : "app-" + date + ".log";
        
        Path path = Paths.get(logDirectory).resolve(fileName);

        // 3. Read and return the log lines
        if (!Files.exists(path)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                 .body(List.of("No logs found for the date: " + date));
        }

        try {
            List<String> logs = Files.readAllLines(path);
            return ResponseEntity.ok(logs);
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/trigger-event")
    public String simulateActivity(@RequestParam String type, @RequestParam String user) {
        switch (type.toLowerCase()) {
            case "interaction" -> logger.info("USER_INTERACTION: User '{}' clicked the 'Submit' button.", user);
            case "system" -> logger.info("SYSTEM_EVENT: Automated database cleanup started.");
            case "error" -> logger.error("CRITICAL_ERROR: Connection timeout for user '{}'.", user);
            default -> logger.warn("UNKNOWN_EVENT: Received unmapped event type from user '{}'.", user);
        }
        return "Event logged successfully.";
    }
}