import java.util.List;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// --- 1. Data Representation ---
// A generic container for data chunks
class DataChunk<T> {
    private final List<T> data;
    private final long chunkId;

    public DataChunk(long chunkId, List<T> data) {
        this.chunkId = chunkId;
        this.data = data;
    }

    public List<T> getData() {
        return data;
    }

    public long getChunkId() {
        return chunkId;
    }

    @Override
    public String toString() {
        return "DataChunk{" +
               "chunkId=" + chunkId +
               ", size=" + data.size() +
               '}';
    }
}

// --- 2. Data Source Interface ---
interface DataSource<T> {
    /**
     * Reads data from the source and returns it as a stream of DataChunks.
     * Implementations should handle reading in chunks for efficiency.
     */
    Stream<DataChunk<T>> readData();

    /**
     * Initializes the data source (e.g., opening connections).
     */
    void initialize();

    /**
     * Closes the data source (e.g., closing connections).
     */
    void close();
}

// Example: File-based Data Source
class FileDataSource implements DataSource<String> {
    private final String filePath;
    private final int chunkSize;
    private long currentChunkId = 0;

    public FileDataSource(String filePath, int chunkSize) {
        this.filePath = filePath;
        this.chunkSize = chunkSize;
    }

    @Override
    public Stream<DataChunk<String>> readData() {
        // In a real scenario, this would read from the file in chunks.
        // For demonstration, we'll simulate data.
        System.out.println("Reading data from " + filePath + " in chunks of " + chunkSize);
        return Stream.iterate(0, i -> i < 5, i -> i + 1) // Simulate 5 chunks
                .map(i -> {
                    List<String> chunkData = new ArrayList<>();
                    for (int j = 0; j < chunkSize; j++) {
                        chunkData.add("Record-" + (i * chunkSize + j));
                    }
                    return new DataChunk<>(currentChunkId++, chunkData);
                });
    }

    @Override
    public void initialize() {
        System.out.println("FileDataSource initialized for: " + filePath);
        // Logic to open file, etc.
    }

    @Override
    public void close() {
        System.out.println("FileDataSource closed.");
        // Logic to close file, etc.
    }
}

// --- 3. Data Processor Interface ---
interface DataProcessor<IN, OUT> {
    /**
     * Processes a single DataChunk.
     * This method should be pure and stateless for easy parallelization.
     */
    DataChunk<OUT> process(DataChunk<IN> inputChunk);

    /**
     * Initializes the processor (if needed).
     */
    default void initialize() { /* Default empty implementation */ }

    /**
     * Closes the processor (if needed).
     */
    default void close() { /* Default empty implementation */ }
}

// Example: Filter Processor
class FilterProcessor<T> implements DataProcessor<T, T> {
    private final Predicate<T> predicate;

    public FilterProcessor(Predicate<T> predicate) {
        this.predicate = predicate;
    }

    @Override
    public DataChunk<T> process(DataChunk<T> inputChunk) {
        System.out.println("Filtering chunk: " + inputChunk.getChunkId());
        List<T> filteredData = inputChunk.getData().stream()
                .filter(predicate)
                .collect(Collectors.toList());
        return new DataChunk<>(inputChunk.getChunkId(), filteredData);
    }
}

// Example: Transformation Processor (Map)
class MapProcessor<IN, OUT> implements DataProcessor<IN, OUT> {
    private final Function<IN, OUT> mapper;

    public MapProcessor(Function<IN, OUT> mapper) {
        this.mapper = mapper;
    }

    @Override
    public DataChunk<OUT> process(DataChunk<IN> inputChunk) {
        System.out.println("Mapping chunk: " + inputChunk.getChunkId());
        List<OUT> mappedData = inputChunk.getData().stream()
                .map(mapper)
                .collect(Collectors.toList());
        return new DataChunk<>(inputChunk.getChunkId(), mappedData);
    }
}

// --- 4. Data Sink Interface ---
interface DataSink<T> {
    /**
     * Writes a processed DataChunk to the destination.
     */
    void writeData(DataChunk<T> outputChunk);

    /**
     * Initializes the data sink (e.g., opening connections).
     */
    void initialize();

    /**
     * Closes the data sink (e.g., closing connections).
     */
    void close();
}

// Example: Console Data Sink
class ConsoleDataSink implements DataSink<String> {
    @Override
    public void writeData(DataChunk<String> outputChunk) {
        System.out.println("Writing chunk " + outputChunk.getChunkId() + " to console: " + outputChunk.getData());
    }

    @Override
    public void initialize() {
        System.out.println("ConsoleDataSink initialized.");
    }

    @Override
    public void close() {
        System.out.println("ConsoleDataSink closed.");
    }
}

