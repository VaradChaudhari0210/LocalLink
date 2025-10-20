package com.example.locallink;

// Helper class to store data associated with a map marker
public class MapMarkerData {
    private String documentId;
    private String title;
    private String type; // "issue" or "event"

    public MapMarkerData(String documentId, String title, String type) {
        this.documentId = documentId;
        this.title = title;
        this.type = type;
    }

    public String getDocumentId() {
        return documentId;
    }

    public String getTitle() {
        return title;
    }

    public String getType() {
        return type;
    }
}

