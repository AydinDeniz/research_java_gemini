import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

// --- 1. Utility Classes ---

/**
 * Represents a 2D vector for position.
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

    public double distanceTo(Vector2D other) {
        return Math.sqrt(Math.pow(this.x - other.x, 2) + Math.pow(this.y - other.y, 2));
    }

    @Override
    public String toString() {
        return String.format("(%.1f,%.1f)", x, y);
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
 * Interface for any object that has a unique ID.
 */
interface Identifiable {
    String getId();
    Vector2D getPosition();
}

/**
 * Manages the simulation time.
 */
class SimulatedTime {
    private long currentMillis; // Current simulation time in milliseconds

    public SimulatedTime() {
        this.currentMillis = 0;
    }

    public void advance(long milliseconds) {
        this.currentMillis += milliseconds;
    }

    public LocalDateTime getCurrentDateTime() {
        // For simplicity, map simulation start to a fixed real-world time
        // and add simulation milliseconds.
        // In a real app, you might use a specific epoch or adjust for time zones.
        return LocalDateTime.of(2023, 1, 1, 0, 0).plusNanos(currentMillis * 1_000_000L);
    }

    public long getCurrentMillis() {
        return currentMillis;
    }

    @Override
    public String toString() {
        return getCurrentDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}

// --- 2. City Data Hub ---

/**
 * Represents a piece of data collected by a sensor.
 */
class SensorData {
    private String sensorId;
    private LocalDateTime timestamp;
    private String type; // e.g., "TRAFFIC_COUNT", "ENERGY_CONSUMPTION", "WASTE_LEVEL"
    private double value;
    private String unit; // e.g., "vehicles/min", "kWh", "%"

    public SensorData(String sensorId, LocalDateTime timestamp, String type, double value, String unit) {
        this.sensorId = sensorId;
        this.timestamp = timestamp;
        this.type = type;
        this.value = value;
        this.unit = unit;
    }

