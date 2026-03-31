import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.sql.*;
import java.util.List;

public class MediaLibraryApp extends Application {

    private Connection connection;
    private final ObservableList<String> playlistData = FXCollections.observableArrayList();
    private ListView<String> listView;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        try {
            initDatabase();
            loadPlaylist();
        } catch (SQLException e) {
            e.printStackTrace();
        }

        primaryStage.setTitle("JavaFX Media Manager");

        listView = new ListView<>(playlistData);

        Button addButton = new Button("Add Media");
        addButton.setOnAction(e -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Media Files", "*.mp3", "*.mp4", "*.wav"));
            List<File> selectedFiles = fileChooser.showOpenMultipleDialog(primaryStage);
            if (selectedFiles != null) {
                selectedFiles.forEach(file -> {
                    String path = file.getAbsolutePath();
                    playlistData.add(path);
                    saveToDatabase(path);
                });
            }
        });

        Button clearButton = new Button("Clear Playlist");
        clearButton.setOnAction(e -> {
            playlistData.clear();
            clearDatabase();
        });

        TextField themeInput = new TextField();
        themeInput.setPromptText("Enter UI Theme Preference");
        Button savePrefButton = new Button("Save Preference");
        savePrefButton.setOnAction(e -> savePreference("theme", themeInput.getText()));

        HBox controls = new HBox(10, addButton, clearButton, themeInput, savePrefButton);
        VBox root = new VBox(10, new Label("Current Playlist:"), listView, controls);
        
        primaryStage.setScene(new Scene(root, 700, 450));
        primaryStage.show();
    }

    private void initDatabase() throws SQLException {
        connection = DriverManager.getConnection("jdbc:h2:~/media_app_db", "sa", "");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS playlist (path VARCHAR(1000))");
            stmt.execute("CREATE TABLE IF NOT EXISTS preferences (key VARCHAR(100) PRIMARY KEY, value VARCHAR(255))");
        }
    }

    private void loadPlaylist() throws SQLException {
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT path FROM playlist")) {
            while (rs.next()) {
                playlistData.add(rs.getString("path"));
            }
        }
    }

    private void saveToDatabase(String path) {
        try (PreparedStatement pstmt = connection.prepareStatement("INSERT INTO playlist (path) VALUES (?)")) {
            pstmt.setString(1, path);
            pstmt.executeUpdate();
        } catch (SQLException ignored) {}
    }

    private void clearDatabase() {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DELETE FROM playlist");
        } catch (SQLException ignored) {}
    }

    private void savePreference(String key, String value) {
        try (PreparedStatement pstmt = connection.prepareStatement(
                "MERGE INTO preferences (key, value) KEY (key) VALUES (?, ?)")) {
            pstmt.setString(1, key);
            pstmt.setString(2, value);
            pstmt.executeUpdate();
        } catch (SQLException ignored) {}
    }

    @Override
    public void stop() throws Exception {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }
}