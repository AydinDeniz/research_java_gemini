import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.stream.Collectors;

public class RemoteCommandServer {
    private static final int PORT = 9090;

    public static void main(String[] args) {
        System.out.println("[SERVER] Starting Remote Execution Server on port " + PORT);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                try (Socket clientSocket = serverSocket.accept();
                     BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                     PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true)) {

                    System.out.println("[SERVER] Client connected: " + clientSocket.getInetAddress());

                    String command;
                    while ((command = in.readLine()) != null) {
                        if ("exit".equalsIgnoreCase(command)) {
                            out.println("Connection closing...");
                            break;
                        }

                        System.out.println("[SERVER] Executing: " + command);
                        String result = executeShellCommand(command);
                        
                        // Send the result back. We use a custom delimiter to signal end of output.
                        out.println(result);
                        out.println("---END_OF_RESPONSE---");
                    }
                } catch (IOException e) {
                    System.err.println("[SERVER] Error handling client: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("[SERVER] Could not listen on port " + PORT);
        }
    }

    private static String executeShellCommand(String command) {
        StringBuilder output = new StringBuilder();
        try {
            // Determine OS to use correct shell
            boolean isWindows = System.getProperty("os.name").toLowerCase().startsWith("windows");
            ProcessBuilder pb = new ProcessBuilder();
            
            if (isWindows) {
                pb.command("cmd.exe", "/c", command);
            } else {
                pb.command("sh", "-c", command);
            }

            pb.redirectErrorStream(true); // Merge error and standard output
            Process process = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            
            int exitCode = process.waitFor();
            output.append("\n[Process exited with code: ").append(exitCode).append("]");
            
        } catch (Exception e) {
            return "Error executing command: " + e.getMessage();
        }
        return output.toString();
    }
}
import java.io.*;
import java.net.Socket;
import java.util.Scanner;

public class RemoteCommandClient {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int PORT = 9090;

    public static void main(String[] args) {
        try (Socket socket = new Socket(SERVER_IP, PORT);
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             Scanner scanner = new Scanner(System.in)) {

            System.out.println("[CLIENT] Connected to " + SERVER_IP + ":" + PORT);
            System.out.println("Type a shell command (e.g., 'ls', 'dir', 'uptime') or 'exit' to quit.");

            while (true) {
                System.out.print("> ");
                String command = scanner.nextLine();
                
                // Send command to server
                out.println(command);

                if ("exit".equalsIgnoreCase(command)) break;

                // Read multi-line response until the delimiter
                String responseLine;
                while ((responseLine = in.readLine()) != null) {
                    if ("---END_OF_RESPONSE---".equals(responseLine)) break;
                    System.out.println(responseLine);
                }
            }
        } catch (IOException e) {
            System.err.println("[CLIENT] Connection error: " + e.getMessage());
        }
    }
}