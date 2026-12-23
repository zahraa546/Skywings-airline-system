package airlinesystem.dao;

import airlinesystemModels.Plane;          // Points to your models package
import airlinesystem.config.DatabaseConnection; // Points to your database config
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PlaneDAO {

    // Add plane
    public boolean addPlane(Plane plane) {
        String sql = "INSERT INTO Plane (type, capacity) VALUES (?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, plane.getType());
            stmt.setInt(2, plane.getCapacity());

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Update plane
    public boolean updatePlane(Plane plane) {
        String sql = "UPDATE Plane SET type = ?, capacity = ? WHERE plane_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, plane.getType());
            stmt.setInt(2, plane.getCapacity());
            stmt.setInt(3, plane.getPlaneId());

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Delete plane
    public boolean deletePlane(int planeId) {
        String sql = "DELETE FROM Plane WHERE plane_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, planeId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Get all planes
    public List<Plane> getPlanes() {
        List<Plane> planes = new ArrayList<>();
        String sql = "SELECT * FROM Plane";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                planes.add(new Plane(
                    rs.getInt("plane_id"),
                    rs.getString("type"),
                    rs.getInt("capacity")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return planes;
    }

    // Get single plane by ID (Resolves error in SeatMapController)
    public Plane getPlaneById(int planeId) {
        String sql = "SELECT * FROM Plane WHERE plane_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, planeId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return new Plane(
                    rs.getInt("plane_id"),
                    rs.getString("type"),
                    rs.getInt("capacity")
                );
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
}