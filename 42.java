import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

// --- 1. Utility Classes ---

/**
 * Represents a 2D vector for position, velocity, or direction.
 */
class Vector2D {
    public double x;
    public double y;

    public Vector2D(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public Vector2D add(Vector2D other) {
        return new Vector2D(this.x + other.x, this.y + other.y);
    }

    public Vector2D subtract(Vector2D other) {
        return new Vector2D(this.x - other.x, this.y - other.y);
    }

    public Vector2D multiply(double scalar) {
        return new Vector2D(this.x * scalar, this.y * scalar);
    }

    public double magnitude() {
        return Math.sqrt(x * x + y * y);
    }

    public Vector2D normalize() {
        double mag = magnitude();
        return mag > 0 ? new Vector2D(x / mag, y / mag) : new Vector2D(0, 0);
    }

    public double distanceTo(Vector2D other) {
        return this.subtract(other).magnitude();
    }

    @Override
    public String toString() {
        return String.format("(%.1f, %.1f)", x, y);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Vector2D vector2D = (Vector2D) o;
        return Double.compare(vector2D.x, x) == 0 && Double.compare(vector2D.y, y) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }
}

/**
 * Represents the width and length of an object.
 */
class Dimensions {
    public double width;
    public double length;

    public Dimensions(double width, double length) {
        this.width = width;
        this.length = length;
    }

    @Override
    public String toString() {
        return String.format("W:%.1f, L:%.1f", width, length);
    }
}

// --- 2. World Objects ---

/**
 * Interface for any object that exists in the simulation world.
 */
interface WorldObject {
    String getId();
    Vector2D getPosition();
    Dimensions getDimensions();
    // A simple way to check if two rectangular objects are overlapping
    default boolean intersects(WorldObject other) {
        Vector2D p1 = this.getPosition();
        Dimensions d1 = this.getDimensions();
        Vector2D p2 = other.getPosition();
        Dimensions d2 = other.getDimensions();

        double x1_min = p1.x - d1.width / 2;
        double x1_max = p1.x + d1.width / 2;
        double y1_min = p1.y - d1.length / 2;
        double y1_max = p1.y + d1.length / 2;

        double x2_min = p2.x - d2.width / 2;
        double x2_max = p2.x + d2.width / 2;
        double y2_min = p2.y - d2.length / 2;
        double y2_max = p2.y + d2.length / 2;

        return x1_max > x2_min && x1_min < x2_max && y1_max > y2_min && y1_min < y2_max;
    }
}

/**
 * Represents a static obstacle in the environment.
 */
class Obstacle implements WorldObject {
    private String id;
    private Vector2D position;
    private Dimensions dimensions;

    public Obstacle(String id, Vector2D position, Dimensions dimensions) {
        this.id = id;
        this.position = position;
        this.dimensions = dimensions;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    @Override
    public Dimensions getDimensions() { return dimensions; }

    @Override
    public String toString() {
        return String.format("Obstacle %s at %s (%s)", id, position, dimensions);
    }
}

/**
 * Represents a traffic light.
 */
class TrafficLight implements WorldObject {
    enum State { RED, YELLOW, GREEN }
    private String id;
    private Vector2D position;
    private State state;
    private long lastStateChangeTime; // Simulation time when state last changed
    private long redDurationMs;
    private long yellowDurationMs;
    private long greenDurationMs;

    public TrafficLight(String id, Vector2D position, State initialState, long redDurationMs, long yellowDurationMs, long greenDurationMs) {
        this.id = id;
        this.position = position;
        this.state = initialState;
        this.lastStateChangeTime = 0; // Will be set by environment
        this.redDurationMs = redDurationMs;
        this.yellowDurationMs = yellowDurationMs;
        this.greenDurationMs = greenDurationMs;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    @Override
    public Dimensions getDimensions() { return new Dimensions(1, 1); } // Traffic lights are points for simplicity

    public State getState() { return state; }
    public void setState(State state) { this.state = state; }

    public void update(long currentTimeMs) {
        if (lastStateChangeTime == 0) { // First update
            lastStateChangeTime = currentTimeMs;
            return;
        }

        long elapsed = currentTimeMs - lastStateChangeTime;
        switch (state) {
            case RED:
                if (elapsed >= redDurationMs) {
                    state = State.GREEN;
                    lastStateChangeTime = currentTimeMs;
                }
                break;
            case GREEN:
                if (elapsed >= greenDurationMs) {
                    state = State.YELLOW;
                    lastStateChangeTime = currentTimeMs;
                }
                break;
            case YELLOW:
                if (elapsed >= yellowDurationMs) {
                    state = State.RED;
                    lastStateChangeTime = currentTimeMs;
                }
                break;
        }
    }

    @Override
    public String toString() {
        return String.format("TrafficLight %s at %s: %s", id, position, state);
    }
}

// --- 3. Road Network ---

/**
 * Represents a segment of a road or a lane.
 */
class Lane {
    private String id;
    private Vector2D start;
    private Vector2D end;
    private double width;
    private double speedLimit; // in m/s

