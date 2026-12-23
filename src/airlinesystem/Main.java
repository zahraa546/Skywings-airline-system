package airlinesystem;
import java.io.IOException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import airlinesystem.utils.SceneNavigator;
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) throws IOException {
        // Use leading slash '/' starting from the root of 'Source Packages'
        Parent root = FXMLLoader.load(getClass().getResource("/airlinesystem/View/auth/Login.fxml"));

        primaryStage.setTitle("SkyWings Airline System");

        // App icon (shown in the title bar / taskbar)
        try {
            Image icon = new Image(getClass().getResourceAsStream("/airlinesystem/assets/app-icon.png"));
            primaryStage.getIcons().add(icon);
        } catch (Exception e) {
            // Icon is optional - never block startup if it's missing.
            System.err.println("App icon not found, continuing without it.");
        }

        // Responsive sizing: start at a comfortable size for the current screen,
        // but let the user resize/maximize freely. SceneNavigator keeps this size
        // (or the maximized state) consistent every time we switch screens, so
        // navigating between dashboards no longer shrinks the window.
        Scene scene = new Scene(root, 1200, 800);
        primaryStage.setScene(scene);
        primaryStage.setResizable(true);

        SceneNavigator.applyInitialSize(primaryStage);

        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
