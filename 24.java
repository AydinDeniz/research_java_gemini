import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;

// --- 1. Basic Data Structures ---

/**
 * Represents a 2D position (x, y).
 */
class Position {
    int x;
    int y;

    public Position(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Calculates the Euclidean distance to another position.
     */
    public double distanceTo(Position other) {
        return Math.sqrt(Math.pow(this.x - other.x, 2) + Math.pow(this.y - other.y, 2));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Position position = (Position) o;
        return x == position.x && y == position.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ")";
    }
}

/**
 * Represents an obstacle in the environment.
 */
class Obstacle {
    Position position;
    int radius; // For circular obstacles, or simplified as grid cells it occupies

    public Obstacle(Position position, int radius) {
        this.position = position;
        this.radius = radius;
    }

    /**
     * Checks if a given position is within the obstacle's area.
     */
    public boolean contains(Position p) {
        return position.distanceTo(p) <= radius;
    }

    @Override
    public String toString() {
        return "Obstacle at " + position + " (radius " + radius + ")";
    }
}

// --- 2. Environment ---

/**
 * Represents the 2D grid-based environment with obstacles and a target.
 */
class GridEnvironment {
    private final int width;
    private final int height;
    private final Set<Obstacle> obstacles;
    private Position target;

    public GridEnvironment(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new HashSet<>();
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Position getTarget() { return target; }
    public void setTarget(Position target) { this.target = target; }

    public void addObstacle(Obstacle obstacle) {
        this.obstacles.add(obstacle);
    }

    /**
     * Checks if a position is within the grid boundaries.
     */
    public boolean isWithinBounds(Position p) {
        return p.x >= 0 && p.x < width && p.y >= 0 && p.y < height;
    }

    /**
     * Checks if a position is occupied by any obstacle.
     */
    public boolean isOccupied(Position p) {
        for (Obstacle obs : obstacles) {
            if (obs.contains(p)) {
                return true;
            }
        }
        return false;
    }

    public Set<Obstacle> getObstacles() {
        return Collections.unmodifiableSet(obstacles);
    }

    /**
     * Prints a textual representation of the grid to the console.
     */
    public void printGrid(Drone drone) {
        System.out.println("\n--- Environment Grid ---");
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Position p = new Position(x, y);
                if (drone.getPosition().equals(p)) {
                    System.out.print(" D "); // Drone
                } else if (target != null && target.equals(p)) {
                    System.out.print(" T "); // Target
                } else if (isOccupied(p)) {
                    System.out.print(" X "); // Obstacle
                } else {
                    System.out.print(" . "); // Empty space
                }
            }
            System.out.println();
        }
        System.out.println("------------------------\n");
    }
}

// --- 3. Drone ---

/**
 * Represents the autonomous drone.
 */
class Drone {
    private Position position;
    private double speed; // Units per simulation step
    private double batteryLevel; // Percentage
    private Position currentTargetWaypoint; // The next point the drone is moving towards
    private List<Position> path; // The planned path (from path planner)
    private DroneStatus status;

    public enum DroneStatus {
        IDLE, FLYING, AVOIDING_OBSTACLE, LANDED, MISSION_COMPLETE
    }

