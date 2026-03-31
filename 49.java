import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

// --- 1. Core Data Models ---

/**
 * Represents a single news article.
 */
class NewsArticle {
    private String id;
    private String title;
    private String content;
    private String category;
    private String source;
    private LocalDateTime publishDate;

    public NewsArticle(String id, String title, String content, String category, String source, LocalDateTime publishDate) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.category = category;
        this.source = source;
        this.publishDate = publishDate;
    }

    // Getters
    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getCategory() { return category; }
    public String getSource() { return source; }
    public LocalDateTime getPublishDate() { return publishDate; }

    @Override
    public String toString() {
        return String.format("ID: %s | Title: %s | Category: %s | Source: %s | Published: %s",
                id, title, category, source, publishDate.format(DateTimeFormatter.ofPattern("HH:mm")));
    }
}

/**
 * Represents a user of the news aggregator.
 */
class User {
    private String id;
    private String username;
    private String passwordHash; // In real app, this would be hashed and salted
    private Map<String, Double> preferences; // Category -> Interest Score (0.0 to 1.0)
    private List<String> notificationKeywords;
    private List<String> blockedKeywords;

    public User(String id, String username, String passwordHash) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.preferences = new ConcurrentHashMap<>();
        this.notificationKeywords = Collections.synchronizedList(new ArrayList<>());
        this.blockedKeywords = Collections.synchronizedList(new ArrayList<>());
    }

    // Getters
    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Map<String, Double> getPreferences() { return Collections.unmodifiableMap(preferences); }
    public List<String> getNotificationKeywords() { return Collections.unmodifiableList(notificationKeywords); }
    public List<String> getBlockedKeywords() { return Collections.unmodifiableList(blockedKeywords); }

    // Setters for mutable properties
    public void setPreferences(Map<String, Double> preferences) {
        this.preferences.clear();
        this.preferences.putAll(preferences);
    }
    public void setNotificationKeywords(List<String> notificationKeywords) {
        this.notificationKeywords.clear();
        this.notificationKeywords.addAll(notificationKeywords);
    }
    public void setBlockedKeywords(List<String> blockedKeywords) {
        this.blockedKeywords.clear();
        this.blockedKeywords.addAll(blockedKeywords);
    }

    // Utility for preference update
    public void updatePreference(String category, double change) {
        preferences.compute(category, (k, v) -> {
            if (v == null) return Math.min(1.0, Math.max(0.0, change));
            return Math.min(1.0, Math.max(0.0, v + change));
        });
    }

    @Override
    public String toString() {
        return String.format("User ID: %s, Username: %s", id, username);
    }
}

// --- 2. News Sources (Simulation) ---

/**
 * Interface for fetching news articles.
 */
interface MockNewsSource {
    String getName();
    List<NewsArticle> getLatestNews();
}

/**
 * Simulates a news source by generating random articles.
 */
class RandomNewsGenerator implements MockNewsSource {
    private String name;
    private AtomicLong articleIdCounter = new AtomicLong();
    private Random random = new Random();
    private List<String> categories = Arrays.asList("Technology", "Sports", "Politics", "Business", "Science", "Health");
    private List<String> techKeywords = Arrays.asList("AI", "Machine Learning", "Cybersecurity", "Blockchain", "Quantum Computing");
    private List<String> sportsKeywords = Arrays.asList("Football", "Basketball", "Olympics", "Championship", "Athlete");
    private List<String> politicsKeywords = Arrays.asList("Government", "Election", "Policy", "Legislation", "Diplomacy");
    private List<String> businessKeywords = Arrays.asList("Market", "Economy", "Stocks", "Investment", "Merger");
    private List<String> scienceKeywords = Arrays.asList("Discovery", "Research", "Space", "Physics", "Biology");
    private List<String> healthKeywords = Arrays.asList("Medicine", "Vaccine", "Pandemic", "Wellness", "Fitness");

