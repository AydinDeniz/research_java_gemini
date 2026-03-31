import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.*;

// --- 1. GameMessage (Communication Protocol) ---

/**
 * Universal message wrapper for client-server communication.
 * All messages exchanged will be instances of this class.
 */
class GameMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum MessageType {
        JOIN_REQUEST,
        JOIN_RESPONSE,
        PLAYER_INPUT,
        GAME_STATE_UPDATE,
        DISCONNECT
    }

    private final MessageType type;
    private final Object payload; // Can be PlayerInput, GameState, String (for errors), etc.
    private final long timestamp; // For potential latency tracking

    public GameMessage(MessageType type, Object payload) {
        this.type = type;
        this.payload = payload;
        this.timestamp = System.currentTimeMillis();
    }

    public MessageType getType() { return type; }
    public Object getPayload() { return payload; }
    public long getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return "GameMessage{" +
               "type=" + type +
               ", payload=" + payload +
               ", timestamp=" + timestamp +
               '}';
    }
}

// --- 2. PlayerInput (Client Actions) ---

/**
 * Represents a player's input action.
 */
class PlayerInput implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Direction { UP, DOWN, LEFT, RIGHT, NONE }

    private final int playerId;
    private final Direction direction;
    private final boolean action; // e.g., shoot, interact

    public PlayerInput(int playerId, Direction direction, boolean action) {
        this.playerId = playerId;
        this.direction = direction;
        this.action = action;
    }

    public int getPlayerId() { return playerId; }
    public Direction getDirection() { return direction; }
    public boolean isAction() { return action; }

    @Override
    public String toString() {
        return "PlayerInput{playerId=" + playerId + ", direction=" + direction + ", action=" + action + '}';
    }
}

// --- 3. Player (Game Entity) ---

/**
 * Represents a player in the game world.
 */
class Player implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final String name;
    private int x;
    private int y;
    private int score;

    public Player(int id, String name, int x, int y) {
        this.id = id;
        this.name = name;
        this.x = x;
        this.y = y;
        this.score = 0;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getScore() { return score; }

    public void setX(int x) { this.x = x; }
    public void setY(int y) { this.y = y; }
    public void addScore(int points) { this.score += points; }

    // For simplicity, make a copy for game state updates
    public Player copy() {
        Player p = new Player(this.id, this.name, this.x, this.y);
        p.score = this.score;
        return p;
    }

    @Override
    public String toString() {
        return "Player{" +
               "id=" + id +
               ", name='" + name + '\'' +
               ", x=" + x +
               ", y=" + y +
               ", score=" + score +
               '}';
    }
}

// --- 4. GameState (Authoritative Game World) ---

/**
 * Represents the current authoritative state of the game world.
 * This object is synchronized and sent to all clients.
 */
class GameState implements Serializable {
    private static final long serialVersionUID = 1L;

    private final ConcurrentHashMap<Integer, Player> players;
    private final int gameWidth;
    private final int gameHeight;

    public GameState(int gameWidth, int gameHeight) {
        this.players = new ConcurrentHashMap<>();
        this.gameWidth = gameWidth;
        this.gameHeight = gameHeight;
    }

    public ConcurrentHashMap<Integer, Player> getPlayers() {
        return players;
    }

    public int getGameWidth() { return gameWidth; }
    public int getGameHeight() { return gameHeight; }

    public void addPlayer(Player player) {
        players.put(player.getId(), player);
    }

    public void removePlayer(int playerId) {
        players.remove(playerId);
    }

    // Creates a deep copy of the GameState for sending to clients
    public GameState copy() {
        GameState copy = new GameState(this.gameWidth, this.gameHeight);
        for (Player p : this.players.values()) {
            copy.addPlayer(p.copy()); // Ensure player objects are also copied
        }
        return copy;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("--- Game State ---\n");
        sb.append("Map Size: ").append(gameWidth).append("x").append(gameHeight).append("\n");
        players.values().forEach(p -> sb.append("  ").append(p).append("\n"));
        sb.append("------------------");
        return sb.toString();
    }
}

// --- 5. GameLoop (Game Logic and Updates) ---

/**
 * The main game loop responsible for processing inputs, updating game state,
 * and broadcasting updates to clients.
 */
