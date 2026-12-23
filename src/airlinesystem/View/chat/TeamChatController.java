package airlinesystem.View.chat;

import airlinesystem.dao.InternalMessageDAO;
import airlinesystemModels.InternalMessage;
import airlinesystem.utils.SessionManager;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.text.SimpleDateFormat;
import java.util.List;

public class TeamChatController {

    @FXML private VBox messagesBox;
    @FXML private ScrollPane scrollPane;
    @FXML private TextField txtMessage;

    private final InternalMessageDAO messageDAO = new InternalMessageDAO();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a");

    private int lastSeenId = 0;
    private Timeline pollTimeline;

    @FXML
    public void initialize() {
        loadInitialMessages();
        startPolling();
    }

    private void loadInitialMessages() {
        List<InternalMessage> messages = messageDAO.getRecentMessages(50);
        for (InternalMessage m : messages) {
            addBubble(m);
            lastSeenId = Math.max(lastSeenId, m.getMessageId());
        }
        scrollToBottom();
    }

    /** Poll for new messages every 3 seconds - simple stand-in for a real-time push system. */
    private void startPolling() {
        pollTimeline = new Timeline(new KeyFrame(Duration.seconds(3), e -> {
            List<InternalMessage> newMessages = messageDAO.getMessagesSince(lastSeenId);
            if (!newMessages.isEmpty()) {
                for (InternalMessage m : newMessages) {
                    addBubble(m);
                    lastSeenId = Math.max(lastSeenId, m.getMessageId());
                }
                scrollToBottom();
            }
        }));
        pollTimeline.setCycleCount(Timeline.INDEFINITE);
        pollTimeline.play();
    }

    private void addBubble(InternalMessage m) {
        boolean isOwn = SessionManager.getCurrentUser() != null &&
                m.getSenderUserId() == SessionManager.getCurrentUser().getUserId();

        VBox bubbleContent = new VBox(2);
        Label tagLabel = new Label(m.getSenderName() +
                ("ADMIN".equalsIgnoreCase(m.getSenderRole()) ? "  (Admin)" : "  (Employee)"));
        tagLabel.getStyleClass().add("ADMIN".equalsIgnoreCase(m.getSenderRole()) ? "bubble-admin-tag" : "bubble-sender-tag");

        Label textLabel = new Label(m.getMessageText());
        textLabel.setWrapText(true);
        textLabel.setMaxWidth(420);

        Label timeLabel = new Label(m.getSentAt() == null ? "" : timeFormat.format(m.getSentAt()));
        timeLabel.getStyleClass().add("bubble-time-tag");

        bubbleContent.getChildren().addAll(tagLabel, textLabel, timeLabel);
        bubbleContent.getStyleClass().add(isOwn ? "bubble-own" : "bubble-other");

        HBox row = new HBox(bubbleContent);
        row.setAlignment(isOwn ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);

        messagesBox.getChildren().add(row);
    }

    private void scrollToBottom() {
        Platform.runLater(() -> scrollPane.setVvalue(1.0));
    }

    @FXML
    public void handleSend(ActionEvent event) {
        String text = txtMessage.getText() == null ? "" : txtMessage.getText().trim();
        if (text.isEmpty()) return;

        if (SessionManager.getCurrentUser() == null) {
            showAlert("You must be logged in to send messages.");
            return;
        }

        int userId = SessionManager.getCurrentUser().getUserId();
        String role = SessionManager.getCurrentUser().getRole();
        String senderName;
        if (SessionManager.getCurrentEmployee() != null) {
            senderName = SessionManager.getCurrentEmployee().getFirstName() + " " + SessionManager.getCurrentEmployee().getLastName();
        } else {
            senderName = SessionManager.getCurrentUser().getUsername();
        }

        if (messageDAO.sendMessage(userId, senderName, role, text)) {
            txtMessage.clear();
            // Pull immediately so the sender sees their own message without waiting for the next poll.
            List<InternalMessage> newMessages = messageDAO.getMessagesSince(lastSeenId);
            for (InternalMessage m : newMessages) {
                addBubble(m);
                lastSeenId = Math.max(lastSeenId, m.getMessageId());
            }
            scrollToBottom();
        } else {
            showAlert("Failed to send message. Make sure migration_v3.sql has been applied to your database.");
        }
    }

    @FXML
    public void handleBack(ActionEvent event) {
        if (pollTimeline != null) pollTimeline.stop();

        String role = SessionManager.getCurrentUser() != null ? SessionManager.getCurrentUser().getRole() : "";
        String target = "ADMIN".equalsIgnoreCase(role)
                ? "/airlinesystem/View/admin/AdminDashboard.fxml"
                : "/airlinesystem/view/employee/EmployeeDashboard.fxml";

        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        airlinesystem.utils.SceneNavigator.switchScene(stage, target);
    }

    private void showAlert(String content) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Team Chat");
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
