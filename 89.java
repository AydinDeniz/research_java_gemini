import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

@RestController
@RequestMapping("/api/storage")
public class UserFileUploadController {

    // Base directory where all uploads are stored
    private final Path baseStorageLocation = Paths.get("user-uploads").toAbsolutePath().normalize();

    public UserFileUploadController() {
        try {
            Files.createDirectories(this.baseStorageLocation);
        } catch (Exception e) {
            throw new RuntimeException("Could not create the base upload directory.", e);
        }
    }

    @PostMapping("/upload")
    public ResponseEntity<UploadResponse> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("userId") String userId) {

        // 1. Clean and validate the filename
        String originalFileName = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        
        try {
            // 2. Define the user-specific directory path
            // Example: user-uploads/user_123/
            Path userDirectory = this.baseStorageLocation.resolve(userId);
            
            // 3. Create subdirectories if they don't exist
            if (!Files.exists(userDirectory)) {
                Files.createDirectories(userDirectory);
            }

            // 4. Resolve the final file path
            Path targetLocation = userDirectory.resolve(originalFileName);

            // 5. Save the file (Overwrite if it exists)
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);

            // 6. Generate a public URL
            // This assumes you have a matching GET endpoint to serve files
            String fileDownloadUri = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/api/storage/download/")
                    .path(userId + "/")
                    .path(originalFileName)
                    .toUriString();

            return ResponseEntity.ok(new UploadResponse(
                    originalFileName, 
                    fileDownloadUri, 
                    file.getContentType(), 
                    file.getSize()
            ));

        } catch (IOException ex) {
            return ResponseEntity.internalServerError().build();
        }
    }
}

// --- Data Transfer Object (DTO) ---
class UploadResponse {
    private String fileName;
    private String fileUrl;
    private String fileType;
    private long size;

    public UploadResponse(String fileName, String fileUrl, String fileType, long size) {
        this.fileName = fileName;
        this.fileUrl = fileUrl;
        this.fileType = fileType;
        this.size = size;
    }

    // Getters
    public String getFileName() { return fileName; }
    public String getFileUrl() { return fileUrl; }
    public String getFileType() { return fileType; }
    public long getSize() { return size; }
}