    public Drone(Position startPosition, double speed, double initialBattery) {
        this.position = startPosition;
        this.speed = speed;
        this.batteryLevel = initialBattery;
        this.status = DroneStatus.IDLE;
        this.path = new ArrayList<>();
    }

    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }
    public double getSpeed() { return speed; }
    public double getBatteryLevel() { return batteryLevel; }
    public void setBatteryLevel(double batteryLevel) { this.batteryLevel = batteryLevel; }
    public DroneStatus getStatus() { return status; }
    public void setStatus(DroneStatus status) { this.status = status; }
    public List<Position> getPath() { return path; }
    public void setPath(List<Position> path) { this.path = path; }
    public Position getCurrentTargetWaypoint() { return currentTargetWaypoint; }
    public void setCurrentTargetWaypoint(Position currentTargetWaypoint) { this.currentTargetWaypoint = currentTargetWaypoint; }

    /**
     * Moves the drone towards its current target waypoint.
     * @param environment The environment to check boundaries.
     */
    public void move(GridEnvironment environment) {
        if (currentTargetWaypoint == null || status == DroneStatus.LANDED || status == DroneStatus.IDLE || status == DroneStatus.MISSION_COMPLETE) {
            return;
        }

        double dist = position.distanceTo(currentTargetWaypoint);

        if (dist <= speed) {
            // Reached or passed the waypoint
            position = currentTargetWaypoint;
            // If following a path, remove current waypoint and set next
            if (!path.isEmpty() && path.get(0).equals(currentTargetWaypoint)) {
                path.remove(0);
                if (!path.isEmpty()) {
                    currentTargetWaypoint = path.get(0);
                } else {
                    currentTargetWaypoint = null; // Path completed
                }
            } else {
                currentTargetWaypoint = null; // Direct movement (e.g., avoidance) completed
            }
        } else {
            // Move partially towards the waypoint
            double ratio = speed / dist;
            int newX = (int) Math.round(position.x + (currentTargetWaypoint.x - position.x) * ratio);
            int newY = (int) Math.round(position.y + (currentTargetWaypoint.y - position.y) * ratio);
            Position newPos = new Position(newX, newY);

            // Basic boundary check
            if (environment.isWithinBounds(newPos)) {
                position = newPos;
            } else {
                System.out.println("Drone hit boundary at " + newPos + ". Adjusting course.");
                // Simple boundary handling: stop at boundary
                if (newX < 0) newX = 0; else if (newX >= environment.getWidth()) newX = environment.getWidth() - 1;
                if (newY < 0) newY = 0; else if (newY >= environment.getHeight()) newY = environment.getHeight() - 1;
                position = new Position(newX, newY);
                currentTargetWaypoint = null; // Stop moving towards this waypoint
            }
        }
        updateBattery();
    }

    /**
     * Simulates battery drain.
     */
    private void updateBattery() {
        batteryLevel -= 0.1; // Simulate battery drain per step
        if (batteryLevel <= 0) {
            batteryLevel = 0;
            status = DroneStatus.LANDED;
            System.out.println("Battery critically low! Drone has landed.");
        }
    }

    public void takeOff() {
        if (status == DroneStatus.IDLE || status == DroneStatus.LANDED) {
            status = DroneStatus.FLYING;
            System.out.println("Drone taking off from " + position);
        }
    }

    public void land() {
        if (status != DroneStatus.LANDED) {
            status = DroneStatus.LANDED;
            System.out.println("Drone landing at " + position);
        }
    }
}

// --- 4. Sensors (Simulated) ---

/**
 * Simulates a GPS sensor providing current position.
 */
class GPSSensor {
    public Position getCurrentPosition(Drone drone) {
        return drone.getPosition();
    }
}

/**
 * Simulates an obstacle detection sensor (e.g., LiDAR/ultrasonic).
 */
class ObstacleSensor {
    private final GridEnvironment environment;
    private final int detectionRange; // How far the sensor can "see"

    public ObstacleSensor(GridEnvironment environment, int detectionRange) {
        this.environment = environment;
        this.detectionRange = detectionRange;
    }

    /**
     * Detects if there's an obstacle in the drone's immediate vicinity or along its planned path.
     * @param dronePosition The current position of the drone.
     * @param path The drone's planned path.
     * @return The first detected obstacle, or null if none within range.
     */
    public Obstacle detectObstacle(Position dronePosition, List<Position> path) {
        // Check immediate vicinity
        for (Obstacle obs : environment.getObstacles()) {
            if (dronePosition.distanceTo(obs.position) <= obs.radius + 1) { // +1 for immediate adjacent cells
                return obs;
            }
        }

        // Check along the planned path within detection range
        for (Position p : path) {
            if (dronePosition.distanceTo(p) > detectionRange) {
                // Optimization: stop checking if path segment is beyond detection range
                break;
            }
            for (Obstacle obs : environment.getObstacles()) {
                if (obs.contains(p)) {
                    return obs;
                }
            }
        }
        return null;
    }
}

// --- 5. Path Planning (Simplified A*) ---

/**
 * Node for A* pathfinding algorithm.
 */
