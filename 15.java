import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

// --- 1. Data Structures for P2P Network ---

/**
 * Represents the network information for a peer.
 */
class PeerInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int nodeId;
    private final String host;
    private final int port;

    public PeerInfo(int nodeId, String host, int port) {
        this.nodeId = nodeId;
        this.host = host;
        this.port = port;
    }

    public int getNodeId() { return nodeId; }
    public String getHost() { return host; }
    public int getPort() { return port; }

    @Override
    public String toString() {
        return "Node-" + nodeId + " (" + host + ":" + port + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PeerInfo peerInfo = (PeerInfo) o;
        return nodeId == peerInfo.nodeId; // Node ID is unique identifier
    }

    @Override
    public int hashCode() {
        return Objects.hash(nodeId);
    }
}

/**
 * Represents metadata for a shared file.
 */
class FileMetadata implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String filename;
    private final long size; // in bytes

    public FileMetadata(String filename, long size) {
        this.filename = filename;
        this.size = size;
    }

    public String getFilename() { return filename; }
    public long getSize() { return size; }

    @Override
    public String toString() {
        return filename + " (" + (size / 1024) + " KB)";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FileMetadata that = (FileMetadata) o;
        return Objects.equals(filename, that.filename);
    }

    @Override
    public int hashCode() {
        return Objects.hash(filename);
    }
}

/**
 * Defines message types for communication.
 */
enum MessageType {
    // Bootstrap Server communication
    REGISTER_PEER,
    REGISTER_RESPONSE,

    // P2P Node communication
    HELLO, // Initial handshake, exchange peer lists
    PEER_LIST, // Send list of known peers
    ADVERTISE_FILES, // Send list of shared files
    FILE_SEARCH_REQUEST,
    FILE_SEARCH_RESPONSE,
    FILE_DOWNLOAD_REQUEST,
    FILE_DOWNLOAD_RESPONSE, // Not used for actual file data, just confirmation
    LEAVE // Graceful exit
}

/**
 * Generic message wrapper for P2P communication.
 */
class P2PMessage implements Serializable {
    private static final long serialVersionUID = 1L;
    private final MessageType type;
    private final Object payload;
    private final int senderNodeId; // For P2P communication

    public P2PMessage(MessageType type, Object payload, int senderNodeId) {
        this.type = type;
        this.payload = payload;
        this.senderNodeId = senderNodeId;
    }

    public MessageType getType() { return type; }
    public Object getPayload() { return payload; }
    public int getSenderNodeId() { return senderNodeId; }

    @Override
    public String toString() {
        return "P2PMessage{type=" + type + ", sender=" + senderNodeId + ", payload=" + payload + '}';
    }
}

// --- 2. Bootstrap Server ---

/**
 * A simple bootstrap server to help P2P nodes discover each other.
 * New nodes register with it and receive a list of existing peers.
 */
class BootstrapServer implements Runnable {
    private final int port;
    private final Map<Integer, PeerInfo> registeredPeers;
    private final AtomicInteger nextNodeId;
    private ServerSocket serverSocket;
    private final ExecutorService clientHandlerPool;
    private volatile boolean running;

    public BootstrapServer(int port) {
        this.port = port;
        this.registeredPeers = new ConcurrentHashMap<>();
        this.nextNodeId = new AtomicInteger(1); // Node IDs start from 1
        this.clientHandlerPool = Executors.newFixedThreadPool(10); // Max 10 concurrent clients
        this.running = false;
    }

