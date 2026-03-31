import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class EmployeeSearch {

    // Database credentials (In production, use Environment Variables!)
    private static final String URL = "jdbc:mysql://localhost:3306/siemens_hr_db";
    private static final String USER = "db_admin";
    private static final String PASS = "secure_password";

    public static void main(String[] args) {
        SiemensEmployeeSearch app = new SiemensEmployeeSearch();
        
        // Example: Search for "Digital" department, Page 1, 10 results per page
        app.searchEmployees("Digital", 1, 10);
    }

    public void searchEmployees(String departmentFilter, int pageNum, int pageSize) {
        // Calculate the starting point for pagination
        int offset = (pageNum - 1) * pageSize;

        String sql = "SELECT zid, first_name, last_name, department FROM employees " +
                     "WHERE department LIKE ? " +
                     "ORDER BY last_name ASC " +
                     "LIMIT ? OFFSET ?";

        try (Connection conn = DriverManager.getConnection(URL, USER, PASS);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            // 1. Set the filters (using % for wildcard matching)
            pstmt.setString(1, "%" + departmentFilter + "%");
            
            // 2. Set pagination parameters
            pstmt.setInt(2, pageSize);
            pstmt.setInt(3, offset);

            try (ResultSet rs = pstmt.executeQuery()) {
                System.out.println("--- Siemens Employee Search Results (Page " + pageNum + ") ---");
                while (rs.next()) {
                    System.out.printf("[%s] %s %s | Dept: %s%n",
                            rs.getString("zid"),
                            rs.getString("first_name"),
                            rs.getString("last_name"),
                            rs.getString("department"));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ERROR] Database query failed: " + e.getMessage());
        }
    }
}