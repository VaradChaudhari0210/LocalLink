package com.example.locallink;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.ServerTimestamp;

public class Event {
    private String eventId; // Document ID from Firestore
    private String userId; // User who created the event
    private String organizerName; // Name of the organizer (can be user's name)
    private String title;
    private String description;
    private GeoPoint location; // For map display
    private String address; // Formatted address string
    private Timestamp eventTimestamp; // Actual date and time OF THE EVENT
    @ServerTimestamp
    private Timestamp createdTimestamp; // When the event document was created/updated in Firestore
    private String imageUrl; // Optional image for the event

    public Event() {
        // Required empty public constructor for Firestore
    }

    public Event(String userId, String organizerName, String title, String description,
                 GeoPoint location, String address, Timestamp eventTimestamp, String imageUrl) {
        this.userId = userId;
        this.organizerName = organizerName;
        this.title = title;
        this.description = description;
        this.location = location;
        this.address = address;
        this.eventTimestamp = eventTimestamp; // This is crucial
        this.imageUrl = imageUrl;
    }

    // Getters
    public String getEventId() { return eventId; }
    public String getUserId() { return userId; }
    public String getOrganizerName() { return organizerName; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public GeoPoint getLocation() { return location; }
    public String getAddress() { return address; }
    public Timestamp getEventTimestamp() { return eventTimestamp; }
    public Timestamp getCreatedTimestamp() { return createdTimestamp; }
    public String getImageUrl() { return imageUrl; }

    // Setters
    public void setEventId(String eventId) { this.eventId = eventId; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setOrganizerName(String organizerName) { this.organizerName = organizerName; }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setLocation(GeoPoint location) { this.location = location; }
    public void setAddress(String address) { this.address = address; }
    public void setEventTimestamp(Timestamp eventTimestamp) { this.eventTimestamp = eventTimestamp; }
    public void setCreatedTimestamp(Timestamp createdTimestamp) { this.createdTimestamp = createdTimestamp; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
}
