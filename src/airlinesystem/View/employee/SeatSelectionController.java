package airlinesystem.view.employee;

import airlinesystem.dao.BookingDAO;
import airlinesystem.dao.PassengerDAO;
import airlinesystem.dao.PlaneDAO;
import airlinesystemModels.Flight;
import airlinesystemModels.Passenger;
import airlinesystemModels.Plane;
import airlinesystem.utils.SessionManager;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class SeatSelectionController {

    @FXML private GridPane seatGrid;
    @FXML private Label flightInfoLabel;
    @FXML private Label selectedSeatLabel;
    @FXML private Label conflictWarningLabel;

    // Rows 1-3 = First Class, rows 4-6 = Business Class, everything after that = Economy.
    private static final int FIRST_CLASS_ROWS = 3;
    private static final int BUSINESS_CLASS_ROWS = 3; // rows immediately after First Class
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("MMM d, h:mm a");

    private Flight selectedFlight;
    private String selectedSeat = null;
    private String selectedSeatClass = null;
    private double selectedSeatPrice = 0;
    private final BookingDAO bookingDAO = new BookingDAO();
    private final PlaneDAO planeDAO = new PlaneDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();

    public void setFlight(Flight flight) {
        setFlight(flight, null);
    }

    /**
     * Same as setFlight(Flight), but also re-selects a previously chosen seat
     * (used when coming BACK from Confirm Booking) so the employee can see
     * their current seat highlighted and just click a different one to
     * change it, instead of the grid looking like nothing was ever picked.
     */
    public void setFlight(Flight flight, String preSelectSeat) {
        this.selectedFlight = flight;
        flightInfoLabel.setText("Flight " + flight.getFlightId() + " – " +
                flight.getDeparture() + " → " + flight.getDestination() +
                "  |  Date: " + flight.getFlightDate());
        generateSeats();

        // Check for booking conflicts BEFORE any seat can be picked, so the
        // employee finds out immediately rather than after choosing a seat.
        checkForConflictsBeforeSelection();

        if (preSelectSeat != null && !seatGrid.isDisabled()) {
            for (javafx.scene.Node node : seatGrid.getChildren()) {
                if (node instanceof Button && preSelectSeat.equals(((Button) node).getText()) && !node.isDisabled()) {
                    ((Button) node).fire(); // reuses the exact same selection logic as a real click
                    break;
                }
            }
        }
    }

    /**
     * If a passenger is already known for this booking (the New Booking flow
     * always sets one), checks for two kinds of conflict before letting them
     * pick a seat:
     *   1. They already have an active booking on this exact flight.
     *   2. They have another active booking whose time window overlaps this
     *      flight's departure -> estimated arrival window (a real travel
     *      conflict, even on a different flight).
     * Either one blocks seat selection entirely until resolved.
     */
    private void checkForConflictsBeforeSelection() {
        if (conflictWarningLabel == null) return; // FXML not updated - skip gracefully

        // A flight that's already departed/completed/cancelled can never be
        // booked, regardless of who the passenger is - check this first.
        String status = selectedFlight.getStatus() == null ? "" : selectedFlight.getStatus().toUpperCase();
        if (status.equals("DEPARTED") || status.equals("COMPLETED")) {
            setConflictWarning("This flight has already " +
                    (status.equals("DEPARTED") ? "departed" : "been completed") +
                    " and can no longer be booked. Please go back and choose a different flight.");
            return;
        }
        if (status.equals("CANCELLED")) {
            setConflictWarning("This flight has been cancelled and cannot be booked. Please go back and choose a different flight.");
            return;
        }

        Integer pendingId = SessionManager.getPendingPassengerId();
        if (pendingId == null) {
            setConflictWarning(null);
            return;
        }
        Passenger passenger = passengerDAO.getPassenger(pendingId);
        if (passenger == null) {
            setConflictWarning(null);
            return;
        }

        var sameFlight = bookingDAO.getActiveBookingForPassengerAndFlight(passenger.getPassengerId(), selectedFlight.getFlightId());
        if (sameFlight != null) {
            setConflictWarning(passenger.getFullName() + " has already booked this flight " +
                    "(Booking #" + sameFlight.getBookingId() + ", Seat " + sameFlight.getSeatNumber() +
                    "). Edit that booking from Manage Bookings instead of creating a new one.");
            return;
        }

        var conflict = bookingDAO.findTimeConflict(passenger.getPassengerId(), selectedFlight.getFlightId(),
                selectedFlight.getDepartureDateTime(), selectedFlight.getEstimatedArrivalDateTime());
        if (conflict != null) {
            setConflictWarning("Travel Conflict: " + passenger.getFullName() + " already has another flight " +
                    "during this time (" + conflict.route + ", " +
                    conflict.start.format(DISPLAY_TIME) + " - " + conflict.end.format(DISPLAY_TIME) + ").");
            return;
        }

        setConflictWarning(null);
    }

    private void setConflictWarning(String message) {
        if (message == null) {
            conflictWarningLabel.setText("");
            conflictWarningLabel.setVisible(false);
            conflictWarningLabel.setManaged(false);
            seatGrid.setDisable(false);
        } else {
            conflictWarningLabel.setText(message);
            conflictWarningLabel.setVisible(true);
            conflictWarningLabel.setManaged(true);
            seatGrid.setDisable(true);
            showAlert(Alert.AlertType.WARNING, "Booking Conflict", message);
        }
    }

    private String classForRow(int rowNumber) {
        if (rowNumber <= FIRST_CLASS_ROWS) return "FIRST";
        if (rowNumber <= FIRST_CLASS_ROWS + BUSINESS_CLASS_ROWS) return "BUSINESS";
        return "ECONOMY";
    }

    private String classLabel(String seatClass) {
        switch (seatClass) {
            case "FIRST": return "First Class";
            case "BUSINESS": return "Business Class";
            default: return "Economy";
        }
    }

    private void generateSeats() {
        int planeId = selectedFlight.getPlaneId();
        Plane plane = planeDAO.getPlaneById(planeId);
        if (plane == null) {
            showAlert(Alert.AlertType.ERROR, "Error", "Aircraft information not found.");
            return;
        }
        int capacity = plane.getCapacity();
        // Always re-fetch the latest booked seats so a seat taken a moment ago
        // (by this booking or another) shows up as booked, not selectable again.
        List<String> bookedSeats = bookingDAO.getBookedSeatsForFlight(selectedFlight.getFlightId());

        seatGrid.getChildren().clear();
        int cols = 4; // A, B, C, D
        String[] colLetters = {"A", "B", "C", "D"};
        int totalRows = (int) Math.ceil((double) capacity / cols);

        int seatIndex = 0;
        for (int row = 0; row < totalRows; row++) {
            int rowNumber = row + 1;
            String seatClass = classForRow(rowNumber);

            for (int col = 0; col < cols; col++) {
                if (seatIndex >= capacity) break;
                seatIndex++;

                String seatNumber = colLetters[col] + rowNumber; // e.g. "A1"
                double seatPrice = selectedFlight.getPriceForClass(seatClass);

                Button seatBtn = new Button(seatNumber);
                seatBtn.setMinSize(52, 42);
                seatBtn.setMaxSize(52, 42);

                String availableStyle = availableStyleFor(seatClass);
                String selectedStyle = "-fx-background-color: #0284c7; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6;";
                String bookedStyle = "-fx-background-color: #991b1b; -fx-text-fill: #fecaca; -fx-font-weight: bold; -fx-background-radius: 6;";

                if (bookedSeats.contains(seatNumber)) {
                    seatBtn.setStyle(bookedStyle);
                    seatBtn.setDisable(true);
                } else {
                    seatBtn.setStyle(availableStyle);
                    seatBtn.setTooltip(new Tooltip(classLabel(seatClass) + String.format(" – $%.2f", seatPrice)));
                    final String finalSeatClass = seatClass;
                    seatBtn.setOnAction(e -> {
                        seatGrid.getChildren().forEach(node -> {
                            if (node instanceof Button && !node.isDisabled()) {
                                Button b = (Button) node;
                                int r = Integer.parseInt(b.getText().substring(1));
                                b.setStyle(availableStyleFor(classForRow(r)));
                            }
                        });
                        seatBtn.setStyle(selectedStyle);
                        selectedSeat = seatNumber;
                        selectedSeatClass = finalSeatClass;
                        selectedSeatPrice = seatPrice;
                        selectedSeatLabel.setText(seatNumber + "  (" + classLabel(finalSeatClass) + String.format(" – $%.2f)", seatPrice));
                    });
                }

                seatGrid.add(seatBtn, col, row);
            }
        }
    }

    private String availableStyleFor(String seatClass) {
        switch (seatClass) {
            case "FIRST":
                return "-fx-background-color: #7c3aed; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6;";
            case "BUSINESS":
                return "-fx-background-color: #b45309; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6;";
            default:
                return "-fx-background-color: #1e293b; -fx-text-fill: white; -fx-background-radius: 6;";
        }
    }

    @FXML
    public void handleContinue(ActionEvent event) {
        if (selectedSeat == null) {
            showAlert(Alert.AlertType.WARNING, "No Seat Selected", "Please select a seat first.");
            return;
        }
        // Defensive re-check: someone else may have booked this seat in the
        // few seconds since the grid was drawn.
        if (!bookingDAO.checkSeatAvailability(selectedFlight.getFlightId(), selectedSeat)) {
            showAlert(Alert.AlertType.WARNING, "Seat No Longer Available",
                    "Seat " + selectedSeat + " was just booked by someone else. Please pick another seat.");
            generateSeats();
            selectedSeat = null;
            selectedSeatLabel.setText("None");
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/airlinesystem/view/employee/BookingDetails.fxml"));
            Parent root = loader.load();
            BookingDetailsController controller = loader.getController();
            controller.setFlightAndSeat(selectedFlight, selectedSeat, selectedSeatClass, selectedSeatPrice);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            airlinesystem.utils.SceneNavigator.applyScene(stage, root);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void handleBack(ActionEvent event) {
        // Note: intentionally NOT clearing the pending passenger here - going
        // back just to pick a different flight shouldn't lose the walk-in
        // passenger already entered on New Booking.
        switchScene(event, "/airlinesystem/view/employee/BookFlight.fxml");
    }

    private void switchScene(ActionEvent event, String fxmlPath) {
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        airlinesystem.utils.SceneNavigator.switchScene(stage, fxmlPath);
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}