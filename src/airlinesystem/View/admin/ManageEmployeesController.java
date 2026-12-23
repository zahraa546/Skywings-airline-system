package airlinesystem.View.admin;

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

import airlinesystem.dao.EmployeeDAO;
import airlinesystemModels.Employee;

import java.util.List;

public class ManageEmployeesController {

    @FXML private TableView<Employee> employeeTable;
    @FXML private TableColumn<Employee, Integer> colId;
    @FXML private TableColumn<Employee, String> colName;
    @FXML private TableColumn<Employee, String> colUsername;
    @FXML private TableColumn<Employee, String> colLastLogin;

    @FXML private TextField txtFirstName;
    @FXML private TextField txtLastName;
    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;

    private final EmployeeDAO employeeDAO = new EmployeeDAO();

    @FXML
    public void initialize() {
        // Modern resizing without deprecation warnings
        employeeTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // Bind columns to model fields
        colId.setCellValueFactory(new PropertyValueFactory<>("employeeId"));
        
        // Combine First Name and Last Name dynamically for the "Name" column
        colName.setCellValueFactory(cellData -> 
            new SimpleStringProperty(cellData.getValue().getFirstName() + " " + cellData.getValue().getLastName()));

        // Bind username (or map from associated User entity depending on your model design)
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username")); 

        // Bind last login (shows "Never" if the account has never signed in)
        colLastLogin.setCellValueFactory(cellData -> {
            java.sql.Timestamp ts = cellData.getValue().getLastLogin();
            return new SimpleStringProperty(ts == null ? "Never" :
                    new java.text.SimpleDateFormat("MMM d, yyyy  hh:mm a").format(ts));
        });

        // Bind table row selection listener to populate input fields
        employeeTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                txtFirstName.setText(newSel.getFirstName());
                txtLastName.setText(newSel.getLastName());
                txtUsername.setText(newSel.getUsername());
                txtPassword.setText(""); // blank = keep current password
                txtPassword.setPromptText("Leave empty to keep current password");
            }
        });

        loadEmployees();
    }

    private void loadEmployees() {
        List<Employee> list = employeeDAO.getEmployees();
        ObservableList<Employee> observableList = FXCollections.observableArrayList(list);
        employeeTable.setItems(observableList);
    }

    @FXML
    
public void handleAdd(ActionEvent event) {
    String firstName = txtFirstName.getText().trim();
    String lastName = txtLastName.getText().trim();
    String username = txtUsername.getText().trim();
    String password = txtPassword.getText().trim();

    if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty() || password.isEmpty()) {
        showAlert(Alert.AlertType.WARNING, "Validation Error", "Please fill in all fields (First Name, Last Name, Username, and Password).");
        return;
    }

    // Call updated DAO method
    if (employeeDAO.addEmployee(firstName, lastName, username, password)) {
        loadEmployees();
        handleClear(null);
        showAlert(Alert.AlertType.INFORMATION, "Success", "Employee added successfully!");
    } else {
        showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to add employee. Check NetBeans output window for SQL exception details.");
    }
}


    @FXML
    public void handleUpdate(ActionEvent event) {
        Employee selected = employeeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select an employee from the table to edit.");
            return;
        }

        String firstName = txtFirstName.getText().trim();
        String lastName = txtLastName.getText().trim();
        String username = txtUsername.getText().trim();
        String password = txtPassword.getText().trim(); // empty = don't change

        if (firstName.isEmpty() || lastName.isEmpty() || username.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Validation Error", "First name, last name and username cannot be empty.");
            return;
        }

        selected.setFirstName(firstName);
        selected.setLastName(lastName);

        String result = employeeDAO.updateEmployee(selected, username, password);
        if ("OK".equals(result)) {
            loadEmployees();
            handleClear(null);
            showAlert(Alert.AlertType.INFORMATION, "Success", "Employee updated successfully.");
        } else if ("DUPLICATE".equals(result)) {
            showAlert(Alert.AlertType.ERROR, "Username Taken", "That username is already used by another account.");
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to update employee.");
        }
    }

    @FXML
    public void handleDelete(ActionEvent event) {
        Employee selected = employeeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select an employee to delete.");
            return;
        }

        if (employeeDAO.deleteEmployee(selected.getEmployeeId())) {
            loadEmployees();
            handleClear(null);
            showAlert(Alert.AlertType.INFORMATION, "Success", "Employee deleted successfully.");
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to delete employee.");
        }
    }

    @FXML
   
public void handleClear(ActionEvent event) {
    // 1. Unselect row first so listener doesn't re-trigger
    employeeTable.getSelectionModel().clearSelection();

    // 2. Clear input fields
    txtFirstName.setText("");
    txtLastName.setText("");
    txtUsername.setText("");
    txtPassword.setText("");
    txtPassword.setPromptText("Enter password");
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