    public String getSensorId() { return sensorId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getType() { return type; }
    public double getValue() { return value; }
    public String getUnit() { return unit; }

    @Override
    public String toString() {
        return String.format("Sensor: %s, Type: %s, Value: %.1f %s, Time: %s",
                sensorId, type, value, unit, timestamp.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
    }
}

/**
 * Central repository for all sensor data in the city.
 * Acts as a data broker for various management systems.
 */
class CityDataHub {
    private Map<String, List<SensorData>> dataStore; // sensorId -> List of historical data points

    public CityDataHub() {
        this.dataStore = new ConcurrentHashMap<>();
    }

    public void publishData(SensorData data) {
        dataStore.computeIfAbsent(data.getSensorId(), k -> new ArrayList<>()).add(data);
        // Keep history manageable (e.g., last 100 data points per sensor)
        List<SensorData> sensorHistory = dataStore.get(data.getSensorId());
        if (sensorHistory.size() > 100) {
            dataStore.put(data.getSensorId(), sensorHistory.subList(sensorHistory.size() - 100, sensorHistory.size()));
        }
        // System.out.println("[DataHub] Published: " + data);
    }

    public List<SensorData> getDataBySensorId(String sensorId) {
        return Collections.unmodifiableList(dataStore.getOrDefault(sensorId, Collections.emptyList()));
    }

    public Optional<SensorData> getLatestData(String sensorId) {
        List<SensorData> history = dataStore.getOrDefault(sensorId, Collections.emptyList());
        if (history.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(history.get(history.size() - 1));
    }

    public List<SensorData> getAllLatestDataByType(String type) {
        return dataStore.values().stream()
                .flatMap(Collection::stream)
                .filter(data -> data.getType().equals(type))
                .collect(Collectors.groupingBy(SensorData::getSensorId,
                        Collectors.reducing((a, b) -> b.getTimestamp().isAfter(a.getTimestamp()) ? b : a)))
                .values().stream()
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }
}

// --- 3. IoT Devices (Sensors) ---

abstract class Sensor implements Identifiable {
    protected String id;
    protected Vector2D position;
    protected CityDataHub dataHub;
    protected String type; // e.g., "TRAFFIC", "ENERGY"

    public Sensor(String id, Vector2D position, CityDataHub dataHub, String type) {
        this.id = id;
        this.position = position;
        this.dataHub = dataHub;
        this.type = type;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    public String getType() { return type; }

    public abstract void collectAndPublish(SimulatedTime time, SmartCity city);

    @Override
    public String toString() {
        return String.format("%s Sensor %s at %s", type, id, position);
    }
}

class TrafficSensor extends Sensor {
    private double detectionRadius; // How far it can detect vehicles

    public TrafficSensor(String id, Vector2D position, CityDataHub dataHub, double detectionRadius) {
        super(id, position, dataHub, "TRAFFIC");
        this.detectionRadius = detectionRadius;
    }

    @Override
    public void collectAndPublish(SimulatedTime time, SmartCity city) {
        long vehicleCount = city.getVehicles().stream()
                .filter(v -> v.getPosition().distanceTo(this.position) < detectionRadius)
                .count();
        dataHub.publishData(new SensorData(id, time.getCurrentDateTime(), "TRAFFIC_COUNT", vehicleCount, "vehicles"));
    }
}

class EnergySensor extends Sensor {
    private Identifiable monitoredObject; // e.g., a Building or PowerGenerator

    public EnergySensor(String id, Vector2D position, CityDataHub dataHub, Identifiable monitoredObject) {
        super(id, position, dataHub, "ENERGY");
        this.monitoredObject = monitoredObject;
    }

    @Override
    public void collectAndPublish(SimulatedTime time, SmartCity city) {
        if (monitoredObject instanceof Building) {
            dataHub.publishData(new SensorData(id, time.getCurrentDateTime(), "ENERGY_CONSUMPTION", ((Building) monitoredObject).getCurrentConsumption(), "kWh"));
        } else if (monitoredObject instanceof PowerGenerator) {
            dataHub.publishData(new SensorData(id, time.getCurrentDateTime(), "ENERGY_GENERATION", ((PowerGenerator) monitoredObject).getCurrentGeneration(), "kWh"));
        }
    }
}

class WasteLevelSensor extends Sensor {
    private SmartWasteBin monitoredBin;

    public WasteLevelSensor(String id, Vector2D position, CityDataHub dataHub, SmartWasteBin monitoredBin) {
        super(id, position, dataHub, "WASTE_LEVEL");
        this.monitoredBin = monitoredBin;
    }

    @Override
    public void collectAndPublish(SimulatedTime time, SmartCity city) {
        dataHub.publishData(new SensorData(id, time.getCurrentDateTime(), "WASTE_LEVEL", monitoredBin.getFillLevelPercent(), "%"));
    }
}

class EnvironmentalSensor extends Sensor {
    public EnvironmentalSensor(String id, Vector2D position, CityDataHub dataHub) {
        super(id, position, dataHub, "ENVIRONMENTAL");
    }

    @Override
    public void collectAndPublish(SimulatedTime time, SmartCity city) {
        // Simulate some environmental data
        double airQualityIndex = 30 + (new Random().nextDouble() * 70); // 30-100
        double noiseLevelDb = 40 + (new Random().nextDouble() * 40); // 40-80 dB
        dataHub.publishData(new SensorData(id + "_AQI", time.getCurrentDateTime(), "AIR_QUALITY", airQualityIndex, "AQI"));
        dataHub.publishData(new SensorData(id + "_NOISE", time.getCurrentDateTime(), "NOISE_LEVEL", noiseLevelDb, "dB"));
    }
}

// --- 4. City Infrastructure Components ---

// Transportation
class RoadSegment implements Identifiable {
    private String id;
    private Vector2D start;
    private Vector2D end;
    private double length;
    private int capacity; // Max vehicles it can ideally handle
    private double currentCongestion; // 0.0 - 1.0

    public RoadSegment(String id, Vector2D start, Vector2D end, int capacity) {
        this.id = id;
        this.start = start;
        this.end = end;
        this.length = start.distanceTo(end);
        this.capacity = capacity;
        this.currentCongestion = 0.0;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return new Vector2D((start.x + end.x) / 2, (start.y + end.y) / 2); } // Center point
    public Vector2D getStart() { return start; }
    public Vector2D getEnd() { return end; }
    public double getLength() { return length; }
    public int getCapacity() { return capacity; }
    public double getCurrentCongestion() { return currentCongestion; }
    public void setCurrentCongestion(double currentCongestion) { this.currentCongestion = currentCongestion; }

    @Override
    public String toString() {
        return String.format("Road %s: %s to %s (Congestion: %.0f%%)", id, start, end, currentCongestion * 100);
    }
}

class TrafficLight implements Identifiable {
    enum State { RED, GREEN }
    private String id;
    private Vector2D position;
    private State state;
    private long lastStateChangeTime; // Simulation time
    private long greenDurationMs;
    private long redDurationMs;

    public TrafficLight(String id, Vector2D position, State initialState, long greenDurationMs, long redDurationMs) {
        this.id = id;
        this.position = position;
        this.state = initialState;
        this.lastStateChangeTime = 0;
        this.greenDurationMs = greenDurationMs;
        this.redDurationMs = redDurationMs;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    public State getState() { return state; }
    public void setState(State state) { this.state = state; } // Controlled by TMS
    public long getGreenDurationMs() { return greenDurationMs; }
    public long getRedDurationMs() { return redDurationMs; }
    public void setGreenDurationMs(long greenDurationMs) { this.greenDurationMs = greenDurationMs; }
    public void setRedDurationMs(long redDurationMs) { this.redDurationMs = redDurationMs; }

    public void update(SimulatedTime time) {
        if (lastStateChangeTime == 0) {
            lastStateChangeTime = time.getCurrentMillis();
            return;
        }

        long elapsed = time.getCurrentMillis() - lastStateChangeTime;
        if (state == State.GREEN && elapsed >= greenDurationMs) {
            state = State.RED;
            lastStateChangeTime = time.getCurrentMillis();
        } else if (state == State.RED && elapsed >= redDurationMs) {
            state = State.GREEN;
            lastStateChangeTime = time.getCurrentMillis();
        }
    }

    @Override
    public String toString() {
        return String.format("Traffic Light %s at %s: %s", id, position, state);
    }
}

class Vehicle implements Identifiable {
    private String id;
    private Vector2D position;
    private double speed; // m/s
    private double heading; // radians
    private RoadSegment currentRoad;
    private TrafficLight approachingLight; // null if none
    private double distanceToLight;

    public Vehicle(String id, Vector2D position, double speed, double heading, RoadSegment initialRoad) {
        this.id = id;
        this.position = position;
        this.speed = speed;
        this.heading = heading;
        this.currentRoad = initialRoad;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    public double getSpeed() { return speed; }
    public RoadSegment getCurrentRoad() { return currentRoad; }
    public void setCurrentRoad(RoadSegment currentRoad) { this.currentRoad = currentRoad; }

    public void update(double deltaTimeSeconds, SmartCity city) {
        // Simple movement logic
        // Check for approaching traffic lights
        approachingLight = city.getTrafficLights().stream()
                .filter(tl -> tl.getPosition().distanceTo(position) < 20) // Within 20m
                .min(Comparator.comparingDouble(tl -> tl.getPosition().distanceTo(position)))
                .orElse(null);

        if (approachingLight != null) {
            distanceToLight = approachingLight.getPosition().distanceTo(position);
            if (approachingLight.getState() == TrafficLight.State.RED && distanceToLight < 10) { // Stop if red and close
                speed = 0;
            } else {
                speed = 10; // Resume speed
            }
        } else {
            speed = 10; // Default speed
        }

        double dx = speed * Math.cos(heading) * deltaTimeSeconds;
        double dy = speed * Math.sin(heading) * deltaTimeSeconds;
        position = position.add(new Vector2D(dx, dy));

        // Simulate changing roads (very basic: if past end of current road, pick a new one)
        if (position.distanceTo(currentRoad.getEnd()) < 5) { // Within 5m of end
            List<RoadSegment> nextRoads = city.getRoadNetwork().stream()
                    .filter(r -> r.getStart().equals(currentRoad.getEnd()))
                    .collect(Collectors.toList());
            if (!nextRoads.isEmpty()) {
                currentRoad = nextRoads.get(new Random().nextInt(nextRoads.size()));
                // Update heading to new road direction
                double angle = Math.atan2(currentRoad.getEnd().y - currentRoad.getStart().y,
                                          currentRoad.getEnd().x - currentRoad.getStart().x);
                heading = angle;
                position = currentRoad.getStart(); // Snap to start of new road
            }
        }
    }

    @Override
    public String toString() {
        return String.format("Vehicle %s at %s (Speed: %.1fm/s, Road: %s)", id, position, speed, currentRoad.getId());
    }
}

// Energy
class Building implements Identifiable {
    private String id;
    private Vector2D position;
    private double baseConsumption; // kWh per simulation step
    private double currentConsumption; // Actual consumption, can fluctuate

    public Building(String id, Vector2D position, double baseConsumption) {
        this.id = id;
        this.position = position;
        this.baseConsumption = baseConsumption;
        this.currentConsumption = baseConsumption;
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    public double getBaseConsumption() { return baseConsumption; }
    public double getCurrentConsumption() { return currentConsumption; }
    public void setCurrentConsumption(double currentConsumption) { this.currentConsumption = currentConsumption; }

    public void update(double deltaTimeSeconds) {
        // Simulate fluctuating demand
        currentConsumption = baseConsumption * (1.0 + (new Random().nextDouble() * 0.2 - 0.1)); // +/- 10%
    }

    @Override
    public String toString() {
        return String.format("Building %s at %s (Consuming: %.1fkWh)", id, position, currentConsumption);
    }
}

class PowerGenerator implements Identifiable {
    private String id;
    private Vector2D position;
    private double maxGeneration; // kWh per simulation step
    private double currentGeneration; // Actual generation

    public PowerGenerator(String id, Vector2D position, double maxGeneration) {
        this.id = id;
        this.position = position;
        this.maxGeneration = maxGeneration;
        this.currentGeneration = maxGeneration; // Start at max
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    public double getMaxGeneration() { return maxGeneration; }
    public double getCurrentGeneration() { return currentGeneration; }
    public void setCurrentGeneration(double currentGeneration) { this.currentGeneration = currentGeneration; }

    public void update(double deltaTimeSeconds) {
        // Simulate fluctuating generation (e.g., for solar panels)
        currentGeneration = maxGeneration * (0.8 + new Random().nextDouble() * 0.2); // 80-100% of max
    }

    @Override
    public String toString() {
        return String.format("Generator %s at %s (Generating: %.1fkWh)", id, position, currentGeneration);
    }
}

class PowerGrid {
    private String id;
    private List<Building> connectedBuildings;
    private List<PowerGenerator> connectedGenerators;

    public PowerGrid(String id) {
        this.id = id;
        this.connectedBuildings = new ArrayList<>();
        this.connectedGenerators = new ArrayList<>();
    }

    public String getId() { return id; }
    public void addBuilding(Building b) { connectedBuildings.add(b); }
    public void addGenerator(PowerGenerator g) { connectedGenerators.add(g); }

    public double getTotalDemand() {
        return connectedBuildings.stream().mapToDouble(Building::getCurrentConsumption).sum();
    }

    public double getTotalSupply() {
        return connectedGenerators.stream().mapToDouble(PowerGenerator::getCurrentGeneration).sum();
    }

    @Override
    public String toString() {
        return String.format("Power Grid %s (Demand: %.1fkWh, Supply: %.1fkWh)", id, getTotalDemand(), getTotalSupply());
    }
}

// Public Services
class SmartWasteBin implements Identifiable {
    private String id;
    private Vector2D position;
    private double capacity; // Max fill level
    private double fillLevel; // Current fill level (0.0 - capacity)

    public SmartWasteBin(String id, Vector2D position, double capacity) {
        this.id = id;
        this.position = position;
        this.capacity = capacity;
        this.fillLevel = new Random().nextDouble() * capacity * 0.5; // Start partially full
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    public double getCapacity() { return capacity; }
    public double getFillLevel() { return fillLevel; }
    public double getFillLevelPercent() { return (fillLevel / capacity) * 100; }
    public void setFillLevel(double fillLevel) { this.fillLevel = Math.max(0, Math.min(capacity, fillLevel)); }

    public void update(double deltaTimeSeconds) {
        // Simulate waste accumulation
        fillLevel += (new Random().nextDouble() * 0.1) * deltaTimeSeconds; // Small increase per second
        fillLevel = Math.min(capacity, fillLevel);
    }

    public void empty() {
        fillLevel = 0;
    }

    @Override
    public String toString() {
        return String.format("Waste Bin %s at %s (Fill: %.0f%%)", id, position, getFillLevelPercent());
    }
}

class PublicLight implements Identifiable {
    enum Brightness { OFF, LOW, MEDIUM, HIGH }
    private String id;
    private Vector2D position;
    private Brightness brightness;

    public PublicLight(String id, Vector2D position) {
        this.id = id;
        this.position = position;
        this.brightness = Brightness.MEDIUM; // Default
    }

    @Override
    public String getId() { return id; }
    @Override
    public Vector2D getPosition() { return position; }
    public Brightness getBrightness() { return brightness; }
    public void setBrightness(Brightness brightness) { this.brightness = brightness; }

    @Override
    public String toString() {
        return String.format("Street Light %s at %s (Brightness: %s)", id, position, brightness);
    }
}

// --- 5. City Management Systems ---

abstract class CityManagementSystem {
    protected String id;
    protected CityDataHub dataHub;
    protected SmartCity city; // Reference to the city for querying components

    public CityManagementSystem(String id, CityDataHub dataHub, SmartCity city) {
        this.id = id;
        this.dataHub = dataHub;
        this.city = city;
    }

    public String getId() { return id; }
    public abstract void analyzeAndAct(SimulatedTime time, double deltaTimeSeconds);
}

class TrafficManagementSystem extends CityManagementSystem {
    public TrafficManagementSystem(String id, CityDataHub dataHub, SmartCity city) {
        super(id, dataHub, city);
    }

    @Override
    public void analyzeAndAct(SimulatedTime time, double deltaTimeSeconds) {
        // Simplified: Calculate congestion for each road segment
        for (RoadSegment road : city.getRoadNetwork()) {
            long vehiclesOnRoad = city.getVehicles().stream()
                    .filter(v -> v.getCurrentRoad().equals(road))
                    .count();
            double congestion = (double) vehiclesOnRoad / road.getCapacity();
            road.setCurrentCongestion(Math.min(1.0, congestion)); // Cap at 100%

            // Data analytics: If congestion is high, adjust traffic light timings
            if (congestion > 0.7) { // If road is over 70% congested
                // Find traffic lights near this road segment's end
                city.getTrafficLights().stream()
                        .filter(tl -> tl.getPosition().distanceTo(road.getEnd()) < 10)
                        .forEach(tl -> {
                            if (tl.getState() == TrafficLight.State.RED) {
                                // Prioritize this road by making its light green for longer
                                tl.setGreenDurationMs(30000); // 30 seconds
                                tl.setRedDurationMs(10000);  // 10 seconds
                                // System.out.println(String.format("[TMS] Adjusted TL %s for congestion on %s", tl.getId(), road.getId()));
                            }
                        });
            } else {
                // Reset to default timings if congestion clears
                city.getTrafficLights().stream()
                        .filter(tl -> tl.getPosition().distanceTo(road.getEnd()) < 10)
                        .forEach(tl -> {
                            tl.setGreenDurationMs(20000); // Default 20s
                            tl.setRedDurationMs(20000);  // Default 20s
                        });
            }
        }
    }
}

class EnergyManagementSystem extends CityManagementSystem {
    public EnergyManagementSystem(String id, CityDataHub dataHub, SmartCity city) {
        super(id, dataHub, city);
    }

    @Override
    public void analyzeAndAct(SimulatedTime time, double deltaTimeSeconds) {
        double totalDemand = city.getPowerGrid().getTotalDemand();
        double totalSupply = city.getPowerGrid().getTotalSupply();

        if (totalDemand > totalSupply * 1.1) { // Demand significantly exceeds supply
            System.out.println(String.format("[EMS] WARNING: Energy demand (%.1fkWh) exceeds supply (%.1fkWh) by over 10%%. Initiating load balancing.", totalDemand, totalSupply));
            // Simulate load shedding or demand response
            city.getBuildings().forEach(b -> {
                double newConsumption = b.getCurrentConsumption() * 0.9; // Reduce consumption by 10%
                b.setCurrentConsumption(newConsumption);
            });
        } else if (totalSupply > totalDemand * 1.2) { // Supply significantly exceeds demand
            System.out.println(String.format("[EMS] INFO: Energy supply (%.1fkWh) exceeds demand (%.1fkWh) by over 20%%. Maximizing renewable usage.", totalSupply, totalDemand));
            // Prioritize renewable sources (already maximized in this sim, but in real life, could curtail fossil fuels)
        }
    }
}

class WasteManagementSystem extends CityManagementSystem {
    public WasteManagementSystem(String id, CityDataHub dataHub, SmartCity city) {
        super(id, dataHub, city);
    }

    @Override
    public void analyzeAndAct(SimulatedTime time, double deltaTimeSeconds) {
        List<SmartWasteBin> binsToCollect = city.getWasteBins().stream()
                .filter(b -> b.getFillLevelPercent() > 80) // Over 80% full
                .collect(Collectors.toList());

        if (!binsToCollect.isEmpty()) {
            System.out.println(String.format("[WMS] Scheduled collection for %d bins: %s",
                    binsToCollect.size(),
                    binsToCollect.stream().map(SmartWasteBin::getId).collect(Collectors.joining(", "))));
            // In a real system, this would generate optimized routes for waste collector vehicles.
            // For simulation, we just empty them.
            binsToCollect.forEach(SmartWasteBin::empty);
        }
    }
}

class EnvironmentalMonitoringSystem extends CityManagementSystem {
    public EnvironmentalMonitoringSystem(String id, CityDataHub dataHub, SmartCity city) {
        super(id, dataHub, city);
    }

    @Override
    public void analyzeAndAct(SimulatedTime time, double deltaTimeSeconds) {
        List<SensorData> airQualityData = dataHub.getAllLatestDataByType("AIR_QUALITY");
        OptionalDouble avgAqi = airQualityData.stream().mapToDouble(SensorData::getValue).average();

        if (avgAqi.isPresent() && avgAqi.getAsDouble() > 70) {
            System.out.println(String.format("[EMS] ALERT: Average Air Quality Index is %.1f, consider traffic reduction measures.", avgAqi.getAsDouble()));
        }
        // Could also analyze noise levels, etc.
    }
}

// --- 6. Smart City (The Ecosystem) ---

class SmartCity {
    private String name;
    private SimulatedTime time;
    private CityDataHub dataHub;
    private AtomicLong idCounter = new AtomicLong();
    private Random random = new Random();

    // Components
    private List<RoadSegment> roadNetwork;
    private List<TrafficLight> trafficLights;
    private List<Vehicle> vehicles;
    private List<Building> buildings;
    private List<PowerGenerator> powerGenerators;
    private PowerGrid powerGrid;
    private List<SmartWasteBin> wasteBins;
    private List<PublicLight> publicLights;
    private List<Sensor> sensors;

    // Management Systems
    private TrafficManagementSystem tms;
    private EnergyManagementSystem ems;
    private WasteManagementSystem wms;
    private EnvironmentalMonitoringSystem envMs;

    public SmartCity(String name) {
        this.name = name;
        this.time = new SimulatedTime();
        this.dataHub = new CityDataHub();

        this.roadNetwork = new ArrayList<>();
        this.trafficLights = new ArrayList<>();
        this.vehicles = new ArrayList<>();
        this.buildings = new ArrayList<>();
        this.powerGenerators = new ArrayList<>();
        this.powerGrid = new PowerGrid("MainGrid");
        this.wasteBins = new ArrayList<>();
        this.publicLights = new ArrayList<>();
        this.sensors = new ArrayList<>();

        // Initialize management systems
        this.tms = new TrafficManagementSystem("TMS-01", dataHub, this);
        this.ems = new EnergyManagementSystem("EMS-01", dataHub, this);
        this.wms = new WasteManagementSystem("WMS-01", dataHub, this);
        this.envMs = new EnvironmentalMonitoringSystem("ENVMS-01", dataHub, this);

        setupInitialCityLayout();
    }

    private void setupInitialCityLayout() {
        System.out.println("[SmartCity] Setting up initial city layout...");

        // Roads
        RoadSegment r1 = new RoadSegment("R1", new Vector2D(0, 0), new Vector2D(1000, 0), 20);
        RoadSegment r2 = new RoadSegment("R2", new Vector2D(0, 0), new Vector2D(0, 1000), 20);
        RoadSegment r3 = new RoadSegment("R3", new Vector2D(1000, 0), new Vector2D(1000, 1000), 20);
        RoadSegment r4 = new RoadSegment("R4", new Vector2D(0, 1000), new Vector2D(1000, 1000), 20);
        RoadSegment r5 = new RoadSegment("R5", new Vector2D(500, 0), new Vector2D(500, 1000), 15); // Cross road
        roadNetwork.addAll(Arrays.asList(r1, r2, r3, r4, r5));

        // Traffic Lights at intersections
        TrafficLight tl1 = new TrafficLight("TL1", new Vector2D(0, 0), TrafficLight.State.GREEN, 20000, 20000);
        TrafficLight tl2 = new TrafficLight("TL2", new Vector2D(500, 0), TrafficLight.State.RED, 20000, 20000);
        TrafficLight tl3 = new TrafficLight("TL3", new Vector2D(0, 500), TrafficLight.State.GREEN, 20000, 20000);
        trafficLights.addAll(Arrays.asList(tl1, tl2, tl3));

        // Vehicles
        for (int i = 0; i < 5; i++) {
            vehicles.add(new Vehicle("V" + (i + 1), new Vector2D(random.nextDouble() * 1000, random.nextDouble() * 1000), 10, random.nextDouble() * Math.PI * 2, roadNetwork.get(random.nextInt(roadNetwork.size()))));
        }

        // Buildings & Energy
        for (int i = 0; i < 10; i++) {
            Building b = new Building("B" + (i + 1), new Vector2D(random.nextDouble() * 1000, random.nextDouble() * 1000), 50 + random.nextDouble() * 100);
            buildings.add(b);
            powerGrid.addBuilding(b);
        }
        PowerGenerator pg1 = new PowerGenerator("PG1-Solar", new Vector2D(100, 100), 500);
        powerGenerators.add(pg1);
        powerGrid.addGenerator(pg1);
        PowerGenerator pg2 = new PowerGenerator("PG2-Wind", new Vector2D(900, 900), 700);
        powerGenerators.add(pg2);
        powerGrid.addGenerator(pg2);

        // Waste Bins
        for (int i = 0; i < 5; i++) {
            wasteBins.add(new SmartWasteBin("WB" + (i + 1), new Vector2D(random.nextDouble() * 1000, random.nextDouble() * 1000), 100));
        }

        // Public Lights
        for (int i = 0; i < 10; i++) {
            publicLights.add(new PublicLight("PL" + (i + 1), new Vector2D(random.nextDouble() * 1000, random.nextDouble() * 1000)));
        }

        // Sensors
        sensors.add(new TrafficSensor("TS1", new Vector2D(100, 0), dataHub, 50));
        sensors.add(new TrafficSensor("TS2", new Vector2D(500, 0), dataHub, 50));
        sensors.add(new EnergySensor("ES1", buildings.get(0).getPosition(), dataHub, buildings.get(0)));
        sensors.add(new EnergySensor("ES2", powerGenerators.get(0).getPosition(), dataHub, powerGenerators.get(0)));
        sensors.add(new WasteLevelSensor("WLS1", wasteBins.get(0).getPosition(), dataHub, wasteBins.get(0)));
        sensors.add(new EnvironmentalSensor("ENVS1", new Vector2D(200, 200), dataHub));

        System.out.println("[SmartCity] City layout setup complete.");
    }

    public void update(double deltaTimeSeconds) {
        time.advance((long)(deltaTimeSeconds * 1000));

        // 1. Update all physical components
        trafficLights.forEach(tl -> tl.update(time));
        vehicles.forEach(v -> v.update(deltaTimeSeconds, this));
        buildings.forEach(b -> b.update(deltaTimeSeconds));
        powerGenerators.forEach(pg -> pg.update(deltaTimeSeconds));
        wasteBins.forEach(wb -> wb.update(deltaTimeSeconds));
        // PublicLights could also have an update method for dynamic brightness

        // 2. Sensors collect and publish data
        sensors.forEach(s -> s.collectAndPublish(time, this));

        // 3. Management systems analyze data and act
        tms.analyzeAndAct(time, deltaTimeSeconds);
        ems.analyzeAndAct(time, deltaTimeSeconds);
        wms.analyzeAndAct(time, deltaTimeSeconds);
        envMs.analyzeAndAct(time, deltaTimeSeconds);
    }

    // Getters for management systems to query city state
    public List<RoadSegment> getRoadNetwork() { return Collections.unmodifiableList(roadNetwork); }
    public List<TrafficLight> getTrafficLights() { return Collections.unmodifiableList(trafficLights); }
    public List<Vehicle> getVehicles() { return Collections.unmodifiableList(vehicles); }
    public List<Building> getBuildings() { return Collections.unmodifiableList(buildings); }
    public List<PowerGenerator> getPowerGenerators() { return Collections.unmodifiableList(powerGenerators); }
    public PowerGrid getPowerGrid() { return powerGrid; }
    public List<SmartWasteBin> getWasteBins() { return Collections.unmodifiableList(wasteBins); }
    public List<PublicLight> getPublicLights() { return Collections.unmodifiableList(publicLights); }
    public List<Sensor> getSensors() { return Collections.unmodifiableList(sensors); }
    public SimulatedTime getSimulatedTime() { return time; }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("\n--- %s City Status (%s) ---\n", name, time));
        sb.append("Traffic Lights:\n");
        trafficLights.forEach(tl -> sb.append("  ").append(tl).append("\n"));
        sb.append("Vehicles (first 3):\n");
        vehicles.stream().limit(3).forEach(v -> sb.append("  ").append(v).append("\n"));
        sb.append("Power Grid: ").append(powerGrid).append("\n");
        sb.append("Waste Bins (first 3):\n");
        wasteBins.stream().limit(3).forEach(wb -> sb.append("  ").append(wb).append("\n"));
        sb.append("-------------------------------------------\n");
        return sb.toString();
    }
}

// --- 7. Simulation Engine ---

class SimulationEngine {
    private SmartCity city;
    private double timeStepSeconds;
    private long simulationDurationMillis;
    private long currentSimulationTimeMillis;

    public SimulationEngine(SmartCity city, double timeStepSeconds, long simulationDurationMillis) {
        this.city = city;
        this.timeStepSeconds = timeStepSeconds;
        this.simulationDurationMillis = simulationDurationMillis;
        this.currentSimulationTimeMillis = 0;
    }

    public void run() {
        System.out.println("\n--- Starting Smart City Simulation ---");
        System.out.printf("Time Step: %.2fs, Duration: %.1fs\n", timeStepSeconds, simulationDurationMillis / 1000.0);

        long realStartTime = System.currentTimeMillis();

        while (currentSimulationTimeMillis < simulationDurationMillis) {
            city.update(timeStepSeconds);
            currentSimulationTimeMillis = city.getSimulatedTime().getCurrentMillis();

            // Print summary every few simulation seconds
            if (currentSimulationTimeMillis % (5 * 1000) == 0 || currentSimulationTimeMillis == 0) {
                System.out.println(city);
            }

            try {
                // Slow down real-time execution for readability
                TimeUnit.MILLISECONDS.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("Simulation interrupted.");
                break;
            }
        }
        System.out.println("\n--- Simulation Finished ---");
        System.out.printf("Total Real Time Elapsed: %dms\n", System.currentTimeMillis() - realStartTime);
    }
}

// --- 8. Main Application ---

/**
 * The main application for the Smart City Infrastructure Simulation.
 * Provides a command-line interface for starting the simulation.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world smart city system
 * would involve:
 * - Real-time data integration from physical IoT devices.
 * - Advanced data analytics and machine learning models for optimization.
 * - Complex control algorithms for traffic, energy, and public services.
 * - Robust, distributed databases and cloud infrastructure.
 * - Rich graphical user interfaces for city operators and citizens.
 * - Cybersecurity measures for critical infrastructure.
 * This simulation focuses on the logical structure and interaction flow within a Java context.
 */
public class SmartCitySimulator {
    private Scanner scanner;

    public SmartCitySimulator() {
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("--- Smart City Infrastructure Simulation ---");
        System.out.println("Welcome to the conceptual smart city management platform!");
        printHelp();

        String command;
        while (true) {
            System.out.print("\nCitySim> ");
            command = scanner.nextLine().trim().toLowerCase();

            switch (command) {
                case "run":
                    runSimulation();
                    break;
                case "help":
                    printHelp();
                    break;
                case "exit":
                    System.out.println("Exiting simulator. Goodbye!");
                    scanner.close();
                    return;
                default:
                    System.out.println("Unknown command. Type 'help' for options.");
            }
        }
    }

    private void runSimulation() {
        SmartCity city = new SmartCity("Siemensville");
        SimulationEngine engine = new SimulationEngine(city, 1.0, 120 * 1000); // 1s time step, 120s (2 min) total duration
        engine.run();
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        System.out.println("  run                 - Start the smart city simulation.");
        System.out.println("  help                - Display this help message.");
        System.out.println("  exit                - Exit the simulator.");
        System.out.println("--------------------------");
    }

    public static void main(String[] args) {
        SmartCitySimulator simulator = new SmartCitySimulator();
        simulator.start();
    }
}