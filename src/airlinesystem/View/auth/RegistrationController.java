package airlinesystem.View.auth;

import airlinesystem.config.DatabaseConnection;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;

public class RegistrationController implements Initializable {

    @FXML private Pane animationContainer;
    @FXML private Label planeIcon;
    @FXML private TextField fullNameField;
    @FXML private TextField emailField;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Label statusLabel;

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
    private void handleRegister(ActionEvent event) {
        String fullName = fullNameField.getText().trim();
        String email = emailField.getText().trim();
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();

        // 1. Validation
        if (fullName.isEmpty() || email.isEmpty() || username.isEmpty() || password.isEmpty()) {
            statusLabel.setStyle("-fx-text-fill: #f87171;");
            statusLabel.setText("Error: All fields are required!");
            return;
        }

        if (!email.matches("^[\\w.+-]+@[\\w-]+\\.[a-zA-Z]{2,}$")) {
            statusLabel.setStyle("-fx-text-fill: #f87171;");
            statusLabel.setText("Error: Please enter a valid email address.");
            return;
        }

        if (!password.equals(confirmPassword)) {
            statusLabel.setStyle("-fx-text-fill: #f87171;");
            statusLabel.setText("Error: Passwords do not match!");
            return;
        }

        // 2. Transactional Insertion (User -> Passenger)
        String insertUserSql = "INSERT INTO User (username, password, role) VALUES (?, ?, 'PASSENGER')";
        String insertPassengerSql = "INSERT INTO Passenger (user_id, full_name, email) VALUES (?, ?, ?)";

        Connection conn = null;

        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false); // Begin transaction

            int generatedUserId = -1;

            // Step A: Insert into User table & fetch generated user_id
            try (PreparedStatement pstmtUser = conn.prepareStatement(insertUserSql, Statement.RETURN_GENERATED_KEYS)) {
                pstmtUser.setString(1, username);
                pstmtUser.setString(2, password);
                pstmtUser.executeUpdate();

                ResultSet rsKey = pstmtUser.getGeneratedKeys();
                if (rsKey.next()) {
                    generatedUserId = rsKey.getInt(1);
                }
            }

            if (generatedUserId == -1) {
                throw new SQLException("Failed to generate user record ID.");
            }

            // Step B: Insert into Passenger table referencing user_id
            try (PreparedStatement pstmtPassenger = conn.prepareStatement(insertPassengerSql)) {
                pstmtPassenger.setInt(1, generatedUserId);
                pstmtPassenger.setString(2, fullName);
                pstmtPassenger.setString(3, email);
                pstmtPassenger.executeUpdate();
            }

            conn.commit(); // Commit transaction

            statusLabel.setStyle("-fx-text-fill: #4ade80;");
            statusLabel.setText("Passenger account created! You can now log in.");

        } catch (SQLException e) {
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            statusLabel.setStyle("-fx-text-fill: #f87171;");
            if (e.getMessage().contains("Duplicate entry")) {
                statusLabel.setText("Error: Username already exists!");
            } else {
                statusLabel.setText("Database Error: " + e.getMessage());
            }
            e.printStackTrace();
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }
        }
    }

    @FXML
    private void handleBackToLogin(ActionEvent event) {
        try {
            URL resource = getClass().getResource("/airlinesystem/View/auth/Login.fxml");
            if (resource == null) {
                statusLabel.setStyle("-fx-text-fill: #f87171;");
                statusLabel.setText("Login.fxml file not found!");
                return;
            }

            Stage stage = (Stage) fullNameField.getScene().getWindow();
            airlinesystem.utils.SceneNavigator.switchScene(stage, "/airlinesystem/View/auth/Login.fxml");
        } catch (Exception e) {
            statusLabel.setStyle("-fx-text-fill: #f87171;");
            statusLabel.setText("Error loading Login screen.");
            e.printStackTrace();
        }
    }
}