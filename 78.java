import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class UserProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String employeeId; // Siemens Z-ID
    private String fullName;
    private String email;
    private String avatarUrl;
}
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.UUID;

@Service
public class AvatarStorageService {

    private final S3Client s3Client;
    private final String bucketName = "siemens-user-avatars";

    public AvatarStorageService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    public String uploadAvatar(MultipartFile file) throws IOException {
        String fileName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(fileName)
                .contentType(file.getContentType())
                .build();

        s3Client.putObject(putObjectRequest, 
            RequestBody.fromInputStream(file.getInputStream(), file.getSize()));

        // Return the public URL (Note: In production, use CloudFront or signed URLs)
        return String.format("https://%s.s3.amazonaws.com/%s", bucketName, fileName);
    }
}
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/profiles")
public class ProfileController {

    @Autowired private UserProfileRepository repository;
    @Autowired private AvatarStorageService storageService;

    @PostMapping
    public UserProfile createProfile(@RequestBody UserProfile profile) {
        return repository.save(profile);
    }

    @GetMapping("/{id}")
    public UserProfile getProfile(@PathVariable Long id) {
        return repository.findById(id).orElseThrow();
    }

    @PostMapping("/{id}/avatar")
    public UserProfile uploadAvatar(@PathVariable Long id, @RequestParam("file") MultipartFile file) throws Exception {
        UserProfile profile = repository.findById(id).orElseThrow();
        String url = storageService.uploadAvatar(file);
        profile.setAvatarUrl(url);
        return repository.save(profile);
    }
}