    public RandomNewsGenerator(String name) {
        this.name = name;
    }

    @Override
    public String getName() { return name; }

    @Override
    public List<NewsArticle> getLatestNews() {
        List<NewsArticle> articles = new ArrayList<>();
        int numArticles = 1 + random.nextInt(3); // Generate 1-3 articles per fetch

        for (int i = 0; i < numArticles; i++) {
            String category = categories.get(random.nextInt(categories.size()));
            String keyword = getRandomKeywordForCategory(category);
            String title = generateTitle(category, keyword);
            String content = generateContent(title, category, keyword);
            String id = name.substring(0, 2).toUpperCase() + "-" + articleIdCounter.getAndIncrement();
            articles.add(new NewsArticle(id, title, content, category, name, LocalDateTime.now()));
        }
        return articles;
    }

    private String getRandomKeywordForCategory(String category) {
        switch (category) {
            case "Technology": return techKeywords.get(random.nextInt(techKeywords.size()));
            case "Sports": return sportsKeywords.get(random.nextInt(sportsKeywords.size()));
            case "Politics": return politicsKeywords.get(random.nextInt(politicsKeywords.size()));
            case "Business": return businessKeywords.get(random.nextInt(businessKeywords.size()));
            case "Science": return scienceKeywords.get(random.nextInt(scienceKeywords.size()));
            case "Health": return healthKeywords.get(random.nextInt(healthKeywords.size()));
            default: return "News";
        }
    }

    private String generateTitle(String category, String keyword) {
        return String.format("%s Breakthrough in %s: New %s Implications", category, keyword, category);
    }

    private String generateContent(String title, String category, String keyword) {
        return String.format("A recent report indicates significant developments in the field of %s, particularly concerning %s. Experts suggest this %s breakthrough could have far-reaching effects on global industries. Further details are expected soon.", category, keyword, category);
    }
}

// --- 3. Preference Analysis (Simulated ML) ---

/**
 * Simulates a machine learning model for analyzing user preferences and personalizing feeds.
 */
class PreferenceAnalyzer {
    private static final double PREFERENCE_BOOST = 0.1; // How much preference increases when an article is read
    private static final double PREFERENCE_DECAY = 0.01; // Small decay for unread categories

    /**
     * Updates a user's preferences based on an article they interacted with (e.g., read).
     */
    public void updatePreferences(User user, NewsArticle article) {
        user.updatePreference(article.getCategory(), PREFERENCE_BOOST);
        // Optionally, decay other preferences slightly
        user.getPreferences().keySet().forEach(cat -> {
            if (!cat.equals(article.getCategory())) {
                user.updatePreference(cat, -PREFERENCE_DECAY);
            }
        });
        System.out.println(String.format("[ML] User %s's preference for %s updated. Current: %.2f",
                user.getUsername(), article.getCategory(), user.getPreferences().getOrDefault(article.getCategory(), 0.0)));
    }

    /**
     * Generates a personalized news feed for a user based on their preferences and filters.
     */
    public List<NewsArticle> getPersonalizedFeed(User user, List<NewsArticle> allArticles) {
        return allArticles.stream()
                // 1. Filter out blocked content
                .filter(article -> user.getBlockedKeywords().stream()
                        .noneMatch(keyword -> article.getTitle().toLowerCase().contains(keyword.toLowerCase()) ||
                                              article.getContent().toLowerCase().contains(keyword.toLowerCase())))
                // 2. Score articles based on user preferences
                .map(article -> new AbstractMap.SimpleEntry<>(article, calculateArticleScore(user, article)))
                // 3. Sort by score (highest first) and then by publish date (newest first)
                .sorted((entry1, entry2) -> {
                    int scoreCompare = Double.compare(entry2.getValue(), entry1.getValue()); // Descending score
                    if (scoreCompare != 0) return scoreCompare;
                    return entry2.getKey().getPublishDate().compareTo(entry1.getKey().getPublishDate()); // Descending date
                })
                // 4. Extract articles
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private double calculateArticleScore(User user, NewsArticle article) {
        double categoryScore = user.getPreferences().getOrDefault(article.getCategory(), 0.0);
        // Add a small boost for newer articles
        long hoursSincePublished = java.time.Duration.between(article.getPublishDate(), LocalDateTime.now()).toHours();
        double freshnessScore = Math.max(0, 1.0 - (hoursSincePublished / 24.0)); // Max 1.0, decays over 24 hours

        return categoryScore * 0.7 + freshnessScore * 0.3; // Weighted score
    }
}

// --- 4. News Aggregator Service ---

/**
 * Manages the collection, storage, and personalization of news articles.
 */
class NewsAggregatorService {
    private List<MockNewsSource> newsSources;
    private Map<String, NewsArticle> allArticles; // Article ID -> NewsArticle
    private PreferenceAnalyzer preferenceAnalyzer;
    private UserManagementService userManagementService; // Dependency to get all users for notifications

