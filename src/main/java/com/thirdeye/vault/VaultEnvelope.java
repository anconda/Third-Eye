package com.thirdeye.vault;

/**
 * VaultEnvelope acts as the cleartext JSON wrapper that gets saved
 * to the file system. It stores the required Salt and the encrypted
 * vault payload containing all credentials.
 */
public class VaultEnvelope {
    private String saltBase64;
    private String vaultDataEncryptedBase64;

    public VaultEnvelope() {}

    public VaultEnvelope(String saltBase64, String vaultDataEncryptedBase64) {
        this.saltBase64 = saltBase64;
        this.vaultDataEncryptedBase64 = vaultDataEncryptedBase64;
    }

    public String getSaltBase64() {
        return saltBase64;
    }

    public void setSaltBase64(String saltBase64) {
        this.saltBase64 = saltBase64;
    }

    public String getVaultDataEncryptedBase64() {
        return vaultDataEncryptedBase64;
    }

    public void setVaultDataEncryptedBase64(String vaultDataEncryptedBase64) {
        this.vaultDataEncryptedBase64 = vaultDataEncryptedBase64;
    }
}
