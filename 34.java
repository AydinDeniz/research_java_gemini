import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Placeholder for encryption utility
class EncryptionUtil {
    // In a real application, this would involve robust cryptographic algorithms
    // like AES for symmetric encryption of messages, and RSA/ECC for key exchange.
    // For this demonstration, we'll use a simple Base64 encoding and a tag.

    public static String encrypt(String message) {
        // TODO: Implement actual end-to-end encryption (e.g., AES with shared secret)
        // This is a very basic simulation.
        return "[Encrypted]" + Base64.getEncoder().encodeToString(message.getBytes());
    }

    public static String decrypt(String encryptedMessage) {
        // TODO: Implement actual end-to-end decryption
        if (encryptedMessage.startsWith("[Encrypted]")) {
            try {
                return new String(Base64.getDecoder().decode(encryptedMessage.substring("[Encrypted]".length())));
            } catch (IllegalArgumentException e) {
                // Not a valid Base64 string after the tag, or malformed
                return encryptedMessage; // Return as is, or handle error
            }
        }
        return encryptedMessage; // If not tagged as encrypted, return as is
    }
}

// Represents a connection to a single peer
class PeerConnection implements Runnable {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private P2PNode node;
    private String peerAddress; // Format: host:port
    private volatile boolean running = true;

    public PeerConnection(Socket socket, P2PNode node) throws IOException {
        this.socket = socket;
        this.node = node;
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.out = new PrintWriter(socket.getOutputStream(), true); // Auto-flush
        this.peerAddress = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
        System.out.println("Established connection with peer: " + peerAddress);
    }

    public String getPeerAddress() {
        return peerAddress;
    }

    public void sendMessage(String message) {
        if (!socket.isClosed() && socket.isConnected()) {
            String encryptedMessage = EncryptionUtil.encrypt(message);
            out.println(encryptedMessage);
        } else {
            System.err.println("Attempted to send message to closed/disconnected peer: " + peerAddress);
            stop(); // Mark for removal if socket is bad
        }
    }

    public void stop() {
        running = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            System.err.println("Error closing peer socket for " + peerAddress + ": " + e.getMessage());
        }
    }

    @Override
    public void run() {
        try {
            String line;
            while (running && (line = in.readLine()) != null) {
                String decryptedMessage = EncryptionUtil.decrypt(line);
                node.receiveMessage(peerAddress, decryptedMessage);
            }
        } catch (SocketException e) {
            if (running) { // Only print if not intentionally stopped
                System.out.println("Peer " + peerAddress + " disconnected.");
            }
        } catch (IOException e) {
            System.err.println("Error reading from peer " + peerAddress + ": " + e.getMessage());
        } finally {
            node.removePeer(this);
            System.out.println("Connection to " + peerAddress + " closed.");
            stop(); // Ensure socket is closed
        }
    }
}

// Main P2P Node class
public class P2PNode {
    private int port;
    private String nickname;
    private ServerSocket serverSocket;
    private ExecutorService executorService;
    private Map<String, PeerConnection> connectedPeers; // Map of peerAddress -> PeerConnection
    private volatile boolean running = true;

    public P2PNode(String nickname, int port) {
        this.nickname = nickname;
        this.port = port;
        this.connectedPeers = new ConcurrentHashMap<>();
        // Use a cached thread pool to handle multiple connections and tasks
        this.executorService = Executors.newCachedThreadPool();
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        System.out.println("P2P Node '" + nickname + "' started on port " + port);
        System.out.println("Local IP: " + InetAddress.getLocalHost().getHostAddress());

        // Start a thread to listen for incoming connections
        executorService.submit(this::listenForConnections);

        // Start a separate thread for handling user input (commands and messages)
        executorService.submit(this::handleUserInput);
    }

    private void listenForConnections() {
        try {
            while (running) {
                Socket clientSocket = serverSocket.accept();
                // Prevent connecting to self
                if (clientSocket.getInetAddress().equals(InetAddress.getLocalHost()) && clientSocket.getPort() == port) {
                    System.out.println("Attempted to connect to self, connection refused.");
                    clientSocket.close();
                    continue;
                }
                PeerConnection peer = new PeerConnection(clientSocket, this);
                connectedPeers.put(peer.getPeerAddress(), peer);
                executorService.submit(peer); // Start listening for messages from this peer
            }
        } catch (SocketException e) {
            if (running) { // Only print if not intentionally stopped during shutdown
                System.err.println("Server socket closed: " + e.getMessage());
            }
        } catch (IOException e) {
            System.err.println("Error accepting connection: " + e.getMessage());
        } finally {
            if (serverSocket != null && !serverSocket.isClosed()) {
                try {
                    serverSocket.close();
                } catch (IOException e) {
                    // Ignore
                }
            }
        }
    }