    public Lane(String id, Vector2D start, Vector2D end, double width, double speedLimit) {
        this.id = id;
        this.start = start;
        this.end = end;
        this.width = width;
        this.speedLimit = speedLimit;
    }

    public String getId() { return id; }
    public Vector2D getStart() { return start; }
    public Vector2D getEnd() { return end; }
    public double getWidth() { return width; }
    public double getSpeedLimit() { return speedLimit; }

    /**
     * Checks if a point is within this lane. Simplified for straight lanes.
     */
    public boolean contains(Vector2D point) {
        // This is a very simplified check for horizontal/vertical lanes.
        // For arbitrary angles, more complex geometry (dot products, cross products) is needed.
        if (start.x == end.x) { // Vertical lane
            return point.x >= (start.x - width / 2) && point.x <= (start.x + width / 2) &&
                   ((point.y >= start.y && point.y <= end.y) || (point.y >= end.y && point.y <= start.y));
        } else if (start.y == end.y) { // Horizontal lane
            return point.y >= (start.y - width / 2) && point.y <= (start.y + width / 2) &&
                   ((point.x >= start.x && point.x <= end.x) || (point.x >= end.x && point.x <= start.x));
        }
        // For diagonal lanes, this is a placeholder. A real system would use line-segment-to-point distance.
        return point.distanceTo(start) < width || point.distanceTo(end) < width;
    }

    public Vector2D getDirection() {
        return end.subtract(start).normalize();
    }

    @Override
    public String toString() {
        return String.format("Lane %s: %s to %s (Limit: %.1fm/s)", id, start, end, speedLimit);
    }
}

/**
 * Manages all lanes and road segments in the environment.
 */
class RoadNetwork {
    private Map<String, Lane> lanes;

    public RoadNetwork() {
        this.lanes = new HashMap<>();
    }

    public void addLane(Lane lane) {
        lanes.put(lane.getId(), lane);
    }

    public Collection<Lane> getLanes() {
        return lanes.values();
    }

    public Optional<Lane> getLaneAt(Vector2D position) {
        return lanes.values().stream()
                .filter(lane -> lane.contains(position))
                .findFirst();
    }

    public Optional<Double> getSpeedLimitAt(Vector2D position) {
        return getLaneAt(position).map(Lane::getSpeedLimit);
    }

    @Override
    public String toString() {
        return "Road Network with " + lanes.size() + " lanes.";
    }
}

// --- 4. Vehicle Core ---

/**
 * Base class for all vehicles in the simulation.
 */
class Vehicle implements WorldObject {
    protected String id;
    protected Vector2D position; // Center of the vehicle
    protected double speed;      // Current speed in m/s
    protected double acceleration; // Current acceleration in m/s^2
    protected double heading;    // Angle in radians, 0 is +X axis (East)
    protected Dimensions dimensions;

    public Vehicle(String id, Vector2D position, double speed, double heading, Dimensions dimensions) {
        this.id = id;
        this.position = position;
        this.speed = speed;
        this.acceleration = 0;
        this.heading = heading;
        this.dimensions = dimensions;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    @Override
    public Dimensions getDimensions() { return dimensions; }

    public double getSpeed() { return speed; }
    public double getAcceleration() { return acceleration; }
    public double getHeading() { return heading; }

    public void setSpeed(double speed) { this.speed = speed; }
    public void setAcceleration(double acceleration) { this.acceleration = acceleration; }
    public void setHeading(double heading) { this.heading = heading; }

    /**
     * Updates the vehicle's position and speed based on current acceleration and heading.
     * @param deltaTime The time step in seconds.
     */
    public void update(double deltaTime) {
        // Update speed
        speed += acceleration * deltaTime;
        if (speed < 0) speed = 0; // Cannot go backward

        // Update position based on speed and heading
        double dx = speed * Math.cos(heading) * deltaTime;
        double dy = speed * Math.sin(heading) * deltaTime;
        position = position.add(new Vector2D(dx, dy));
    }

    @Override
    public String toString() {
        return String.format("Vehicle %s at %s, Speed: %.1fm/s, Heading: %.1f°",
                id, position, speed, Math.toDegrees(heading));
    }
}

/**
 * Represents a non-autonomous vehicle with simple follow-the-leader behavior.
 */
class TrafficVehicle extends Vehicle {
    private Random random = new Random();
    private double desiredSpeed;
    private double maxAcceleration = 2.0; // m/s^2
    private double maxDeceleration = -4.0; // m/s^2

