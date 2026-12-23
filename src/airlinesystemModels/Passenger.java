package airlinesystemModels;



public class Passenger {
    private int passengerId;
    private Integer userId; // null = walk-in passenger with no login account
    private String fullName;
    private String nationality;
    private String passportNumber;
    private String email;

    // Passport-detail fields - filled in either by the AI photo scanner or by hand.
    private String fatherName;
    private String sex;              // "Male" or "Female"
    private String dateOfBirth;      // stored as plain text, e.g. "1990-05-14"
    private String placeOfBirth;
    private String passportIssuanceDate; // plain text
    private String passportExpiryDate;   // plain text
    private String phone;            // manual entry only, like email

    public Passenger() {}

    public Passenger(int passengerId, Integer userId, String fullName, String nationality, String passportNumber) {
        this.passengerId = passengerId;
        this.userId = userId;
        this.fullName = fullName;
        this.nationality = nationality;
        this.passportNumber = passportNumber;
    }

    public Passenger(int passengerId, Integer userId, String fullName, String nationality, String passportNumber, String email) {
        this.passengerId = passengerId;
        this.userId = userId;
        this.fullName = fullName;
        this.nationality = nationality;
        this.passportNumber = passportNumber;
        this.email = email;
    }

    // Getters and Setters
    public int getPassengerId() { return passengerId; }
    public void setPassengerId(int passengerId) { this.passengerId = passengerId; }

    public Integer getUserId() { return userId; }
    public void setUserId(Integer userId) { this.userId = userId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }

    public String getPassportNumber() { return passportNumber; }
    public void setPassportNumber(String passportNumber) { this.passportNumber = passportNumber; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getFatherName() { return fatherName; }
    public void setFatherName(String fatherName) { this.fatherName = fatherName; }

    public String getSex() { return sex; }
    public void setSex(String sex) { this.sex = sex; }

    public String getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    public String getPlaceOfBirth() { return placeOfBirth; }
    public void setPlaceOfBirth(String placeOfBirth) { this.placeOfBirth = placeOfBirth; }

    public String getPassportIssuanceDate() { return passportIssuanceDate; }
    public void setPassportIssuanceDate(String passportIssuanceDate) { this.passportIssuanceDate = passportIssuanceDate; }

    public String getPassportExpiryDate() { return passportExpiryDate; }
    public void setPassportExpiryDate(String passportExpiryDate) { this.passportExpiryDate = passportExpiryDate; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    // Add toString() for JavaFX UI display
    @Override
    public String toString() {
        return fullName + " (ID: #" + passengerId + ")";
    }

}