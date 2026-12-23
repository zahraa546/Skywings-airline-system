package airlinesystem.dao;

import airlinesystemModels.Booking;
import airlinesystem.config.DatabaseConnection;
import java.math.BigDecimal;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BookingDAO {

    // Keeps every booking listing (admin, employee, passenger) showing a
    // fresh flight status - this used to only happen if Manage Flights or
    // Find a Flight had been opened first, since only FlightDAO's own
    // methods ran the auto-update.
    private final FlightDAO flightDAO = new FlightDAO();

    // Set by createBooking()/cancelBooking() when something fails, so the UI
    // can show the *real* database error instead of a generic message.
    private String lastError;

    public String getLastError() {
        return lastError;
    }

    // Create a new booking. Returns the generated booking_id, or -1 on failure.
    public int createBooking(Booking booking) {
        lastError = null;
        String sql = "INSERT INTO Booking (passenger_id, employee_id, flight_id, status, seat_number, seat_class, price_paid) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, booking.getPassengerId());

            if (booking.getEmployeeId() != null) {
                stmt.setInt(2, booking.getEmployeeId());
            } else {
                stmt.setNull(2, Types.INTEGER);
            }

            stmt.setInt(3, booking.getFlightId());
            stmt.setString(4, booking.getStatus());
            stmt.setString(5, booking.getSeatNumber());
            stmt.setString(6, booking.getSeatClass() == null ? "ECONOMY" : booking.getSeatClass());
            stmt.setBigDecimal(7, booking.getPricePaid() == null ? BigDecimal.ZERO : booking.getPricePaid());

            int affected = stmt.executeUpdate();
            if (affected > 0) {
                ResultSet keys = stmt.getGeneratedKeys();
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        } catch (SQLException e) {
            lastError = e.getMessage();
            e.printStackTrace();
        }
        return -1;
    }

    // Cancel booking by setting status
    public boolean cancelBooking(int bookingId) {
        String sql = "UPDATE Booking SET status = 'CANCELLED' WHERE booking_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, bookingId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Get all bookings (Alias method required by EmployeeBookingsController)
    public List<Booking> getAllBookings() {
        return getBookings();
    }

    // Get all bookings
    public List<Booking> getBookings() {
        List<Booking> bookings = new ArrayList<>();
        String sql = "SELECT * FROM Booking";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                bookings.add(mapBooking(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bookings;
    }

    /**
     * Same data as getBookings(), but joined against Passenger / Employee+User / Flight
     * so the UI can show real names and routes instead of raw foreign-key IDs.
     * Used by the Admin dashboard's reservation table.
     */
    public List<Booking> getBookingsWithDetails() {
        return getBookingsWithDetailsFiltered(null, null);
    }

    /**
     * Same as getBookingsWithDetails(), but narrowed down by an optional
     * status ("ALL" or null/blank means no status filter) and an optional
     * free-text search matched against the passenger's name or the flight's
     * departure/destination. Used by the Admin Dashboard's filter bar so
     * the whole booking history doesn't have to be scanned by eye as it
     * grows - narrow it down at the database instead.
     */
    public List<Booking> getBookingsWithDetailsFiltered(String status, String searchText) {
        flightDAO.autoUpdateFlightStatuses();
        List<Booking> bookings = new ArrayList<>();

        StringBuilder sql = new StringBuilder(
            "SELECT b.*, " +
            "       p.full_name AS passenger_name, " +
            "       CONCAT(e.first_name, ' ', e.last_name) AS employee_name, " +
            "       f.departure, f.destination, f.flight_date, f.flight_time, f.duration_minutes " +
            "FROM Booking b " +
            "JOIN Passenger p ON b.passenger_id = p.passenger_id " +
            "LEFT JOIN Employee e ON b.employee_id = e.employee_id " +
            "JOIN Flight f ON b.flight_id = f.flight_id " +
            "WHERE 1=1 "
        );
        List<String> params = new ArrayList<>();

        if (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) {
            sql.append("AND b.status = ? ");
            params.add(status);
        }
        if (searchText != null && !searchText.isBlank()) {
            sql.append("AND (p.full_name LIKE ? OR f.departure LIKE ? OR f.destination LIKE ?) ");
            String like = "%" + searchText.trim() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append("ORDER BY b.booking_date DESC");

        SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                stmt.setString(i + 1, params.get(i));
            }

            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                Booking b = mapBooking(rs);
                b.setPassengerName(rs.getString("passenger_name"));
                String employeeName = rs.getString("employee_name");
                b.setEmployeeName(employeeName == null ? "Self-service" : employeeName);
                b.setFlightRoute(rs.getString("departure") + " -> " + rs.getString("destination"));

                Date flightDate = rs.getDate("flight_date");
                Time flightTime = rs.getTime("flight_time");
                String dateStr = flightDate == null ? "" : flightDate.toString();
                String timeStr = flightTime == null ? "" : timeFmt.format(flightTime);
                b.setFlightDateTime((dateStr + "  " + timeStr).trim());
                b.setFlightArrivalDateTime(formatArrival(flightDate, flightTime, safeDurationMinutes(rs), timeFmt));

                bookings.add(b);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bookings;
    }

    // Get bookings associated with a specific passenger
    public List<Booking> getPassengerBookings(int passengerId) {
        List<Booking> bookings = new ArrayList<>();
        String sql = "SELECT * FROM Booking WHERE passenger_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, passengerId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                bookings.add(mapBooking(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bookings;
    }

    /**
     * Same as getPassengerBookings(), but with flight route/date/time filled in so the
     * passenger dashboard can show a readable "My Bookings" list without extra lookups.
     */
    public List<Booking> getPassengerBookingsWithDetails(int passengerId) {
        flightDAO.autoUpdateFlightStatuses();
        List<Booking> bookings = new ArrayList<>();
        String sql =
            "SELECT b.*, f.departure, f.destination, f.flight_date, f.flight_time, f.duration_minutes " +
            "FROM Booking b " +
            "JOIN Flight f ON b.flight_id = f.flight_id " +
            "WHERE b.passenger_id = ? " +
            "ORDER BY b.booking_date DESC";

        SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, passengerId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                Booking b = mapBooking(rs);
                b.setFlightRoute(rs.getString("departure") + " -> " + rs.getString("destination"));
                Date flightDate = rs.getDate("flight_date");
                Time flightTime = rs.getTime("flight_time");
                String dateStr = flightDate == null ? "" : flightDate.toString();
                String timeStr = flightTime == null ? "" : timeFmt.format(flightTime);
                b.setFlightDateTime((dateStr + "  " + timeStr).trim());
                b.setFlightArrivalDateTime(formatArrival(flightDate, flightTime, safeDurationMinutes(rs), timeFmt));
                bookings.add(b);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bookings;
    }

    // Retrieve active booked seat numbers for a flight (Required by SeatMapController)
    public List<String> getBookedSeatsForFlight(int flightId) {
        List<String> bookedSeats = new ArrayList<>();
        String sql = "SELECT seat_number FROM Booking WHERE flight_id = ? AND status != 'CANCELLED'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, flightId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                bookedSeats.add(rs.getString("seat_number"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bookedSeats;
    }

    // Check if a seat is available on a specific flight
    public boolean checkSeatAvailability(int flightId, String seatNumber) {
        String sql = "SELECT COUNT(*) FROM Booking WHERE flight_id = ? AND seat_number = ? AND status != 'CANCELLED'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, flightId);
            stmt.setString(2, seatNumber);

            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) == 0; // True if seat is NOT taken
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /**
     * Finds this passenger's existing active (non-cancelled) booking on this
     * flight, if any - used to stop an employee from accidentally creating a
     * second booking for someone who's already booked on that same flight.
     * Returns null if they have no active booking on it.
     */
    public Booking getActiveBookingForPassengerAndFlight(int passengerId, int flightId) {
        String sql = "SELECT * FROM Booking WHERE passenger_id = ? AND flight_id = ? AND status != 'CANCELLED' LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, passengerId);
            stmt.setInt(2, flightId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return mapBooking(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** One of a passenger's active bookings, reduced to just what's needed for travel-time conflict checking. */
    public static final class BookingWindow {
        public int bookingId;
        public int flightId;
        public String route;
        public String status;
        public LocalDateTime start;
        public LocalDateTime end;
    }

    /** Every active (non-cancelled) booking this passenger has, with each flight's real time window (departure -> departure + duration). */
    public List<BookingWindow> getActiveBookingWindowsForPassenger(int passengerId) {
        List<BookingWindow> result = new ArrayList<>();
        String sql =
            "SELECT b.booking_id, b.flight_id, b.status, f.departure, f.destination, " +
            "f.flight_date, f.flight_time, f.duration_minutes " +
            "FROM Booking b JOIN Flight f ON b.flight_id = f.flight_id " +
            "WHERE b.passenger_id = ? AND b.status != 'CANCELLED'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, passengerId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                BookingWindow w = new BookingWindow();
                w.bookingId = rs.getInt("booking_id");
                w.flightId = rs.getInt("flight_id");
                w.status = rs.getString("status");
                w.route = rs.getString("departure") + " -> " + rs.getString("destination");

                java.sql.Date d = rs.getDate("flight_date");
                java.sql.Time t = rs.getTime("flight_time");
                int durationMinutes = 120;
                try {
                    int dm = rs.getInt("duration_minutes");
                    if (dm > 0) durationMinutes = dm;
                } catch (SQLException ignored) {
                    // duration_minutes not present yet (migration_v5.sql not applied) - fall back to 2h default.
                }

                if (d != null && t != null) {
                    w.start = LocalDateTime.of(d.toLocalDate(), t.toLocalTime());
                    w.end = w.start.plusMinutes(durationMinutes);
                    result.add(w);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    /**
     * Finds a travel-time conflict: another active booking (on a different
     * flight) whose time window overlaps the given one. Returns null if
     * there's no conflict - back-to-back or well-separated flights are fine,
     * only overlapping ones are blocked.
     */
    public BookingWindow findTimeConflict(int passengerId, int excludeFlightId, LocalDateTime newStart, LocalDateTime newEnd) {
        if (newStart == null || newEnd == null) return null;
        for (BookingWindow w : getActiveBookingWindowsForPassenger(passengerId)) {
            if (w.flightId == excludeFlightId) continue; // same-flight case is handled separately
            if (w.start.isBefore(newEnd) && newStart.isBefore(w.end)) {
                return w; // overlap
            }
        }
        return null;
    }

    /**
     * Revenue + seat stats per plane, for the Admin BI report:
     * total seats sold, and total revenue earned (sum of price_paid on non-cancelled bookings).
     */
    public List<PlaneRevenue> getRevenueByPlane() {
        List<PlaneRevenue> results = new ArrayList<>();
        String sql =
            "SELECT pl.plane_id, pl.type, pl.capacity, " +
            "       COUNT(b.booking_id) AS seats_sold, " +
            "       COALESCE(SUM(b.price_paid), 0) AS revenue " +
            "FROM Plane pl " +
            "LEFT JOIN Flight f ON f.plane_id = pl.plane_id " +
            "LEFT JOIN Booking b ON b.flight_id = f.flight_id AND b.status != 'CANCELLED' " +
            "GROUP BY pl.plane_id, pl.type, pl.capacity " +
            "ORDER BY revenue DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                results.add(new PlaneRevenue(
                    rs.getInt("plane_id"),
                    rs.getString("type"),
                    rs.getInt("capacity"),
                    rs.getInt("seats_sold"),
                    rs.getBigDecimal("revenue")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return results;
    }

    private Booking mapBooking(ResultSet rs) throws SQLException {
        Integer empId = rs.getInt("employee_id");
        if (rs.wasNull()) empId = null;

        String seatClass = "ECONOMY";
        BigDecimal pricePaid = BigDecimal.ZERO;
        try {
            seatClass = rs.getString("seat_class");
            if (seatClass == null) seatClass = "ECONOMY";
        } catch (SQLException ignored) {
            // seat_class column not present yet (migration_v2.sql not applied) - default to ECONOMY.
        }
        try {
            BigDecimal p = rs.getBigDecimal("price_paid");
            if (p != null) pricePaid = p;
        } catch (SQLException ignored) {
            // price_paid column not present yet (migration_v2.sql not applied) - default to 0.
        }

        return new Booking(
            rs.getInt("booking_id"),
            rs.getInt("passenger_id"),
            empId,
            rs.getInt("flight_id"),
            rs.getString("status"),
            rs.getString("seat_number"),
            seatClass,
            pricePaid,
            rs.getTimestamp("booking_date")
        );
    }

    public List<Booking> getBookingsByEmployee(int employeeId) {
        List<Booking> bookings = new ArrayList<>();
        String sql = "SELECT * FROM Booking WHERE employee_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, employeeId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                bookings.add(mapBooking(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bookings;
    }

    /**
     * Same data as getBookingsByEmployee(), but with the flight route/date/time
     * filled in (via a JOIN) so "My Bookings" can show which flight and which
     * class in one pass, without a separate query per row.
     */
    public List<Booking> getBookingsByEmployeeWithDetails(int employeeId) {
        flightDAO.autoUpdateFlightStatuses();
        List<Booking> bookings = new ArrayList<>();
        String sql =
            "SELECT b.*, f.departure, f.destination, f.flight_date, f.flight_time, f.duration_minutes " +
            "FROM Booking b " +
            "JOIN Flight f ON b.flight_id = f.flight_id " +
            "WHERE b.employee_id = ? " +
            "ORDER BY b.booking_date DESC";

        SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, employeeId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                Booking b = mapBooking(rs);
                b.setFlightRoute(rs.getString("departure") + " -> " + rs.getString("destination"));
                Date flightDate = rs.getDate("flight_date");
                Time flightTime = rs.getTime("flight_time");
                String dateStr = flightDate == null ? "" : flightDate.toString();
                String timeStr = flightTime == null ? "" : timeFmt.format(flightTime);
                b.setFlightDateTime((dateStr + "  " + timeStr).trim());
                b.setFlightArrivalDateTime(formatArrival(flightDate, flightTime, safeDurationMinutes(rs), timeFmt));
                bookings.add(b);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return bookings;
    }

    private int safeDurationMinutes(ResultSet rs) {
        try {
            int d = rs.getInt("duration_minutes");
            return d > 0 ? d : 120;
        } catch (SQLException ignored) {
            return 120; // duration_minutes not present yet (migration_v5.sql not applied)
        }
    }

    /** Formats departure + duration as an arrival date/time string, e.g. "2026-08-27  10:30 PM". */
    private String formatArrival(Date flightDate, Time flightTime, int durationMinutes, SimpleDateFormat timeFmt) {
        if (flightDate == null || flightTime == null) return "";
        java.time.LocalDateTime arrival = java.time.LocalDateTime
                .of(flightDate.toLocalDate(), flightTime.toLocalTime())
                .plusMinutes(durationMinutes);
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd  hh:mm a");
        return arrival.format(fmt);
    }

    /** Simple data holder for the admin revenue/seat-availability report. */
    public static class PlaneRevenue {
        private final int planeId;
        private final String type;
        private final int capacity;
        private final int seatsSold;
        private final BigDecimal revenue;

        public PlaneRevenue(int planeId, String type, int capacity, int seatsSold, BigDecimal revenue) {
            this.planeId = planeId;
            this.type = type;
            this.capacity = capacity;
            this.seatsSold = seatsSold;
            this.revenue = revenue;
        }

        public int getPlaneId() { return planeId; }
        public String getType() { return type; }
        public int getCapacity() { return capacity; }
        public int getSeatsSold() { return seatsSold; }
        public int getSeatsAvailable() { return Math.max(0, capacity - seatsSold); }
        public BigDecimal getRevenue() { return revenue; }
    }
}