import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Entity;
import org.springframework.stereotype.GeneratedValue;
import org.springframework.stereotype.Id;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@SpringBootApplication
public class ImageUploadApplication {
    public static void main(String[] args) {
        SpringApplication.run(ImageUploadApplication.class, args);
    }
}

// --- 1. Database Entity ---
@Entity
class ImageRecord {
    @Id
    @GeneratedValue
    private Long id;
    private String fileName;
    private String contentType;

    public ImageRecord() {}
    public ImageRecord(String fileName, String contentType) {
        this.fileName = fileName;
        this.contentType = contentType;
    }
    // Getters and Setters
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
}

// --- 2. Repository ---
interface ImageRepository extends JpaRepository<ImageRecord, Long> {}

// --- 3. Controller ---
@RestController
@RequestMapping("/images")
class ImageController {

    private final Path root = Paths.get("uploads");
    
    @Autowired
    private ImageRepository repository;

    public ImageController() {
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize folder for upload!");
        }
    }

    @PostMapping("/upload")
    public ResponseEntity<String> uploadImage(@RequestParam("file") MultipartFile file) {
        try {
            String fileName = file.getOriginalFilename();
            if (fileName == null) return ResponseEntity.badRequest().body("Invalid filename");

            // Save file to local directory
            Files.copy(file.getInputStream(), this.root.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);

            // Save record to Database
            repository.save(new ImageRecord(fileName, file.getContentType()));

            return ResponseEntity.ok("Uploaded successfully: " + fileName);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Could not upload the file: " + e.getMessage());
        }
    }

    @GetMapping("/{filename:.+}")
    @ResponseBody
    public ResponseEntity<Resource> getImage(@PathVariable String filename) {
        try {
            Path file = root.resolve(filename);
            Resource resource = new UrlResource(file.toUri());

            if (resource.exists() || resource.isReadable()) {
                // Determine content type (ideally from DB, but here we detect from file)
                String contentType = Files.probeContentType(file);
                
                return ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                        .contentType(MediaType.parseMediaType(contentType != null ? contentType : "application/octet-stream"))
                        .body(resource);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (MalformedURLException e) {
            return ResponseEntity.badRequest().build();
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}