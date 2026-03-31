import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

// --- 1. Core Data Models ---

/**
 * Defines skills that agents can possess and tasks can require.
 */
enum Skill {
    PICK_AND_PLACE,
    NAVIGATE,
    CLEAN,
    INSPECT,
    ANALYZE_DATA,
    DECISION_MAKING // A skill typically associated with humans
}

/**
 * Represents a unit of work in the HRC system.
 */
class Task {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    enum Status {
        PENDING,
        ASSIGNED,
        IN_PROGRESS,
        COMPLETED,
        FAILED,
        NEEDS_HUMAN_INTERVENTION,
        HUMAN_REVIEWING,
        SOLUTION_PROPOSED,
        RETRYING
    }

    private final long id;
    private final String description;
    private final Set<Skill> requiredSkills;
    private volatile Status status; // volatile for thread visibility
    private String assignedAgentId;
    private String problemDescription; // Details if the task failed or needs intervention
    private LocalDateTime lastUpdate;

    public Task(String description, Set<Skill> requiredSkills) {
        this.id = ID_COUNTER.incrementAndGet();
        this.description = description;
        this.requiredSkills = Collections.unmodifiableSet(new HashSet<>(requiredSkills));
        this.status = Status.PENDING;
        this.lastUpdate = LocalDateTime.now();
    }

    // Getters
    public long getId() { return id; }
    public String getDescription() { return description; }
    public Set<Skill> getRequiredSkills() { return requiredSkills; }
    public Status getStatus() { return status; }
    public String getAssignedAgentId() { return assignedAgentId; }
    public String getProblemDescription() { return problemDescription; }
    public LocalDateTime getLastUpdate() { return lastUpdate; }

    // Setters (with update timestamp)
    public synchronized void setStatus(Status status) {
        this.status = status;
        this.lastUpdate = LocalDateTime.now();
    }

    public synchronized void setAssignedAgentId(String assignedAgentId) {
        this.assignedAgentId = assignedAgentId;
        this.lastUpdate = LocalDateTime.now();
    }

    public synchronized void setProblemDescription(String problemDescription) {
        this.problemDescription = problemDescription;
        this.lastUpdate = LocalDateTime.now();
    }

    @Override
    public String toString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss");
        return String.format("Task[ID:%d, Desc:'%s', Status:%s, Agent:%s, Skills:%s, LastUpdate:%s]",
                id, description, status, assignedAgentId != null ? assignedAgentId : "N/A",
                requiredSkills.stream().map(Enum::name).collect(Collectors.joining(",")),
                lastUpdate.format(formatter));
    }
}

/**
 * Generic message structure for inter-agent communication.
 */
class Message {
    enum MessageType {
        TASK_ASSIGNMENT,
        TASK_STATUS_UPDATE,
        PROBLEM_REPORT,
        PROBLEM_NOTIFICATION, // From engine to human
        SOLUTION_PROPOSAL,    // From human to engine/robot
        AGENT_STATUS_REQUEST,
        AGENT_STATUS_RESPONSE,
        ACKNOWLEDGE
    }

    private final String senderId;
    private final String receiverId;
    private final MessageType type;
    private final Map<String, Object> payload; // Flexible payload for various message types
    private final LocalDateTime timestamp;

    public Message(String senderId, String receiverId, MessageType type, Map<String, Object> payload) {
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.type = type;
        this.payload = payload != null ? Collections.unmodifiableMap(new HashMap<>(payload)) : Collections.emptyMap();
        this.timestamp = LocalDateTime.now();
    }

    // Getters
    public String getSenderId() { return senderId; }
    public String getReceiverId() { return receiverId; }
    public MessageType getType() { return type; }
    public Map<String, Object> getPayload() { return payload; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss");
        return String.format("Message[From:%s, To:%s, Type:%s, Payload:%s, Time:%s]",
                senderId, receiverId, type, payload, timestamp.format(formatter));
    }
}

// --- 2. Agents ---

/**
 * Interface for any agent (human or robot) in the system.
 */