    public TrafficVehicle(String id, Vector2D position, double speed, double heading, Dimensions dimensions, double desiredSpeed) {
        super(id, position, speed, heading, dimensions);
        this.desiredSpeed = desiredSpeed;
    }

    public void behave(Environment environment, double deltaTime) {
        // Simple behavior: try to maintain desired speed, slow down for vehicles ahead
        setAcceleration(0); // Reset acceleration

        // Check for vehicles directly ahead
        Optional<WorldObject> objectAhead = environment.getObjectsInFront(this, 30.0, 0.5); // 30m range, 0.5 radians (28 deg) FOV
        if (objectAhead.isPresent()) {
            WorldObject ahead = objectAhead.get();
            double distance = this.getPosition().distanceTo(ahead.getPosition());
            if (distance < 10.0) { // Too close, brake hard
                setAcceleration(maxDeceleration);
            } else if (distance < 20.0) { // Getting close, gently brake
                setAcceleration(maxDeceleration / 2);
            } else { // Maintain speed
                setAcceleration((desiredSpeed - getSpeed()) * 0.5); // Accelerate towards desired speed
            }
        } else {
            // No vehicle ahead, accelerate towards desired speed
            setAcceleration((desiredSpeed - getSpeed()) * 0.5);
        }

        // Clamp acceleration
        setAcceleration(Math.max(maxDeceleration, Math.min(maxAcceleration, getAcceleration())));

        // Simple lane following (adjust heading slightly to stay centered)
        Optional<Lane> currentLane = environment.getRoadNetwork().getLaneAt(getPosition());
        if (currentLane.isPresent()) {
            Vector2D laneDirection = currentLane.get().getDirection();
            double targetHeading = Math.atan2(laneDirection.y, laneDirection.x);
            // Simple proportional control for heading
            double headingDifference = targetHeading - getHeading();
            if (headingDifference > Math.PI) headingDifference -= 2 * Math.PI;
            if (headingDifference < -Math.PI) headingDifference += 2 * Math.PI;
            setHeading(getHeading() + headingDifference * 0.1); // Adjust heading slowly
        }

        update(deltaTime);
    }
}

// --- 5. Autonomous Driving Algorithm Interface ---

/**
 * Data collected by all sensors, passed to the autonomous driving algorithm.
 */
class SensorData {
    public List<WorldObject> detectedObjects; // From Lidar, etc.
    public List<TrafficLight> detectedTrafficLights; // From Camera
    public Optional<Lane> currentLane; // From Camera/GPS
    public Optional<Double> speedLimit; // From Camera/Map data

    public SensorData() {
        this.detectedObjects = new ArrayList<>();
        this.detectedTrafficLights = new ArrayList<>();
        this.currentLane = Optional.empty();
        this.speedLimit = Optional.empty();
    }

    @Override
    public String toString() {
        return String.format("SensorData: %d objects, %d lights, Lane: %s, Limit: %s",
                detectedObjects.size(), detectedTrafficLights.size(),
                currentLane.map(Lane::getId).orElse("N/A"),
                speedLimit.map(s -> s + "m/s").orElse("N/A"));
    }
}

/**
 * The decision made by the autonomous driving algorithm.
 * This is what the algorithm outputs to the vehicle's control system.
 */
class Decision {
    public double targetAcceleration; // m/s^2
    public double targetSteeringAngle; // Radians, relative to current heading

    public Decision(double targetAcceleration, double targetSteeringAngle) {
        this.targetAcceleration = targetAcceleration;
        this.targetSteeringAngle = targetSteeringAngle;
    }

