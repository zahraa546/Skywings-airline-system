package airlinesystem.view.employee;

import airlinesystem.dao.PassengerDAO;
import airlinesystem.utils.PassportOcrService;
import airlinesystemModels.Passenger;
import airlinesystem.utils.SessionManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;

public class NewBookingController {

    @FXML private Button uploadPassportButton;
    @FXML private Label ocrStatusLabel;

    @FXML private TextField txtFirstName;
    @FXML private TextField txtLastName;
    @FXML private TextField txtFatherName;
    @FXML private TextField txtNationality;
    @FXML private ComboBox<String> comboSex;
    @FXML private TextField txtDateOfBirth;
    @FXML private TextField txtPlaceOfBirth;
    @FXML private TextField txtPassport;
    @FXML private TextField txtIssuanceDate;
    @FXML private TextField txtExpiryDate;
    @FXML private TextField txtEmail;
    @FXML private TextField txtPhone;

    private final PassengerDAO passengerDAO = new PassengerDAO();

    @FXML
    public void initialize() {
        comboSex.setItems(FXCollections.observableArrayList("Male", "Female"));

        // If a passenger was already entered/created earlier in this booking
        // (e.g. the employee went forward to Find a Flight and then clicked
        // Back), restore what was already typed instead of showing a blank
        // form - the record itself was never actually lost, only the form
        // didn't know how to show it again.
        Integer pendingId = SessionManager.getPendingPassengerId();
        if (pendingId != null) {
            Passenger existing = passengerDAO.getPassenger(pendingId);
            if (existing != null) {
                prefillFrom(existing);
                ocrStatusLabel.setText("Showing the passenger you already entered - edit and continue, or clear to start over.");
            }
        }
    }

    /** Fills every field from an existing Passenger record - used when returning to this screen with data already entered. */
    private void prefillFrom(Passenger p) {
        String[] nameParts = (p.getFullName() == null ? "" : p.getFullName()).trim().split("\\s+", 2);
        txtFirstName.setText(nameParts.length > 0 ? nameParts[0] : "");
        txtLastName.setText(nameParts.length > 1 ? nameParts[1] : "");
        txtFatherName.setText(nz(p.getFatherName()));
        txtNationality.setText(nz(p.getNationality()));
        comboSex.setValue(p.getSex());
        txtDateOfBirth.setText(nz(p.getDateOfBirth()));
        txtPlaceOfBirth.setText(nz(p.getPlaceOfBirth()));
        txtPassport.setText(nz(p.getPassportNumber()));
        txtIssuanceDate.setText(nz(p.getPassportIssuanceDate()));
        txtExpiryDate.setText(nz(p.getPassportExpiryDate()));
        txtEmail.setText(nz(p.getEmail()));
        txtPhone.setText(nz(p.getPhone()));
    }

    private String nz(String s) { return s == null ? "" : s; }

    /**
     * Optional AI step: lets the employee pick a photo of the passport's data
     * page, and fills in as many fields above as Gemini can read from it.
     * Nothing is required to click this - every field below can just be
     * typed in by hand instead, exactly as before this feature existed.
     */
    @FXML
    public void handleUploadPassport(ActionEvent event) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select a photo of the passport's data page");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Image files", "*.jpg", "*.jpeg", "*.png", "*.webp"));

        Stage stage = (Stage) uploadPassportButton.getScene().getWindow();
        File file = chooser.showOpenDialog(stage);
        if (file == null) return; // employee cancelled - no problem, just fill in the form manually

        uploadPassportButton.setDisable(true);
        ocrStatusLabel.setText("Reading passport photo... this can take a few seconds.");