    public NewsAggregatorService(UserManagementService userManagementService) {
        this.newsSources = new ArrayList<>();
        this.allArticles = new ConcurrentHashMap<>();
        this.preferenceAnalyzer = new PreferenceAnalyzer();
        this.userManagementService = userManagementService;

        // Initialize with some mock news sources
        newsSources.add(new RandomNewsGenerator("TechDaily"));
        newsSources.add(new RandomNewsGenerator("GlobalReport"));
        newsSources.add(new RandomNewsGenerator("SportsUpdate"));

        System.out.println("[Aggregator] Initialized with " + newsSources.size() + " news sources.");
    }

    /**
     * Fetches new articles from all sources and adds them to the collection.
     * Also checks for notification alerts for all users.
     */
    public void fetchAndAggregateNews() {
        System.out.println("\n[Aggregator] Fetching new news...");
        List<NewsArticle> newlyFetchedArticles = new ArrayList<>();

        for (MockNewsSource source : newsSources) {
            List<NewsArticle> latest = source.getLatestNews();
            for (NewsArticle article : latest) {
                if (!allArticles.containsKey(article.getId())) { // Only add new articles
                    allArticles.put(article.getId(), article);
                    newlyFetchedArticles.add(article);
                }
            }
        }
        System.out.println(String.format("[Aggregator] Fetched %d new articles. Total articles: %d", newlyFetchedArticles.size(), allArticles.size()));

        // Check for notifications for all users
        if (!newlyFetchedArticles.isEmpty()) {
            userManagementService.getAllUsers().forEach(user ->
                checkAndNotify(user, newlyFetchedArticles)
            );
        }
    }

    /**
     * Checks if any of the new articles match a user's notification keywords.
     */
    private void checkAndNotify(User user, List<NewsArticle> newArticles) {
        if (user.getNotificationKeywords().isEmpty()) {
            return;
        }

        for (NewsArticle article : newArticles) {
            boolean matches = user.getNotificationKeywords().stream()
                    .anyMatch(keyword -> article.getTitle().toLowerCase().contains(keyword.toLowerCase()) ||
                                          article.getContent().toLowerCase().contains(keyword.toLowerCase()));
            if (matches) {
                System.out.println(String.format("[NOTIFICATION for %s] New article matching your alerts: %s (Category: %s, Source: %s)",
                        user.getUsername(), article.getTitle(), article.getCategory(), article.getSource()));
            }
        }
    }

    /**
     * Gets a personalized news feed for a specific user.
     */
    public List<NewsArticle> getPersonalizedFeedForUser(User user) {
        return preferenceAnalyzer.getPersonalizedFeed(user, new ArrayList<>(allArticles.values()));
    }

    /**
     * Retrieves a specific article by ID.
     */
    public Optional<NewsArticle> getArticleById(String articleId) {
        return Optional.ofNullable(allArticles.get(articleId));
    }

