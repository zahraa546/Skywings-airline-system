package airlinesystem.dao;

import airlinesystem.config.DatabaseConnection;
import airlinesystemModels.Service;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ServiceDAO {

    public List<Service> getActiveServices() {
        List<Service> services = new ArrayList<>();
        String sql = "SELECT * FROM Service WHERE active = 1 ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                services.add(mapService(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return services;
    }

    
    public boolean addServicesToBooking(int bookingId, List<Service> selectedServices) {
        if (selectedServices == null || selectedServices.isEmpty()) return true;

        String sql = "INSERT INTO BookingService (booking_id, service_id, price_at_booking) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (Service s : selectedServices) {
                stmt.setInt(1, bookingId);
                stmt.setInt(2, s.getServiceId());
                stmt.setBigDecimal(3, s.getPrice());
                stmt.addBatch();
            }
            stmt.executeBatch();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }


    public List<Service> getServicesForBooking(int bookingId) {
        List<Service> services = new ArrayList<>();
        String sql = "SELECT s.service_id, s.name, s.description, bs.price_at_booking AS price, s.active " +
                     "FROM BookingService bs JOIN Service s ON bs.service_id = s.service_id " +
                     "WHERE bs.booking_id = ? ORDER BY s.name";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bookingId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                services.add(mapService(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return services;
    }

    
    public BigDecimal getServicesTotalForBooking(int bookingId) {
        BigDecimal total = BigDecimal.ZERO;
        for (Service s : getServicesForBooking(bookingId)) {
            total = total.add(s.getPrice());
        }
        return total;
    }

    private Service mapService(ResultSet rs) throws SQLException {
        return new Service(
            rs.getInt("service_id"),
            rs.getString("name"),
            rs.getString("description"),
            rs.getBigDecimal("price"),
            rs.getBoolean("active")
        );
    }
}