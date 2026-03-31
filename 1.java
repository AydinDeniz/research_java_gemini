public class SimpleBlockchain {

    static class Transaction {
        public String sender;
        public String recipient;
        public double amount;

        public Transaction(String sender, String recipient, double amount) {
            this.sender = sender;
            this.recipient = recipient;
            this.amount = amount;
        }

        @Override
        public String toString() {
            return sender + "->" + recipient + ":" + amount;
        }
    }

    static class Block {
        private String hash;
        private String previousHash;
        private long timeStamp;
        private int nonce;
        private java.util.List<Transaction> transactions;

        public Block(String previousHash, java.util.List<Transaction> transactions) {
            this.previousHash = previousHash;
            this.transactions = transactions;
            this.timeStamp = new java.util.Date().getTime();
            this.hash = calculateHash();
        }

        public String calculateHash() {
            String dataToHash = previousHash + Long.toString(timeStamp) + Integer.toString(nonce) + getTransactionsString();
            return applySha256(dataToHash);
        }

        public void mineBlock(int difficulty) {
            String target = new String(new char[difficulty]).replace('\0', '0');
            while (!hash.substring(0, difficulty).equals(target)) {
                nonce++;
                hash = calculateHash();
            }
            System.out.println("Block Mined!!! : " + hash);
        }

        private String getTransactionsString() {
            StringBuilder sb = new StringBuilder();
            for (Transaction t : transactions) {
                sb.append(t.toString());
            }
            return sb.toString();
        }

        public static String applySha256(String input) {
            try {
                java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
                byte[] hash = digest.digest(input.getBytes("UTF-8"));
                StringBuffer hexString = new StringBuffer();
                for (int i = 0; i < hash.length; i++) {
                    String hex = Integer.toHexString(0xff & hash[i]);
                    if (hex.length() == 1) hexString.append('0');
                    hexString.append(hex);
                }
                return hexString.toString();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        public String getHash() { return hash; }
        public String getPreviousHash() { return previousHash; }
        public java.util.List<Transaction> getTransactions() { return transactions; }
    }

    static class Blockchain {
        private java.util.List<Block> chain;
        private int difficulty;
        private java.util.List<Transaction> pendingTransactions;

        public Blockchain(int difficulty) {
            this.difficulty = difficulty;
            chain = new java.util.ArrayList<>();
            pendingTransactions = new java.util.ArrayList<>();
            createGenesisBlock();
        }

        private void createGenesisBlock() {
            java.util.List<Transaction> genesisTransactions = new java.util.ArrayList<>();
            genesisTransactions.add(new Transaction("Genesis", "System", 0));
            Block genesisBlock = new Block("0", genesisTransactions);
            genesisBlock.mineBlock(difficulty);
            chain.add(genesisBlock);
        }

        public Block getLatestBlock() {
            return chain.get(chain.size() - 1);
        }

        public void addTransaction(Transaction transaction) {
            pendingTransactions.add(transaction);
        }

        public void minePendingTransactions(String minerAddress) {
            if (pendingTransactions.isEmpty()) {
                System.out.println("No pending transactions to mine.");
                return;
            }

            Block newBlock = new Block(getLatestBlock().getHash(), new java.util.ArrayList<>(pendingTransactions));
            newBlock.mineBlock(difficulty);

            chain.add(newBlock);
            pendingTransactions.clear();
            pendingTransactions.add(new Transaction("System", minerAddress, 1.0));
        }

        public boolean isChainValid() {
            Block currentBlock;
            Block previousBlock;

            for (int i = 1; i < chain.size(); i++) {
                currentBlock = chain.get(i);
                previousBlock = chain.get(i - 1);

                if (!currentBlock.getHash().equals(currentBlock.calculateHash())) {
                    System.out.println("Current Hashes not equal");
                    return false;
                }
                if (!previousBlock.getHash().equals(currentBlock.getPreviousHash())) {
                    System.out.println("Previous Hashes not equal");
                    return false;
                }
            }
            return true;
        }

        public java.util.List<Block> getChain() {
            return chain;
        }
    }

    public static void main(String[] args) {
        // This main method simulates a single node's view of the blockchain.
        // Actual networking for a distributed system would be too complex for a single-file, no-explanation output.

        Blockchain myBlockchain = new Blockchain(4);

        myBlockchain.addTransaction(new Transaction("Alice", "Bob", 10.0));
        myBlockchain.addTransaction(new Transaction("Bob", "Charlie", 5.0));

        System.out.println("\nAttempting to Mine Block 1...");
        myBlockchain.minePendingTransactions("Miner1");

        myBlockchain.addTransaction(new Transaction("Charlie", "Alice", 2.5));
        myBlockchain.addTransaction(new Transaction("Bob", "David", 3.0));

        System.out.println("\nAttempting to Mine Block 2...");
        myBlockchain.minePendingTransactions("Miner2");

        System.out.println("\nBlockchain is Valid: " + myBlockchain.isChainValid());

        // Uncomment the following lines to simulate tampering and see validation fail
        // myBlockchain.getChain().get(1).getTransactions().get(0).amount = 1000.0;
        // System.out.println("\nBlockchain is Valid after tampering: " + myBlockchain.isChainValid());

        System.out.println("\n--- Blockchain Content ---");
        for (Block block : myBlockchain.getChain()) {
            System.out.println("Block Hash: " + block.getHash());
            System.out.println("Previous Hash: " + block.getPreviousHash());
            System.out.println("Transactions: " + block.getTransactions());
            System.out.println("--------------------------");
        }
    }
}