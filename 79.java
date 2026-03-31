import com.mongodb.client.*;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.mindrot.jbcrypt.BCrypt;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public class SiemensAuthService {

    private final MongoCollection<Document> userCollection;
    
    // In-memory tracker: Username -> Failed Attempts
    private final Map<String, Integer> failedAttemptsTracker = new ConcurrentHashMap<>();
    private static final int MAX_ATTEMPTS = 5;

    public SiemensAuthService(String connectionString, String dbName) {
        MongoClient mongoClient = MongoClients.create(connectionString);
        MongoDatabase database = mongoClient.getDatabase(dbName);
        this.userCollection = database.getCollection("users");
    }

    public boolean authenticate(String username, String plainPassword) {
        // 1. Check if the user is already locked out
        if (isLockedOut(username)) {
            System.out.println("[SECURITY] Account locked for user: " + username);
            return false;
        }

        // 2. Fetch user from MongoDB
        Document userDoc = userCollection.find(Filters.eq("username", username)).first();

        if (userDoc != null) {
            String storedHash = userDoc.getString("passwordHash");

            // 3. Verify password using BCrypt
            if (BCrypt.checkpw(plainPassword, storedHash)) {
                System.out.println("[INFO] Authentication successful for: " + username);
                resetFailedAttempts(username);
                return true;
            }
        }

        // 4. Handle failure
        handleFailedAttempt(username);
        return false;
    }

    private void handleFailedAttempt(String username) {
        failedAttemptsTracker.merge(username, 1, Integer::sum);
        int currentAttempts = failedAttemptsTracker.get(username);
        System.out.println("[WARN] Failed attempt " + currentAttempts + " for user: " + username);
    }

    private boolean isLockedOut(String username) {
        return failedAttemptsTracker.getOrDefault(username, 0) >= MAX_ATTEMPTS;
    }

    private void resetFailedAttempts(String username) {
        failedAttemptsTracker.remove(username);
    }
}