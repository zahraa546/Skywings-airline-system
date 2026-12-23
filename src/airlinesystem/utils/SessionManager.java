package airlinesystem.utils;

import airlinesystemModels.User;
import airlinesystemModels.Employee;
import airlinesystemModels.Passenger;

public class SessionManager {

    private static User currentUser;
    private static Employee currentEmployee;
    private static Passenger currentPassenger;
    private static Integer pendingPassengerId;   // New

    private SessionManager() {}

    // ===== Pending Passenger ID =====
    public static void setPendingPassengerId(Integer id) {
        pendingPassengerId = id;
    }

    public static Integer getPendingPassengerId() {
        return pendingPassengerId;
    }

    public static void clearPendingPassengerId() {
        pendingPassengerId = null;
    }

    // ===== Existing methods =====
    public static void setCurrentUser(User user) {
        currentUser = user;
    }

    public static User getCurrentUser() {
        return currentUser;
    }

    public static void setCurrentEmployee(Employee employee) {
        currentEmployee = employee;
    }

    public static Employee getCurrentEmployee() {
        return currentEmployee;
    }

    public static void setCurrentPassenger(Passenger passenger) {
        currentPassenger = passenger;
    }

    public static Passenger getCurrentPassenger() {
        return currentPassenger;
    }

    public static boolean isLoggedIn() {
        return currentUser != null;
    }

    public static void clearSession() {
        currentUser = null;
        currentEmployee = null;
        currentPassenger = null;
        clearPendingPassengerId();   // clear pending too
    }

    public static void logout() {
        currentUser = null;
        clearPendingPassengerId();
    }
}