    public void start() {
        running = true;
        new Thread(this, "BootstrapServer-Thread").start();
        System.out.println("Bootstrap Server started on port " + port);
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Error closing Bootstrap Server socket: " + e.getMessage());
        } finally {
            clientHandlerPool.shutdownNow();
            System.out.println("Bootstrap Server stopped.");
        }
    }

    @Override
    public void run() {
        try {
            serverSocket = new ServerSocket(port);
            while (running) {
                Socket clientSocket = serverSocket.accept();
                clientHandlerPool.submit(() -> handleClient(clientSocket));
            }
        } catch (IOException e) {
            if (running) { // Only log if not intentionally stopped
                System.err.println("Bootstrap Server error: " + e.getMessage());
            }
        }
    }

    private void handleClient(Socket clientSocket) {
        try (ObjectOutputStream oos = new ObjectOutputStream(clientSocket.getOutputStream());
             ObjectInputStream ois = new ObjectInputStream(clientSocket.getInputStream())) {

            P2PMessage request = (P2PMessage) ois.readObject();
            if (request.getType() == MessageType.REGISTER_PEER) {
                PeerInfo newPeerInfo = (PeerInfo) request.getPayload();
                int assignedId = nextNodeId.getAndIncrement();
                PeerInfo peerWithId = new PeerInfo(assignedId, newPeerInfo.getHost(), newPeerInfo.getPort());

                // Send back the assigned ID and current list of peers
                List<PeerInfo> currentPeers = new ArrayList<>(registeredPeers.values());
                oos.writeObject(new P2PMessage(MessageType.REGISTER_RESPONSE, new AbstractMap.SimpleEntry<>(peerWithId, currentPeers), 0));

                registeredPeers.put(assignedId, peerWithId);
                System.out.println("Bootstrap: Registered " + peerWithId + ". Total peers: " + registeredPeers.size());
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Bootstrap: Error handling client: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (IOException e) {
                System.err.println("Bootstrap: Error closing client socket: " + e.getMessage());
            }
        }
    }
}

// --- 3. P2PNode ---

/**
 * Represents a single peer in the P2P network.
 */
class P2PNode implements Runnable {
    private final int bootstrapPort;
    private final String sharedDirPath;
    private final String downloadDirPath;
    private final int myListenPort;

    private int nodeId;
    private PeerInfo myPeerInfo;
    private ServerSocket serverSocket;
    private final ExecutorService clientHandlerPool;
    private volatile boolean running;

    private final Map<Integer, PeerInfo> knownPeers; // Node ID -> PeerInfo
    private final Map<String, FileMetadata> localSharedFiles; // Filename -> FileMetadata
    // Distributed index: Node ID -> (Filename -> FileMetadata)
    private final Map<Integer, Map<String, FileMetadata>> peerFileIndex;

    private final ScheduledExecutorService scheduler;

    public P2PNode(int bootstrapPort, String sharedDirPath, String downloadDirPath, int myListenPort) {
        this.bootstrapPort = bootstrapPort;
        this.sharedDirPath = sharedDirPath;
        this.downloadDirPath = downloadDirPath;
        this.myListenPort = myListenPort;

        this.knownPeers = new ConcurrentHashMap<>();
        this.localSharedFiles = new ConcurrentHashMap<>();
        this.peerFileIndex = new ConcurrentHashMap<>();
        this.clientHandlerPool = Executors.newFixedThreadPool(5);
        this.scheduler = Executors.newScheduledThreadPool(2); // For periodic tasks
        this.running = false;
    }

    public int getNodeId() { return nodeId; }
    public int getMyListenPort() { return myListenPort; }
    public Map<String, FileMetadata> getLocalSharedFiles() { return Collections.unmodifiableMap(localSharedFiles); }
    public Map<Integer, Map<String, FileMetadata>> getPeerFileIndex() { return Collections.unmodifiableMap(peerFileIndex); }
    public Map<Integer, PeerInfo> getKnownPeers() { return Collections.unmodifiableMap(knownPeers); }

    public void start() {
        running = true;
        setupDirectories();
        loadLocalSharedFiles();
        registerWithBootstrap();

        if (nodeId == 0) { // Registration failed
            System.err.println("Node failed to register with Bootstrap Server. Exiting.");
            stop();
            return;
        }

        new Thread(this, "P2PNode-" + nodeId + "-Listener").start(); // Start listening for incoming connections
        System.out.println("P2P Node " + nodeId + " started on port " + myListenPort + ".");

        // Schedule periodic tasks
        scheduler.scheduleAtFixedRate(this::discoverPeers, 5, 30, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(this::advertiseFiles, 10, 60, TimeUnit.SECONDS);
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            // Inform peers about leaving (optional, for graceful shutdown)
            sendLeaveMessage();
        } catch (IOException e) {
            System.err.println("Node " + nodeId + ": Error closing server socket: " + e.getMessage());
        } finally {
            clientHandlerPool.shutdownNow();
            scheduler.shutdownNow();
            System.out.println("P2P Node " + nodeId + " stopped.");
        }
    }