interface Agent extends Runnable {
    String getId();
    String getName();
    Set<Skill> getSkills();
    void receiveMessage(Message message);
    void setMessageBroker(MessageBroker broker);
    void stopAgent();
    boolean isAvailable();
    void setAvailable(boolean available);
}

/**
 * Simulates a human operator in the HRC system.
 */
class HumanAgent implements Agent {
    private final String id;
    private final String name;
    private final Set<Skill> skills;
    private MessageBroker messageBroker;
    private final BlockingQueue<Message> inbox = new LinkedBlockingQueue<>();
    private volatile boolean running = true;
    private volatile boolean available = true;

    public HumanAgent(String id, String name, Set<Skill> skills) {
        this.id = id;
        this.name = name;
        this.skills = Collections.unmodifiableSet(new HashSet<>(skills));
    }

    @Override
    public String getId() { return id; }
    @Override
    public String getName() { return name; }
    @Override
    public Set<Skill> getSkills() { return skills; }
    @Override
    public void setMessageBroker(MessageBroker broker) { this.messageBroker = broker; }
    @Override
    public boolean isAvailable() { return available; }
    @Override
    public void setAvailable(boolean available) { this.available = available; }

    @Override
    public void receiveMessage(Message message) {
        System.out.println(String.format("[HumanAgent-%s] Received: %s", name, message));
        inbox.offer(message); // Add message to inbox
    }

    @Override
    public void run() {
        System.out.println(String.format("[HumanAgent-%s] Started.", name));
        while (running) {
            try {
                Message message = inbox.poll(500, TimeUnit.MILLISECONDS); // Wait for messages
                if (message != null) {
                    handleMessage(message);
                }
                // Simulate human's general availability check or other passive tasks
                TimeUnit.MILLISECONDS.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println(String.format("[HumanAgent-%s] Interrupted.", name));
                running = false;
            }
        }
        System.out.println(String.format("[HumanAgent-%s] Stopped.", name));
    }

    private void handleMessage(Message message) throws InterruptedException {
        switch (message.getType()) {
            case PROBLEM_NOTIFICATION:
                handleProblemNotification(message);
                break;
            case TASK_ASSIGNMENT:
                System.out.println(String.format("[HumanAgent-%s] Task assignment for human? This shouldn't happen normally.", name));
                break;
            // Other message types can be handled here
            default:
                System.out.println(String.format("[HumanAgent-%s] Unhandled message type: %s", name, message.getType()));
        }
    }

    private void handleProblemNotification(Message message) throws InterruptedException {
        setAvailable(false); // Human is busy reviewing a problem
        System.out.println(String.format("[HumanAgent-%s] Reviewing problem for Task ID: %s - %s",
                name, message.getPayload().get("taskId"), message.getPayload().get("problemDescription")));

        // Simulate human analysis and decision-making
        TimeUnit.SECONDS.sleep(new Random().nextInt(3) + 2); // 2-4 seconds to "think"

        String problem = (String) message.getPayload().get("problemDescription");
        String solution;
        if (problem.contains("stuck")) {
            solution = "Try to gently push past the obstacle. If still stuck, request manual intervention.";
        } else if (problem.contains("sensor")) {
            solution = "Recalibrate sensors and retry. If issue persists, escalate for maintenance.";
        } else {
            solution = "Attempt a soft reset and retry the last step.";
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("taskId", message.getPayload().get("taskId"));
        payload.put("solution", solution);
        payload.put("proposerId", id);

        Message solutionMessage = new Message(id, messageBroker.getCoordinationEngineId(), Message.MessageType.SOLUTION_PROPOSAL, payload);
        messageBroker.sendMessage(solutionMessage);
        System.out.println(String.format("[HumanAgent-%s] Proposed solution for Task ID: %s", name, message.getPayload().get("taskId")));
        setAvailable(true); // Human is available again
    }

    @Override
    public void stopAgent() {
        running = false;
    }
}

/**
 * Simulates a robot agent in the HRC system.
 */
class RobotAgent implements Agent {
    private final String id;
    private final String name;
    private final Set<Skill> skills;
    private MessageBroker messageBroker;
    private final BlockingQueue<Message> inbox = new LinkedBlockingQueue<>();
    private volatile boolean running = true;
    private volatile boolean available = true;
    private Task currentTask;

