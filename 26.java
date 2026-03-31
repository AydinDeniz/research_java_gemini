import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

public class CityTrafficManagementSystem {

    public static void main(String[] args) {
        TrafficNetwork network = new TrafficNetwork();
        network.addIntersection("A");
        network.addIntersection("B");
        network.addIntersection("C");
        network.addIntersection("D");

        network.addRoad("A", "B", 500);
        network.addRoad("B", "C", 300);
        network.addRoad("A", "C", 1000);
        network.addRoad("C", "D", 200);
        network.addRoad("B", "D", 800);

        TrafficControlCenter center = new TrafficControlCenter(network);
        center.startSystem();

        // Simulate vehicle routing request
        List<String> route = center.calculateOptimalRoute("A", "D");
        System.out.println("Optimal Route for Vehicle 1: " + route);
    }

    // --- Models ---
    static class Intersection {
        String id;
        Map<String, TrafficLight> lights = new HashMap<>();

        Intersection(String id) { this.id = id; }
    }

    static class Road {
        String start, end;
        double length;
        double currentCongestion = 1.0; // 1.0 = clear, >1.0 = congested
        int vehicleCount = 0;

        Road(String start, String end, double length) {
            this.start = start;
            this.end = end;
            this.length = length;
        }

        double getTravelTime() { return length * currentCongestion; }
    }

    enum LightState { GREEN, YELLOW, RED }

    static class TrafficLight {
        String roadId;
        LightState state = LightState.RED;

        TrafficLight(String roadId) { this.roadId = roadId; }
    }

    // --- Core Logic ---
    static class TrafficNetwork {
        Map<String, Intersection> intersections = new ConcurrentHashMap<>();
        List<Road> roads = new CopyOnWriteArrayList<>();

        void addIntersection(String id) { intersections.put(id, new Intersection(id)); }

        void addRoad(String u, String v, double len) {
            Road road = new Road(u, v, len);
            roads.add(road);
            intersections.get(v).lights.put(u + "-" + v, new TrafficLight(u + "-" + v));
        }
    }

    static class TrafficControlCenter {
        private final TrafficNetwork network;
        private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(3);
        private final TrafficPredictor predictor = new TrafficPredictor();

        TrafficControlCenter(TrafficNetwork network) { this.network = network; }

        void startSystem() {
            // Real-time Congestion Monitoring
            scheduler.scheduleAtFixedRate(this::monitorTraffic, 0, 2, TimeUnit.SECONDS);
            // Traffic Light Optimization
            scheduler.scheduleAtFixedRate(this::optimizeLights, 0, 5, TimeUnit.SECONDS);
            // ML Prediction Loop
            scheduler.scheduleAtFixedRate(this::predictAndPreempt, 0, 10, TimeUnit.SECONDS);
        }

        private void monitorTraffic() {
            for (Road road : network.roads) {
                // Simulate sensor data
                road.vehicleCount = ThreadLocalRandom.current().nextInt(0, 100);
                road.currentCongestion = 1.0 + (road.vehicleCount / 50.0);
            }
            System.out.println("[Monitor] Traffic data updated. Avg Congestion: " + 
                network.roads.stream().mapToDouble(r -> r.currentCongestion).average().orElse(0));
        }

        private void optimizeLights() {
            for (Intersection intersection : network.intersections.values()) {
                // Simple logic: Green light for road with highest vehicle count
                String busiestRoad = network.roads.stream()
                    .filter(r -> r.end.equals(intersection.id))
                    .max(Comparator.comparingInt(r -> r.vehicleCount))
                    .map(r -> r.start + "-" + r.end)
                    .orElse(null);

                intersection.lights.forEach((id, light) -> {
                    light.state = id.equals(busiestRoad) ? LightState.GREEN : LightState.RED;
                });
            }
            System.out.println("[Control] Traffic lights optimized based on flow.");
        }

        private void predictAndPreempt() {
            network.roads.forEach(road -> {
                double predictedLoad = predictor.predictLoad(road);
                if (predictedLoad > 2.5) {
                    System.out.println("[ML Prediction] High congestion predicted for " + road.start + "->" + road.end + ". Adjusting routing weights.");
                    road.currentCongestion *= 1.2; // Proactive penalty
                }
            });
        }

        public List<String> calculateOptimalRoute(String start, String end) {
            // Dijkstra's Algorithm for dynamic vehicle routing
            Map<String, Double> distances = new HashMap<>();
            Map<String, String> previous = new HashMap<>();
            PriorityQueue<String> nodes = new PriorityQueue<>(Comparator.comparingDouble(distances::get));

            for (String id : network.intersections.keySet()) {
                distances.put(id, id.equals(start) ? 0.0 : Double.MAX_VALUE);
                nodes.add(id);
            }

            while (!nodes.isEmpty()) {
                String u = nodes.poll();
                if (u.equals(end)) break;

                for (Road road : network.roads.stream().filter(r -> r.start.equals(u)).collect(Collectors.toList())) {
                    double alt = distances.get(u) + road.getTravelTime();
                    if (alt < distances.get(road.end)) {
                        distances.put(road.end, alt);
                        previous.put(road.end, u);
                        nodes.add(road.end);
                    }
                }
            }

            List<String> path = new LinkedList<>();
            for (String at = end; at != null; at = previous.get(at)) path.add(0, at);
            return path;
        }
    }

    // --- Simulated Machine Learning Component ---
    static class TrafficPredictor {
        // Mock Linear Regression / Time Series Prediction
        double predictLoad(Road road) {
            // Simulates prediction based on historical patterns (e.g., rush hour)
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            double base = road.vehicleCount / 40.0;
            double rushFactor = (hour >= 8 && hour <= 9) || (hour >= 17 && hour <= 18) ? 2.0 : 1.0;
            return base * rushFactor;
        }
    }
}