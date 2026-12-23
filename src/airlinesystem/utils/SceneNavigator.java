package airlinesystem.utils;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

/**
 * Central helper for switching screens.
 *
 * The old code did `stage.setScene(new Scene(root))` on every navigation call.
 * Because each FXML declares its own prefWidth/prefHeight, that made the window
 * jump to whatever size the *next* screen happened to be designed at - shrinking
 * from a wide dashboard down to a small form, etc.
 *
 * This helper instead keeps the stage's current width/height (or maximized
 * state) stable across navigation, and applies the shared stylesheet + a
 * sensible minimum size so every screen stays usable and responsive on any
 * monitor.
 */
public final class SceneNavigator {

    public static final double MIN_WIDTH = 1000.0;
    public static final double MIN_HEIGHT = 700.0;

    // Matches the app's dark theme background. A brand-new JavaFX Scene is
    // WHITE by default until its stylesheet/background finishes painting -
    // on a scene switch that shows up as a brief white flash. Setting the
    // fill up front means there's never a white frame to see.
    private static final Color APP_BACKGROUND = Color.web("#070b14");

    private SceneNavigator() {}

    /** Switch the scene shown in the same stage as the given source node (e.g. a button that was clicked). */
    public static void switchScene(Node source, String fxmlPath) {
        Stage stage = (Stage) source.getScene().getWindow();
        switchScene(stage, fxmlPath);
    }

    /** Switch the scene on a specific stage, preserving its current size / maximized state. */
    public static void switchScene(Stage stage, String fxmlPath) {
        try {
            URL location = SceneNavigator.class.getResource(fxmlPath);
            if (location == null) {
                throw new IOException("FXML not found on classpath: " + fxmlPath);
            }
            Parent root = FXMLLoader.load(location);
            applyScene(stage, root);
        } catch (Exception e) {
            // Was `catch (IOException e)` - any other exception thrown while
            // loading/building a screen (a bad fx:id binding, a NullPointerException
            // in initialize(), etc.) used to be silently swallowed by the caller,
            // so clicking a button could look like it simply "did nothing".
            // Catching everything here and telling the user makes failures like
            // that visible and debuggable instead of silent.
            e.printStackTrace();
            showLoadError(fxmlPath, e);
        }
    }

    /**
     * Apply an already-loaded root (use this when you needed the FXMLLoader's controller
     * first, e.g. to pass data to the next screen before showing it) to the given stage,
     * keeping the current window size / maximized state instead of shrinking to the new
     * FXML's own prefWidth/prefHeight.
     */
    public static void applyScene(Stage stage, Parent root) {
        // Cap the minimum size to the usable screen area. On a small laptop
        // (e.g. 1366x768 at 125% scaling) a fixed 1000x700 minimum can be taller
        // than the screen, which forces the window past the screen edges.
        javafx.geometry.Rectangle2D vb = Screen.getPrimary().getVisualBounds();
        stage.setMinWidth(Math.min(MIN_WIDTH, vb.getWidth()));
        stage.setMinHeight(Math.min(MIN_HEIGHT, vb.getHeight()));

        Scene scene = stage.getScene();
        if (scene == null) {
            // First screen only.
            scene = new Scene(root, MIN_WIDTH, MIN_HEIGHT);
            scene.setFill(APP_BACKGROUND);
            stage.setScene(scene);
        } else {
            // IMPORTANT: reuse the existing Scene and only swap its root.
            // Creating a new Scene + setScene() + setMaximized(false/true) made the
            // OS minimize/restore/resize the window on every navigation, and
            // centerOnScreen() moved a screen-sized (but not "maximized") window.
            // Swapping the root keeps size, position, maximized and minimized
            // state exactly as the user left them.
            scene.setFill(APP_BACKGROUND);
            scene.setRoot(root);
        }

        if (!stage.isShowing()) {
            stage.show();
        }
    }

    /** Used once at startup to size the very first window responsively for the current display. */
    public static void applyInitialSize(Stage stage) {
        javafx.geometry.Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double width = Math.min(1280, bounds.getWidth() * 0.85);
        double height = Math.min(860, bounds.getHeight() * 0.85);
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setWidth(width);
        stage.setHeight(height);
        stage.centerOnScreen();
    }

    private static void showLoadError(String fxmlPath, Exception e) {
        try {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Screen Failed to Load");
            alert.setHeaderText("Couldn't open " + fxmlPath);
            alert.setContentText(fullMessage(e));
            alert.getDialogPane().setPrefWidth(600);
            alert.setResizable(true);
            alert.showAndWait();
        } catch (Exception ignored) {
            // If even showing the alert fails, don't crash the app over it -
            // the stack trace above is already printed.
        }
    }

    /**
     * javafx.fxml.LoadException usually wraps the *real* problem (a
     * NullPointerException in initialize(), a bad @FXML binding, etc.) in
     * getCause() and its own getMessage() is often just the file location -
     * not useful on its own. Walk the whole chain so the dialog actually
     * says what broke.
     */
    private static String fullMessage(Throwable e) {
        StringBuilder sb = new StringBuilder();
        Throwable current = e;
        int depth = 0;
        while (current != null && depth < 6) {
            if (depth > 0) sb.append("\n\nCaused by:\n");
            sb.append(current.getClass().getSimpleName());
            if (current.getMessage() != null) {
                sb.append(": ").append(current.getMessage());
            }
            current = current.getCause();
            depth++;
        }
        return sb.toString();
    }
}