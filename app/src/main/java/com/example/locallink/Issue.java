package com.example.locallink;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.ServerTimestamp;

public class Issue implements FeedableItem { // Implement the interface
    @Exclude
    private String issueId; // Document ID
    private String userId;
    private String reporterName;
    private String description;
    private GeoPoint location;
    private String status; // e.g., "reported", "in_progress", "resolved"
    // Optional: add an imageUrl if issues can have images

    @ServerTimestamp
    private Timestamp timestamp;

    public static final String TYPE = "issue"; // Type identifier

    public Issue() {
        // Firestore constructor
    }

    // Getters
    @Exclude
    @Override
    public String getItemId() { return issueId; }
    @Override
    public String getItemType() { return TYPE; }

    public String getUserId() { return userId; }
    public String getReporterName() { return reporterName; }
    public String getDescription() { return description; }
    public GeoPoint getLocation() { return location; }
    public String getStatus() { return status; }

    @Override
    public Timestamp getTimestamp() { return timestamp; }

    // Setters
    @Override
    public void setItemId(String issueId) { this.issueId = issueId; }

    public void setUserId(String userId) { this.userId = userId; }
    public void setReporterName(String reporterName) { this.reporterName = reporterName; }
    public void setDescription(String description) { this.description = description; }
    public void setLocation(GeoPoint location) { this.location = location; }
    public void setStatus(String status) { this.status = status; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }
}
