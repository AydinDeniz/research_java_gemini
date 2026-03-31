// --- src/main/java/com/siemens/gpt/vrplatform/model/Point3D.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Represents a 3D point in space.
 */
public class Point3D implements Serializable {
    private static final long serialVersionUID = 1L;
    public final double x, y, z;

    public Point3D(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public double distanceTo(Point3D other) {
        return Math.sqrt(Math.pow(this.x - other.x, 2) +
                         Math.pow(this.y - other.y, 2) +
                         Math.pow(this.z - other.z, 2));
    }

    @Override
    public String toString() {
        return String.format("(%.2f, %.2f, %.2f)", x, y, z);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Point3D point3D = (Point3D) o;
        return Double.compare(point3D.x, x) == 0 &&
               Double.compare(point3D.y, y) == 0 &&
               Double.compare(point3D.z, z) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/Quaternion.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Represents a 3D rotation using a quaternion (simplified for conceptual use).
 */
public class Quaternion implements Serializable {
    private static final long serialVersionUID = 1L;
    public final double w, x, y, z;

    public Quaternion(double w, double x, double y, double z) {
        this.w = w;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    // Identity quaternion (no rotation)
    public static Quaternion identity() {
        return new Quaternion(1.0, 0.0, 0.0, 0.0);
    }

    @Override
    public String toString() {
        return String.format("[W:%.2f, X:%.2f, Y:%.2f, Z:%.2f]", w, x, y, z);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Quaternion that = (Quaternion) o;
        return Double.compare(that.w, w) == 0 &&
               Double.compare(that.x, x) == 0 &&
               Double.compare(that.y, y) == 0 &&
               Double.compare(that.z, z) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(w, x, y, z);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/User.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a user participating in a VR collaboration session.
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String name;
    private String role; // e.g., "Engineer", "Surgeon", "Architect"
    private volatile Point3D position;
    private volatile Quaternion rotation; // Head/hand rotation
    private volatile String currentVirtualSpaceId; // Which space the user is in

    public User(String name, String role, Point3D initialPosition) {
        this.id = "user-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.role = role;
        this.position = initialPosition;
        this.rotation = Quaternion.identity();
        this.currentVirtualSpaceId = null;
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public String getRole() { return role; }
    public Point3D getPosition() { return position; }
    public Quaternion getRotation() { return rotation; }
    public String getCurrentVirtualSpaceId() { return currentVirtualSpaceId; }

    // Setters (volatile fields)
    public void setName(String name) { this.name = name; }
    public void setRole(String role) { this.role = role; }
    public void setPosition(Point3D position) { this.position = position; }
    public void setRotation(Quaternion rotation) { this.rotation = rotation; }
    public void setCurrentVirtualSpaceId(String currentVirtualSpaceId) { this.currentVirtualSpaceId = currentVirtualSpaceId; }

    @Override
    public String toString() {
        return String.format("User[ID:%s, Name:%s, Role:%s, Pos:%s, Space:%s]",
                id, name, role, position, currentVirtualSpaceId != null ? currentVirtualSpaceId : "N/A");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/Project.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a collaborative project that can contain multiple virtual spaces.
 */
public class Project implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String name;
    private String description;
    private String industry; // e.g., "Healthcare", "Engineering", "Design"
    private final Set<String> virtualSpaceIds; // IDs of spaces belonging to this project

    public Project(String name, String description, String industry) {
        this.id = "project-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.description = description;
        this.industry = industry;
        this.virtualSpaceIds = Collections.synchronizedSet(new HashSet<>());
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getIndustry() { return industry; }
    public Set<String> getVirtualSpaceIds() { return Collections.unmodifiableSet(virtualSpaceIds); }

    // Setters
    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setIndustry(String industry) { this.industry = industry; }

    public void addVirtualSpace(String spaceId) { virtualSpaceIds.add(spaceId); }
    public void removeVirtualSpace(String spaceId) { virtualSpaceIds.remove(spaceId); }

    @Override
    public String toString() {
        return String.format("Project[ID:%s, Name:'%s', Industry:%s, Spaces:%d]", id, name, industry, virtualSpaceIds.size());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Project project = (Project) o;
        return Objects.equals(id, project.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/VirtualSpace.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a specific 3D environment within a project.
 */
public class VirtualSpace implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String name;
    private String projectId; // ID of the project this space belongs to
    private String environmentModelUrl; // URL to the 3D model of the environment (e.g., a hospital room, an engine bay)
    private final Set<String> sharedObjectIds; // IDs of objects present in this space

    public VirtualSpace(String name, String projectId, String environmentModelUrl) {
        this.id = "space-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.projectId = projectId;
        this.environmentModelUrl = environmentModelUrl;
        this.sharedObjectIds = Collections.synchronizedSet(new HashSet<>());
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public String getProjectId() { return projectId; }
    public String getEnvironmentModelUrl() { return environmentModelUrl; }
    public Set<String> getSharedObjectIds() { return Collections.unmodifiableSet(sharedObjectIds); }

    // Setters
    public void setName(String name) { this.name = name; }
    public void setEnvironmentModelUrl(String environmentModelUrl) { this.environmentModelUrl = environmentModelUrl; }

    public void addSharedObject(String objectId) { sharedObjectIds.add(objectId); }
    public void removeSharedObject(String objectId) { sharedObjectIds.remove(objectId); }

    @Override
    public String toString() {
        return String.format("Space[ID:%s, Name:'%s', Project:%s, Objects:%d]", id, name, projectId, sharedObjectIds.size());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        VirtualSpace that = (VirtualSpace) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/SharedObject.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents an interactive 3D model, tool, or data visualization element within a VirtualSpace.
 */
public class SharedObject implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum ObjectType {
        MODEL_3D, TOOL, ANNOTATION, DATA_VISUALIZATION, SIMULATION_ELEMENT
    }

    private final String id;
    private String name;
    private ObjectType type;
    private String modelUrl; // URL to the 3D model asset (e.g., CAD file, GLTF)
    private volatile Point3D position;
    private volatile Quaternion rotation;
    private volatile Point3D scale; // For scaling objects
    private String virtualSpaceId; // Which space it belongs to
    private final ConcurrentHashMap<String, String> properties; // Dynamic properties (e.g., "color", "value", "status")

    public SharedObject(String name, ObjectType type, String modelUrl, Point3D position, Quaternion rotation, Point3D scale, String virtualSpaceId) {
        this.id = "obj-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.type = type;
        this.modelUrl = modelUrl;
        this.position = position;
        this.rotation = rotation;
        this.scale = scale;
        this.virtualSpaceId = virtualSpaceId;
        this.properties = new ConcurrentHashMap<>();
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public ObjectType getType() { return type; }
    public String getModelUrl() { return modelUrl; }
    public Point3D getPosition() { return position; }
    public Quaternion getRotation() { return rotation; }
    public Point3D getScale() { return scale; }
    public String getVirtualSpaceId() { return virtualSpaceId; }
    public Map<String, String> getProperties() { return Collections.unmodifiableMap(properties); }

    // Setters (volatile fields)
    public void setName(String name) { this.name = name; }
    public void setType(ObjectType type) { this.type = type; }
    public void setModelUrl(String modelUrl) { this.modelUrl = modelUrl; }
    public void setPosition(Point3D position) { this.position = position; }
    public void setRotation(Quaternion rotation) { this.rotation = rotation; }
    public void setScale(Point3D scale) { this.scale = scale; }
    public void setVirtualSpaceId(String virtualSpaceId) { this.virtualSpaceId = virtualSpaceId; }
    public void setProperty(String key, String value) { properties.put(key, value); }
    public String getProperty(String key) { return properties.get(key); }

    @Override
    public String toString() {
        return String.format("Object[ID:%s, Name:'%s', Type:%s, Pos:%s, Space:%s]",
                id, name, type, position, virtualSpaceId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SharedObject that = (SharedObject) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/UserAction.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents an action taken by a user in the VR environment.
 * Sent from a VR client to the CollaborationServer.
 */
public class UserAction implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum ActionType {
        MOVE_USER, ROTATE_USER,
        INTERACT_OBJECT, MANIPULATE_OBJECT_POSITION, MANIPULATE_OBJECT_ROTATION, MANIPULATE_OBJECT_SCALE,
        CREATE_ANNOTATION, DELETE_ANNOTATION,
        TRIGGER_SIMULATION, UPDATE_SIMULATION_PARAM,
        REQUEST_DATA_VISUALIZATION
    }

    private final String id;
    private final String userId;
    private final ActionType type;
    private final String targetObjectId; // ID of object being interacted with/manipulated
    private final Point3D newPosition; // For MOVE_USER, MANIPULATE_OBJECT_POSITION, MANIPULATE_OBJECT_SCALE
    private final Quaternion newRotation; // For ROTATE_USER, MANIPULATE_OBJECT_ROTATION
    private final Map<String, String> additionalParams; // For annotations, simulation triggers, data viz requests

    public UserAction(String userId, ActionType type, String targetObjectId, Point3D newPosition, Quaternion newRotation, Map<String, String> additionalParams) {
        this.id = "action-" + ID_COUNTER.incrementAndGet();
        this.userId = userId;
        this.type = type;
        this.targetObjectId = targetObjectId;
        this.newPosition = newPosition;
        this.newRotation = newRotation;
        this.additionalParams = additionalParams != null ? Collections.unmodifiableMap(new ConcurrentHashMap<>(additionalParams)) : Collections.emptyMap();
    }

    // Getters
    public String getId() { return id; }
    public String getUserId() { return userId; }
    public ActionType getType() { return type; }
    public String getTargetObjectId() { return targetObjectId; }
    public Point3D getNewPosition() { return newPosition; }
    public Quaternion getNewRotation() { return newRotation; }
    public Map<String, String> getAdditionalParams() { return additionalParams; }

    @Override
    public String toString() {
        String details = "";
        switch (type) {
            case MOVE_USER: details = "Pos:" + newPosition; break;
            case ROTATE_USER: details = "Rot:" + newRotation; break;
            case MANIPULATE_OBJECT_POSITION: details = "Obj:" + targetObjectId + ", NewPos:" + newPosition; break;
            case MANIPULATE_OBJECT_ROTATION: details = "Obj:" + targetObjectId + ", NewRot:" + newRotation; break;
            case MANIPULATE_OBJECT_SCALE: details = "Obj:" + targetObjectId + ", NewScale:" + newPosition; break; // NewPosition is used for scale
            case TRIGGER_SIMULATION: details = "Sim:" + targetObjectId + ", Params:" + additionalParams; break;
            case REQUEST_DATA_VISUALIZATION: details = "Viz:" + targetObjectId + ", Config:" + additionalParams; break;
            default: details = "Target:" + targetObjectId + ", Params:" + additionalParams; break;
        }
        return String.format("UserAction[ID:%s, User:%s, Type:%s, %s]", id, userId, type, details);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UserAction userAction = (UserAction) o;
        return Objects.equals(id, userAction.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/SimulationState.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents the current state of an interactive simulation.
 */
public class SimulationState implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private final String simulationType; // e.g., "FluidFlow", "StressAnalysis", "PatientVitals"
    private final String targetObjectId; // The object being simulated (e.g., a pipe, a beam, a patient model)
    private volatile boolean running;
    private volatile double progress; // 0.0 to 1.0
    private final ConcurrentHashMap<String, String> currentParameters; // Dynamic parameters of the simulation
    private final LocalDateTime lastUpdate;

    public SimulationState(String simulationType, String targetObjectId) {
        this.id = "sim-" + ID_COUNTER.incrementAndGet();
        this.simulationType = simulationType;
        this.targetObjectId = targetObjectId;
        this.running = false;
        this.progress = 0.0;
        this.currentParameters = new ConcurrentHashMap<>();
        this.lastUpdate = LocalDateTime.now();
    }

    // Getters
    public String getId() { return id; }
    public String getSimulationType() { return simulationType; }
    public String getTargetObjectId() { return targetObjectId; }
    public boolean isRunning() { return running; }
    public double getProgress() { return progress; }
    public Map<String, String> getCurrentParameters() { return Collections.unmodifiableMap(currentParameters); }
    public LocalDateTime getLastUpdate() { return lastUpdate; }

    // Setters (volatile fields)
    public void setRunning(boolean running) { this.running = running; }
    public void setProgress(double progress) { this.progress = progress; }
    public void setParameter(String key, String value) { currentParameters.put(key, value); }
    public String getParameter(String key) { return currentParameters.get(key); }

    @Override
    public String toString() {
        return String.format("Simulation[ID:%s, Type:%s, Target:%s, Running:%b, Progress:%.1f%%, Params:%s]",
                id, simulationType, targetObjectId, running, progress * 100, currentParameters);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SimulationState that = (SimulationState) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/DataVisualizationConfig.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Configuration for how external data should be visualized as a SharedObject.
 */
public class DataVisualizationConfig implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String name;
    private String dataSourceId; // ID of the external data source (e.g., "patient_monitor_123")
    private String visualizationType; // e.g., "BarChart", "Heatmap", "LineGraph"
    private String targetObjectId; // The SharedObject that will display this visualization
    private final ConcurrentHashMap<String, String> displayProperties; // e.g., "colorGradient", "axisLabels"

    public DataVisualizationConfig(String name, String dataSourceId, String visualizationType, String targetObjectId) {
        this.id = "viz-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.dataSourceId = dataSourceId;
        this.visualizationType = visualizationType;
        this.targetObjectId = targetObjectId;
        this.displayProperties = new ConcurrentHashMap<>();
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public String getDataSourceId() { return dataSourceId; }
    public String getVisualizationType() { return visualizationType; }
    public String getTargetObjectId() { return targetObjectId; }
    public Map<String, String> getDisplayProperties() { return Collections.unmodifiableMap(displayProperties); }

    // Setters
    public void setName(String name) { this.name = name; }
    public void setDisplayProperty(String key, String value) { displayProperties.put(key, value); }
    public String getDisplayProperty(String key) { return displayProperties.get(key); }

    @Override
    public String toString() {
        return String.format("DataViz[ID:%s, Name:'%s', Type:%s, Target:%s, Source:%s]",
                id, name, visualizationType, targetObjectId, dataSourceId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DataVisualizationConfig that = (DataVisualizationConfig) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/model/PlatformState.java ---
package com.siemens.gpt.vrplatform.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The authoritative, centralized state of the entire VR collaboration platform.
 * This object is periodically serialized and sent to clients.
 */
public class PlatformState implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long timestamp; // When this state was generated
    private final Map<String, User> users; // Key: User ID
    private final Map<String, Project> projects; // Key: Project ID
    private final Map<String, VirtualSpace> virtualSpaces; // Key: Space ID
    private final Map<String, SharedObject> sharedObjects; // Key: Object ID
    private final Map<String, SimulationState> simulationStates; // Key: Simulation ID
    private final Map<String, DataVisualizationConfig> dataVisualizationConfigs; // Key: Viz Config ID

    public PlatformState() {
        this.timestamp = System.currentTimeMillis();
        this.users = new ConcurrentHashMap<>();
        this.projects = new ConcurrentHashMap<>();
        this.virtualSpaces = new ConcurrentHashMap<>();
        this.sharedObjects = new ConcurrentHashMap<>();
        this.simulationStates = new ConcurrentHashMap<>();
        this.dataVisualizationConfigs = new ConcurrentHashMap<>();
    }

    // Copy constructor for creating new state snapshots
    public PlatformState(PlatformState other) {
        this.timestamp = System.currentTimeMillis();
        this.users = new ConcurrentHashMap<>(other.users);
        this.projects = new ConcurrentHashMap<>(other.projects);
        this.virtualSpaces = new ConcurrentHashMap<>(other.virtualSpaces);
        this.sharedObjects = new ConcurrentHashMap<>(other.sharedObjects);
        this.simulationStates = new ConcurrentHashMap<>(other.simulationStates);
        this.dataVisualizationConfigs = new ConcurrentHashMap<>(other.dataVisualizationConfigs);
    }

    // Getters (return unmodifiable views)
    public long getTimestamp() { return timestamp; }
    public Map<String, User> getUsers() { return Collections.unmodifiableMap(users); }
    public Map<String, Project> getProjects() { return Collections.unmodifiableMap(projects); }
    public Map<String, VirtualSpace> getVirtualSpaces() { return Collections.unmodifiableMap(virtualSpaces); }
    public Map<String, SharedObject> getSharedObjects() { return Collections.unmodifiableMap(sharedObjects); }
    public Map<String, SimulationState> getSimulationStates() { return Collections.unmodifiableMap(simulationStates); }
    public Map<String, DataVisualizationConfig> getDataVisualizationConfigs() { return Collections.unmodifiableMap(dataVisualizationConfigs); }

    // Methods for internal platform use to modify state
    public void addUser(User user) { users.put(user.getId(), user); }
    public void removeUser(String userId) { users.remove(userId); }
    public void addProject(Project project) { projects.put(project.getId(), project); }
    public void removeProject(String projectId) { projects.remove(projectId); }
    public void addVirtualSpace(VirtualSpace space) { virtualSpaces.put(space.getId(), space); }
    public void removeVirtualSpace(String spaceId) { virtualSpaces.remove(spaceId); }
    public void addSharedObject(SharedObject obj) { sharedObjects.put(obj.getId(), obj); }
    public void removeSharedObject(String objId) { sharedObjects.remove(objId); }
    public void addSimulationState(SimulationState simState) { simulationStates.put(simState.getId(), simState); }
    public void removeSimulationState(String simStateId) { simulationStates.remove(simStateId); }
    public void addDataVisualizationConfig(DataVisualizationConfig config) { dataVisualizationConfigs.put(config.getId(), config); }
    public void removeDataVisualizationConfig(String configId) { dataVisualizationConfigs.remove(configId); }

    @Override
    public String toString() {
        return String.format("PlatformState[Time:%d, Users:%d, Projects:%d, Spaces:%d, Objects:%d, Sims:%d, Vizs:%d]",
                timestamp, users.size(), projects.size(), virtualSpaces.size(), sharedObjects.size(), simulationStates.size(), dataVisualizationConfigs.size());
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/network/MessageBus.java ---
package com.siemens.gpt.vrplatform.network;

import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.UserAction;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

/**
 * A conceptual message bus for distributing platform state updates and collecting user actions.
 * Simulates a publish-subscribe mechanism.
 */
public class MessageBus {
    // Queue for incoming user actions (from clients to server)
    private final BlockingQueue<UserAction> userActionQueue = new LinkedBlockingQueue<>();

    // Map of client IDs to their outgoing PlatformState update queues (from server to clients)
    private final ConcurrentHashMap<String, BlockingQueue<PlatformState>> clientUpdateQueues = new ConcurrentHashMap<>();

    // Server-side listener for user actions
    private Consumer<UserAction> serverActionConsumer;

    public void setServerActionConsumer(Consumer<UserAction> consumer) {
        this.serverActionConsumer = consumer;
    }

    /**
     * Client-side: Sends a user action to the server.
     */
    public void sendUserAction(UserAction action) {
        userActionQueue.offer(action);
        System.out.println("[MessageBus] User action received: " + action.getType() + " from " + action.getUserId());
    }

    /**
     * Server-side: Retrieves user actions for processing.
     */
    public UserAction pollUserAction() {
        return userActionQueue.poll();
    }

    /**
     * Server-side: Registers a client's queue for receiving PlatformState updates.
     */
    public void registerClientForUpdates(String clientId, BlockingQueue<PlatformState> clientQueue) {
        clientUpdateQueues.put(clientId, clientQueue);
        System.out.println("[MessageBus] Client " + clientId + " registered for updates.");
    }

    /**
     * Server-side: Unregisters a client.
     */
    public void unregisterClient(String clientId) {
        clientUpdateQueues.remove(clientId);
        System.out.println("[MessageBus] Client " + clientId + " unregistered.");
    }

    /**
     * Server-side: Broadcasts the latest platform state to all registered clients.
     */
    public void broadcastPlatformState(PlatformState state) {
        for (BlockingQueue<PlatformState> queue : clientUpdateQueues.values()) {
            // Use offer to avoid blocking if a client's queue is full,
            // implying client is slow or disconnected.
            queue.offer(state);
        }
        // System.out.println("[MessageBus] PlatformState broadcasted to " + clientUpdateQueues.size() + " clients."); // Too verbose
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/network/ClientProxy.java ---
package com.siemens.gpt.vrplatform.network;

import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.User;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Server-side representation of a connected VR client.
 * Manages the client's outgoing PlatformState update queue.
 */
public class ClientProxy implements Runnable {
    private final String clientId;
    private final MessageBus messageBus;
    private final BlockingQueue<PlatformState> outgoingQueue = new LinkedBlockingQueue<>();
    private volatile boolean running = true;

    public ClientProxy(String clientId, MessageBus messageBus) {
        this.clientId = clientId;
        this.messageBus = messageBus;
        this.messageBus.registerClientForUpdates(clientId, outgoingQueue);
    }

    public String getClientId() {
        return clientId;
    }

    /**
     * Client-side: Retrieves the latest platform state from its proxy.
     */
    public PlatformState pollPlatformStateUpdate() {
        return outgoingQueue.poll(); // Non-blocking read
    }

    @Override
    public void run() {
        System.out.println("[ClientProxy-" + clientId + "] Started.");
        while (running) {
            try {
                // In a real system, this thread would handle network I/O for this specific client
                // and push PlatformState updates to its actual network connection.
                // For simulation, it just keeps the queue alive.
                TimeUnit.MILLISECONDS.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[ClientProxy-" + clientId + "] Interrupted.");
                running = false;
            }
        }
        messageBus.unregisterClient(clientId);
        System.out.println("[ClientProxy-" + clientId + "] Stopped.");
    }

    public void stop() {
        running = false;
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/network/CollaborationServer.java ---
package com.siemens.gpt.vrplatform.network;

import com.siemens.gpt.vrplatform.core.PlatformCore;
import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.User;
import com.siemens.gpt.vrplatform.model.UserAction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The central Collaboration Server that manages the platform state, processes actions,
 * and synchronizes with VR clients.
 */
public class CollaborationServer implements Runnable {
    private final PlatformCore platformCore;
    private final MessageBus messageBus;
    private final Map<String, ClientProxy> clientProxies = new ConcurrentHashMap<>();
    private final ExecutorService clientProxyExecutor = Executors.newCachedThreadPool();
    private final ScheduledExecutorService platformLoopScheduler = Executors.newSingleThreadScheduledExecutor();

    private volatile boolean running = true;

    public CollaborationServer(PlatformCore platformCore, MessageBus messageBus) {
        this.platformCore = platformCore;
        this.messageBus = messageBus;
        this.messageBus.setServerActionConsumer(this::processUserAction); // Link bus to server
    }

    /**
     * Simulates a client connecting to the server.
     * Creates a User and a ClientProxy for the new connection.
     */
    public ClientProxy connectClient(User user) {
        platformCore.addUser(user);
        ClientProxy proxy = new ClientProxy(user.getId(), messageBus);
        clientProxies.put(user.getId(), proxy);
        clientProxyExecutor.submit(proxy); // Start the client proxy thread
        System.out.println("[CollaborationServer] Client " + user.getId() + " connected.");
        return proxy;
    }

    /**
     * Simulates a client disconnecting.
     */
    public void disconnectClient(String clientId) {
        ClientProxy proxy = clientProxies.remove(clientId);
        if (proxy != null) {
            proxy.stop();
            platformCore.removeUser(clientId);
            System.out.println("[CollaborationServer] Client " + clientId + " disconnected.");
        }
    }

    /**
     * Processes a user action received from the MessageBus.
     */
    private void processUserAction(UserAction action) {
        // This method is called by the MessageBus directly.
        // The PlatformCore will handle the actual state modification.
        platformCore.handleUserAction(action);
    }

    @Override
    public void run() {
        System.out.println("[CollaborationServer] Started. Platform loop running...");
        // Start the main platform loop
        platformLoopScheduler.scheduleAtFixedRate(this::platformLoopTick, 0, 50, TimeUnit.MILLISECONDS); // 20 ticks per second
        while (running) {
            try {
                // The main server thread can do other background tasks or simply wait
                TimeUnit.SECONDS.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[CollaborationServer] Interrupted.");
                running = false;
            }
        }
        System.out.println("[CollaborationServer] Stopped.");
    }

    /**
     * The main platform loop tick.
     * 1. Process all pending user actions.
     * 2. Update platform state based on simulations, external data, etc.
     * 3. Broadcast the new state to all clients.
     */
    private void platformLoopTick() {
        // Process all actions accumulated since last tick
        UserAction action;
        while ((action = messageBus.pollUserAction()) != null) {
            platformCore.handleUserAction(action);
        }

        // Update platform state (simulations, external data, etc.)
        platformCore.updatePlatformState();

        // Broadcast the new state
        messageBus.broadcastPlatformState(platformCore.getCurrentPlatformState());
    }

    public void stop() {
        running = false;
        platformLoopScheduler.shutdown();
        clientProxyExecutor.shutdown();
        try {
            if (!platformLoopScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                platformLoopScheduler.shutdownNow();
            }
            if (!clientProxyExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                clientProxyExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            platformLoopScheduler.shutdownNow();
            clientProxyExecutor.shutdownNow();
        }
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/simulation/SimulationEngine.java ---
package com.siemens.gpt.vrplatform.simulation;

import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.SimulationState;
import com.siemens.gpt.vrplatform.model.SharedObject;
import com.siemens.gpt.vrplatform.model.Point3D;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Conceptual engine for running interactive simulations (e.g., fluid dynamics, stress analysis).
 */
public class SimulationEngine {
    private final Random random = new Random();
    private final Map<String, SimulationState> activeSimulations = new ConcurrentHashMap<>(); // Key: Sim ID

    /**
     * Triggers or updates a simulation.
     * @param simState The simulation state to update.
     * @param platformState The overall platform state (mutable for updates).
     */
    public void updateSimulation(SimulationState simState, PlatformState platformState) {
        if (!simState.isRunning()) {
            // Start simulation
            System.out.println("[SimulationEngine] Starting simulation: " + simState.getSimulationType() + " for " + simState.getTargetObjectId());
            simState.setRunning(true);
            simState.setProgress(0.0);
            simState.setParameter("status", "Initializing");
        }

        // Simulate progress and parameter changes
        simState.setProgress(Math.min(1.0, simState.getProgress() + (random.nextDouble() * 0.05))); // 0-5% progress per tick

        if (simState.getProgress() >= 1.0) {
            simState.setRunning(false);
            simState.setParameter("status", "Completed");
            System.out.println("[SimulationEngine] Simulation " + simState.getId() + " completed.");
        } else {
            simState.setParameter("status", String.format("Running (%.1f%%)", simState.getProgress() * 100));
        }

        // Update properties of the target object based on simulation results
        Optional.ofNullable(platformState.getSharedObjects().get(simState.getTargetObjectId()))
                .ifPresent(targetObject -> {
                    switch (simState.getSimulationType()) {
                        case "FluidFlow":
                            targetObject.setProperty("fluid_level", String.format("%.2f", simState.getProgress()));
                            targetObject.setProperty("fluid_color", simState.getProgress() > 0.8 ? "red" : "blue"); // Change color if near overflow
                            break;
                        case "StressAnalysis":
                            targetObject.setProperty("stress_level", String.format("%.2f", simState.getProgress()));
                            targetObject.setProperty("stress_color", simState.getProgress() > 0.7 ? "orange" : "green"); // Change color for high stress
                            break;
                        case "PatientVitals":
                            // Simulate fluctuating vitals
                            double heartRate = 60 + (simState.getProgress() * 40) + (random.nextGaussian() * 5); // 60-100+ bpm
                            double bloodPressure = 100 + (simState.getProgress() * 50) + (random.nextGaussian() * 10); // 100-150+ mmHg
                            targetObject.setProperty("heart_rate", String.format("%.0f", heartRate));
                            targetObject.setProperty("blood_pressure", String.format("%.0f", bloodPressure));
                            targetObject.setProperty("vitals_status", heartRate > 90 || bloodPressure > 140 ? "ALERT" : "NORMAL");
                            break;
                    }
                });
    }

    public void addSimulation(SimulationState simState) {
        activeSimulations.put(simState.getId(), simState);
    }

    public Map<String, SimulationState> getActiveSimulations() {
        return activeSimulations;
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/simulation/ExternalDataService.java ---
package com.siemens.gpt.vrplatform.simulation;

import com.siemens.gpt.vrplatform.model.DataVisualizationConfig;
import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.SharedObject;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulates an external service providing real-time or historical data.
 */
public class ExternalDataService {
    private final Random random = new Random();
    private final Map<String, Double> currentDataValues = new ConcurrentHashMap<>(); // Key: dataSourceId

    /**
     * Simulates fetching and updating data.
     * @param vizConfig The data visualization configuration.
     * @param platformState The overall platform state (mutable for updates).
     */
    public void updateDataVisualization(DataVisualizationConfig vizConfig, PlatformState platformState) {
        // Simulate fetching new data for the given source
        double newValue = currentDataValues.compute(vizConfig.getDataSourceId(), (k, v) -> {
            if (v == null) return 50.0 + random.nextDouble() * 50.0; // Initial value 50-100
            return Math.max(0, Math.min(100, v + (random.nextGaussian() * 5))); // Fluctuate +/- 5
        });

        // Update properties of the target object based on new data
        Optional.ofNullable(platformState.getSharedObjects().get(vizConfig.getTargetObjectId()))
                .ifPresent(targetObject -> {
                    switch (vizConfig.getVisualizationType()) {
                        case "BarChart":
                            targetObject.setScale(new Point3D(targetObject.getScale().x, newValue / 100.0 * 2.0, targetObject.getScale().z)); // Scale Y based on value
                            targetObject.setProperty("value", String.format("%.1f", newValue));
                            targetObject.setProperty("color", newValue > 80 ? "red" : newValue > 50 ? "yellow" : "green");
                            break;
                        case "Heatmap":
                            targetObject.setProperty("temperature", String.format("%.1f", newValue));
                            targetObject.setProperty("color", newValue > 70 ? "red" : newValue > 40 ? "orange" : "blue");
                            break;
                        case "LineGraph":
                            targetObject.setProperty("latest_reading", String.format("%.1f", newValue));
                            // In a real system, this would update a series of points
                            break;
                    }
                });
    }

    public void addDataSource(String dataSourceId) {
        currentDataValues.put(dataSourceId, 50.0 + random.nextDouble() * 50.0); // Initial value
        System.out.println("[ExternalDataService] Registered data source: " + dataSourceId);
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/core/PlatformCore.java ---
package com.siemens.gpt.vrplatform.core;

import com.siemens.gpt.vrplatform.model.DataVisualizationConfig;
import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.Project;
import com.siemens.gpt.vrplatform.model.Quaternion;
import com.siemens.gpt.vrplatform.model.SharedObject;
import com.siemens.gpt.vrplatform.model.SimulationState;
import com.siemens.gpt.vrplatform.model.User;
import com.siemens.gpt.vrplatform.model.UserAction;
import com.siemens.gpt.vrplatform.model.VirtualSpace;
import com.siemens.gpt.vrplatform.simulation.ExternalDataService;
import com.siemens.gpt.vrplatform.simulation.SimulationEngine;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * The core logic engine for the VR collaboration platform.
 * Manages the authoritative PlatformState, processes user actions,
 * and integrates with simulation and data services.
 */
public class PlatformCore {
    private volatile PlatformState currentPlatformState; // The authoritative platform state
    private final SimulationEngine simulationEngine;
    private final ExternalDataService externalDataService;

    public PlatformCore() {
        this.currentPlatformState = new PlatformState();
        this.simulationEngine = new SimulationEngine();
        this.externalDataService = new ExternalDataService();
        initializePlatform();
    }

    private void initializePlatform() {
        // --- Projects ---
        Project healthcareProject = new Project("Hospital Wing Design", "Collaborative design of a new hospital wing.", "Healthcare");
        Project engineProject = new Project("Next-Gen Engine Assembly", "Designing and simulating a new engine assembly line.", "Engineering");
        Project productDesignProject = new Project("Smartwatch Concept", "Collaborative design and prototyping of a new smartwatch.", "Design");
        currentPlatformState.addProject(healthcareProject);
        currentPlatformState.addProject(engineProject);
        currentPlatformState.addProject(productDesignProject);

        // --- Virtual Spaces ---
        VirtualSpace surgeryRoom = new VirtualSpace("Operating Room 1", healthcareProject.getId(), "models/surgery_room.gltf");
        VirtualSpace engineBay = new VirtualSpace("Engine Assembly Line", engineProject.getId(), "models/engine_bay.gltf");
        VirtualSpace designStudio = new VirtualSpace("Design Studio", productDesignProject.getId(), "models/design_studio.gltf");
        currentPlatformState.addVirtualSpace(surgeryRoom);
        currentPlatformState.addVirtualSpace(engineBay);
        currentPlatformState.addVirtualSpace(designStudio);
        healthcareProject.addVirtualSpace(surgeryRoom.getId());
        engineProject.addVirtualSpace(engineBay.getId());
        productDesignProject.addVirtualSpace(designStudio.getId());

        // --- Shared Objects ---
        // Healthcare: Patient monitor visualization
        SharedObject patientMonitor = new SharedObject("Patient Vitals", SharedObject.ObjectType.DATA_VISUALIZATION, "models/monitor_screen.gltf",
                new Point3D(2, 1.5, -3), Quaternion.identity(), new Point3D(1, 1, 1), surgeryRoom.getId());
        currentPlatformState.addSharedObject(patientMonitor);
        surgeryRoom.addSharedObject(patientMonitor.getId());
        externalDataService.addDataSource("patient_vitals_OR1");
        DataVisualizationConfig vitalsViz = new DataVisualizationConfig("OR1 Vitals", "patient_vitals_OR1", "LineGraph", patientMonitor.getId());
        currentPlatformState.addDataVisualizationConfig(vitalsViz);

        // Healthcare: Surgical simulation element
        SharedObject surgicalTool = new SharedObject("Surgical Scalpel", SharedObject.ObjectType.TOOL, "models/scalpel.gltf",
                new Point3D(2.5, 1.2, -2.5), Quaternion.identity(), new Point3D(0.1, 0.1, 0.1), surgeryRoom.getId());
        currentPlatformState.addSharedObject(surgicalTool);
        surgeryRoom.addSharedObject(surgicalTool.getId());
        SimulationState surgerySim = new SimulationState("SurgicalProcedure", surgicalTool.getId());
        currentPlatformState.addSimulationState(surgerySim);
        simulationEngine.addSimulation(surgerySim);

        // Engineering: Engine model
        SharedObject engineModel = new SharedObject("Jet Engine Model", SharedObject.ObjectType.MODEL_3D, "models/jet_engine.gltf",
                new Point3D(0, 0, 0), Quaternion.identity(), new Point3D(1, 1, 1), engineBay.getId());
        currentPlatformState.addSharedObject(engineModel);
        engineBay.addSharedObject(engineModel.getId());
        SimulationState stressSim = new SimulationState("StressAnalysis", engineModel.getId());
        currentPlatformState.addSimulationState(stressSim);
        simulationEngine.addSimulation(stressSim);

        // Design: Smartwatch prototype
        SharedObject smartwatchPrototype = new SharedObject("Smartwatch Prototype", SharedObject.ObjectType.MODEL_3D, "models/smartwatch.gltf",
                new Point3D(0, 1.2, 0), Quaternion.identity(), new Point3D(0.2, 0.2, 0.2), designStudio.getId());
        currentPlatformState.addSharedObject(smartwatchPrototype);
        designStudio.addSharedObject(smartwatchPrototype.getId());

        System.out.println("[PlatformCore] Initialized VR platform with projects, spaces, and objects.");
    }

    public PlatformState getCurrentPlatformState() {
        // Return a copy to prevent external modification of the authoritative state
        return new PlatformState(currentPlatformState);
    }

    public void addUser(User user) {
        currentPlatformState.addUser(user);
        // Place new user in a default space (e.g., first space of first project)
        currentPlatformState.getVirtualSpaces().values().stream().findFirst()
                .ifPresent(space -> user.setCurrentVirtualSpaceId(space.getId()));
        System.out.println("[PlatformCore] User " + user.getName() + " joined the platform.");
    }

    public void removeUser(String userId) {
        currentPlatformState.removeUser(userId);
        System.out.println("[PlatformCore] User " + userId + " left the platform.");
    }

    /**
     * Handles a user action, updating the platform state accordingly.
     * This method is called by the CollaborationServer.
     */
    public void handleUserAction(UserAction action) {
        // Create a temporary mutable state for processing actions
        PlatformState mutableState = new PlatformState(currentPlatformState);
        User user = mutableState.getUsers().get(action.getUserId());

        if (user == null) {
            System.err.println("[PlatformCore] Action from unknown user: " + action.getUserId());
            return;
        }

        switch (action.getType()) {
            case MOVE_USER:
                if (action.getNewPosition() != null) {
                    user.setPosition(action.getNewPosition());
                }
                break;
            case ROTATE_USER:
                if (action.getNewRotation() != null) {
                    user.setRotation(action.getNewRotation());
                }
                break;
            case MANIPULATE_OBJECT_POSITION:
                Optional.ofNullable(mutableState.getSharedObjects().get(action.getTargetObjectId()))
                        .ifPresent(obj -> obj.setPosition(action.getNewPosition()));
                break;
            case MANIPULATE_OBJECT_ROTATION:
                Optional.ofNullable(mutableState.getSharedObjects().get(action.getTargetObjectId()))
                        .ifPresent(obj -> obj.setRotation(action.getNewRotation()));
                break;
            case MANIPULATE_OBJECT_SCALE:
                Optional.ofNullable(mutableState.getSharedObjects().get(action.getTargetObjectId()))
                        .ifPresent(obj -> obj.setScale(action.getNewPosition())); // NewPosition is used for scale
                break;
            case CREATE_ANNOTATION:
                // Create a new SharedObject of type ANNOTATION
                String annotationText = action.getAdditionalParams().getOrDefault("text", "New Annotation");
                SharedObject annotation = new SharedObject("Annotation by " + user.getName(), SharedObject.ObjectType.ANNOTATION,
                        null, action.getNewPosition(), Quaternion.identity(), new Point3D(1,1,1), user.getCurrentVirtualSpaceId());
                annotation.setProperty("text", annotationText);
                mutableState.addSharedObject(annotation);
                Optional.ofNullable(mutableState.getVirtualSpaces().get(user.getCurrentVirtualSpaceId()))
                        .ifPresent(space -> space.addSharedObject(annotation.getId()));
                System.out.println("[PlatformCore] User " + user.getName() + " created annotation: " + annotationText);
                break;
            case TRIGGER_SIMULATION:
                // Find target simulation and start/update it
                Optional.ofNullable(mutableState.getSimulationStates().get(action.getTargetObjectId()))
                        .ifPresent(sim -> {
                            sim.setRunning(true);
                            sim.setProgress(0.0); // Reset on trigger
                            action.getAdditionalParams().forEach(sim::setParameter);
                            System.out.println("[PlatformCore] User " + user.getName() + " triggered simulation: " + sim.getSimulationType());
                        });
                break;
            case REQUEST_DATA_VISUALIZATION:
                // Find target data viz config and update its properties
                Optional.ofNullable(mutableState.getDataVisualizationConfigs().get(action.getTargetObjectId()))
                        .ifPresent(viz -> {
                            action.getAdditionalParams().forEach(viz::setDisplayProperty);
                            System.out.println("[PlatformCore] User " + user.getName() + " requested data viz update for: " + viz.getName());
                        });
                break;
            default:
                System.out.println("[PlatformCore] Unhandled action type: " + action.getType());
        }

        // After processing, update the authoritative state
        this.currentPlatformState = mutableState;
    }

    /**
     * Updates the platform state based on ongoing simulations, external data feeds, etc.
     * This method is called periodically by the CollaborationServer's platform loop.
     */
    public void updatePlatformState() {
        // Create a temporary mutable state for processing
        PlatformState mutableState = new PlatformState(currentPlatformState);

        // 1. Update active simulations
        mutableState.getSimulationStates().values().stream()
                .filter(SimulationState::isRunning)
                .forEach(simState -> simulationEngine.updateSimulation(simState, mutableState));

        // 2. Update data visualizations from external data
        mutableState.getDataVisualizationConfigs().values()
                .forEach(vizConfig -> externalDataService.updateDataVisualization(vizConfig, mutableState));

        // After all updates, replace the authoritative state
        this.currentPlatformState = mutableState;
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/VRPlatformApp.java ---
package com.siemens.gpt.vrplatform;

import com.siemens.gpt.vrplatform.core.PlatformCore;
import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.Point3D;
import com.siemens.gpt.vrplatform.model.Quaternion;
import com.siemens.gpt.vrplatform.model.SharedObject;
import com.siemens.gpt.vrplatform.model.User;
import com.siemens.gpt.vrplatform.model.UserAction;
import com.siemens.gpt.vrplatform.network.ClientProxy;
import com.siemens.gpt.vrplatform.network.CollaborationServer;
import com.siemens.gpt.vrplatform.network.MessageBus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Main application class to set up and run the immersive VR platform simulation.
 */
public class VRPlatformApp {

    public static void main(String[] args) {
        System.out.println("--- Starting Immersive VR Platform Simulation ---");

        // 1. Initialize Core Components
        PlatformCore platformCore = new PlatformCore();
        MessageBus messageBus = new MessageBus();
        CollaborationServer collaborationServer = new CollaborationServer(platformCore, messageBus);

        // 2. Start the Collaboration Server in a separate thread
        ExecutorService serverExecutor = Executors.newSingleThreadExecutor();
        serverExecutor.submit(collaborationServer);

        // 3. Simulate multiple VR Clients connecting
        List<VRClientSimulator> clients = new ArrayList<>();
        ExecutorService clientExecutor = Executors.newCachedThreadPool();

        try {
            // Give server a moment to start
            TimeUnit.SECONDS.sleep(1);

            // Client 1: Dr. Anya Sharma (Healthcare)
            User anya = new User("Dr. Anya Sharma", "Surgeon", new Point3D(0, 1.7, 0));
            ClientProxy anyaProxy = collaborationServer.connectClient(anya);
            VRClientSimulator clientAnya = new VRClientSimulator(anya, anyaProxy, messageBus, platformCore);
            clients.add(clientAnya);
            clientExecutor.submit(clientAnya);

            // Client 2: Eng. Ben Carter (Engineering)
            User ben = new User("Eng. Ben Carter", "Mechanical Engineer", new Point3D(0, 1.8, 0));
            ClientProxy benProxy = collaborationServer.connectClient(ben);
            VRClientSimulator clientBen = new VRClientSimulator(ben, benProxy, messageBus, platformCore);
            clients.add(clientBen);
            clientExecutor.submit(clientBen);

            // Client 3: Arch. Chloe Davis (Design)
            User chloe = new User("Arch. Chloe Davis", "Architect", new Point3D(0, 1.6, 0));
            ClientProxy chloeProxy = collaborationServer.connectClient(chloe);
            VRClientSimulator clientChloe = new VRClientSimulator(chloe, chloeProxy, messageBus, platformCore);
            clients.add(clientChloe);
            clientExecutor.submit(clientChloe);


            System.out.println("\n--- Simulation Running ---");
            System.out.println("Clients will move, interact, and collaborate. Watch for real-time updates!");
            System.out.println("Press Ctrl+C to stop the simulation.");

            // Let the simulation run for a while
            TimeUnit.SECONDS.sleep(60); // Run for 60 seconds

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Simulation interrupted.");
        } finally {
            // 4. Graceful Shutdown
            System.out.println("\n--- Shutting down Simulation ---");
            clients.forEach(VRClientSimulator::stop);
            clientExecutor.shutdown();
            collaborationServer.stop();
            serverExecutor.shutdown();

            try {
                if (!clientExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                    System.err.println("Client simulators did not terminate in time.");
                    clientExecutor.shutdownNow();
                }
                if (!serverExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                    System.err.println("Collaboration server did not terminate in time.");
                    serverExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("Shutdown process interrupted.");
                clientExecutor.shutdownNow();
                serverExecutor.shutdownNow();
            }
            System.out.println("--- Immersive VR Platform Simulation Finished ---");
        }
    }
}

// --- src/main/java/com/siemens/gpt/vrplatform/VRClientSimulator.java ---
package com.siemens.gpt.vrplatform;

import com.siemens.gpt.vrplatform.core.PlatformCore;
import com.siemens.gpt.vrplatform.model.PlatformState;
import com.siemens.gpt.vrplatform.model.Point3D;
import com.siemens.gpt.vrplatform.model.Quaternion;
import com.siemens.gpt.vrplatform.model.SharedObject;
import com.siemens.gpt.vrplatform.model.SimulationState;
import com.siemens.gpt.vrplatform.model.User;
import com.siemens.gpt.vrplatform.model.UserAction;
import com.siemens.gpt.vrplatform.network.ClientProxy;
import com.siemens.gpt.vrplatform.network.MessageBus;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Simulates a VR client device.
 * Connects to the CollaborationServer, sends user actions, and processes PlatformState updates.
 */
public class VRClientSimulator implements Runnable {
    private final User localUser;
    private final ClientProxy clientProxy;
    private final MessageBus messageBus;
    private final PlatformCore platformCore; // For accessing initial state to find object IDs
    private volatile PlatformState currentClientPlatformState; // Client's local copy of the platform state
    private final Random random = new Random();
    private volatile boolean running = true;

    public VRClientSimulator(User localUser, ClientProxy clientProxy, MessageBus messageBus, PlatformCore platformCore) {
        this.localUser = localUser;
        this.clientProxy = clientProxy;
        this.messageBus = messageBus;
        this.platformCore = platformCore;
        this.currentClientPlatformState = new PlatformState(); // Initialize with empty state
    }

    @Override
    public void run() {
        System.out.println("[Client-" + localUser.getName() + "] Started.");
        while (running) {
            try {
                // 1. Process incoming PlatformState updates from the server
                PlatformState latestState = clientProxy.pollPlatformStateUpdate();
                if (latestState != null) {
                    processPlatformStateUpdate(latestState);
                }

                // 2. Simulate user actions based on role
                simulateUserAction();

                TimeUnit.MILLISECONDS.sleep(random.nextInt(200) + 100); // Act every 0.1 to 0.3 seconds
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[Client-" + localUser.getName() + "] Interrupted.");
                running = false;
            }
        }
        System.out.println("[Client-" + localUser.getName() + "] Stopped.");
    }

    private void processPlatformStateUpdate(PlatformState newState) {
        this.currentClientPlatformState = newState; // Update local state
        // In a real client, this would trigger rendering updates, UI changes, etc.
        // System.out.println("[Client-" + localUser.getName() + "] Received PlatformState update. Objects: " + newState.getSharedObjects().size());

        // Example: Display relevant simulation status or data visualization updates
        newState.getSimulationStates().values().stream()
                .filter(sim -> localUser.getCurrentVirtualSpaceId() != null &&
                                newState.getSharedObjects().get(sim.getTargetObjectId()) != null &&
                                newState.getSharedObjects().get(sim.getTargetObjectId()).getVirtualSpaceId().equals(localUser.getCurrentVirtualSpaceId()))
                .filter(SimulationState::isRunning)
                .forEach(sim -> System.out.println("[Client-" + localUser.getName() + "] Sim Update: " + sim.getSimulationType() + " " + sim.getParameter("status")));

        newState.getDataVisualizationConfigs().values().stream()
                .filter(viz -> localUser.getCurrentVirtualSpaceId() != null &&
                                newState.getSharedObjects().get(viz.getTargetObjectId()) != null &&
                                newState.getSharedObjects().get(viz.getTargetObjectId()).getVirtualSpaceId().equals(localUser.getCurrentVirtualSpaceId()))
                .forEach(viz -> {
                    SharedObject targetObj = newState.getSharedObjects().get(viz.getTargetObjectId());
                    System.out.println("[Client-" + localUser.getName() + "] Data Viz Update: " + viz.getName() + " -> Value: " + targetObj.getProperty("value"));
                });
    }

    private void simulateUserAction() {
        // Simulate movement within the current space
        if (random.nextDouble() < 0.1) { // 10% chance to move
            Point3D currentPos = localUser.getPosition();
            Point3D newPos = new Point3D(currentPos.x + (random.nextDouble() * 0.5 - 0.25), // +/- 0.25m
                                         currentPos.y, // Assume no vertical movement for simplicity
                                         currentPos.z + (random.nextDouble() * 0.5 - 0.25));
            messageBus.sendUserAction(new UserAction(localUser.getId(), UserAction.ActionType.MOVE_USER, null, newPos, null, null));
            localUser.setPosition(newPos); // Update local user position immediately for responsiveness
        }

        // Simulate role-specific actions
        switch (localUser.getRole()) {
            case "Surgeon":
                simulateSurgeonActions();
                break;
            case "Mechanical Engineer":
                simulateEngineerActions();
                break;
            case "Architect":
                simulateArchitectActions();
                break;
        }
    }

    private void simulateSurgeonActions() {
        // Find relevant objects in current space
        Optional<SharedObject> patientMonitorOpt = currentClientPlatformState.getSharedObjects().values().stream()
                .filter(obj -> obj.getVirtualSpaceId().equals(localUser.getCurrentVirtualSpaceId()))
                .filter(obj -> obj.getName().equals("Patient Vitals"))
                .findFirst();

        Optional<SharedObject> surgicalToolOpt = currentClientPlatformState.getSharedObjects().values().stream()
                .filter(obj -> obj.getVirtualSpaceId().equals(localUser.getCurrentVirtualSpaceId()))
                .filter(obj -> obj.getName().equals("Surgical Scalpel"))
                .findFirst();

        Optional<SimulationState> surgerySimOpt = currentClientPlatformState.getSimulationStates().values().stream()
                .filter(sim -> sim.getSimulationType().equals("SurgicalProcedure"))
                .findFirst();

        if (patientMonitorOpt.isPresent() && random.nextDouble() < 0.05) { // 5% chance to request data viz update
            messageBus.sendUserAction(new UserAction(localUser.getId(), UserAction.ActionType.REQUEST_DATA_VISUALIZATION,
                    currentClientPlatformState.getDataVisualizationConfigs().values().stream()
                            .filter(viz -> viz.getTargetObjectId().equals(patientMonitorOpt.get().getId()))
                            .findFirst().map(viz -> viz.getId()).orElse(null),
                    null, null, Map.of("detail_level", "high")));
        }

        if (surgicalToolOpt.isPresent() && surgerySimOpt.isPresent() && !surgerySimOpt.get().isRunning() && random.nextDouble() < 0.1) { // 10% chance to start surgery sim
            messageBus.sendUserAction(new UserAction(localUser.getId(), UserAction.ActionType.TRIGGER_SIMULATION,
                    surgerySimOpt.get().getId(), null, null, Map.of("procedure", "appendectomy")));
        }
    }

    private void simulateEngineerActions() {
        Optional<SharedObject> engineModelOpt = currentClientPlatformState.getSharedObjects().values().stream()
                .filter(obj -> obj.getVirtualSpaceId().equals(localUser.getCurrentVirtualSpaceId()))
                .filter(obj -> obj.getName().equals("Jet Engine Model"))
                .findFirst();

        Optional<SimulationState> stressSimOpt = currentClientPlatformState.getSimulationStates().values().stream()
                .filter(sim -> sim.getSimulationType().equals("StressAnalysis"))
                .findFirst();

        if (engineModelOpt.isPresent()) {
            if (random.nextDouble() < 0.08) { // 8% chance to manipulate model
                Point3D currentPos = engineModelOpt.get().getPosition();
                messageBus.sendUserAction(new UserAction(localUser.getId(), UserAction.ActionType.MANIPULATE_OBJECT_POSITION,
                        engineModelOpt.get().getId(), new Point3D(currentPos.x + (random.nextDouble() * 0.1 - 0.05), currentPos.y, currentPos.z), null, null));
            }
            if (stressSimOpt.isPresent() && !stressSimOpt.get().isRunning() && random.nextDouble() < 0.1) { // 10% chance to run stress sim
                messageBus.sendUserAction(new UserAction(localUser.getId(), UserAction.ActionType.TRIGGER_SIMULATION,
                        stressSimOpt.get().getId(), null, null, Map.of("load_factor", "1.5", "material", "titanium")));
            }
        }
    }

    private void simulateArchitectActions() {
        Optional<SharedObject> smartwatchPrototypeOpt = currentClientPlatformState.getSharedObjects().values().stream()
                .filter(obj -> obj.getVirtualSpaceId().equals(localUser.getCurrentVirtualSpaceId()))
                .filter(obj -> obj.getName().equals("Smartwatch Prototype"))
                .findFirst();

        if (smartwatchPrototypeOpt.isPresent()) {
            if (random.nextDouble() < 0.1) { // 10% chance to scale prototype
                Point3D currentScale = smartwatchPrototypeOpt.get().getScale();
                messageBus.sendUserAction(new UserAction(localUser.getId(), UserAction.ActionType.MANIPULATE_OBJECT_SCALE,
                        smartwatchPrototypeOpt.get().getId(), new Point3D(currentScale.x * (1 + (random.nextDouble() * 0.1 - 0.05)), currentScale.y, currentScale.z), null, null));
            }
            if (random.nextDouble() < 0.05) { // 5% chance to add annotation
                messageBus.sendUserAction(new UserAction(localUser.getId(), UserAction.ActionType.CREATE_ANNOTATION,
                        null, new Point3D(localUser.getPosition().x + 0.5, localUser.getPosition().y + 0.5, localUser.getPosition().z), null,
                        Map.of("text", localUser.getName() + ": Consider changing color scheme here.")));
            }
        }
    }

    public void stop() {
        running = false;
        clientProxy.stop(); // Tell the server-side proxy to stop its thread
    }
}