package airlinesystem.dao;

import airlinesystemModels.Flight;          // Points to your models package
import airlinesystem.config.DatabaseConnection; // Points to your database config
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class FlightDAO {

    // Fetch all flights for the management table
    public List<Flight> getFlights() {
        autoUpdateFlightStatuses();
        List<Flight> flights = new ArrayList<>();
        String sql = "SELECT * FROM Flight";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                flights.add(mapFlight(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return flights;
    }

    // Add scheduled flight
    public boolean addFlight(Flight flight) {
        String sql = "INSERT INTO Flight (plane_id, status, departure, destination, flight_date, flight_time, price, price_business, price_first, duration_minutes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, flight.getPlaneId());
            stmt.setString(2, flight.getStatus());
            stmt.setString(3, flight.getDeparture());
            stmt.setString(4, flight.getDestination());
            stmt.setDate(5, flight.getFlightDate());
            stmt.setTime(6, flight.getFlightTime());
            stmt.setDouble(7, flight.getPrice());
            stmt.setDouble(8, flight.getPriceBusiness());
            stmt.setDouble(9, flight.getPriceFirst());
            stmt.setInt(10, flight.getDurationMinutes());

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Update flight information
    public boolean updateFlight(Flight flight) {
        String sql = "UPDATE Flight SET plane_id = ?, status = ?, departure = ?, destination = ?, flight_date = ?, flight_time = ?, price = ?, price_business = ?, price_first = ?, duration_minutes = ? WHERE flight_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, flight.getPlaneId());
            stmt.setString(2, flight.getStatus());
            stmt.setString(3, flight.getDeparture());
            stmt.setString(4, flight.getDestination());
            stmt.setDate(5, flight.getFlightDate());
            stmt.setTime(6, flight.getFlightTime());
            stmt.setDouble(7, flight.getPrice());
            stmt.setDouble(8, flight.getPriceBusiness());
            stmt.setDouble(9, flight.getPriceFirst());
            stmt.setInt(10, flight.getDurationMinutes());
            stmt.setInt(11, flight.getFlightId());

            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Delete flight
    public boolean deleteFlight(int flightId) {
        String sql = "DELETE FROM Flight WHERE flight_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, flightId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Search flights by departure and destination
    public List<Flight> searchFlights(String departure, String destination) {
        autoUpdateFlightStatuses();
        List<Flight> flights = new ArrayList<>();
        String sql = "SELECT * FROM Flight WHERE departure LIKE ? AND destination LIKE ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, "%" + departure + "%");
            stmt.setString(2, "%" + destination + "%");
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                flights.add(mapFlight(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return flights;
    }

    // Get active/scheduled flights
    public List<Flight> getAvailableFlights() {
        autoUpdateFlightStatuses();
        List<Flight> flights = new ArrayList<>();
        String sql = "SELECT * FROM Flight WHERE status != 'CANCELLED' AND flight_date >= CURRENT_DATE()";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                flights.add(mapFlight(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return flights;
    }

    /**
     * Automatically moves flights forward through their status lifecycle
     * based on the current time, so nobody has to remember to update this
     * by hand:
     *   SCHEDULED  -> DEPARTED   once departure time has passed
     *   DEPARTED   -> COMPLETED  once departure + duration has passed
     *   (also promotes straight SCHEDULED -> COMPLETED if enough time has
     *    passed that both thresholds were crossed, e.g. the app wasn't
     *    opened in between)
     *
     * DELAYED and CANCELLED are never touched automatically - those are
     * manual decisions an admin makes, and a delayed flight's real new
     * departure time isn't tracked, so we can't safely guess when it
     * actually leaves.
     *
     * Cheap enough to just run before every flight read (a couple of bulk
     * UPDATE statements) rather than requiring a background scheduler.
     */
public void autoUpdateFlightStatuses() {
    // 1. Mark flights as DEPARTED
    String toDeparted = 
        "UPDATE Flight SET status = 'DEPARTED' " +
        "WHERE status = 'SCHEDULED' " +
        "AND TIMESTAMP(flight_date, flight_time) <= NOW() " +
        "AND TIMESTAMP(flight_date, flight_time) + INTERVAL duration_minutes MINUTE > NOW()";

    // 2. Mark flights as COMPLETED
    String toCompleted = 
        "UPDATE Flight SET status = 'COMPLETED' " +
        "WHERE status IN ('SCHEDULED', 'DEPARTED') " +
        "AND TIMESTAMP(flight_date, flight_time) + INTERVAL duration_minutes MINUTE <= NOW()";

    // 3. THIS WAS MISSING: Sync the booking status with the flight status!
    String syncBookings = 
        "UPDATE Booking b JOIN Flight f ON b.flight_id = f.flight_id " +
        "SET b.status = f.status " +
        "WHERE f.status IN ('DEPARTED', 'COMPLETED') AND b.status != 'CANCELLED'";

    try (Connection conn = DatabaseConnection.getConnection();
         Statement stmt = conn.createStatement()) {

        stmt.executeUpdate(toDeparted);
        stmt.executeUpdate(toCompleted);
        stmt.executeUpdate(syncBookings); // <--- Updates the dashboard table!

    } catch (SQLException e) {
        e.printStackTrace();
    }
}

    private Flight mapFlight(ResultSet rs) throws SQLException {
        double priceBusiness = 0;
        double priceFirst = 0;
        try {
            priceBusiness = rs.getDouble("price_business");
            priceFirst = rs.getDouble("price_first");
        } catch (SQLException ignored) {
            // price_business/price_first not present yet (migration_v2.sql not applied).
        }
        int durationMinutes = 120;
        try {
            int d = rs.getInt("duration_minutes");
            if (d > 0) durationMinutes = d;
        } catch (SQLException ignored) {
            // duration_minutes not present yet (migration_v5.sql not applied).
        }
        return new Flight(
            rs.getInt("flight_id"),
            rs.getInt("plane_id"),
            rs.getString("status"),
            rs.getString("departure"),
            rs.getString("destination"),
            rs.getDate("flight_date"),
            rs.getTime("flight_time"),
            rs.getDouble("price"),
            priceBusiness,
            priceFirst,
            durationMinutes
        );
    }
}