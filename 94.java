import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.util.Properties;
import java.util.Base64;

public class EncryptionHelper {

    private String algorithm;
    private SecretKeySpec secretKey;

    public EncryptionHelper(String propertyFilePath) throws Exception {
        loadConfiguration(propertyFilePath);
    }

    private void loadConfiguration(String path) throws Exception {
        Properties props = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new RuntimeException("Configuration file not found: " + path);
            }
            props.load(is);
        }

        this.algorithm = props.getProperty("crypto.algorithm", "AES/ECB/PKCS5Padding");
        String keyString = props.getProperty("crypto.key");

        if (keyString == null || keyString.isEmpty()) {
            throw new IllegalArgumentException("Encryption key must be provided in properties.");
        }

        // AES keys must be 16, 24, or 32 bytes long.
        // For this example, we derive the key from the string bytes.
        byte[] keyBytes = keyString.getBytes("UTF-8");
        String baseAlg = algorithm.split("/")[0]; // Extract "AES" from "AES/ECB/..."
        this.secretKey = new SecretKeySpec(keyBytes, baseAlg);
    }

    public byte[] encrypt(byte[] data) throws Exception {
        Cipher cipher = Cipher.getInstance(algorithm);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey);
        return cipher.doFinal(data);
    }

    public byte[] decrypt(byte[] encryptedData) throws Exception {
        Cipher cipher = Cipher.getInstance(algorithm);
        cipher.init(Cipher.DECRYPT_MODE, secretKey);
        return cipher.doFinal(encryptedData);
    }

    // Helper method for String-based usage
    public String encryptString(String data) throws Exception {
        byte[] encrypted = encrypt(data.getBytes("UTF-8"));
        return Base64.getEncoder().encodeToString(encrypted);
    }

    public String decryptString(String base64Data) throws Exception {
        byte[] decoded = Base64.getDecoder().decode(base64Data);
        return new String(decrypt(decoded), "UTF-8");
    }

    public static void main(String[] args) {
        try {
            // Usage Example
            EncryptionHelper helper = new EncryptionHelper("application.properties");
            
            String original = "Sensitive Siemens Data";
            String encrypted = helper.encryptString(original);
            String decrypted = helper.decryptString(encrypted);

            System.out.println("Original: " + original);
            System.out.println("Encrypted (Base64): " + encrypted);
            System.out.println("Decrypted: " + decrypted);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}