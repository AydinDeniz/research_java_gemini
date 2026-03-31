import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/maintenance")
public class MaintenanceController {

    @PostMapping("/execute")
    public ResponseEntity<MaintenanceResponse> executeTask(@RequestBody MaintenanceRequest request) {
        String task = request.getTask();
        String output;
        boolean success = true;

        try {
            switch (task.toLowerCase()) {
                case "clearcache":
                    output = clearCache();
                    break;
                case "reindex":
                    output = reindexDatabase();
                    break;
                case "runcommand":
                    // For security, we only allow a specific command in this example
                    output = runSystemCommand("uptime"); 
                    break;
                default:
                    success = false;
                    output = "Unknown task: " + task;
            }
        } catch (Exception e) {
            success = false;
            output = "Error executing " + task + ": " + e.getMessage();
        }

        return ResponseEntity.ok(new MaintenanceResponse(task, success, output));
    }

    private String clearCache() {
        // Logic to clear application or Hibernate cache
        return "Application cache cleared. 150MB freed.";
    }

    private String reindexDatabase() {
        // Logic to trigger a search index rebuild
        return "Search index re-indexing started. Estimated time: 2 minutes.";
    }

    private String runSystemCommand(String command) throws Exception {
        // Using ProcessBuilder for better control over the environment
        ProcessBuilder processBuilder = new ProcessBuilder();
        
        // On Windows: "cmd.exe", "/c", command
        // On Linux/Unix: "sh", "-c", command
        processBuilder.command("sh", "-c", command);

        Process process = processBuilder.start();
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String result = reader.lines().collect(Collectors.joining("\n"));
            int exitCode = process.waitFor();
            return "Exit Code: " + exitCode + "\nOutput:\n" + result;
        }
    }
}

// --- Data Transfer Objects (DTOs) ---

class MaintenanceRequest {
    private String task;

    public String getTask() { return task; }
    public void setTask(String task) { this.task = task; }
}

class MaintenanceResponse {
    private String task;
    private boolean success;
    private String output;

    public MaintenanceResponse(String task, boolean success, String output) {
        this.task = task;
        this.success = success;
        this.output = output;
    }

    // Getters
    public String getTask() { return task; }
    public boolean isSuccess() { return success; }
    public String getOutput() { return output; }
}