    public RobotAgent(String id, String name, Set<Skill> skills) {
        this.id = id;
        this.name = name;
        this.skills = Collections.unmodifiableSet(new HashSet<>(skills));
    }

    // Getters
    @Override
    public String getId() { return id; }
    @Override
    public String getName() { return name; }
    @Override
    public Set<Skill> getSkills() { return skills; }
    @Override
    public void setMessageBroker(MessageBroker broker) { this.messageBroker = broker; }
    @Override
    public boolean isAvailable() { return available && currentTask == null; }
    @Override
    public void setAvailable(boolean available) { this.available = available; } // Can be set to false if robot is charging/offline

    @Override
    public void receiveMessage(Message message) {
        System.out.println(String.format("[RobotAgent-%s] Received: %s", name, message));
        inbox.offer(message);
    }

    @Override
    public void run() {
        System.out.println(String.format("[RobotAgent-%s] Started.", name));
        while (running) {
            try {
                Message message = inbox.poll(500, TimeUnit.MILLISECONDS);
                if (message != null) {
                    handleMessage(message);
                }
                // If there's a current task, and it's not being actively processed (e.g., waiting for solution)
                if (currentTask != null && (currentTask.getStatus() == Task.Status.ASSIGNED || currentTask.getStatus() == Task.Status.RETRYING)) {
                    executeTask(currentTask);
                }
                TimeUnit.MILLISECONDS.sleep(50); // Small delay to prevent busy-waiting
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println(String.format("[RobotAgent-%s] Interrupted.", name));
                running = false;
            }
        }
        System.out.println(String.format("[RobotAgent-%s] Stopped.", name));
    }

    private void handleMessage(Message message) throws InterruptedException {
        switch (message.getType()) {
            case TASK_ASSIGNMENT:
                handleTaskAssignment(message);
                break;
            case SOLUTION_PROPOSAL:
                handleSolutionProposal(message);
                break;
            default:
                System.out.println(String.format("[RobotAgent-%s] Unhandled message type: %s", name, message.getType()));
        }
    }

    private void handleTaskAssignment(Message message) {
        Long taskId = (Long) message.getPayload().get("taskId");
        if (taskId != null) {
            // In a real system, the robot would fetch the full task details from the engine
            // For simulation, we assume the engine sends enough context or the robot already knows it
            currentTask = new Task("Assigned Task " + taskId, Collections.emptySet()); // Placeholder task object
            currentTask.setStatus(Task.Status.ASSIGNED);
            currentTask.setAssignedAgentId(id);

            Map<String, Object> payload = new HashMap<>();
            payload.put("taskId", taskId);
            payload.put("status", Task.Status.IN_PROGRESS.name());
            messageBroker.sendMessage(new Message(id, messageBroker.getCoordinationEngineId(), Message.MessageType.TASK_STATUS_UPDATE, payload));
            System.out.println(String.format("[RobotAgent-%s] Accepted and started Task ID: %d", name, taskId));
            setAvailable(false); // Robot is now busy
        }
    }

    private void handleSolutionProposal(Message message) {
        Long taskId = (Long) message.getPayload().get("taskId");
        String solution = (String) message.getPayload().get("solution");

        if (currentTask != null && currentTask.getId() == taskId) {
            System.out.println(String.format("[RobotAgent-%s] Received solution for Task ID: %d: '%s'. Retrying...", name, taskId, solution));
            currentTask.setStatus(Task.Status.RETRYING); // Mark task for retry
            currentTask.setProblemDescription(null); // Clear problem as we're attempting a solution
            // The `executeTask` loop will pick this up
        }
    }

