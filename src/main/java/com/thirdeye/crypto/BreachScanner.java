package com.thirdeye.crypto;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.time.Duration;

/**
 * Validates a password against the HaveIBeenPwned API using the k-Anonymity model.
 * Only the first 5 characters of the SHA-1 hash are sent to the API.
 */
public class BreachScanner {

    private static final String API_URL = "https://api.pwnedpasswords.com/range/";
    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * Checks how many times a password has been breached.
     * @param password The plaintext password to check.
     * @return The number of times breached, or 0 if safe. Returns -1 if an error occurred.
     */
    public static int checkPasswordFast(String password) {
        if (password == null || password.isEmpty()) return 0;

        try {
            // 1. Hash the password with SHA-1
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] hashBytes = md.digest(password.getBytes("UTF-8"));
            
            // Convert to Hex String
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02X", b)); // Uppercase hex is required by HIBP
            }
            String fullHash = sb.toString();
            
            // 2. Extract prefix and suffix
            String prefix = fullHash.substring(0, 5);
            String suffix = fullHash.substring(5);

            // 3. Query the API with the prefix
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL + prefix))
                    .GET()
                    .header("User-Agent", "ThirdEye-PasswordManager")
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() != 200) {
                System.err.println("HIBP API returned status: " + response.statusCode());
                return -1;
            }

            // 4. Parse response body for matching suffix
            String[] lines = response.body().split("\n");
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty()) continue;
                
                String[] parts = line.split(":");
                if (parts.length == 2 && parts[0].equals(suffix)) {
                    return Integer.parseInt(parts[1]);
                }
            }

            return 0; // Not found in breach list
            
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }
}
