import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.stream.Collectors;

/**
 * Siemens Blockchain Ecosystem (SBE)
 * A modular blockchain supporting Decentralized Voting and Smart Contract Governance.
 */
public class SiemensBlockchainEcosystem {

    public static void main(String[] args) {
        System.out.println("--- Siemens Decentralized Governance Ecosystem Initialized ---");
        
        Blockchain siemensChain = new Blockchain();
        GovernanceEngine governance = new GovernanceEngine(siemensChain);

        // 1. Initialize Users (Wallets)
        Wallet admin = new Wallet("Admin_Node");
        Wallet employee1 = new Wallet("User_001");
        Wallet employee2 = new Wallet("User_002");

        // 2. Deploy a Voting Smart Contract for a new Policy
        System.out.println("\n[Governance] Deploying Proposal: 'Remote Work Policy 2026'");
        VotingContract remoteWorkProposal = new VotingContract("Policy_ID_42", "Enable 100% Remote Work Option");
        governance.deployContract(remoteWorkProposal);

        // 3. Cast Decentralized Votes (Privacy-Preserving Simulation)
        siemensChain.addTransaction(employee1.createTransaction("VOTE:YES", remoteWorkProposal.getContractAddress()));
        siemensChain.addTransaction(employee2.createTransaction("VOTE:YES", remoteWorkProposal.getContractAddress()));
        
        // 4. Mine Block (Consensus)
        siemensChain.minePendingTransactions(admin.getAddress());

        // 5. Execute Governance Logic
        governance.processContracts();

        // 6. Display Ecosystem Status
        System.out.println("\n--- Final Blockchain Ledger State ---");
        siemensChain.getChain().forEach(block -> {
            System.out.printf("Block #%d | Hash: %s... | Prev: %s...\n", 
                block.index, block.hash.substring(0, 10), block.previousHash.substring(0, 10));
        });
    }

    // --- Core Blockchain Models ---

    static class Block {
        public int index;
        public long timestamp;
        public String previousHash;
        public String hash;
        public List<Transaction> transactions;
        public int nonce;

        public Block(int index, String previousHash, List<Transaction> transactions) {
            this.index = index;
            this.timestamp = Instant.now().getEpochSecond();
            this.previousHash = previousHash;
            this.transactions = transactions;
            this.hash = calculateHash();
        }

        public String calculateHash() {
            String data = index + previousHash + timestamp + transactions.toString() + nonce;
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                byte[] hashBytes = digest.digest(data.getBytes(StandardCharsets.UTF_8));
                StringBuilder hexString = new StringBuilder();
                for (byte b : hashBytes) {
                    hexString.append(String.format("%02x", b));
                }
                return hexString.toString();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        public void mineBlock(int difficulty) {
            String target = new String(new char[difficulty]).replace('\0', '0');
            while (!hash.substring(0, difficulty).equals(target)) {
                nonce++;
                hash = calculateHash();
            }
            System.out.println("[Consensus] Block Mined! Hash: " + hash);
        }
    }

    record Transaction(String sender, String recipient, String data, byte[] signature) {
        @Override
        public String toString() {
            return sender + "->" + recipient + ":" + data;
        }
    }

    // --- Identity & Privacy ---

    static class Wallet {
        private KeyPair keyPair;
        private String address;

        public Wallet(String address) {
            this.address = address;
            try {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
                gen.initialize(2048);
                this.keyPair = gen.generateKeyPair();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        public String getAddress() { return address; }

        public Transaction createTransaction(String data, String recipient) {
            // In a real scenario, we sign the hash of the data for integrity and privacy
            byte[] signature = new byte[0]; 
            return new Transaction(address, recipient, data, signature);
        }
    }

    // --- Smart Contract Framework ---

    interface SmartContract {
        String getContractAddress();
        void execute(List<Transaction> history);
        boolean isFinalized();
    }

    static class VotingContract implements SmartContract {
        private final String address;
        private final String proposal;
        private int yesVotes = 0;
        private boolean finalized = false;

        public VotingContract(String address, String proposal) {
            this.address = address;
            this.proposal = proposal;
        }

        @Override
        public String getContractAddress() { return address; }

        @Override
        public void execute(List<Transaction> history) {
            System.out.println("[Contract] Processing votes for: " + proposal);
            for (Transaction tx : history) {
                if (tx.recipient().equals(address) && tx.data().contains("VOTE:YES")) {
                    yesVotes++;
                }
            }
            finalized = true;
            System.out.println("[Contract] Result: " + yesVotes + " YES votes. Policy Approved.");
        }

        @Override
        public boolean isFinalized() { return finalized; }
    }

    // --- Ecosystem Management ---

    static class Blockchain {
        private List<Block> chain = new ArrayList<>();
        private List<Transaction> pendingTransactions = new ArrayList<>();
        private int difficulty = 2;

        public Blockchain() {
            // Genesis Block
            Block genesis = new Block(0, "0", new ArrayList<>());
            genesis.mineBlock(difficulty);
            chain.add(genesis);
        }

        public void addTransaction(Transaction tx) {
            pendingTransactions.add(tx);
        }

        public void minePendingTransactions(String rewardAddress) {
            Block block = new Block(chain.size(), chain.get(chain.size() - 1).hash, new ArrayList<>(pendingTransactions));
            block.mineBlock(difficulty);
            chain.add(block);
            pendingTransactions.clear();
        }

        public List<Block> getChain() { return chain; }
    }

    static class GovernanceEngine {
        private final Blockchain blockchain;
        private final List<SmartContract> activeContracts = new ArrayList<>();

        public GovernanceEngine(Blockchain blockchain) {
            this.blockchain = blockchain;
        }

        public void deployContract(SmartContract contract) {
            activeContracts.add(contract);
        }

        public void processContracts() {
            List<Transaction> allTransactions = blockchain.getChain().stream()
                .flatMap(b -> b.transactions.stream())
                .collect(Collectors.toList());

            for (SmartContract contract : activeContracts) {
                if (!contract.isFinalized()) {
                    contract.execute(allTransactions);
                }
            }
        }
    }
}