// --- 5. Pipeline Manager ---
class PipelineManager<IN, OUT> {
    private final DataSource<IN> dataSource;
    private final List<DataProcessor<?, ?>> processors; // List of chained processors
    private final DataSink<OUT> dataSink;
    private final ExecutorService executorService;
    private final int maxRetries;

    public PipelineManager(DataSource<IN> dataSource, List<DataProcessor<?, ?>> processors, DataSink<OUT> dataSink, int parallelism, int maxRetries) {
        this.dataSource = dataSource;
        this.processors = processors;
        this.dataSink = dataSink;
        this.executorService = Executors.newFixedThreadPool(parallelism);
        this.maxRetries = maxRetries;
    }

    public void startPipeline() {
        System.out.println("Starting data pipeline...");
        dataSource.initialize();
        processors.forEach(DataProcessor::initialize);
        dataSink.initialize();

        try {
            // Read data in chunks
            List<CompletableFuture<Void>> futures = dataSource.readData()
                    .map(this::processChunkAsync) // Process each chunk asynchronously
                    .collect(Collectors.toList());

            // Wait for all chunks to be processed
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            System.out.println("Data pipeline completed successfully!");

        } catch (Exception e) {
            System.err.println("Pipeline failed: " + e.getMessage());
            e.printStackTrace();
        } finally {
            shutdown();
        }
    }

    // This method handles the chaining of processors and writing to sink for a single chunk.
    // It also incorporates a simple retry mechanism.
    @SuppressWarnings("unchecked")
    private CompletableFuture<Void> processChunkAsync(DataChunk<IN> initialChunk) {
        return CompletableFuture.supplyAsync(() -> {
            DataChunk<?> currentChunk = initialChunk;
            int attempt = 0;
            while (attempt <= maxRetries) {
                try {
                    for (DataProcessor<?, ?> processor : processors) {
                        currentChunk = ((DataProcessor<Object, Object>) processor).process((DataChunk<Object>) currentChunk);
                        if (currentChunk.getData().isEmpty()) {
                            System.out.println("Chunk " + currentChunk.getChunkId() + " became empty after processing. Skipping further steps.");
                            return null; // Stop processing this chunk if it's empty
                        }
                    }
                    dataSink.writeData((DataChunk<OUT>) currentChunk);
                    return null; // Successfully processed and written
                } catch (Exception e) {
                    System.err.println("Error processing chunk " + initialChunk.getChunkId() + " (Attempt " + (attempt + 1) + "): " + e.getMessage());
                    if (attempt < maxRetries) {
                        System.out.println("Retrying chunk " + initialChunk.getChunkId() + "...");
                        attempt++;
                        try {
                            Thread.sleep(1000 * attempt); // Exponential backoff for retries
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException("Retry interrupted", ie);
                        }
                    } else {
                        System.err.println("Failed to process chunk " + initialChunk.getChunkId() + " after " + (attempt + 1) + " attempts. Skipping chunk.");
                        // In a real system, this would go to a Dead Letter Queue (DLQ)
                        return null; // Indicate failure for this chunk, but don't stop the whole pipeline
                    }
                }
            }
            return null; // Should not be reached if maxRetries is honored
        }, executorService);
    }


    public void shutdown() {
        System.out.println("Shutting down pipeline components...");
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(60, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
        dataSink.close();
        processors.forEach(DataProcessor::close);
        dataSource.close();
        System.out.println("Pipeline shutdown complete.");
    }
}

// --- Main Application ---
public class BigDataFrameworkExample {
    public static void main(String[] args) {
        // 1. Define Data Source
        DataSource<String> dataSource = new FileDataSource("data/input.txt", 10); // Reads 10 records per chunk

        // 2. Define Processors (chained)
        List<DataProcessor<?, ?>> processors = new ArrayList<>();

        // Processor 1: Filter out records that contain "Record-1"
        processors.add(new FilterProcessor<String>(s -> !s.contains("Record-1")));

        // Processor 2: Transform records to uppercase and append " (PROCESSED)"
        processors.add(new MapProcessor<String, String>(s -> s.toUpperCase() + " (PROCESSED)"));

        // Processor 3: Another filter, this time to demonstrate chaining and potential empty chunks
        processors.add(new FilterProcessor<String>(s -> !s.contains("RECORD-3")));

        // 3. Define Data Sink
        DataSink<String> dataSink = new ConsoleDataSink();

        // 4. Configure and Start Pipeline Manager
        int parallelism = 4; // Number of threads for parallel processing
        int maxRetries = 2;  // Max retries for a failed chunk
        PipelineManager<String, String> pipelineManager =
                new PipelineManager<>(dataSource, processors, dataSink, parallelism, maxRetries);

        pipelineManager.startPipeline();
    }
}