import java.io.BufferedInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ConcurrentDownloadService {

    private static final String BASE_DIR = "downloads";
    private static final int THREAD_COUNT = 5;

    // Mapping file extensions to directory names
    private static final Map<String, String> TYPE_MAP = Map.of(
            "jpg", "images",
            "png", "images",
            "pdf", "documents",
            "docx", "documents",
            "zip", "archives",
            "txt", "text_files"
    );

    public static void main(String[] args) {
        String[] urls = {
            "https://example.com/report.pdf",
            "https://example.com/logo.png",
            "https://example.com/data.zip",
            "https://example.com/readme.txt"
        };

        ConcurrentDownloadService service = new ConcurrentDownloadService();
        service.downloadAll(urls);
    }

    public void downloadAll(String[] urls) {
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);

        for (String url : urls) {
            executor.submit(() -> {
                try {
                    downloadFile(url);
                } catch (IOException e) {
                    System.err.println("[ERROR] Failed to download " + url + ": " + e.getMessage());
                }
            });
        }

        executor.shutdown();
        try {
            if (!executor.awaitTermination(60, TimeUnit.MINUTES)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
        }
        System.out.println("[INFO] All downloads completed.");
    }

    private void downloadFile(String fileUrl) throws IOException {
        URL url = new URL(fileUrl);
        String fileName = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
        String extension = fileName.contains(".") ? fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase() : "";

        // Determine target directory based on file type
        String subDir = TYPE_MAP.getOrDefault(extension, "others");
        Path targetPath = Paths.get(BASE_DIR, subDir);
        
        // Create directories if they don't exist
        Files.createDirectories(targetPath);
        Path filePath = targetPath.resolve(fileName);

        System.out.println("[INFO] Downloading " + fileName + " to " + subDir + "...");

        try (BufferedInputStream in = new BufferedInputStream(url.openStream());
             FileOutputStream fileOutputStream = new FileOutputStream(filePath.toFile())) {
            
            byte[] dataBuffer = new byte[1024];
            int bytesRead;
            while ((bytesRead = in.read(dataBuffer, 0, 1024)) != -1) {
                fileOutputStream.write(dataBuffer, 0, bytesRead);
            }
        }
        System.out.println("[SUCCESS] Saved: " + filePath);
    }
}