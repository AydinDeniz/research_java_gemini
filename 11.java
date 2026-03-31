import java.io.Serializable;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.stream.Collectors;

// --- 1. LogEntry Class ---
/**
 * Represents a single entry in the Raft replicated log.
 */
class LogEntry implements Serializable {
    private static final long serialVersionUID = 1L;
    final int term;
    final String command; // The value to be agreed upon

    public LogEntry(int term, String command) {
        this.term = term;
        this.command = command;
    }

    @Override
    public String toString() {
        return "LogEntry{term=" + term + ", command='" + command + "'}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LogEntry logEntry = (LogEntry) o;
        return term == logEntry.term && Objects.equals(command, logEntry.command);
    }

    @Override
    public int hashCode() {
        return Objects.hash(term, command);
    }
}

// --- 2. RaftMessage Classes (RPCs and Responses) ---
/**
 * Base class for all Raft messages.
 */
abstract class RaftMessage implements Serializable {
    private static final long serialVersionUID = 1L;
    final int senderId;
    final int term;

    public RaftMessage(int senderId, int term) {
        this.senderId = senderId;
        this.term = term;
    }

    public int getSenderId() { return senderId; }
    public int getTerm() { return term; }
}

/**
 * RequestVote RPC.
 */
class RequestVote extends RaftMessage {
    private static final long serialVersionUID = 1L;
    final int lastLogIndex;
    final int lastLogTerm;

    public RequestVote(int senderId, int term, int lastLogIndex, int lastLogTerm) {
        super(senderId, term);
        this.lastLogIndex = lastLogIndex;
        this.lastLogTerm = lastLogTerm;
    }

    @Override
    public String toString() {
        return "RequestVote{senderId=" + senderId + ", term=" + term +
               ", lastLogIndex=" + lastLogIndex + ", lastLogTerm=" + lastLogTerm + '}';
    }
}

/**
 * RequestVote RPC response.
 */
class RequestVoteResponse extends RaftMessage {
    private static final long serialVersionUID = 1L;
    final boolean voteGranted;

    public RequestVoteResponse(int senderId, int term, boolean voteGranted) {
        super(senderId, term);
        this.voteGranted = voteGranted;
    }

    @Override
    public String toString() {
        return "RequestVoteResponse{senderId=" + senderId + ", term=" + term +
               ", voteGranted=" + voteGranted + '}';
    }
}

/**
 * AppendEntries RPC (heartbeats and log replication).
 */
class AppendEntries extends RaftMessage {
    private static final long serialVersionUID = 1L;
    final int leaderId;
    final int prevLogIndex;
    final int prevLogTerm;
    final List<LogEntry> entries;
    final int leaderCommit;

    public AppendEntries(int senderId, int term, int leaderId, int prevLogIndex, int prevLogTerm,
                         List<LogEntry> entries, int leaderCommit) {
        super(senderId, term);
        this.leaderId = leaderId;
        this.prevLogIndex = prevLogIndex;
        this.prevLogTerm = prevLogTerm;
        this.entries = entries;
        this.leaderCommit = leaderCommit;
    }

    @Override
    public String toString() {
        return "AppendEntries{senderId=" + senderId + ", term=" + term + ", leaderId=" + leaderId +
               ", prevLogIndex=" + prevLogIndex + ", prevLogTerm=" + prevLogTerm +
               ", entries=" + (entries.isEmpty() ? "[] (Heartbeat)" : entries) +
               ", leaderCommit=" + leaderCommit + '}';
    }
}

/**
 * AppendEntries RPC response.
 */
class AppendEntriesResponse extends RaftMessage {
    private static final long serialVersionUID = 1L;
    final boolean success;
    final int matchIndex; // For leader to update matchIndex

    public AppendEntriesResponse(int senderId, int term, boolean success, int matchIndex) {
        super(senderId, term);
        this.success = success;
        this.matchIndex = matchIndex;
    }

    @Override
    public String toString() {
        return "AppendEntriesResponse{senderId=" + senderId + ", term=" + term +
               ", success=" + success + ", matchIndex=" + matchIndex + '}';
    }
}

// --- 3. RaftNode Class ---
class RaftNode implements Runnable {
    enum NodeState { FOLLOWER, CANDIDATE, LEADER }