    private void executeTask(Task task) throws InterruptedException {
        System.out.println(String.format("[RobotAgent-%s] Executing Task ID: %d (%s)", name, task.getId(), task.getDescription()));
        setAvailable(false); // Explicitly mark as busy

        Task.Status newStatus;
        String problem = null;

        try {
            // Simulate task execution with a chance of failure
            newStatus = SimulationEnvironment.simulateTaskExecution(task);
            if (newStatus == Task.Status.FAILED) {
                problem = SimulationEnvironment.generateRandomProblem();
                task.setProblemDescription(problem);
            }
        } catch (Exception e) {
            newStatus = Task.Status.FAILED;
            problem = e.getMessage();
            task.setProblemDescription(problem);
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("taskId", task.getId());
        payload.put("status", newStatus.name());
        if (problem != null) {
            payload.put("problemDescription", problem);
        }

        messageBroker.sendMessage(new Message(id, messageBroker.getCoordinationEngineId(), Message.MessageType.TASK_STATUS_UPDATE, payload));
        System.out.println(String.format("[RobotAgent-%s] Finished execution for Task ID: %d with status: %s", name, task.getId(), newStatus));

        if (newStatus == Task.Status.COMPLETED || newStatus == Task.Status.FAILED) {
            currentTask = null; // Task is no longer active for this robot
            setAvailable(true); // Robot is now available
        } else if (newStatus == Task.Status.NEEDS_HUMAN_INTERVENTION) {
            // Robot waits for human input, but is not "available" for new tasks
            System.out.println(String.format("[RobotAgent-%s] Waiting for human intervention for Task ID: %d", name, task.getId()));
        }
    }

    @Override
    public void stopAgent() {
        running = false;
    }
}

// --- 3. Communication ---

/**
 * Central message broker for all agents and the coordination engine.
 * Routes messages based on receiver ID.
 */
class MessageBroker {
    private final Map<String, BlockingQueue<Message>> agentInboxes = new ConcurrentHashMap<>();
    private final String coordinationEngineId; // Special ID for the engine
    private final CoordinationEngine coordinationEngine; // Direct reference for efficiency

    public MessageBroker(CoordinationEngine coordinationEngine) {
        this.coordinationEngine = coordinationEngine;
        this.coordinationEngineId = coordinationEngine.getId();
        // Register the coordination engine's inbox directly
        agentInboxes.put(coordinationEngineId, coordinationEngine.getInbox());
    }

    public void registerAgent(Agent agent) {
        agentInboxes.put(agent.getId(), new LinkedBlockingQueue<>());
        agent.setMessageBroker(this); // Inject broker into agent
        System.out.println(String.format("[MessageBroker] Registered agent: %s", agent.getId()));
    }

    public String getCoordinationEngineId() {
        return coordinationEngineId;
    }

    public void sendMessage(Message message) {
        BlockingQueue<Message> receiverInbox = agentInboxes.get(message.getReceiverId());
        if (receiverInbox != null) {
            receiverInbox.offer(message); // Non-blocking add
            System.out.println(String.format("[MessageBroker] Sent message from %s to %s (Type: %s)",
                    message.getSenderId(), message.getReceiverId(), message.getType()));
        } else {
            System.err.println(String.format("[MessageBroker] Error: Receiver %s not found for message: %s",
                    message.getReceiverId(), message));
        }
    }

    // This method is for agents to retrieve their own inboxes (if needed, though receiveMessage is preferred)
    public BlockingQueue<Message> getAgentInbox(String agentId) {
        return agentInboxes.get(agentId);
    }
}

// --- 4. Coordination ---

/**
 * The central coordination engine responsible for task assignment, status tracking,
 * and facilitating human-robot problem-solving.
 */
class CoordinationEngine implements Agent { // Implements Agent to receive messages
    private final String id = "CoordinationEngine";
    private final String name = "Coordination Engine";
    private final Set<Skill> skills = Collections.emptySet(); // Engine doesn't have operational skills
    private MessageBroker messageBroker;
    private final BlockingQueue<Message> inbox = new LinkedBlockingQueue<>();
    private volatile boolean running = true;
    private volatile boolean available = true; // Always available conceptually

    private final Map<Long, Task> activeTasks = new ConcurrentHashMap<>();
    private final Map<String, Agent> registeredAgents = new ConcurrentHashMap<>();

    public CoordinationEngine() {
        // The engine is a special agent, its inbox is directly managed by broker
    }

