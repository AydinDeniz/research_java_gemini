import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/proposals")
public class ProjectProposalController {

    @PostMapping("/calculate")
    public ResponseEntity<ProjectResponse> calculateProjectBudget(@RequestBody ProjectRequest request) {
        
        // 1. Perform Business Logic Calculations
        List<TaskBreakdown> breakdown = request.getTasks().stream().map(task -> {
            double hourlyRate = getRateForRole(task.getRole());
            double taskCost = task.getHours() * hourlyRate;
            return new TaskBreakdown(task.getDescription(), task.getRole(), taskCost);
        }).collect(Collectors.toList());

        double subtotal = breakdown.stream().mapToDouble(TaskBreakdown::getCost).sum();
        double taxRate = 0.15; // 15% Siemens internal service tax
        double taxAmount = subtotal * taxRate;
        double grandTotal = subtotal + taxAmount;

        // 2. Construct and return the structured response
        ProjectResponse response = new ProjectResponse(
            request.getProjectName(),
            breakdown,
            subtotal,
            taxAmount,
            grandTotal
        );

        return ResponseEntity.ok(response);
    }

    private double getRateForRole(String role) {
        return switch (role.toLowerCase()) {
            case "developer" -> 120.0;
            case "designer" -> 100.0;
            case "manager" -> 150.0;
            default -> 80.0;
        };
    }
}

// --- Data Models (Nested DTOs) ---

class ProjectRequest {
    private String projectName;
    private List<TaskRequest> tasks;

    // Getters and Setters
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public List<TaskRequest> getTasks() { return tasks; }
    public void setTasks(List<TaskRequest> tasks) { this.tasks = tasks; }
}

class TaskRequest {
    private String description;
    private String role;
    private double hours;

    // Getters and Setters
    public String getDescription() { return description; }
    public String getRole() { return role; }
    public double getHours() { return hours; }
}

class ProjectResponse {
    private String projectName;
    private List<TaskBreakdown> taskBreakdown;
    private double subtotal;
    private double taxAmount;
    private double grandTotal;

    public ProjectResponse(String name, List<TaskBreakdown> breakdown, double sub, double tax, double total) {
        this.projectName = name;
        this.taskBreakdown = breakdown;
        this.subtotal = sub;
        this.taxAmount = tax;
        this.grandTotal = total;
    }

    // Getters
    public String getProjectName() { return projectName; }
    public List<TaskBreakdown> getTaskBreakdown() { return taskBreakdown; }
    public double getSubtotal() { return subtotal; }
    public double getTaxAmount() { return taxAmount; }
    public double getGrandTotal() { return grandTotal; }
}

class TaskBreakdown {
    private String description;
    private String role;
    private double cost;

    public TaskBreakdown(String desc, String role, double cost) {
        this.description = desc;
        this.role = role;
        this.cost = cost;
    }

    // Getters
    public String getDescription() { return description; }
    public String getRole() { return role; }
    public double getCost() { return cost; }
}