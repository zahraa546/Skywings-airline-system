package airlinesystem.view.employee;

import airlinesystem.dao.BookingDAO;
import airlinesystem.dao.PassengerDAO;
import airlinesystem.dao.ServiceDAO;
import airlinesystemModels.Booking;
import airlinesystemModels.Flight;
import airlinesystemModels.Passenger;
import airlinesystemModels.Service;
import airlinesystem.utils.EmailService;
import airlinesystem.utils.PdfTicketGenerator;
import airlinesystem.utils.SessionManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class BookingDetailsController {

    @FXML private Label flightDetailsLabel;
    @FXML private Label seatLabel;
    @FXML private ComboBox<Passenger> passengerCombo;
    @FXML private TextField txtPassengerEmail;
    @FXML private Label emailHintLabel;
    @FXML private Label duplicateWarningLabel;
    @FXML private VBox servicesBox;
    @FXML private Label totalLabel;
    @FXML private Button confirmButton;

    private Flight flight;
    private String seatNumber;
    private String seatClass = "ECONOMY";
    private double seatPrice = 0;
    private final BookingDAO bookingDAO = new BookingDAO();
    private final PassengerDAO passengerDAO = new PassengerDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();

    // service -> its checkbox, so we can read back what's selected on confirm.
    private final List<CheckBox> serviceCheckboxes = new ArrayList<>();

    @FXML
    public void initialize() {
        loadPassengers();
        loadServices();

        passengerCombo.valueProperty().addListener((obs, oldP, newP) -> {
            updateEmailFieldFor(newP);
            checkForExistingBooking();
        });

        // Auto-select pending passenger if any
        Integer pendingId = SessionManager.getPendingPassengerId();
        if (pendingId != null) {
            Passenger p = passengerDAO.getPassenger(pendingId);
            if (p != null) {
                passengerCombo.setValue(p);
                passengerCombo.setDisable(true); // force using this passenger
            }
            SessionManager.clearPendingPassengerId(); // use once
        }
    }

    private void updateEmailFieldFor(Passenger p) {
        if (p == null) {
            txtPassengerEmail.clear();
            emailHintLabel.setText("");
            return;
        }
        if (p.getEmail() != null && !p.getEmail().isBlank()) {
            txtPassengerEmail.setText(p.getEmail());
            emailHintLabel.setText("On file for this passenger.");
        } else {
            txtPassengerEmail.clear();
            emailHintLabel.setText("No email on file - enter one to send an e-ticket for this booking (optional).");
        }
    }

    public void setFlightAndSeat(Flight flight, String seat) {
        setFlightAndSeat(flight, seat, "ECONOMY", flight.getPrice());
    }

    public void setFlightAndSeat(Flight flight, String seat, String seatClass, double seatPrice) {
        this.flight = flight;
        this.seatNumber = seat;
        this.seatClass = seatClass == null ? "ECONOMY" : seatClass;
        // Never trust a negative/garbage price coming from upstream - fall back to the flight's price.
        this.seatPrice = seatPrice > 0 ? seatPrice : flight.getPrice();

        String classLabel = classLabelFor(this.seatClass);
        flightDetailsLabel.setText(flight.getFlightId() + " – " +
                flight.getDeparture() + " → " + flight.getDestination() +
                "  |  " + flight.getFlightDate() +
                "  |  " + classLabel + "  |  Fare: $" + formatPrice(this.seatPrice));
        seatLabel.setText(seat + " (" + classLabel + ")");
        updateTotalLabel();
        checkForExistingBooking(); // flight is now known - re-check now that both flight and passenger might be set
    }

    /**
     * If the currently-selected passenger already has an active (non-cancelled)
     * booking on this exact flight, OR a travel-time conflict with another
     * flight, warns the employee and disables Confirm.
     */
    private void checkForExistingBooking() {
        if (duplicateWarningLabel == null) return; // FXML not updated yet - skip gracefully
        Passenger selected = passengerCombo.getValue();
        if (selected == null || flight == null) {
            setDuplicateWarning(null);
            return;
        }

        Booking existing = bookingDAO.getActiveBookingForPassengerAndFlight(selected.getPassengerId(), flight.getFlightId());
        if (existing != null) {
            setDuplicateWarning("This passenger already has a booking on this flight " +
                    "(Booking #" + existing.getBookingId() + ", Seat " + existing.getSeatNumber() +
                    ", Status " + existing.getStatus() + "). You can edit that booking from Manage Bookings " +
                    "instead of creating a new one.");
            return;
        }

        var conflict = bookingDAO.findTimeConflict(selected.getPassengerId(), flight.getFlightId(),
                flight.getDepartureDateTime(), flight.getEstimatedArrivalDateTime());
        if (conflict != null) {
            java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("MMM d, h:mm a");
            setDuplicateWarning("Travel Conflict: this passenger already has another flight during this time " +
                    "(" + conflict.route + ", " + conflict.start.format(fmt) + " - " + conflict.end.format(fmt) + ").");
            return;
        }

        setDuplicateWarning(null);
    }

    private void setDuplicateWarning(String message) {
        if (message == null) {
            duplicateWarningLabel.setText("");
            duplicateWarningLabel.setVisible(false);
            duplicateWarningLabel.setManaged(false);
            if (confirmButton != null) confirmButton.setDisable(false);
        } else {
            duplicateWarningLabel.setText(message);
            duplicateWarningLabel.setVisible(true);
            duplicateWarningLabel.setManaged(true);
            if (confirmButton != null) confirmButton.setDisable(true);
        }
    }

    private String classLabelFor(String seatClass) {
        if ("FIRST".equalsIgnoreCase(seatClass)) return "First Class";
        if ("BUSINESS".equalsIgnoreCase(seatClass)) return "Business Class";
        return "Economy";
    }

    private String formatPrice(double price) {
        return BigDecimal.valueOf(price).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private void loadPassengers() {
        List<Passenger> passengers = passengerDAO.getAllPassengers();
        passengerCombo.setItems(FXCollections.observableArrayList(passengers));
        passengerCombo.setCellFactory(param -> new javafx.scene.control.ListCell<Passenger>() {
            @Override
            protected void updateItem(Passenger item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getFullName() + " (ID: " + item.getPassengerId() + ")");
            }
        });
        passengerCombo.setButtonCell(new javafx.scene.control.ListCell<Passenger>() {
            @Override
            protected void updateItem(Passenger item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getFullName() + " (ID: " + item.getPassengerId() + ")");
            }
        });
    }

    /** Builds one checkbox per available extra service - optional, none selected by default. */
    private void loadServices() {
        if (servicesBox == null) return;
        servicesBox.getChildren().clear();
        serviceCheckboxes.clear();

        List<Service> services = serviceDAO.getActiveServices();
        if (services.isEmpty()) {
            Label none = new Label("No optional extras available.");
            none.getStyleClass().add("sub-title");
            servicesBox.getChildren().add(none);
            return;
        }

        for (Service service : services) {
            CheckBox cb = new CheckBox(service.getName() + "  —  $" + formatPrice(service.getPrice().doubleValue()) +
                    (service.getDescription() != null && !service.getDescription().isBlank() ? "  (" + service.getDescription() + ")" : ""));
            cb.setUserData(service);
            cb.selectedProperty().addListener((obs, was, isNow) -> updateTotalLabel());
            serviceCheckboxes.add(cb);
            servicesBox.getChildren().add(cb);
        }
    }

    private List<Service> getSelectedServices() {
        List<Service> selected = new ArrayList<>();
        for (CheckBox cb : serviceCheckboxes) {
            if (cb.isSelected()) {
                selected.add((Service) cb.getUserData());
            }
        }
        return selected;
    }

    private BigDecimal getSelectedServicesTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (Service s : getSelectedServices()) {
            total = total.add(s.getPrice());
        }
        return total;
    }

    private void updateTotalLabel() {
        if (totalLabel == null) return;
        BigDecimal grandTotal = BigDecimal.valueOf(seatPrice).add(getSelectedServicesTotal()).setScale(2, RoundingMode.HALF_UP);
        totalLabel.setText("Total: $" + grandTotal.toPlainString());
    }

    @FXML
    public void handleConfirm(ActionEvent event) {
        // Guard against double-submission: if the button is already disabled
        // we're mid-flight on a previous click (e.g. still sending the email),
        // so ignore any extra clicks instead of creating a duplicate booking.
        if (confirmButton != null && confirmButton.isDisabled()) {
            return;
        }

        Passenger selected = passengerCombo.getValue();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select a passenger.");
            return;
        }

        // Price validation: never allow a booking to be saved with a negative amount.
        if (seatPrice < 0) {
            showAlert(Alert.AlertType.ERROR, "Invalid Price", "The seat price cannot be negative.");
            return;
        }

        String enteredEmail = txtPassengerEmail.getText() == null ? "" : txtPassengerEmail.getText().trim();
        if (!enteredEmail.isEmpty() && !enteredEmail.matches("^[\\w.+-]+@[\\w-]+\\.[a-zA-Z]{2,}$")) {
            showAlert(Alert.AlertType.WARNING, "Invalid Email", "Please enter a valid email address, or leave it blank.");
            return;
        }

        // Re-check the seat is still free right before we save - it may have
        // been booked by someone else since this screen was opened.
        if (!bookingDAO.checkSeatAvailability(flight.getFlightId(), seatNumber)) {
            showAlert(Alert.AlertType.WARNING, "Seat No Longer Available",
                    "Seat " + seatNumber + " was just booked by someone else. Please go back and pick another seat.");
            return;
        }

        // Final safety net: re-check both kinds of conflict right before
        // saving, in case something changed since the warning was last shown.
        Booking alreadyBooked = bookingDAO.getActiveBookingForPassengerAndFlight(selected.getPassengerId(), flight.getFlightId());
        if (alreadyBooked != null) {
            setDuplicateWarning("This passenger already has a booking on this flight (Booking #" +
                    alreadyBooked.getBookingId() + ", Seat " + alreadyBooked.getSeatNumber() + ").");
            showAlert(Alert.AlertType.WARNING, "Already Booked",
                    selected.getFullName() + " already has an active booking on this flight (Booking #" +
                    alreadyBooked.getBookingId() + "). Edit that booking from Manage Bookings instead.");
            return;
        }
        var conflict = bookingDAO.findTimeConflict(selected.getPassengerId(), flight.getFlightId(),
                flight.getDepartureDateTime(), flight.getEstimatedArrivalDateTime());
        if (conflict != null) {
            java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("MMM d, h:mm a");
            String msg = "Travel Conflict: " + selected.getFullName() + " already has another flight during " +
                    "this time (" + conflict.route + ", " + conflict.start.format(fmt) + " - " + conflict.end.format(fmt) + ").";
            setDuplicateWarning(msg);
            showAlert(Alert.AlertType.WARNING, "Travel Conflict", msg);
            return;
        }

        // Disable immediately so repeated/queued clicks (e.g. while the email
        // is sending) can't create the same booking multiple times.
        if (confirmButton != null) confirmButton.setDisable(true);

        // If the email was added/changed here, save it back onto the passenger record.
        if (!enteredEmail.isEmpty() && !enteredEmail.equalsIgnoreCase(selected.getEmail() == null ? "" : selected.getEmail())) {
            selected.setEmail(enteredEmail);
            passengerDAO.updatePassenger(selected);
        }

        Integer employeeId = null;
        if (SessionManager.getCurrentEmployee() != null) {
            employeeId = SessionManager.getCurrentEmployee().getEmployeeId();
        }

        List<Service> selectedServices = getSelectedServices();
        BigDecimal grandTotal = BigDecimal.valueOf(seatPrice).add(getSelectedServicesTotal()).setScale(2, RoundingMode.HALF_UP);

        Booking booking = new Booking(
                0,
                selected.getPassengerId(),
                employeeId,
                flight.getFlightId(),
                "CONFIRMED",
                seatNumber,
                seatClass,
                grandTotal,
                null
        );

        int bookingId = bookingDAO.createBooking(booking);
        if (bookingId == -1) {
            String detail = bookingDAO.getLastError();
            showAlert(Alert.AlertType.ERROR, "Database Error",
                    "Failed to create booking." + (detail != null ? "\n\n" + detail : ""));
            if (confirmButton != null) confirmButton.setDisable(false);
            return;
        }
        booking.setBookingId(bookingId);

        if (!selectedServices.isEmpty()) {
            boolean servicesSaved = serviceDAO.addServicesToBooking(bookingId, selectedServices);
            if (!servicesSaved) {
                // The booking itself is fine either way - just let the employee know the extras didn't save.
                showAlert(Alert.AlertType.WARNING, "Extras Not Saved",
                        "The booking was created, but the selected extra services could not be saved. You can add them again from Manage Bookings.");
            }
        }

        // PDF generation + emailing can be slow (especially the email, which
        // talks to an SMTP server over the network) - do it off the UI thread
        // so the app doesn't appear frozen and the user isn't tempted to click
        // "Confirm Booking" again.
        final String emailToUse = enteredEmail;
        final BigDecimal finalGrandTotal = grandTotal;
        Thread worker = new Thread(() -> {
            File pdfFile = null;
            String pdfNote;
            try {
                pdfFile = PdfTicketGenerator.generateTicket(booking, flight, selected, selectedServices);
                pdfNote = "\n\nTicket saved to: " + pdfFile.getAbsolutePath();
            } catch (Throwable t) {
                // Catches Throwable, not just Exception: a missing iText jar
                // throws NoClassDefFoundError (an Error, not an Exception),
                // which used to kill this thread silently before it could
                // ever show the confirmation popup or go back to the
                // dashboard - "I click Confirm Booking and nothing happens".
                t.printStackTrace();
                pdfNote = "\n\nCouldn't generate the PDF ticket (" + t.getClass().getSimpleName() +
                        (t.getMessage() != null ? ": " + t.getMessage() : "") +
                        "). Make sure the iText 5 library is added to the project - see PdfTicketGenerator.java.";
            }

            String emailNote;
            if (emailToUse.isEmpty()) {
                emailNote = "\n\nNote: this passenger has no email on file, so no e-ticket could be sent.";
            } else if (pdfFile == null) {
                emailNote = "\n\nCouldn't email the ticket because the PDF wasn't generated.";
            } else {
                try {
                    EmailService.sendBookingConfirmation(emailToUse, selected.getFullName(), booking, flight, pdfFile);
                    emailNote = "\n\nE-ticket emailed to " + emailToUse + ".";
                } catch (Throwable t) {
                    t.printStackTrace();
                    emailNote = "\n\nCouldn't send the confirmation email (" + t.getClass().getSimpleName() +
                            (t.getMessage() != null ? ": " + t.getMessage() : "") +
                            "). Check your SMTP settings in MailConfig.java and that the JavaMail library is added - see EmailService.java.";
                }
            }

            final String finalPdfNote = pdfNote;
            final String finalEmailNote = emailNote;
            final File finalPdfFile = pdfFile;
            Platform.runLater(() -> {
                showBookingSuccess(selected, finalEmailNote, finalPdfNote, finalPdfFile, selectedServices, finalGrandTotal);
                switchScene(event, "/airlinesystem/view/employee/EmployeeDashboard.fxml");
            });
        }, "booking-confirmation-worker");
        worker.setUncaughtExceptionHandler((t, ex) -> {
            // Absolute last resort - if something still escapes the try/catch
            // above, at least unblock the UI instead of leaving it hanging.
            ex.printStackTrace();
            Platform.runLater(() -> {
                showAlert(Alert.AlertType.WARNING, "Booking Saved",
                        "The booking was saved, but the ticket/email step hit an unexpected error:\n" + ex);
                switchScene(event, "/airlinesystem/view/employee/EmployeeDashboard.fxml");
            });
        });
        worker.setDaemon(true);
        worker.start();
    }

    /** Shows the booking confirmation, with an "Open Ticket" button when a PDF was generated. */
    private void showBookingSuccess(Passenger selected, String emailNote, String pdfNote, File pdfFile,
                                     List<Service> selectedServices, BigDecimal grandTotal) {
        StringBuilder extrasLine = new StringBuilder();
        if (!selectedServices.isEmpty()) {
            extrasLine.append("\nExtras: ");
            for (int i = 0; i < selectedServices.size(); i++) {
                if (i > 0) extrasLine.append(", ");
                extrasLine.append(selectedServices.get(i).getName());
            }
        }

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Success");
        alert.setHeaderText(null);
        alert.setContentText(
                "Booking confirmed for " + selected.getFullName() + "!\n" +
                "Seat " + seatNumber + " (" + classLabelFor(seatClass) + ")" +
                extrasLine +
                "\nTotal: $" + grandTotal.toPlainString() + emailNote + pdfNote);

        javafx.scene.control.ButtonType okButton = javafx.scene.control.ButtonType.OK;
        if (pdfFile != null && pdfFile.exists()) {
            javafx.scene.control.ButtonType openButton = new javafx.scene.control.ButtonType("Open Ticket");
            alert.getButtonTypes().setAll(openButton, okButton);
            alert.showAndWait().ifPresent(choice -> {
                if (choice == openButton) {
                    try {
                        java.awt.Desktop.getDesktop().open(pdfFile);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                        showAlert(Alert.AlertType.WARNING, "Couldn't Open File",
                                "The ticket is saved at:\n" + pdfFile.getAbsolutePath() +
                                "\n\nBut it couldn't be opened automatically: " + ex.getMessage());
                    }
                }
            });
        } else {
            alert.showAndWait();
        }
    }

    @FXML
    public void handleBack(ActionEvent event) {
        // This must carry the flight (and the seat already chosen) back to
        // Seat Selection - a plain scene switch by path would load a blank
        // Seat Selection screen with no flight set, which breaks it entirely.
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/airlinesystem/view/employee/SeatSelection.fxml"));
            Parent root = loader.load();
            SeatSelectionController controller = loader.getController();
            controller.setFlight(flight, seatNumber); // re-selects the current seat so it's easy to just pick a different one
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            airlinesystem.utils.SceneNavigator.applyScene(stage, root);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Couldn't return to seat selection: " + e.getMessage());
        }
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