    /**
     * Marks an article as "read" by a user, updating their preferences.
     */
    public void markArticleAsRead(User user, NewsArticle article) {
        preferenceAnalyzer.updatePreferences(user, article);
    }

    /**
     * Returns all aggregated articles (for general listing).
     */
    public List<NewsArticle> getAllAggregatedArticles() {
        return new ArrayList<>(allArticles.values());
    }
}

// --- 5. User Management Service ---

/**
 * Manages user accounts and profiles.
 */
class UserManagementService {
    private Map<String, User> users; // userId -> User
    private Map<String, String> usernameToId; // username -> userId
    private AtomicLong idCounter = new AtomicLong();

    public UserManagementService() {
        this.users = new ConcurrentHashMap<>();
        this.usernameToId = new ConcurrentHashMap<>();
        System.out.println("[UserMgmt] User Management Service initialized.");

        // Seed some initial users
        registerUser("alice", "pass123");
        registerUser("bob", "secret");
        updatePreferences(users.get(usernameToId.get("alice")), new HashMap<>() {{ put("Technology", 0.8); put("Science", 0.6); }});
        updateNotificationKeywords(users.get(usernameToId.get("alice")), Arrays.asList("AI", "Cybersecurity"));
        updateBlockedKeywords(users.get(usernameToId.get("alice")), Arrays.asList("politics"));
        updatePreferences(users.get(usernameToId.get("bob")), new HashMap<>() {{ put("Sports", 0.9); put("Business", 0.7); }});
    }

    private String generateId() {
        return "USER-" + idCounter.getAndIncrement();
    }

    public Optional<User> registerUser(String username, String password) {
        if (usernameToId.containsKey(username)) {
            System.err.println("[UserMgmt] Registration failed: Username " + username + " already exists.");
            return Optional.empty();
        }
        String userId = generateId();
        User newUser = new User(userId, username, hashPassword(password));
        users.put(userId, newUser);
        usernameToId.put(username, userId);
        System.out.println("[UserMgmt] Registered new user: " + username);
        return Optional.of(newUser);
    }

    public Optional<User> authenticateUser(String username, String password) {
        String userId = usernameToId.get(username);
        if (userId == null) {
            System.err.println("[UserMgmt] Authentication failed: User " + username + " not found.");
            return Optional.empty();
        }
        User user = users.get(userId);
        if (user != null && user.getPasswordHash().equals(hashPassword(password))) {
            System.out.println("[UserMgmt] User " + username + " authenticated successfully.");
            return Optional.of(user);
        }
        System.err.println("[UserMgmt] Authentication failed: Invalid password for " + username);
        return Optional.empty();
    }

    public Optional<User> getUserById(String id) {
        return Optional.ofNullable(users.get(id));
    }

    public Optional<User> getUserByUsername(String username) {
        return Optional.ofNullable(usernameToId.get(username)).flatMap(this::getUserById);
    }

    public List<User> getAllUsers() {
        return new ArrayList<>(users.values());
    }

    public void updatePreferences(User user, Map<String, Double> newPreferences) {
        user.setPreferences(newPreferences);
        System.out.println("[UserMgmt] Preferences updated for user: " + user.getUsername());
    }

    public void updateNotificationKeywords(User user, List<String> keywords) {
        user.setNotificationKeywords(keywords);
        System.out.println("[UserMgmt] Notification keywords updated for user: " + user.getUsername());
    }

    public void updateBlockedKeywords(User user, List<String> keywords) {
        user.setBlockedKeywords(keywords);
        System.out.println("[UserMgmt] Blocked keywords updated for user: " + user.getUsername());
    }

    private String hashPassword(String password) {
        // Simplified hashing for simulation. Use proper hashing (e.g., BCrypt) in production.
        return "HASH_" + password;
    }
}

// --- 6. News Scheduler ---

/**
 * Schedules periodic news fetching and other background tasks.
 */
class NewsScheduler {
    private NewsAggregatorService newsAggregatorService;
    private ScheduledExecutorService scheduler;
    private long fetchIntervalSeconds;

