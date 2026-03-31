import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.util.regex.Pattern;

@WebServlet("/submit-comment")
public class SiemensCommentServlet extends HttpServlet {

    // Database configuration
    private static final String DB_URL = "jdbc:h2:./siemens_comments_db;AUTO_SERVER=TRUE";
    private static final String USER = "sa";
    private static final String PASS = "";

    // Regex pattern for inappropriate content (simplified example)
    // This looks for common "bad words" or aggressive patterns
    private static final String BANNED_WORDS_REGEX = "(?i)\\b(badword1|badword2|offensiveTerm)\\b";
    private static final Pattern FILTER_PATTERN = Pattern.compile(BANNED_WORDS_REGEX);

    @Override
    public void init() throws ServletException {
        // Initialize the table if it doesn't exist
        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS comments (" +
                         "id INT AUTO_INCREMENT PRIMARY KEY, " +
                         "zid VARCHAR(20), " +
                         "content TEXT, " +
                         "timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        } catch (SQLException e) {
            throw new ServletException("Database initialization failed", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        String zid = request.getParameter("zid");
        String comment = request.getParameter("comment");

        if (zid == null || comment == null || comment.trim().isEmpty()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Missing Z-ID or Comment.");
            return;
        }

        // 1. Filter Content
        if (FILTER_PATTERN.matcher(comment).find()) {
            System.out.println("[SECURITY] Blocked inappropriate comment from: " + zid);
            response.getWriter().println("Your comment contains inappropriate language and was blocked.");
            return;
        }

        // 2. Store in Database
        try (Connection conn = DriverManager.getConnection(DB_URL, USER, PASS);
             PreparedStatement pstmt = conn.prepareStatement(
                     "INSERT INTO comments (zid, content) VALUES (?, ?)")) {
            
            pstmt.setString(1, zid);
            pstmt.setString(2, comment);
            pstmt.executeUpdate();

            response.getWriter().println("Thank you, " + zid + "! Your comment has been posted.");
            
        } catch (SQLException e) {
            log("Database Error", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to save comment.");
        }
    }
}