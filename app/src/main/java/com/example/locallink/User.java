package com.example.locallink;

public class User {
    private String username; // Changed from 'name' to 'username' to be consistent
    private String email;
    private String userAvatarUrl;

    // Required empty public constructor for Firestore
    public User() {
    }

    public User(String username, String email, String userAvatarUrl) {
        this.username = username;
        this.email = email;
        this.userAvatarUrl = userAvatarUrl;
    }

    // Getters and Setters

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getUserAvatarUrl() {
        return userAvatarUrl;
    }

    public void setUserAvatarUrl(String userAvatarUrl) {
        this.userAvatarUrl = userAvatarUrl;
    }
}
