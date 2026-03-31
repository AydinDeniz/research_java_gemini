// --- src/main/java/com/siemens/gpt/holographic/model/Point3D.java ---
package com.siemens.gpt.holographic.model;

import java.util.Objects;

/**
 * Represents a 3D point in space.
 */
public class Point3D {
    public final int x, y, z;

    public Point3D(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Calculates Euclidean distance to another Point3D.
     */
    public double distanceTo(Point3D other) {
        return Math.sqrt(Math.pow(this.x - other.x, 2) +
                         Math.pow(this.y - other.y, 2) +
                         Math.pow(this.z - other.z, 2));
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Point3D point3D = (Point3D) o;
        return x == point3D.x && y == point3D.y && z == point3D.z;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }
}

// --- src/main/java/com/siemens/gpt/holographic/model/MapNode.java ---
package com.siemens.gpt.holographic.model;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents a node (a discrete point) in the 3D spatial map.
 * Can hold various data associated with that location.
 */
public class MapNode {
    private final Point3D location;
    private volatile boolean traversable; // Can a user/robot move through this point?
    private volatile boolean occupied;    // Is there a static object here?
    private final Map<MapLayerType, Object> layerData; // Data from different layers

    public MapNode(Point3D location, boolean traversable, boolean occupied) {
        this.location = location;
        this.traversable = traversable;
        this.occupied = occupied;
        this.layerData = new ConcurrentHashMap<>(); // Thread-safe for updates
    }

    public Point3D getLocation() { return location; }
    public boolean isTraversable() { return traversable; }
    public boolean isOccupied() { return occupied; }

    public void setTraversable(boolean traversable) { this.traversable = traversable; }
    public void setOccupied(boolean occupied) { this.occupied = occupied; }

    public void addLayerData(MapLayerType type, Object data) {
        layerData.put(type, data);
    }

    public <T> T getLayerData(MapLayerType type, Class<T> clazz) {
        Object data = layerData.get(type);
        if (clazz.isInstance(data)) {
            return clazz.cast(data);
        }
        return null;
    }

    @Override
    public String toString() {
        return "Node" + location + "[T:" + traversable + ", O:" + occupied + ", Layers:" + layerData.keySet() + "]";
    }
}

// --- src/main/java/com/siemens/gpt/holographic/model/MapLayerType.java ---
package com.siemens.gpt.holographic.model;

/**
 * Defines different types of data layers that can be stored in the spatial map.
 */
public enum MapLayerType {
    GEOMETRY,           // Physical structure, obstacles
    IOT_DATA,           // Sensor readings (temp, humidity, light)
    NAVIGATION_PATH,    // Path segments, waypoints
    USER_ANNOTATIONS,   // User-added notes, virtual objects
    DYNAMIC_OBJECTS     // Moving objects (people, robots)
}

// --- src/main/java/com/siemens/gpt/holographic/model/SpatialMap.java ---
package com.siemens.gpt.holographic.model;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents the multi-layered 3D spatial map of the environment.
 * Uses a ConcurrentHashMap for thread-safe access and updates.
 */
public class SpatialMap {
    private final Map<Point3D, MapNode> nodes;
    private final int xSize, ySize, zSize; // Dimensions of the map grid

    public SpatialMap(int xSize, int ySize, int zSize) {
        this.xSize = xSize;
        this.ySize = ySize;
        this.zSize = zSize;
        this.nodes = new ConcurrentHashMap<>();
        initializeMap();
    }

    private void initializeMap() {
        // Create a basic traversable grid
        for (int x = 0; x < xSize; x++) {
            for (int y = 0; y < ySize; y++) {
                for (int z = 0; z < zSize; z++) {
                    Point3D p = new Point3D(x, y, z);
                    nodes.put(p, new MapNode(p, true, false)); // Initially all traversable, no obstacles
                }
            }
        }
        System.out.println("[SpatialMap] Initialized a " + xSize + "x" + ySize + "x" + zSize + " map with " + nodes.size() + " nodes.");
    }

    public Optional<MapNode> getNode(Point3D location) {
        return Optional.ofNullable(nodes.get(location));
    }