        Thread worker = new Thread(() -> {
            try {
                PassportOcrService.ExtractedPassport extracted = PassportOcrService.extract(file);
                Platform.runLater(() -> {
                    applyExtractedData(extracted);
                    ocrStatusLabel.setText("Done - please double-check the fields below before continuing.");
                    uploadPassportButton.setDisable(false);
                });
            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> {
                    ocrStatusLabel.setText("Couldn't read that photo (" + e.getClass().getSimpleName() +
                            (e.getMessage() != null ? ": " + e.getMessage() : "") +
                            "). You can try another photo, or just fill in the fields by hand.");
                    uploadPassportButton.setDisable(false);
                });
            }
        }, "passport-ocr-worker");
        worker.setDaemon(true);
        worker.start();
    }

    /** Fills in only the fields Gemini actually returned a value for - never overwrites with a blank/null. */
    private void applyExtractedData(PassportOcrService.ExtractedPassport data) {
        setIfPresent(txtFirstName, data.firstName);
        setIfPresent(txtLastName, data.lastName);
        setIfPresent(txtFatherName, data.fatherName);
        setIfPresent(txtNationality, data.nationality);
        setIfPresent(txtDateOfBirth, data.dateOfBirth);
        setIfPresent(txtPlaceOfBirth, data.placeOfBirth);
        setIfPresent(txtPassport, data.passportNumber);
        setIfPresent(txtIssuanceDate, data.issuanceDate);
        setIfPresent(txtExpiryDate, data.expiryDate);

        if (data.sex != null && !data.sex.isBlank()) {
            String normalized = data.sex.trim();
            if (normalized.equalsIgnoreCase("M") || normalized.equalsIgnoreCase("Male")) {
                comboSex.setValue("Male");
            } else if (normalized.equalsIgnoreCase("F") || normalized.equalsIgnoreCase("Female")) {
                comboSex.setValue("Female");
            }
        }
        // Email and phone are deliberately never touched here - always entered by hand.
    }

    private void setIfPresent(TextField field, String value) {
        if (value != null && !value.isBlank() && !value.equalsIgnoreCase("null")) {
            field.setText(value.trim());
        }
    }

    @FXML
    public void handleContinue(ActionEvent event) {
        String firstName = txtFirstName.getText().trim();
        String lastName = txtLastName.getText().trim();
        String nationality = txtNationality.getText().trim();
        String passport = txtPassport.getText().trim();
        String email = txtEmail.getText() == null ? "" : txtEmail.getText().trim();

        if (firstName.isEmpty() || lastName.isEmpty() || nationality.isEmpty() || passport.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Validation Error", "Please fill in first name, last name, nationality and passport number.");
            return;
        }

        if (!email.isEmpty() && !email.matches("^[\\w.+-]+@[\\w-]+\\.[a-zA-Z]{2,}$")) {
            showAlert(Alert.AlertType.WARNING, "Invalid Email", "Please enter a valid email address, or leave it blank.");
            return;
        }

        String fatherName = textOrNull(txtFatherName);
        String sex = comboSex.getValue();
        String dateOfBirth = textOrNull(txtDateOfBirth);
        String placeOfBirth = textOrNull(txtPlaceOfBirth);
        String issuanceDate = textOrNull(txtIssuanceDate);
        String expiryDate = textOrNull(txtExpiryDate);
        String phone = textOrNull(txtPhone);

        // If this passenger already exists (e.g. they registered their own
        // login online before), reuse that record instead of trying to
        // create a second one with the same passport number - passport
        // numbers are unique, so that would just fail with a duplicate-key
        // error and confuse the employee.
        Passenger existing = passengerDAO.getPassengerByPassport(passport);
        if (existing != null) {
            Integer pendingId = SessionManager.getPendingPassengerId();
            boolean isSamePendingPassenger = pendingId != null && pendingId == existing.getPassengerId();

            // Apply whatever is currently in the form onto the existing record -
            // covers both "found an existing self-registered passenger" and
            // "employee went back and corrected something" in one path.
            existing.setFullName(firstName + " " + lastName);
            existing.setNationality(nationality);
            existing.setFatherName(fatherName);
            existing.setSex(sex);
            existing.setDateOfBirth(dateOfBirth);
            existing.setPlaceOfBirth(placeOfBirth);
            existing.setPassportIssuanceDate(issuanceDate);
            existing.setPassportExpiryDate(expiryDate);
            if (!email.isEmpty()) existing.setEmail(email);
            if (phone != null) existing.setPhone(phone);
            passengerDAO.updatePassenger(existing);

            if (!isSamePendingPassenger) {
                showAlert(Alert.AlertType.INFORMATION, "Existing Passenger Found",
                        "A passenger with this passport already exists (" + existing.getFullName() +
                        "). Continuing with their existing record.");
            }

            SessionManager.setPendingPassengerId(existing.getPassengerId());
            switchScene(event, "/airlinesystem/View/employee/BookFlight.fxml");
            return;
        }

        // Walk-in passenger with no login account. Passengers who want their
        // own login can create one via "Register" on the Login screen.
        String fullName = firstName + " " + lastName;
        Passenger newPassenger = new Passenger(0, null, fullName, nationality, passport, email.isEmpty() ? null : email);
        newPassenger.setFatherName(fatherName);
        newPassenger.setSex(sex);
        newPassenger.setDateOfBirth(dateOfBirth);
        newPassenger.setPlaceOfBirth(placeOfBirth);
        newPassenger.setPassportIssuanceDate(issuanceDate);
        newPassenger.setPassportExpiryDate(expiryDate);
        newPassenger.setPhone(phone);

        int passengerId = passengerDAO.createPassenger(newPassenger);

        if (passengerId <= 0) {
            showAlert(Alert.AlertType.ERROR, "Registration Error", "Failed to create passenger record.");
            return;
        }

        SessionManager.setPendingPassengerId(passengerId);
        switchScene(event, "/airlinesystem/View/employee/BookFlight.fxml");
    }

    private String textOrNull(TextField field) {
        String t = field.getText() == null ? "" : field.getText().trim();
        return t.isEmpty() ? null : t;
    }

    @FXML
    public void handleClear(ActionEvent event) {
        txtFirstName.clear();
        txtLastName.clear();
        txtFatherName.clear();
        txtNationality.clear();
        comboSex.setValue(null);
        txtDateOfBirth.clear();
        txtPlaceOfBirth.clear();
        txtPassport.clear();
        txtIssuanceDate.clear();
        txtExpiryDate.clear();
        txtEmail.clear();
        txtPhone.clear();
        ocrStatusLabel.setText("Optional - or just fill in the fields below by hand.");
        // A real reset, not just visual - otherwise the old passenger would
        // just reappear if the employee navigates forward and back again.
        SessionManager.clearPendingPassengerId();
    }

    @FXML
    public void handleBack(ActionEvent event) {
        SessionManager.clearPendingPassengerId();
        switchScene(event, "/airlinesystem/view/employee/EmployeeDashboard.fxml");
    }

    private void switchScene(ActionEvent event, String fxmlPath) {
        try {
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            airlinesystem.utils.SceneNavigator.switchScene(stage, fxmlPath);
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Could not load view: " + fxmlPath);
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