    @Override
    public String toString() {
        return String.format("Decision: Accel=%.1f, Steer=%.1f°", targetAcceleration, Math.toDegrees(targetSteeringAngle));
    }
}

/**
 * Interface for autonomous driving algorithms.
 * Developers will implement this to define their vehicle's behavior.
 */
interface AutonomousDrivingAlgorithm {
    /**
     * Makes a decision based on sensor data and current vehicle state.
     * @param sensorData Processed data from all sensors.
     * @param selfVehicle The autonomous vehicle itself (for its current state).
     * @param environment The full environment (for broader context if needed, though sensors should provide enough).
     * @param deltaTime The time step for this decision.
     * @return The decision for the vehicle's next action.
     */
    Decision makeDecision(SensorData sensorData, AutonomousVehicle selfVehicle, Environment environment, double deltaTime);
}

/**
 * A simple example algorithm: maintain speed, avoid obstacles, respect traffic lights.
 */
class SimpleHighwayAlgorithm implements AutonomousDrivingAlgorithm {
    private double desiredSpeed = 25.0; // m/s (approx 90 km/h)
    private double maxAcceleration = 3.0; // m/s^2
    private double maxDeceleration = -6.0; // m/s^2
    private double safeDistance = 20.0; // meters

    @Override
    public Decision makeDecision(SensorData sensorData, AutonomousVehicle selfVehicle, Environment environment, double deltaTime) {
        double currentSpeed = selfVehicle.getSpeed();
        double targetAcceleration = 0;
        double targetSteeringAngle = 0;

        // 1. Maintain Lane
        if (sensorData.currentLane.isPresent()) {
            Lane lane = sensorData.currentLane.get();
            Vector2D laneDirection = lane.getDirection();
            double laneHeading = Math.atan2(laneDirection.y, laneDirection.x);
            
            // Simple lane keeping: try to align with lane direction
            double headingDifference = laneHeading - selfVehicle.getHeading();
            // Normalize angle difference to be between -PI and PI
            if (headingDifference > Math.PI) headingDifference -= 2 * Math.PI;
            if (headingDifference < -Math.PI) headingDifference += 2 * Math.PI;
            
            targetSteeringAngle = headingDifference * 0.5; // Proportional control
        } else {
            // If no lane detected, try to maintain current heading
            targetSteeringAngle = 0;
        }


        // 2. Obstacle Avoidance / Speed Control
        Optional<WorldObject> objectAhead = sensorData.detectedObjects.stream()
                .filter(obj -> obj instanceof Vehicle || obj instanceof Obstacle)
                .min(Comparator.comparingDouble(obj -> selfVehicle.getPosition().distanceTo(obj.getPosition())));

        if (objectAhead.isPresent()) {
            WorldObject ahead = objectAhead.get();
            double distance = selfVehicle.getPosition().distanceTo(ahead.getPosition());
            double relativeSpeed = currentSpeed;
            if (ahead instanceof Vehicle) {
                relativeSpeed -= ((Vehicle) ahead).getSpeed();
            }

            if (distance < safeDistance) { // Too close
                targetAcceleration = maxDeceleration; // Brake hard
            } else if (distance < safeDistance * 2 && relativeSpeed > 0) { // Getting close, slow down
                targetAcceleration = maxDeceleration * 0.5;
            } else { // Maintain distance, accelerate if needed
                targetAcceleration = (desiredSpeed - currentSpeed) * 0.5;
            }
        } else {
            // No obstacles, accelerate towards desired speed
            targetAcceleration = (desiredSpeed - currentSpeed) * 0.5;
        }

        // 3. Traffic Light Handling
        for (TrafficLight light : sensorData.detectedTrafficLights) {
            if (light.getState() == TrafficLight.State.RED && selfVehicle.getPosition().distanceTo(light.getPosition()) < 50) { // Within 50m of a red light
                targetAcceleration = Math.min(targetAcceleration, maxDeceleration); // Prioritize braking
                if (selfVehicle.getPosition().distanceTo(light.getPosition()) < 5 && currentSpeed < 1.0) {
                    targetAcceleration = 0; // Stop at light
                }
            } else if (light.getState() == TrafficLight.State.YELLOW && selfVehicle.getPosition().distanceTo(light.getPosition()) < 30) {
                targetAcceleration = Math.min(targetAcceleration, maxDeceleration * 0.7); // Prepare to stop
            }
        }

        // Clamp acceleration
        targetAcceleration = Math.max(maxDeceleration, Math.min(maxAcceleration, targetAcceleration));

        // Clamp steering (e.g., max 30 degrees turn per update)
        double maxSteerChange = Math.toRadians(15); // Max 15 degrees per second
        targetSteeringAngle = Math.max(-maxSteerChange, Math.min(maxSteerChange, targetSteeringAngle));


        return new Decision(targetAcceleration, targetSteeringAngle);
    }
}

// --- 6. Sensors ---

/**
 * Abstract base class for vehicle sensors.
 */
abstract class Sensor {
    protected String id;
    protected double range; // Max distance sensor can detect
    protected double fov;   // Field of View in radians (e.g., PI/2 for 90 degrees)