    private final int id;
    private final int totalNodes;
    private final NetworkSimulator network;
    private final Consumer<String> stateMachineApplier; // Simulate applying command to state machine

    // Persistent state on all servers (updated on stable storage before responding)
    private volatile int currentTerm;
    private volatile Integer votedFor; // null or candidateId
    private final List<LogEntry> log;

    // Volatile state on all servers
    private volatile int commitIndex; // index of highest log entry known to be committed (initialized to 0)
    private volatile int lastApplied; // index of highest log entry applied to state machine (initialized to 0)
    private volatile NodeState state;
    private volatile Integer leaderId; // null or leaderId

    // Volatile state on leaders
    private final int[] nextIndex; // for each server, index of the next log entry to send to that server (initialized to leader's last log index + 1)
    private final int[] matchIndex; // for each server, index of highest log entry known to be replicated on server (initialized to 0)

    // Election timer related
    private volatile long electionTimeoutStart;
    private volatile long electionTimeoutDuration; // Random between 150ms and 300ms
    private final Random random;

    // Leader heartbeat timer related
    private final long heartbeatInterval = 50; // ms

    // Concurrency control
    private final ReentrantLock lock = new ReentrantLock();
    private final BlockingQueue<RaftMessage> inbox = new LinkedBlockingQueue<>();
    private volatile boolean running = true;
    private volatile boolean crashed = false;

    // For candidate state
    private int votesReceived;
    private ScheduledFuture<?> electionTimeoutTask;
    private ScheduledFuture<?> heartbeatTask;

    public RaftNode(int id, int totalNodes, NetworkSimulator network, Consumer<String> stateMachineApplier) {
        this.id = id;
        this.totalNodes = totalNodes;
        this.network = network;
        this.stateMachineApplier = stateMachineApplier;
        this.random = new Random();

        this.currentTerm = 0;
        this.votedFor = null;
        this.log = new CopyOnWriteArrayList<>(); // Thread-safe list for log
        this.log.add(new LogEntry(0, "dummy_entry_at_index_0")); // Raft log is 1-indexed, so add a dummy at 0

        this.commitIndex = 0;
        this.lastApplied = 0;
        this.state = NodeState.FOLLOWER;
        this.leaderId = null;

        this.nextIndex = new int[totalNodes];
        this.matchIndex = new int[totalNodes];

        resetElectionTimeout();
        System.out.printf("Node %d initialized as FOLLOWER, term %d.%n", id, currentTerm);
    }

    public int getId() { return id; }
    public NodeState getState() { return state; }
    public int getCurrentTerm() { return currentTerm; }
    public Integer getLeaderId() { return leaderId; }
    public int getCommitIndex() { return commitIndex; }
    public List<LogEntry> getLog() { return Collections.unmodifiableList(log); }

    public void crash() {
        lock.lock();
        try {
            if (!crashed) {
                crashed = true;
                running = false;
                System.out.printf("Node %d CRASHED!%n", id);
                if (electionTimeoutTask != null) electionTimeoutTask.cancel(true);
                if (heartbeatTask != null) heartbeatTask.cancel(true);
            }
        } finally {
            lock.unlock();
        }
    }

