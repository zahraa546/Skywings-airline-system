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

import airlinesystem.dao.PlaneDAO;
import airlinesystemModels.Plane;

import java.util.List;

public class ManagePlanesController {

    @FXML private TableView<Plane> planeTable;
    @FXML private TableColumn<Plane, Integer> colId;
    @FXML private TableColumn<Plane, String> colType;
    @FXML private TableColumn<Plane, Integer> colCapacity;

    @FXML private TextField txtType;
    @FXML private TextField txtCapacity;

    private final PlaneDAO planeDAO = new PlaneDAO();

    @FXML
    public void initialize() {
        // Modern resize policy (no deprecation warnings)
        planeTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // Map columns to model getters (getPlaneId, getType, getCapacity)
        colId.setCellValueFactory(new PropertyValueFactory<>("planeId"));
        colType.setCellValueFactory(new PropertyValueFactory<>("type"));
        colCapacity.setCellValueFactory(new PropertyValueFactory<>("capacity"));

        // Selection Listener: update inputs or clear safely
        planeTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            if (newSel != null) {
                txtType.setText(newSel.getType() != null ? newSel.getType() : "");
                txtCapacity.setText(String.valueOf(newSel.getCapacity()));
            } else {
                clearInputFields();
            }
        });

        loadPlanes();
    }

    private void loadPlanes() {
        List<Plane> list = planeDAO.getPlanes();
        ObservableList<Plane> observableList = FXCollections.observableArrayList(list);
        planeTable.setItems(observableList);
    }

    @FXML
    public void handleAdd(ActionEvent event) {
        String type = txtType.getText().trim();
        String capacityStr = txtCapacity.getText().trim();

        if (type.isEmpty() || capacityStr.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Validation Error", "Please fill in all fields.");
            return;
        }

        try {
            int capacity = Integer.parseInt(capacityStr);
            Plane plane = new Plane(0, type, capacity);

            if (planeDAO.addPlane(plane)) {
                loadPlanes();
                handleClear(null);
                showAlert(Alert.AlertType.INFORMATION, "Success", "Plane added successfully!");
            } else {
                showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to add plane. Check output logs.");
            }
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Validation Error", "Capacity must be a valid integer number.");
        }
    }

    @FXML
    public void handleUpdate(ActionEvent event) {
        Plane selected = planeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select a plane from the table to edit.");
            return;
        }

        String type = txtType.getText().trim();
        String capacityStr = txtCapacity.getText().trim();

        if (type.isEmpty() || capacityStr.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Validation Error", "Fields cannot be empty.");
            return;
        }

        try {
            int capacity = Integer.parseInt(capacityStr);
            selected.setType(type);
            selected.setCapacity(capacity);

            if (planeDAO.updatePlane(selected)) {
                loadPlanes();
                handleClear(null);
                showAlert(Alert.AlertType.INFORMATION, "Success", "Plane updated successfully.");
            } else {
                showAlert(Alert.AlertType.ERROR, "Database Error", "Failed to update plane.");
            }
        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.WARNING, "Validation Error", "Capacity must be a valid integer number.");
        }
    }

    @FXML
    public void handleDelete(ActionEvent event) {
        Plane selected = planeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Selection Required", "Please select a plane to delete.");
            return;
        }

        if (planeDAO.deletePlane(selected.getPlaneId())) {
            loadPlanes();
            handleClear(null);
            showAlert(Alert.AlertType.INFORMATION, "Success", "Plane deleted successfully.");
        } else {
            showAlert(Alert.AlertType.ERROR, "Database Error", "Cannot delete plane. It may be assigned to an existing flight.");
        }
    }

    @FXML
    public void handleClear(ActionEvent event) {
        planeTable.getSelectionModel().clearSelection();
        clearInputFields();
    }

    private void clearInputFields() {
        txtType.clear();
        txtCapacity.clear();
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