class GameLoop implements Runnable {
    private final GameState gameState;
    private final ConcurrentLinkedQueue<PlayerInput> inputQueue;
    private final ConcurrentHashMap<Integer, ClientHandler> clientHandlers; // Reference to send updates
    private final int tickRateHz; // Game ticks per second
    private final long tickRateMillis;
    private volatile boolean running;

    public GameLoop(GameState gameState, ConcurrentHashMap<Integer, ClientHandler> clientHandlers, int tickRateHz) {
        this.gameState = gameState;
        this.clientHandlers = clientHandlers;
        this.inputQueue = new ConcurrentLinkedQueue<>();
        this.tickRateHz = tickRateHz;
        this.tickRateMillis = 1000 / tickRateHz;
        this.running = false;
    }

    public void addInput(PlayerInput input) {
        inputQueue.offer(input);
    }

    public void start() {
        if (!running) {
            running = true;
            new Thread(this, "GameLoop-Thread").start();
            System.out.println("GameLoop started at " + tickRateHz + " Hz.");
        }
    }

    public void stop() {
        running = false;
        System.out.println("GameLoop stopped.");
    }

    @Override
    public void run() {
        long lastTickTime = System.currentTimeMillis();
        while (running) {
            long now = System.currentTimeMillis();
            long elapsedTime = now - lastTickTime;

            if (elapsedTime >= tickRateMillis) {
                lastTickTime = now;
                processInputs();
                updateGameState();
                broadcastGameState();
            } else {
                try {
                    Thread.sleep(tickRateMillis - elapsedTime);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.err.println("GameLoop interrupted: " + e.getMessage());
                    running = false;
                }
            }
        }
    }

    private void processInputs() {
        PlayerInput input;
        while ((input = inputQueue.poll()) != null) {
            Player player = gameState.getPlayers().get(input.getPlayerId());
            if (player != null) {
                // Apply input to player state
                int moveSpeed = 5; // Pixels per tick
                switch (input.getDirection()) {
                    case UP: player.setY(Math.max(0, player.getY() - moveSpeed)); break;
                    case DOWN: player.setY(Math.min(gameState.getGameHeight() - 1, player.getY() + moveSpeed)); break;
                    case LEFT: player.setX(Math.max(0, player.getX() - moveSpeed)); break;
                    case RIGHT: player.setX(Math.min(gameState.getGameWidth() - 1, player.getX() + moveSpeed)); break;
                    case NONE: // No movement, maybe just an action
                        if (input.isAction()) {
                            // Simulate an action, e.g., score a point
                            player.addScore(1);
                            System.out.println("Player " + player.getName() + " scored! New score: " + player.getScore());
                        }
                        break;
                }
            }
        }
    }

    private void updateGameState() {
        // Any general game world updates not tied to specific player inputs
        // e.g., NPC movement, item spawning, physics calculations
    }

    private void broadcastGameState() {
        GameState stateToSend = gameState.copy(); // Send a copy to avoid concurrent modification issues
        GameMessage updateMessage = new GameMessage(GameMessage.MessageType.GAME_STATE_UPDATE, stateToSend);

        clientHandlers.values().forEach(handler -> handler.sendGameMessage(updateMessage));
    }
}

// --- 6. ClientHandler (Per-Client Communication) ---

/**
 * Handles communication for a single connected client.
 * Runs in its own thread.
 */
class ClientHandler implements Runnable {
    private final Socket clientSocket;
    private final int playerId;
    private final GameLoop gameLoop;
    private final GameState gameState;
    private final ConcurrentHashMap<Integer, ClientHandler> clientHandlers;

    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private volatile boolean running;

    public ClientHandler(Socket clientSocket, int playerId, GameLoop gameLoop, GameState gameState, ConcurrentHashMap<Integer, ClientHandler> clientHandlers) {
        this.clientSocket = clientSocket;
        this.playerId = playerId;
        this.gameLoop = gameLoop;
        this.gameState = gameState;
        this.clientHandlers = clientHandlers;
        this.running = false;
    }

    public int getPlayerId() {
        return playerId;
    }

    public void start() {
        if (!running) {
            running = true;
            new Thread(this, "ClientHandler-" + playerId).start();
        }
    }

