import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.*;
import java.awt.*;
import java.util.stream.Collectors;

/**
 * Utility class for cryptographic hashing.
 */
class StringUtil {
    public static String applySha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes("UTF-8"));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

/**
 * Represents a single vote transaction.
 * Stores a hashed voter ID for privacy and uniqueness, candidate ID, and timestamp.
 */
class Vote {
    public String voterIdHash; // Hashed voter ID for privacy and uniqueness check
    public String candidateId;
    public long timestamp;

    public Vote(String voterIdHash, String candidateId) {
        this.voterIdHash = voterIdHash;
        this.candidateId = candidateId;
        this.timestamp = Instant.now().toEpochMilli();
    }

    @Override
    public String toString() {
        // Truncate voterIdHash for display to maintain some visual privacy in logs
        return "Vote{" +
               "voterIdHash='" + voterIdHash.substring(0, 10) + "...', " +
               "candidateId='" + candidateId + "', " +
               "timestamp=" + timestamp +
               '}';
    }
}

/**
 * Represents a block in the blockchain.
 * Contains votes, its own hash, the previous block's hash, timestamp, and nonce for PoW.
 */
class Block {
    public String hash;
    public String previousHash;
    public List<Vote> votes; // Data will be a list of votes
    public long timeStamp;
    public int nonce;

    // Block Constructor
    public Block(String previousHash) {
        this.previousHash = previousHash;
        this.votes = new ArrayList<>();
        this.timeStamp = Instant.now().toEpochMilli();
        this.hash = calculateHash(); // Initial hash calculation
    }

    // Calculates block's hash based on its contents
    public String calculateHash() {
        String calculatedhash = StringUtil.applySha256(
                previousHash +
                timeStamp +
                nonce +
                getVotesAsString() // Include all votes in hash calculation
        );
        return calculatedhash;
    }

    // Mines a block by finding a hash that meets the difficulty requirement
    public void mineBlock(int difficulty) {
        // Create a string with 'difficulty' number of leading zeros
        String target = new String(new char[difficulty]).replace('\0', '0');
        System.out.println("Attempting to mine block with difficulty " + difficulty + "...");
        while (!hash.substring(0, difficulty).equals(target)) {
            nonce++;
            hash = calculateHash();
        }
        System.out.println("Block Mined!!! Hash: " + hash);
    }

    // Helper to get votes as a single string for consistent hashing
    private String getVotesAsString() {
        StringBuilder voteString = new StringBuilder();
        for (Vote vote : votes) {
            voteString.append(vote.voterIdHash).append(vote.candidateId).append(vote.timestamp);
        }
        return voteString.toString();
    }
}

/**
 * Manages the blockchain, including adding blocks, validating the chain,
 * registering voters, adding votes, and tallying results.
 */
class Blockchain {
    public List<Block> chain;
    public int difficulty;
    public List<Vote> pendingVotes;
    public Set<String> eligibleVoterHashes; // Hashed IDs of registered voters
    public Set<String> votedVoterHashes;    // Hashed IDs of voters who have already cast a vote

    public Blockchain(int difficulty) {
        this.difficulty = difficulty;
        chain = new ArrayList<>();
        pendingVotes = new ArrayList<>();
        eligibleVoterHashes = new HashSet<>();
        votedVoterHashes = new HashSet<>();
        createGenesisBlock();
    }

    // Creates the first block in the chain
    private void createGenesisBlock() {
        Block genesis = new Block("0"); // Genesis block has no previous hash
        genesis.mineBlock(difficulty);
        chain.add(genesis);
        System.out.println("Genesis Block created and added.");
    }

    // Returns the latest block in the chain
    public Block getLatestBlock() {
        return chain.get(chain.size() - 1);
    }

    // Mines a new block with all pending votes and adds it to the chain
    public void addBlock() {
        if (pendingVotes.isEmpty()) {
            System.out.println("No pending votes to add to a new block.");
            return;
        }

        Block newBlock = new Block(getLatestBlock().hash);
        newBlock.votes.addAll(pendingVotes); // Add all pending votes to the new block
        newBlock.mineBlock(difficulty);
        chain.add(newBlock);
        pendingVotes.clear(); // Clear pending votes after they are added to a block
        System.out.println("New Block added: " + newBlock.hash);
    }