    public NewsScheduler(NewsAggregatorService newsAggregatorService, long fetchIntervalSeconds) {
        this.newsAggregatorService = newsAggregatorService;
        this.fetchIntervalSeconds = fetchIntervalSeconds;
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        System.out.println(String.format("[Scheduler] News fetching scheduled every %d seconds.", fetchIntervalSeconds));
    }

    public void start() {
        scheduler.scheduleAtFixedRate(newsAggregatorService::fetchAndAggregateNews,
                                      0, // Initial delay
                                      fetchIntervalSeconds,
                                      TimeUnit.SECONDS);
    }

    public void stop() {
        System.out.println("[Scheduler] Shutting down...");
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                System.err.println("[Scheduler] Did not terminate gracefully. Forcing shutdown.");
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            scheduler.shutdownNow();
        }
        System.out.println("[Scheduler] Shut down.");
    }
}

// --- 7. Main Application ---

/**
 * The main application class that simulates the Personalized Automated News Aggregator.
 * Provides a CLI for user interaction and orchestrates services.
 *
 * DISCLAIMER: This is a conceptual Java simulation. A real-world news aggregator
 * would involve:
 * - Real-time data integration from actual news APIs or web scraping.
 * - Advanced machine learning models for personalized recommendations.
 * - Robust, scalable databases for storing articles and user data.
 * - A rich graphical user interface (web/mobile) for user interaction.
 * - Real-time push notifications.
 * This simulation focuses on the logical structure and interaction flow within a Java context.
 */
public class NewsAggregatorApp {
    private UserManagementService userManagementService;
    private NewsAggregatorService newsAggregatorService;
    private NewsScheduler newsScheduler;

    private Scanner scanner;
    private User currentUser; // Represents the currently logged-in user
    private volatile boolean running = true;

    public NewsAggregatorApp() {
        this.userManagementService = new UserManagementService();
        this.newsAggregatorService = new NewsAggregatorService(userManagementService);
        // Fetch news every 15 seconds for simulation purposes
        this.newsScheduler = new NewsScheduler(newsAggregatorService, 15);
        this.scanner = new Scanner(System.in);
    }

    public void startApp() {
        System.out.println("\n--- Personalized Automated News Aggregator ---");
        System.out.println("Welcome! Get your news tailored just for you.");
        printHelp();

        newsScheduler.start(); // Start background news fetching

        handleUserInput(); // Handle user commands
    }

    private void handleUserInput() {
        while (running) {
            System.out.print("\nNewsAggregator> ");
            String commandLine = scanner.nextLine().trim();
            String[] parts = commandLine.split(" ", 2);
            String command = parts[0].toLowerCase();
            String arg = parts.length > 1 ? parts[1] : "";

            if ("exit".equalsIgnoreCase(command)) {
                running = false;
            } else if ("help".equalsIgnoreCase(command)) {
                printHelp();
            } else if ("register".equalsIgnoreCase(command)) {
                handleRegister();
            } else if ("login".equalsIgnoreCase(command)) {
                handleLogin();
            } else if ("logout".equalsIgnoreCase(command)) {
                handleLogout();
            } else if (currentUser == null) {
                System.out.println("Please login first. Type 'login' or 'register'.");
            } else { // Commands requiring login
                switch (command) {
                    case "list_all":
                        listAllNews();
                        break;
                    case "read":
                        handleReadArticle(arg);
                        break;
                    case "my_feed":
                        viewMyFeed();
                        break;
                    case "set_prefs":
                        handleSetPreferences();
                        break;
                    case "view_prefs":
                        viewPreferences();
                        break;
                    case "set_alerts":
                        handleSetAlerts(arg);
                        break;
                    case "view_alerts":
                        viewAlerts();
                        break;
                    case "set_filters":
                        handleSetFilters(arg);
                        break;
                    case "view_filters":
                        viewFilters();
                        break;
                    default:
                        System.out.println("Unknown command. Type 'help' for options.");
                        break;
                }
            }
        }
    }