class Node {
    Position position;
    double gCost; // Cost from start node to current node
    double hCost; // Heuristic cost from current node to end node
    Node parent;

    public Node(Position position) {
        this.position = position;
    }

    public double fCost() {
        return gCost + hCost;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Node node = (Node) o;
        return Objects.equals(position, node.position);
    }

    @Override
    public int hashCode() {
        return Objects.hash(position);
    }
}

/**
 * Implements a simplified A* pathfinding algorithm.
 */
class AStarPathPlanner {
    private final GridEnvironment environment;

    public AStarPathPlanner(GridEnvironment environment) {
        this.environment = environment;
    }

    /**
     * Finds a path from start to target using A* algorithm.
     * @param start The starting position.
     * @param target The target position.
     * @return A list of positions representing the path, or an empty list if no path is found.
     */
    public List<Position> planPath(Position start, Position target) {
        PriorityQueue<Node> openSet = new PriorityQueue<>(Comparator.comparingDouble(Node::fCost));
        Set<Node> closedSet = new HashSet<>();
        
        Node startNode = new Node(start);
        startNode.gCost = 0;
        startNode.hCost = start.distanceTo(target);
        openSet.add(startNode);

        while (!openSet.isEmpty()) {
            Node currentNode = openSet.poll();
            closedSet.add(currentNode);

            if (currentNode.position.equals(target)) {
                return reconstructPath(currentNode);
            }

            for (Node neighbor : getNeighbors(currentNode, target)) {
                if (closedSet.contains(neighbor) || environment.isOccupied(neighbor.position)) {
                    continue;
                }

                double newGCost = currentNode.gCost + currentNode.position.distanceTo(neighbor.position);
                if (newGCost < neighbor.gCost || !openSet.contains(neighbor)) {
                    neighbor.gCost = newGCost;
                    neighbor.hCost = neighbor.position.distanceTo(target);
                    neighbor.parent = currentNode;
                    if (!openSet.contains(neighbor)) {
                        openSet.add(neighbor);
                    }
                }
            }
        }
        return Collections.emptyList(); // No path found
    }

    /**
     * Gets valid neighboring nodes (8 directions) for A*.
     */
    private List<Node> getNeighbors(Node node, Position target) {
        List<Node> neighbors = new ArrayList<>();
        int[] dx = {-1, -1, -1, 0, 0, 1, 1, 1}; // 8 directions (including diagonals)
        int[] dy = {-1, 0, 1, -1, 1, -1, 0, 1};

        for (int i = 0; i < 8; i++) {
            Position neighborPos = new Position(node.position.x + dx[i], node.position.y + dy[i]);
            if (environment.isWithinBounds(neighborPos)) {
                neighbors.add(new Node(neighborPos));
            }
        }
        return neighbors;
    }

    /**
     * Reconstructs the path from the end node by following parent pointers.
     */
    private List<Position> reconstructPath(Node endNode) {
        List<Position> path = new ArrayList<>();
        Node currentNode = endNode;
        while (currentNode != null) {
            path.add(currentNode.position);
            currentNode = currentNode.parent;
        }
        Collections.reverse(path); // Path is built from end to start, so reverse it
        return path;
    }
}

// --- 6. Obstacle Avoidance ---

/**
 * Implements a simple reactive obstacle avoidance strategy.
 */
class ReactiveAvoidance {
    private final GridEnvironment environment;

    public ReactiveAvoidance(GridEnvironment environment) {
        this.environment = environment;
    }

