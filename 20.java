import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SystemPerformanceMonitor {
    private static final String DB_URL = "jdbc:sqlite:system_metrics.db";
    private static final int REFRESH_RATE_SECONDS = 5;

    public static void main(String[] args) {
        initializeDatabase();
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        System.out.println("--- System Performance Monitor Started ---");
        System.out.println("Monitoring CPU, Memory, and Disk usage...");
        System.out.println("Updating every " + REFRESH_RATE_SECONDS + " seconds.");
        System.out.println("Press Ctrl+C to stop.");
        System.out.println("------------------------------------------");

        scheduler.scheduleAtFixedRate(() -> {
            try {
                Metrics metrics = collectMetrics();
                displayDashboard(metrics);
                saveToDatabase(metrics);
            } catch (Exception e) {
                System.err.println("Error during monitoring cycle: " + e.getMessage());
            }
        }, 0, REFRESH_RATE_SECONDS, TimeUnit.SECONDS);
    }

    private static void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {
            String sql = "CREATE TABLE IF NOT EXISTS metrics (" +
                         "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                         "timestamp TEXT NOT NULL," +
                         "cpu_load REAL," +
                         "mem_used_gb REAL," +
                         "mem_total_gb REAL," +
                         "disk_used_gb REAL," +
                         "disk_total_gb REAL" +
                         ");";
            stmt.execute(sql);
        } catch (SQLException e) {
            System.err.println("Database initialization failed. Ensure SQLite JDBC driver is available.");
        }
    }

    private static Metrics collectMetrics() {
        OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
        double cpuLoad = osBean.getSystemLoadAverage(); // Note: Returns -1 on some Windows JVMs

        MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapUsage = memBean.getHeapMemoryUsage();
        double memUsed = heapUsage.getUsed() / (1024.0 * 1024 * 1024);
        double memMax = heapUsage.getMax() / (1024.0 * 1024 * 1024);

        File root = new File("/");
        double diskTotal = root.getTotalSpace() / (1024.0 * 1024 * 1024);
        double diskFree = root.getFreeSpace() / (1024.0 * 1024 * 1024);
        double diskUsed = diskTotal - diskFree;

        return new Metrics(cpuLoad, memUsed, memMax, diskUsed, diskTotal);
    }

    private static void displayDashboard(Metrics m) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        System.out.print("\033[H\033[2J"); // Clear console (ANSI)
        System.out.flush();
        System.out.println("Dashboard Update: " + timestamp);
        System.out.println("==========================================");
        System.out.printf("CPU Load (Avg):    %.2f\n", m.cpuLoad);
        System.out.printf("Memory Usage:      %.2f GB / %.2f GB (%.1f%%)\n", 
                m.memUsed, m.memTotal, (m.memUsed / m.memTotal) * 100);
        System.out.printf("Disk Usage:        %.2f GB / %.2f GB (%.1f%%)\n", 
                m.diskUsed, m.diskTotal, (m.diskUsed / m.diskTotal) * 100);
        System.out.println("==========================================");
        System.out.println("Archiving to local database...");
    }

    private static void saveToDatabase(Metrics m) {
        String sql = "INSERT INTO metrics(timestamp, cpu_load, mem_used_gb, mem_total_gb, disk_used_gb, disk_total_gb) VALUES(?,?,?,?,?,?)";
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, LocalDateTime.now().toString());
            pstmt.setDouble(2, m.cpuLoad);
            pstmt.setDouble(3, m.memUsed);
            pstmt.setDouble(4, m.memTotal);
            pstmt.setDouble(5, m.diskUsed);
            pstmt.setDouble(6, m.diskTotal);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            // Silently fail if DB driver not present, or log to console
        }
    }

    static class Metrics {
        double cpuLoad, memUsed, memTotal, diskUsed, diskTotal;

        Metrics(double cpuLoad, double memUsed, double memTotal, double diskUsed, double diskTotal) {
            this.cpuLoad = cpuLoad;
            this.memUsed = memUsed;
            this.memTotal = memTotal;
            this.diskUsed = diskUsed;
            this.diskTotal = diskTotal;
        }
    }
}