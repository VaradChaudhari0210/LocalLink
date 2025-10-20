package com.example.locallink;

import com.google.firebase.Timestamp;

public interface FeedableItem {
    // Common fields or methods needed for sorting or basic display
    Timestamp getTimestamp(); // Essential for sorting chronological feed
    String getItemId();      // To uniquely identify the item (Post ID or Issue ID)
    void setItemId(String id); // Setter for the ID
    String getItemType();    // To distinguish between "post" and "issue"

    // You might add more common methods if needed, like getTitleForDisplay()
}
