package com.thirdeye.crypto;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class CryptoEngineTest {

    @Test
    void testEncryptionAndDecryptionCycle() {
        CryptoEngine engine = new CryptoEngine();
        
        char[] password = {'S', 'e', 'c', 'r', 'e', 't'};
        byte[] salt = CryptoEngine.generateSalt();
        
        // Test key derivation (and memory clear tracking)
        assertTrue(engine.deriveKey(password, salt));
        
        // Ensure password was wiped
        assertEquals('\0', password[0]);

        try {
            String originalText = "TopSecretVaultData123!";
            byte[] plaintextBytes = originalText.getBytes(StandardCharsets.UTF_8);

            // Encrypt
            byte[] ciphertext = engine.encrypt(plaintextBytes);
            assertNotNull(ciphertext);
            assertNotEquals(plaintextBytes, ciphertext);

            // Decrypt
            byte[] decryptedBytes = engine.decrypt(ciphertext);
            String decryptedString = new String(decryptedBytes, StandardCharsets.UTF_8);

            assertEquals(originalText, decryptedString, "Decrypted text should match original");

        } catch (Exception e) {
            fail("Encryption/Decryption cycle threw exception: " + e.getMessage());
        }
    }
}
