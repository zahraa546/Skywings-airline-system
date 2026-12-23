package airlinesystem.View.auth;

import airlinesystem.config.DatabaseConnection;
import airlinesystem.dao.EmployeeDAO;
import airlinesystem.dao.UserDAO;
import airlinesystemModels.Employee;
import airlinesystemModels.User;
import airlinesystem.utils.SessionManager;

import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ResourceBundle;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;

public class LoginController implements Initializable {

    @FXML private Pane animationContainer;
    @FXML private Label planeIcon;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label statusLabel;
    @FXML private Button loginButton;

    // DAOs needed for session and login timestamp updates
    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final UserDAO userDAO = new UserDAO();

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        statusLabel.setText("");

        if (animationContainer != null && planeIcon != null) {
            setupFlybyAnimation();
        }
    }

    private void setupFlybyAnimation() {
        TranslateTransition flyby = new TranslateTransition(Duration.seconds(4), planeIcon);
        flyby.setFromX(-120);
        flyby.setToX(340);
        flyby.setCycleCount(Animation.INDEFINITE);
        flyby.setInterpolator(Interpolator.LINEAR);
        flyby.play();

        Timeline contrailSystem = new Timeline(new KeyFrame(Duration.millis(120), event -> {
            spawnSmokeParticle();
        }));
        contrailSystem.setCycleCount(Animation.INDEFINITE);
        contrailSystem.play();
    }

    private void spawnSmokeParticle() {
        Circle smoke = new Circle(2.5, Color.web("#38bdf8", 0.35));
        smoke.setTranslateX(planeIcon.getTranslateX() + planeIcon.getLayoutX() + 8);
        smoke.setTranslateY(planeIcon.getTranslateY() + planeIcon.getLayoutY() + 48);

        animationContainer.getChildren().add(0, smoke);

        FadeTransition fade = new FadeTransition(Duration.seconds(2.0), smoke);
        fade.setToValue(0);

        ScaleTransition expand = new ScaleTransition(Duration.seconds(2.0), smoke);
        expand.setToX(3.5);
        expand.setToY(3.5);

        TranslateTransition drift = new TranslateTransition(Duration.seconds(2.0), smoke);
        drift.setByX(-30);

        ParallelTransition lifeCycle = new ParallelTransition(fade, expand, drift);
        lifeCycle.setOnFinished(e -> animationContainer.getChildren().remove(smoke));
        lifeCycle.play();
    }

    @FXML
    private void handleLogin(ActionEvent event) {
        String username = usernameField.getText().trim();
        String password = passwordField.getText().trim();

        if (username.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Please enter both Username and Password.");
            return;
        }

        String sql = "SELECT * FROM User WHERE username = ? AND password = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            pstmt.setString(2, password);

            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                int userId = rs.getInt("user_id");
                String role = rs.getString("role");

                // 1. Update the last_login timestamp in the database for the admin
                updateLastLoginTime(userId);

                // Store the logged-in user in the session so dashboards can show "Welcome back, ..."
                // and other screens (like internal chat) know who's using the app.
                User loggedInUser = new User(userId, username, password, role, rs.getTimestamp("last_login"));
                SessionManager.setCurrentUser(loggedInUser);

                // 2. Route dynamically according to system role requirements
                if ("ADMIN".equalsIgnoreCase(role)) {
                    openDashboard("/airlinesystem/View/admin/AdminDashboard.fxml");
                } else if ("EMPLOYEE".equalsIgnoreCase(role)) {
                    // Fetch and save employee session so ManageBookings knows who is logged in!
                    Employee emp = employeeDAO.getEmployeeByUserId(userId);
                    if (emp != null) {
                        SessionManager.setCurrentEmployee(emp);
                    }
                    openDashboard("/airlinesystem/View/employee/EmployeeDashboard.fxml");
                } else if ("PASSENGER".equalsIgnoreCase(role)) {
                    openDashboard("/airlinesystem/View/user/PassengerDashboard.fxml");
                } else {
                    statusLabel.setText("Unknown User Role!");
                }

            } else {
                statusLabel.setText("Invalid Username or Password.");
            }

        } catch (SQLException e) {
            statusLabel.setText("Database Connection Error!");
            e.printStackTrace();
        }
    }

    private void updateLastLoginTime(int userId) {
        String sql = "UPDATE User SET last_login = CURRENT_TIMESTAMP WHERE user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void openDashboard(String fxmlPath) {
        try {
            URL resource = getClass().getResource(fxmlPath);
            if (resource == null) {
                statusLabel.setText("FXML File Not Found: " + fxmlPath);
                return;
            }
            Stage stage = (Stage) usernameField.getScene().getWindow();
            airlinesystem.utils.SceneNavigator.switchScene(stage, fxmlPath);
        } catch (Exception e) {
            statusLabel.setText("Error loading dashboard screen.");
            e.printStackTrace();
        }
    }


}