package airlinesystem.dao;
import airlinesystem.config.DatabaseConnection;
import airlinesystemModels.Employee;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class EmployeeDAO {

    public boolean addEmployee(String firstName, String lastName, String username, String password) {
        String sqlUser = "INSERT INTO User (username, password, role) VALUES (?, ?, 'EMPLOYEE')";
        String sqlEmployee = "INSERT INTO Employee (user_id, first_name, last_name) VALUES (?, ?, ?)";

        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false); // Begin SQL Transaction

            // 1. Insert into User table
            int newUserId = -1;
            try (PreparedStatement stmtUser = conn.prepareStatement(sqlUser, Statement.RETURN_GENERATED_KEYS)) {
                stmtUser.setString(1, username);
                stmtUser.setString(2, password);
                stmtUser.executeUpdate();

                ResultSet rs = stmtUser.getGeneratedKeys();
                if (rs.next()) {
                    newUserId = rs.getInt(1);
                }
            }

            if (newUserId == -1) {
                conn.rollback();
                return false;
            }

            // 2. Insert into Employee table using the new user_id
            try (PreparedStatement stmtEmp = conn.prepareStatement(sqlEmployee)) {
                stmtEmp.setInt(1, newUserId);
                stmtEmp.setString(2, firstName);
                stmtEmp.setString(3, lastName);
                stmtEmp.executeUpdate();
            }

            conn.commit(); // Commit Transaction if both succeed
            return true;

        } catch (SQLException e) {
            System.err.println("SQL ERROR in addEmployee: " + e.getMessage());
            e.printStackTrace();
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            return false;
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); } catch (SQLException ex) { ex.printStackTrace(); }
            }
        }
    }
   public List<Employee> getEmployees() {
    List<Employee> list = new ArrayList<>();
    String sql = "SELECT e.employee_id, e.user_id, e.first_name, e.last_name, u.username, u.last_login " +
                 "FROM Employee e JOIN User u ON e.user_id = u.user_id";

    try (Connection conn = DatabaseConnection.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql);
         ResultSet rs = stmt.executeQuery()) {

        while (rs.next()) {
            Employee emp = new Employee(
                rs.getInt("employee_id"),
                rs.getInt("user_id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("username"), // Grabs true username from User table
                rs.getTimestamp("last_login")
            );
            list.add(emp);
        }
    } catch (SQLException e) {
        e.printStackTrace();
    }
    return list;
}



    public boolean deleteEmployee(int employeeId) {
        // Deleting from User table will automatically DELETE from Employee table (ON DELETE CASCADE)
        String sql = "DELETE FROM User WHERE user_id = (SELECT user_id FROM Employee WHERE employee_id = ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, employeeId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    /**
     * Updates name + username (User table) and, only if newPassword is not empty,
     * the password. Both tables are updated in one transaction.
     * Returns: "OK", "DUPLICATE" (username already used), or "ERROR".
     */
    public String updateEmployee(Employee emp, String newUsername, String newPassword) {
        String sqlEmp = "UPDATE Employee SET first_name = ?, last_name = ? WHERE employee_id = ?";
        boolean changePass = newPassword != null && !newPassword.isEmpty();
        String sqlUser = changePass
                ? "UPDATE User SET username = ?, password = ? WHERE user_id = ?"
                : "UPDATE User SET username = ? WHERE user_id = ?";

        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement st = conn.prepareStatement(sqlEmp)) {
                st.setString(1, emp.getFirstName());
                st.setString(2, emp.getLastName());
                st.setInt(3, emp.getEmployeeId());
                st.executeUpdate();
            }
            try (PreparedStatement st = conn.prepareStatement(sqlUser)) {
                st.setString(1, newUsername);
                if (changePass) {
                    st.setString(2, newPassword);
                    st.setInt(3, emp.getUserId());
                } else {
                    st.setInt(2, emp.getUserId());
                }
                st.executeUpdate();
            }
            conn.commit();
            return "OK";
        } catch (SQLException e) {
            System.err.println("SQL ERROR in updateEmployee: " + e.getMessage());
            e.printStackTrace();
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            // 1062 = MySQL duplicate entry (username must be unique)
            return e.getErrorCode() == 1062 ? "DUPLICATE" : "ERROR";
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
        }
    }

    public Employee getEmployeeByUserId(int userId) {
    String sql = "SELECT e.employee_id, e.user_id, e.first_name, e.last_name, u.username " +
                 "FROM Employee e JOIN User u ON e.user_id = u.user_id " +
                 "WHERE e.user_id = ?";

    try (Connection conn = DatabaseConnection.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {

        stmt.setInt(1, userId);
        try (ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                return new Employee(
                    rs.getInt("employee_id"),
                    rs.getInt("user_id"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("username")
                );
            }
        }
    } catch (SQLException e) {
        e.printStackTrace();
    }
    return null;
}
}