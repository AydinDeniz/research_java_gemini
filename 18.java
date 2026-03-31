import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public class CloudStorageAPI {
    private static final int PORT = 8081;
    private static final String STORAGE_DIR = "./cloud_storage/";
    private static final String AUTH_TOKEN = "Bearer siemens-secure-token-2024";
    private static SecretKey secretKey;

    public static void main(String[] args) throws Exception {
        initSecurity();
        Files.createDirectories(Paths.get(STORAGE_DIR));

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/files", new FileHandler());
        server.setExecutor(null);
        System.out.println("Cloud Storage API running on port " + PORT);
        server.start();
    }

    private static void initSecurity() throws NoSuchAlgorithmException {
        // In a real app, this would be loaded from a secure vault
        byte[] keyBytes = "1234567890123456".getBytes(); 
        secretKey = new SecretKeySpec(keyBytes, "AES");
    }

    static class FileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!authenticate(exchange)) {
                sendResponse(exchange, 401, "Unauthorized");
                return;
            }

            String method = exchange.getRequestMethod();
            String fileName = exchange.getRequestURI().getPath().replace("/files/", "");

            try {
                switch (method) {
                    case "POST":
                        handleUpload(exchange, fileName);
                        break;
                    case "GET":
                        handleDownload(exchange, fileName);
                        break;
                    case "DELETE":
                        handleDelete(exchange, fileName);
                        break;
                    default:
                        sendResponse(exchange, 405, "Method Not Allowed");
                }
            } catch (Exception e) {
                sendResponse(exchange, 500, "Server Error: " + e.getMessage());
            }
        }

        private boolean authenticate(HttpExchange exchange) {
            String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
            return AUTH_TOKEN.equals(authHeader);
        }

        private void handleUpload(HttpExchange exchange, String fileName) throws Exception {
            byte[] rawData = exchange.getRequestBody().readAllBytes();
            byte[] encryptedData = encrypt(rawData);
            Files.write(Paths.get(STORAGE_DIR + fileName), encryptedData);
            sendResponse(exchange, 201, "File uploaded and encrypted: " + fileName);
        }

        private void handleDownload(HttpExchange exchange, String fileName) throws Exception {
            Path path = Paths.get(STORAGE_DIR + fileName);
            if (!Files.exists(path)) {
                sendResponse(exchange, 404, "File Not Found");
                return;
            }
            byte[] encryptedData = Files.readAllBytes(path);
            byte[] decryptedData = decrypt(encryptedData);
            
            exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
            exchange.sendResponseHeaders(200, decryptedData.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(decryptedData);
            }
        }

        private void handleDelete(HttpExchange exchange, String fileName) throws IOException {
            Path path = Paths.get(STORAGE_DIR + fileName);
            if (Files.deleteIfExists(path)) {
                sendResponse(exchange, 200, "File deleted");
            } else {
                sendResponse(exchange, 404, "File Not Found");
            }
        }

        private void sendResponse(HttpExchange exchange, int code, String response) throws IOException {
            exchange.sendResponseHeaders(code, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes());
            }
        }

        private byte[] encrypt(byte[] data) throws Exception {
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            return cipher.doFinal(data);
        }

        private byte[] decrypt(byte[] data) throws Exception {
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.DECRYPT_MODE, secretKey);
            return cipher.doFinal(data);
        }
    }
}