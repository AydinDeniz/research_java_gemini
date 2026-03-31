import java.time.Instant;

public class CacheEntry<T> {
    private final T data;
    private final Instant timestamp;

    public CacheEntry(T data) {
        this.data = data;
        this.timestamp = Instant.now();
    }

    public T getData() { return data; }
    public Instant getTimestamp() { return timestamp; }
}
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.*;

public class SiemensApiClient {

    private final HttpClient httpClient;
    private final ConcurrentHashMap<String, CacheEntry<String>> cache = new ConcurrentHashMap<>();
    private final ExecutorService refreshExecutor = Executors.newFixedThreadPool(2);
    
    private static final Duration CACHE_TTL = Duration.ofMinutes(5); // Time To Live

    public SiemensApiClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public String fetchData(String url) {
        CacheEntry<String> entry = cache.get(url);

        if (entry != null) {
            if (isExpired(entry)) {
                System.out.println("[CACHE] Data expired. Triggering async refresh for: " + url);
                triggerAsyncRefresh(url);
            }
            return entry.getData(); // Return cached (possibly stale) data immediately
        }

        // If not in cache at all, we must fetch synchronously the first time
        System.out.println("[NETWORK] Cache miss. Fetching fresh data...");
        String freshData = performNetworkRequest(url);
        if (freshData != null) {
            cache.put(url, new CacheEntry<>(freshData));
        }
        return freshData;
    }

    private boolean isExpired(CacheEntry<String> entry) {
        return Duration.between(entry.getTimestamp(), Instant.now()).compareTo(CACHE_TTL) > 0;
    }

    private void triggerAsyncRefresh(String url) {
        refreshExecutor.submit(() -> {
            String freshData = performNetworkRequest(url);
            if (freshData != null) {
                cache.put(url, new CacheEntry<>(freshData));
                System.out.println("[SUCCESS] Cache updated asynchronously for: " + url);
            }
        });
    }

    private String performNetworkRequest(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            return response.body();
        } catch (Exception e) {
            System.err.println("[ERROR] Request failed: " + e.getMessage());
            return null;
        }
    }

    public void shutdown() {
        refreshExecutor.shutdown();
    }
}