    public Sensor(String id, double range, double fov) {
        this.id = id;
        this.range = range;
        this.fov = fov;
    }

    public String getId() { return id; }

    /**
     * Reads data from the environment.
     * @param environment The simulation environment.
     * @param vehiclePosition The position of the vehicle this sensor is attached to.
     * @param vehicleHeading The heading of the vehicle this sensor is attached to.
     * @return A list of detected WorldObjects or other relevant data.
     */
    public abstract void read(Environment environment, Vector2D vehiclePosition, double vehicleHeading, SensorData sensorData);
}

/**
 * Simulates a Lidar sensor, detecting nearby WorldObjects.
 */
class LidarSensor extends Sensor {
    public LidarSensor(String id, double range, double fov) {
        super(id, range, fov);
    }

    @Override
    public void read(Environment environment, Vector2D vehiclePosition, double vehicleHeading, SensorData sensorData) {
        for (WorldObject obj : environment.getAllObjects()) {
            if (obj.equals(environment.getAutonomousVehicle())) continue; // Don't detect self

            double distance = vehiclePosition.distanceTo(obj.getPosition());
            if (distance <= range) {
                // Check if object is within FOV
                Vector2D vecToObj = obj.getPosition().subtract(vehiclePosition).normalize();
                Vector2D vehicleDir = new Vector2D(Math.cos(vehicleHeading), Math.sin(vehicleHeading));
                double angle = Math.acos(vecToObj.x * vehicleDir.x + vecToObj.y * vehicleDir.y); // Dot product for angle

                if (angle <= fov / 2) {
                    sensorData.detectedObjects.add(obj);
                }
            }
        }
    }
}

/**
 * Simulates a Camera sensor, detecting traffic lights and current lane.
 */
class CameraSensor extends Sensor {
    public CameraSensor(String id, double range, double fov) {
        super(id, range, fov);
    }

    @Override
    public void read(Environment environment, Vector2D vehiclePosition, double vehicleHeading, SensorData sensorData) {
        // Detect Traffic Lights
        for (TrafficLight light : environment.getTrafficLights()) {
            double distance = vehiclePosition.distanceTo(light.getPosition());
            if (distance <= range) {
                Vector2D vecToLight = light.getPosition().subtract(vehiclePosition).normalize();
                Vector2D vehicleDir = new Vector2D(Math.cos(vehicleHeading), Math.sin(vehicleHeading));
                double angle = Math.acos(vecToLight.x * vehicleDir.x + vecToLight.y * vehicleDir.y);

                if (angle <= fov / 2) {
                    sensorData.detectedTrafficLights.add(light);
                }
            }
        }

        // Detect Current Lane and Speed Limit
        environment.getRoadNetwork().getLaneAt(vehiclePosition).ifPresent(lane -> {
            sensorData.currentLane = Optional.of(lane);
            sensorData.speedLimit = Optional.of(lane.getSpeedLimit());
        });
    }
}

// --- 7. Autonomous Vehicle ---

/**
 * Represents the autonomous vehicle in the simulation.
 */
class AutonomousVehicle extends Vehicle {
    private AutonomousDrivingAlgorithm algorithm;
    private List<Sensor> sensors;

    public AutonomousVehicle(String id, Vector2D position, double speed, double heading, Dimensions dimensions, AutonomousDrivingAlgorithm algorithm) {
        super(id, position, speed, heading, dimensions);
        this.algorithm = algorithm;
        this.sensors = new ArrayList<>();
        // Default sensors
        sensors.add(new LidarSensor("FrontLidar", 100.0, Math.toRadians(120))); // 100m range, 120 deg FOV
        sensors.add(new CameraSensor("FrontCam", 150.0, Math.toRadians(60)));  // 150m range, 60 deg FOV
    }

    public void addSensor(Sensor sensor) {
        this.sensors.add(sensor);
    }

