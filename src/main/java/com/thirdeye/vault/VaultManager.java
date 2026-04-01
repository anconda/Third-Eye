package com.thirdeye.vault;

import com.google.gson.Gson;
import com.thirdeye.crypto.CryptoEngine;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * VaultManager orchestrates the logic between raw file I/O, encryption (CryptoEngine),
 * and the application data models.
 */
public class VaultManager {
    private final CryptoEngine cryptoEngine;
    private final Gson gson;
    private List<Credential> currentCredentials;
    
    // Defines the current location of the vault on disk
    private File currentVaultFile;
    private String currentVaultSaltBase64;

    public VaultManager() {
        this.cryptoEngine = new CryptoEngine();
        this.gson = new Gson();
        this.currentCredentials = new ArrayList<>();
    }

    /**
     * Attempts to create and initialize a new vault on disk.
     */
    public boolean createVault(File vaultFile, char[] masterPassword) {
        try {
            byte[] salt = CryptoEngine.generateSalt();
            
            // Derive our crypto key
            boolean success = cryptoEngine.deriveKey(masterPassword, salt);
            if (!success) return false;

            this.currentVaultSaltBase64 = Base64.getEncoder().encodeToString(salt);
            this.currentVaultFile = vaultFile;
            this.currentCredentials = new ArrayList<>(); // Empty vault

            // Save immediately configures the physical file
            saveVault();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Attempts to unlock an existing vault file.
     */
    public boolean unlockVault(File vaultFile, char[] masterPassword) {
        try (FileReader reader = new FileReader(vaultFile)) {
            VaultEnvelope envelope = gson.fromJson(reader, VaultEnvelope.class);
            if (envelope == null || envelope.getSaltBase64() == null) return false;

            byte[] salt = Base64.getDecoder().decode(envelope.getSaltBase64());
            
            // Derive key using the read salt
            if (!cryptoEngine.deriveKey(masterPassword, salt)) return false;

            // Attempt decryption
            byte[] encryptedBytes = Base64.getDecoder().decode(envelope.getVaultDataEncryptedBase64());
            byte[] decryptedBytes = cryptoEngine.decrypt(encryptedBytes);

            String credentialsJson = new String(decryptedBytes, StandardCharsets.UTF_8);
            
            // Parse decrypted payload
            Credential[] parsed = gson.fromJson(credentialsJson, Credential[].class);
            this.currentCredentials = new ArrayList<>(List.of(parsed));
            this.currentVaultFile = vaultFile;
            this.currentVaultSaltBase64 = envelope.getSaltBase64();
            
            return true;
        } catch (Exception e) {
            System.err.println("Unlock failed. Wrong password or corrupted vault metadata.");
            return false;
        }
    }

    /**
     * Locks the vault by wiping the key from memory and clearing loaded credentials.
     */
    public void lockVault() {
        cryptoEngine.wipeKey();
        currentCredentials.clear();
        currentVaultFile = null;
        currentVaultSaltBase64 = null;
    }

    /**
     * Serializes memory state, encrypts it, and pushes to disk.
     */
    public void saveVault() throws Exception {
        if (currentVaultFile == null || currentVaultSaltBase64 == null) {
            throw new IllegalStateException("No vault is open.");
        }

        // 1. Serialize credentials list to plain text JSON string
        String credentialsJson = gson.toJson(currentCredentials);
        
        // 2. Encrypt the raw bytes
        byte[] encryptedPayload = cryptoEngine.encrypt(credentialsJson.getBytes(StandardCharsets.UTF_8));
        String encryptedBase64 = Base64.getEncoder().encodeToString(encryptedPayload);

        // 3. Create envelope and write
        VaultEnvelope envelope = new VaultEnvelope(currentVaultSaltBase64, encryptedBase64);
        try (FileWriter writer = new FileWriter(currentVaultFile)) {
            gson.toJson(envelope, writer);
        }
    }

    public List<Credential> getCredentials() {
        return currentCredentials;
    }

    public void addCredential(Credential cred) {
        currentCredentials.add(cred);
    }

    public void removeCredential(Credential cred) {
        currentCredentials.removeIf(c -> c.getId().equals(cred.getId()));
    }
}