    public void stop() {
        running = false;
        try {
            if (oos != null) oos.close();
            if (ois != null) ois.close();
            if (clientSocket != null && !clientSocket.isClosed()) clientSocket.close();
        } catch (IOException e) {
            System.err.println("ClientHandler-" + playerId + ": Error closing resources: " + e.getMessage());
        }
    }

    @Override
    public void run() {
        try {
            oos = new ObjectOutputStream(clientSocket.getOutputStream());
            ois = new ObjectInputStream(clientSocket.getInputStream());

            // 1. Handle JOIN_REQUEST
            GameMessage joinRequest = (GameMessage) ois.readObject();
            if (joinRequest.getType() == GameMessage.MessageType.JOIN_REQUEST) {
                String playerName = (String) joinRequest.getPayload();
                Player newPlayer = new Player(playerId, playerName, gameState.getGameWidth() / 2, gameState.getGameHeight() / 2);
                gameState.addPlayer(newPlayer);
                System.out.println("Player " + playerName + " (ID: " + playerId + ") joined from " + clientSocket.getInetAddress());

                // Send JOIN_RESPONSE with assigned player ID and initial game state
                GameMessage joinResponse = new GameMessage(GameMessage.MessageType.JOIN_RESPONSE, newPlayer);
                sendGameMessage(joinResponse);

                // Add this handler to the active list
                clientHandlers.put(playerId, this);

                // 2. Main loop for receiving player inputs
                while (running) {
                    GameMessage message = (GameMessage) ois.readObject();
                    if (message.getType() == GameMessage.MessageType.PLAYER_INPUT) {
                        PlayerInput input = (PlayerInput) message.getPayload();
                        gameLoop.addInput(input);
                    } else if (message.getType() == GameMessage.MessageType.DISCONNECT) {
                        System.out.println("Player " + playerName + " (ID: " + playerId + ") disconnected gracefully.");
                        break; // Exit loop
                    }
                }
            } else {
                System.err.println("ClientHandler-" + playerId + ": Unexpected initial message type: " + joinRequest.getType());
            }

        } catch (SocketException e) {
            System.out.println("ClientHandler-" + playerId + ": Player disconnected unexpectedly: " + e.getMessage());
        } catch (EOFException e) {
            System.out.println("ClientHandler-" + playerId + ": Client stream ended (disconnected).");
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("ClientHandler-" + playerId + ": Error during communication: " + e.getMessage());
        } finally {
            cleanup();
        }
    }

    private void cleanup() {
        System.out.println("ClientHandler-" + playerId + ": Cleaning up.");
        gameState.removePlayer(playerId);
        clientHandlers.remove(playerId);
        stop(); // Ensure all resources are closed
    }

    // Thread-safe method to send messages to this client
    public void sendGameMessage(GameMessage message) {
        if (running && !clientSocket.isClosed()) {
            try {
                oos.writeObject(message);
                oos.flush();
            } catch (IOException e) {
                System.err.println("ClientHandler-" + playerId + ": Failed to send message: " + e.getMessage());
                // If sending fails, assume client is disconnected and clean up
                cleanup();
            }
        }
    }
}

// --- 7. GameServer (Main Server Application) ---

/**
 * The main game server application.
 * Initializes the game state, starts the game loop, and accepts client connections.
 */
public class GameServer {
    private static final int PORT = 8080;
    private static final int GAME_WIDTH = 800;
    private static final int GAME_HEIGHT = 600;
    private static final int GAME_TICK_RATE_HZ = 20; // 20 updates per second

    private ServerSocket serverSocket;
    private final ExecutorService clientConnectionPool;
    private final ConcurrentHashMap<Integer, ClientHandler> clientHandlers;
    private final GameState gameState;
    private final GameLoop gameLoop;
    private final AtomicInteger nextPlayerId;
    private volatile boolean running;

    public GameServer() {
        this.clientConnectionPool = Executors.newCachedThreadPool(); // Handles new client connections
        this.clientHandlers = new ConcurrentHashMap<>();
        this.gameState = new GameState(GAME_WIDTH, GAME_HEIGHT);
        this.gameLoop = new GameLoop(gameState, clientHandlers, GAME_TICK_RATE_HZ);
        this.nextPlayerId = new AtomicInteger(1);
        this.running = false;
    }