    private void handleUserInput() {
        Scanner scanner = new Scanner(System.in);
        System.out.println("\nCommands:");
        System.out.println("  connect <host> <port> - Connect to another peer");
        System.out.println("  send <message>        - Broadcast message to all connected peers");
        System.out.println("  peers                 - List connected peers");
        System.out.println("  exit                  - Shut down the node");
        System.out.print("> ");

        while (running) {
            try {
                String line = scanner.nextLine();
                String[] parts = line.split(" ", 2); // Split into command and argument

                switch (parts[0].toLowerCase()) {
                    case "connect":
                        if (parts.length > 1) {
                            String[] addrParts = parts[1].split(" ");
                            if (addrParts.length == 2) {
                                String host = addrParts[0];
                                int peerPort = Integer.parseInt(addrParts[1]);
                                connectToPeer(host, peerPort);
                            } else {
                                System.out.println("Usage: connect <host> <port>");
                            }
                        } else {
                            System.out.println("Usage: connect <host> <port>");
                        }
                        break;
                    case "send":
                        if (parts.length > 1) {
                            broadcastMessage(parts[1]);
                        } else {
                            System.out.println("Usage: send <message>");
                        }
                        break;
                    case "peers":
                        if (connectedPeers.isEmpty()) {
                            System.out.println("No connected peers.");
                        } else {
                            System.out.println("Connected Peers:");
                            connectedPeers.keySet().forEach(System.out::println);
                        }
                        break;
                    case "exit":
                        shutdown();
                        running = false; // Stop the input loop
                        break;
                    default:
                        System.out.println("Unknown command. Type 'help' for commands.");
                }
                if (running) System.out.print("> "); // Reprint prompt if still running
            } catch (NoSuchElementException e) {
                // Scanner closed, or input stream ended (e.g., Ctrl+D)
                if (running) { // Only if not already shutting down
                    System.out.println("\nInput stream closed. Shutting down.");
                    shutdown();
                }
                running = false;
            } catch (Exception e) {
                System.err.println("Error processing command: " + e.getMessage());
                if (running) System.out.print("> ");
            }
        }
        scanner.close();
    }

    public void connectToPeer(String host, int peerPort) {
        String peerAddress = host + ":" + peerPort;
        if (connectedPeers.containsKey(peerAddress)) {
            System.out.println("Already connected to " + peerAddress);
            return;
        }
        try {
            System.out.println("Attempting to connect to " + peerAddress + "...");
            Socket socket = new Socket(host, peerPort);
            PeerConnection peer = new PeerConnection(socket, this);
            connectedPeers.put(peerAddress, peer);
            executorService.submit(peer); // Start listening for messages from this new peer
            System.out.println("Successfully connected to " + peerAddress);
        } catch (ConnectException e) {
            System.err.println("Failed to connect to " + peerAddress + ": Connection refused. Is the peer running and port open?");
        } catch (IOException e) {
            System.err.println("Error connecting to peer " + peerAddress + ": " + e.getMessage());
        }
    }

    public void broadcastMessage(String message) {
        if (connectedPeers.isEmpty()) {
            System.out.println("No peers to send message to. Connect to someone first!");
            return;
        }
        String formattedMessage = String.format("[%s] %s: %s",
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                nickname, message);
        System.out.println("Sending: " + formattedMessage);
        // Iterate over a copy of values to avoid ConcurrentModificationException
        for (PeerConnection peer : new ArrayList<>(connectedPeers.values())) {
            peer.sendMessage(formattedMessage);
        }
    }

    public void receiveMessage(String senderAddress, String message) {
        System.out.println("\n" + senderAddress + " -> " + message);
        System.out.print("> "); // Reprint prompt after receiving a message
    }

    public void removePeer(PeerConnection peer) {
        connectedPeers.remove(peer.getPeerAddress());
        System.out.println("Peer " + peer.getPeerAddress() + " removed from active connections.");
    }

    public void shutdown() {
        running = false;
        System.out.println("\nShutting down P2P Node '" + nickname + "'...");
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close(); // This will unblock the accept() call
            }
        } catch (IOException e) {
            System.err.println("Error closing server socket: " + e.getMessage());
        }

        // Stop all connected peer threads
        for (PeerConnection peer : new ArrayList<>(connectedPeers.values())) {
            peer.stop(); // This will close their sockets and stop their run loops
        }
        connectedPeers.clear(); // Clear the map

        executorService.shutdown(); // Initiate shutdown
        try {
            if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                System.err.println("Executor service did not terminate gracefully. Forcing shutdown.");
                executorService.shutdownNow(); // Force shutdown if not terminated
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // Restore interrupt status
            executorService.shutdownNow();
        }
        System.out.println("Node '" + nickname + "' shut down completely.");
    }

    public static void main(String[] args) {
        if (args.length < 2) {
            System.out.println("Usage: java P2PNode <nickname> <port>");
            System.out.println("Example: java P2PNode Alice 8000");
            System.out.println("         java P2PNode Bob 8001");
            return;
        }

        String nickname = args[0];
        int port = Integer.parseInt(args[1]);

        P2PNode node = new P2PNode(nickname, port);
        try {
            node.start();
        } catch (IOException e) {
            System.err.println("Failed to start P2P Node: " + e.getMessage());
            node.shutdown(); // Ensure resources are cleaned up even on startup failure
        }
    }
}