import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GameServer {
    private static final int PORT = 8080;
    private static final int BUFFER_SIZE = 256;
    private final Selector selector;
    private final ServerSocketChannel serverChannel;
    private final Map<SocketChannel, Player> players = new ConcurrentHashMap<>();
    private final ByteBuffer buffer = ByteBuffer.allocate(BUFFER_SIZE);

    public static void main(String[] args) {
        try {
            new GameServer().start();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public GameServer() throws IOException {
        this.selector = Selector.open();
        this.serverChannel = ServerSocketChannel.open();
        this.serverChannel.bind(new InetSocketAddress(PORT));
        this.serverChannel.configureBlocking(false);
        this.serverChannel.register(selector, SelectionKey.OP_ACCEPT);
        System.out.println("Game Server started on port " + PORT);
    }

    public void start() throws IOException {
        while (true) {
            if (selector.select() == 0) continue;

            Iterator<SelectionKey> keys = selector.selectedKeys().iterator();
            while (keys.hasNext()) {
                SelectionKey key = keys.next();
                keys.remove();

                if (!key.isValid()) continue;

                if (key.isAcceptable()) {
                    acceptConnection();
                } else if (key.isReadable()) {
                    readData(key);
                }
            }
            syncGameState();
        }
    }

    private void acceptConnection() throws IOException {
        SocketChannel clientChannel = serverChannel.accept();
        clientChannel.configureBlocking(false);
        clientChannel.register(selector, SelectionKey.OP_READ);
        
        Player newPlayer = new Player(UUID.randomUUID().toString(), 0, 0);
        players.put(clientChannel, newPlayer);
        System.out.println("Player joined: " + newPlayer.id);
    }

    private void readData(SelectionKey key) {
        SocketChannel clientChannel = (SocketChannel) key.channel();
        buffer.clear();
        try {
            int bytesRead = clientChannel.read(buffer);
            if (bytesRead == -1) {
                disconnect(clientChannel);
                return;
            }
            buffer.flip();
            String message = new String(buffer.array(), 0, bytesRead).trim();
            processInput(clientChannel, message);
        } catch (IOException e) {
            disconnect(clientChannel);
        }
    }

    private void processInput(SocketChannel client, String message) {
        // Expected format: "x,y"
        try {
            String[] coords = message.split(",");
            if (coords.length == 2) {
                Player p = players.get(client);
                if (p != null) {
                    p.x = Float.parseFloat(coords[0]);
                    p.y = Float.parseFloat(coords[1]);
                }
            }
        } catch (NumberFormatException ignored) {}
    }

    private void syncGameState() {
        if (players.isEmpty()) return;

        StringBuilder state = new StringBuilder();
        for (Player p : players.values()) {
            state.append(p.id).append(":").append(p.x).append(",").append(p.y).append(";");
        }
        byte[] data = state.toString().getBytes();

        for (SocketChannel client : players.keySet()) {
            try {
                client.write(ByteBuffer.wrap(data));
            } catch (IOException e) {
                disconnect(client);
            }
        }
    }

    private void disconnect(SocketChannel client) {
        try {
            Player p = players.remove(client);
            if (p != null) System.out.println("Player disconnected: " + p.id);
            client.close();
        } catch (IOException ignored) {}
    }

    private static class Player {
        String id;
        float x, y;

        Player(String id, float x, float y) {
            this.id = id;
            this.x = x;
            this.y = y;
        }
    }
}