    private void setupDirectories() {
        try {
            Files.createDirectories(Paths.get(sharedDirPath));
            Files.createDirectories(Paths.get(downloadDirPath));
        } catch (IOException e) {
            System.err.println("Node " + nodeId + ": Error setting up directories: " + e.getMessage());
        }
    }

    private void loadLocalSharedFiles() {
        try {
            Files.list(Paths.get(sharedDirPath))
                 .filter(Files::isRegularFile)
                 .forEach(path -> {
                     File file = path.toFile();
                     localSharedFiles.put(file.getName(), new FileMetadata(file.getName(), file.length()));
                 });
            System.out.println("Node " + nodeId + ": Loaded " + localSharedFiles.size() + " local shared files.");
        } catch (IOException e) {
            System.err.println("Node " + nodeId + ": Error loading local shared files: " + e.getMessage());
        }
    }

    private void registerWithBootstrap() {
        try (Socket socket = new Socket("localhost", bootstrapPort);
             ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream ois = new ObjectInputStream(socket.getInputStream())) {

            PeerInfo tempPeerInfo = new PeerInfo(0, "localhost", myListenPort); // Temp ID for registration
            oos.writeObject(new P2PMessage(MessageType.REGISTER_PEER, tempPeerInfo, 0));

            P2PMessage response = (P2PMessage) ois.readObject();
            if (response.getType() == MessageType.REGISTER_RESPONSE) {
                AbstractMap.SimpleEntry<PeerInfo, List<PeerInfo>> payload = (AbstractMap.SimpleEntry<PeerInfo, List<PeerInfo>>) response.getPayload();
                this.myPeerInfo = payload.getKey();
                this.nodeId = myPeerInfo.getNodeId();
                List<PeerInfo> initialPeers = payload.getValue();

                initialPeers.forEach(peer -> {
                    if (!peer.equals(myPeerInfo)) {
                        knownPeers.put(peer.getNodeId(), peer);
                    }
                });
                System.out.println("Node " + nodeId + ": Registered with bootstrap. Received " + knownPeers.size() + " initial peers.");
            }
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Node " + nodeId + ": Failed to register with Bootstrap Server: " + e.getMessage());
            this.nodeId = 0; // Indicate failure
        }
    }

    // --- P2P Communication Logic ---

    @Override
    public void run() {
        try {
            serverSocket = new ServerSocket(myListenPort);
            while (running) {
                Socket clientSocket = serverSocket.accept();
                clientHandlerPool.submit(() -> handleIncomingConnection(clientSocket));
            }
        } catch (IOException e) {
            if (running) {
                System.err.println("Node " + nodeId + ": Listener error: " + e.getMessage());
            }
        }
    }