    /**
     * Calculates a new temporary target waypoint to avoid the detected obstacle.
     * @param dronePosition The drone's current position.
     * @param obstacle The detected obstacle.
     * @param originalTarget The drone's original mission target.
     * @return A new temporary waypoint to move towards, or null if avoidance fails.
     */
    public Position avoid(Position dronePosition, Obstacle obstacle, Position originalTarget) {
        System.out.println("Obstacle detected at " + obstacle.position + ". Initiating avoidance maneuver.");

        // Simple strategy: try to move around the obstacle.
        // Find a clear adjacent cell to the drone that is further from the obstacle
        // and ideally closer to the original target.
        
        int[] dx = {-1, 0, 1, 0, -1, 1, -1, 1}; // Check all 8 directions
        int[] dy = {0, -1, 0, 1, -1, -1, 1, 1};

        Position bestAvoidancePoint = null;
        double bestScore = -Double.MAX_VALUE; // Maximize score

        for (int i = 0; i < dx.length; i++) {
            Position potentialAvoidPoint = new Position(dronePosition.x + dx[i], dronePosition.y + dy[i]);

            if (environment.isWithinBounds(potentialAvoidPoint) && !environment.isOccupied(potentialAvoidPoint)) {
                // Score based on:
                // 1. Distance to obstacle (further is better, so negative distance)
                // 2. Distance to original target (closer is better, so negative distance)
                double score = -potentialAvoidPoint.distanceTo(obstacle.position) - potentialAvoidPoint.distanceTo(originalTarget);

                if (score > bestScore) {
                    bestScore = score;
                    bestAvoidancePoint = potentialAvoidPoint;
                }
            }
        }

        if (bestAvoidancePoint != null) {
            System.out.println("Avoiding towards " + bestAvoidancePoint);
            return bestAvoidancePoint;
        } else {
            System.err.println("Could not find immediate clear path to avoid obstacle. Drone might be stuck.");
            return null; // Drone is stuck or needs more complex avoidance
        }
    }
}

// --- 7. Drone Control System ---

/**
 * The main control system for the autonomous drone simulation.
 */
class DroneControlSystem {
    private final Drone drone;
    private final GridEnvironment environment;
    private final GPSSensor gpsSensor;
    private final ObstacleSensor obstacleSensor;
    private final AStarPathPlanner pathPlanner;
    private final ReactiveAvoidance avoidanceSystem;

    private Position missionTarget;
    private List<Position> currentPath; // Path from path planner
    private Position avoidanceWaypoint; // Temporary waypoint during avoidance maneuver

    public DroneControlSystem(Drone drone, GridEnvironment environment) {
        this.drone = drone;
        this.environment = environment;
        this.gpsSensor = new GPSSensor();
        this.obstacleSensor = new ObstacleSensor(environment, 5); // Detection range of 5 units
        this.pathPlanner = new AStarPathPlanner(environment);
        this.avoidanceSystem = new ReactiveAvoidance(environment);
        this.currentPath = new ArrayList<>();
    }

    public void setMissionTarget(Position target) {
        this.missionTarget = target;
        environment.setTarget(target);
        System.out.println("Mission target set to: " + missionTarget);
    }

