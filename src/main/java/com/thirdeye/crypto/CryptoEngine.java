package com.thirdeye.crypto;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Arrays;

/**
 * Handles the secure encryption and decryption for the vault.
 * Focuses on Zero-Knowledge architecture and securing memory variables.
 */
public class CryptoEngine {
    private static final String ALGORITHM = "AES";
    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH_BIT = 128; // 16 bytes auth tag
    private static final int GCM_IV_LENGTH_BYTE = 12; // 96-bit length is standard for GCM
    private static final int SALT_LENGTH_BYTE = 16;
    private static final int KEY_LENGTH_BIT = 256;
    private static final int ITERATION_COUNT = 600000; // High count for brue-force protection
    
    // Secure random generator
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    // The derived symmetric key bytes. Strictly maintained in byte array.
    private byte[] secretKeyBytes;

    /**
     * Derives an AES-256 key from a char[] master password and a salt using PBKDF2.
     * Automatically zeros-out the original buffer from memory after derivation.
     */
    public boolean deriveKey(char[] masterPassword, byte[] salt) {
        if (salt == null || salt.length != SALT_LENGTH_BYTE) {
             throw new IllegalArgumentException("Invalid salt length.");
        }
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            KeySpec spec = new PBEKeySpec(masterPassword, salt, ITERATION_COUNT, KEY_LENGTH_BIT);
            SecretKey tmp = factory.generateSecret(spec);
            this.secretKeyBytes = tmp.getEncoded();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            // SECURE MEMORY: Erase the original password buffer immediately
            if (masterPassword != null) {
                Arrays.fill(masterPassword, '\0');
            }
        }
    }

    /**
     * Erases the derived key bytes from memory when the vault is locked.
     */
    public void wipeKey() {
        if (this.secretKeyBytes != null) {
            Arrays.fill(this.secretKeyBytes, (byte) 0);
        }
    }

    /**
     * Generates a 16-byte random salt.
     */
    public static byte[] generateSalt() {
        byte[] salt = new byte[SALT_LENGTH_BYTE];
        SECURE_RANDOM.nextBytes(salt);
        return salt;
    }

    /**
     * Encrypts plaintext using AES-256 in GCM mode.
     * Prepends the random IV to the resulting ciphertext array.
     */
    public byte[] encrypt(byte[] plaintext) throws Exception {
        if (this.secretKeyBytes == null) throw new IllegalStateException("Key not derived.");

        byte[] iv = new byte[GCM_IV_LENGTH_BYTE];
        SECURE_RANDOM.nextBytes(iv);

        Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
        SecretKey secretKeySpec = new SecretKeySpec(this.secretKeyBytes, ALGORITHM);
        GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH_BIT, iv);

        cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec, gcmParameterSpec);
        
        byte[] ciphertext = cipher.doFinal(plaintext);
        
        // Output format: IV (12 bytes) + Ciphertext + GCM Auth Tag
        byte[] encryptedData = new byte[iv.length + ciphertext.length];
        System.arraycopy(iv, 0, encryptedData, 0, iv.length);
        System.arraycopy(ciphertext, 0, encryptedData, iv.length, ciphertext.length);

        return encryptedData;
    }

    /**
     * Decrypts ciphertext array using AES-256-GCM.
     * Expects the first 12 bytes to be the IV.
     */
    public byte[] decrypt(byte[] encryptedData) throws Exception {
        if (this.secretKeyBytes == null) throw new IllegalStateException("Key not derived.");

        byte[] iv = new byte[GCM_IV_LENGTH_BYTE];
        System.arraycopy(encryptedData, 0, iv, 0, iv.length);

        int cipherTextLength = encryptedData.length - GCM_IV_LENGTH_BYTE;
        byte[] ciphertext = new byte[cipherTextLength];
        System.arraycopy(encryptedData, GCM_IV_LENGTH_BYTE, ciphertext, 0, cipherTextLength);

        Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
        SecretKey secretKeySpec = new SecretKeySpec(this.secretKeyBytes, ALGORITHM);
        GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH_BIT, iv);
        
        cipher.init(Cipher.DECRYPT_MODE, secretKeySpec, gcmParameterSpec);

        return cipher.doFinal(ciphertext);
    }
}
