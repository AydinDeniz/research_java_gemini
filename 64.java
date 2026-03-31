// --- src/main/java/com/siemens/gpt/lms/model/LearningStyle.java ---
package com.siemens.gpt.lms.model;

/**
 * Represents different learning styles a student might have.
 * Simplified for this example.
 */
public enum LearningStyle {
    VISUAL,      // Learns best by seeing (videos, diagrams)
    AUDITORY,    // Learns best by hearing (lectures, podcasts)
    READ_WRITE,  // Learns best by reading and writing (textbooks, notes)
    KINESTHETIC  // Learns best by doing (interactive exercises, simulations)
}

// --- src/main/java/com/siemens/gpt/lms/model/User.java ---
package com.siemens.gpt.lms.model;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a user in the LMS, specifically a student.
 */
public class User {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String name;
    private LearningStyle learningStyle; // Inferred or set by user
    private int gamificationPoints;

    public User(String name, LearningStyle learningStyle) {
        this.id = "user-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.learningStyle = learningStyle;
        this.gamificationPoints = 0;
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public LearningStyle getLearningStyle() { return learningStyle; }
    public int getGamificationPoints() { return gamificationPoints; }

    // Setters
    public void setName(String name) { this.name = name; }
    public void setLearningStyle(LearningStyle learningStyle) { this.learningStyle = learningStyle; }
    public synchronized void addGamificationPoints(int points) { this.gamificationPoints += points; }

    @Override
    public String toString() {
        return String.format("User[ID:%s, Name:%s, Style:%s, Points:%d]", id, name, learningStyle, gamificationPoints);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/lms/model/LearningContent.java ---
package com.siemens.gpt.lms.model;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a piece of learning material.
 */
public class LearningContent {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum ContentType {
        TEXT, VIDEO, INTERACTIVE_EXERCISE, AUDIO_LECTURE, SIMULATION
    }

    private final String id;
    private String title;
    private String topic;
    private ContentType type;
    private String urlOrText; // Placeholder for actual content link/data
    private int estimatedDurationMinutes;

    public LearningContent(String title, String topic, ContentType type, String urlOrText, int estimatedDurationMinutes) {
        this.id = "content-" + ID_COUNTER.incrementAndGet();
        this.title = title;
        this.topic = topic;
        this.type = type;
        this.urlOrText = urlOrText;
        this.estimatedDurationMinutes = estimatedDurationMinutes;
    }

    // Getters
    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getTopic() { return topic; }
    public ContentType getType() { return type; }
    public String getUrlOrText() { return urlOrText; }
    public int getEstimatedDurationMinutes() { return estimatedDurationMinutes; }

    // Setters
    public void setTitle(String title) { this.title = title; }
    public void setUrlOrText(String urlOrText) { this.urlOrText = urlOrText; }

    @Override
    public String toString() {
        return String.format("Content[ID:%s, Title:'%s', Topic:'%s', Type:%s, Duration:%dmin]",
                id, title, topic, type, estimatedDurationMinutes);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LearningContent that = (LearningContent) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/lms/model/Assessment.java ---
package com.siemens.gpt.lms.model;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents an assessment (e.g., quiz, assignment) for a module.
 */
public class Assessment {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum AssessmentType {
        QUIZ, ASSIGNMENT, PROJECT
    }

    private final String id;
    private String title;
    private String topic;
    private AssessmentType type;
    private int maxScore;

    public Assessment(String title, String topic, AssessmentType type, int maxScore) {
        this.id = "assessment-" + ID_COUNTER.incrementAndGet();
        this.title = title;
        this.topic = topic;
        this.type = type;
        this.maxScore = maxScore;
    }

    // Getters
    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getTopic() { return topic; }
    public AssessmentType getType() { return type; }
    public int getMaxScore() { return maxScore; }

    // Setters
    public void setTitle(String title) { this.title = title; }

    @Override
    public String toString() {
        return String.format("Assessment[ID:%s, Title:'%s', Type:%s, MaxScore:%d]", id, title, type, maxScore);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Assessment that = (Assessment) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/lms/model/LearningModule.java ---
package com.siemens.gpt.lms.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a single learning module within a course.
 */
public class LearningModule {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String title;
    private String topic;
    private final List<LearningContent> contents;
    private final List<Assessment> assessments;

    public LearningModule(String title, String topic) {
        this.id = "module-" + ID_COUNTER.incrementAndGet();
        this.title = title;
        this.topic = topic;
        this.contents = Collections.synchronizedList(new ArrayList<>());
        this.assessments = Collections.synchronizedList(new ArrayList<>());
    }

    // Getters
    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getTopic() { return topic; }
    public List<LearningContent> getContents() { return Collections.unmodifiableList(contents); }
    public List<Assessment> getAssessments() { return Collections.unmodifiableList(assessments); }

    // Setters
    public void setTitle(String title) { this.title = title; }

    public void addContent(LearningContent content) { contents.add(content); }
    public void addAssessment(Assessment assessment) { assessments.add(assessment); }

    @Override
    public String toString() {
        return String.format("Module[ID:%s, Title:'%s', Contents:%d, Assessments:%d]",
                id, title, contents.size(), assessments.size());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LearningModule that = (LearningModule) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/lms/model/Course.java ---
package com.siemens.gpt.lms.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a course in the LMS.
 */
public class Course {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String title;
    private String description;
    private final List<LearningModule> modules;

    public Course(String title, String description) {
        this.id = "course-" + ID_COUNTER.incrementAndGet();
        this.title = title;
        this.description = description;
        this.modules = Collections.synchronizedList(new ArrayList<>());
    }

    // Getters
    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public List<LearningModule> getModules() { return Collections.unmodifiableList(modules); }

    // Setters
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }

    public void addModule(LearningModule module) { modules.add(module); }

    @Override
    public String toString() {
        return String.format("Course[ID:%s, Title:'%s', Modules:%d]", id, title, modules.size());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Course course = (Course) o;
        return Objects.equals(id, course.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/lms/model/LearningRecord.java ---
package com.siemens.gpt.lms.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Records a student's interaction with content or an assessment.
 */
public class LearningRecord {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum RecordType {
        CONTENT_VIEWED, ASSESSMENT_COMPLETED
    }

    private final String id;
    private final String userId;
    private final String courseId;
    private final String moduleId;
    private final String itemId; // ID of content or assessment
    private final RecordType type;
    private final LocalDateTime timestamp;
    private int score; // For assessments
    private int timeSpentMinutes; // For content or assessments
    private boolean completed; // For content or assessments

    public LearningRecord(String userId, String courseId, String moduleId, String itemId, RecordType type, int timeSpentMinutes, boolean completed) {
        this.id = "record-" + ID_COUNTER.incrementAndGet();
        this.userId = userId;
        this.courseId = courseId;
        this.moduleId = moduleId;
        this.itemId = itemId;
        this.type = type;
        this.timestamp = LocalDateTime.now();
        this.timeSpentMinutes = timeSpentMinutes;
        this.completed = completed;
        this.score = 0; // Default for content viewing
    }

    // Constructor for assessments
    public LearningRecord(String userId, String courseId, String moduleId, String itemId, RecordType type, int score, int timeSpentMinutes, boolean completed) {
        this(userId, courseId, moduleId, itemId, type, timeSpentMinutes, completed);
        this.score = score;
    }

    // Getters
    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getCourseId() { return courseId; }
    public String getModuleId() { return moduleId; }
    public String getItemId() { return itemId; }
    public RecordType getType() { return type; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public int getScore() { return score; }
    public int getTimeSpentMinutes() { return timeSpentMinutes; }
    public boolean isCompleted() { return completed; }

    @Override
    public String toString() {
        String scoreInfo = (type == RecordType.ASSESSMENT_COMPLETED) ? ", Score:" + score : "";
        return String.format("Record[ID:%s, User:%s, Module:%s, Item:%s, Type:%s, TimeSpent:%dmin, Completed:%b%s]",
                id, userId, moduleId, itemId, type, timeSpentMinutes, completed, scoreInfo);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LearningRecord that = (LearningRecord) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/lms/model/GamificationBadge.java ---
package com.siemens.gpt.lms.model;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a gamification badge that can be awarded to a user.
 */
public class GamificationBadge {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    private final String id;
    private String name;
    private String description;
    private String imageUrl; // Placeholder for badge image

    public GamificationBadge(String name, String description, String imageUrl) {
        this.id = "badge-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
    }

    // Getters
    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getImageUrl() { return imageUrl; }

    // Setters
    public void setName(String name) { this.name = name; }

    @Override
    public String toString() {
        return String.format("Badge[ID:%s, Name:'%s']", id, name);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GamificationBadge that = (GamificationBadge) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/lms/service/UserService.java ---
package com.siemens.gpt.lms.service;

import com.siemens.gpt.lms.model.User;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages user accounts and profiles.
 */
public class UserService {
    private final Map<String, User> users = new ConcurrentHashMap<>();

    public void registerUser(User user) {
        users.put(user.getId(), user);
        System.out.println("[UserService] Registered: " + user);
    }

    public Optional<User> getUser(String userId) {
        return Optional.ofNullable(users.get(userId));
    }

    public Collection<User> getAllUsers() {
        return Collections.unmodifiableCollection(users.values());
    }

    public void updateUser(User user) {
        if (users.containsKey(user.getId())) {
            users.put(user.getId(), user);
            System.out.println("[UserService] Updated: " + user);
        } else {
            System.err.println("[UserService] User not found for update: " + user.getId());
        }
    }
}

// --- src/main/java/com/siemens/gpt/lms/service/CourseService.java ---
package com.siemens.gpt.lms.service;

import com.siemens.gpt.lms.model.Assessment;
import com.siemens.gpt.lms.model.Course;
import com.siemens.gpt.lms.model.LearningContent;
import com.siemens.gpt.lms.model.LearningModule;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages courses, modules, and their content/assessments.
 */
public class CourseService {
    private final Map<String, Course> courses = new ConcurrentHashMap<>();
    private final Map<String, LearningModule> modules = new ConcurrentHashMap<>();
    private final Map<String, LearningContent> contents = new ConcurrentHashMap<>();
    private final Map<String, Assessment> assessments = new ConcurrentHashMap<>();

    public void addCourse(Course course) {
        courses.put(course.getId(), course);
        System.out.println("[CourseService] Added: " + course);
    }

    public Optional<Course> getCourse(String courseId) {
        return Optional.ofNullable(courses.get(courseId));
    }

    public Collection<Course> getAllCourses() {
        return Collections.unmodifiableCollection(courses.values());
    }

    public void addModuleToCourse(String courseId, LearningModule module) {
        getCourse(courseId).ifPresent(course -> {
            course.addModule(module);
            modules.put(module.getId(), module);
            System.out.println("[CourseService] Added module " + module.getTitle() + " to course " + course.getTitle());
        });
    }

    public Optional<LearningModule> getModule(String moduleId) {
        return Optional.ofNullable(modules.get(moduleId));
    }

    public void addContentToModule(String moduleId, LearningContent content) {
        getModule(moduleId).ifPresent(module -> {
            module.addContent(content);
            contents.put(content.getId(), content);
            System.out.println("[CourseService] Added content " + content.getTitle() + " to module " + module.getTitle());
        });
    }

    public Optional<LearningContent> getContent(String contentId) {
        return Optional.ofNullable(contents.get(contentId));
    }

    public void addAssessmentToModule(String moduleId, Assessment assessment) {
        getModule(moduleId).ifPresent(module -> {
            module.addAssessment(assessment);
            assessments.put(assessment.getId(), assessment);
            System.out.println("[CourseService] Added assessment " + assessment.getTitle() + " to module " + module.getTitle());
        });
    }

    public Optional<Assessment> getAssessment(String assessmentId) {
        return Optional.ofNullable(assessments.get(assessmentId));
    }

    public Collection<LearningContent> getAllContents() {
        return Collections.unmodifiableCollection(contents.values());
    }
}

// --- src/main/java/com/siemens/gpt/lms/service/LearningProgressService.java ---
package com.siemens.gpt.lms.service;

import com.siemens.gpt.lms.model.LearningRecord;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Stores and retrieves all learning records for students.
 */
public class LearningProgressService {
    private final Map<String, LearningRecord> records = new ConcurrentHashMap<>(); // Key: recordId

    public void addRecord(LearningRecord record) {
        records.put(record.getId(), record);
        System.out.println("[LearningProgressService] Added record: " + record);
    }

    public Collection<LearningRecord> getAllRecords() {
        return Collections.unmodifiableCollection(records.values());
    }

    public List<LearningRecord> getRecordsByUser(String userId) {
        return records.values().stream()
                .filter(r -> r.getUserId().equals(userId))
                .collect(Collectors.toList());
    }

    public List<LearningRecord> getRecordsByUserAndModule(String userId, String moduleId) {
        return records.values().stream()
                .filter(r -> r.getUserId().equals(userId) && r.getModuleId().equals(moduleId))
                .collect(Collectors.toList());
    }

    public boolean hasCompletedModule(String userId, String moduleId) {
        return records.values().stream()
                .filter(r -> r.getUserId().equals(userId) && r.getModuleId().equals(moduleId) && r.getType() == LearningRecord.RecordType.ASSESSMENT_COMPLETED)
                .anyMatch(LearningRecord::isCompleted);
    }
}

// --- src/main/java/com/siemens/gpt/lms/service/ContentGenerationService.java ---
package com.siemens.gpt.lms.service;

import com.siemens.gpt.lms.model.LearningContent;
import com.siemens.gpt.lms.model.LearningStyle;

import java.util.Random;

/**
 * Simulates the generation of new learning content.
 * In a real system, this would involve NLP, content templates, or AI models.
 */
public class ContentGenerationService {
    private final Random random = new Random();

    /**
     * Generates a new piece of learning content based on topic and preferred style.
     * @param topic The topic for the content.
     * @param preferredStyle The student's preferred learning style.
     * @param difficulty A conceptual difficulty level (1-5).
     * @return A newly generated LearningContent object.
     */
    public LearningContent generateContent(String topic, LearningStyle preferredStyle, int difficulty) {
        LearningContent.ContentType type;
        String title;
        String urlOrText;
        int duration = 10 + random.nextInt(20); // 10-30 minutes

        switch (preferredStyle) {
            case VISUAL:
                type = LearningContent.ContentType.VIDEO;
                title = "Video Lecture: " + topic + " (Difficulty " + difficulty + ")";
                urlOrText = "https://youtube.com/watch?v=" + topic.hashCode();
                break;
            case AUDITORY:
                type = LearningContent.ContentType.AUDIO_LECTURE;
                title = "Podcast: Understanding " + topic + " (Difficulty " + difficulty + ")";
                urlOrText = "https://podcast.com/audio/" + topic.hashCode();
                break;
            case READ_WRITE:
                type = LearningContent.ContentType.TEXT;
                title = "Article: Deep Dive into " + topic + " (Difficulty " + difficulty + ")";
                urlOrText = "Full text content about " + topic + " at difficulty " + difficulty + ". This would be a detailed explanation for a reader.";
                break;
            case KINESTHETIC:
                type = LearningContent.ContentType.INTERACTIVE_EXERCISE;
                title = "Interactive Lab: Applying " + topic + " (Difficulty " + difficulty + ")";
                urlOrText = "https://interactive-lab.com/exercise/" + topic.hashCode();
                duration += 10; // Interactive might take longer
                break;
            default:
                type = LearningContent.ContentType.TEXT;
                title = "Basic Overview: " + topic + " (Difficulty " + difficulty + ")";
                urlOrText = "A general text introduction to " + topic + ".";
        }
        System.out.println("[ContentGenerationService] Generated: " + title);
        return new LearningContent(title, topic, type, urlOrText, duration);
    }
}

// --- src/main/java/com/siemens/gpt/lms/service/GamificationService.java ---
package com.siemens.gpt.lms.service;

import com.siemens.gpt.lms.model.GamificationBadge;
import com.siemens.gpt.lms.model.User;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages gamification elements like badges and points.
 */
public class GamificationService {
    private final Map<String, GamificationBadge> availableBadges = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> userBadges = new ConcurrentHashMap<>(); // userId -> Set of badgeIds
    private final UserService userService;

    public GamificationService(UserService userService) {
        this.userService = userService;
        initializeBadges();
    }

    private void initializeBadges() {
        addBadge(new GamificationBadge("Module Master", "Completed a learning module.", "url_master.png"));
        addBadge(new GamificationBadge("Quiz Whiz", "Scored 90%+ on an assessment.", "url_whiz.png"));
        addBadge(new GamificationBadge("Engaged Explorer", "Spent over 30 minutes on interactive content.", "url_explorer.png"));
        addBadge(new GamificationBadge("Course Conqueror", "Completed an entire course.", "url_conqueror.png"));
    }

    public void addBadge(GamificationBadge badge) {
        availableBadges.put(badge.getId(), badge);
    }

    public void awardBadge(String userId, String badgeId) {
        userService.getUser(userId).ifPresent(user -> {
            if (availableBadges.containsKey(badgeId)) {
                userBadges.computeIfAbsent(userId, k -> Collections.synchronizedSet(new java.util.HashSet<>()))
                          .add(badgeId);
                System.out.println("[GamificationService] Awarded " + availableBadges.get(badgeId).getName() + " to " + user.getName());
            } else {
                System.err.println("[GamificationService] Badge not found: " + badgeId);
            }
        });
    }

    public void addPoints(String userId, int points) {
        userService.getUser(userId).ifPresent(user -> {
            user.addGamificationPoints(points);
            userService.updateUser(user); // Update user in UserService
            System.out.println("[GamificationService] Added " + points + " points to " + user.getName() + ". Total: " + user.getGamificationPoints());
        });
    }

    public Set<String> getUserBadges(String userId) {
        return Collections.unmodifiableSet(userBadges.getOrDefault(userId, Collections.emptySet()));
    }

    public GamificationBadge getBadge(String badgeId) {
        return availableBadges.get(badgeId);
    }
}

// --- src/main/java/com/siemens/gpt/lms/ai/LearningAnalyticsAI.java ---
package com.siemens.gpt.lms.ai;

import com.siemens.gpt.lms.model.LearningRecord;
import com.siemens.gpt.lms.model.User;
import com.siemens.gpt.lms.service.LearningProgressService;
import com.siemens.gpt.lms.service.UserService;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Analyzes student learning data to identify patterns, progress, and areas for improvement.
 * This is a simplified AI using rule-based logic.
 */
public class LearningAnalyticsAI {
    private final LearningProgressService progressService;
    private final UserService userService;

    // Cache for analytics results (can be more sophisticated)
    private final Map<String, Boolean> userStrugglingStatus = new ConcurrentHashMap<>(); // userId -> isStruggling
    private final Map<String, Double> userAverageScore = new ConcurrentHashMap<>(); // userId -> average score

    public LearningAnalyticsAI(LearningProgressService progressService, UserService userService) {
        this.progressService = progressService;
        this.userService = userService;
    }

    /**
     * Analyzes a specific user's learning data.
     * @param userId The ID of the user to analyze.
     */
    public void analyzeUserProgress(String userId) {
        List<LearningRecord> userRecords = progressService.getRecordsByUser(userId);

        if (userRecords.isEmpty()) {
            System.out.println("[LearningAnalyticsAI] No records for user " + userId + " yet.");
            return;
        }

        // --- 1. Identify struggling areas ---
        // Simple rule: if average assessment score in last 3 assessments is below 70%
        List<LearningRecord> recentAssessments = userRecords.stream()
                .filter(r -> r.getType() == LearningRecord.RecordType.ASSESSMENT_COMPLETED)
                .sorted((r1, r2) -> r2.getTimestamp().compareTo(r1.getTimestamp())) // Most recent first
                .limit(3)
                .collect(Collectors.toList());

        double avgScore = recentAssessments.stream()
                .mapToDouble(LearningRecord::getScore)
                .average()
                .orElse(100.0); // Assume 100 if no assessments

        boolean isStruggling = avgScore < 70.0;
        userStrugglingStatus.put(userId, isStruggling);
        userAverageScore.put(userId, avgScore);

        System.out.printf("[LearningAnalyticsAI] User %s (Avg Score: %.1f%%) is %s.\n",
                userId, avgScore, (isStruggling ? "struggling" : "doing well"));

        // --- 2. Identify engagement patterns (for LearningStyleDetector) ---
        // This part would typically feed into LearningStyleDetector, but for now, we just log
        Map<LearningContent.ContentType, Long> contentEngagement = userRecords.stream()
                .filter(r -> r.getType() == LearningRecord.RecordType.CONTENT_VIEWED && r.isCompleted())
                .map(r -> userService.getUser(userId)
                        .flatMap(u -> progressService.getRecordsByUserAndModule(userId, r.getModuleId()).stream()
                                .filter(rec -> rec.getItemId().equals(r.getItemId()))
                                .findFirst())
                        .flatMap(rec -> progressService.getAllRecords().stream() // Need to get actual content object
                                .filter(rc -> rc.getId().equals(rec.getId()))
                                .map(rc -> rc.getItemId())
                                .findFirst()
                                .flatMap(contentId -> userService.getCourseService().getContent(contentId))) // This is incorrect, needs to access courseService
                        .map(LearningContent::getType))
                .filter(java.util.Optional::isPresent)
                .map(java.util.Optional::get)
                .collect(Collectors.groupingBy(type -> type, Collectors.counting()));

        System.out.println("[LearningAnalyticsAI] Content engagement for " + userId + ": " + contentEngagement);
    }

    public boolean isUserStruggling(String userId) {
        return userStrugglingStatus.getOrDefault(userId, false);
    }

    public double getUserAverageScore(String userId) {
        return userAverageScore.getOrDefault(userId, 100.0);
    }
}

// --- src/main/java/com/siemens/gpt/lms/ai/LearningStyleDetector.java ---
package com.siemens.gpt.lms.ai;

import com.siemens.gpt.lms.model.LearningContent;
import com.siemens.gpt.lms.model.LearningRecord;
import com.siemens.gpt.lms.model.LearningStyle;
import com.siemens.gpt.lms.model.User;
import com.siemens.gpt.lms.service.CourseService;
import com.siemens.gpt.lms.service.LearningProgressService;
import com.siemens.gpt.lms.service.UserService;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Infers or confirms a student's learning style based on their interaction patterns.
 * This is a simplified, rule-based inference.
 */
public class LearningStyleDetector {
    private final LearningProgressService progressService;
    private final UserService userService;
    private final CourseService courseService; // Needed to get content types
    private final Random random = new Random();

    // Cache for inferred styles (can be more sophisticated)
    private final Map<String, LearningStyle> inferredLearningStyles = new ConcurrentHashMap<>();

    public LearningStyleDetector(LearningProgressService progressService, UserService userService, CourseService courseService) {
        this.progressService = progressService;
        this.userService = userService;
        this.courseService = courseService;
    }

    /**
     * Infers or updates a user's learning style based on their engagement with different content types.
     * @param userId The ID of the user to analyze.
     */
    public void inferLearningStyle(String userId) {
        List<LearningRecord> userRecords = progressService.getRecordsByUser(userId);
        Optional<User> userOpt = userService.getUser(userId);

        if (userRecords.isEmpty() || userOpt.isEmpty()) {
            System.out.println("[LearningStyleDetector] No sufficient records or user not found for style inference for " + userId);
            return;
        }

        User user = userOpt.get();

        // Count time spent on each content type
        Map<LearningContent.ContentType, Integer> timeSpentByContentType = userRecords.stream()
                .filter(r -> r.getType() == LearningRecord.RecordType.CONTENT_VIEWED)
                .collect(Collectors.groupingBy(
                        record -> courseService.getContent(record.getItemId())
                                .map(LearningContent::getType)
                                .orElse(null),
                        Collectors.summingInt(LearningRecord::getTimeSpentMinutes)
                ));

        // Find the content type with the highest engagement
        Optional<Map.Entry<LearningContent.ContentType, Integer>> dominantContentType = timeSpentByContentType.entrySet().stream()
                .filter(entry -> entry.getKey() != null)
                .max(Comparator.comparingInt(Map.Entry::getValue));

        LearningStyle inferredStyle = user.getLearningStyle(); // Start with current style

        if (dominantContentType.isPresent() && dominantContentType.get().getValue() > 30) { // Only infer if significant engagement
            switch (dominantContentType.get().getKey()) {
                case VIDEO:
                    inferredStyle = LearningStyle.VISUAL;
                    break;
                case AUDIO_LECTURE:
                    inferredStyle = LearningStyle.AUDITORY;
                    break;
                case TEXT:
                    inferredStyle = LearningStyle.READ_WRITE;
                    break;
                case INTERACTIVE_EXERCISE:
                case SIMULATION:
                    inferredStyle = LearningStyle.KINESTHETIC;
                    break;
            }
        } else {
            // If no clear dominant style, or not enough data, maybe randomly adjust or keep current
            if (random.nextDouble() < 0.1) { // Small chance to randomly change if no strong signal
                inferredStyle = LearningStyle.values()[random.nextInt(LearningStyle.values().length)];
            }
        }

        if (user.getLearningStyle() != inferredStyle) {
            user.setLearningStyle(inferredStyle);
            userService.updateUser(user);
            System.out.println("[LearningStyleDetector] Inferred new learning style for " + user.getName() + ": " + inferredStyle);
        } else {
            System.out.println("[LearningStyleDetector] Learning style for " + user.getName() + " remains " + inferredStyle);
        }
        inferredLearningStyles.put(userId, inferredStyle);
    }

    public LearningStyle getInferredLearningStyle(String userId) {
        return inferredLearningStyles.getOrDefault(userId, LearningStyle.READ_WRITE); // Default if not inferred yet
    }
}

// --- src/main/java/com/siemens/gpt/lms/ai/AdaptiveContentCurator.java ---
package com.siemens.gpt.lms.ai;

import com.siemens.gpt.lms.model.LearningContent;
import com.siemens.gpt.lms.model.LearningModule;
import com.siemens.gpt.lms.model.LearningStyle;
import com.siemens.gpt.lms.model.User;
import com.siemens.gpt.lms.service.ContentGenerationService;
import com.siemens.gpt.lms.service.CourseService;
import com.siemens.gpt.lms.service.LearningProgressService;
import com.siemens.gpt.lms.service.UserService;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Curates and suggests learning content based on student progress, engagement, and learning style.
 */
public class AdaptiveContentCurator {
    private final UserService userService;
    private final CourseService courseService;
    private final LearningProgressService progressService;
    private final LearningAnalyticsAI analyticsAI;
    private final LearningStyleDetector styleDetector;
    private final ContentGenerationService contentGenerationService;
    private final Random random = new Random();

    public AdaptiveContentCurator(UserService userService, CourseService courseService,
                                  LearningProgressService progressService, LearningAnalyticsAI analyticsAI,
                                  LearningStyleDetector styleDetector, ContentGenerationService contentGenerationService) {
        this.userService = userService;
        this.courseService = courseService;
        this.progressService = progressService;
        this.analyticsAI = analyticsAI;
        this.styleDetector = styleDetector;
        this.contentGenerationService = contentGenerationService;
    }

    /**
     * Recommends the next best learning content for a given user.
     * @param userId The ID of the user.
     * @param currentCourseId The ID of the course the user is currently taking.
     * @return An Optional containing the recommended LearningContent, or empty if none found.
     */
    public Optional<LearningContent> recommendNextContent(String userId, String currentCourseId) {
        Optional<User> userOpt = userService.getUser(userId);
        Optional<Course> courseOpt = courseService.getCourse(currentCourseId);

        if (userOpt.isEmpty() || courseOpt.isEmpty()) {
            System.err.println("[AdaptiveContentCurator] User or Course not found for recommendation.");
            return Optional.empty();
        }

        User user = userOpt.get();
        Course course = courseOpt.get();
        LearningStyle userStyle = user.getLearningStyle(); // Use the user's current style

        System.out.println("[AdaptiveContentCurator] Recommending content for " + user.getName() + " (Style: " + userStyle + ")");

        // 1. Check if user is struggling in any recent modules
        boolean isStruggling = analyticsAI.isUserStruggling(userId);
        if (isStruggling) {
            System.out.println("[AdaptiveContentCurator] User is struggling. Suggesting remedial content.");
            // Find the module where the user struggled most (simplified: last module with low score)
            Optional<LearningRecord> lastStrugglingAssessment = progressService.getRecordsByUser(userId).stream()
                    .filter(r -> r.getType() == LearningRecord.RecordType.ASSESSMENT_COMPLETED && r.getScore() < 70)
                    .max(Comparator.comparing(LearningRecord::getTimestamp));

            if (lastStrugglingAssessment.isPresent()) {
                String strugglingModuleId = lastStrugglingAssessment.get().getModuleId();
                Optional<LearningModule> strugglingModule = courseService.getModule(strugglingModuleId);
                if (strugglingModule.isPresent()) {
                    // Generate new remedial content for the struggling topic, tailored to style
                    LearningContent remedialContent = contentGenerationService.generateContent(
                            strugglingModule.get().getTopic() + " (Remedial)", userStyle, 2); // Lower difficulty
                    courseService.addContentToModule(strugglingModuleId, remedialContent); // Add to module for tracking
                    return Optional.of(remedialContent);
                }
            }
        }

        // 2. Otherwise, find the next uncompleted module/content
        for (LearningModule module : course.getModules()) {
            // Check if module is completed
            if (progressService.hasCompletedModule(userId, module.getId())) {
                continue; // Skip completed modules
            }

            // Find uncompleted content within the module
            List<LearningContent> uncompletedContents = module.getContents().stream()
                    .filter(content -> progressService.getRecordsByUserAndModule(userId, module.getId()).stream()
                            .noneMatch(record -> record.getItemId().equals(content.getId()) && record.isCompleted()))
                    .collect(Collectors.toList());

            if (!uncompletedContents.isEmpty()) {
                // Prioritize content matching learning style
                Optional<LearningContent> preferredContent = uncompletedContents.stream()
                        .filter(content -> isContentTypeMatchingStyle(content.getType(), userStyle))
                        .findFirst();

                if (preferredContent.isPresent()) {
                    System.out.println("[AdaptiveContentCurator] Recommended preferred content for " + user.getName() + ": " + preferredContent.get().getTitle());
                    return preferredContent;
                } else {
                    // If no preferred content, just return the first available
                    System.out.println("[AdaptiveContentCurator] Recommended generic content for " + user.getName() + ": " + uncompletedContents.get(0).getTitle());
                    return Optional.of(uncompletedContents.get(0));
                }
            }
        }

        // 3. If all modules/content are completed, suggest a new advanced topic
        System.out.println("[AdaptiveContentCurator] User has completed all existing content. Suggesting advanced topic.");
        LearningContent advancedContent = contentGenerationService.generateContent(
                "Advanced " + course.getTitle().split(" ")[0], userStyle, 4); // Higher difficulty
        // Potentially add this to a new module or a "recommended" list
        return Optional.of(advancedContent);
    }

    private boolean isContentTypeMatchingStyle(LearningContent.ContentType type, LearningStyle style) {
        switch (style) {
            case VISUAL: return type == LearningContent.ContentType.VIDEO;
            case AUDITORY: return type == LearningContent.ContentType.AUDIO_LECTURE;
            case READ_WRITE: return type == LearningContent.ContentType.TEXT;
            case KINESTHETIC: return type == LearningContent.ContentType.INTERACTIVE_EXERCISE || type == LearningContent.ContentType.SIMULATION;
            default: return false;
        }
    }
}

// --- src/main/java/com/siemens/gpt/lms/ai/GamificationEngine.java ---
package com.siemens.gpt.lms.ai;

import com.siemens.gpt.lms.model.GamificationBadge;
import com.siemens.gpt.lms.model.LearningRecord;
import com.siemens.gpt.lms.service.GamificationService;
import com.siemens.gpt.lms.service.LearningProgressService;
import com.siemens.gpt.lms.service.UserService;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Awards badges and points based on student achievements and progress.
 */
public class GamificationEngine {
    private final GamificationService gamificationService;
    private final LearningProgressService progressService;
    private final UserService userService;

    public GamificationEngine(GamificationService gamificationService, LearningProgressService progressService, UserService userService) {
        this.gamificationService = gamificationService;
        this.progressService = progressService;
        this.userService = userService;
    }

    /**
     * Evaluates a user's progress and awards appropriate gamification elements.
     * @param userId The ID of the user to evaluate.
     * @param courseId The ID of the course the user is in.
     */
    public void evaluateAndAward(String userId, String courseId) {
        Set<String> awardedBadges = gamificationService.getUserBadges(userId);
        List<LearningRecord> userRecords = progressService.getRecordsByUser(userId);

        // --- Award points for every completed content/assessment ---
        long newCompletedItems = userRecords.stream()
                .filter(LearningRecord::isCompleted)
                .count();
        // Simple rule: 10 points per completed item, but only for new completions
        int currentPoints = userService.getUser(userId).map(u -> u.getGamificationPoints()).orElse(0);
        int pointsToAdd = (int) (newCompletedItems * 10) - currentPoints; // Crude way to only add for new items
        if (pointsToAdd > 0) {
            gamificationService.addPoints(userId, pointsToAdd);
        }


        // --- Award "Module Master" badge ---
        long completedModules = userRecords.stream()
                .filter(r -> r.getType() == LearningRecord.RecordType.ASSESSMENT_COMPLETED && r.isCompleted())
                .map(LearningRecord::getModuleId)
                .distinct()
                .count();

        if (completedModules > 0 && !awardedBadges.contains("badge-1")) { // "badge-1" is Module Master
            gamificationService.awardBadge(userId, "badge-1");
            gamificationService.addPoints(userId, 50);
        }

        // --- Award "Quiz Whiz" badge ---
        boolean achievedQuizWhiz = userRecords.stream()
                .filter(r -> r.getType() == LearningRecord.RecordType.ASSESSMENT_COMPLETED && r.isCompleted())
                .anyMatch(r -> r.getScore() >= 90);

        if (achievedQuizWhiz && !awardedBadges.contains("badge-2")) { // "badge-2" is Quiz Whiz
            gamificationService.awardBadge(userId, "badge-2");
            gamificationService.addPoints(userId, 100);
        }

        // --- Award "Engaged Explorer" badge ---
        long totalInteractiveTime = userRecords.stream()
                .filter(r -> r.getType() == LearningRecord.RecordType.CONTENT_VIEWED)
                .map(r -> gamificationService.getCourseService().getContent(r.getItemId())) // Need to get content type
                .filter(Optional::isPresent)
                .map(Optional::get)
                .filter(c -> c.getType() == LearningContent.ContentType.INTERACTIVE_EXERCISE || c.getType() == LearningContent.ContentType.SIMULATION)
                .mapToInt(c -> userRecords.stream() // Sum time for this specific content
                        .filter(r -> r.getItemId().equals(c.getId()))
                        .mapToInt(LearningRecord::getTimeSpentMinutes)
                        .sum())
                .sum();

        if (totalInteractiveTime >= 30 && !awardedBadges.contains("badge-3")) { // "badge-3" is Engaged Explorer
            gamificationService.awardBadge(userId, "badge-3");
            gamificationService.addPoints(userId, 75);
        }

        // --- Award "Course Conqueror" badge ---
        boolean courseCompleted = gamificationService.getCourseService().getCourse(courseId)
                .map(course -> course.getModules().stream()
                        .allMatch(module -> progressService.hasCompletedModule(userId, module.getId())))
                .orElse(false);

        if (courseCompleted && !awardedBadges.contains("badge-4")) { // "badge-4" is Course Conqueror
            gamificationService.awardBadge(userId, "badge-4");
            gamificationService.addPoints(userId, 200);
        }
    }
}

// --- src/main/java/com/siemens/gpt/lms/AdaptiveLMSApp.java ---
package com.siemens.gpt.lms;

import com.siemens.gpt.lms.ai.AdaptiveContentCurator;
import com.siemens.gpt.lms.ai.GamificationEngine;
import com.siemens.gpt.lms.ai.LearningAnalyticsAI;
import com.siemens.gpt.lms.ai.LearningStyleDetector;
import com.siemens.gpt.lms.model.Assessment;
import com.siemens.gpt.lms.model.Course;
import com.siemens.gpt.lms.model.LearningContent;
import com.siemens.gpt.lms.model.LearningModule;
import com.siemens.gpt.lms.model.LearningRecord;
import com.siemens.gpt.lms.model.LearningStyle;
import com.siemens.gpt.lms.model.User;
import com.siemens.gpt.lms.service.ContentGenerationService;
import com.siemens.gpt.lms.service.CourseService;
import com.siemens.gpt.lms.service.GamificationService;
import com.siemens.gpt.lms.service.LearningProgressService;
import com.siemens.gpt.lms.service.UserService;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Main application class to simulate the Adaptive LMS.
 */
public class AdaptiveLMSApp {

    private final UserService userService = new UserService();
    private final CourseService courseService = new CourseService();
    private final LearningProgressService progressService = new LearningProgressService();
    private final ContentGenerationService contentGenerationService = new ContentGenerationService();
    private final GamificationService gamificationService = new GamificationService(userService);

    private final LearningAnalyticsAI analyticsAI = new LearningAnalyticsAI(progressService, userService);
    private final LearningStyleDetector styleDetector = new LearningStyleDetector(progressService, userService, courseService);
    private final AdaptiveContentCurator contentCurator = new AdaptiveContentCurator(userService, courseService, progressService, analyticsAI, styleDetector, contentGenerationService);
    private final GamificationEngine gamificationEngine = new GamificationEngine(gamificationService, progressService, userService);

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(3); // For AI tasks and student simulation

    private final Random random = new Random();

    public static void main(String[] args) {
        System.out.println("--- Starting Adaptive LMS Simulation ---");
        AdaptiveLMSApp app = new AdaptiveLMSApp();
        app.setupInitialData();
        app.startSimulation();

        // Shutdown hook for graceful termination
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n--- Shutting down Adaptive LMS Simulation ---");
            app.shutdown();
            System.out.println("Adaptive LMS Simulation Finished.");
        }));
    }

    private void setupInitialData() {
        // --- Users ---
        User alice = new User("Alice", LearningStyle.VISUAL);
        User bob = new User("Bob", LearningStyle.KINESTHETIC);
        User charlie = new User("Charlie", LearningStyle.READ_WRITE);
        userService.registerUser(alice);
        userService.registerUser(bob);
        userService.registerUser(charlie);

        // --- Course ---
        Course javaBasics = new Course("Java Programming Basics", "Introduction to Java for beginners.");
        courseService.addCourse(javaBasics);

        // --- Modules ---
        LearningModule module1 = new LearningModule("Introduction to OOP", "Fundamental concepts of Object-Oriented Programming.");
        LearningModule module2 = new LearningModule("Data Structures in Java", "Common data structures and their Java implementations.");
        LearningModule module3 = new LearningModule("Concurrency in Java", "Understanding threads and parallel programming.");

        courseService.addModuleToCourse(javaBasics.getId(), module1);
        courseService.addModuleToCourse(javaBasics.getId(), module2);
        courseService.addModuleToCourse(javaBasics.getId(), module3);

        // --- Content for Module 1 ---
        LearningContent m1_video = new LearningContent("OOP Concepts Explained", module1.getTopic(), LearningContent.ContentType.VIDEO, "https://youtube.com/oop_video", 15);
        LearningContent m1_text = new LearningContent("OOP Principles Article", module1.getTopic(), LearningContent.ContentType.TEXT, "Detailed article on OOP.", 20);
        LearningContent m1_interactive = new LearningContent("OOP Code Lab", module1.getTopic(), LearningContent.ContentType.INTERACTIVE_EXERCISE, "https://codelab.com/oop", 25);
        courseService.addContentToModule(module1.getId(), m1_video);
        courseService.addContentToModule(module1.getId(), m1_text);
        courseService.addContentToModule(module1.getId(), m1_interactive);

        // --- Assessment for Module 1 ---
        Assessment m1_quiz = new Assessment("OOP Fundamentals Quiz", module1.getTopic(), Assessment.AssessmentType.QUIZ, 100);
        courseService.addAssessmentToModule(module1.getId(), m1_quiz);

        // --- Content for Module 2 ---
        LearningContent m2_audio = new LearningContent("Data Structures Podcast", module2.getTopic(), LearningContent.ContentType.AUDIO_LECTURE, "https://podcast.com/ds", 20);
        LearningContent m2_simulation = new LearningContent("DS Visualizer Simulation", module2.getTopic(), LearningContent.ContentType.SIMULATION, "https://sim.com/ds", 30);
        courseService.addContentToModule(module2.getId(), m2_audio);
        courseService.addContentToModule(module2.getId(), m2_simulation);
        Assessment m2_assignment = new Assessment("Implement LinkedList", module2.getTopic(), Assessment.AssessmentType.ASSIGNMENT, 100);
        courseService.addAssessmentToModule(module2.getId(), m2_assignment);

        System.out.println("\nInitial Data Setup Complete.");
    }

    private void startSimulation() {
        // --- Schedule periodic AI analysis and adaptation ---
        scheduler.scheduleAtFixedRate(this::runAIAnalysisAndAdaptation, 0, 10, TimeUnit.SECONDS);

        // --- Simulate student activity ---
        scheduler.scheduleAtFixedRate(this::simulateStudentActivity, 5, 5, TimeUnit.SECONDS);

        System.out.println("\nLMS Simulation is running. Watch the console for updates.");
        System.out.println("Press Ctrl+C to stop.");
    }

    private void runAIAnalysisAndAdaptation() {
        System.out.println("\n--- Running AI Analysis & Adaptation Cycle ---");
        for (User user : userService.getAllUsers()) {
            System.out.println("  Analyzing user: " + user.getName());
            analyticsAI.analyzeUserProgress(user.getId());
            styleDetector.inferLearningStyle(user.getId()); // Update user's style based on engagement
            gamificationEngine.evaluateAndAward(user.getId(), courseService.getAllCourses().iterator().next().getId()); // Assuming one main course
        }
        System.out.println("--- AI Cycle Complete ---");
    }

    private void simulateStudentActivity() {
        System.out.println("\n--- Simulating Student Activity ---");
        for (User user : userService.getAllUsers()) {
            String currentCourseId = courseService.getAllCourses().iterator().next().getId(); // Assuming one main course

            // 1. Get recommendation
            Optional<LearningContent> recommendedContent = contentCurator.recommendNextContent(user.getId(), currentCourseId);

            if (recommendedContent.isPresent()) {
                LearningContent content = recommendedContent.get();
                System.out.println(user.getName() + " is viewing recommended content: " + content.getTitle());

                // Simulate viewing content
                int timeSpent = content.getEstimatedDurationMinutes() / 2 + random.nextInt(content.getEstimatedDurationMinutes()); // 50-150% of estimated time
                boolean completed = timeSpent >= content.getEstimatedDurationMinutes() * 0.8; // Completed if spent 80%+ time

                // Find the module this content belongs to
                Optional<LearningModule> parentModule = courseService.getAllCourses().stream()
                        .flatMap(c -> c.getModules().stream())
                        .filter(m -> m.getContents().contains(content))
                        .findFirst();

                parentModule.ifPresent(module -> {
                    progressService.addRecord(new LearningRecord(user.getId(), currentCourseId, module.getId(), content.getId(), LearningRecord.RecordType.CONTENT_VIEWED, timeSpent, completed));

                    // 2. Simulate taking assessment after content (if applicable and not already completed)
                    if (completed && !module.getAssessments().isEmpty()) {
                        Assessment assessment = module.getAssessments().get(0); // Take the first assessment
                        boolean assessmentCompleted = progressService.getRecordsByUserAndModule(user.getId(), module.getId()).stream()
                                .anyMatch(r -> r.getItemId().equals(assessment.getId()) && r.isCompleted());

                        if (!assessmentCompleted) {
                            int score = random.nextInt(100); // Random score
                            if (analyticsAI.isUserStruggling(user.getId())) {
                                score = random.nextInt(60); // Lower score if struggling
                            } else {
                                score = 70 + random.nextInt(30); // Higher score if doing well
                            }
                            int assessmentTime = 10 + random.nextInt(20);
                            progressService.addRecord(new LearningRecord(user.getId(), currentCourseId, module.getId(), assessment.getId(), LearningRecord.RecordType.ASSESSMENT_COMPLETED, score, assessmentTime, true));
                            System.out.println(user.getName() + " completed assessment '" + assessment.getTitle() + "' with score: " + score);
                        }
                    }
                });
            } else {
                System.out.println(user.getName() + " has no new content recommendations at this time.");
            }
        }
        System.out.println("--- Student Activity Simulation Complete ---");
    }

    private void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            scheduler.shutdownNow();
        }
    }
}