    @Override
    public String getId() { return id; }
    @Override
    public String getName() { return name; }
    @Override
    public Set<Skill> getSkills() { return skills; }
    @Override
    public void setMessageBroker(MessageBroker broker) { this.messageBroker = broker; }
    @Override
    public BlockingQueue<Message> getInbox() { return inbox; } // Expose inbox for MessageBroker
    @Override
    public boolean isAvailable() { return available; }
    @Override
    public void setAvailable(boolean available) { this.available = available; }


    public void registerAgent(Agent agent) {
        registeredAgents.put(agent.getId(), agent);
        messageBroker.registerAgent(agent);
        System.out.println(String.format("[CoordinationEngine] Registered agent: %s (%s)", agent.getName(), agent.getId()));
    }

    public void addTask(Task task) {
        activeTasks.put(task.getId(), task);
        System.out.println(String.format("[CoordinationEngine] New task added: %s", task));
        assignTask(task);
    }

    private void assignTask(Task task) {
        if (task.getStatus() != Task.Status.PENDING) {
            return; // Only assign pending tasks
        }

        // Find a suitable robot agent
        Optional<Agent> suitableRobot = registeredAgents.values().stream()
                .filter(agent -> agent instanceof RobotAgent) // Only consider robots for execution
                .filter(Agent::isAvailable) // Must be available
                .filter(agent -> agent.getSkills().containsAll(task.getRequiredSkills())) // Must have all required skills
                .findFirst(); // Pick the first one found (can be extended with more complex logic)

        if (suitableRobot.isPresent()) {
            Agent robot = suitableRobot.get();
            task.setStatus(Task.Status.ASSIGNED);
            task.setAssignedAgentId(robot.getId());
            System.out.println(String.format("[CoordinationEngine] Assigned %s to %s", task, robot.getName()));

            // Send task assignment message to the robot
            Map<String, Object> payload = new HashMap<>();
            payload.put("taskId", task.getId());
            payload.put("taskDescription", task.getDescription());
            payload.put("requiredSkills", task.getRequiredSkills().stream().map(Enum::name).collect(Collectors.toList()));
            messageBroker.sendMessage(new Message(id, robot.getId(), Message.MessageType.TASK_ASSIGNMENT, payload));
        } else {
            System.out.println(String.format("[CoordinationEngine] No suitable robot found for task: %s. Task remains PENDING.", task.getDescription()));
            // Potentially escalate to human or wait
        }
    }

    @Override
    public void run() {
        System.out.println(String.format("[CoordinationEngine] Started.", name));
        while (running) {
            try {
                Message message = inbox.poll(100, TimeUnit.MILLISECONDS); // Short poll interval
                if (message != null) {
                    handleMessage(message);
                }
                // Periodically check for pending tasks that might now be assignable
                activeTasks.values().stream()
                        .filter(t -> t.getStatus() == Task.Status.PENDING)
                        .forEach(this::assignTask);

                TimeUnit.MILLISECONDS.sleep(50); // Small delay
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println(String.format("[CoordinationEngine] Interrupted.", name));
                running = false;
            }
        }
        System.out.println(String.format("[CoordinationEngine] Stopped.", name));
    }

    private void handleMessage(Message message) {
        switch (message.getType()) {
            case TASK_STATUS_UPDATE:
                handleTaskStatusUpdate(message);
                break;
            case SOLUTION_PROPOSAL:
                handleSolutionProposal(message);
                break;
            // Handle other message types like agent status requests, etc.
            default:
                System.out.println(String.format("[CoordinationEngine] Unhandled message type: %s", message.getType()));
        }
    }

