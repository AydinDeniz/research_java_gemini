package com.siemens.gpt.fileupload;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/**
 * Servlet for handling multi-file uploads.
 * - Saves files to user-specific directories.
 * - Records file metadata in a PostgreSQL database.
 */
@WebServlet("/upload") // Maps this servlet to the /upload URL path
@MultipartConfig( // Configures multipart request handling for the servlet
    fileSizeThreshold = 1024 * 1024 * 2, // 2MB: Files larger than this are written to disk directly
    maxFileSize = 1024 * 1024 * 10,      // 10MB: Maximum size allowed for uploaded files
    maxRequestSize = 1024 * 1024 * 50    // 50MB: Maximum size allowed for multipart/form-data requests
)
public class FileUploadServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String UPLOAD_DIRECTORY = "uploaded_files"; // Base directory for all uploads
    private String dbUrl;
    private String dbUser;
    private String dbPassword;
    private String baseUploadPath; // Absolute path to the base upload directory

    @Override
    public void init() throws ServletException {
        // Initialize database connection parameters.
        // IMPORTANT: In a production environment, avoid hardcoding credentials.
        // Use JNDI (Java Naming and Directory Interface) for DataSource configuration
        // or environment variables/configuration files.
        dbUrl = "jdbc:postgresql://localhost:5432/file_upload_db";
        dbUser = "postgres";
        dbPassword = "your_postgres_password"; // <<< IMPORTANT: Change this to your PostgreSQL password!

        // Determine the absolute path for file storage.
        // getServletContext().getRealPath("") gives the path to the deployed web application.
        baseUploadPath = getServletContext().getRealPath("") + File.separator + UPLOAD_DIRECTORY;
        File uploadDir = new File(baseUploadPath);
        
        // Create the base upload directory if it doesn't exist.
        if (!uploadDir.exists()) {
            uploadDir.mkdir();
        }
        System.out.println("Base upload directory initialized: " + uploadDir.getAbsolutePath());
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");
        
        // Verify that the request is a multipart request (contains file uploads).
        if (!ServletFileUpload.isMultipartContent(request)) {
            response.getWriter().println("Error: Form must have enctype=multipart/form-data.");
            return;
        }

        // Configure Apache Commons FileUpload library.
        DiskFileItemFactory factory = new DiskFileItemFactory();
        // Set the size threshold for storing files in memory vs. disk.
        factory.setSizeThreshold(getMultipartConfigElement().getFileSizeThreshold()); 
        // Set the temporary directory for larger files that are written to disk.
        factory.setRepository(new File(System.getProperty("java.io.tmpdir"))); 

        ServletFileUpload upload = new ServletFileUpload(factory);
        // Set maximum allowed file size.
        upload.setFileSizeMax(getMultipartConfigElement().getMaxFileSize()); 
        // Set maximum allowed request size (total size of all form fields and files).
        upload.setSizeMax(getMultipartConfigElement().getMaxRequestSize()); 

        String userId = null;
        
        try {
            // Parse the multipart request to get a list of FileItem objects.
            List<FileItem> formItems = upload.parseRequest(request);

            // First pass: Iterate through form items to extract the 'userId' field.
            // This is necessary because file items might appear before form fields.
            for (FileItem item : formItems) {
                if (item.isFormField() && "userId".equals(item.getFieldName())) {
                    userId = item.getString();
                    break; 
                }
            }

            // Validate userId.
            if (userId == null || userId.trim().isEmpty()) {
                response.getWriter().println("Error: User ID is required for file uploads.");
                return;
            }

            // Create a user-specific directory for the uploaded files.
            File userUploadDir = new File(baseUploadPath + File.separator + userId);
            if (!userUploadDir.exists()) {
                userUploadDir.mkdir();
                System.out.println("Created user directory: " + userUploadDir.getAbsolutePath());
            }

            // Second pass: Process all file items (actual files).
            for (FileItem item : formItems) {
                if (!item.isFormField()) { // If it's a file field (not a regular form field)
                    String fileName = new File(item.getName()).getName(); // Get just the file name, not the full path
                    String filePath = userUploadDir.getAbsolutePath() + File.separator + fileName;
                    File storeFile = new File(filePath);

                    // Write the uploaded file to the server's disk.
                    item.write(storeFile);
                    System.out.println("File uploaded: " + filePath);

                    // Save file metadata (userId, filename, path, size) to PostgreSQL.
                    saveFileMetadata(userId, fileName, filePath, item.getSize());
                }
            }
            response.getWriter().println("<h2>Files uploaded successfully for user: " + userId + "!</h2>");
            response.getWriter().println("<p><a href=\"index.html\">Upload more files</a></p>");

        } catch (Exception ex) {
            // Catch any exceptions during upload or database operations and report them.
            response.getWriter().println("Error uploading files: " + ex.getMessage());
            ex.printStackTrace(); // Log the full stack trace for debugging
        }
    }

    /**
     * Saves the metadata of an uploaded file into the PostgreSQL database.
     * @param userId The ID of the user who uploaded the file.
     * @param fileName The original name of the uploaded file.
     * @param filePath The absolute path where the file is stored on the server.
     * @param fileSize The size of the uploaded file in bytes.
     * @throws SQLException If a database access error occurs.
     */
    private void saveFileMetadata(String userId, String fileName, String filePath, long fileSize) throws SQLException {
        // Establish a database connection and prepare an SQL INSERT statement.
        try (Connection conn = DriverManager.getConnection(dbUrl, dbUser, dbPassword);
             PreparedStatement pstmt = conn.prepareStatement("INSERT INTO uploaded_files (user_id, file_name, file_path, file_size) VALUES (?, ?, ?, ?)")) {

            // Set the parameters for the prepared statement.
            pstmt.setString(1, userId);
            pstmt.setString(2, fileName);
            pstmt.setString(3, filePath);
            pstmt.setLong(4, fileSize);
            
            // Execute the update.
            pstmt.executeUpdate();
            System.out.println("Metadata saved to DB for file: " + fileName);
        }
    }

    /**
     * Helper method to retrieve MultipartConfig annotation values for configuring DiskFileItemFactory.
     */
    private jakarta.servlet.MultipartConfigElement getMultipartConfigElement() {
        return new jakarta.servlet.MultipartConfigElement(
            getServletContext().getRealPath("") + File.separator + "tmp", // Temporary location for files
            getAnnotation().maxFileSize(),
            getAnnotation().maxRequestSize(),
            getAnnotation().fileSizeThreshold()
        );
    }

    /**
     * Helper method to get the MultipartConfig annotation instance.
     */
    private MultipartConfig getAnnotation() {
        return this.getClass().getAnnotation(MultipartConfig.class);
    }
}