    /**
     * The AV's main decision-making cycle.
     * @param environment The current simulation environment.
     * @param deltaTime The time step.
     */
    public void drive(Environment environment, double deltaTime) {
        // 1. Perception: Gather data from sensors
        SensorData sensorData = new SensorData();
        for (Sensor sensor : sensors) {
            sensor.read(environment, position, heading, sensorData);
        }

        // 2. Planning & Control: Make a decision using the algorithm
        Decision decision = algorithm.makeDecision(sensorData, this, environment, deltaTime);

        // Apply decision to vehicle's state
        setAcceleration(decision.targetAcceleration);
        setHeading(heading + decision.targetSteeringAngle * deltaTime); // Apply steering angle over time

        // Ensure heading stays within 0 to 2*PI
        if (heading < 0) heading += 2 * Math.PI;
        if (heading >= 2 * Math.PI) heading -= 2 * Math.PI;

        // Update vehicle's physical state
        update(deltaTime);
    }

    @Override
    public String toString() {
        return String.format("AV %s at %s, Speed: %.1fm/s, Heading: %.1f°",
                id, position, speed, Math.toDegrees(heading));
    }
}

// --- 8. Environment ---

/**
 * Represents the entire simulation world, holding all objects and the road network.
 */
class Environment {
    private RoadNetwork roadNetwork;
    private AutonomousVehicle autonomousVehicle;
    private List<Vehicle> trafficVehicles;
    private List<Obstacle> obstacles;
    private List<TrafficLight> trafficLights;

    public Environment() {
        this.roadNetwork = new RoadNetwork();
        this.trafficVehicles = new ArrayList<>();
        this.obstacles = new ArrayList<>();
        this.trafficLights = new ArrayList<>();
    }

    public RoadNetwork getRoadNetwork() { return roadNetwork; }
    public AutonomousVehicle getAutonomousVehicle() { return autonomousVehicle; }
    public List<Vehicle> getTrafficVehicles() { return trafficVehicles; }
    public List<Obstacle> getObstacles() { return obstacles; }
    public List<TrafficLight> getTrafficLights() { return trafficLights; }

    public void setAutonomousVehicle(AutonomousVehicle av) { this.autonomousVehicle = av; }
    public void addTrafficVehicle(TrafficVehicle tv) { this.trafficVehicles.add(tv); }
    public void addObstacle(Obstacle obs) { this.obstacles.add(obs); }
    public void addTrafficLight(TrafficLight light) { this.trafficLights.add(light); }

    public List<WorldObject> getAllObjects() {
        List<WorldObject> all = new ArrayList<>();
        if (autonomousVehicle != null) all.add(autonomousVehicle);
        all.addAll(trafficVehicles);
        all.addAll(obstacles);
        all.addAll(trafficLights);
        return all;
    }

    /**
     * Gets objects in front of a given vehicle within a certain range and FOV.
     */
    public Optional<WorldObject> getObjectsInFront(Vehicle referenceVehicle, double range, double fov) {
        Vector2D vehiclePosition = referenceVehicle.getPosition();
        double vehicleHeading = referenceVehicle.getHeading();

        return getAllObjects().stream()
                .filter(obj -> !obj.equals(referenceVehicle)) // Exclude self
                .filter(obj -> {
                    double distance = vehiclePosition.distanceTo(obj.getPosition());
                    if (distance > range) return false;

                    Vector2D vecToObj = obj.getPosition().subtract(vehiclePosition).normalize();
                    Vector2D vehicleDir = new Vector2D(Math.cos(vehicleHeading), Math.sin(vehicleHeading));
                    double angle = Math.acos(vecToObj.x * vehicleDir.x + vecToObj.y * vehicleDir.y);
                    return angle <= fov / 2;
                })
                .min(Comparator.comparingDouble(obj -> vehiclePosition.distanceTo(obj.getPosition())));
    }

    /**
     * Updates all dynamic elements in the environment.
     * @param deltaTime The time step in seconds.
     * @param currentTimeMs The current simulation time in milliseconds.
     */
    public void update(double deltaTime, long currentTimeMs) {
        for (TrafficLight light : trafficLights) {
            light.update(currentTimeMs);
        }
        for (TrafficVehicle tv : trafficVehicles) {
            tv.behave(this, deltaTime);
        }
        if (autonomousVehicle != null) {
            autonomousVehicle.drive(this, deltaTime);
        }
    }
}

// --- 9. Scenarios ---

/**
 * Interface for defining simulation scenarios.
 */
interface Scenario {
    String getName();
    void setup(Environment environment, AutonomousVehicle av);
}

/**
 * A simple highway driving scenario.
 */
class HighwayScenario implements Scenario {
    @Override
    public String getName() { return "Highway Driving"; }

