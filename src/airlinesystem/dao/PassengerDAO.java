package airlinesystem.dao;
import airlinesystemModels.Passenger;          // Points to your models package
import airlinesystem.config.DatabaseConnection; // Points to your database config
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PassengerDAO {

    private static final String INSERT_SQL =
        "INSERT INTO Passenger (user_id, full_name, nationality, passport_number, email, " +
        "father_name, sex, date_of_birth, place_of_birth, passport_issuance_date, passport_expiry_date, phone) " +
        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_SQL =
        "UPDATE Passenger SET full_name = ?, nationality = ?, passport_number = ?, email = ?, " +
        "father_name = ?, sex = ?, date_of_birth = ?, place_of_birth = ?, passport_issuance_date = ?, " +
        "passport_expiry_date = ?, phone = ? WHERE passenger_id = ?";

    // Register passenger details
    public boolean registerPassenger(Passenger passenger) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(INSERT_SQL)) {

            bindInsertParams(stmt, passenger);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Get passenger details by passenger_id
    public Passenger getPassenger(int passengerId) {
        String sql = "SELECT * FROM Passenger WHERE passenger_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, passengerId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapPassenger(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    // Update passenger info
    public boolean updatePassenger(Passenger passenger) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(UPDATE_SQL)) {

            stmt.setString(1, passenger.getFullName());
            stmt.setString(2, passenger.getNationality());
            stmt.setString(3, passenger.getPassportNumber());
            stmt.setString(4, passenger.getEmail());
            stmt.setString(5, passenger.getFatherName());
            stmt.setString(6, passenger.getSex());
            stmt.setString(7, passenger.getDateOfBirth());
            stmt.setString(8, passenger.getPlaceOfBirth());
            stmt.setString(9, passenger.getPassportIssuanceDate());
            stmt.setString(10, passenger.getPassportExpiryDate());
            stmt.setString(11, passenger.getPhone());
            stmt.setInt(12, passenger.getPassengerId());

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Get all passengers
    public List<Passenger> getAllPassengers() {
        List<Passenger> passengers = new ArrayList<>();
        String sql = "SELECT * FROM Passenger";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                passengers.add(mapPassenger(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return passengers;
    }

    // Add this method to PassengerDAO.java
    public int createPassenger(Passenger passenger) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {

            bindInsertParams(stmt, passenger);

            int affectedRows = stmt.executeUpdate();
            if (affectedRows > 0) {
                ResultSet generatedKeys = stmt.getGeneratedKeys();
                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1); // Returns generated passenger_id
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return -1;
    }

    private void bindInsertParams(PreparedStatement stmt, Passenger passenger) throws SQLException {
        setNullableUserId(stmt, 1, passenger.getUserId());
        stmt.setString(2, passenger.getFullName());
        stmt.setString(3, passenger.getNationality());
        stmt.setString(4, passenger.getPassportNumber());
        stmt.setString(5, passenger.getEmail());
        stmt.setString(6, passenger.getFatherName());
        stmt.setString(7, passenger.getSex());
        stmt.setString(8, passenger.getDateOfBirth());
        stmt.setString(9, passenger.getPlaceOfBirth());
        stmt.setString(10, passenger.getPassportIssuanceDate());
        stmt.setString(11, passenger.getPassportExpiryDate());
        stmt.setString(12, passenger.getPhone());
    }

    // Look up a passenger by the linked user account, used by the passenger dashboard after login.
    public Passenger getPassengerByUserId(int userId) {
        String sql = "SELECT * FROM Passenger WHERE user_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return mapPassenger(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    // Look up an already-registered passenger by passport number, so New
    // Booking can reuse their existing record (e.g. they self-registered
    // online already) instead of trying to create a duplicate.
    public Passenger getPassengerByPassport(String passportNumber) {
        if (passportNumber == null || passportNumber.isBlank()) return null;
        String sql = "SELECT * FROM Passenger WHERE passport_number = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, passportNumber.trim());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return mapPassenger(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    // Loose search by name or passport number - a general-purpose lookup
    // usable by any future feature that needs to find a passenger record.
    public List<Passenger> searchPassengers(String query) {
        List<Passenger> results = new ArrayList<>();
        if (query == null || query.isBlank()) return results;
        String sql = "SELECT * FROM Passenger WHERE full_name LIKE ? OR passport_number LIKE ? LIMIT 5";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            String like = "%" + query.trim() + "%";
            stmt.setString(1, like);
            stmt.setString(2, like);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                results.add(mapPassenger(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return results;
    }

    private void setNullableUserId(PreparedStatement stmt, int index, Integer userId) throws SQLException {
        if (userId == null) {
            stmt.setNull(index, Types.INTEGER);
        } else {
            stmt.setInt(index, userId);
        }
    }

    private Passenger mapPassenger(ResultSet rs) throws SQLException {
        int rawUserId = rs.getInt("user_id");
        Integer userId = rs.wasNull() ? null : rawUserId;

        Passenger p = new Passenger(
            rs.getInt("passenger_id"),
            userId,
            rs.getString("full_name"),
            rs.getString("nationality"),
            rs.getString("passport_number"),
            safeGetString(rs, "email")
        );
        p.setFatherName(safeGetString(rs, "father_name"));
        p.setSex(safeGetString(rs, "sex"));
        p.setDateOfBirth(safeGetString(rs, "date_of_birth"));
        p.setPlaceOfBirth(safeGetString(rs, "place_of_birth"));
        p.setPassportIssuanceDate(safeGetString(rs, "passport_issuance_date"));
        p.setPassportExpiryDate(safeGetString(rs, "passport_expiry_date"));
        p.setPhone(safeGetString(rs, "phone"));
        return p;
    }

    /** Reads a column if it exists, or returns null if it doesn't yet (e.g. migration_v4.sql not applied). */
    private String safeGetString(ResultSet rs, String column) {
        try {
            return rs.getString(column);
        } catch (SQLException ignored) {
            return null;
        }
    }
}