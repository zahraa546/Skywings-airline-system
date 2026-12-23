package airlinesystem.View.admin;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import airlinesystem.dao.BookingDAO;
import airlinesystem.utils.SessionManager;
import airlinesystemModels.Booking;

import java.sql.Timestamp;

public class AdminDashboardController {

    @FXML private VBox mainContainer;
    @FXML private Label welcomeLabel;
    @FXML private ComboBox<String> comboStatusFilter;
    @FXML private TextField txtSearchFilter;

    @FXML private TableView<Booking> bookingTable;
    @FXML private TableColumn<Booking, Integer> colBookingId;
    @FXML private TableColumn<Booking, String> colPassengerId, colEmployeeId, colFlightId, colFlightDateTime,
            colFlightArrival, colSeatNumber, colSeatClass, colPricePaid, colStatus;
    @FXML private TableColumn<Booking, Timestamp> colBookingDate;

    private final BookingDAO bookingDAO = new BookingDAO();
    @FXML
    public void initialize() {
        // Clean programmatic resize policy
    bookingTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        if (SessionManager.isLoggedIn()) {
            welcomeLabel.setText("Welcome back, " + SessionManager.getCurrentUser().getUsername());
        }

        colBookingId.setCellValueFactory(new PropertyValueFactory<>("bookingId"));
        colPassengerId.setCellValueFactory(new PropertyValueFactory<>("passengerName"));
        colEmployeeId.setCellValueFactory(new PropertyValueFactory<>("employeeName"));
        colFlightId.setCellValueFactory(new PropertyValueFactory<>("flightRoute"));
        colFlightDateTime.setCellValueFactory(new PropertyValueFactory<>("flightDateTime"));
        colFlightArrival.setCellValueFactory(new PropertyValueFactory<>("flightArrivalDateTime"));
        colSeatNumber.setCellValueFactory(new PropertyValueFactory<>("seatNumber"));
        colSeatClass.setCellValueFactory(cell -> {
            String sc = cell.getValue().getSeatClass();
            String label = "FIRST".equalsIgnoreCase(sc) ? "First Class"
                    : "BUSINESS".equalsIgnoreCase(sc) ? "Business Class" : "Economy";
            return new javafx.beans.property.SimpleStringProperty(label);
        });
        colPricePaid.setCellValueFactory(cell -> {
            java.math.BigDecimal price = cell.getValue().getPricePaid();
            return new javafx.beans.property.SimpleStringProperty(
                    price == null ? "$0.00" : "$" + price.setScale(2, java.math.RoundingMode.HALF_UP));
        });
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colBookingDate.setCellValueFactory(new PropertyValueFactory<>("bookingDate"));

        comboStatusFilter.setItems(FXCollections.observableArrayList("All", "CONFIRMED", "CANCELLED","COMPLETED","DEPARTED"));
        comboStatusFilter.setValue("All");
        // Pressing Enter in the search box filters immediately too, not just clicking the button.
        txtSearchFilter.setOnAction(e -> handleApplyFilters(null));

        loadBookings();
        playEntranceAnimation(mainContainer);
    }

    private void loadBookings() {
        String status = comboStatusFilter.getValue();
        String search = txtSearchFilter.getText();
        ObservableList<Booking> list = FXCollections.observableArrayList(
                bookingDAO.getBookingsWithDetailsFiltered(status, search));
        bookingTable.setItems(list);
    }

    @FXML
    public void handleApplyFilters(ActionEvent event) {
        loadBookings();
    }

    @FXML
    public void handleClearFilters(ActionEvent event) {
        comboStatusFilter.setValue("All");
        txtSearchFilter.clear();
        loadBookings();
    }

    @FXML
    public void handleCancelBooking(ActionEvent event) {
        Booking selected = bookingTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            if (bookingDAO.cancelBooking(selected.getBookingId())) {
                loadBookings();
            }
        }
    }

    @FXML public void openManageEmployees(ActionEvent event) { animatedSwitchScene(event, "/airlinesystem/View/admin/ManageEmployees.fxml"); }
    @FXML public void openManagePlanes(ActionEvent event) { animatedSwitchScene(event, "/airlinesystem/View/admin/ManagePlanes.fxml"); }
    @FXML public void openManageFlights(ActionEvent event) { animatedSwitchScene(event, "/airlinesystem/View/admin/ManageFlights.fxml"); }
    @FXML public void openReports(ActionEvent event) { animatedSwitchScene(event, "/airlinesystem/View/admin/AdminReport.fxml"); }
    @FXML public void openTeamChat(ActionEvent event) { animatedSwitchScene(event, "/airlinesystem/View/chat/TeamChat.fxml"); }

    @FXML
    public void handleLogout(ActionEvent event) {
        SessionManager.clearSession();
        animatedSwitchScene(event, "/airlinesystem/View/auth/Login.fxml");
    }

    private void playEntranceAnimation(Node node) {
        node.setOpacity(0);
        FadeTransition ft = new FadeTransition(Duration.millis(400), node);
        ft.setToValue(1.0);

        TranslateTransition tt = new TranslateTransition(Duration.millis(400), node);
        tt.setFromY(10);
        tt.setToY(0);

        ft.play();
        tt.play();
    }

    private void animatedSwitchScene(ActionEvent event, String fxmlPath) {
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        airlinesystem.utils.SceneNavigator.switchScene(stage, fxmlPath);
    }
}