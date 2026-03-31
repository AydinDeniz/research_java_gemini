import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.security.spec.KeySpec;

public class FileCryptoUtility {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int TAG_LENGTH_BIT = 128;
    private static final int IV_LENGTH_BYTE = 12;
    private static final int SALT_LENGTH_BYTE = 16;
    private static final int AES_KEY_BIT = 256;
    private static final int ITERATIONS = 65536;

    public static void encryptFile(File inputFile, File outputFile, String password) throws Exception {
        // 1. Generate a random salt and IV
        byte[] salt = new byte[SALT_LENGTH_BYTE];
        byte[] iv = new byte[IV_LENGTH_BYTE];
        SecureRandom random = new SecureRandom();
        random.nextBytes(salt);
        random.nextBytes(iv);

        // 2. Derive the key from the password
        SecretKey secretKey = deriveKeyFromPassword(password, salt);

        // 3. Initialize Cipher
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BIT, iv));

        // 4. Perform Encryption and Write to Disk
        try (FileInputStream fis = new FileInputStream(inputFile);
             FileOutputStream fos = new FileOutputStream(outputFile)) {
            
            // Write Salt and IV at the beginning of the file so we can decrypt it later
            fos.write(salt);
            fos.write(iv);

            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                byte[] output = cipher.update(buffer, 0, bytesRead);
                if (output != null) fos.write(output);
            }
            byte[] finalOutput = cipher.doFinal();
            if (finalOutput != null) fos.write(finalOutput);
        }
    }

    public static void decryptFile(File inputFile, File outputFile, String password) throws Exception {
        try (FileInputStream fis = new FileInputStream(inputFile);
             FileOutputStream fos = new FileOutputStream(outputFile)) {

            // 1. Read Salt and IV from the start of the file
            byte[] salt = new byte[SALT_LENGTH_BYTE];
            byte[] iv = new byte[IV_LENGTH_BYTE];
            fis.read(salt);
            fis.read(iv);

            // 2. Derive the same key using the password and the read salt
            SecretKey secretKey = deriveKeyFromPassword(password, salt);

            // 3. Initialize Cipher
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(TAG_LENGTH_BIT, iv));

            // 4. Perform Decryption
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                byte[] output = cipher.update(buffer, 0, bytesRead);
                if (output != null) fos.write(output);
            }
            byte[] finalOutput = cipher.doFinal();
            if (finalOutput != null) fos.write(finalOutput);
        }
    }

    private static SecretKey deriveKeyFromPassword(String password, byte[] salt) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, AES_KEY_BIT);
        return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
    }

    public static void main(String[] args) {
        try {
            File original = new File("siemens_data.txt");
            File encrypted = new File("siemens_data.enc");
            File decrypted = new File("siemens_data_restored.txt");
            String myPass = "SiemensSecure2024!";

            System.out.println("Encrypting...");
            encryptFile(original, encrypted, myPass);
            
            System.out.println("Decrypting...");
            decryptFile(encrypted, decrypted, myPass);
            
            System.out.println("Done! Check your files.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}