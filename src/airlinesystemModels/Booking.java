package airlinesystemModels;
import java.sql.Timestamp;
import java.math.BigDecimal;

public class Booking {
    private int bookingId;
    private int passengerId;
    private Integer employeeId; // Integer allows null values (if booked directly online)
    private int flightId;
    private String status;
    private String seatNumber;
    private String seatClass;      // "FIRST" or "ECONOMY"
    private BigDecimal pricePaid;  // price actually charged for this seat (class-adjusted)
    private Timestamp bookingDate;

    // ---- Display-only fields, populated only by DAO methods that JOIN for names ----
    // These are never written back to the database - they exist purely so the UI
    // can show human-readable names instead of raw IDs.
    private String passengerName;
    private String employeeName;
    private String flightRoute;      // e.g. "Beirut -> Dubai"
    private String flightDateTime;   // formatted departure date + AM/PM time
    private String flightArrivalDateTime; // formatted estimated arrival date + AM/PM time

    public Booking() {}

    public Booking(int bookingId, int passengerId, Integer employeeId, int flightId, String status, String seatNumber, Timestamp bookingDate) {
        this.bookingId = bookingId;
        this.passengerId = passengerId;
        this.employeeId = employeeId;
        this.flightId = flightId;
        this.status = status;
        this.seatNumber = seatNumber;
        this.bookingDate = bookingDate;
    }

    public Booking(int bookingId, int passengerId, Integer employeeId, int flightId, String status,
                    String seatNumber, String seatClass, BigDecimal pricePaid, Timestamp bookingDate) {
        this.bookingId = bookingId;
        this.passengerId = passengerId;
        this.employeeId = employeeId;
        this.flightId = flightId;
        this.status = status;
        this.seatNumber = seatNumber;
        this.seatClass = seatClass;
        this.pricePaid = pricePaid;
        this.bookingDate = bookingDate;
    }

    // Getters and Setters
    public int getBookingId() { return bookingId; }
    public void setBookingId(int bookingId) { this.bookingId = bookingId; }

    public int getPassengerId() { return passengerId; }
    public void setPassengerId(int passengerId) { this.passengerId = passengerId; }

    public Integer getEmployeeId() { return employeeId; }
    public void setEmployeeId(Integer employeeId) { this.employeeId = employeeId; }

    public int getFlightId() { return flightId; }
    public void setFlightId(int flightId) { this.flightId = flightId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getSeatNumber() { return seatNumber; }
    public void setSeatNumber(String seatNumber) { this.seatNumber = seatNumber; }

    public String getSeatClass() { return seatClass; }
    public void setSeatClass(String seatClass) { this.seatClass = seatClass; }

    public BigDecimal getPricePaid() { return pricePaid; }
    public void setPricePaid(BigDecimal pricePaid) { this.pricePaid = pricePaid; }

    public Timestamp getBookingDate() { return bookingDate; }
    public void setBookingDate(Timestamp bookingDate) { this.bookingDate = bookingDate; }

    public String getPassengerName() { return passengerName; }
    public void setPassengerName(String passengerName) { this.passengerName = passengerName; }

    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }

    public String getFlightRoute() { return flightRoute; }
    public void setFlightRoute(String flightRoute) { this.flightRoute = flightRoute; }

    public String getFlightDateTime() { return flightDateTime; }
    public void setFlightDateTime(String flightDateTime) { this.flightDateTime = flightDateTime; }

    public String getFlightArrivalDateTime() { return flightArrivalDateTime; }
    public void setFlightArrivalDateTime(String flightArrivalDateTime) { this.flightArrivalDateTime = flightArrivalDateTime; }
}