    /**
     * The main simulation loop for the drone.
     * @param simulationSteps The maximum number of steps to run the simulation.
     */
    public void startSimulation(int simulationSteps) {
        if (missionTarget == null) {
            System.out.println("No mission target set. Drone remains idle.");
            return;
        }

        drone.takeOff();

        for (int step = 0; step < simulationSteps && drone.getStatus() != Drone.DroneStatus.LANDED && drone.getStatus() != Drone.DroneStatus.MISSION_COMPLETE; step++) {
            System.out.println("\n--- Simulation Step " + (step + 1) + " ---");
            environment.printGrid(drone); // Visualize current state
            System.out.println("Drone Position: " + gpsSensor.getCurrentPosition(drone) +
                               ", Battery: " + String.format("%.1f", drone.getBatteryLevel()) + "%" +
                               ", Status: " + drone.getStatus());

            // 1. Sense: Detect Obstacles
            Obstacle detectedObstacle = obstacleSensor.detectObstacle(drone.getPosition(), currentPath);

            // 2. Plan/Decide: React to obstacles or follow path
            if (detectedObstacle != null) {
                drone.setStatus(Drone.DroneStatus.AVOIDING_OBSTACLE);
                avoidanceWaypoint = avoidanceSystem.avoid(drone.getPosition(), detectedObstacle, missionTarget);
                if (avoidanceWaypoint != null) {
                    drone.setCurrentTargetWaypoint(avoidanceWaypoint);
                    // Clear current path, re-plan after avoidance if needed
                    currentPath.clear();
                } else {
                    System.err.println("Avoidance failed. Drone cannot move.");
                    drone.land(); // Emergency landing
                    break;
                }
            } else {
                // If not avoiding, or avoidance is complete, plan/follow main path
                if (drone.getStatus() == Drone.DroneStatus.AVOIDING_OBSTACLE && drone.getPosition().equals(avoidanceWaypoint)) {
                    System.out.println("Avoidance waypoint reached. Resuming mission.");
                    drone.setStatus(Drone.DroneStatus.FLY_ING);
                    avoidanceWaypoint = null; // Clear avoidance waypoint
                    currentPath.clear(); // Force re-plan after avoidance
                }

                if (currentPath.isEmpty() || drone.getCurrentTargetWaypoint() == null || !currentPath.contains(drone.getCurrentTargetWaypoint())) {
                    System.out.println("Planning new path to " + missionTarget);
                    currentPath = pathPlanner.planPath(drone.getPosition(), missionTarget);
                    if (currentPath.isEmpty()) {
                        System.err.println("No path found to target! Drone stuck or target unreachable.");
                        drone.land();
                        break;
                    }
                    // Remove current position if it's the first element of the path
                    if (!currentPath.isEmpty() && currentPath.get(0).equals(drone.getPosition())) {
                        currentPath.remove(0);
                    }
                    if (!currentPath.isEmpty()) {
                        drone.setCurrentTargetWaypoint(currentPath.get(0));
                    }
                }
                if(drone.getStatus() != Drone.DroneStatus.FLYING) { // Ensure status is flying if not avoiding
                    drone.setStatus(Drone.DroneStatus.FLYING);
                }
            }

            // 3. Act: Move Drone
            drone.move(environment);

            // 4. Monitor: Check Mission Completion
            if (drone.getPosition().equals(missionTarget)) {
                drone.setStatus(Drone.DroneStatus.MISSION_COMPLETE);
                System.out.println("Drone reached target " + missionTarget + "! Mission complete.");
                drone.land();
                break;
            }

            try {
                TimeUnit.MILLISECONDS.sleep(500); // Simulate real-time delay
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("Simulation interrupted.");
            }
        }

        // Final state reporting
        if (drone.getStatus() != Drone.DroneStatus.LANDED && drone.getStatus() != Drone.DroneStatus.MISSION_COMPLETE) {
            System.out.println("\nSimulation ended after " + simulationSteps + " steps.");
            drone.land();
        }
        System.out.println("Final Drone Position: " + drone.getPosition() + ", Battery: " + String.format("%.1f", drone.getBatteryLevel()) + "%");
    }
}

// --- 8. Main Application ---

public class DroneSimulationApp {
    public static void main(String[] args) {
        // --- Setup Environment ---
        int width = 20;
        int height = 10;
        GridEnvironment environment = new GridEnvironment(width, height);

        // Add some random obstacles
        Random rand = new Random();
        for (int i = 0; i < 5; i++) { // Add 5 random obstacles
            Position obsPos = new Position(rand.nextInt(width), rand.nextInt(height));
            environment.addObstacle(new Obstacle(obsPos, 1)); // Radius 1 means it occupies 1 grid cell
        }
        
        // Ensure start and target positions are not on obstacles and are distinct
        Position startPos;
        do {
            startPos = new Position(rand.nextInt(width), rand.nextInt(height));
        } while (environment.isOccupied(startPos));

        Position targetPos;
        do {
            targetPos = new Position(rand.nextInt(width), rand.nextInt(height));
        } while (environment.isOccupied(targetPos) || targetPos.equals(startPos));


        // --- Setup Drone ---
        // Drone starts at 'startPos', moves 1 unit per step, with 100% initial battery
        Drone drone = new Drone(startPos, 1.0, 100.0); 

        // --- Setup Control System ---
        DroneControlSystem controlSystem = new DroneControlSystem(drone, environment);
        controlSystem.setMissionTarget(targetPos);

        // --- Start Simulation ---
        System.out.println("Starting Drone Simulation...");
        controlSystem.startSimulation(100); // Run for a maximum of 100 simulation steps
        System.out.println("Drone Simulation Finished.");
    }
}