    @Override
    public void setup(Environment environment, AutonomousVehicle av) {
        // Road Network: A straight highway
        Lane lane1 = new Lane("HwyLane1", new Vector2D(0, 0), new Vector2D(1000, 0), 3.5, 30.0); // 30 m/s = 108 km/h
        Lane lane2 = new Lane("HwyLane2", new Vector2D(0, 3.5), new Vector2D(1000, 3.5), 3.5, 30.0);
        environment.getRoadNetwork().addLane(lane1);
        environment.getRoadNetwork().addLane(lane2);

        // Autonomous Vehicle: Start on lane 1
        av.position = new Vector2D(10, 0);
        av.speed = 20.0; // Start at 72 km/h
        av.heading = 0; // East
        environment.setAutonomousVehicle(av);

        // Traffic Vehicles
        environment.addTrafficVehicle(new TrafficVehicle("TV1", new Vector2D(50, 0), 22.0, 0, new Dimensions(2, 5), 22.0));
        environment.addTrafficVehicle(new TrafficVehicle("TV2", new Vector2D(150, 0), 20.0, 0, new Dimensions(2, 5), 20.0));
        environment.addTrafficVehicle(new TrafficVehicle("TV3", new Vector2D(80, 3.5), 28.0, 0, new Dimensions(2, 5), 28.0));

        // Obstacles (e.g., construction cone)
        environment.addObstacle(new Obstacle("Cone1", new Vector2D(300, -1.5), new Dimensions(1, 1)));
        environment.addObstacle(new Obstacle("Cone2", new Vector2D(305, -1.5), new Dimensions(1, 1)));

        System.out.println("Scenario: " + getName() + " setup complete.");
    }
}

/**
 * A simple urban driving scenario with traffic lights and intersections.
 */
class UrbanScenario implements Scenario {
    @Override
    public String getName() { return "Urban Driving"; }

    @Override
    public void setup(Environment environment, AutonomousVehicle av) {
        // Road Network: A simple cross intersection
        Lane mainRoad1 = new Lane("MainRd1_N", new Vector2D(50, 0), new Vector2D(50, 200), 3.5, 15.0); // Northbound
        Lane mainRoad2 = new Lane("MainRd1_S", new Vector2D(50, 200), new Vector2D(50, 0), 3.5, 15.0); // Southbound
        Lane crossRoad1 = new Lane("CrossRd1_E", new Vector2D(0, 100), new Vector2D(200, 100), 3.5, 10.0); // Eastbound
        Lane crossRoad2 = new Lane("CrossRd1_W", new Vector2D(200, 100), new Vector2D(0, 100), 3.5, 10.0); // Westbound

        environment.getRoadNetwork().addLane(mainRoad1);
        environment.getRoadNetwork().addLane(mainRoad2);
        environment.getRoadNetwork().addLane(crossRoad1);
        environment.getRoadNetwork().addLane(crossRoad2);

        // Autonomous Vehicle: Approaching intersection
        av.position = new Vector2D(50, 20);
        av.speed = 10.0;
        av.heading = Math.PI / 2; // North
        environment.setAutonomousVehicle(av);

        // Traffic Lights at intersection (approx center 50, 100)
        TrafficLight light1 = new TrafficLight("TL1_Main", new Vector2D(50, 95), TrafficLight.State.GREEN, 10000, 3000, 10000); // Main road
        TrafficLight light2 = new TrafficLight("TL2_Cross", new Vector2D(45, 100), TrafficLight.State.RED, 10000, 3000, 10000); // Cross road
        environment.addTrafficLight(light1);
        environment.addTrafficLight(light2);

        // Traffic Vehicles
        environment.addTrafficVehicle(new TrafficVehicle("TV4", new Vector2D(50, 70), 8.0, Math.PI / 2, new Dimensions(2, 5), 8.0));
        environment.addTrafficVehicle(new TrafficVehicle("TV5", new Vector2D(10, 100), 5.0, 0, new Dimensions(2, 5), 5.0));

        // Pedestrian (as an obstacle for simplicity)
        environment.addObstacle(new Obstacle("Pedestrian1", new Vector2D(60, 100), new Dimensions(0.5, 0.5)));

        System.out.println("Scenario: " + getName() + " setup complete.");
    }
}

// --- 10. Simulation Engine ---

/**
 * The core simulation engine that runs the environment updates.
 */
class SimulationEngine {
    private Environment environment;
    private double timeStep; // in seconds
    private long simulationDuration; // in milliseconds
    private long currentTimeMs;

