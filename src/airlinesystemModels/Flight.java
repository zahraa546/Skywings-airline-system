package airlinesystemModels;


import java.sql.Date;
import java.sql.Time;
import java.time.LocalDateTime;

public class Flight {
    private int flightId;
    private int planeId;
    private String status;
    private String departure;
    private String destination;
    private Date flightDate;
    private Time flightTime;
    private int durationMinutes = 120; // default 2h if not set

    // Three class fares. "price" is kept as the Economy fare for backward
    // compatibility with existing data/columns.
    private double price;         // Economy fare
    private double priceBusiness; // Business fare
    private double priceFirst;    // First Class fare

    public Flight() {}

    public Flight(int flightId, int planeId, String status, String departure, String destination,
                  Date flightDate, Time flightTime, double price) {
        this(flightId, planeId, status, departure, destination, flightDate, flightTime, price, 0, 0, 120);
    }

    public Flight(int flightId, int planeId, String status, String departure, String destination,
                  Date flightDate, Time flightTime, double price, double priceBusiness, double priceFirst) {
        this(flightId, planeId, status, departure, destination, flightDate, flightTime, price, priceBusiness, priceFirst, 120);
    }

    public Flight(int flightId, int planeId, String status, String departure, String destination,
                  Date flightDate, Time flightTime, double price, double priceBusiness, double priceFirst,
                  int durationMinutes) {
        this.flightId = flightId;
        this.planeId = planeId;
        this.status = status;
        this.departure = departure;
        this.destination = destination;
        this.flightDate = flightDate;
        this.flightTime = flightTime;
        this.price = price;
        this.priceBusiness = priceBusiness;
        this.priceFirst = priceFirst;
        this.durationMinutes = durationMinutes > 0 ? durationMinutes : 120;
    }

    // Getters and Setters
    public int getFlightId() { return flightId; }
    public void setFlightId(int flightId) { this.flightId = flightId; }

    public int getPlaneId() { return planeId; }
    public void setPlaneId(int planeId) { this.planeId = planeId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDeparture() { return departure; }
    public void setDeparture(String departure) { this.departure = departure; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public Date getFlightDate() { return flightDate; }
    public void setFlightDate(Date flightDate) { this.flightDate = flightDate; }

    public Time getFlightTime() { return flightTime; }
    public void setFlightTime(Time flightTime) { this.flightTime = flightTime; }

    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes > 0 ? durationMinutes : 120; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public double getPriceBusiness() { return priceBusiness; }
    public void setPriceBusiness(double priceBusiness) { this.priceBusiness = priceBusiness; }

    public double getPriceFirst() { return priceFirst; }
    public void setPriceFirst(double priceFirst) { this.priceFirst = priceFirst; }

    /** Fare for a given seat class label ("FIRST", "BUSINESS", or anything else -> Economy). */
    public double getPriceForClass(String seatClass) {
        if (seatClass == null) return price;
        switch (seatClass.toUpperCase()) {
            case "FIRST": return priceFirst;
            case "BUSINESS": return priceBusiness;
            default: return price;
        }
    }

    /** This flight's departure as a single LocalDateTime, for time-math (status automation, conflict checks). */
    public LocalDateTime getDepartureDateTime() {
        if (flightDate == null || flightTime == null) return null;
        return LocalDateTime.of(flightDate.toLocalDate(), flightTime.toLocalTime());
    }

    /** Estimated arrival: departure + duration. Used as the end of this flight's "occupied" time window. */
    public LocalDateTime getEstimatedArrivalDateTime() {
        LocalDateTime dep = getDepartureDateTime();
        return dep == null ? null : dep.plusMinutes(durationMinutes);
    }
}