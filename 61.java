// --- src/main/java/com/siemens/gpt/arengine/model/WorldAnchor.java ---
package com.siemens.gpt.arengine.model;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a conceptual anchor in the real world for a virtual object.
 * In a real AR system, this would be managed by AR SDKs (e.g., ARCore Cloud Anchors, HoloLens Spatial Anchors).
 */
public class WorldAnchor {
    private static final AtomicLong ID_COUNTER = new AtomicLong();
    private final String anchorId;
    private final Point3D realWorldCoordinates; // Simplified: just a 3D point in a local coordinate system

    public WorldAnchor(Point3D realWorldCoordinates) {
        this.anchorId = "anchor-" + ID_COUNTER.incrementAndGet();
        this.realWorldCoordinates = realWorldCoordinates;
    }

    public String getAnchorId() { return anchorId; }
    public Point3D getRealWorldCoordinates() { return realWorldCoordinates; }

    @Override
    public String toString() {
        return "Anchor[ID:" + anchorId + ", Coords:" + realWorldCoordinates + "]";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        WorldAnchor that = (WorldAnchor) o;
        return Objects.equals(anchorId, that.anchorId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(anchorId);
    }
}

// --- src/main/java/com/siemens/gpt/arengine/model/Point3D.java ---
package com.siemens.gpt.arengine.model;

import java.util.Objects;

/**
 * Represents a 3D point in space (simplified to integers for grid-like movement).
 */
public class Point3D {
    public final int x, y, z;

    public Point3D(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public double distanceTo(Point3D other) {
        return Math.sqrt(Math.pow(this.x - other.x, 2) +
                         Math.pow(this.y - other.y, 2) +
                         Math.pow(this.z - other.z, 2));
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Point3D point3D = (Point3D) o;
        return x == point3D.x && y == point3D.y && z == point3D.z;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }
}

// --- src/main/java/com/siemens/gpt/arengine/model/Player.java ---
package com.siemens.gpt.arengine.model;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a player in the AR experience.
 */
public class Player {
    private static final AtomicLong ID_COUNTER = new AtomicLong();
    private final String id;
    private String name;
    private volatile Point3D position; // Player's current real-world position
    private final Set<String> inventory; // Items held by the player
    private final Set<String> activeQuests; // Active quests for this player
    private final ConcurrentHashMap<String, String> metadata; // For personalization (e.g., "mood", "preference")

