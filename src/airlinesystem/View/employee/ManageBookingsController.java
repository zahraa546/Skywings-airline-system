package airlinesystem.view.employee;
import airlinesystem.dao.BookingDAO;
import airlinesystem.dao.PassengerDAO;
import airlinesystemModels.Booking;
import airlinesystemModels.Passenger;
import airlinesystem.utils.SessionManager;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.sql.Timestamp;
import java.util.List;

public class ManageBookingsController {

    @FXML private TableView<Booking> bookingTable;
    @FXML private TableColumn<Booking, Integer> colBookingId;
    @FXML private TableColumn<Booking, String> colPassenger;
    @FXML private TableColumn<Booking, String> colFlight;
    @FXML private TableColumn<Booking, String> colFlightDate;
    @FXML private TableColumn<Booking, String> colFlightArrival;
    @FXML private TableColumn<Booking, String> colSeat;
    @FXML private TableColumn<Booking, String> colClass;
    @FXML private TableColumn<Booking, String> colStatus;
    @FXML private TableColumn<Booking, Timestamp> colDate;

    private final BookingDAO bookingDAO = new BookingDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();

    @FXML
    public void initialize() {
        bookingTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        colBookingId.setCellValueFactory(new PropertyValueFactory<>("bookingId"));
        colSeat.setCellValueFactory(new PropertyValueFactory<>("seatNumber"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colDate.setCellValueFactory(new PropertyValueFactory<>("bookingDate"));

        colPassenger.setCellValueFactory(cellData -> {
            int passengerId = cellData.getValue().getPassengerId();
            Passenger p = passengerDAO.getPassenger(passengerId);
            return new SimpleStringProperty(p != null ? p.getFullName() : "Unknown");
        });

        // flightRoute / flightDateTime are already filled in by the joined
        // DAO query below - no per-row lookup needed.
        colFlight.setCellValueFactory(new PropertyValueFactory<>("flightRoute"));
        colFlightDate.setCellValueFactory(new PropertyValueFactory<>("flightDateTime"));
        colFlightArrival.setCellValueFactory(new PropertyValueFactory<>("flightArrivalDateTime"));

        colClass.setCellValueFactory(cellData -> {
            String sc = cellData.getValue().getSeatClass();
            String label = "FIRST".equalsIgnoreCase(sc) ? "First Class"
                    : "BUSINESS".equalsIgnoreCase(sc) ? "Business Class" : "Economy";
            return new SimpleStringProperty(label);
        });

        loadBookings();
    }

    private void loadBookings() {
        Integer empId = SessionManager.getCurrentEmployee() != null ?
                SessionManager.getCurrentEmployee().getEmployeeId() : null;
        if (empId == null) {
            showAlert(Alert.AlertType.ERROR, "Session Error", "Employee not logged in.");
            return;
        }
        List<Booking> list = bookingDAO.getBookingsByEmployeeWithDetails(empId);
        bookingTable.setItems(FXCollections.observableArrayList(list));
    }

    @FXML
    public void handleCancelBooking(ActionEvent event) {
        Booking selected = bookingTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select a booking to cancel.");
            return;
        }
        if ("CANCELLED".equalsIgnoreCase(selected.getStatus())) {
            showAlert(Alert.AlertType.WARNING, "Already Cancelled", "This booking is already cancelled.");
            return;
        }

        boolean success = bookingDAO.cancelBooking(selected.getBookingId());
        if (success) {
            loadBookings();
            showAlert(Alert.AlertType.INFORMATION, "Cancelled", "Booking #" + selected.getBookingId() + " has been cancelled.");
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to cancel booking.");
        }
    }

    @FXML
    public void handleBack(ActionEvent event) {
        switchScene(event, "/airlinesystem/view/employee/EmployeeDashboard.fxml");
    }

    private void switchScene(ActionEvent event, String fxmlPath) {
        try {
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            airlinesystem.utils.SceneNavigator.switchScene(stage, fxmlPath);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}