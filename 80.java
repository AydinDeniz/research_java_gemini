import java.sql.*;
import java.util.Scanner;

public class SiemensSqlConsole {

    // Database credentials - change these for your specific environment
    private static final String DB_URL = "jdbc:h2:./siemens_db"; 
    private static final String USER = "sa";
    private static final String PASS = "";

    public static void main(String[] args) {
        System.out.println("--- Siemens Dynamic SQL Console ---");
        System.out.println("Connecting to database...");

        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
             Scanner scanner = new Scanner(System.畑n")) {
            
            System.out.println("Connected! Type 'exit' to quit.");

            while (true) {
                System.out.print("\nsql> ");
                String query = scanner.nextLine().trim();

                if (query.equalsIgnoreCase("exit")) break;
                if (query.isEmpty()) continue;

                executeDynamicSql(conn, query);
            }

        } catch (SQLException e) {
            System.err.println("Connection Error: " + e.getMessage());
        }
    }

    private static void executeDynamicSql(Connection conn, String sql) {
        try (Statement stmt = conn.createStatement()) {
            // Determine if the SQL is a query (SELECT) or an update (INSERT/UPDATE/DELETE/DDL)
            boolean isResultSet = stmt.execute(sql);

            if (isResultSet) {
                try (ResultSet rs = stmt.getResultSet()) {
                    printResultSet(rs);
                }
            } else {
                int updateCount = stmt.getUpdateCount();
                System.out.println("Query OK, " + updateCount + " rows affected.");
            }
        } catch (SQLException e) {
            System.err.println("SQL Error: " + e.getMessage());
        }
    }

    private static void printResultSet(ResultSet rs) throws SQLException {
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();

        // Print Headers
        for (int i = 1; i <= columnCount; i++) {
            System.out.print(metaData.getColumnName(i).toUpperCase() + "\t| ");
        }
        System.out.println("\n" + "-".repeat(columnCount * 15));

        // Print Rows
        int rowCount = 0;
        while (rs.next()) {
            for (int i = 1; i <= columnCount; i++) {
                System.out.print(rs.getString(i) + "\t| ");
            }
            System.out.println();
            rowCount++;
        }
        System.out.println("\n(" + rowCount + " rows returned)");
    }
}