    // Verifies the integrity of the entire blockchain
    public boolean isChainValid() {
        Block currentBlock;
        Block previousBlock;

        // Loop through blockchain to check hashes and links
        for (int i = 1; i < chain.size(); i++) {
            currentBlock = chain.get(i);
            previousBlock = chain.get(i - 1);

            // Check if current block's hash is correct
            if (!currentBlock.hash.equals(currentBlock.calculateHash())) {
                System.out.println("Block #" + i + " has an invalid hash.");
                return false;
            }
            // Check if previous block's hash matches the current block's previousHash
            if (!previousBlock.hash.equals(currentBlock.previousHash)) {
                System.out.println("Block #" + i + " has an invalid previous hash link.");
                return false;
            }
            // Check if the block was mined correctly according to the difficulty
            String target = new String(new char[difficulty]).replace('\0', '0');
            if (!currentBlock.hash.substring(0, difficulty).equals(target)) {
                System.out.println("Block #" + i + " has not been mined correctly.");
                return false;
            }
        }
        return true;
    }

    // Registers a voter by adding their hashed ID to the eligible voters set
    public void registerVoter(String voterId) {
        String hashedVoterId = StringUtil.applySha256(voterId);
        if (eligibleVoterHashes.add(hashedVoterId)) { // Set.add returns true if element was added
            System.out.println("Voter registered (hashed ID: " + hashedVoterId.substring(0, 10) + "...)");
        } else {
            System.out.println("Voter " + voterId + " is already registered.");
        }
    }

    // Adds a vote to the pending list after validation
    public boolean addVote(String voterId, String candidateId) {
        String hashedVoterId = StringUtil.applySha256(voterId);

        if (!eligibleVoterHashes.contains(hashedVoterId)) {
            System.err.println("Error: Voter '" + voterId + "' is not registered.");
            return false;
        }
        if (votedVoterHashes.contains(hashedVoterId)) {
            System.err.println("Error: Voter '" + voterId + "' has already voted.");
            return false;
        }

        Vote newVote = new Vote(hashedVoterId, candidateId);
        pendingVotes.add(newVote);
        votedVoterHashes.add(hashedVoterId); // Mark voter as having voted
        System.out.println("Vote added to pending list: " + newVote);
        return true;
    }

    // Tallies all votes recorded in the blockchain
    public Map<String, Integer> tallyVotes() {
        Map<String, Integer> results = new HashMap<>();
        // In a real system, you might verify the chain validity before tallying.
        // For simplicity, we assume the chain is valid here.
        // The `votedVoterHashes` set already prevents double counting for eligible voters.

        for (Block block : chain) {
            for (Vote vote : block.votes) {
                // Double check if the voter was eligible and hasn't been counted from another block (e.g., in a fork scenario)
                // The `votedVoterHashes` set in `addVote` already handles the primary double-voting prevention.
                // This check here is more for robustness against potential chain manipulation not covered by `isChainValid`.
                // For this simulation, simply count all votes in valid blocks.
                results.put(vote.candidateId, results.getOrDefault(vote.candidateId, 0) + 1);
            }
        }
        return results;
    }

    // Provides a formatted string representation of the blockchain for display
    public String getBlockchainInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append("--- Blockchain Information ---\n");
        sb.append("Current Difficulty: ").append(difficulty).append("\n");
        sb.append("Chain Length: ").append(chain.size()).append(" blocks\n");
        sb.append("Pending Votes: ").append(pendingVotes.size()).append("\n");
        sb.append("Eligible Voters: ").append(eligibleVoterHashes.size()).append("\n");
        sb.append("Voted Voters: ").append(votedVoterHashes.size()).append("\n\n");

        for (int i = 0; i < chain.size(); i++) {
            Block block = chain.get(i);
            sb.append("Block #").append(i).append("\n");
            sb.append("  Hash: ").append(block.hash).append("\n");
            sb.append("  Previous Hash: ").append(block.previousHash).append("\n");
            sb.append("  Timestamp: ").append(Instant.ofEpochMilli(block.timeStamp)).append("\n");
            sb.append("  Nonce: ").append(block.nonce).append("\n");
            sb.append("  Votes (").append(block.votes.size()).append("):\n");
            if (block.votes.isEmpty()) {
                sb.append("    No votes in this block.\n");
            } else {
                for (Vote vote : block.votes) {
                    sb.append("    - ").append(vote).append("\n");
                }
            }
            sb.append("----------------------------------------\n");
        }
        return sb.toString();
    }
}

/**
 * Main application class providing a Swing GUI for the blockchain voting system.
 */
