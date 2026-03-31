import java.io.Serializable;

public interface Plugin extends Serializable {
    String getName();
    void initialize();
}

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;
import java.io.ObjectInputStream;
import java.io.InputStream;

@RestController
@RequestMapping("/api/plugins")
public class PluginLoaderController {

    @PostMapping("/upload")
    public ResponseEntity<String> loadPlugin(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("Please upload a valid plugin binary.");
        }

        try (InputStream is = file.getInputStream();
             ObjectInputStream ois = new ObjectInputStream(is)) {

            // 1. Deserialize the binary into an Object
            Object uploadedObject = ois.readObject();

            // 2. Validate and Cast to the Plugin interface
            if (uploadedObject instanceof Plugin) {
                Plugin plugin = (Plugin) uploadedObject;
                
                // 3. Invoke the extension logic
                System.out.println("Loading plugin: " + plugin.getName());
                plugin.initialize();
                
                return ResponseEntity.ok("Plugin '" + plugin.getName() + "' initialized successfully!");
            } else {
                return ResponseEntity.badRequest().body("Uploaded binary does not implement the Plugin interface.");
            }

        } catch (ClassNotFoundException e) {
            return ResponseEntity.status(500).body("Plugin class definition not found on server: " + e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error processing plugin: " + e.getMessage());
        }
    }
}
import java.io.Serializable;

public class LoggingPlugin implements Plugin {
    private static final long serialVersionUID = 1L;

    @Override
    public String getName() {
        return "Advanced Logger 1.0";
    }

    @Override
    public void initialize() {
        // This logic runs on your server!
        System.out.println("[PLUGIN] System diagnostics started...");
        System.out.println("[PLUGIN] Connection to Siemens internal log-bus established.");
    }
}
import java.io.FileOutputStream;
import java.io.ObjectOutputStream;

public class PluginGenerator {
    public static void main(String[] args) throws Exception {
        LoggingPlugin myPlugin = new LoggingPlugin();
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream("plugin.bin"))) {
            oos.writeObject(myPlugin);
        }
        System.out.println("plugin.bin created. Upload this file to the /api/plugins/upload endpoint.");
    }
}