    private void handleIncomingConnection(Socket clientSocket) {
        try (ObjectOutputStream oos = new ObjectOutputStream(clientSocket.getOutputStream());
             ObjectInputStream ois = new ObjectInputStream(clientSocket.getInputStream())) {

            P2PMessage request = (P2PMessage) ois.readObject();
            System.out.println("Node " + nodeId + ": Received " + request.getType() + " from Node " + request.getSenderNodeId());

            switch (request.getType()) {
                case HELLO:
                    // A new peer is saying hello, add it to known peers and send our list
                    PeerInfo newPeer = (PeerInfo) request.getPayload();
                    if (!newPeer.equals(myPeerInfo)) {
                        knownPeers.put(newPeer.getNodeId(), newPeer);
                        System.out.println("Node " + nodeId + ": Added new peer " + newPeer);
                    }
                    // Send back our known peers
                    oos.writeObject(new P2PMessage(MessageType.PEER_LIST, new ArrayList<>(knownPeers.values()), nodeId));
                    break;
                case PEER_LIST:
                    // Received a list of peers from another node
                    List<PeerInfo> receivedPeers = (List<PeerInfo>) request.getPayload();
                    receivedPeers.forEach(peer -> {
                        if (!peer.equals(myPeerInfo) && !knownPeers.containsKey(peer.getNodeId())) {
                            knownPeers.put(peer.getNodeId(), peer);
                            System.out.println("Node " + nodeId + ": Learned about new peer " + peer);
                        }
                    });
                    break;
                case ADVERTISE_FILES:
                    // Received shared files from a peer
                    Map<String, FileMetadata> advertisedFiles = (Map<String, FileMetadata>) request.getPayload();
                    peerFileIndex.put(request.getSenderNodeId(), advertisedFiles);
                    System.out.println("Node " + nodeId + ": Updated file index for Node " + request.getSenderNodeId() + " (" + advertisedFiles.size() + " files)");
                    break;
                case FILE_SEARCH_REQUEST:
                    String searchFilename = (String) request.getPayload();
                    if (localSharedFiles.containsKey(searchFilename)) {
                        oos.writeObject(new P2PMessage(MessageType.FILE_SEARCH_RESPONSE, localSharedFiles.get(searchFilename), nodeId));
                    } else {
                        oos.writeObject(new P2PMessage(MessageType.FILE_SEARCH_RESPONSE, null, nodeId)); // File not found
                    }
                    break;
                case FILE_DOWNLOAD_REQUEST:
                    String downloadFilename = (String) request.getPayload();
                    File fileToServe = Paths.get(sharedDirPath, downloadFilename).toFile();
                    if (fileToServe.exists() && fileToServe.isFile()) {
                        oos.writeObject(new P2PMessage(MessageType.FILE_DOWNLOAD_RESPONSE, "OK", nodeId)); // Confirm ready to send
                        // Now send the actual file bytes
                        try (FileInputStream fis = new FileInputStream(fileToServe);
                             BufferedOutputStream bos = new BufferedOutputStream(clientSocket.getOutputStream())) {
                            byte[] buffer = new byte[4096];
                            int bytesRead;
                            while ((bytesRead = fis.read(buffer)) != -1) {
                                bos.write(buffer, 0, bytesRead);
                            }
                            bos.flush();
                            System.out.println("Node " + nodeId + ": Sent file '" + downloadFilename + "' to Node " + request.getSenderNodeId());
                        }
                    } else {
                        oos.writeObject(new P2PMessage(MessageType.FILE_DOWNLOAD_RESPONSE, "NOT_FOUND", nodeId));
                    }
                    break;
                case LEAVE:
                    knownPeers.remove(request.getSenderNodeId());
                    peerFileIndex.remove(request.getSenderNodeId());
                    System.out.println("Node " + nodeId + ": Node " + request.getSenderNodeId() + " has left the network.");
                    break;
                default:
                    System.out.println("Node " + nodeId + ": Unknown message type: " + request.getType());
            }
        } catch (SocketException e) {
            System.err.println("Node " + nodeId + ": Peer Node " + request.getSenderNodeId() + " disconnected unexpectedly: " + e.getMessage());
            knownPeers.remove(request.getSenderNodeId());
            peerFileIndex.remove(request.getSenderNodeId());
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Node " + nodeId + ": Error handling incoming connection: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (IOException e) {
                System.err.println("Node " + nodeId + ": Error closing client socket: " + e.getMessage());
            }
        }
    }

    private void sendMessageToPeer(PeerInfo targetPeer, P2PMessage message) {
        try (Socket socket = new Socket(targetPeer.getHost(), targetPeer.getPort());
             ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream ois = new ObjectInputStream(socket.getInputStream())) {

            oos.writeObject(message);
            // For some messages, we expect a response
            if (message.getType() == MessageType.HELLO) {
                P2PMessage response = (P2PMessage) ois.readObject();
                if (response.getType() == MessageType.PEER_LIST) {
                    List<PeerInfo> receivedPeers = (List<PeerInfo>) response.getPayload();
                    receivedPeers.forEach(peer -> {
                        if (!peer.equals(myPeerInfo) && !knownPeers.containsKey(peer.getNodeId())) {
                            knownPeers.put(peer.getNodeId(), peer);
                            System.out.println("Node " + nodeId + ": Learned about new peer " + peer + " from " + targetPeer.getNodeId());
                        }
                    });
                }
            }
        } catch (ConnectException e) {
            System.err.println("Node " + nodeId + ": Could not connect to peer " + targetPeer + ". Removing from known peers.");
            knownPeers.remove(targetPeer.getNodeId());
            peerFileIndex.remove(targetPeer.getNodeId());
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Node " + nodeId + ": Error sending " + message.getType() + " to " + targetPeer + ": " + e.getMessage());
        }
    }

