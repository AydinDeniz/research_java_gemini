import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class GeneticAlgorithmTSP {

    // --- 1. City Class ---
    // Represents a city with X and Y coordinates
    static class City {
        int x;
        int y;

        public City(int x, int y) {
            this.x = x;
            this.y = y;
        }

        // Calculates the distance to another city
        public double distanceTo(City other) {
            int xDistance = Math.abs(this.x - other.x);
            int yDistance = Math.abs(this.y - other.y);
            return Math.sqrt((xDistance * xDistance) + (yDistance * yDistance));
        }

        @Override
        public String toString() {
            return "(" + x + "," + y + ")";
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            City city = (City) o;
            return x == city.x && y == city.y;
        }

        @Override
        public int hashCode() {
            return 31 * x + y;
        }
    }

    // --- 2. Individual Class (Chromosome) ---
    // Represents a single solution (a tour of cities)
    static class Individual {
        private List<City> tour = new ArrayList<>();
        private double fitness = 0;
        private double distance = 0;

        // Constructor: Creates a random tour from a list of available cities
        public Individual(List<City> cities) {
            this.tour.addAll(cities);
            Collections.shuffle(this.tour); // Randomize the order for initial population
        }

        // Constructor for creating an empty individual (for crossover/mutation)
        public Individual() {
            // Empty constructor for creating offspring
        }

        // Calculates the total distance of the tour
        public double getTotalDistance() {
            if (distance == 0) {
                double tourDistance = 0;
                // Loop through all cities and calculate distance between them
                for (int i = 0; i < tour.size(); i++) {
                    City fromCity = getCity(i);
                    City destinationCity;
                    // Check if we're at the last city, then loop back to the start
                    if (i + 1 < tour.size()) {
                        destinationCity = getCity(i + 1);
                    } else {
                        destinationCity = getCity(0);
                    }
                    tourDistance += fromCity.distanceTo(destinationCity);
                }
                this.distance = tourDistance;
            }
            return this.distance;
        }

        // Calculates the fitness of the individual (1 / total distance)
        // Higher fitness means shorter distance
        public double getFitness() {
            if (fitness == 0) {
                this.fitness = 1 / getTotalDistance();
            }
            return this.fitness;
        }

        public City getCity(int tourPosition) {
            return tour.get(tourPosition);
        }

        public void setCity(int tourPosition, City city) {
            this.tour.set(tourPosition, city);
            // Reset fitness and distance when tour changes
            this.fitness = 0;
            this.distance = 0;
        }

        public int tourSize() {
            return tour.size();
        }

        public boolean containsCity(City city) {
            return tour.contains(city);
        }

        public List<City> getTour() {
            return tour;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < tour.size(); i++) {
                sb.append(getCity(i));
                if (i < tour.size() - 1) {
                    sb.append(" -> ");
                }
            }
            sb.append(" -> ").append(getCity(0)); // Back to start
            return sb.toString();
        }
    }

    // --- 3. Population Class ---
    // Manages a collection of individuals (tours)
    static class Population {
        private List<Individual> individuals;

        // Constructor: Creates a population of a given size with random individuals
        public Population(int populationSize, List<City> cities) {
            individuals = new ArrayList<>(populationSize);
            for (int i = 0; i < populationSize; i++) {
                individuals.add(new Individual(cities));
            }
        }

        // Constructor for creating an empty population (for next generation)
        public Population(int populationSize) {
            individuals = new ArrayList<>(populationSize);
            for (int i = 0; i < populationSize; i++) {
                individuals.add(null); // Will be filled later
            }
        }

        public Individual getIndividual(int index) {
            return individuals.get(index);
        }

        public void setIndividual(int index, Individual individual) {
            individuals.set(index, individual);
        }

        // Returns the fittest individual in the population
        public Individual getFittest() {
            return Collections.max(individuals, Comparator.comparingDouble(Individual::getFitness));
        }

        // Sorts the population by fitness (descending)
        public void sortIndividuals() {
            individuals.sort(Comparator.comparingDouble(Individual::getFitness).reversed());
        }

        public int size() {
            return individuals.size();
        }
    }

    // --- 4. GeneticAlgorithm Class ---
    // Contains the core logic for evolution
    static class GeneticAlgorithm {
        private static final double MUTATION_RATE = 0.015; // Probability of a gene mutating
        private static final double CROSSOVER_RATE = 0.7; // Probability of crossover occurring
        private static final int TOURNAMENT_SIZE = 5; // Number of individuals in tournament selection
        private static final boolean ELITISM = true; // Whether to keep the best individuals directly
        private static final Random random = new Random();

        // Evolves a population over one generation
        public Population evolvePopulation(Population population) {
            Population newPopulation = new Population(population.size());

            int elitismOffset = 0;
            if (ELITISM) {
                newPopulation.setIndividual(0, population.getFittest()); // Keep the best individual
                elitismOffset = 1;
            }

            // Crossover population
            for (int i = elitismOffset; i < newPopulation.size(); i++) {
                // Select parents
                Individual parent1 = tournamentSelection(population);
                Individual parent2 = tournamentSelection(population);

                // Crossover parents to create offspring
                Individual offspring = parent1; // Default to parent1 if no crossover
                if (random.nextDouble() < CROSSOVER_RATE) {
                    offspring = crossover(parent1, parent2);
                }

                // Add offspring to new population
                newPopulation.setIndividual(i, offspring);
            }

            // Mutate the new population
            for (int i = elitismOffset; i < newPopulation.size(); i++) {
                mutate(newPopulation.getIndividual(i));
            }

            return newPopulation;
        }

        // --- Selection Method: Tournament Selection ---
        // Selects an individual from the population for crossover
        private Individual tournamentSelection(Population population) {
            // Create a tournament population
            Population tournament = new Population(TOURNAMENT_SIZE);
            // For each place in the tournament, get a random individual
            for (int i = 0; i < TOURNAMENT_SIZE; i++) {
                int randomId = random.nextInt(population.size());
                tournament.setIndividual(i, population.getIndividual(randomId));
            }
            // Get the fittest tour
            return tournament.getFittest();
        }

        // --- Crossover Method: Order Crossover (OX1) ---
        // Combines two parent tours to create a new offspring tour
        private Individual crossover(Individual parent1, Individual parent2) {
            Individual offspring = new Individual();
            List<City> offspringTour = new ArrayList<>(Collections.nCopies(parent1.tourSize(), null)); // Initialize with nulls

            // Get random start and end points for the crossover segment
            int startPos = random.nextInt(parent1.tourSize());
            int endPos = random.nextInt(parent1.tourSize());

            // Add parent1's segment to offspring
            for (int i = 0; i < parent1.tourSize(); i++) {
                if (startPos < endPos && i > startPos && i < endPos) {
                    offspringTour.set(i, parent1.getCity(i));
                } else if (startPos > endPos && !(i < startPos && i > endPos)) { // Handle wrap around
                    offspringTour.set(i, parent1.getCity(i));
                }
            }

            // Add remaining cities from parent2
            int parent2TourPos = 0;
            for (int i = 0; i < parent2.tourSize(); i++) {
                // If offspring doesn't have the city yet, add it
                if (!offspringTour.contains(parent2.getCity(parent2TourPos))) {
                    // Find the next empty spot in offspring's tour
                    for (int j = 0; j < offspring.tourSize(); j++) {
                        if (offspringTour.get(j) == null) {
                            offspringTour.set(j, parent2.getCity(parent2TourPos));
                            break;
                        }
                    }
                }
                parent2TourPos++;
            }
            offspring.tour = offspringTour;
            return offspring;
        }

        // --- Mutation Method: Swap Mutation ---
        // Randomly swaps two cities in a tour to introduce diversity
        private void mutate(Individual individual) {
            for (int tourPos1 = 0; tourPos1 < individual.tourSize(); tourPos1++) {
                if (random.nextDouble() < MUTATION_RATE) {
                    // Get a random position in the tour
                    int tourPos2 = random.nextInt(individual.tourSize());

                    // Get the cities at the two positions
                    City city1 = individual.getCity(tourPos1);
                    City city2 = individual.getCity(tourPos2);

                    // Swap them
                    individual.setCity(tourPos2, city1);
                    individual.setCity(tourPos1, city2);
                }
            }
        }
    }

    // --- Main Application ---
    public static void main(String[] args) {
        System.out.println("Starting Genetic Algorithm for Traveling Salesman Problem...");

        // Create cities
        List<City> cities = new ArrayList<>();
        cities.add(new City(60, 200));
        cities.add(new City(180, 200));
        cities.add(new City(80, 180));
        cities.add(new City(140, 180));
        cities.add(new City(20, 160));
        cities.add(new City(100, 160));
        cities.add(new City(200, 160));
        cities.add(new City(140, 140));
        cities.add(new City(40, 120));
        cities.add(new City(100, 120));
        cities.add(new City(180, 100));
        cities.add(new City(60, 80));
        cities.add(new City(120, 80));
        cities.add(new City(180, 60));
        cities.add(new City(20, 40));
        cities.add(new City(100, 40));
        cities.add(new City(200, 40));
        cities.add(new City(80, 20));
        cities.add(new City(160, 20));

        // Set up genetic algorithm parameters
        GeneticAlgorithm ga = new GeneticAlgorithm();
        int populationSize = 50;
        int generations = 500;

        // Initialize population
        Population currentPopulation = new Population(populationSize, cities);
        System.out.println("Initial best distance: " + currentPopulation.getFittest().getTotalDistance());

        // Evolve population
        for (int i = 0; i < generations; i++) {
            currentPopulation = ga.evolvePopulation(currentPopulation);
            if (i % 50 == 0) { // Print progress every 50 generations
                System.out.println("Generation " + i + ": Best distance = " + currentPopulation.getFittest().getTotalDistance());
            }
        }

        // Get the fittest individual (best tour)
        Individual fittestTour = currentPopulation.getFittest();
        System.out.println("\n--- Optimization Complete ---");
        System.out.println("Final best distance: " + fittestTour.getTotalDistance());
        System.out.println("Best tour: " + fittestTour);
    }
}