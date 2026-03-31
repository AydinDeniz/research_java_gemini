import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Arrays;
import java.io.IOException;
import java.net.URI;
import java.awt.Desktop; // For optional browser opening

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean; // For optional CommandLineRunner
import org.springframework.boot.CommandLineRunner; // For optional CommandLineRunner
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// --- 1. WeatherResponse DTO ---
/**
 * Data Transfer Object for weather information.
 * Uses Lombok for boilerplate code (getters, setters, constructors).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
class WeatherResponse {
    private String city;
    private double temperature; // Celsius
    private String description;
    private double humidity; // %
    private double windSpeed; // m/s
    private LocalDateTime timestamp;

    /**
     * Formats the weather data into an SSE-compatible string.
     * The 'data:' prefix is crucial for SSE.
     */
    public String toSseString() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss");
        return String.format("data: {\"city\":\"%s\", \"temperature\":%.1f, \"description\":\"%s\", \"humidity\":%.0f, \"windSpeed\":%.1f, \"timestamp\":\"%s\"}\n\n",
                city, temperature, description, humidity, windSpeed, timestamp.format(formatter));
    }
}

// --- 2. WeatherCache (Simulated Redis) ---
/**
 * Simulates a Redis cache using an in-memory ConcurrentHashMap.
 * Cache entries expire after a defined duration (e.g., 5 minutes).
 * In a real application, this would be replaced by Spring Data Redis.
 */
@Component
class WeatherCache {
    private final Map<String, CacheEntry<WeatherResponse>> cache = new ConcurrentHashMap<>();
    private final long CACHE_DURATION_MINUTES = 5; // Cache entries expire after 5 minutes

    @Data
    @AllArgsConstructor
    private static class CacheEntry<T> {
        private T data;
        private long timestamp; // System.currentTimeMillis() when cached
    }

    /**
     * Retrieves weather data from the cache.
     * @param city The city name (case-insensitive key).
     * @return An Optional containing the WeatherResponse if found and not expired, otherwise empty.
     */
    public Optional<WeatherResponse> get(String city) {
        CacheEntry<WeatherResponse> entry = cache.get(city.toLowerCase());
        if (entry != null && (System.currentTimeMillis() - entry.getTimestamp()) < CACHE_DURATION_MINUTES * 60 * 1000) {
            System.out.println("[Cache] Cache hit for " + city);
            return Optional.of(entry.getData());
        }
        System.out.println("[Cache] Cache miss or expired for " + city);
        cache.remove(city.toLowerCase()); // Clean up expired entry
        return Optional.empty();
    }

    /**
     * Stores weather data in the cache with the current timestamp.
     * @param city The city name (case-insensitive key).
     * @param weatherData The WeatherResponse to cache.
     */
    public void put(String city, WeatherResponse weatherData) {
        cache.put(city.toLowerCase(), new CacheEntry<>(weatherData, System.currentTimeMillis()));
        System.out.println("[Cache] Cached weather data for " + city);
    }
}

// --- 3. WeatherService ---
/**
 * Service responsible for fetching weather data.
 * It integrates with the WeatherCache and simulates an external API call.
 */
@Service
class WeatherService {
    private final WeatherCache weatherCache;
    private final Random random = new Random();
    private final String[] weatherDescriptions = {"Clear Sky", "Partly Cloudy", "Overcast", "Light Rain", "Heavy Rain", "Thunderstorm", "Snow"};

    public WeatherService(WeatherCache weatherCache) {
        this.weatherCache = weatherCache;
    }