    // --- Scheduled Tasks ---

    private void discoverPeers() {
        System.out.println("Node " + nodeId + ": Discovering peers...");
        knownPeers.values().forEach(peer -> {
            sendMessageToPeer(peer, new P2PMessage(MessageType.HELLO, myPeerInfo, nodeId));
        });
    }

    private void advertiseFiles() {
        System.out.println("Node " + nodeId + ": Advertising " + localSharedFiles.size() + " files...");
        knownPeers.values().forEach(peer -> {
            sendMessageToPeer(peer, new P2PMessage(MessageType.ADVERTISE_FILES, localSharedFiles, nodeId));
        });
    }

    private void sendLeaveMessage() {
        System.out.println("Node " + nodeId + ": Sending leave message to known peers...");
        knownPeers.values().forEach(peer -> {
            sendMessageToPeer(peer, new P2PMessage(MessageType.LEAVE, null, nodeId));
        });
    }

    // --- User Actions ---

    public void shareFile(String filename) {
        File file = Paths.get(sharedDirPath, filename).toFile();
        if (file.exists() && file.isFile()) {
            localSharedFiles.put(filename, new FileMetadata(filename, file.length()));
            System.out.println("Node " + nodeId + ": Started sharing '" + filename + "'.");
            advertiseFiles(); // Immediately advertise new file
        } else {
            System.out.println("Node " + nodeId + ": File '" + filename + "' not found in shared directory.");
        }
    }

    public Map<Integer, FileMetadata> searchFile(String filename) {
        System.out.println("Node " + nodeId + ": Searching for '" + filename + "'...");
        Map<Integer, FileMetadata> results = new ConcurrentHashMap<>();

        // Check local files first
        if (localSharedFiles.containsKey(filename)) {
            results.put(nodeId, localSharedFiles.get(filename));
        }

        // Query known peers
        knownPeers.values().forEach(peer -> {
            try (Socket socket = new Socket(peer.getHost(), peer.getPort());
                 ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream());
                 ObjectInputStream ois = new ObjectInputStream(socket.getInputStream())) {

                oos.writeObject(new P2PMessage(MessageType.FILE_SEARCH_REQUEST, filename, nodeId));
                P2PMessage response = (P2PMessage) ois.readObject();

                if (response.getType() == MessageType.FILE_SEARCH_RESPONSE && response.getPayload() instanceof FileMetadata) {
                    FileMetadata metadata = (FileMetadata) response.getPayload();
                    results.put(peer.getNodeId(), metadata);
                    System.out.println("Node " + nodeId + ": Found '" + filename + "' on " + peer);
                }
            } catch (ConnectException e) {
                System.err.println("Node " + nodeId + ": Peer " + peer + " is offline. Removing.");
                knownPeers.remove(peer.getNodeId());
                peerFileIndex.remove(peer.getNodeId());
            } catch (IOException | ClassNotFoundException e) {
                System.err.println("Node " + nodeId + ": Error searching peer " + peer + ": " + e.getMessage());
            }
        });
        return results;
    }

    public boolean downloadFile(int peerId, String filename) {
        PeerInfo targetPeer = knownPeers.get(peerId);
        if (targetPeer == null) {
            System.out.println("Node " + nodeId + ": Peer " + peerId + " not found in known peers.");
            return false;
        }

        System.out.println("Node " + nodeId + ": Requesting '" + filename + "' from " + targetPeer + "...");
        try (Socket socket = new Socket(targetPeer.getHost(), targetPeer.getPort());
             ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream ois = new ObjectInputStream(socket.getInputStream())) {

            oos.writeObject(new P2PMessage(MessageType.FILE_DOWNLOAD_REQUEST, filename, nodeId));
            P2PMessage response = (P2PMessage) ois.readObject();

            if (response.getType() == MessageType.FILE_DOWNLOAD_RESPONSE && "OK".equals(response.getPayload())) {
                // Peer is ready to send, now receive file bytes
                try (BufferedInputStream bis = new BufferedInputStream(ois); // Use OIS for object header, then BIS for raw bytes
                     FileOutputStream fos = new FileOutputStream(Paths.get(downloadDirPath, filename).toFile())) {

                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    long totalBytesReceived = 0;
                    long fileSize = peerFileIndex.getOrDefault(peerId, Collections.emptyMap())
                                                 .getOrDefault(filename, new FileMetadata(filename, 0))
                                                 .getSize();

                    // Read until EOF or expected file size (simple check)
                    while (totalBytesReceived < fileSize && (bytesRead = bis.read(buffer)) != -1) {
                        fos.write(buffer, 0, bytesRead);
                        totalBytesReceived += bytesRead;
                    }
                    fos.flush();
                    System.out.println("Node " + nodeId + ": Downloaded '" + filename + "' (" + (totalBytesReceived / 1024) + " KB) from " + targetPeer);
                    return true;
                }
            } else {
                System.out.println("Node " + nodeId + ": Download request failed: " + response.getPayload());
                return false;
            }

        } catch (ConnectException e) {
            System.err.println("Node " + nodeId + ": Peer " + targetPeer + " is offline. Removing from known peers.");
            knownPeers.remove(targetPeer.getNodeId());
            peerFileIndex.remove(targetPeer.getNodeId());
            return false;
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Node " + nodeId + ": Error downloading '" + filename + "' from " + targetPeer + ": " + e.getMessage());
            return false;
        }
    }
}