    private void printHelp() {
        System.out.println("\n--- Available Commands ---");
        if (currentUser == null) {
            System.out.println("  register              - Create a new account.");
            System.out.println("  login                 - Log in to your account.");
        } else {
            System.out.println(String.format("  (Logged in as: %s)", currentUser.getUsername()));
            System.out.println("  logout                - Log out from your account.");
            System.out.println("  list_all              - List all aggregated news articles.");
            System.out.println("  read <article_id>     - Read an article and update preferences.");
            System.out.println("  my_feed               - View your personalized news feed.");
            System.out.println("  set_prefs             - Set/update your category preferences.");
            System.out.println("  view_prefs            - View your current preferences.");
            System.out.println("  set_alerts <keywords> - Set keywords for notification alerts (comma-separated).");
            System.out.println("  view_alerts           - View your current alert keywords.");
            System.out.println("  set_filters <keywords>- Set keywords to block from your feed (comma-separated).");
            System.out.println("  view_filters          - View your current blocked keywords.");
        }
        System.out.println("  help                  - Display this help message.");
        System.out.println("  exit                  - Exit the application.");
        System.out.println("--------------------------");
    }

    private void handleRegister() {
        System.out.print("Enter desired username: ");
        String username = scanner.nextLine();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();
        userManagementService.registerUser(username, password).ifPresent(
                user -> System.out.println("Registration successful! You can now log in.")
        );
    }

    private void handleLogin() {
        System.out.print("Enter username: ");
        String username = scanner.nextLine();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();
        userManagementService.authenticateUser(username, password).ifPresentOrElse(
                user -> {
                    currentUser = user;
                    System.out.println("Login successful! Welcome, " + user.getUsername() + ".");
                },
                () -> System.out.println("Login failed.")
        );
    }

    private void handleLogout() {
        if (currentUser != null) {
            System.out.println("Goodbye, " + currentUser.getUsername() + "!");
            currentUser = null;
        } else {
            System.out.println("Not logged in.");
        }
    }

    private void listAllNews() {
        System.out.println("\n--- All Aggregated News ---");
        List<NewsArticle> articles = newsAggregatorService.getAllAggregatedArticles();
        if (articles.isEmpty()) {
            System.out.println("No news articles aggregated yet. Please wait for the next fetch cycle.");
        } else {
            articles.stream()
                    .sorted(Comparator.comparing(NewsArticle::getPublishDate).reversed())
                    .forEach(System.out::println);
        }
        System.out.println("---------------------------");
    }