    /**
     * Retrieves live weather data for a given city.
     * Prioritizes cached data if available and not expired.
     * @param city The city for which to retrieve weather.
     * @return The latest weather data.
     */
    public WeatherResponse getLiveWeather(String city) {
        // 1. Try to get from cache first
        Optional<WeatherResponse> cachedWeather = weatherCache.get(city);
        if (cachedWeather.isPresent()) {
            return cachedWeather.get();
        }

        // 2. If not in cache or expired, simulate API call
        System.out.println("[WeatherService] Fetching live data for " + city + " from simulated API...");
        try {
            // Simulate API call latency
            TimeUnit.SECONDS.sleep(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // 3. Generate mock weather data
        double temperature = 15.0 + (random.nextDouble() * 15.0 - 5.0); // Random temperature between 10-25 C
        String description = weatherDescriptions[random.nextInt(weatherDescriptions.length)];
        double humidity = 60.0 + (random.nextDouble() * 30.0 - 15.0); // Random humidity between 45-75 %
        double windSpeed = 5.0 + (random.nextDouble() * 10.0 - 5.0); // Random wind speed between 0-10 m/s

        WeatherResponse newWeather = new WeatherResponse(
                city,
                Math.round(temperature * 10.0) / 10.0, // Round to 1 decimal place
                description,
                Math.round(humidity),
                Math.round(windSpeed * 10.0) / 10.0,
                LocalDateTime.now()
        );

        // 4. Cache the new data
        weatherCache.put(city, newWeather);
        return newWeather;
    }
}

// --- 4. SseEmitterManager ---
/**
 * Manages all active Server-Sent Event (SSE) connections.
 * Provides methods to add new emitters and broadcast events to all connected clients.
 */
@Component
class SseEmitterManager {
    // Using CopyOnWriteArrayList for thread-safe iteration while allowing concurrent modifications
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    /**
     * Adds a new SseEmitter to the manager and configures its lifecycle callbacks.
     * @return The newly created and managed SseEmitter.
     */
    public SseEmitter addEmitter() {
        SseEmitter emitter = new SseEmitter(300_000L); // 5 minute timeout for the connection
        emitters.add(emitter);
        System.out.println("[SSE] New emitter added. Total emitters: " + emitters.size());

        // Define callbacks for emitter lifecycle events
        emitter.onCompletion(() -> {
            emitters.remove(emitter);
            System.out.println("[SSE] Emitter completed. Total emitters: " + emitters.size());
        });
        emitter.onTimeout(() -> {
            emitter.complete(); // Important to complete on timeout to free resources
            emitters.remove(emitter);
            System.out.println("[SSE] Emitter timed out. Total emitters: " + emitters.size());
        });
        emitter.onError(e -> {
            System.err.println("[SSE] Emitter error: " + e.getMessage());
            emitters.remove(emitter); // Remove on error
        });
        return emitter;
    }

    /**
     * Broadcasts a WeatherResponse object to all currently active SSE clients.
     * @param weather The weather data to send.
     */
    public void broadcast(WeatherResponse weather) {
        String sseEvent = weather.toSseString();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(sseEvent, MediaType.TEXT_EVENT_STREAM);
            } catch (IOException e) {
                System.err.println("[SSE] Error sending event to emitter: " + e.getMessage());
                // Mark as error and let onCompletion/onError handle removal on next cycle
                emitter.completeWithError(e);
            }
        }
    }
}

// --- 5. WeatherUpdateScheduler ---
/**
 * A scheduled component that periodically fetches weather data for predefined cities
 * and broadcasts these updates to all connected SSE clients.
 */
@Component
class WeatherUpdateScheduler {
    private final WeatherService weatherService;
    private final SseEmitterManager sseEmitterManager;
    // List of cities for which to periodically fetch and broadcast weather
    private final List<String> monitoredCities = Arrays.asList("Munich", "Berlin", "London", "New York", "Tokyo");

    public WeatherUpdateScheduler(WeatherService weatherService, SseEmitterManager sseEmitterManager) {
        this.weatherService = weatherService;
        this.sseEmitterManager = sseEmitterManager;
    }

    /**
     * Scheduled method to fetch weather updates and broadcast them.
     * Runs every 30 seconds (fixedRate = 30000 milliseconds).
     */
    @Scheduled(fixedRate = 30000)
    public void fetchAndBroadcastWeatherUpdates() {
        System.out.println("\n[Scheduler] Fetching weather updates for monitored cities...");
        for (String city : monitoredCities) {
            WeatherResponse weather = weatherService.getLiveWeather(city);
            sseEmitterManager.broadcast(weather);
        }
    }
}

// --- 6. WeatherController ---
/**
 * REST Controller providing endpoints for weather data.
 * Includes a standard REST endpoint and an SSE streaming endpoint.
 */
@RestController
@RequestMapping("/api/weather")
class WeatherController {
    private final WeatherService weatherService;
    private final SseEmitterManager sseEmitterManager;

    public WeatherController(WeatherService weatherService, SseEmitterManager sseEmitterManager) {
        this.weatherService = weatherService;
        this.sseEmitterManager = sseEmitterManager;
    }

    /**
     * Standard REST endpoint to get current weather for a specific city.
     * @param city The city name.
     * @return ResponseEntity containing WeatherResponse.
     */
    @GetMapping("/{city}")
    public ResponseEntity<WeatherResponse> getWeather(@PathVariable String city) {
        WeatherResponse weather = weatherService.getLiveWeather(city);
        return ResponseEntity.ok(weather);
    }

    /**
     * SSE endpoint for real-time weather updates.
     * Clients connect to this endpoint to receive a continuous stream of events.
     * @return An SseEmitter instance.
     */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamWeatherUpdates() {
        return sseEmitterManager.addEmitter();
    }
}

// --- 7. Main Spring Boot Application ---
/**
 * Main entry point for the Spring Boot Weather Application.
 * Enables scheduling for periodic tasks.
 */
@SpringBootApplication
@EnableScheduling // Activates Spring's scheduling capabilities
public class WeatherApp {

    public static void main(String[] args) {
        SpringApplication.run(WeatherApp.class, args);
    }

    // Optional: A CommandLineRunner to automatically open the browser to the dashboard
    @Bean
    public CommandLineRunner openBrowser() {
        return args -> {
            try {
                String url = "http://localhost:8080/";
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(new URI(url));
                } else {
                    System.out.println("Please open your browser and navigate to: " + url);
                }
            } catch (Exception e) {
                System.err.println("Failed to open browser: " + e.getMessage());
            }
        };
    }
}