    private void handleTaskStatusUpdate(Message message) {
        Long taskId = (Long) message.getPayload().get("taskId");
        String statusStr = (String) message.getPayload().get("status");
        Task.Status newStatus = Task.Status.valueOf(statusStr);
        String problemDescription = (String) message.getPayload().get("problemDescription");

        Task task = activeTasks.get(taskId);
        if (task != null) {
            task.setStatus(newStatus);
            task.setProblemDescription(problemDescription);
            System.out.println(String.format("[CoordinationEngine] Task %d status updated to %s by %s. Problem: %s",
                    taskId, newStatus, message.getSenderId(), problemDescription != null ? problemDescription : "None"));

            if (newStatus == Task.Status.FAILED || newStatus == Task.Status.NEEDS_HUMAN_INTERVENTION) {
                // Trigger joint problem-solving: Notify human
                Optional<Agent> humanAgent = registeredAgents.values().stream()
                        .filter(agent -> agent instanceof HumanAgent)
                        .filter(Agent::isAvailable)
                        .findFirst();

                if (humanAgent.isPresent()) {
                    task.setStatus(Task.Status.HUMAN_REVIEWING); // Mark task as being reviewed
                    Map<String, Object> payload = new HashMap<>();
                    payload.put("taskId", taskId);
                    payload.put("problemDescription", problemDescription);
                    payload.put("robotId", message.getSenderId());
                    messageBroker.sendMessage(new Message(id, humanAgent.get().getId(), Message.MessageType.PROBLEM_NOTIFICATION, payload));
                    System.out.println(String.format("[CoordinationEngine] Notified human %s about problem for Task ID: %d", humanAgent.get().getName(), taskId));
                } else {
                    System.err.println(String.format("[CoordinationEngine] Task %d failed, but no human available to review!", taskId));
                    // Handle unresolvable failure
                }
            } else if (newStatus == Task.Status.COMPLETED) {
                activeTasks.remove(taskId); // Remove completed task
                System.out.println(String.format("[CoordinationEngine] Task ID: %d completed and removed.", taskId));
                // Try to assign new pending tasks
                activeTasks.values().stream()
                        .filter(t -> t.getStatus() == Task.Status.PENDING)
                        .findAny()
                        .ifPresent(this::assignTask);
            }
        }
    }

    private void handleSolutionProposal(Message message) {
        Long taskId = (Long) message.getPayload().get("taskId");
        String solution = (String) message.getPayload().get("solution");
        String proposerId = (String) message.getPayload().get("proposerId");

        Task task = activeTasks.get(taskId);
        if (task != null && task.getStatus() == Task.Status.HUMAN_REVIEWING) {
            System.out.println(String.format("[CoordinationEngine] Received solution proposal from %s for Task ID: %d: '%s'", proposerId, taskId, solution));
            task.setStatus(Task.Status.SOLUTION_PROPOSED);

            // Forward the solution to the assigned robot
            String assignedRobotId = task.getAssignedAgentId();
            if (assignedRobotId != null && registeredAgents.containsKey(assignedRobotId)) {
                Map<String, Object> payload = new HashMap<>();
                payload.put("taskId", taskId);
                payload.put("solution", solution);
                messageBroker.sendMessage(new Message(id, assignedRobotId, Message.MessageType.SOLUTION_PROPOSAL, payload));
                System.out.println(String.format("[CoordinationEngine] Forwarded solution to robot %s for Task ID: %d", assignedRobotId, taskId));
            } else {
                System.err.println(String.format("[CoordinationEngine] Cannot forward solution, robot %s not found or task %d not assigned.", assignedRobotId, taskId));
            }
        }
    }

    @Override
    public void stopAgent() {
        running = false;
    }

    public List<Task> getActiveTasks() {
        return new ArrayList<>(activeTasks.values());
    }
}

// --- 5. Simulation ---

/**
 * Utility class to simulate task execution and problem generation.
 */
class SimulationEnvironment {
    private static final Random random = new Random();
    private static final String[] PROBLEMS = {
            "Robot arm stuck on obstacle.",
            "Sensor reading out of range.",
            "Component misaligned during assembly.",
            "Navigation path blocked.",
            "Power fluctuation detected."
    };