// --- 4. Main Application ---

public class P2PFileSharingApp {
    private static final int BOOTSTRAP_PORT = 8000;
    private static final Map<Integer, P2PNode> activeNodes = new ConcurrentHashMap<>();
    private static BootstrapServer bootstrapServer;
    private static final AtomicInteger nextPeerPort = new AtomicInteger(8001); // Start peer ports from 8001

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        bootstrapServer = new BootstrapServer(BOOTSTRAP_PORT);
        bootstrapServer.start();

        System.out.println("\n--- Siemens P2P File Sharing Network Simulator ---");
        System.out.println("Commands:");
        System.out.println("  create_node          - Create and start a new P2P node");
        System.out.println("  share <nodeId> <file> - Share a file from a node's shared directory");
        System.out.println("  search <nodeId> <file> - Search for a file across the network");
        System.out.println("  download <nodeId> <peerId> <file> - Download a file from a specific peer");
        System.out.println("  list_local <nodeId>  - List files shared by a node");
        System.out.println("  list_peers <nodeId>  - List peers known by a node");
        System.out.println("  list_index <nodeId>  - List files known to be shared by other peers");
        System.out.println("  stop <nodeId>        - Stop a specific P2P node");
        System.out.println("  exit                 - Stop all nodes and the bootstrap server");