public class VotingAppGUI extends JFrame {

    private Blockchain blockchain;
    private JTextArea blockchainInfoArea;
    private JTextArea tallyResultsArea;
    private JTextField voterIdField;
    private JTextField candidateField;
    private JTextField registerVoterIdField;
    private JTextField difficultyField;

    public VotingAppGUI() {
        super("Blockchain Voting System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 750); // Increased size for better layout
        setLayout(new BorderLayout(10, 10)); // Add gaps between components

        // Initialize Blockchain with a default difficulty
        blockchain = new Blockchain(3); // Difficulty 3 means hash must start with "000"

        initComponents();
        updateBlockchainInfo(); // Display initial blockchain state
        setLocationRelativeTo(null); // Center the window
    }

    private void initComponents() {
        // --- Control Panel (North) ---
        JPanel controlPanel = new JPanel(new GridLayout(1, 3, 10, 10)); // 1 row, 3 columns
        controlPanel.setBorder(BorderFactory.createTitledBorder("System Controls"));

        // Difficulty setting
        JPanel difficultyPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        difficultyPanel.add(new JLabel("Mining Difficulty:"));
        difficultyField = new JTextField(String.valueOf(blockchain.difficulty), 3);
        difficultyPanel.add(difficultyField);
        JButton setDifficultyButton = new JButton("Set Difficulty");
        setDifficultyButton.addActionListener(e -> setDifficulty());
        difficultyPanel.add(setDifficultyButton);
        controlPanel.add(difficultyPanel);

        // Mine Block Button
        JButton mineBlockButton = new JButton("Mine New Block (with pending votes)");
        mineBlockButton.setFont(new Font("Arial", Font.BOLD, 14));
        mineBlockButton.addActionListener(e -> mineNewBlock());
        controlPanel.add(mineBlockButton);

        // Tally Votes Button
        JButton tallyButton = new JButton("Tally Votes");
        tallyButton.setFont(new Font("Arial", Font.BOLD, 14));
        tallyButton.addActionListener(e -> tallyAllVotes());
        controlPanel.add(tallyButton);

        add(controlPanel, BorderLayout.NORTH);

        // --- Left Panel: Voter Registration & Vote Casting ---
        JPanel leftPanel = new JPanel();
        leftPanel.setLayout(new BoxLayout(leftPanel, BoxLayout.Y_AXIS)); // Stack vertically
        leftPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        leftPanel.setPreferredSize(new Dimension(300, 0)); // Fixed width for left panel

        // Voter Registration
        JPanel registerPanel = new JPanel();
        registerPanel.setLayout(new BoxLayout(registerPanel, BoxLayout.Y_AXIS));
        registerPanel.setBorder(BorderFactory.createTitledBorder("Register Voter"));
        registerPanel.add(new JLabel("Enter Voter ID:"));
        registerVoterIdField = new JTextField(15);
        registerPanel.add(registerVoterIdField);
        registerPanel.add(Box.createRigidArea(new Dimension(0, 5))); // Spacer
        JButton registerButton = new JButton("Register Voter");
        registerButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        registerButton.addActionListener(e -> registerVoter());
        registerPanel.add(registerButton);
        leftPanel.add(registerPanel);
        leftPanel.add(Box.createRigidArea(new Dimension(0, 20))); // Spacer

        // Vote Casting
        JPanel votePanel = new JPanel();
        votePanel.setLayout(new BoxLayout(votePanel, BoxLayout.Y_AXIS));
        votePanel.setBorder(BorderFactory.createTitledBorder("Cast Your Vote"));
        votePanel.add(new JLabel("Your Voter ID:"));
        voterIdField = new JTextField(20);
        votePanel.add(voterIdField);
        votePanel.add(new JLabel("Candidate ID:"));
        candidateField = new JTextField(20);
        votePanel.add(candidateField);
        votePanel.add(Box.createRigidArea(new Dimension(0, 5))); // Spacer
        JButton castVoteButton = new JButton("Cast Vote");
        castVoteButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        castVoteButton.addActionListener(e -> castVote());
        votePanel.add(castVoteButton);
        leftPanel.add(votePanel);

        add(leftPanel, BorderLayout.WEST);

        // --- Center Panel: Blockchain Info ---
        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setBorder(BorderFactory.createTitledBorder("Blockchain Information"));
        blockchainInfoArea = new JTextArea();
        blockchainInfoArea.setEditable(false);
        blockchainInfoArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane blockchainScrollPane = new JScrollPane(blockchainInfoArea);
        centerPanel.add(blockchainScrollPane, BorderLayout.CENTER);
        add(centerPanel, BorderLayout.CENTER);

        // --- Right Panel: Tally Results ---
        JPanel rightPanel = new JPanel(new BorderLayout());
        rightPanel.setBorder(BorderFactory.createTitledBorder("Tally Results"));
        rightPanel.setPreferredSize(new Dimension(300, 0)); // Fixed width for right panel
        tallyResultsArea = new JTextArea();
        tallyResultsArea.setEditable(false);
        tallyResultsArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        JScrollPane tallyScrollPane = new JScrollPane(tallyResultsArea);
        rightPanel.add(tallyScrollPane, BorderLayout.CENTER);
        add(rightPanel, BorderLayout.EAST);
    }

    // Action listener for setting mining difficulty
    private void setDifficulty() {
        try {
            int newDifficulty = Integer.parseInt(difficultyField.getText());
            if (newDifficulty > 0 && newDifficulty < 7) { // Limit difficulty for reasonable demo times
                blockchain.difficulty = newDifficulty;
                JOptionPane.showMessageDialog(this, "Difficulty set to " + newDifficulty + ". (Higher difficulty means longer mining times)", "Success", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Difficulty must be a positive integer, usually between 1 and 6 for demo purposes.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid difficulty value. Please enter an integer.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Action listener for registering a voter
    private void registerVoter() {
        String voterId = registerVoterIdField.getText().trim();
        if (voterId.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Voter ID cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        blockchain.registerVoter(voterId);
        registerVoterIdField.setText("");
        updateBlockchainInfo(); // Refresh display
        JOptionPane.showMessageDialog(this, "Voter '" + voterId + "' registered!", "Success", JOptionPane.INFORMATION_MESSAGE);
    }

    // Action listener for casting a vote
    private void castVote() {
        String voterId = voterIdField.getText().trim();
        String candidateId = candidateField.getText().trim();

        if (voterId.isEmpty() || candidateId.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Voter ID and Candidate ID cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (blockchain.addVote(voterId, candidateId)) {
            JOptionPane.showMessageDialog(this, "Vote cast successfully and added to pending list!", "Success", JOptionPane.INFORMATION_MESSAGE);
            voterIdField.setText("");
            candidateField.setText("");
        } else {
            // Error message already printed by Blockchain.addVote to console
            JOptionPane.showMessageDialog(this, "Failed to cast vote. Check console for details (e.g., not registered, already voted).", "Error", JOptionPane.ERROR_MESSAGE);
        }
        updateBlockchainInfo(); // Refresh display
    }

    // Action listener for mining a new block
    private void mineNewBlock() {
        if (blockchain.pendingVotes.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No pending votes to mine. Cast some votes first!", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // Mining can be time-consuming, so run it in a separate thread to keep the UI responsive.
        // SwingWorker is perfect for this.
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                System.out.println("Mining new block...");
                blockchain.addBlock();
                return null;
            }

            @Override
            protected void done() {
                updateBlockchainInfo(); // Update UI after mining is complete
                if (blockchain.isChainValid()) {
                    JOptionPane.showMessageDialog(VotingAppGUI.this, "New block mined and added! Chain is valid.", "Success", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(VotingAppGUI.this, "New block mined, but chain is INVALID! (This should not happen in normal operation)", "Warning", JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
    }

    // Action listener for tallying all votes
    private void tallyAllVotes() {
        Map<String, Integer> results = blockchain.tallyVotes();
        StringBuilder sb = new StringBuilder("--- Election Results ---\n");
        if (results.isEmpty()) {
            sb.append("No votes cast yet or no eligible voters.\n");
        } else {
            // Sort results by vote count in descending order
            results.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .forEach(entry -> sb.append(entry.getKey()).append(": ").append(entry.getValue()).append(" votes\n"));
        }
        tallyResultsArea.setText(sb.toString());
    }

    // Updates the blockchain information and tally results displayed in the GUI
    private void updateBlockchainInfo() {
        blockchainInfoArea.setText(blockchain.getBlockchainInfo());
        tallyAllVotes(); // Also refresh tally results
    }

    public static void main(String[] args) {
        // Ensure GUI updates are performed on the Event Dispatch Thread
        SwingUtilities.invokeLater(() -> {
            new VotingAppGUI().setVisible(true);
        });
    }
}