    public void updateNode(MapNode node) {
        if (isValidLocation(node.getLocation())) {
            nodes.put(node.getLocation(), node);
        } else {
            System.err.println("[SpatialMap] Attempted to update node at invalid location: " + node.getLocation());
        }
    }

    public boolean isValidLocation(Point3D p) {
        return p.x >= 0 && p.x < xSize &&
               p.y >= 0 && p.y < ySize &&
               p.z >= 0 && p.z < zSize;
    }

    public Collection<MapNode> getAllNodes() {
        return Collections.unmodifiableCollection(nodes.values());
    }

    public int getXSize() { return xSize; }
    public int getYSize() { return ySize; }
    public int getZSize() { return zSize; }

    public void addObstacle(Point3D location) {
        getNode(location).ifPresent(node -> {
            node.setOccupied(true);
            node.setTraversable(false);
            node.addLayerData(MapLayerType.GEOMETRY, "Static Obstacle");
            System.out.println("[SpatialMap] Added obstacle at " + location);
        });
    }
}

// --- src/main/java/com/siemens/gpt/holographic/model/IoTDevice.java ---
package com.siemens.gpt.holographic.model;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a simulated IoT sensor device.
 */
public class IoTDevice {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum DeviceType {
        TEMPERATURE, HUMIDITY, LIGHT, MOTION
    }

    private final String id;
    private final DeviceType type;
    private final Point3D location;

    public IoTDevice(DeviceType type, Point3D location) {
        this.id = "iot-" + type.name().toLowerCase() + "-" + ID_COUNTER.incrementAndGet();
        this.type = type;
        this.location = location;
    }

    public String getId() { return id; }
    public DeviceType getType() { return type; }
    public Point3D getLocation() { return location; }

