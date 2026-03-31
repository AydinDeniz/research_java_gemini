import java.util.*;

public class SocialNetworkModel {

    // Represents a user in the social network
    static class User {
        private String id; // Unique identifier, e.g., username
        private String name;

        public User(String id, String name) {
            this.id = id;
            this.name = name;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        @Override
        public String toString() {
            return name + " (" + id + ")";
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            User user = (User) o;
            return id.equals(user.id);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id);
        }
    }

    // Represents the social network graph
    static class SocialNetworkGraph {
        private Map<User, Set<User>> adjacencyList; // Using Set for neighbors to avoid duplicates

        public SocialNetworkGraph() {
            adjacencyList = new HashMap<>();
        }

        public void addUser(User user) {
            adjacencyList.putIfAbsent(user, new HashSet<>());
        }

        public void addConnection(User user1, User user2) {
            if (!adjacencyList.containsKey(user1)) {
                addUser(user1);
            }
            if (!adjacencyList.containsKey(user2)) {
                addUser(user2);
            }
            adjacencyList.get(user1).add(user2);
            adjacencyList.get(user2).add(user1); // Connections are bidirectional
        }

        public Set<User> getNeighbors(User user) {
            return adjacencyList.getOrDefault(user, Collections.emptySet());
        }

        public Set<User> getAllUsers() {
            return adjacencyList.keySet();
        }

        // Graph Traversal: Breadth-First Search (BFS)
        public List<User> bfsTraversal(User startUser) {
            List<User> visitedOrder = new ArrayList<>();
            if (!adjacencyList.containsKey(startUser)) {
                return visitedOrder;
            }

            Queue<User> queue = new LinkedList<>();
            Set<User> visited = new HashSet<>();

            queue.add(startUser);
            visited.add(startUser);
            visitedOrder.add(startUser);

            while (!queue.isEmpty()) {
                User currentUser = queue.poll();
                for (User neighbor : getNeighbors(currentUser)) {
                    if (!visited.contains(neighbor)) {
                        visited.add(neighbor);
                        queue.add(neighbor);
                        visitedOrder.add(neighbor);
                    }
                }
            }
            return visitedOrder;
        }

        // Pathfinding: Shortest Path using BFS (for unweighted graph)
        public List<User> getShortestPath(User startUser, User endUser) {
            if (!adjacencyList.containsKey(startUser) || !adjacencyList.containsKey(endUser)) {
                return Collections.emptyList();
            }
            if (startUser.equals(endUser)) {
                return Collections.singletonList(startUser);
            }

            Queue<User> queue = new LinkedList<>();
            Map<User, User> parentMap = new HashMap<>(); // To reconstruct the path
            Set<User> visited = new HashSet<>();

            queue.add(startUser);
            visited.add(startUser);
            parentMap.put(startUser, null); // Start node has no parent

            while (!queue.isEmpty()) {
                User currentUser = queue.poll();

                if (currentUser.equals(endUser)) {
                    // Path found, reconstruct it
                    List<User> path = new ArrayList<>();
                    User step = endUser;
                    while (step != null) {
                        path.add(0, step); // Add to the beginning to get correct order
                        step = parentMap.get(step);
                    }
                    return path;
                }

                for (User neighbor : getNeighbors(currentUser)) {
                    if (!visited.contains(neighbor)) {
                        visited.add(neighbor);
                        queue.add(neighbor);
                        parentMap.put(neighbor, currentUser);
                    }
                }
            }
            return Collections.emptyList(); // No path found
        }

        // Metric: Degree Centrality
        public int getDegreeCentrality(User user) {
            return getNeighbors(user).size();
        }

        // Metric: Local Clustering Coefficient
        public double getLocalClusteringCoefficient(User user) {
            Set<User> neighbors = getNeighbors(user);
            int k = neighbors.size();

            if (k < 2) {
                return 0.0; // Cannot form triangles with less than 2 neighbors
            }

            int actualConnectionsBetweenNeighbors = 0;
            List<User> neighborList = new ArrayList<>(neighbors);

            for (int i = 0; i < k; i++) {
                for (int j = i + 1; j < k; j++) {
                    User neighbor1 = neighborList.get(i);
                    User neighbor2 = neighborList.get(j);
                    if (getNeighbors(neighbor1).contains(neighbor2)) {
                        actualConnectionsBetweenNeighbors++;
                    }
                }
            }
            // Formula: (2 * actual_connections) / (k * (k - 1))
            return (2.0 * actualConnectionsBetweenNeighbors) / (k * (k - 1));
        }

        // Metric: Average Degree
        public double getAverageDegree() {
            if (adjacencyList.isEmpty()) {
                return 0.0;
            }
            int totalDegrees = 0;
            for (User user : adjacencyList.keySet()) {
                totalDegrees += getDegreeCentrality(user);
            }
            return (double) totalDegrees / adjacencyList.size();
        }
    }

    public static void main(String[] args) {
        SocialNetworkGraph network = new SocialNetworkGraph();

        // Create Users
        User alice = new User("alice_id", "Alice");
        User bob = new User("bob_id", "Bob");
        User charlie = new User("charlie_id", "Charlie");
        User david = new User("david_id", "David");
        User eve = new User("eve_id", "Eve");
        User frank = new User("frank_id", "Frank");
        User grace = new User("grace_id", "Grace");

        // Add Users to the network
        network.addUser(alice);
        network.addUser(bob);
        network.addUser(charlie);
        network.addUser(david);
        network.addUser(eve);
        network.addUser(frank);
        network.addUser(grace);

        // Add Connections
        network.addConnection(alice, bob);
        network.addConnection(alice, charlie);
        network.addConnection(alice, david);
        network.addConnection(bob, charlie);
        network.addConnection(bob, eve);
        network.addConnection(charlie, david);
        network.addConnection(david, eve);
        network.addConnection(frank, grace); // Isolated community

        System.out.println("--- Social Network Analysis ---");
        System.out.println("\nAll Users: " + network.getAllUsers());

        // Demonstrate Graph Traversal (BFS)
        System.out.println("\nBFS Traversal starting from Alice:");
        List<User> bfsResult = network.bfsTraversal(alice);
        System.out.println(bfsResult);

        // Demonstrate Pathfinding (Shortest Path)
        System.out.println("\nShortest path from Alice to Eve:");
        List<User> pathToEve = network.getShortestPath(alice, eve);
        if (!pathToEve.isEmpty()) {
            System.out.println(String.join(" -> ", pathToEve.stream().map(User::getName).toArray(String[]::new)));
        } else {
            System.out.println("No path found.");
        }

        System.out.println("\nShortest path from Alice to Frank:");
        List<User> pathToFrank = network.getShortestPath(alice, frank);
        if (!pathToFrank.isEmpty()) {
            System.out.println(String.join(" -> ", pathToFrank.stream().map(User::getName).toArray(String[]::new)));
        } else {
            System.out.println("No path found.");
        }

        // Demonstrate Metrics
        System.out.println("\n--- Centrality and Clustering ---");
        for (User user : network.getAllUsers()) {
            System.out.println(user.getName() + ":");
            System.out.println("  Degree Centrality: " + network.getDegreeCentrality(user));
            System.out.printf("  Local Clustering Coefficient: %.2f%n", network.getLocalClusteringCoefficient(user));
        }

        System.out.printf("\nAverage Degree of the Network: %.2f%n", network.getAverageDegree());
    }
}