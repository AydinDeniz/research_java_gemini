import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

// --- 1. User Entity ---
@Entity
@Table(name = "app_user") // Renamed to avoid conflict with SQL 'user' keyword
@Data // Lombok: Generates getters, setters, toString, equals, hashCode
@NoArgsConstructor
@AllArgsConstructor
@Builder // Lombok: Generates a builder pattern for object creation
class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "First name is mandatory")
    private String firstName;

    @NotBlank(message = "Last name is mandatory")
    private String lastName;

    @NotBlank(message = "Email is mandatory")
    @Email(message = "Email should be valid")
    @Column(unique = true)
    private String email;
}

// --- 2. Data Transfer Objects (DTOs) ---

// Request DTO for creating/updating a user
@Data
@NoArgsConstructor
@AllArgsConstructor
class UserRequest {
    @NotBlank(message = "First name is mandatory")
    private String firstName;

    @NotBlank(message = "Last name is mandatory")
    private String lastName;

    @NotBlank(message = "Email is mandatory")
    @Email(message = "Email should be valid")
    private String email;
}

// Response DTO for returning user data
@Data
@NoArgsConstructor
@AllArgsConstructor
class UserResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;

    // Static method to convert User entity to UserResponse DTO
    public static UserResponse fromEntity(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail());
    }
}

// --- 3. User Repository ---
@Repository
interface UserRepository extends JpaRepository<User, Long> {
    // Custom method for filtering by email (case-insensitive and containing)
    Page<User> findByEmailContainingIgnoreCase(String email, Pageable pageable);

    Optional<User> findByEmail(String email);
}

// --- 4. Enum for Synchronization Action ---
enum SyncAction {
    CREATE,
    UPDATE,
    DELETE
}

// --- 5. Remote Synchronization Service (Asynchronous) ---
@Service
class RemoteSyncService {

    @Async // This method will be executed in a separate thread
    public void syncUser(User user, SyncAction action) {
        try {
            // Simulate network delay to a remote API
            TimeUnit.SECONDS.sleep(2);
            System.out.println(String.format("[RemoteSyncService] Asynchronously syncing user %s for ID: %d, email: %s",
                    action, user.getId(), user.getEmail()));
            // In a real scenario, you'd make an actual HTTP call to the remote API here
            // e.g., using WebClient or RestTemplate.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println(String.format("[RemoteSyncService] Sync interrupted for user %d, action %s", user.getId(), action));
        } catch (Exception e) {
            System.err.println(String.format("[RemoteSyncService] Error during sync for user %d, action %s: %s", user.getId(), action, e.getMessage()));
            // Implement retry logic or dead-letter queue for failed syncs
        }
    }

    @Async
    public void syncUserDeletion(Long userId) {
        try {
            TimeUnit.SECONDS.sleep(2);
            System.out.println(String.format("[RemoteSyncService] Asynchronously syncing user DELETE for ID: %d", userId));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println(String.format("[RemoteSyncService] Delete sync interrupted for user %d", userId));
        } catch (Exception e) {
            System.err.println(String.format("[RemoteSyncService] Error during delete sync for user %d: %s", userId, e.getMessage()));
        }
    }
}

// --- 6. User Service (Business Logic) ---
@Service
class UserService {
    private final UserRepository userRepository;
    private final RemoteSyncService remoteSyncService;

    public UserService(UserRepository userRepository, RemoteSyncService remoteSyncService) {
        this.userRepository = userRepository;
        this.remoteSyncService = remoteSyncService;
    }

    public UserResponse createUser(UserRequest userRequest) {
        if (userRepository.findByEmail(userRequest.getEmail()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User with this email already exists.");
        }
        User user = User.builder()
                .firstName(userRequest.getFirstName())
                .lastName(userRequest.getLastName())
                .email(userRequest.getEmail())
                .build();
        User savedUser = userRepository.save(user);
        remoteSyncService.syncUser(savedUser, SyncAction.CREATE); // Asynchronous sync
        return UserResponse.fromEntity(savedUser);
    }

    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with ID: " + id));
        return UserResponse.fromEntity(user);
    }

    public Page<UserResponse> getAllUsers(String emailFilter, Pageable pageable) {
        Page<User> usersPage;
        if (emailFilter != null && !emailFilter.trim().isEmpty()) {
            usersPage = userRepository.findByEmailContainingIgnoreCase(emailFilter, pageable);
        } else {
            usersPage = userRepository.findAll(pageable);
        }
        return usersPage.map(UserResponse::fromEntity);
    }

    public UserResponse updateUser(Long id, UserRequest userRequest) {
        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with ID: " + id));

        // Check if email is changed and if new email already exists for another user
        if (!existingUser.getEmail().equalsIgnoreCase(userRequest.getEmail())) {
            userRepository.findByEmail(userRequest.getEmail()).ifPresent(u -> {
                if (!u.getId().equals(id)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "User with this email already exists.");
                }
            });
        }

        existingUser.setFirstName(userRequest.getFirstName());
        existingUser.setLastName(userRequest.getLastName());
        existingUser.setEmail(userRequest.getEmail());
        User updatedUser = userRepository.save(existingUser);
        remoteSyncService.syncUser(updatedUser, SyncAction.UPDATE); // Asynchronous sync
        return UserResponse.fromEntity(updatedUser);
    }

    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with ID: " + id);
        }
        userRepository.deleteById(id);
        remoteSyncService.syncUserDeletion(id); // Asynchronous sync
    }
}

// --- 7. User Controller (REST API) ---
@RestController
@RequestMapping("/api/users")
class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<UserResponse> createUser(@RequestBody @jakarta.validation.Valid UserRequest userRequest) {
        UserResponse newUser = userService.createUser(userRequest);
        return new ResponseEntity<>(newUser, HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        UserResponse user = userService.getUserById(id);
        return ResponseEntity.ok(user);
    }

    @GetMapping
    public ResponseEntity<Page<UserResponse>> getAllUsers(
            @RequestParam(required = false) String email,
            Pageable pageable) { // Spring Data automatically resolves Pageable from query params (page, size, sort)
        Page<UserResponse> usersPage = userService.getAllUsers(email, pageable);
        return ResponseEntity.ok(usersPage);
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long id, @RequestBody @jakarta.validation.Valid UserRequest userRequest) {
        UserResponse updatedUser = userService.updateUser(id, userRequest);
        return ResponseEntity.ok(updatedUser);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}

// --- 8. Main Spring Boot Application ---
@SpringBootApplication
@EnableAsync // Enable asynchronous method execution in Spring
public class UserManagementApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserManagementApplication.class, args);
    }

    // Optional: Configure a custom TaskExecutor for @Async methods
    // @Bean
    // public Executor taskExecutor() {
    //     ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    //     executor.setCorePoolSize(2);
    //     executor.setMaxPoolSize(5);
    //     executor.setQueueCapacity(500);
    //     executor.setThreadNamePrefix("RemoteSync-");
    //     executor.initialize();
    //     return executor;
    // }
}

// --- 9. application.properties (create this file in src/main/resources) ---
/*
# H2 Database Configuration (in-memory)
spring.datasource.url=jdbc:h2:mem:userdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
spring.datasource.driverClassName=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=

# JPA/Hibernate Configuration
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.hibernate.ddl-auto=update # 'create-drop' for fresh start every time, 'update' to keep data
spring.jpa.show-sql=true # Show SQL queries in console

# Logging
logging.level.org.springframework.web=INFO
logging.level.com.siemens.gpt=DEBUG # Set logging level for your package
*/