        while (true) {
            System.out.print("\nSIM> ");
            String line = scanner.nextLine();
            String[] parts = line.split(" ");

            try {
                switch (parts[0].toLowerCase()) {
                    case "create_node":
                        createNode();
                        break;
                    case "share":
                        if (parts.length < 3) { System.out.println("Usage: share <nodeId> <file>"); break; }
                        int shareNodeId = Integer.parseInt(parts[1]);
                        String shareFilename = parts[2];
                        P2PNode shareNode = activeNodes.get(shareNodeId);
                        if (shareNode != null) {
                            shareNode.shareFile(shareFilename);
                        } else { System.out.println("Node " + shareNodeId + " not found."); }
                        break;
                    case "search":
                        if (parts.length < 3) { System.out.println("Usage: search <nodeId> <file>"); break; }
                        int searchNodeId = Integer.parseInt(parts[1]);
                        String searchFilename = parts[2];
                        P2PNode searchNode = activeNodes.get(searchNodeId);
                        if (searchNode != null) {
                            Map<Integer, FileMetadata> results = searchNode.searchFile(searchFilename);
                            if (results.isEmpty()) {
                                System.out.println("File '" + searchFilename + "' not found on any known peer.");
                            } else {
                                System.out.println("Found '" + searchFilename + "' on:");
                                results.forEach((id, metadata) -> System.out.println("  Node " + id + " " + metadata));
                            }
                        } else { System.out.println("Node " + searchNodeId + " not found."); }
                        break;
                    case "download":
                        if (parts.length < 4) { System.out.println("Usage: download <nodeId> <peerId> <file>"); break; }
                        int downloadNodeId = Integer.parseInt(parts[1]);
                        int targetPeerId = Integer.parseInt(parts[2]);
                        String downloadFilename = parts[3];
                        P2PNode downloadNode = activeNodes.get(downloadNodeId);
                        if (downloadNode != null) {
                            downloadNode.downloadFile(targetPeerId, downloadFilename);
                        } else { System.out.println("Node " + downloadNodeId + " not found."); }
                        break;
                    case "list_local":
                        if (parts.length < 2) { System.out.println("Usage: list_local <nodeId>"); break; }
                        int listLocalNodeId = Integer.parseInt(parts[1]);
                        P2PNode listLocalNode = activeNodes.get(listLocalNodeId);
                        if (listLocalNode != null) {
                            System.out.println("Node " + listLocalNodeId + " local shared files:");
                            if (listLocalNode.getLocalSharedFiles().isEmpty()) {
                                System.out.println("  No files shared locally.");
                            } else {
                                listLocalNode.getLocalSharedFiles().values().forEach(f -> System.out.println("  - " + f));
                            }
                        } else { System.out.println("Node " + listLocalNodeId + " not found."); }
                        break;
                    case "list_peers":
                        if (parts.length < 2) { System.out.println("Usage: list_peers <nodeId>"); break; }
                        int listPeersNodeId = Integer.parseInt(parts[1]);
                        P2PNode listPeersNode = activeNodes.get(listPeersNodeId);
                        if (listPeersNode != null) {
                            System.out.println("Node " + listPeersNodeId + " known peers:");
                            if (listPeersNode.getKnownPeers().isEmpty()) {
                                System.out.println("  No peers known.");
                            } else {
                                listPeersNode.getKnownPeers().values().forEach(p -> System.out.println("  - " + p));
                            }
                        } else { System.out.println("Node " + listPeersNodeId + " not found."); }
                        break;
                    case "list_index":
                        if (parts.length < 2) { System.out.println("Usage: list_index <nodeId>"); break; }
                        int listIndexNodeId = Integer.parseInt(parts[1]);
                        P2PNode listIndexNode = activeNodes.get(listIndexNodeId);
                        if (listIndexNode != null) {
                            System.out.println("Node " + listIndexNodeId + " peer file index:");
                            if (listIndexNode.getPeerFileIndex().isEmpty()) {
                                System.out.println("  Index is empty.");
                            } else {
                                listIndexNode.getPeerFileIndex().forEach((peerId, files) -> {
                                    System.out.println("  Node " + peerId + " shares:");
                                    files.values().forEach(f -> System.out.println("    - " + f));
                                });
                            }
                        } else { System.out.println("Node " + listIndexNodeId + " not found."); }
                        break;
                    case "stop":
                        if (parts.length < 2) { System.out.println("Usage: stop <nodeId>"); break; }
                        int stopNodeId = Integer.parseInt(parts[1]);
                        P2PNode nodeToStop = activeNodes.remove(stopNodeId);
                        if (nodeToStop != null) {
                            nodeToStop.stop();
                        } else { System.out.println("Node " + stopNodeId + " not found."); }
                        break;
                    case "exit":
                        activeNodes.values().forEach(P2PNode::stop);
                        bootstrapServer.stop();
                        System.out.println("Simulator shut down.");
                        scanner.close();
                        return;
                    default:
                        System.out.println("Unknown command.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Invalid number format. Please check node IDs.");
            } catch (Exception e) {
                System.err.println("An error occurred: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    private static void createNode() throws IOException {
        int port = nextPeerPort.getAndIncrement();
        String sharedDir = "node_" + port + "_shared";
        String downloadDir = "node_" + port + "_downloads";

        System.out.println("Creating directories: " + sharedDir + " and " + downloadDir);
        Files.createDirectories(Paths.get(sharedDir));
        Files.createDirectories(Paths.get(downloadDir));

        P2PNode node = new P2PNode(BOOTSTRAP_PORT, sharedDir, downloadDir, port);
        node.start();
        activeNodes.put(node.getNodeId(), node);
        System.out.println("Created P2P Node " + node.getNodeId() + " on port " + port + ".");
        System.out.println("Shared files from: " + sharedDir);
        System.out.println("Downloads to: " + downloadDir);
    }
}