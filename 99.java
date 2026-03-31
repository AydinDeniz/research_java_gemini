import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

interface CacheBackend<K, V> {
    void put(K key, CacheEntry<V> entry);
    CacheEntry<V> get(K key);
    void remove(K key);
    void clear();
}

class CacheEntry<V> implements Serializable {
    private final V value;
    private final long expiryTime;

    public CacheEntry(V value, long ttlMillis) {
        this.value = value;
        this.expiryTime = (ttlMillis > 0) ? System.currentTimeMillis() + ttlMillis : Long.MAX_VALUE;
    }

    public V getValue() { return value; }
    public boolean isExpired() { return System.currentTimeMillis() > expiryTime; }
}

class InMemoryBackend<K, V> implements CacheBackend<K, V> {
    private final Map<K, CacheEntry<V>> storage = new ConcurrentHashMap<>();

    @Override
    public void put(K key, CacheEntry<V> entry) { storage.put(key, entry); }

    @Override
    public CacheEntry<V> get(K key) { return storage.get(key); }

    @Override
    public void remove(K key) { storage.remove(key); }

    @Override
    public void clear() { storage.clear(); }
}

class FileBackend<K extends Serializable, V extends Serializable> implements CacheBackend<K, V> {
    private final Path rootDir;

    public FileBackend(String dir) throws IOException {
        this.rootDir = Paths.get(dir);
        if (!Files.exists(rootDir)) Files.createDirectories(rootDir);
    }

    @Override
    public void put(K key, CacheEntry<V> entry) {
        try (ObjectOutputStream oos = new ObjectOutputStream(Files.newOutputStream(rootDir.resolve(key.toString())))) {
            oos.writeObject(entry);
        } catch (IOException ignored) {}
    }

    @Override
    @SuppressWarnings("unchecked")
    public CacheEntry<V> get(K key) {
        Path path = rootDir.resolve(key.toString());
        if (!Files.exists(path)) return null;
        try (ObjectInputStream ois = new ObjectInputStream(Files.newInputStream(path))) {
            return (CacheEntry<V>) ois.readObject();
        } catch (IOException | ClassNotFoundException e) {
            return null;
        }
    }

    @Override
    public void remove(K key) {
        try { Files.deleteIfExists(rootDir.resolve(key.toString())); } catch (IOException ignored) {}
    }

    @Override
    public void clear() {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(rootDir)) {
            for (Path entry : stream) Files.delete(entry);
        } catch (IOException ignored) {}
    }
}

class RedisStubBackend<K, V> implements CacheBackend<K, V> {
    @Override public void put(K key, CacheEntry<V> entry) {}
    @Override public CacheEntry<V> get(K key) { return null; }
    @Override public void remove(K key) {}
    @Override public void clear() {}
}

public class CacheManager<K, V> {
    private final CacheBackend<K, V> backend;
    private final AtomicLong hits = new AtomicLong(0);
    private final AtomicLong misses = new AtomicLong(0);

    public CacheManager(CacheBackend<K, V> backend) {
        this.backend = backend;
    }

    public void put(K key, V value, long ttlMillis) {
        backend.put(key, new CacheEntry<>(value, ttlMillis));
    }

    public V get(K key) {
        CacheEntry<V> entry = backend.get(key);
        if (entry != null && !entry.isExpired()) {
            hits.incrementAndGet();
            return entry.getValue();
        }
        if (entry != null) backend.remove(key);
        misses.incrementAndGet();
        return null;
    }

    public Map<String, Double> getMetrics() {
        long h = hits.get();
        long m = misses.get();
        double ratio = (h + m == 0) ? 0.0 : (double) h / (h + m);
        Map<String, Double> metrics = new HashMap<>();
        metrics.put("hits", (double) h);
        metrics.put("misses", (double) m);
        metrics.put("hitRatio", ratio);
        return metrics;
    }
}