    private void handleReadArticle(String articleId) {
        if (articleId.isEmpty()) {
            System.out.println("Usage: read <article_id>");
            return;
        }
        newsAggregatorService.getArticleById(articleId).ifPresentOrElse(
                article -> {
                    System.out.println("\n--- Reading Article ---");
                    System.out.println("Title: " + article.getTitle());
                    System.out.println("Category: " + article.getCategory());
                    System.out.println("Source: " + article.getSource());
                    System.out.println("Published: " + article.getPublishDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
                    System.out.println("\nContent:\n" + article.getContent());
                    System.out.println("-----------------------\n");
                    newsAggregatorService.markArticleAsRead(currentUser, article);
                },
                () -> System.out.println("Article with ID '" + articleId + "' not found.")
        );
    }

    private void viewMyFeed() {
        System.out.println(String.format("\n--- %s's Personalized News Feed ---", currentUser.getUsername()));
        List<NewsArticle> personalizedFeed = newsAggregatorService.getPersonalizedFeedForUser(currentUser);
        if (personalizedFeed.isEmpty()) {
            System.out.println("Your personalized feed is empty. Try reading some articles to set preferences, or wait for more news.");
        } else {
            personalizedFeed.stream().limit(10) // Show top 10 for brevity
                    .forEach(System.out::println);
        }
        System.out.println("------------------------------------");
    }

    private void handleSetPreferences() {
        System.out.println("Enter your preferences as 'Category:Score', separated by commas (e.g., Technology:0.8,Sports:0.3).");
        System.out.println("Scores should be between 0.0 and 1.0. Existing preferences will be overwritten.");
        System.out.print("Your preferences: ");
        String input = scanner.nextLine();
        Map<String, Double> newPreferences = new HashMap<>();
        try {
            for (String pair : input.split(",")) {
                String[] parts = pair.trim().split(":");
                if (parts.length == 2) {
                    String category = parts[0].trim();
                    double score = Double.parseDouble(parts[1].trim());
                    if (score >= 0.0 && score <= 1.0) {
                        newPreferences.put(category, score);
                    } else {
                        System.err.println("Invalid score for " + category + ". Must be between 0.0 and 1.0.");
                    }
                }
            }
            userManagementService.updatePreferences(currentUser, newPreferences);
        } catch (NumberFormatException e) {
            System.err.println("Invalid score format. Please use numbers for scores.");
        }
    }

    private void viewPreferences() {
        System.out.println(String.format("\n--- %s's Preferences ---", currentUser.getUsername()));
        if (currentUser.getPreferences().isEmpty()) {
            System.out.println("No preferences set yet. Use 'set_prefs' to define them.");
        } else {
            currentUser.getPreferences().forEach((category, score) ->
                    System.out.printf("  %s: %.2f\n", category, score)
            );
        }
        System.out.println("-------------------------");
    }

    private void handleSetAlerts(String keywordsInput) {
        if (keywordsInput.isEmpty()) {
            System.out.println("Usage: set_alerts <keyword1,keyword2,...>");
            return;
        }
        List<String> keywords = Arrays.stream(keywordsInput.split(","))
                                    .map(String::trim)
                                    .filter(s -> !s.isEmpty())
                                    .collect(Collectors.toList());
        userManagementService.updateNotificationKeywords(currentUser, keywords);
    }

    private void viewAlerts() {
        System.out.println(String.format("\n--- %s's Alert Keywords ---", currentUser.getUsername()));
        if (currentUser.getNotificationKeywords().isEmpty()) {
            System.out.println("No alert keywords set yet. Use 'set_alerts' to define them.");
        } else {
            currentUser.getNotificationKeywords().forEach(keyword -> System.out.println("  - " + keyword));
        }
        System.out.println("----------------------------");
    }

    private void handleSetFilters(String keywordsInput) {
        if (keywordsInput.isEmpty()) {
            System.out.println("Usage: set_filters <keyword1,keyword2,...>");
            return;
        }
        List<String> keywords = Arrays.stream(keywordsInput.split(","))
                                    .map(String::trim)
                                    .filter(s -> !s.isEmpty())
                                    .collect(Collectors.toList());
        userManagementService.updateBlockedKeywords(currentUser, keywords);
    }

    private void viewFilters() {
        System.out.println(String.format("\n--- %s's Blocked Keywords ---", currentUser.getUsername()));
        if (currentUser.getBlockedKeywords().isEmpty()) {
            System.out.println("No blocked keywords set yet. Use 'set_filters' to define them.");
        } else {
            currentUser.getBlockedKeywords().forEach(keyword -> System.out.println("  - " + keyword));
        }
        System.out.println("----------------------------");
    }

    public void shutdown() {
        System.out.println("\n--- Shutting down News Aggregator ---");
        newsScheduler.stop();
        scanner.close();
        System.out.println("Application shut down successfully. Stay informed!");
    }

    public static void main(String[] args) {
        NewsAggregatorApp app = new NewsAggregatorApp();
        try {
            app.startApp();
        } finally {
            app.shutdown();
        }
    }
}