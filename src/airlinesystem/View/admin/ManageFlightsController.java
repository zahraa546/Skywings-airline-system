package airlinesystem.View.admin;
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

import airlinesystem.dao.FlightDAO;
import airlinesystem.dao.PlaneDAO;
import airlinesystemModels.Flight;
import airlinesystemModels.Plane;

import java.sql.Date;
import java.sql.Time;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;

public class ManageFlightsController {

    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("hh:mm a");

    @FXML private TableView<Flight> flightTable;
    @FXML private TableColumn<Flight, Integer> colId;
    @FXML private TableColumn<Flight, String> colDeparture;
    @FXML private TableColumn<Flight, String> colDestination;
    @FXML private TableColumn<Flight, Date> colDate;
    @FXML private TableColumn<Flight, Time> colTime;
    @FXML private TableColumn<Flight, String> colArrival;
    @FXML private TableColumn<Flight, Double> colPrice;
    @FXML private TableColumn<Flight, Double> colPriceBusiness;
    @FXML private TableColumn<Flight, Double> colPriceFirst;
    @FXML private TableColumn<Flight, String> colStatus;

    @FXML private ComboBox<Plane> comboPlane;
    @FXML private TextField txtDeparture;
    @FXML private TextField txtDestination;
    @FXML private DatePicker dateFlight;
    @FXML private Spinner<Integer> spinnerHour;
    @FXML private Spinner<Integer> spinnerMinute;
    @FXML private ToggleButton toggleAmPm;
    @FXML private TextField txtPrice;
    @FXML private TextField txtPriceBusiness;
    @FXML private TextField txtPriceFirst;
    @FXML private TextField txtDurationMinutes;
    @FXML private ComboBox<String> comboStatus;

    private final FlightDAO flightDAO = new FlightDAO();
    private final PlaneDAO planeDAO = new PlaneDAO();