    public void start() {
        try {
            serverSocket = new ServerSocket(PORT);
            System.out.println("Game Server started on port " + PORT + ".");
            running = true;

            gameLoop.start(); // Start the game logic loop

            // Start accepting new client connections
            while (running) {
                Socket clientSocket = serverSocket.accept();
                int playerId = nextPlayerId.getAndIncrement();
                ClientHandler handler = new ClientHandler(clientSocket, playerId, gameLoop, gameState, clientHandlers);
                handler.start(); // Start the client handler in its own thread
            }
        } catch (IOException e) {
            if (running) { // Only log if not intentionally stopped
                System.err.println("Game Server error: " + e.getMessage());
            }
        } finally {
            stop();
        }
    }

    public void stop() {
        running = false;
        System.out.println("Game Server shutting down...");

        gameLoop.stop(); // Stop the game loop

        // Disconnect all clients
        clientHandlers.values().forEach(ClientHandler::stop);
        clientHandlers.clear();

        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            System.err.println("Error closing server socket: " + e.getMessage());
        } finally {
            clientConnectionPool.shutdownNow(); // Force shutdown of any pending tasks
            System.out.println("Game Server stopped.");
        }
    }

    public static void main(String[] args) {
        GameServer server = new GameServer();
        // Add a shutdown hook to ensure graceful shutdown on Ctrl+C
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.start();
    }
}

// --- 8. GameClient (for Testing and Demonstration) ---

/**
 * A simple client to connect to the GameServer, send inputs, and display game state.
 * You can run multiple instances of this client.
 */
class GameClient implements Runnable {
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 8080;

    private final String playerName;
    private Socket socket;
    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private int myPlayerId = -1;
    private volatile boolean running;

    public GameClient(String playerName) {
        this.playerName = playerName;
        this.running = false;
    }

    public void start() {
        if (!running) {
            running = true;
            new Thread(this, "GameClient-" + playerName).start();
        }
    }

    public void stop() {
        running = false;
        try {
            if (oos != null) oos.close();
            if (ois != null) ois.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {
            System.err.println("Client-" + playerName + ": Error closing resources: " + e.getMessage());
        }
    }

    @Override
    public void run() {
        try {
            socket = new Socket(SERVER_HOST, SERVER_PORT);
            System.out.println("Client-" + playerName + ": Connected to server.");

            oos = new ObjectOutputStream(socket.getOutputStream());
            ois = new ObjectInputStream(socket.getInputStream());

            // 1. Send JOIN_REQUEST
            GameMessage joinRequest = new GameMessage(GameMessage.MessageType.JOIN_REQUEST, playerName);
            oos.writeObject(joinRequest);
            oos.flush();

            // 2. Receive JOIN_RESPONSE
            GameMessage joinResponse = (GameMessage) ois.readObject();
            if (joinResponse.getType() == GameMessage.MessageType.JOIN_RESPONSE) {
                Player myPlayer = (Player) joinResponse.getPayload();
                myPlayerId = myPlayer.getId();
                System.out.println("Client-" + playerName + ": Joined game as Player ID: " + myPlayerId + " at (" + myPlayer.getX() + "," + myPlayer.getY() + ")");
            } else {
                System.err.println("Client-" + playerName + ": Failed to join game: " + joinResponse.getPayload());
                stop();
                return;
            }

            // Start a separate thread for sending inputs
            new Thread(this::sendInputs, "Client-" + playerName + "-InputSender").start();

            // 3. Main loop for receiving game state updates
            while (running) {
                GameMessage message = (GameMessage) ois.readObject();
                if (message.getType() == GameMessage.MessageType.GAME_STATE_UPDATE) {
                    GameState gameState = (GameState) message.getPayload();
                    // For simplicity, just print the state. A real client would render it.
                    System.out.println("Client-" + playerName + ": Received Game State:");
                    System.out.println(gameState);
                }
            }

        } catch (ConnectException e) {
            System.err.println("Client-" + playerName + ": Could not connect to server. Is it running? " + e.getMessage());
        } catch (EOFException e) {
            System.out.println("Client-" + playerName + ": Server disconnected.");
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Client-" + playerName + ": Communication error: " + e.getMessage());
        } finally {
            stop();
        }
    }

    private void sendInputs() {
        Random random = new Random();
        GameMessage.MessageType[] directions = {
            GameMessage.MessageType.PLAYER_INPUT, GameMessage.MessageType.PLAYER_INPUT,
        }
    }
}