    public void recover() {
        lock.lock();
        try {
            if (crashed) {
                crashed = false;
                running = true;
                System.out.printf("Node %d RECOVERED. Rejoining cluster...%n", id);
                // Reset to follower state, potentially with old term/log
                // For this simulation, we keep the log/term as is, but reset timers and state
                state = NodeState.FOLLOWER;
                leaderId = null;
                votedFor = null;
                resetElectionTimeout();
                network.submitNodeTask(this::run); // Re-submit to the executor
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean isCrashed() { return crashed; }

    // --- Raft Logic ---

    private void resetElectionTimeout() {
        electionTimeoutDuration = 150 + random.nextInt(150); // 150-300ms
        electionTimeoutStart = System.currentTimeMillis();
        // Cancel existing task if any
        if (electionTimeoutTask != null) {
            electionTimeoutTask.cancel(false);
        }
        // Schedule a new one
        electionTimeoutTask = network.scheduleNodeTask(() -> {
            lock.lock();
            try {
                if (!crashed && state != NodeState.LEADER && System.currentTimeMillis() - electionTimeoutStart >= electionTimeoutDuration) {
                    startElection();
                }
            } finally {
                lock.unlock();
            }
        }, electionTimeoutDuration, TimeUnit.MILLISECONDS);
    }

    private void startElection() {
        lock.lock();
        try {
            state = NodeState.CANDIDATE;
            currentTerm++;
            votedFor = id;
            votesReceived = 1; // Vote for self
            leaderId = null;
            resetElectionTimeout(); // Reset timer for new election

            System.out.printf("Node %d (CANDIDATE) starting election for term %d.%n", id, currentTerm);

            // Send RequestVote RPCs to all other servers
            int lastLogIndex = log.size() - 1;
            int lastLogTerm = log.get(lastLogIndex).term;
            for (int i = 0; i < totalNodes; i++) {
                if (i == id) continue;
                network.sendMessage(id, i, new RequestVote(id, currentTerm, lastLogIndex, lastLogTerm));
            }
        } finally {
            lock.unlock();
        }
    }

    private void becomeLeader() {
        lock.lock();
        try {
            state = NodeState.LEADER;
            leaderId = id;
            System.out.printf("Node %d (LEADER) for term %d.%n", id, currentTerm);

            // Reinitialize nextIndex and matchIndex
            for (int i = 0; i < totalNodes; i++) {
                nextIndex[i] = log.size(); // Next entry to send is leader's last log index + 1
                matchIndex[i] = 0;
            }

            // Send initial empty AppendEntries RPCs (heartbeats) to all followers
            sendHeartbeats();

            // Schedule periodic heartbeats
            if (heartbeatTask != null) {
                heartbeatTask.cancel(false);
            }
            heartbeatTask = network.scheduleNodeTask(this::sendHeartbeats, heartbeatInterval, TimeUnit.MILLISECONDS);

            // Cancel election timeout task
            if (electionTimeoutTask != null) {
                electionTimeoutTask.cancel(false);
            }
        } finally {
            lock.unlock();
        }
    }

    private void sendHeartbeats() {
        lock.lock();
        try {
            if (state != NodeState.LEADER || crashed) return;

            for (int i = 0; i < totalNodes; i++) {
                if (i == id) continue;

                // For heartbeats, entries list is empty
                // For log replication, send entries from nextIndex[i]
                int prevLogIndex = nextIndex[i] - 1;
                int prevLogTerm = (prevLogIndex >= 0) ? log.get(prevLogIndex).term : 0; // Term of entry at prevLogIndex

                List<LogEntry> entriesToSend = new ArrayList<>();
                if (nextIndex[i] < log.size()) {
                    entriesToSend.addAll(log.subList(nextIndex[i], log.size()));
                }

                network.sendMessage(id, i, new AppendEntries(id, currentTerm, id, prevLogIndex, prevLogTerm, entriesToSend, commitIndex));
            }
        } finally {
            lock.unlock();
        }
    }

    // Client request: propose a new value to the leader
    public boolean proposeValue(String value) {
        lock.lock();
        try {
            if (state != NodeState.LEADER) {
                System.out.printf("Node %d is not the leader. Cannot propose value '%s'. Current leader: %s%n", id, value, leaderId != null ? String.valueOf(leaderId) : "None");
                return false;
            }
            LogEntry newEntry = new LogEntry(currentTerm, value);
            log.add(newEntry);
            System.out.printf("Node %d (LEADER) proposed value '%s', added to log at index %d, term %d.%n", id, value, log.size() - 1, currentTerm);
            sendHeartbeats(); // Immediately send AppendEntries to replicate
            return true;
        } finally {
            lock.unlock();
        }
    }

    // Apply committed entries to state machine
    private void applyLogEntries() {
        lock.lock();
        try {
            while (lastApplied < commitIndex) {
                lastApplied++;
                LogEntry entry = log.get(lastApplied);
                stateMachineApplier.accept(String.format("Node %d applying: %s", id, entry.command));
                System.out.printf("Node %d applied log entry %d: %s%n", id, lastApplied, entry.command);
            }
        } finally {
            lock.unlock();
        }
    }

    // --- RPC Handlers ---

    private void handleRequestVote(RequestVote request) {
        lock.lock();
        try {
            if (crashed) return;

            boolean voteGranted = false;
            String reason = "";

            // 1. If RPC request or response contains term T > currentTerm: set currentTerm = T, convert to follower
            if (request.term > currentTerm) {
                currentTerm = request.term;
                state = NodeState.FOLLOWER;
                votedFor = null;
                leaderId = null;
                System.out.printf("Node %d (FOLLOWER) new term %d from RequestVote from %d.%n", id, currentTerm, request.senderId);
            }

            // 2. If request.term < currentTerm return false
            if (request.term < currentTerm) {
                reason = "Request term (" + request.term + ") < current term (" + currentTerm + ")";
                voteGranted = false;
            } else {
                // 3. If votedFor is null or candidateId, and candidate's log is at least as up-to-date as receiver's log, grant vote
                boolean logIsUpToDate = isLogUpToDate(request.lastLogIndex, request.lastLogTerm);
                if ((votedFor == null || votedFor == request.senderId) && logIsUpToDate) {
                    votedFor = request.senderId;
                    resetElectionTimeout(); // Granting vote resets timer
                    voteGranted = true;
                    reason = "Voted for " + request.senderId;
                } else {
                    reason = "Already voted for " + votedFor + " or log not up-to-date.";
                    voteGranted = false;
                }
            }

            System.out.printf("Node %d (FOLLOWER) %s for %d in term %d. Reason: %s%n", id, (voteGranted ? "granted vote" : "denied vote"), request.senderId, request.term, reason);
            network.sendMessage(id, request.senderId, new RequestVoteResponse(id, currentTerm, voteGranted));
        } finally {
            lock.unlock();
        }
    }

    private boolean isLogUpToDate(int candidateLastLogIndex, int candidateLastLogTerm) {
        int lastLogIndex = log.size() - 1;
        int lastLogTerm = log.get(lastLogIndex).term;

        return (candidateLastLogTerm > lastLogTerm) ||
               (candidateLastLogTerm == lastLogTerm && candidateLastLogIndex >= lastLogIndex);
    }

    private void handleRequestVoteResponse(RequestVoteResponse response) {
        lock.lock();
        try {
            if (crashed) return;

            // 1. If RPC request or response contains term T > currentTerm: set currentTerm = T, convert to follower
            if (response.term > currentTerm) {
                currentTerm = response.term;
                state = NodeState.FOLLOWER;
                votedFor = null;
                leaderId = null;
                System.out.printf("Node %d (CANDIDATE) new term %d from RequestVoteResponse from %d. Converting to FOLLOWER.%n", id, currentTerm, response.senderId);
                return;
            }

            // If current node is not a candidate or response is for an old term, ignore
            if (state != NodeState.CANDIDATE || response.term < currentTerm) {
                return;
            }

            if (response.voteGranted) {
                votesReceived++;
                System.out.printf("Node %d (CANDIDATE) received vote from %d. Total votes: %d/%d.%n", id, response.senderId, votesReceived, (totalNodes / 2) + 1);
                if (votesReceived > totalNodes / 2) {
                    becomeLeader();
                }
            }
        } finally {
            lock.unlock();
        }
    }

    private void handleAppendEntries(AppendEntries request) {
        lock.lock();
        try {
            if (crashed) return;

            boolean success = false;
            int matchIndexForResponse = 0;

            // 1. If RPC request or response contains term T > currentTerm: set currentTerm = T, convert to follower
            if (request.term > currentTerm) {
                currentTerm = request.term;
                state = NodeState.FOLLOWER;
                votedFor = null;
                leaderId = request.leaderId; // Update leader
                System.out.printf("Node %d (FOLLOWER) new term %d from AppendEntries from %d. Leader is %d.%n", id, currentTerm, request.senderId, leaderId);
            }

            // 2. If request.term < currentTerm return false
            if (request.term < currentTerm) {
                success = false;
            } else {
                // Valid leader, reset election timeout
                resetElectionTimeout();
                state = NodeState.FOLLOWER; // If was candidate, step down
                leaderId = request.leaderId;
                votedFor = null; // Clear votedFor as we have a leader

                // 3. If log doesn't contain an entry at prevLogIndex whose term matches prevLogTerm return false
                if (request.prevLogIndex >= log.size() || log.get(request.prevLogIndex).term != request.prevLogTerm) {
                    success = false;
                } else {
                    // 4. If an existing entry conflicts with a new one (same index but different terms), delete the existing entry and all that follow it
                    int i = 0;
                    for (LogEntry newEntry : request.entries) {
                        int index = request.prevLogIndex + 1 + i;
                        if (index < log.size() && log.get(index).term != newEntry.term) {
                            // Conflict: delete from this point onwards
                            log.subList(index, log.size()).clear();
                            break;
                        }
                        i++;
                    }

                    // 5. Append any new entries not already in the log
                    for (LogEntry newEntry : request.entries) {
                        int index = request.prevLogIndex + 1 + request.entries.indexOf(newEntry);
                        if (index >= log.size()) { // Only append if not already present
                            log.add(newEntry);
                        }
                    }
                    success = true;
                    matchIndexForResponse = request.prevLogIndex + request.entries.size();
                }
            }

            // 6. If leaderCommit > commitIndex, set commitIndex = min(leaderCommit, index of last new entry)
            if (request.leaderCommit > commitIndex) {
                commitIndex = Math.min(request.leaderCommit, log.size() - 1);
                applyLogEntries();
            }

            network.sendMessage(id, request.senderId, new AppendEntriesResponse(id, currentTerm, success, matchIndexForResponse));
        } finally {
            lock.unlock();
        }
    }

    private void handleAppendEntriesResponse(AppendEntriesResponse response) {
        lock.lock();
        try {
            if (crashed) return;

            // 1. If RPC request or response contains term T > currentTerm: set currentTerm = T, convert to follower
            if (response.term > currentTerm) {
                currentTerm = response.term;
                state = NodeState.FOLLOWER;
                votedFor = null;
                leaderId = null;
                System.out.printf("Node %d (LEADER) new term %d from AppendEntriesResponse from %d. Converting to FOLLOWER.%n", id, currentTerm, response.senderId);
                return;
            }

            // If current node is not leader or response is for an old term, ignore
            if (state != NodeState.LEADER || response.term < currentTerm) {
                return;
            }

            if (response.success) {
                nextIndex[response.senderId] = response.matchIndex + 1;
                matchIndex[response.senderId] = response.matchIndex;
            } else {
                // If AppendEntries failed because of log inconsistency, decrement nextIndex and retry
                nextIndex[response.senderId] = Math.max(1, nextIndex[response.senderId] - 1); // Never go below 1 (dummy entry)
                // Immediately retry sending AppendEntries
                int prevLogIndex = nextIndex[response.senderId] - 1;
                int prevLogTerm = (prevLogIndex >= 0) ? log.get(prevLogIndex).term : 0;
                List<LogEntry> entriesToSend = new ArrayList<>();
                if (nextIndex[response.senderId] < log.size()) {
                    entriesToSend.addAll(log.subList(nextIndex[response.senderId], log.size()));
                }
                network.sendMessage(id, response.senderId, new AppendEntries(id, currentTerm, id, prevLogIndex, prevLogTerm, entriesToSend, commitIndex));
            }

            // If there exists an N such that N > commitIndex, a majority of matchIndex[i] >= N, and log[N].term == currentTerm:
            // set commitIndex = N
            for (int N = log.size() - 1; N > commitIndex; N--) {
                if (log.get(N).term != currentTerm) continue; // Only commit entries from current leader's term

                int count = 1; // Count self
                for (int i = 0; i < totalNodes; i++) {
                    if (i == id) continue;
                    if (matchIndex[i] >= N) {
                        count++;
                    }
                }
                if (count > totalNodes / 2) {
                    commitIndex = N;
                    applyLogEntries();
                    break; // Found highest N that can be committed
                }
            }

        } finally {
            lock.unlock();
        }
    }

    // --- Main Node Thread Loop ---
    @Override
    public void run() {
        while (running && !crashed) {
            try {
                RaftMessage message = inbox.poll(electionTimeoutDuration, TimeUnit.MILLISECONDS); // Wait for messages or timeout

                lock.lock();
                try {
                    if (crashed) break; // Check crash status again after acquiring lock

                    if (message != null) {
                        resetElectionTimeout(); // Any message from current leader resets timeout

                        // Handle message based on type
                        if (message instanceof RequestVote) {
                            handleRequestVote((RequestVote) message);
                        } else if (message instanceof RequestVoteResponse) {
                            handleRequestVoteResponse((RequestVoteResponse) message);
                        } else if (message instanceof AppendEntries) {
                            handleAppendEntries((AppendEntries) message);
                        } else if (message instanceof AppendEntriesResponse) {
                            handleAppendEntriesResponse((AppendEntriesResponse) message);
                        }
                    } else {
                        // Timeout occurred (only for followers/candidates)
                        if (state != NodeState.LEADER && System.currentTimeMillis() - electionTimeoutStart >= electionTimeoutDuration) {
                            startElection();
                        }
                    }
                    applyLogEntries(); // Always try to apply committed entries
                } finally {
                    lock.unlock();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.printf("Node %d interrupted.%n", id);
                running = false;
            } catch (Exception e) {
                System.err.printf("Node %d encountered an error: %s%n", id, e.getMessage());
                e.printStackTrace();
            }
        }
        System.out.printf("Node %d stopped running.%n", id);
    }

    public void receiveMessage(RaftMessage message) {
        if (!crashed && running) {
            inbox.offer(message);
        }
    }
}

// --- 4. NetworkSimulator Class ---
class NetworkSimulator {
    private final int numNodes;
    private final RaftNode[] nodes;
    private final ScheduledExecutorService scheduler;
    private final Random random = new Random();
    private volatile boolean running = true;

    public NetworkSimulator(int numNodes, Consumer<String> stateMachineApplier) {
        this.numNodes = numNodes;
        this.nodes = new RaftNode[numNodes];
        this.scheduler = Executors.newScheduledThreadPool(numNodes + 1); // +1 for network tasks

        for (int i = 0; i < numNodes; i++) {
            nodes[i] = new RaftNode(i, numNodes, this, stateMachineApplier);
        }
    }

    public void start() {
        for (RaftNode node : nodes) {
            submitNodeTask(node);
        }
        System.out.println("Network simulator started with " + numNodes + " nodes.");
    }

    public void stop() {
        running = false;
        for (RaftNode node : nodes) {
            node.running = false; // Signal nodes to stop
        }
        scheduler.shutdownNow();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                System.err.println("Scheduler did not terminate in time.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println("Network simulator stopped.");
    }

    public void submitNodeTask(Runnable task) {
        if (running) {
            scheduler.submit(task);
        }
    }

    public ScheduledFuture<?> scheduleNodeTask(Runnable task, long delay, TimeUnit unit) {
        if (running) {
            return scheduler.schedule(task, delay, unit);
        }
        return null;
    }

    public void sendMessage(int senderId, int receiverId, RaftMessage message) {
        if (!running || nodes[receiverId].isCrashed()) {
            // System.out.printf("Message from %d to %d dropped (network stopped or receiver crashed).%n", senderId, receiverId);
            return;
        }

        // Simulate network delay (e.g., 1-10ms)
        long delay = 1 + random.nextInt(10);
        scheduler.schedule(() -> {
            if (!nodes[receiverId].isCrashed()) { // Check again in case receiver crashed during delay
                nodes[receiverId].receiveMessage(message);
                // System.out.printf("Message from %d to %d delivered: %s%n", senderId, receiverId, message.getClass().getSimpleName());
            } else {
                // System.out.printf("Message from %d to %d dropped (receiver crashed during delay).%n", senderId, receiverId);
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    public RaftNode getNode(int id) {
        if (id >= 0 && id < numNodes) {
            return nodes[id];
        }
        return null;
    }

    public int getLeaderId() {
        for (RaftNode node : nodes) {
            if (node.getState() == RaftNode.NodeState.LEADER && !node.isCrashed()) {
                return node.getId();
            }
        }
        return -1; // No active leader
    }

    public List<Integer> getActiveNodeIds() {
        return Arrays.stream(nodes)
                .filter(node -> !node.isCrashed())
                .map(RaftNode::getId)
                .collect(Collectors.toList());
    }

    public List<Integer> getCrashedNodeIds() {
        return Arrays.stream(nodes)
                .filter(RaftNode::isCrashed)
                .map(RaftNode::getId)
                .collect(Collectors.toList());
    }
}

// --- 5. RaftClusterSimulator (Main Application) ---
public class RaftClusterSimulator {
    public static void main(String[] args) throws InterruptedException {
        int numNodes = 5; // Must be odd for clear majority
        NetworkSimulator network = new NetworkSimulator(numNodes, System.out::println); // State machine just prints
        network.start();

        Scanner scanner = new Scanner(System.in);
        System.out.println("\n--- Raft Consensus Simulator ---");
        System.out.println("Commands: ");
        System.out.println("  status                 - Show current cluster status");
        System.out.println("  propose <value>        - Propose a value to the current leader");
        System.out.println("  crash <nodeId>         - Crash a specific node");
        System.out.println("  recover <nodeId>       - Recover a specific node");
        System.out.println("  log <nodeId>           - Show a node's log");
        System.out.println("  exit                   - Shut down the simulator");

        while (true) {
            System.out.print("\n> ");
            String line = scanner.nextLine().trim();
            String[] parts = line.split("\\s+", 2);
            String command = parts[0].toLowerCase();

            try {
                switch (command) {
                    case "status":
                        printClusterStatus(network);
                        break;
                    case "propose":
                        if (parts.length < 2) {
                            System.out.println("Usage: propose <value>");
                            break;
                        }
                        String value = parts[1];
                        int leaderId = network.getLeaderId();
                        if (leaderId != -1) {
                            RaftNode leader = network.getNode(leaderId);
                            if (leader != null && leader.proposeValue(value)) {
                                System.out.println("Value proposed to leader " + leaderId + ".");
                            } else {
                                System.out.println("Failed to propose value. Leader might have stepped down.");
                            }
                        } else {
                            System.out.println("No active leader found. Wait for election or recover a node.");
                        }
                        break;
                    case "crash":
                        if (parts.length < 2) {
                            System.out.println("Usage: crash <nodeId>");
                            break;
                        }
                        int crashId = Integer.parseInt(parts[1]);
                        if (crashId >= 0 && crashId < numNodes) {
                            network.getNode(crashId).crash();
                        } else {
                            System.out.println("Invalid node ID.");
                        }
                        break;
                    case "recover":
                        if (parts.length < 2) {
                            System.out.println("Usage: recover <nodeId>");
                            break;
                        }
                        int recoverId = Integer.parseInt(parts[1]);
                        if (recoverId >= 0 && recoverId < numNodes) {
                            network.getNode(recoverId).recover();
                        } else {
                            System.out.println("Invalid node ID.");
                        }
                        break;
                    case "log":
                        if (parts.length < 2) {
                            System.out.println("Usage: log <nodeId>");
                            break;
                        }
                        int logId = Integer.parseInt(parts[1]);
                        if (logId >= 0 && logId < numNodes) {
                            RaftNode node = network.getNode(logId);
                            System.out.println("Log for Node " + logId + ":");
                            node.getLog().forEach(System.out::println);
                            System.out.println("Commit Index: " + node.getCommitIndex());
                        } else {
                            System.out.println("Invalid node ID.");
                        }
                        break;
                    case "exit":
                        network.stop();
                        System.out.println("Simulator shut down.");
                        scanner.close();
                        return;
                    default:
                        System.out.println("Unknown command.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Invalid number format. Please enter a valid node ID.");
            } catch (Exception e) {
                System.err.println("An error occurred: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    private static void printClusterStatus(NetworkSimulator network) {
        System.out.println("\n--- Cluster Status ---");
        int leaderId = network.getLeaderId();
        if (leaderId != -1) {
            System.out.println("Current Leader: Node " + leaderId + " (Term " + network.getNode(leaderId).getCurrentTerm() + ")");
        } else {
            System.out.println("No active leader.");
        }

        System.out.print("Active Nodes: ");
        network.getActiveNodeIds().forEach(id -> {
            RaftNode node = network.getNode(id);
            System.out.print(id + " (" + node.getState() + ", Term " + node.getCurrentTerm() + ") | ");
        });
        System.out.println();

        System.out.print("Crashed Nodes: ");
        if (network.getCrashedNodeIds().isEmpty()) {
            System.out.print("None");
        } else {
            network.getCrashedNodeIds().forEach(id -> System.out.print(id + " | "));
        }
        System.out.println();
        System.out.println("----------------------");
    }
}