    /**
     * Simulates the execution of a task by a robot.
     * Introduces delays and a chance of failure.
     * @param task The task being executed.
     * @return The resulting status of the task.
     * @throws InterruptedException if simulation is interrupted.
     */
    public static Task.Status simulateTaskExecution(Task task) throws InterruptedException {
        long executionTime = 1000 + random.nextInt(2000); // 1-3 seconds
        TimeUnit.MILLISECONDS.sleep(executionTime);

        double failureChance = 0.2; // 20% chance of failure
        if (task.getStatus() == Task.Status.RETRYING) {
            failureChance = 0.1; // Lower chance of failure on retry
        }

        if (random.nextDouble() < failureChance) {
            System.out.println(String.format("  [Sim] Task ID %d (%s) FAILED after %dms.", task.getId(), task.getDescription(), executionTime));
            return Task.Status.NEEDS_HUMAN_INTERVENTION; // Or FAILED, depending on severity
        } else {
            System.out.println(String.format("  [Sim] Task ID %d (%s) COMPLETED after %dms.", task.getId(), task.getDescription(), executionTime));
            return Task.Status.COMPLETED;
        }
    }

    public static String generateRandomProblem() {
        return PROBLEMS[random.nextInt(PROBLEMS.length)];
    }
}

// --- 6. Main Application ---

/**
 * Main application class to set up and run the HRC simulation.
 */
public class HRCPlatformApp {

    public static void main(String[] args) {
        System.out.println("--- Starting Human-Robot Collaboration Platform Simulation ---");

        // 1. Initialize Coordination Engine and Message Broker
        CoordinationEngine coordinationEngine = new CoordinationEngine();
        MessageBroker messageBroker = new MessageBroker(coordinationEngine);
        coordinationEngine.setMessageBroker(messageBroker); // Inject broker into engine

        // 2. Create Agents
        HumanAgent human1 = new HumanAgent("H1", "Alice", Set.of(Skill.DECISION_MAKING, Skill.ANALYZE_DATA));
        RobotAgent robot1 = new RobotAgent("R1", "RoboArm-001", Set.of(Skill.PICK_AND_PLACE, Skill.NAVIGATE));
        RobotAgent robot2 = new RobotAgent("R2", "MobileBot-002", Set.of(Skill.NAVIGATE, Skill.INSPECT, Skill.CLEAN));

        // 3. Register Agents with the Coordination Engine
        coordinationEngine.registerAgent(human1);
        coordinationEngine.registerAgent(robot1);
        coordinationEngine.registerAgent(robot2);

        // 4. Create an ExecutorService to run agents concurrently
        ExecutorService executorService = Executors.newCachedThreadPool();

        // 5. Submit Agents (and the Coordination Engine) to the executor
        executorService.submit(coordinationEngine);
        executorService.submit(human1);
        executorService.submit(robot1);
        executorService.submit(robot2);

        // 6. Add some initial tasks
        System.out.println("\n--- Adding Initial Tasks ---");
        coordinationEngine.addTask(new Task("Assemble widget A", Set.of(Skill.PICK_AND_PLACE)));
        coordinationEngine.addTask(new Task("Inspect area 3", Set.of(Skill.NAVIGATE, Skill.INSPECT)));
        coordinationEngine.addTask(new Task("Clean floor section B", Set.of(Skill.NAVIGATE, Skill.CLEAN)));
        coordinationEngine.addTask(new Task("Move heavy box", Set.of(Skill.PICK_AND_PLACE, Skill.NAVIGATE)));
        coordinationEngine.addTask(new Task("Analyze sensor data from machine X", Set.of(Skill.ANALYZE_DATA))); // This task will stay pending if no robot has ANALYZE_DATA

        // 7. Keep the main thread alive for a while to let the simulation run
        try {
            TimeUnit.SECONDS.sleep(30); // Run simulation for 30 seconds
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Simulation interrupted.");
        }

        // 8. Graceful shutdown
        System.out.println("\n--- Shutting down HRC Platform Simulation ---");
        human1.stopAgent();
        robot1.stopAgent();
        robot2.stopAgent();
        coordinationEngine.stopAgent();

        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                System.err.println("Agents did not terminate in time, forcing shutdown.");
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Shutdown process interrupted.");
            executorService.shutdownNow();
        }

        System.out.println("--- HRC Platform Simulation Finished ---");
        System.out.println("Final Active Tasks:");
        coordinationEngine.getActiveTasks().forEach(System.out::println);
    }
}