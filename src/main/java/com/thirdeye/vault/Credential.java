package com.thirdeye.vault;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Credential {
    private String id;
    private String title;
    private String username;
    private String password;
    private String url;
    private String notes;
    private List<String> passwordHistory = new ArrayList<>();

    public Credential() {
        this.id = UUID.randomUUID().toString();
    }

    public Credential(String title, String username, String password, String url, String notes) {
        this.id = UUID.randomUUID().toString();
        this.title = title;
        this.username = username;
        this.password = password;
        this.url = url;
        this.notes = notes;
    }

    // Getters
    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getUrl() { return url; }
    public String getNotes() { return notes; }
    public List<String> getPasswordHistory() { return passwordHistory; }

    // Setters
    public void setTitle(String title) { this.title = title; }
    public void setUsername(String username) { this.username = username; }
    public void setPassword(String password) { this.password = password; }
    public void setUrl(String url) { this.url = url; }
    public void setNotes(String notes) { this.notes = notes; }
    public void setPasswordHistory(List<String> passwordHistory) { this.passwordHistory = passwordHistory; }

    /**
     * Pushes the current password into history (max 3 entries) before it is changed.
     */
    public void pushToHistory(String oldPassword) {
        if (oldPassword == null || oldPassword.isEmpty()) return;
        if (!passwordHistory.isEmpty() && passwordHistory.get(0).equals(oldPassword)) return;
        passwordHistory.add(0, oldPassword);
        if (passwordHistory.size() > 3) passwordHistory.subList(3, passwordHistory.size()).clear();
    }
}