    @FXML
    public void initialize() {
        flightTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        colId.setCellValueFactory(new PropertyValueFactory<>("flightId"));
        colDeparture.setCellValueFactory(new PropertyValueFactory<>("departure"));
        colDestination.setCellValueFactory(new PropertyValueFactory<>("destination"));
        colDate.setCellValueFactory(new PropertyValueFactory<>("flightDate"));
        colTime.setCellValueFactory(new PropertyValueFactory<>("flightTime"));
        colTime.setCellFactory(col -> new TableCell<Flight, Time>() {
            @Override
            protected void updateItem(Time time, boolean empty) {
                super.updateItem(time, empty);
                setText(empty || time == null ? null : TIME_FORMAT.format(time));
            }
        });
        colArrival.setCellValueFactory(cell -> {
            java.time.LocalDateTime arrival = cell.getValue().getEstimatedArrivalDateTime();
            String text = arrival == null ? "" : arrival.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, hh:mm a"));
            return new javafx.beans.property.SimpleStringProperty(text);
        });
        colPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        colPrice.setCellFactory(priceCellFactory());
        colPriceBusiness.setCellValueFactory(new PropertyValueFactory<>("priceBusiness"));
        colPriceBusiness.setCellFactory(priceCellFactory());
        colPriceFirst.setCellValueFactory(new PropertyValueFactory<>("priceFirst"));
        colPriceFirst.setCellFactory(priceCellFactory());
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));

        setupComboBoxes();
        setupTimePicker();
        setupDatePicker();

        // Row Selection Listener
        flightTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                txtDeparture.setText(newSel.getDeparture());
                txtDestination.setText(newSel.getDestination());
                if (newSel.getFlightDate() != null) {
                    dateFlight.setValue(newSel.getFlightDate().toLocalDate());
                }
                setTimePickerFromSqlTime(newSel.getFlightTime());
                txtPrice.setText(String.valueOf(newSel.getPrice()));
                txtPriceBusiness.setText(String.valueOf(newSel.getPriceBusiness()));
                txtPriceFirst.setText(String.valueOf(newSel.getPriceFirst()));
                txtDurationMinutes.setText(String.valueOf(newSel.getDurationMinutes()));
                comboStatus.setValue(newSel.getStatus());

                // Match assigned Plane in ComboBox
                if (comboPlane.getItems() != null) {
                    for (Plane p : comboPlane.getItems()) {
                        if (p.getPlaneId() == newSel.getPlaneId()) {
                            comboPlane.setValue(p);
                            break;
                        }
                    }
                }
            } else {
                clearInputFields();
            }
        });

        loadFlights();
    }

    /** Grey out and disable any date before today, so a flight can't be scheduled in the past. */
    private void setupDatePicker() {
        java.time.LocalDate today = java.time.LocalDate.now();
        dateFlight.setDayCellFactory(picker -> new javafx.scene.control.DateCell() {
            @Override
            public void updateItem(java.time.LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (!empty && date.isBefore(today)) {
                    setDisable(true);
                    setStyle("-fx-background-color: #1e293b; -fx-opacity: 0.4;");
                }
            }
        });
    }

    private void setupTimePicker() {
        spinnerHour.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 12, 12));
        spinnerMinute.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 59, 0));
        // Format minutes with a leading zero (e.g. "05" instead of "5")
        spinnerMinute.getValueFactory().setConverter(new javafx.util.StringConverter<Integer>() {
            @Override public String toString(Integer value) { return value == null ? "00" : String.format("%02d", value); }
            @Override public Integer fromString(String s) {
                try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
            }
        });
        toggleAmPm.setText("AM");
        toggleAmPm.setOnAction(e -> toggleAmPm.setText(toggleAmPm.isSelected() ? "PM" : "AM"));
    }

    /** Populate the Hour/Minute/AM-PM controls from a stored 24-hour sql.Time. */
    private void setTimePickerFromSqlTime(Time time) {
        if (time == null) {
            spinnerHour.getValueFactory().setValue(12);
            spinnerMinute.getValueFactory().setValue(0);
            toggleAmPm.setSelected(false);
            toggleAmPm.setText("AM");
            return;
        }
        Calendar cal = Calendar.getInstance();
        cal.setTime(time);
        int hour24 = cal.get(Calendar.HOUR_OF_DAY);
        int minute = cal.get(Calendar.MINUTE);
        boolean isPm = hour24 >= 12;
        int hour12 = hour24 % 12;
        if (hour12 == 0) hour12 = 12;

        spinnerHour.getValueFactory().setValue(hour12);
        spinnerMinute.getValueFactory().setValue(minute);
        toggleAmPm.setSelected(isPm);
        toggleAmPm.setText(isPm ? "PM" : "AM");
    }

    /** Convert the Hour/Minute/AM-PM controls into a 24-hour java.sql.Time for storage. */
    private Time getSqlTimeFromPicker() {
        int hour12 = spinnerHour.getValue();
        int minute = spinnerMinute.getValue();
        boolean isPm = toggleAmPm.isSelected();

        int hour24 = hour12 % 12; // 12 -> 0
        if (isPm) hour24 += 12;

        return Time.valueOf(String.format("%02d:%02d:00", hour24, minute));
    }

    private javafx.util.Callback<TableColumn<Flight, Double>, TableCell<Flight, Double>> priceCellFactory() {
        return col -> new TableCell<Flight, Double>() {
            @Override
            protected void updateItem(Double price, boolean empty) {
                super.updateItem(price, empty);
                setText(empty || price == null ? null : String.format("$%.2f", price));
            }
        };
    }

    private void setupComboBoxes() {
    List<Plane> planes = planeDAO.getPlanes();
    comboPlane.setItems(FXCollections.observableArrayList(planes));

    // Formats the ComboBox cells explicitly for rendering
    comboPlane.setCellFactory(param -> new ListCell<Plane>() {
        @Override
        protected void updateItem(Plane item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
            } else {
                setText(item.getType() + " (ID: " + item.getPlaneId() + " - Cap: " + item.getCapacity() + ")");
            }
        }
    });

    comboPlane.setButtonCell(new ListCell<Plane>() {
        @Override
        protected void updateItem(Plane item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
            } else {
                setText(item.getType() + " (ID: " + item.getPlaneId() + " - Cap: " + item.getCapacity() + ")");
            }
        }
    });

    comboStatus.setItems(FXCollections.observableArrayList("SCHEDULED", "DELAYED", "DEPARTED", "COMPLETED", "CANCELLED"));
}

    private void loadFlights() {
        List<Flight> list = flightDAO.getFlights();
        flightTable.setItems(FXCollections.observableArrayList(list));
    }

    @FXML
    public void handleAdd(ActionEvent event) {
        if (!validateInputs()) return;

        try {
            Plane selectedPlane = comboPlane.getValue();
            String departure = txtDeparture.getText().trim();
            String destination = txtDestination.getText().trim();
            Date sqlDate = Date.valueOf(dateFlight.getValue());
            Time sqlTime = getSqlTimeFromPicker();

            double price = Double.parseDouble(txtPrice.getText().trim());
            double priceBusiness = Double.parseDouble(txtPriceBusiness.getText().trim());
            double priceFirst = Double.parseDouble(txtPriceFirst.getText().trim());
            int durationMinutes = Integer.parseInt(txtDurationMinutes.getText().trim());
            String status = comboStatus.getValue();

            Flight flight = new Flight(0, selectedPlane.getPlaneId(), status, departure, destination, sqlDate, sqlTime,
                    price, priceBusiness, priceFirst, durationMinutes);

            if (flightDAO.addFlight(flight)) {
                loadFlights();
                handleClear(null);
                showAlert(Alert.AlertType.INFORMATION, "Success", "Flight scheduled successfully!");
            } else {
                showAlert(Alert.AlertType.ERROR, "Database Error", "Could not add flight.");
            }
        } catch (IllegalArgumentException e) {
            showAlert(Alert.AlertType.WARNING, "Invalid Input Format", "Please check the price is a valid number.");
        }
    }

    @FXML
    public void handleUpdate(ActionEvent event) {
        Flight selected = flightTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select a flight from the table to edit.");
            return;
        }

        if (!validateInputs()) return;

        try {
            selected.setPlaneId(comboPlane.getValue().getPlaneId());
            selected.setDeparture(txtDeparture.getText().trim());
            selected.setDestination(txtDestination.getText().trim());
            selected.setFlightDate(Date.valueOf(dateFlight.getValue()));
            selected.setFlightTime(getSqlTimeFromPicker());
            selected.setPrice(Double.parseDouble(txtPrice.getText().trim()));
            selected.setPriceBusiness(Double.parseDouble(txtPriceBusiness.getText().trim()));
            selected.setPriceFirst(Double.parseDouble(txtPriceFirst.getText().trim()));
            selected.setDurationMinutes(Integer.parseInt(txtDurationMinutes.getText().trim()));
            selected.setStatus(comboStatus.getValue());

            if (flightDAO.updateFlight(selected)) {
                loadFlights();
                handleClear(null);
                showAlert(Alert.AlertType.INFORMATION, "Success", "Flight details updated successfully.");
            } else {
                showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to update flight.");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Error", "Invalid inputs provided: " + e.getMessage());
        }
    }

    @FXML
    public void handleCancel(ActionEvent event) {
        Flight selected = flightTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select a flight to cancel.");
            return;
        }

        selected.setStatus("CANCELLED");
        if (flightDAO.updateFlight(selected)) {
            loadFlights();
            handleClear(null);
            showAlert(Alert.AlertType.INFORMATION, "Flight Cancelled", "Flight status set to CANCELLED.");
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to cancel flight.");
        }
    }

    @FXML
    public void handleClear(ActionEvent event) {
        flightTable.getSelectionModel().clearSelection();
        clearInputFields();
    }

    private void clearInputFields() {
        comboPlane.getSelectionModel().clearSelection();
        txtDeparture.clear();
        txtDestination.clear();
        dateFlight.setValue(null);
        setTimePickerFromSqlTime(null);
        txtPrice.clear();
        txtPriceBusiness.clear();
        txtPriceFirst.clear();
        txtDurationMinutes.clear();
        comboStatus.getSelectionModel().clearSelection();
    }

    private boolean validateInputs() {
        if (comboPlane.getValue() == null || txtDeparture.getText().trim().isEmpty() ||
            txtDestination.getText().trim().isEmpty() || dateFlight.getValue() == null ||
            txtPrice.getText().trim().isEmpty() || txtPriceBusiness.getText().trim().isEmpty() ||
            txtPriceFirst.getText().trim().isEmpty() || txtDurationMinutes.getText().trim().isEmpty() ||
            comboStatus.getValue() == null) {

            showAlert(Alert.AlertType.WARNING, "Validation Error", "Please fill in all flight parameters, including all three fares and duration.");
            return false;
        }

        // Date validation: the flight can't be scheduled in the past. If the date
        // chosen is today, the departure time must still be later than right now.
        java.time.LocalDate today = java.time.LocalDate.now();
        if (dateFlight.getValue().isBefore(today)) {
            showAlert(Alert.AlertType.WARNING, "Invalid Date", "Flight date cannot be in the past.");
            return false;
        }
        if (dateFlight.getValue().isEqual(today)) {
            java.sql.Time chosenTime = getSqlTimeFromPicker();
            java.time.LocalTime now = java.time.LocalTime.now();
            if (chosenTime.toLocalTime().isBefore(now)) {
                showAlert(Alert.AlertType.WARNING, "Invalid Time", "Departure time for today's date must be later than the current time.");
                return false;
            }
        }

        
        try {
            double price = Double.parseDouble(txtPrice.getText().trim());
            double priceBusiness = Double.parseDouble(txtPriceBusiness.getText().trim());
            double priceFirst = Double.parseDouble(txtPriceFirst.getText().trim());
            if (price < 0 || priceBusiness < 0 || priceFirst < 0) {
                showAlert(Alert.AlertType.WARNING, "Invalid Price", "Prices cannot be negative.");
                return false;
            }
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Invalid Price", "Economy, Business and First Class prices must all be valid numbers.");
            return false;
        }

       
        try {
            int duration = Integer.parseInt(txtDurationMinutes.getText().trim());
            if (duration <= 0) {
                showAlert(Alert.AlertType.WARNING, "Invalid Duration", "Flight duration must be a positive number of minutes.");
                return false;
            }
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Invalid Duration", "Flight duration must be a whole number of minutes (e.g. 150 for 2h 30m).");
            return false;
        }

        return true;
    }

    @FXML
    public void handleBack(ActionEvent event) {
        try {
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            airlinesystem.utils.SceneNavigator.switchScene(stage, "/airlinesystem/View/admin/AdminDashboard.fxml");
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