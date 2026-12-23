package airlinesystem.View.admin;

import airlinesystem.dao.BookingDAO;
import airlinesystem.dao.BookingDAO.PlaneRevenue;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;

public class AdminReportController {

    private static final int TOP_PLANES_IN_PIE = 5;

    @FXML private BarChart<String, Number> seatChart;
    @FXML private PieChart revenueChart;
    @FXML private Label totalRevenueLabel;
    @FXML private Label totalSeatsSoldLabel;
    @FXML private Label totalSeatsAvailableLabel;

    private final BookingDAO bookingDAO = new BookingDAO();

    @FXML
    public void initialize() {
        loadReport();
    }

    @FXML
    public void handleRefresh(ActionEvent event) {
        loadReport();
    }

    private void loadReport() {
        List<PlaneRevenue> data;
        try {
            data = bookingDAO.getRevenueByPlane();
        } catch (Exception e) {
            e.printStackTrace();
            data = Collections.emptyList();
        }
        if (data == null) {
            data = Collections.emptyList();
        }

        BigDecimal totalRevenue = BigDecimal.ZERO;
        int totalSold = 0;
        int totalAvailable = 0;

        // ---- Seat availability bar chart (sold vs available, per plane) ----
        seatChart.getData().clear();
        XYChart.Series<String, Number> soldSeries = new XYChart.Series<>();
        soldSeries.setName("Seats Sold");
        XYChart.Series<String, Number> availableSeries = new XYChart.Series<>();
        availableSeries.setName("Seats Available");

        for (PlaneRevenue pr : data) {
            String label = labelOf(pr);
            soldSeries.getData().add(new XYChart.Data<>(label, pr.getSeatsSold()));
            availableSeries.getData().add(new XYChart.Data<>(label, pr.getSeatsAvailable()));
            totalSold += pr.getSeatsSold();
            totalAvailable += pr.getSeatsAvailable();
            totalRevenue = totalRevenue.add(pr.getRevenue());
        }
        seatChart.getData().addAll(soldSeries, availableSeries);

        // ---- Revenue pie chart (top planes + "Other") ----
        revenueChart.setData(FXCollections.observableArrayList());

        List<PlaneRevenue> earning = data.stream()
                .filter(pr -> pr.getRevenue().compareTo(BigDecimal.ZERO) > 0)
                .sorted((a, b) -> b.getRevenue().compareTo(a.getRevenue()))
                .toList();

        BigDecimal other = BigDecimal.ZERO;
        for (int i = 0; i < earning.size(); i++) {
            PlaneRevenue pr = earning.get(i);
            if (i < TOP_PLANES_IN_PIE) {
                revenueChart.getData().add(
                        new PieChart.Data(labelOf(pr), pr.getRevenue().doubleValue()));
            } else {
                other = other.add(pr.getRevenue());
            }
        }
        if (other.compareTo(BigDecimal.ZERO) > 0) {
            revenueChart.getData().add(new PieChart.Data("Other", other.doubleValue()));
        }

        // Hover tooltips: amount + percentage
        final double total = totalRevenue.doubleValue();
        for (PieChart.Data d : revenueChart.getData()) {
            double pct = total > 0 ? d.getPieValue() / total * 100 : 0;
            Tooltip.install(d.getNode(),
                    new Tooltip(String.format("%s%n$%,.2f (%.1f%%)", d.getName(), d.getPieValue(), pct)));
        }

        // ---- Summary labels ----
        totalRevenueLabel.setText("$" + totalRevenue.setScale(2, RoundingMode.HALF_UP));
        totalSeatsSoldLabel.setText(String.valueOf(totalSold));
        totalSeatsAvailableLabel.setText(String.valueOf(totalAvailable));
    }

    private String labelOf(PlaneRevenue pr) {
        return pr.getType() + " (#" + pr.getPlaneId() + ")";
    }

    @FXML
    public void handleBack(ActionEvent event) {
        Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        airlinesystem.utils.SceneNavigator.switchScene(stage, "/airlinesystem/View/admin/AdminDashboard.fxml");
    }
}