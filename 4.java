import javafx.application.Application;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ModelViewerApp extends Application {

    private static final Logger LOGGER = Logger.getLogger(ModelViewerApp.class.getName());

    private Group modelGroup = new Group();
    private PerspectiveCamera camera;
    private double anchorX, anchorY;
    private double anchorAngleX = 0;
    private double anchorAngleY = 0;
    private final Rotate xRotate = new Rotate(0, Rotate.X_AXIS);
    private final Rotate yRotate = new Rotate(0, Rotate.Y_AXIS);
    private final Translate cameraTranslate = new Translate(0, 0, -200); // Initial camera distance

    @Override
    public void start(Stage primaryStage) {
        BorderPane root = new BorderPane();

        // --- 3D Scene Setup ---
        Group world = new Group();
        world.getChildren().add(modelGroup); // Model will be added here

        camera = new PerspectiveCamera(true);
        camera.setNearClip(0.1);
        camera.setFarClip(10000.0);
        camera.getTransforms().addAll(xRotate, yRotate, cameraTranslate);

        SubScene subScene = new SubScene(world, 800, 600, true, javafx.scene.SceneAntialiasing.BALANCED);
        subScene.setFill(Color.LIGHTGRAY);
        subScene.setCamera(camera);

        root.setCenter(subScene);

        // --- UI Controls ---
        VBox controls = new VBox(10);
        controls.setPrefWidth(200);
        controls.setStyle("-fx-padding: 10; -fx-background-color: #f0f0f0;");

        Label titleLabel = new Label("3D Model Viewer");
        titleLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        Button loadButton = new Button("Load OBJ Model");
        loadButton.setMaxWidth(Double.MAX_VALUE);
        loadButton.setOnAction(e -> loadModelFromFile(primaryStage));

        controls.getChildren().addAll(titleLabel, loadButton);
        root.setLeft(controls);

        // --- Mouse Interaction for Rotation and Zoom ---
        subScene.setOnMousePressed(event -> {
            anchorX = event.getSceneX();
            anchorY = event.getSceneY();
            anchorAngleX = xRotate.getAngle();
            anchorAngleY = yRotate.getAngle();
        });

        subScene.setOnMouseDragged(event -> {
            xRotate.setAngle(anchorAngleX - (anchorY - event.getSceneY()));
            yRotate.setAngle(anchorAngleY + (anchorX - event.getSceneX()));
        });

        subScene.setOnScroll(event -> {
            double zoomFactor = 1.05;
            double deltaY = event.getDeltaY();
            if (deltaY < 0) {
                // Zoom out
                cameraTranslate.setZ(cameraTranslate.getZ() * zoomFactor);
            } else {
                // Zoom in
                cameraTranslate.setZ(cameraTranslate.getZ() / zoomFactor);
            }
        });

        // --- Stage Setup ---
        Scene scene = new Scene(root, 1000, 600);
        primaryStage.setTitle("JavaFX 3D Model Viewer");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private void loadModelFromFile(Stage stage) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Open OBJ Model File");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("OBJ Files", "*.obj")
        );
        File selectedFile = fileChooser.showOpenDialog(stage);
        if (selectedFile != null) {
            try {
                TriangleMesh mesh = loadObj(selectedFile);
                if (mesh != null) {
                    MeshView meshView = new MeshView(mesh);
                    meshView.setMaterial(new PhongMaterial(Color.DARKBLUE));
                    modelGroup.getChildren().clear(); // Clear previous model
                    modelGroup.getChildren().add(meshView);
                    LOGGER.log(Level.INFO, "Model loaded successfully: " + selectedFile.getName());
                }
            } catch (IOException e) {
                LOGGER.log(Level.SEVERE, "Error loading OBJ file: " + selectedFile.getName(), e);
            }
        }
    }

    // Basic OBJ Loader - supports 'v' (vertices) and 'f' (faces)
    // Assumes triangulated faces and 1-based indexing. Ignores normals (vn) and texture coords (vt) for simplicity.
    private TriangleMesh loadObj(File file) throws IOException {
        TriangleMesh mesh = new TriangleMesh();
        List<Float> points = new ArrayList<>();
        List<Integer> faces = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("v ")) {
                    String[] parts = line.split("\\s+");
                    points.add(Float.parseFloat(parts[1]));
                    points.add(Float.parseFloat(parts[2]));
                    points.add(Float.parseFloat(parts[3]));
                } else if (line.startsWith("f ")) {
                    String[] parts = line.split("\\s+");
                    // Assuming triangular faces (f v1 v2 v3)
                    // and 1-based indexing. Also assuming no texture/normal indices for simplicity.
                    // If texture/normal indices are present (e.g., v/vt/vn), they will be ignored by splitting on '/'
                    // For example, "f 1/1/1 2/2/2 3/3/3" would become "1", "1", "1", "2", "2", "2", "3", "3", "3"
                    // We only need the first part (vertex index)
                    for (int i = 1; i < parts.length; i++) {
                        String vertexIndexStr = parts[i].split("/")[0];
                        // OBJ uses 1-based indexing, JavaFX uses 0-based
                        faces.add(Integer.parseInt(vertexIndexStr) - 1);
                        // Add dummy texture coordinate index (0) for each vertex
                        faces.add(0);
                    }
                }
            }
        }

        if (points.isEmpty() || faces.isEmpty()) {
            LOGGER.log(Level.WARNING, "OBJ file contains no vertices or faces: " + file.getName());
            return null;
        }

        // Convert lists to arrays for TriangleMesh
        float[] pointsArray = new float[points.size()];
        for (int i = 0; i < points.size(); i++) {
            pointsArray[i] = points.get(i);
        }

        // Add dummy texture coordinates (just one point, 0,0)
        float[] texCoordsArray = {0.0f, 0.0f};

        int[] facesArray = new int[faces.size()];
        for (int i = 0; i < faces.size(); i++) {
            facesArray[i] = faces.get(i);
        }

        mesh.getPoints().setAll(pointsArray);
        mesh.getTexCoords().setAll(texCoordsArray);
        mesh.getFaces().setAll(facesArray);

        return mesh;
    }

    public static void main(String[] args) {
        launch(args);
    }
}