    public Player(String name, Point3D initialPosition) {
        this.id = "player-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.position = initialPosition;
        this.inventory = Collections.synchronizedSet(new HashSet<>());
        this.activeQuests = Collections.synchronizedSet(new HashSet<>());
        this.metadata = new ConcurrentHashMap<>();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public Point3D getPosition() { return position; }
    public Set<String> getInventory() { return Collections.unmodifiableSet(inventory); }
    public Set<String> getActiveQuests() { return Collections.unmodifiableSet(activeQuests); }
    public ConcurrentHashMap<String, String> getMetadata() { return metadata; }

    public void setPosition(Point3D position) { this.position = position; }
    public void addItemToInventory(String item) { inventory.add(item); }
    public void removeItemFromInventory(String item) { inventory.remove(item); }
    public void addActiveQuest(String questId) { activeQuests.add(questId); }
    public void completeQuest(String questId) { activeQuests.remove(questId); }

    @Override
    public String toString() {
        return String.format("Player[ID:%s, Name:%s, Pos:%s, Inv:%s, Quests:%s]",
                id, name, position, inventory, activeQuests.size());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Player player = (Player) o;
        return Objects.equals(id, player.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/arengine/model/VirtualObject.java ---
package com.siemens.gpt.arengine.model;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a virtual object in the AR world.
 * Can be an NPC, an interactive element, a visual effect, etc.
 */
public class VirtualObject {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum ObjectType {
        NPC, QUEST_ITEM, INTERACTIVE_ELEMENT, ENVIRONMENTAL_EFFECT, MARKER
    }

    private final String id;
    private String name;
    private ObjectType type;
    private WorldAnchor anchor; // Where it's anchored in the real world
    private volatile boolean active; // Is it currently visible/interactive?
    private final ConcurrentHashMap<String, String> properties; // Additional data (e.g., "dialogue", "questId")

    public VirtualObject(String name, ObjectType type, WorldAnchor anchor) {
        this.id = "obj-" + ID_COUNTER.incrementAndGet();
        this.name = name;
        this.type = type;
        this.anchor = anchor;
        this.active = true;
        this.properties = new ConcurrentHashMap<>();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public ObjectType getType() { return type; }
    public WorldAnchor getAnchor() { return anchor; }
    public boolean isActive() { return active; }
    public Map<String, String> getProperties() { return Collections.unmodifiableMap(properties); }

    public void setName(String name) { this.name = name; }
    public void setType(ObjectType type) { this.type = type; }
    public void setAnchor(WorldAnchor anchor) { this.anchor = anchor; }
    public void setActive(boolean active) { this.active = active; }
    public void setProperty(String key, String value) { properties.put(key, value); }
    public String getProperty(String key) { return properties.get(key); }

    @Override
    public String toString() {
        return String.format("VirtualObject[ID:%s, Name:%s, Type:%s, Anchor:%s, Active:%b]",
                id, name, type, anchor.getRealWorldCoordinates(), active);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        VirtualObject that = (VirtualObject) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/arengine/model/GameEvent.java ---
package com.siemens.gpt.arengine.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a narrative event or a significant game state change.
 * Used by the Storyteller AI to introduce dynamic elements.
 */
public class GameEvent {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum EventType {
        QUEST_START, QUEST_UPDATE, QUEST_COMPLETE, NPC_SPAWN, OBJECT_SPAWN, ENVIRONMENTAL_CHANGE, PLAYER_TRIGGER
    }

    private final String id;
    private final EventType type;
    private final String description;
    private final String targetId; // ID of player, object, or quest affected
    private final LocalDateTime timestamp;

    public GameEvent(EventType type, String description, String targetId) {
        this.id = "event-" + ID_COUNTER.incrementAndGet();
        this.type = type;
        this.description = description;
        this.targetId = targetId;
        this.timestamp = LocalDateTime.now();
    }

    public String getId() { return id; }
    public EventType getType() { return type; }
    public String getDescription() { return description; }
    public String getTargetId() { return targetId; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("GameEvent[ID:%s, Type:%s, Desc:'%s', Target:%s, Time:%s]",
                id, type, description, targetId, timestamp.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GameEvent gameEvent = (GameEvent) o;
        return Objects.equals(id, gameEvent.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/arengine/model/PlayerAction.java ---
package com.siemens.gpt.arengine.model;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents an action taken by a player.
 * Sent from the AR client to the GameServer.
 */
public class PlayerAction {
    private static final AtomicLong ID_COUNTER = new AtomicLong();

    public enum ActionType {
        MOVE, INTERACT, USE_ITEM, PICKUP_ITEM, DROP_ITEM, QUEST_ACCEPT, QUEST_COMPLETE_ATTEMPT
    }

    private final String id;
    private final String playerId;
    private final ActionType type;
    private final Point3D newPosition; // If type is MOVE
    private final String targetObjectId; // If type is INTERACT, USE_ITEM, PICKUP_ITEM
    private final String itemUsed; // If type is USE_ITEM
    private final Map<String, String> additionalParams; // For other context

    public PlayerAction(String playerId, ActionType type, Point3D newPosition, String targetObjectId, String itemUsed, Map<String, String> additionalParams) {
        this.id = "action-" + ID_COUNTER.incrementAndGet();
        this.playerId = playerId;
        this.type = type;
        this.newPosition = newPosition;
        this.targetObjectId = targetObjectId;
        this.itemUsed = itemUsed;
        this.additionalParams = additionalParams != null ? Collections.unmodifiableMap(new ConcurrentHashMap<>(additionalParams)) : Collections.emptyMap();
    }

    public String getId() { return id; }
    public String getPlayerId() { return playerId; }
    public ActionType getType() { return type; }
    public Point3D getNewPosition() { return newPosition; }
    public String getTargetObjectId() { return targetObjectId; }
    public String getItemUsed() { return itemUsed; }
    public Map<String, String> getAdditionalParams() { return additionalParams; }

    @Override
    public String toString() {
        return String.format("PlayerAction[ID:%s, Player:%s, Type:%s, Pos:%s, Target:%s]",
                id, playerId, type, newPosition, targetObjectId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PlayerAction that = (PlayerAction) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

// --- src/main/java/com/siemens/gpt/arengine/model/GameState.java ---
package com.siemens.gpt.arengine.model;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The authoritative, centralized state of the collaborative AR world.
 * This object is periodically serialized and sent to clients.
 */
public class GameState implements Serializable {
    private static final long serialVersionUID = 1L; // For serialization

    private final long timestamp; // When this state was generated
    private final Map<String, Player> players; // Key: Player ID
    private final Map<String, VirtualObject> virtualObjects; // Key: Object ID
    private final Map<String, GameEvent> activeEvents; // Key: Event ID

    public GameState() {
        this.timestamp = System.currentTimeMillis();
        this.players = new ConcurrentHashMap<>();
        this.virtualObjects = new ConcurrentHashMap<>();
        this.activeEvents = new ConcurrentHashMap<>();
    }

    // Copy constructor for creating new state snapshots
    public GameState(GameState other) {
        this.timestamp = System.currentTimeMillis();
        this.players = new ConcurrentHashMap<>(other.players);
        this.virtualObjects = new ConcurrentHashMap<>(other.virtualObjects);
        this.activeEvents = new ConcurrentHashMap<>(other.activeEvents);
    }

    public long getTimestamp() { return timestamp; }
    public Map<String, Player> getPlayers() { return Collections.unmodifiableMap(players); }
    public Map<String, VirtualObject> getVirtualObjects() { return Collections.unmodifiableMap(virtualObjects); }
    public Map<String, GameEvent> getActiveEvents() { return Collections.unmodifiableMap(activeEvents); }

    // Methods for internal engine use to modify state
    public void addPlayer(Player player) { players.put(player.getId(), player); }
    public void removePlayer(String playerId) { players.remove(playerId); }
    public void addVirtualObject(VirtualObject obj) { virtualObjects.put(obj.getId(), obj); }
    public void removeVirtualObject(String objId) { virtualObjects.remove(objId); }
    public void addActiveEvent(GameEvent event) { activeEvents.put(event.getId(), event); }
    public void removeActiveEvent(String eventId) { activeEvents.remove(eventId); }

    @Override
    public String toString() {
        return String.format("GameState[Time:%d, Players:%d, Objects:%d, Events:%d]",
                timestamp, players.size(), virtualObjects.size(), activeEvents.size());
    }
}

// --- src/main/java/com/siemens/gpt/arengine/network/MessageBus.java ---
package com.siemens.gpt.arengine.network;

import com.siemens.gpt.arengine.model.GameState;
import com.siemens.gpt.arengine.model.PlayerAction;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

/**
 * A conceptual message bus for distributing game state updates and collecting player actions.
 * Simulates a publish-subscribe mechanism.
 */
public class MessageBus {
    // Queue for incoming player actions (from clients to server)
    private final BlockingQueue<PlayerAction> playerActionQueue = new LinkedBlockingQueue<>();

    // Map of client IDs to their outgoing GameState update queues (from server to clients)
    private final ConcurrentHashMap<String, BlockingQueue<GameState>> clientUpdateQueues = new ConcurrentHashMap<>();

    // Server-side listener for player actions
    private Consumer<PlayerAction> serverActionConsumer;

    public void setServerActionConsumer(Consumer<PlayerAction> consumer) {
        this.serverActionConsumer = consumer;
    }

    /**
     * Client-side: Sends a player action to the server.
     */
    public void sendPlayerAction(PlayerAction action) {
        playerActionQueue.offer(action);
        System.out.println("[MessageBus] Player action received: " + action.getType() + " from " + action.getPlayerId());
    }

    /**
     * Server-side: Retrieves player actions for processing.
     */
    public PlayerAction pollPlayerAction() {
        return playerActionQueue.poll();
    }

    /**
     * Server-side: Registers a client's queue for receiving GameState updates.
     */
    public void registerClientForUpdates(String clientId, BlockingQueue<GameState> clientQueue) {
        clientUpdateQueues.put(clientId, clientQueue);
        System.out.println("[MessageBus] Client " + clientId + " registered for updates.");
    }

    /**
     * Server-side: Unregisters a client.
     */
    public void unregisterClient(String clientId) {
        clientUpdateQueues.remove(clientId);
        System.out.println("[MessageBus] Client " + clientId + " unregistered.");
    }

    /**
     * Server-side: Broadcasts the latest game state to all registered clients.
     */
    public void broadcastGameState(GameState state) {
        for (BlockingQueue<GameState> queue : clientUpdateQueues.values()) {
            // Use offer to avoid blocking if a client's queue is full,
            // implying client is slow or disconnected.
            queue.offer(state);
        }
        // System.out.println("[MessageBus] GameState broadcasted to " + clientUpdateQueues.size() + " clients."); // Too verbose
    }
}

// --- src/main/java/com/siemens/gpt/arengine/network/ClientProxy.java ---
package com.siemens.gpt.arengine.network;

import com.siemens.gpt.arengine.model.GameState;
import com.siemens.gpt.arengine.model.Player;
import com.siemens.gpt.arengine.model.PlayerAction;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Server-side representation of a connected AR client.
 * Manages the client's outgoing GameState update queue.
 */
public class ClientProxy implements Runnable {
    private final String clientId;
    private final MessageBus messageBus;
    private final BlockingQueue<GameState> outgoingQueue = new LinkedBlockingQueue<>();
    private volatile boolean running = true;

    public ClientProxy(String clientId, MessageBus messageBus) {
        this.clientId = clientId;
        this.messageBus = messageBus;
        this.messageBus.registerClientForUpdates(clientId, outgoingQueue);
    }

    public String getClientId() {
        return clientId;
    }

    /**
     * Client-side: Retrieves the latest game state from its proxy.
     */
    public GameState pollGameStateUpdate() {
        return outgoingQueue.poll(); // Non-blocking read
    }

    @Override
    public void run() {
        System.out.println("[ClientProxy-" + clientId + "] Started.");
        while (running) {
            try {
                // In a real system, this thread would handle network I/O for this specific client
                // and push GameState updates to its actual network connection.
                // For simulation, it just keeps the queue alive.
                TimeUnit.MILLISECONDS.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[ClientProxy-" + clientId + "] Interrupted.");
                running = false;
            }
        }
        messageBus.unregisterClient(clientId);
        System.out.println("[ClientProxy-" + clientId + "] Stopped.");
    }

    public void stop() {
        running = false;
    }
}

// --- src/main/java/com/siemens/gpt/arengine/network/GameServer.java ---
package com.siemens.gpt.arengine.network;

import com.siemens.gpt.arengine.engine.GameEngineCore;
import com.siemens.gpt.arengine.model.GameState;
import com.siemens.gpt.arengine.model.Player;
import com.siemens.gpt.arengine.model.PlayerAction;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The central Game Server that manages the game state, processes actions,
 * and synchronizes with clients.
 */
public class GameServer implements Runnable {
    private final GameEngineCore gameEngineCore;
    private final MessageBus messageBus;
    private final Map<String, ClientProxy> clientProxies = new ConcurrentHashMap<>();
    private final ExecutorService clientProxyExecutor = Executors.newCachedThreadPool();
    private final ScheduledExecutorService gameLoopScheduler = Executors.newSingleThreadScheduledExecutor();

    private volatile boolean running = true;

    public GameServer(GameEngineCore gameEngineCore, MessageBus messageBus) {
        this.gameEngineCore = gameEngineCore;
        this.messageBus = messageBus;
        this.messageBus.setServerActionConsumer(this::processPlayerAction); // Link bus to server
    }

    /**
     * Simulates a client connecting to the server.
     * Creates a Player and a ClientProxy for the new connection.
     */
    public ClientProxy connectClient(Player player) {
        gameEngineCore.addPlayer(player);
        ClientProxy proxy = new ClientProxy(player.getId(), messageBus);
        clientProxies.put(player.getId(), proxy);
        clientProxyExecutor.submit(proxy); // Start the client proxy thread
        System.out.println("[GameServer] Client " + player.getId() + " connected.");
        return proxy;
    }

    /**
     * Simulates a client disconnecting.
     */
    public void disconnectClient(String clientId) {
        ClientProxy proxy = clientProxies.remove(clientId);
        if (proxy != null) {
            proxy.stop();
            gameEngineCore.removePlayer(clientId);
            System.out.println("[GameServer] Client " + clientId + " disconnected.");
        }
    }

    /**
     * Processes a player action received from the MessageBus.
     */
    private void processPlayerAction(PlayerAction action) {
        // This method is called by the MessageBus directly.
        // The GameEngineCore will handle the actual state modification.
        gameEngineCore.handlePlayerAction(action);
    }

    @Override
    public void run() {
        System.out.println("[GameServer] Started. Game loop running...");
        // Start the main game loop
        gameLoopScheduler.scheduleAtFixedRate(this::gameLoopTick, 0, 100, TimeUnit.MILLISECONDS); // 10 ticks per second
        while (running) {
            try {
                // The main server thread can do other background tasks or simply wait
                TimeUnit.SECONDS.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[GameServer] Interrupted.");
                running = false;
            }
        }
        System.out.println("[GameServer] Stopped.");
    }

    /**
     * The main game loop tick.
     * 1. Process all pending player actions.
     * 2. Update game state based on AI, events, etc.
     * 3. Broadcast the new state to all clients.
     */
    private void gameLoopTick() {
        // Process all actions accumulated since last tick
        PlayerAction action;
        while ((action = messageBus.pollPlayerAction()) != null) {
            gameEngineCore.handlePlayerAction(action);
        }

        // Update game state (AI, events, object logic)
        gameEngineCore.updateGameState();

        // Broadcast the new state
        messageBus.broadcastGameState(gameEngineCore.getCurrentGameState());
    }

    public void stop() {
        running = false;
        gameLoopScheduler.shutdown();
        clientProxyExecutor.shutdown();
        try {
            if (!gameLoopScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                gameLoopScheduler.shutdownNow();
            }
            if (!clientProxyExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                clientProxyExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            gameLoopScheduler.shutdownNow();
            clientProxyExecutor.shutdownNow();
        }
    }
}

// --- src/main/java/com/siemens/gpt/arengine/ai/StorytellerAI.java ---
package com.siemens.gpt.arengine.ai;

import com.siemens.gpt.arengine.model.GameEvent;
import com.siemens.gpt.arengine.model.GameState;
import com.siemens.gpt.arengine.model.Player;
import com.siemens.gpt.arengine.model.Point3D;
import com.siemens.gpt.arengine.model.VirtualObject;
import com.siemens.gpt.arengine.model.WorldAnchor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AI component responsible for dynamic storytelling and event generation.
 * Introduces new quests, NPCs, or environmental changes based on game state.
 */
public class StorytellerAI {
    private final Random random = new Random();
    private final ConcurrentHashMap<String, Long> playerLastQuestTime = new ConcurrentHashMap<>(); // Track when a player last got a quest

    /**
     * Analyzes the current game state and generates new game events.
     * @param gameState The current authoritative game state.
     * @return A list of new game events to be applied to the game state.
     */
    public List<GameEvent> generateEvents(GameState gameState) {
        List<GameEvent> newEvents = new ArrayList<>();

        // Example 1: Spawn a new quest NPC if players are idle or in a specific area
        if (gameState.getPlayers().size() > 0) {
            for (Player player : gameState.getPlayers().values()) {
                // Only give new quests if no active quests and not recently given one
                if (player.getActiveQuests().isEmpty() && (System.currentTimeMillis() - playerLastQuestTime.getOrDefault(player.getId(), 0L) > 30_000)) { // 30 seconds cooldown
                    if (random.nextDouble() < 0.1) { // 10% chance to spawn a quest
                        Point3D spawnLocation = new Point3D(player.getPosition().x + random.nextInt(5) - 2,
                                                            player.getPosition().y + random.nextInt(5) - 2,
                                                            player.getPosition().z);
                        WorldAnchor npcAnchor = new WorldAnchor(spawnLocation);
                        VirtualObject questGiver = new VirtualObject("Mysterious Stranger", VirtualObject.ObjectType.NPC, npcAnchor);
                        questGiver.setProperty("dialogue", "Greetings, traveler! I have a task for you...");
                        questGiver.setProperty("questId", "quest_find_artifact_" + questGiver.getId());
                        questGiver.setProperty("questTarget", "Ancient Artifact");
                        questGiver.setActive(true);

                        newEvents.add(new GameEvent(GameEvent.EventType.NPC_SPAWN, "A mysterious stranger appeared near " + player.getName(), questGiver.getId()));
                        newEvents.add(new GameEvent(GameEvent.EventType.QUEST_START, "New quest available from Mysterious Stranger", player.getId()));
                        playerLastQuestTime.put(player.getId(), System.currentTimeMillis()); // Update last quest time
                        System.out.println("[StorytellerAI] Generated new quest for " + player.getName() + " at " + spawnLocation);
                    }
                }
            }
        }

        // Example 2: Environmental change if certain conditions are met
        if (gameState.getVirtualObjects().values().stream().anyMatch(obj -> obj.getName().equals("Ancient Artifact") && !obj.isActive())) {
            // If the artifact is found, maybe a new event happens
            if (random.nextDouble() < 0.05) {
                newEvents.add(new GameEvent(GameEvent.EventType.ENVIRONMENTAL_CHANGE, "Strange energy surge detected!", "global"));
                System.out.println("[StorytellerAI] Detected strange energy surge!");
            }
        }

        return newEvents;
    }
}

// --- src/main/java/com/siemens/gpt/arengine/ai/InteractionAI.java ---
package com.siemens.gpt.arengine.ai;

import com.siemens.gpt.arengine.model.GameEvent;
import com.siemens.gpt.arengine.model.GameState;
import com.siemens.gpt.arengine.model.Player;
import com.siemens.gpt.arengine.model.PlayerAction;
import com.siemens.gpt.arengine.model.VirtualObject;
import com.siemens.gpt.arengine.model.WorldAnchor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * AI component for managing NPC behavior, object interactions, and personalization.
 * Adapts responses based on player actions and game state.
 */
public class InteractionAI {
    private final Random random = new Random();

    /**
     * Processes a player action and determines its effect on the game state,
     * potentially generating new game events or modifying objects/players.
     * @param action The player action to process.
     * @param gameState The current authoritative game state (mutable for this method).
     * @return A list of new game events resulting from the interaction.
     */
    public List<GameEvent> processPlayerAction(PlayerAction action, GameState gameState) {
        List<GameEvent> newEvents = new ArrayList<>();
        Player player = gameState.getPlayers().get(action.getPlayerId());
        if (player == null) return newEvents;

        switch (action.getType()) {
            case INTERACT:
                VirtualObject targetObject = gameState.getVirtualObjects().get(action.getTargetObjectId());
                if (targetObject != null) {
                    System.out.println("[InteractionAI] Player " + player.getName() + " interacted with " + targetObject.getName());
                    handleInteraction(player, targetObject, newEvents, gameState);
                }
                break;
            case PICKUP_ITEM:
                VirtualObject itemToPickup = gameState.getVirtualObjects().get(action.getTargetObjectId());
                if (itemToPickup != null && itemToPickup.getType() == VirtualObject.ObjectType.QUEST_ITEM && itemToPickup.isActive()) {
                    player.addItemToInventory(itemToPickup.getName());
                    itemToPickup.setActive(false); // Item is picked up, no longer active in world
                    newEvents.add(new GameEvent(GameEvent.EventType.OBJECT_SPAWN, player.getName() + " picked up " + itemToPickup.getName(), itemToPickup.getId()));
                    System.out.println("[InteractionAI] Player " + player.getName() + " picked up " + itemToPickup.getName());

                    // Personalization: If player likes collecting, give them a bonus
                    if ("collector".equals(player.getMetadata().get("playstyle"))) {
                        player.addItemToInventory("Shiny Trinket"); // Bonus item
                        System.out.println("[InteractionAI] " + player.getName() + " (collector) received bonus Shiny Trinket!");
                    }
                }
                break;
            case QUEST_ACCEPT:
                String questId = action.getAdditionalParams().get("questId");
                if (questId != null) {
                    player.addActiveQuest(questId);
                    newEvents.add(new GameEvent(GameEvent.EventType.QUEST_UPDATE, player.getName() + " accepted quest: " + questId, player.getId()));
                    System.out.println("[InteractionAI] Player " + player.getName() + " accepted quest: " + questId);
                }
                break;
            case QUEST_COMPLETE_ATTEMPT:
                String attemptedQuestId = action.getAdditionalParams().get("questId");
                if (attemptedQuestId != null && player.getActiveQuests().contains(attemptedQuestId)) {
                    // Check if player has required items/conditions to complete quest
                    boolean canComplete = false;
                    if (attemptedQuestId.contains("find_artifact") && player.getInventory().contains("Ancient Artifact")) {
                        canComplete = true;
                    }
                    if (canComplete) {
                        player.completeQuest(attemptedQuestId);
                        player.removeItemFromInventory("Ancient Artifact"); // Consume item
                        newEvents.add(new GameEvent(GameEvent.EventType.QUEST_COMPLETE, player.getName() + " completed quest: " + attemptedQuestId, player.getId()));
                        System.out.println("[InteractionAI] Player " + player.getName() + " completed quest: " + attemptedQuestId);
                        // Personalization: Reward based on player's metadata
                        if ("brave".equals(player.getMetadata().get("personality"))) {
                            player.addItemToInventory("Hero's Medal");
                            System.out.println("[InteractionAI] " + player.getName() + " (brave) received Hero's Medal!");
                        }
                    } else {
                        newEvents.add(new GameEvent(GameEvent.EventType.QUEST_UPDATE, player.getName() + " failed to complete quest: " + attemptedQuestId + " (missing requirements)", player.getId()));
                        System.out.println("[InteractionAI] Player " + player.getName() + " failed to complete quest: " + attemptedQuestId);
                    }
                }
                break;
            // Other action types can be processed here
        }
        return newEvents;
    }

    private void handleInteraction(Player player, VirtualObject targetObject, List<GameEvent> newEvents, GameState gameState) {
        if (targetObject.getType() == VirtualObject.ObjectType.NPC) {
            String dialogue = targetObject.getProperty("dialogue");
            if (dialogue != null) {
                // Personalization: NPC dialogue changes based on player's state/metadata
                if (player.getActiveQuests().contains(targetObject.getProperty("questId"))) {
                    dialogue = "Have you found the " + targetObject.getProperty("questTarget") + " yet, " + player.getName() + "?";
                } else if ("friendly".equals(player.getMetadata().get("mood"))) {
                    dialogue = "It's a pleasure to see you, " + player.getName() + "! " + dialogue;
                }
                newEvents.add(new GameEvent(GameEvent.EventType.PLAYER_TRIGGER, dialogue, player.getId()));
            }
            // If this NPC is a quest giver and player has no active quests, offer one
            if (targetObject.getProperty("questId") != null && player.getActiveQuests().isEmpty()) {
                newEvents.add(new GameEvent(GameEvent.EventType.PLAYER_TRIGGER, "NPC offers quest: " + targetObject.getProperty("questId"), player.getId()));
            }
        } else if (targetObject.getType() == VirtualObject.ObjectType.INTERACTIVE_ELEMENT) {
            String effect = targetObject.getProperty("effect");
            if ("teleport".equals(effect)) {
                Point3D newPos = new Point3D(random.nextInt(10), random.nextInt(10), player.getPosition().z);
                player.setPosition(newPos);
                newEvents.add(new GameEvent(GameEvent.EventType.PLAYER_TRIGGER, player.getName() + " teleported to " + newPos, player.getId()));
            }
        }
    }
}

// --- src/main/java/com/siemens/gpt/arengine/engine/GameEngineCore.java ---
package com.siemens.gpt.arengine.engine;

import com.siemens.gpt.arengine.ai.InteractionAI;
import com.siemens.gpt.arengine.ai.StorytellerAI;
import com.siemens.gpt.arengine.model.GameEvent;
import com.siemens.gpt.arengine.model.GameState;
import com.siemens.gpt.arengine.model.Player;
import com.siemens.gpt.arengine.model.PlayerAction;
import com.siemens.gpt.arengine.model.VirtualObject;
import com.siemens.gpt.arengine.model.WorldAnchor;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * The core game logic engine. Manages the authoritative GameState,
 * processes player actions, and integrates with AI components.
 */
public class GameEngineCore {
    private volatile GameState currentGameState; // The authoritative game state
    private final StorytellerAI storytellerAI;
    private final InteractionAI interactionAI;

    public GameEngineCore() {
        this.currentGameState = new GameState();
        this.storytellerAI = new StorytellerAI();
        this.interactionAI = new InteractionAI();
        initializeWorld();
    }

    private void initializeWorld() {
        // Add some initial virtual objects
        VirtualObject artifact = new VirtualObject("Ancient Artifact", VirtualObject.ObjectType.QUEST_ITEM, new WorldAnchor(new Point3D(8, 8, 0)));
        artifact.setActive(false); // Not active until quest starts
        currentGameState.addVirtualObject(artifact);

        VirtualObject teleportPad = new VirtualObject("Teleport Pad", VirtualObject.ObjectType.INTERACTIVE_ELEMENT, new WorldAnchor(new Point3D(1, 1, 0)));
        teleportPad.setProperty("effect", "teleport");
        currentGameState.addVirtualObject(teleportPad);

        System.out.println("[GameEngineCore] Initialized AR world with objects.");
    }

    public GameState getCurrentGameState() {
        // Return a copy to prevent external modification of the authoritative state
        return new GameState(currentGameState);
    }

    public void addPlayer(Player player) {
        currentGameState.addPlayer(player);
        System.out.println("[GameEngineCore] Player " + player.getName() + " joined the game.");
    }

    public void removePlayer(String playerId) {
        currentGameState.removePlayer(playerId);
        System.out.println("[GameEngineCore] Player " + playerId + " left the game.");
    }

    /**
     * Handles a player action, updating the game state accordingly.
     * This method is called by the GameServer.
     */
    public void handlePlayerAction(PlayerAction action) {
        // Create a temporary mutable state for processing actions
        GameState mutableState = new GameState(currentGameState);
        Player player = mutableState.getPlayers().get(action.getPlayerId());

        if (player == null) {
            System.err.println("[GameEngineCore] Action from unknown player: " + action.getPlayerId());
            return;
        }

        switch (action.getType()) {
            case MOVE:
                if (action.getNewPosition() != null) {
                    player.setPosition(action.getNewPosition());
                }
                break;
            case INTERACT:
            case PICKUP_ITEM:
            case USE_ITEM:
            case DROP_ITEM:
            case QUEST_ACCEPT:
            case QUEST_COMPLETE_ATTEMPT:
                // Delegate complex interaction logic to InteractionAI
                List<GameEvent> interactionEvents = interactionAI.processPlayerAction(action, mutableState);
                interactionEvents.forEach(mutableState::addActiveEvent);
                break;
            default:
                System.out.println("[GameEngineCore] Unhandled action type: " + action.getType());
        }

        // After processing, update the authoritative state
        this.currentGameState = mutableState;
    }

    /**
     * Updates the game state based on AI decisions, environmental changes, etc.
     * This method is called periodically by the GameServer's game loop.
     */
    public void updateGameState() {
        // Create a temporary mutable state for AI processing
        GameState mutableState = new GameState(currentGameState);

        // 1. Storyteller AI generates new events
        List<GameEvent> newStoryEvents = storytellerAI.generateEvents(mutableState);
        newStoryEvents.forEach(mutableState::addActiveEvent);

        // 2. Process active events (e.g., spawn objects from NPC_SPAWN events)
        processActiveEvents(mutableState);

        // 3. Clean up old events (optional, for performance)
        long currentTime = System.currentTimeMillis();
        mutableState.getActiveEvents().entrySet().removeIf(entry ->
            entry.getValue().getTimestamp().plusSeconds(10).toEpochSecond(java.time.ZoneOffset.UTC) * 1000 < currentTime
        );


        // After all updates, replace the authoritative state
        this.currentGameState = mutableState;
    }

    private void processActiveEvents(GameState mutableState) {
        // Iterate over a copy to avoid ConcurrentModificationException if events are removed
        for (GameEvent event : List.copyOf(mutableState.getActiveEvents().values())) {
            switch (event.getType()) {
                case NPC_SPAWN:
                    // Check if the NPC is already spawned
                    if (!mutableState.getVirtualObjects().containsKey(event.getTargetId())) {
                        // This event holds the ID of the NPC to spawn
                        // In a real system, the event might contain full object data or a reference to a template
                        // For this simulation, let's assume the event targetId is the ID of the object to be activated
                        Optional<VirtualObject> spawnedObject = currentGameState.getVirtualObjects().values().stream()
                                .filter(obj -> obj.getId().equals(event.getTargetId()))
                                .findFirst();
                        if (spawnedObject.isPresent()) {
                            spawnedObject.get().setActive(true);
                            System.out.println("[GameEngineCore] Activated object: " + spawnedObject.get().getName() + " at " + spawnedObject.get().getAnchor().getRealWorldCoordinates());
                        } else {
                            System.err.println("[GameEngineCore] NPC_SPAWN event for unknown object ID: " + event.getTargetId());
                        }
                    }
                    // Remove event after processing
                    mutableState.removeActiveEvent(event.getId());
                    break;
                case QUEST_START:
                    // Activate related quest items if any
                    if (event.getDescription().contains("find_artifact")) {
                        mutableState.getVirtualObjects().values().stream()
                                .filter(obj -> obj.getName().equals("Ancient Artifact"))
                                .findFirst()
                                .ifPresent(artifact -> artifact.setActive(true));
                        System.out.println("[GameEngineCore] Ancient Artifact activated for quest.");
                    }
                    mutableState.removeActiveEvent(event.getId());
                    break;
                // Handle other event types
            }
        }
    }
}

// --- src/main/java/com/siemens/gpt/arengine/DistributedAREngineApp.java ---
package com.siemens.gpt.arengine;

import com.siemens.gpt.arengine.engine.GameEngineCore;
import com.siemens.gpt.arengine.model.Player;
import com.siemens.gpt.arengine.model.Point3D;
import com.siemens.gpt.arengine.network.ClientProxy;
import com.siemens.gpt.arengine.network.GameServer;
import com.siemens.gpt.arengine.network.MessageBus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Main application class to set up and run the distributed AR game engine simulation.
 */
public class DistributedAREngineApp {

    public static void main(String[] args) {
        System.out.println("--- Starting Distributed AR Game Engine Simulation ---");

        // 1. Initialize Core Components
        GameEngineCore gameEngineCore = new GameEngineCore();
        MessageBus messageBus = new MessageBus();
        GameServer gameServer = new GameServer(gameEngineCore, messageBus);

        // 2. Start the Game Server in a separate thread
        ExecutorService serverExecutor = Executors.newSingleThreadExecutor();
        serverExecutor.submit(gameServer);

        // 3. Simulate multiple AR Clients connecting
        List<ARClientSimulator> clients = new ArrayList<>();
        ExecutorService clientExecutor = Executors.newCachedThreadPool();

        try {
            // Give server a moment to start
            TimeUnit.SECONDS.sleep(1);

            // Client 1: Alice
            Player alice = new Player("Alice", new Point3D(0, 0, 0));
            alice.getMetadata().put("personality", "brave");
            alice.getMetadata().put("playstyle", "explorer");
            ClientProxy aliceProxy = gameServer.connectClient(alice);
            ARClientSimulator clientAlice = new ARClientSimulator(alice, aliceProxy, messageBus);
            clients.add(clientAlice);
            clientExecutor.submit(clientAlice);

            // Client 2: Bob
            Player bob = new Player("Bob", new Point3D(5, 5, 0));
            bob.getMetadata().put("personality", "friendly");
            bob.getMetadata().put("playstyle", "collector");
            ClientProxy bobProxy = gameServer.connectClient(bob);
            ARClientSimulator clientBob = new ARClientSimulator(bob, bobProxy, messageBus);
            clients.add(clientBob);
            clientExecutor.submit(clientBob);

            System.out.println("\n--- Simulation Running ---");
            System.out.println("Clients will move, interact, and receive updates. Watch for AI-driven events!");
            System.out.println("Press Ctrl+C to stop the simulation.");

            // Let the simulation run for a while
            TimeUnit.SECONDS.sleep(60); // Run for 60 seconds

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Simulation interrupted.");
        } finally {
            // 4. Graceful Shutdown
            System.out.println("\n--- Shutting down Simulation ---");
            clients.forEach(ARClientSimulator::stop);
            clientExecutor.shutdown();
            gameServer.stop();
            serverExecutor.shutdown();

            try {
                if (!clientExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                    System.err.println("Client simulators did not terminate in time.");
                    clientExecutor.shutdownNow();
                }
                if (!serverExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                    System.err.println("Game server did not terminate in time.");
                    serverExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("Shutdown process interrupted.");
                clientExecutor.shutdownNow();
                serverExecutor.shutdownNow();
            }
            System.out.println("--- Distributed AR Game Engine Simulation Finished ---");
        }
    }
}

// --- src/main/java/com/siemens/gpt/arengine/ARClientSimulator.java ---
package com.siemens.gpt.arengine;

import com.siemens.gpt.arengine.model.GameEvent;
import com.siemens.gpt.arengine.model.GameState;
import com.siemens.gpt.arengine.model.Player;
import com.siemens.gpt.arengine.model.PlayerAction;
import com.siemens.gpt.arengine.model.Point3D;
import com.siemens.gpt.arengine.model.VirtualObject;
import com.siemens.gpt.arengine.network.ClientProxy;
import com.siemens.gpt.arengine.network.MessageBus;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Simulates an Augmented Reality client device.
 * Connects to the GameServer, sends player actions, and processes GameState updates.
 */
public class ARClientSimulator implements Runnable {
    private final Player localPlayer;
    private final ClientProxy clientProxy;
    private final MessageBus messageBus;
    private volatile GameState currentClientGameState; // Client's local copy of the game state
    private final Random random = new Random();
    private volatile boolean running = true;

    public ARClientSimulator(Player localPlayer, ClientProxy clientProxy, MessageBus messageBus) {
        this.localPlayer = localPlayer;
        this.clientProxy = clientProxy;
        this.messageBus = messageBus;
        this.currentClientGameState = new GameState(); // Initialize with empty state
    }

    @Override
    public void run() {
        System.out.println("[Client-" + localPlayer.getName() + "] Started.");
        while (running) {
            try {
                // 1. Process incoming GameState updates from the server
                GameState latestState = clientProxy.pollGameStateUpdate();
                if (latestState != null) {
                    processGameStateUpdate(latestState);
                }

                // 2. Simulate player actions
                simulatePlayerAction();

                TimeUnit.MILLISECONDS.sleep(random.nextInt(500) + 500); // Act every 0.5 to 1 second
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[Client-" + localPlayer.getName() + "] Interrupted.");
                running = false;
            }
        }
        System.out.println("[Client-" + localPlayer.getName() + "] Stopped.");
    }

    private void processGameStateUpdate(GameState newState) {
        this.currentClientGameState = newState; // Update local state
        // In a real client, this would trigger rendering updates, UI changes, etc.
        // System.out.println("[Client-" + localPlayer.getName() + "] Received GameState update. Objects: " + newState.getVirtualObjects().size());

        // Check for new events relevant to this player
        newState.getActiveEvents().values().stream()
                .filter(event -> event.getTargetId().equals(localPlayer.getId()) || "global".equals(event.getTargetId()))
                .forEach(event -> {
                    System.out.println("[Client-" + localPlayer.getName() + "] !!! NEW EVENT: " + event.getDescription());
                    // Client would display this event to the user
                });
    }

    private void simulatePlayerAction() {
        // Simulate movement
        if (random.nextDouble() < 0.3) { // 30% chance to move
            Point3D currentPos = localPlayer.getPosition();
            Point3D newPos = new Point3D(currentPos.x + random.nextInt(3) - 1, // -1, 0, 1
                                         currentPos.y + random.nextInt(3) - 1,
                                         currentPos.z);
            messageBus.sendPlayerAction(new PlayerAction(localPlayer.getId(), PlayerAction.ActionType.MOVE, newPos, null, null, null));
            localPlayer.setPosition(newPos); // Update local player position immediately for responsiveness
        }

        // Simulate interaction with nearby objects
        currentClientGameState.getVirtualObjects().values().stream()
                .filter(VirtualObject::isActive)
                .filter(obj -> obj.getAnchor().getRealWorldCoordinates().distanceTo(localPlayer.getPosition()) < 3) // Within 3 units
                .filter(obj -> random.nextDouble() < 0.2) // 20% chance to interact
                .findAny()
                .ifPresent(obj -> {
                    if (obj.getType() == VirtualObject.ObjectType.NPC) {
                        messageBus.sendPlayerAction(new PlayerAction(localPlayer.getId(), PlayerAction.ActionType.INTERACT, null, obj.getId(), null, null));
                        // If NPC offers quest and player has none, accept it
                        if (obj.getProperty("questId") != null && localPlayer.getActiveQuests().isEmpty() && random.nextBoolean()) {
                            messageBus.sendPlayerAction(new PlayerAction(localPlayer.getId(), PlayerAction.ActionType.QUEST_ACCEPT, null, obj.getId(), null, Map.of("questId", obj.getProperty("questId"))));
                        }
                        // If player has quest and has item, attempt to complete
                        if (obj.getProperty("questId") != null && localPlayer.getActiveQuests().contains(obj.getProperty("questId")) && localPlayer.getInventory().contains(obj.getProperty("questTarget"))) {
                            messageBus.sendPlayerAction(new PlayerAction(localPlayer.getId(), PlayerAction.ActionType.QUEST_COMPLETE_ATTEMPT, null, obj.getId(), obj.getProperty("questTarget"), Map.of("questId", obj.getProperty("questId"))));
                        }
                    } else if (obj.getType() == VirtualObject.ObjectType.QUEST_ITEM) {
                        messageBus.sendPlayerAction(new PlayerAction(localPlayer.getId(), PlayerAction.ActionType.PICKUP_ITEM, null, obj.getId(), null, null));
                    } else if (obj.getType() == VirtualObject.ObjectType.INTERACTIVE_ELEMENT) {
                        messageBus.sendPlayerAction(new PlayerAction(localPlayer.getId(), PlayerAction.ActionType.INTERACT, null, obj.getId(), null, null));
                    }
                });
    }

    public void stop() {
        running = false;
        clientProxy.stop(); // Tell the server-side proxy to stop its thread
    }
}