    public SimulationEngine(Environment environment, double timeStep, long simulationDuration) {
        this.environment = environment;
        this.timeStep = timeStep;
        this.simulationDuration = simulationDuration;
        this.currentTimeMs = 0;
    }

    public void run() {
        System.out.println("\n--- Starting Simulation ---");
        System.out.printf("Time Step: %.2fs, Duration: %.1fs\n", timeStep, simulationDuration / 1000.0);

        long startTime = System.currentTimeMillis();

        while (currentTimeMs < simulationDuration) {
            // Update all dynamic elements in the environment
            environment.update(timeStep, currentTimeMs);

            // Print current state (simplified visualization)
            System.out.printf("\nSim Time: %.1fs (Real Time: %dms)\n", currentTimeMs / 1000.0, System.currentTimeMillis() - startTime);
            System.out.println(environment.getAutonomousVehicle());
            environment.getTrafficVehicles().forEach(System.out::println);
            environment.getTrafficLights().forEach(System.out::println);

            // Check for collisions (very basic intersection check)
            for (WorldObject obj1 : environment.getAllObjects()) {
                for (WorldObject obj2 : environment.getAllObjects()) {
                    if (!obj1.equals(obj2) && obj1.intersects(obj2)) {
                        System.err.printf("COLLISION DETECTED between %s and %s at %s!\n",
                                obj1.getId(), obj2.getId(), obj1.getPosition());
                        // In a real simulation, you'd handle this more gracefully,
                        // perhaps stopping the simulation or logging the event.
                        // For now, we'll just continue but highlight it.
                    }
                }
            }

            currentTimeMs += (long)(timeStep * 1000); // Advance simulation time

            try {
                TimeUnit.MILLISECONDS.sleep(100); // Slow down for human readability
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("Simulation interrupted.");
                break;
            }
        }
        System.out.println("\n--- Simulation Finished ---");
    }
}

// --- 11. Main Application ---

public class AutonomousVehicleSimulator {
    private Scanner scanner;
    private Environment environment;
    private AutonomousVehicle autonomousVehicle;

    public AutonomousVehicleSimulator() {
        this.scanner = new Scanner(System.in);
        this.environment = new Environment();
        // Initialize AV with a default algorithm
        this.autonomousVehicle = new AutonomousVehicle("AV1", new Vector2D(0, 0), 0, 0, new Dimensions(2, 5), new SimpleHighwayAlgorithm());
    }

    public void start() {
        System.out.println("--- Autonomous Vehicle Algorithm Testing Platform ---");
        System.out.println("Welcome, developer! Test your driving algorithms here.");
        printHelp();

        String command;
        while (true) {
            System.out.print("\nAVSim> ");
            command = scanner.nextLine().trim().toLowerCase();

            switch (command) {
                case "run highway":
                    runScenario(new HighwayScenario(), 0.5, 60000); // 0.5s time step, 60s duration
                    break;
                case "run urban":
                    runScenario(new UrbanScenario(), 0.2, 90000); // 0.2s time step, 90s duration
                    break;
                case "help":
                    printHelp();
                    break;
                case "exit":
                    System.out.println("Exiting simulator. Happy driving!");
                    scanner.close();
                    return;
                default:
                    System.out.println("Unknown command. Type 'help' for options.");
            }
        }
    }

    private void runScenario(Scenario scenario, double timeStep, long durationMs) {
        // Reset environment for new scenario
        environment = new Environment();
        autonomousVehicle = new AutonomousVehicle("AV1", new Vector2D(0, 0), 0, 0, new Dimensions(2, 5), autonomousVehicle.algorithm); // Keep the same algorithm
        scenario.setup(environment, autonomousVehicle);

        SimulationEngine engine = new SimulationEngine(environment, timeStep, durationMs);
        engine.run();
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  run highway         - Start a highway driving simulation.");
        System.out.println("  run urban           - Start an urban driving simulation.");
        System.out.println("  help                - Display this help message.");
        System.out.println("  exit                - Exit the simulator.");
        System.out.println("\nTo implement your own algorithm:");
        System.out.println("  1. Create a new class that implements 'AutonomousDrivingAlgorithm'.");
        System.out.println("  2. Modify the 'AutonomousVehicleSimulator' constructor to use your algorithm:");
        System.out.println("     'this.autonomousVehicle = new AutonomousVehicle(\"AV1\", ..., new YourCustomAlgorithm());'");
        System.out.println("--------------------------");
    }

    public static void main(String[] args) {
        AutonomousVehicleSimulator simulator = new AutonomousVehicleSimulator();
        simulator.start();
    }
}