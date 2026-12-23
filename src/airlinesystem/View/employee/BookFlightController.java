package airlinesystem.view.employee;

import airlinesystem.dao.FlightDAO;
import airlinesystem.dao.PlaneDAO;
import airlinesystemModels.Flight;
import airlinesystemModels.Plane;
import airlinesystem.utils.SessionManager;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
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
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class BookFlightController {

    @FXML private TableView<Flight> flightTable;
    @FXML private TableColumn<Flight, Integer> colId;
    @FXML private TableColumn<Flight, String> colDeparture;
    @FXML private TableColumn<Flight, String> colDestination;
    @FXML private TableColumn<Flight, Date> colDate;
    @FXML private TableColumn<Flight, String> colTime;
    @FXML private TableColumn<Flight, String> colArrival;
    @FXML private TableColumn<Flight, String> colPlane;
    
    // FIX 1: Change column type to Object/Integer or match property return type
    @FXML private TableColumn<Flight, Object> colCapacity; 
    @FXML private TableColumn<Flight, String> colStatus;

    @FXML private TextField txtDeparture;
    @FXML private TextField txtDestination;
    @FXML private DatePicker datePicker;

    private final FlightDAO flightDAO = new FlightDAO();
    private final PlaneDAO planeDAO = new PlaneDAO();
    private final ObservableList<Flight> allFlights = FXCollections.observableArrayList();
    
    // Cache planes to prevent querying DB for every row render
    private final Map<Integer, Plane> planeCache = new HashMap<>();

    @FXML
    public void initialize() {
        flightTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        colId.setCellValueFactory(new PropertyValueFactory<>("flightId"));
        colDeparture.setCellValueFactory(new PropertyValueFactory<>("departure"));
        colDestination.setCellValueFactory(new PropertyValueFactory<>("destination"));
        colDate.setCellValueFactory(new PropertyValueFactory<>("flightDate"));
        colTime.setCellValueFactory(new PropertyValueFactory<>("flightTime"));
        colArrival.setCellValueFactory(cellData -> {
            java.time.LocalDateTime arrival = cellData.getValue().getEstimatedArrivalDateTime();
            String text = arrival == null ? "" : arrival.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, hh:mm a"));
            return new SimpleStringProperty(text);
        });
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));

        colPlane.setCellValueFactory(cellData -> {
            Plane plane = getPlane(cellData.getValue().getPlaneId());
            return new SimpleStringProperty(plane != null ? plane.getType() : "N/A");
        });

        // FIX 2: Return SimpleObjectProperty or SimpleIntegerProperty matching column generics
        colCapacity.setCellValueFactory(cellData -> {
            Plane plane = getPlane(cellData.getValue().getPlaneId());
            return new SimpleObjectProperty<>(plane != null ? plane.getCapacity() : "N/A");
        });

        // Tint rows for flights that have already departed or completed -
        // still visible, but not selectable for a new booking.
        flightTable.setRowFactory(tv -> new TableRow<Flight>() {
            @Override
            protected void updateItem(Flight flight, boolean empty) {
                super.updateItem(flight, empty);
                getStyleClass().removeAll("row-departed", "row-completed");
                if (empty || flight == null || flight.getStatus() == null) return;
                String status = flight.getStatus().toUpperCase();
                if (status.equals("DEPARTED")) {
                    getStyleClass().add("row-departed");
                } else if (status.equals("COMPLETED")) {
                    getStyleClass().add("row-completed");
                }
            }
        });

        loadAllFlights();
    }

    private Plane getPlane(int planeId) {
        return planeCache.computeIfAbsent(planeId, planeDAO::getPlaneById);
    }

    private void loadAllFlights() {
        allFlights.setAll(flightDAO.getAvailableFlights());
        flightTable.setItems(allFlights);
    }

    @FXML
    public void handleSearch(ActionEvent event) {
        String dep = txtDeparture.getText().trim().toLowerCase();
        String dest = txtDestination.getText().trim().toLowerCase();
        Date selectedDate = datePicker.getValue() != null ? Date.valueOf(datePicker.getValue()) : null;

        List<Flight> filtered = allFlights.stream()
                .filter(f -> dep.isEmpty() || (f.getDeparture() != null && f.getDeparture().toLowerCase().contains(dep)))
                .filter(f -> dest.isEmpty() || (f.getDestination() != null && f.getDestination().toLowerCase().contains(dest)))
                .filter(f -> selectedDate == null || (f.getFlightDate() != null && f.getFlightDate().equals(selectedDate)))
                .collect(Collectors.toList());

        flightTable.setItems(FXCollections.observableArrayList(filtered));
    }

    @FXML
    public void handleClearSearch(ActionEvent event) {
        txtDeparture.clear();
        txtDestination.clear();
        datePicker.setValue(null);
        flightTable.setItems(allFlights);
    }

    @FXML
    public void handleSelectFlight(ActionEvent event) {
        Flight selected = flightTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select a flight from the table.");
            return;
        }

        String status = selected.getStatus() == null ? "" : selected.getStatus().toUpperCase();
        if (status.equals("DEPARTED") || status.equals("COMPLETED")) {
            showAlert(Alert.AlertType.WARNING, "Flight Not Bookable",
                    "This flight has already " + (status.equals("DEPARTED") ? "departed" : "been completed") +
                    " and can no longer be booked. Please choose a different flight.");
            return;
        }
        if (status.equals("CANCELLED")) {
            showAlert(Alert.AlertType.WARNING, "Flight Cancelled", "This flight has been cancelled and cannot be booked.");
            return;
        }

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/airlinesystem/view/employee/SeatSelection.fxml"));
            Parent root = loader.load();
            
            SeatSelectionController controller = loader.getController();
            controller.setFlight(selected);
            
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            airlinesystem.utils.SceneNavigator.applyScene(stage, root);
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Could not load SeatSelection.fxml. Check file path.");
            e.printStackTrace();
        }
    }

    @FXML
    public void handleBack(ActionEvent event) {
        // Note: intentionally NOT clearing the pending passenger here -
        // New Booking now restores their details from it, so clearing would
        // make the form show up blank again after going back.
        switchScene(event, "/airlinesystem/view/employee/NewBooking.fxml");
    }

    private void switchScene(ActionEvent event, String fxmlPath) {
        try {
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            airlinesystem.utils.SceneNavigator.switchScene(stage, fxmlPath);
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Failed to load view: " + fxmlPath);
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