    @Override
    public String toString() {
        return "IoTDevice[ID:" + id + ", Type:" + type + ", Loc:" + location + "]";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        IoTDevice ioTDevice = (IoTDevice) o;
        return Objects.equals(id, ioTDevice.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/holographic/model/EnvironmentalSensorData.java ---
package com.siemens.gpt.holographic.model;

import java.time.LocalDateTime;

/**
 * Represents a single reading from an environmental sensor.
 */
public class EnvironmentalSensorData {
    private final String deviceId;
    private final IoTDevice.DeviceType sensorType;
    private final double value;
    private final String unit;
    private final LocalDateTime timestamp;

    public EnvironmentalSensorData(String deviceId, IoTDevice.DeviceType sensorType, double value, String unit) {
        this.deviceId = deviceId;
        this.sensorType = sensorType;
        this.value = value;
        this.unit = unit;
        this.timestamp = LocalDateTime.now();
    }

    public String getDeviceId() { return deviceId; }
    public IoTDevice.DeviceType getSensorType() { return sensorType; }
    public double getValue() { return value; }
    public String getUnit() { return unit; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("SensorData[Device:%s, Type:%s, Value:%.1f %s, Time:%s]",
                deviceId, sensorType, value, unit, timestamp.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
    }
}

// --- src/main/java/com/siemens/gpt/holographic/model/NavigationInstruction.java ---
package com.siemens.gpt.holographic.model;

import java.util.List;

/**
 * Represents a single step in a navigation path.
 */
public class NavigationInstruction {
    public enum InstructionType {
        TURN_LEFT, TURN_RIGHT, GO_STRAIGHT, ARRIVE, OBJECT_AHEAD, ENVIRONMENTAL_WARNING, START
    }

    private final InstructionType type;
    private final String description;
    private final Point3D targetLocation; // Where this instruction applies or points to
    private final List<Point3D> pathSegment; // The actual path segment this instruction covers

    public NavigationInstruction(InstructionType type, String description, Point3D targetLocation, List<Point3D> pathSegment) {
        this.type = type;
        this.description = description;
        this.targetLocation = targetLocation;
        this.pathSegment = pathSegment;
    }

    public InstructionType getType() { return type; }
    public String getDescription() { return description; }
    public Point3D getTargetLocation() { return targetLocation; }
    public List<Point3D> getPathSegment() { return pathSegment; }

    @Override
    public String toString() {
        return String.format("%s: %s (towards %s)", type, description, targetLocation);
    }
}

// --- src/main/java/com/siemens/gpt/holographic/sensing/IoTDataManager.java ---
package com.siemens.gpt.holographic.sensing;

import com.siemens.gpt.holographic.model.EnvironmentalSensorData;
import com.siemens.gpt.holographic.model.IoTDevice;
import com.siemens.gpt.holographic.model.MapLayerType;
import com.siemens.gpt.holographic.model.SpatialMap;
import com.siemens.gpt.holographic.mapping.SpatialMapper;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Manages simulated IoT devices and processes their data, updating the spatial map.
 */
public class IoTDataManager {
    private final SpatialMap spatialMap;
    private final SpatialMapper spatialMapper;
    private final Map<String, IoTDevice> registeredDevices = new ConcurrentHashMap<>();
    private final SensorSimulator sensorSimulator = new SensorSimulator();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService dataProcessingExecutor = Executors.newFixedThreadPool(2); // For async data processing

    public IoTDataManager(SpatialMap spatialMap, SpatialMapper spatialMapper) {
        this.spatialMap = spatialMap;
        this.spatialMapper = spatialMapper;
    }

    public void registerDevice(IoTDevice device) {
        registeredDevices.put(device.getId(), device);
        System.out.println("[IoTDataManager] Registered device: " + device);
    }

    public Collection<IoTDevice> getAllDevices() {
        return Collections.unmodifiableCollection(registeredDevices.values());
    }

    public void startDataCollection(long intervalSeconds) {
        scheduler.scheduleAtFixedRate(this::collectAndProcessSensorData, 0, intervalSeconds, TimeUnit.SECONDS);
        System.out.println("[IoTDataManager] Started simulated data collection every " + intervalSeconds + " seconds.");
    }

    private void collectAndProcessSensorData() {
        for (IoTDevice device : registeredDevices.values()) {
            dataProcessingExecutor.submit(() -> {
                EnvironmentalSensorData data = sensorSimulator.generateSensorData(device);
                System.out.println("[IoTDataManager] Received data: " + data);
                // Update the spatial map with the new sensor data
                spatialMapper.updateNodeWithIoTData(device.getLocation(), data);
            });
        }
    }

    public void shutdown() {
        scheduler.shutdown();
        dataProcessingExecutor.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
            if (!dataProcessingExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                dataProcessingExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            scheduler.shutdownNow();
            dataProcessingExecutor.shutdownNow();
        }
        System.out.println("[IoTDataManager] Shut down.");
    }
}

// --- src/main/java/com/siemens/gpt/holographic/sensing/SensorSimulator.java ---
package com.siemens.gpt.holographic.sensing;

import com.siemens.gpt.holographic.model.EnvironmentalSensorData;
import com.siemens.gpt.holographic.model.IoTDevice;

import java.util.Random;

/**
 * Simulates generating sensor data for IoT devices.
 */
public class SensorSimulator {
    private final Random random = new Random();

    public EnvironmentalSensorData generateSensorData(IoTDevice device) {
        double value;
        String unit;
        switch (device.getType()) {
            case TEMPERATURE:
                value = 18.0 + random.nextDouble() * 10.0; // 18-28 C
                unit = "°C";
                break;
            case HUMIDITY:
                value = 40.0 + random.nextDouble() * 40.0; // 40-80 %
                unit = "%";
                break;
            case LIGHT:
                value = 100.0 + random.nextDouble() * 900.0; // 100-1000 Lux
                unit = "Lux";
                break;
            case MOTION:
                value = random.nextBoolean() ? 1.0 : 0.0; // 1 for motion, 0 for no motion
                unit = "binary";
                break;
            default:
                value = 0.0;
                unit = "N/A";
        }
        return new EnvironmentalSensorData(device.getId(), device.getType(), value, unit);
    }
}

// --- src/main/java/com/siemens/gpt/holographic/mapping/SpatialMapper.java ---
package com.siemens.gpt.holographic.mapping;

import com.siemens.gpt.holographic.model.EnvironmentalSensorData;
import com.siemens.gpt.holographic.model.MapLayerType;
import com.siemens.gpt.holographic.model.MapNode;
import com.siemens.gpt.holographic.model.Point3D;
import com.siemens.gpt.holographic.model.SpatialMap;

import java.util.Optional;

/**
 * Responsible for building and updating the SpatialMap.
 */
public class SpatialMapper {
    private final SpatialMap spatialMap;

    public SpatialMapper(SpatialMap spatialMap) {
        this.spatialMap = spatialMap;
    }

    /**
     * Updates a map node with new IoT sensor data.
     * @param location The 3D location of the sensor.
     * @param data The sensor data to add.
     */
    public void updateNodeWithIoTData(Point3D location, EnvironmentalSensorData data) {
        Optional<MapNode> nodeOpt = spatialMap.getNode(location);
        if (nodeOpt.isPresent()) {
            MapNode node = nodeOpt.get();
            node.addLayerData(MapLayerType.IOT_DATA, data);
            spatialMap.updateNode(node);
            System.out.println("[SpatialMapper] Updated IoT data for node " + location + ": " + data.getSensorType() + " = " + data.getValue());
        } else {
            System.err.println("[SpatialMapper] Cannot update IoT data: Node not found at " + location);
        }
    }

    /**
     * Simulates adding a dynamic obstacle to the map.
     * In a real system, this would come from real-time object detection.
     * @param location The location of the dynamic obstacle.
     * @param isPresent True if obstacle is present, false if removed.
     */
    public void updateDynamicObstacle(Point3D location, boolean isPresent) {
        Optional<MapNode> nodeOpt = spatialMap.getNode(location);
        if (nodeOpt.isPresent()) {
            MapNode node = nodeOpt.get();
            node.addLayerData(MapLayerType.DYNAMIC_OBJECTS, isPresent ? "Dynamic Obstacle" : null);
            node.setTraversable(!isPresent); // If occupied, not traversable
            System.out.println("[SpatialMapper] Dynamic obstacle at " + location + ": " + (isPresent ? "ADDED" : "REMOVED"));
        } else {
            System.err.println("[SpatialMapper] Cannot update dynamic obstacle: Node not found at " + location);
        }
    }

    // More methods for updating geometry, user annotations, etc.
}

// --- src/main/java/com/siemens/gpt/holographic/navigation/Pathfinder.java ---
package com.siemens.gpt.holographic.navigation;

import com.siemens.gpt.holographic.model.MapNode;
import com.siemens.gpt.holographic.model.Point3D;
import com.siemens.gpt.holographic.model.SpatialMap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Finds optimal paths on the SpatialMap using a simplified A* algorithm.
 */
public class Pathfinder {
    private final SpatialMap spatialMap;

    public Pathfinder(SpatialMap spatialMap) {
        this.spatialMap = spatialMap;
    }

    /**
     * Finds a path from start to end using A*.
     * @param start The starting 3D point.
     * @param end The ending 3D point.
     * @return A list of Point3D representing the path, or an empty list if no path is found.
     */
    public List<Point3D> findPath(Point3D start, Point3D end) {
        if (!spatialMap.isValidLocation(start) || !spatialMap.isValidLocation(end)) {
            System.err.println("[Pathfinder] Start or end location is invalid.");
            return Collections.emptyList();
        }
        if (spatialMap.getNode(start).map(node -> !node.isTraversable()).orElse(false) ||
            spatialMap.getNode(end).map(node -> !node.isTraversable()).orElse(false)) {
            System.err.println("[Pathfinder] Start or end location is not traversable.");
            return Collections.emptyList();
        }

        PriorityQueue<NodeWrapper> openSet = new PriorityQueue<>(Comparator.comparingDouble(n -> n.fScore));
        Map<Point3D, NodeWrapper> allNodes = new HashMap<>();

        NodeWrapper startNode = new NodeWrapper(start, 0, start.distanceTo(end), null);
        openSet.add(startNode);
        allNodes.put(start, startNode);

        while (!openSet.isEmpty()) {
            NodeWrapper current = openSet.poll();

            if (current.location.equals(end)) {
                return reconstructPath(current);
            }

            for (Point3D neighborLocation : getNeighbors(current.location)) {
                if (!spatialMap.getNode(neighborLocation).map(MapNode::isTraversable).orElse(false)) {
                    continue; // Skip non-traversable nodes
                }

                double tentativeGScore = current.gScore + current.location.distanceTo(neighborLocation);
                NodeWrapper neighbor = allNodes.get(neighborLocation);

                if (neighbor == null || tentativeGScore < neighbor.gScore) {
                    if (neighbor == null) {
                        neighbor = new NodeWrapper(neighborLocation, tentativeGScore, neighborLocation.distanceTo(end), current);
                        allNodes.put(neighborLocation, neighbor);
                    } else {
                        neighbor.gScore = tentativeGScore;
                        neighbor.fScore = tentativeGScore + neighbor.hScore;
                        neighbor.cameFrom = current;
                    }
                    if (!openSet.contains(neighbor)) { // Re-add if updated, or add new
                        openSet.add(neighbor);
                    }
                }
            }
        }

        System.out.println("[Pathfinder] No path found from " + start + " to " + end);
        return Collections.emptyList(); // No path found
    }

    private List<Point3D> reconstructPath(NodeWrapper current) {
        List<Point3D> path = new ArrayList<>();
        while (current != null) {
            path.add(current.location);
            current = current.cameFrom;
        }
        Collections.reverse(path);
        return path;
    }

    private List<Point3D> getNeighbors(Point3D p) {
        List<Point3D> neighbors = new ArrayList<>();
        int[] dx = {-1, 1, 0, 0, 0, 0};
        int[] dy = {0, 0, -1, 1, 0, 0};
        int[] dz = {0, 0, 0, 0, -1, 1};

        for (int i = 0; i < 6; i++) { // 6-directional (up, down, left, right, forward, backward)
            Point3D neighbor = new Point3D(p.x + dx[i], p.y + dy[i], p.z + dz[i]);
            if (spatialMap.isValidLocation(neighbor)) {
                neighbors.add(neighbor);
            }
        }
        return neighbors;
    }

    private static class NodeWrapper {
        Point3D location;
        double gScore; // Cost from start to current
        double hScore; // Heuristic cost from current to end
        double fScore; // gScore + hScore
        NodeWrapper cameFrom;

        NodeWrapper(Point3D location, double gScore, double hScore, NodeWrapper cameFrom) {
            this.location = location;
            this.gScore = gScore;
            this.hScore = hScore;
            this.fScore = gScore + hScore;
            this.cameFrom = cameFrom;
        }
    }
}

// --- src/main/java/com/siemens/gpt/holographic/navigation/GuidanceGenerator.java ---
package com.siemens.gpt.holographic.navigation;

import com.siemens.gpt.holographic.model.EnvironmentalSensorData;
import com.siemens.gpt.holographic.model.MapLayerType;
import com.siemens.gpt.holographic.model.MapNode;
import com.siemens.gpt.holographic.model.NavigationInstruction;
import com.siemens.gpt.holographic.model.Point3D;
import com.siemens.gpt.holographic.model.SpatialMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Converts a raw path into human-readable navigation instructions.
 */
public class GuidanceGenerator {
    private final SpatialMap spatialMap;

    public GuidanceGenerator(SpatialMap spatialMap) {
        this.spatialMap = spatialMap;
    }

    public List<NavigationInstruction> generateInstructions(List<Point3D> path, Point3D currentLocation) {
        List<NavigationInstruction> instructions = new ArrayList<>();
        if (path == null || path.isEmpty()) {
            return instructions;
        }

        // Find the closest point on the path to the current location
        int startIndex = 0;
        if (!path.contains(currentLocation)) {
            // If current location isn't exactly on the path, find the closest point
            double minDist = Double.MAX_VALUE;
            for (int i = 0; i < path.size(); i++) {
                double dist = path.get(i).distanceTo(currentLocation);
                if (dist < minDist) {
                    minDist = dist;
                    startIndex = i;
                }
            }
        } else {
            startIndex = path.indexOf(currentLocation);
        }

        if (startIndex >= path.size() - 1) {
            instructions.add(new NavigationInstruction(NavigationInstruction.InstructionType.ARRIVE, "You have arrived at your destination.", path.get(path.size() - 1), List.of(path.get(path.size() - 1))));
            return instructions;
        }

        instructions.add(new NavigationInstruction(NavigationInstruction.InstructionType.START, "Start navigation. Follow the holographic path.", path.get(startIndex), path.subList(startIndex, Math.min(startIndex + 2, path.size()))));

        for (int i = startIndex; i < path.size() - 1; i++) {
            Point3D current = path.get(i);
            Point3D next = path.get(i + 1);

            // Check for dynamic objects or environmental warnings ahead
            checkAheadForWarnings(current, next, path, i, instructions);

            // Simple directional instructions (can be much more complex with angles)
            if (i + 2 < path.size()) {
                Point3D nextNext = path.get(i + 2);
                if (current.x != next.x && next.y != nextNext.y) {
                    // This is a very rough turn detection for 2D plane
                    if (next.x > current.x && nextNext.y > next.y) {
                        instructions.add(new NavigationInstruction(NavigationInstruction.InstructionType.TURN_RIGHT, "Turn right", next, path.subList(i, i + 3)));
                    } else if (next.x > current.x && nextNext.y < next.y) {
                        instructions.add(new NavigationInstruction(NavigationInstruction.InstructionType.TURN_LEFT, "Turn left", next, path.subList(i, i + 3)));
                    }
                    // More complex logic for 3D turns (up/down)
                }
            }
        }
        instructions.add(new NavigationInstruction(NavigationInstruction.InstructionType.ARRIVE, "You have arrived at your destination.", path.get(path.size() - 1), List.of(path.get(path.size() - 1))));
        return instructions;
    }

    private void checkAheadForWarnings(Point3D current, Point3D next, List<Point3D> fullPath, int pathIndex, List<NavigationInstruction> instructions) {
        // Check the next few nodes for potential issues
        for (int j = 1; j <= 3 && (pathIndex + j) < fullPath.size(); j++) { // Check up to 3 steps ahead
            Point3D ahead = fullPath.get(pathIndex + j);
            Optional<MapNode> nodeOpt = spatialMap.getNode(ahead);
            if (nodeOpt.isPresent()) {
                MapNode node = nodeOpt.get();
                if (node.isOccupied() && node.getLayerData(MapLayerType.DYNAMIC_OBJECTS, String.class) != null) {
                    instructions.add(new NavigationInstruction(NavigationInstruction.InstructionType.OBJECT_AHEAD, "Dynamic obstacle ahead at " + ahead + ". Proceed with caution.", ahead, List.of(current, ahead)));
                }
                EnvironmentalSensorData temp = node.getLayerData(MapLayerType.IOT_DATA, EnvironmentalSensorData.class);
                if (temp != null && temp.getSensorType() == EnvironmentalSensorData.IoTDevice.DeviceType.TEMPERATURE && temp.getValue() > 25.0) {
                    instructions.add(new NavigationInstruction(NavigationInstruction.InstructionType.ENVIRONMENTAL_WARNING, "High temperature ahead (" + temp.getValue() + temp.getUnit() + ") at " + ahead, ahead, List.of(current, ahead)));
                }
                // Add more checks for other sensor data, user annotations, etc.
            }
        }
    }
}

// --- src/main/java/com/siemens/gpt/holographic/ui/AdaptiveUIManager.java ---
package com.siemens.gpt.holographic.ui;

import com.siemens.gpt.holographic.model.EnvironmentalSensorData;
import com.siemens.gpt.holographic.model.MapLayerType;
import com.siemens.gpt.holographic.model.MapNode;
import com.siemens.gpt.holographic.model.Point3D;
import com.siemens.gpt.holographic.model.SpatialMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Generates contextual UI elements or suggestions for the mixed reality client.
 */
public class AdaptiveUIManager {
    private final SpatialMap spatialMap;

    public AdaptiveUIManager(SpatialMap spatialMap) {
        this.spatialMap = spatialMap;
    }

    /**
     * Generates UI suggestions based on the user's current location and environmental data.
     * @param userLocation The current 3D location of the user.
     * @return A list of UI suggestions (e.g., text, visual cues).
     */
    public List<String> generateUISuggestions(Point3D userLocation) {
        List<String> suggestions = new ArrayList<>();
        Optional<MapNode> currentNodeOpt = spatialMap.getNode(userLocation);

        if (currentNodeOpt.isPresent()) {
            MapNode currentNode = currentNodeOpt.get();

            // Suggestion based on environmental data
            EnvironmentalSensorData temp = currentNode.getLayerData(MapLayerType.IOT_DATA, EnvironmentalSensorData.class);
            if (temp != null && temp.getSensorType() == EnvironmentalSensorData.IoTDevice.DeviceType.TEMPERATURE) {
                if (temp.getValue() > 27) {
                    suggestions.add("It's quite warm here (" + String.format("%.1f", temp.getValue()) + temp.getUnit() + "). Consider taking a break.");
                } else if (temp.getValue() < 20) {
                    suggestions.add("It's cool here (" + String.format("%.1f", temp.getValue()) + temp.getUnit() + ").");
                }
            }

            // Suggestion based on user annotations
            String userAnnotation = currentNode.getLayerData(MapLayerType.USER_ANNOTATIONS, String.class);
            if (userAnnotation != null) {
                suggestions.add("User note: " + userAnnotation);
            }

            // Suggestion based on dynamic objects
            String dynamicObject = currentNode.getLayerData(MapLayerType.DYNAMIC_OBJECTS, String.class);
            if (dynamicObject != null) {
                suggestions.add("Warning: " + dynamicObject + " detected at your current position.");
            }

            // Suggestion for nearby points of interest (simulated)
            if (userLocation.x == 5 && userLocation.y == 5 && userLocation.z == 0) {
                suggestions.add("You are near the main control panel. Tap to view status.");
            }
        } else {
            suggestions.add("Location data unavailable or outside mapped area.");
        }

        return suggestions;
    }
}

// --- src/main/java/com/siemens/gpt/holographic/HolographicSystemBackend.java ---
package com.siemens.gpt.holographic;

import com.siemens.gpt.holographic.model.EnvironmentalSensorData;
import com.siemens.gpt.holographic.model.IoTDevice;
import com.siemens.gpt.holographic.model.MapLayerType;
import com.siemens.gpt.holographic.model.MapNode;
import com.siemens.gpt.holographic.model.NavigationInstruction;
import com.siemens.gpt.holographic.model.Point3D;
import com.siemens.gpt.holographic.model.SpatialMap;
import com.siemens.gpt.holographic.sensing.IoTDataManager;
import com.siemens.gpt.holographic.mapping.SpatialMapper;
import com.siemens.gpt.holographic.navigation.GuidanceGenerator;
import com.siemens.gpt.holographic.navigation.Pathfinder;
import com.siemens.gpt.holographic.ui.AdaptiveUIManager;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The main backend for the Holographic Navigation System.
 * Orchestrates all components and simulates interaction with a Mixed Reality client.
 */
public class HolographicSystemBackend {

    private final SpatialMap spatialMap;
    private final SpatialMapper spatialMapper;
    private final IoTDataManager ioTDataManager;
    private final Pathfinder pathfinder;
    private final GuidanceGenerator guidanceGenerator;
    private final AdaptiveUIManager adaptiveUIManager;

    private final ScheduledExecutorService clientSimulatorScheduler = Executors.newSingleThreadScheduledExecutor();
    private final Random random = new Random();

    public HolographicSystemBackend(int mapX, int mapY, int mapZ) {
        this.spatialMap = new SpatialMap(mapX, mapY, mapZ);
        this.spatialMapper = new SpatialMapper(spatialMap);
        this.ioTDataManager = new IoTDataManager(spatialMap, spatialMapper);
        this.pathfinder = new Pathfinder(spatialMap);
        this.guidanceGenerator = new GuidanceGenerator(spatialMap);
        this.adaptiveUIManager = new AdaptiveUIManager(spatialMap);
    }

    public void initializeEnvironment() {
        // Add some static obstacles
        spatialMap.addObstacle(new Point3D(2, 2, 0));
        spatialMap.addObstacle(new Point3D(2, 3, 0));
        spatialMap.addObstacle(new Point3D(3, 2, 0));
        spatialMap.addObstacle(new Point3D(5, 0, 0));

        // Register IoT devices
        ioTDataManager.registerDevice(new IoTDevice(IoTDevice.DeviceType.TEMPERATURE, new Point3D(1, 1, 0)));
        ioTDataManager.registerDevice(new IoTDevice(IoTDevice.DeviceType.HUMIDITY, new Point3D(4, 4, 0)));
        ioTDataManager.registerDevice(new IoTDevice(IoTDevice.DeviceType.LIGHT, new Point3D(7, 7, 0)));
        ioTDataManager.registerDevice(new IoTDevice(IoTDevice.DeviceType.MOTION, new Point3D(2, 4, 0))); // Near an obstacle

        ioTDataManager.startDataCollection(5); // Collect sensor data every 5 seconds
    }

    /**
     * Simulates a Mixed Reality client requesting a path and receiving updates.
     */
    public void startMRClientSimulation() {
        Point3D start = new Point3D(0, 0, 0);
        Point3D destination = new Point3D(9, 9, 0); // Assuming a 10x10x1 map
        Point3D userCurrentLocation = start;
        List<Point3D> currentPath = pathfinder.findPath(start, destination);
        System.out.println("\n[MRClientSimulator] Initial path requested from " + start + " to " + destination + ". Path length: " + currentPath.size());

        clientSimulatorScheduler.scheduleAtFixedRate(() -> {
            // Simulate user movement
            if (!currentPath.isEmpty() && !userCurrentLocation.equals(destination)) {
                int nextPathIndex = currentPath.indexOf(userCurrentLocation) + 1;
                if (nextPathIndex < currentPath.size()) {
                    userCurrentLocation = currentPath.get(nextPathIndex);
                } else {
                    userCurrentLocation = destination; // Reached destination
                }
            }

            System.out.println("\n[MRClientSimulator] User at: " + userCurrentLocation);

            // 1. Request Navigation Instructions
            List<NavigationInstruction> instructions = guidanceGenerator.generateInstructions(currentPath, userCurrentLocation);
            System.out.println("[MRClientSimulator] Navigation Instructions:");
            instructions.forEach(System.out::println);

            // 2. Request Adaptive UI Suggestions
            List<String> uiSuggestions = adaptiveUIManager.generateUISuggestions(userCurrentLocation);
            System.out.println("[MRClientSimulator] Adaptive UI Suggestions:");
            uiSuggestions.forEach(System.out::println);

            // 3. Simulate dynamic environment changes (e.g., a person walking into a path)
            if (random.nextDouble() < 0.2) { // 20% chance of dynamic obstacle appearing/disappearing
                Point3D dynamicObstacleLocation = new Point3D(random.nextInt(spatialMap.getXSize()), random.nextInt(spatialMap.getYSize()), 0);
                boolean isPresent = random.nextBoolean();
                spatialMapper.updateDynamicObstacle(dynamicObstacleLocation, isPresent);
                // If a dynamic obstacle appears on the current path, re-calculate path
                if (isPresent && currentPath.contains(dynamicObstacleLocation)) {
                    System.out.println("[MRClientSimulator] Dynamic obstacle on path! Recalculating path...");
                    currentPath = pathfinder.findPath(userCurrentLocation, destination);
                    if (currentPath.isEmpty()) {
                        System.err.println("[MRClientSimulator] No alternative path found!");
                    } else {
                        System.out.println("[MRClientSimulator] New path found. Length: " + currentPath.size());
                    }
                }
            }

            // Check if destination reached
            if (userCurrentLocation.equals(destination)) {
                System.out.println("\n[MRClientSimulator] Destination reached! Simulation complete.");
                stopSimulation();
            }

        }, 0, 3, TimeUnit.SECONDS); // Client updates every 3 seconds
    }

    public void stopSimulation() {
        clientSimulatorScheduler.shutdown();
        ioTDataManager.shutdown();
        try {
            if (!clientSimulatorScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                clientSimulatorScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            clientSimulatorScheduler.shutdownNow();
        }
        System.out.println("Holographic Navigation System Backend simulation stopped.");
    }

    public static void main(String[] args) {
        System.out.println("--- Starting Holographic Navigation System Backend Simulation ---");

        HolographicSystemBackend backend = new HolographicSystemBackend(10, 10, 1); // 10x10x1 map
        backend.initializeEnvironment();
        backend.startMRClientSimulation();

        // Keep the main thread alive for a while, or until client simulation stops
        try {
            TimeUnit.MINUTES.sleep(2); // Run for 2 minutes or until destination reached
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            backend.stopSimulation();
        }
    }
}