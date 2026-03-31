<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-thymeleaf</artifactId>
    </dependency>
    <dependency>
        <groupId>net.coobird</groupId>
        <artifactId>thumbnailator</artifactId>
        <version>0.4.20</version>
    </dependency>
</dependencies>
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

@Service
public class ImageService {

    private final Path rootLocation = Paths.get("upload-dir");
    private final Path thumbLocation = Paths.get("upload-dir/thumbs");

    public ImageService() throws IOException {
        Files.createDirectories(rootLocation);
        Files.createDirectories(thumbLocation);
    }

    public String store(MultipartFile file) throws IOException {
        String filename = UUID.randomUUID() + "_" + file.getOriginalFilename();
        
        // 1. Save Original
        Files.copy(file.getInputStream(), this.rootLocation.resolve(filename));

        // 2. Generate Thumbnail (200x200)
        Thumbnails.of(file.getInputStream())
                .size(200, 200)
                .toFile(this.thumbLocation.resolve(filename).toFile());

        return filename;
    }

    public Stream<Path> loadAll() throws IOException {
        return Files.walk(this.rootLocation, 1)
                .filter(path -> !path.equals(this.rootLocation) && !Files.isDirectory(path));
    }
}
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class GalleryController {

    @Autowired
    private ImageService imageService;

    @GetMapping("/")
    public String listImages(Model model) throws IOException {
        List<String> imageNames = imageService.loadAll()
                .map(path -> path.getFileName().toString())
                .collect(Collectors.toList());
        
        model.addAttribute("images", imageNames);
        return "gallery";
    }

    @PostMapping("/upload")
    public String handleFileUpload(@RequestParam("file") MultipartFile file) throws IOException {
        if (!file.isEmpty()) {
            imageService.store(file);
        }
        return "redirect:/";
    }

    // Serve the actual files
    @GetMapping("/files/{type}/{filename:.+}")
    @ResponseBody
    public ResponseEntity<Resource> serveFile(@PathVariable String type, @PathVariable String filename) throws IOException {
        Path file = ("thumb".equals(type)) 
                ? Paths.get("upload-dir/thumbs").resolve(filename) 
                : Paths.get("upload-dir").resolve(filename);
        
        Resource resource = new UrlResource(file.toUri());
        return ResponseEntity.ok().body(resource);
    }
}
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head>
    <title>Siemens Asset Gallery</title>
    <style>
        .gallery { display: flex; flex-wrap: wrap; gap: 15px; margin-top: 20px; }
        .img-container { border: 1px solid #ddd; padding: 5px; border-radius: 4px; }
        img { display: block; }
    </style>
</head>
<body>
    <h2>Upload New Image</h2>
    <form method="POST" enctype="multipart/form-data" action="/upload">
        <input type="file" name="file" accept="image/*" />
        <button type="submit">Upload</button>
    </form>

    <h2>Image Gallery</h2>
    <div class="gallery">
        <div th:each="img : ${images}" class="img-container">
            <a th:href="@{'/files/original/' + ${img}}" target="_blank">
                <img th:src="@{'/files/thumb/' + ${img}}" alt="Thumbnail" />
            </a>
        </div>
    </div>
</body>
</html>