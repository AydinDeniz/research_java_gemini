import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/images")
public class ImageProcessingController {

    private final ImageProcessingService imageService = new ImageProcessingService();

    @PostMapping("/process")
    public ResponseEntity<List<String>> processImages(@RequestBody ImageRequest request) {
        List<CompletableFuture<String>> futures = request.getUrls().stream()
                .map(url -> imageService.processAndUpload(url, request.getWidth(), request.getHeight()))
                .collect(Collectors.toList());

        // Wait for all tasks to complete and collect results
        List<String> results = futures.stream()
                .map(CompletableFuture::join)
                .collect(Collectors.toList());

        return ResponseEntity.ok(results);
    }
}

class ImageProcessingService {

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final CloudStorageStub cloudStorage = new CloudStorageStub();

    public CompletableFuture<String> processAndUpload(String url, int width, int height) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // 1. Download Image
                byte[] imageBytes = downloadImage(url);
                
                // 2. Resize Image
                byte[] resizedImage = resizeImage(imageBytes, width, height);
                
                // 3. Upload to Cloud
                String fileName = "resized_" + System.currentTimeMillis() + "_" + url.substring(url.lastIndexOf('/') + 1);
                return cloudStorage.upload(fileName, resizedImage);
                
            } catch (Exception e) {
                return "Failed to process " + url + ": " + e.getMessage();
            }
        });
    }

    private byte[] downloadImage(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).build();
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        return response.body().readAllBytes();
    }

    private byte[] resizeImage(byte[] originalData, int targetWidth, int targetHeight) throws Exception {
        InputStream is = new java.io.ByteArrayInputStream(originalData);
        BufferedImage originalImage = ImageIO.read(is);
        
        Image resultingImage = originalImage.getScaledInstance(targetWidth, targetHeight, Image.SCALE_SMOOTH);
        BufferedImage outputImage = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        
        Graphics2D g2d = outputImage.createGraphics();
        g2d.drawImage(resultingImage, 0, 0, null);
        g2d.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(outputImage, "jpg", baos);
        return baos.toByteArray();
    }
}

class CloudStorageStub {
    public String upload(String name, byte[] data) {
        // Mocking a cloud upload (e.g., AWS S3 or Azure Blob Storage)
        System.out.println("Uploaded " + name + " (" + data.length + " bytes) to cloud storage.");
        return "https://cloud-storage.example.com/bucket/" + name;
    }
}

class ImageRequest {
    private List<String> urls;
    private int width;
    private int height;

    // Getters and Setters
    public List<String> getUrls() { return urls; }
    public void setUrls(List<String> urls) { this.urls = urls; }
    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }
    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }
}