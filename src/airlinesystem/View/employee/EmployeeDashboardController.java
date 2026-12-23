package airlinesystem.view.employee;

import airlinesystem.utils.SessionManager;
import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;


public class EmployeeDashboardController {

    @FXML private Label welcomeLabel;
    @FXML private StackPane runwayPane;
    @FXML private Label runwayPlane;

    @FXML
    public void initialize() {
        if (SessionManager.isLoggedIn() && SessionManager.getCurrentEmployee() != null) {
            String name = SessionManager.getCurrentEmployee().getFirstName() + " " +
                          SessionManager.getCurrentEmployee().getLastName();
            welcomeLabel.setText("Welcome, " + name + "!");
        }
        startPlaneAnimation();
    }

    private javafx.animation.TranslateTransition planeFlight;

    /** Small plane icon that continuously flies left-to-right under the welcome name. */
    private void startPlaneAnimation() {
        if (runwayPane == null || runwayPlane == null) return;

        // Wait for the pane to be laid out so we know its actual width, then
        // animate the plane from the left edge to the right edge and loop.
        runwayPane.widthProperty().addListener((obs, oldW, newW) -> {
            double distance = newW.doubleValue() - runwayPlane.getWidth() - 4;
            if (distance <= 0) return;

            if (planeFlight != null) {
                planeFlight.stop();
            }
            planeFlight = new TranslateTransition(Duration.seconds(3.2), runwayPlane);
            planeFlight.setFromX(0);
            planeFlight.setToX(distance);
            planeFlight.setInterpolator(Interpolator.EASE_BOTH);
            planeFlight.setCycleCount(javafx.animation.Animation.INDEFINITE);
            planeFlight.setAutoReverse(false);
            planeFlight.play();
        });
    }

    @FXML
    public void openNewBooking(MouseEvent event) {
        switchScene(event, "/airlinesystem/view/employee/NewBooking.fxml");
    }

    @FXML
    public void openManageBookings(MouseEvent event) {
        switchScene(event, "/airlinesystem/view/employee/ManageBookings.fxml");
    }

    @FXML
    public void openTeamChat(MouseEvent event) {
        switchScene(event, "/airlinesystem/view/chat/TeamChat.fxml");
    }

    @FXML
    public void handleLogout(ActionEvent event) {
        SessionManager.clearSession();
        switchScene((Node) event.getSource(), "/airlinesystem/view/auth/Login.fxml");
    }

    private void switchScene(MouseEvent event, String fxmlPath) {
        switchScene((Node) event.getSource(), fxmlPath);
    }

    private void switchScene(Node source, String fxmlPath) {
        try {
            Stage stage = (Stage) source.getScene().getWindow();
            airlinesystem.utils.SceneNavigator.switchScene(stage, fxmlPath);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}