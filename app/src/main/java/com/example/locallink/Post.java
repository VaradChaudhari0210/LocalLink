package com.example.locallink;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;

public class Post implements FeedableItem{
    @Exclude
    private String postId; // Document ID from Firestore
    private String userId; // ID of the user who created the post
    private String authorName; // Name of the user
    private String userAvatarUrl; // URL of the user's profile picture (optional)
    private String textContent;
    private String imageUrl; // URL of an image attached to the post (optional)
    @ServerTimestamp
    private Timestamp timestamp;
    private int likeCount = 0;
    private List<String> likedBy = new ArrayList<>();

    public static final String TYPE = "post";

    public Post() {
        // Required empty public constructor for Firestore
    }

    public Post(String userId, String authorName, String userAvatarUrl, String textContent, String imageUrl) {
        this.userId = userId;
        this.authorName = authorName;
        this.userAvatarUrl = userAvatarUrl;
        this.textContent = textContent;
        this.imageUrl = imageUrl;
        // Timestamp will be set by Firestore server-side
    }

    // Getters
    @Exclude // Exclude from Firestore mapping if it's set manually from document.getId()
    @Override
    public String getItemId() { return postId; }
    @Override
    public String getItemType() { return TYPE; }

    public String getPostId() { return postId; }
    public String getUserId() { return userId; }
    public String getAuthorName() { return authorName; }
    public String getUserAvatarUrl() { return userAvatarUrl; }
    public String getTextContent() { return textContent; }
    public String getImageUrl() { return imageUrl; }
    public Timestamp getTimestamp() { return timestamp; }

    // Setters
    @Override
    public void setItemId(String postId) { this.postId = postId; }

    public void setPostId(String postId) { this.postId = postId; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
    public void setUserAvatarUrl(String userAvatarUrl) { this.userAvatarUrl = userAvatarUrl; }
    public void setTextContent(String textContent) { this.textContent = textContent; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }


    public int getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(int likeCount) {
        this.likeCount = likeCount;
    }

    public List<String> getLikedBy() {
        if (likedBy == null) {
            likedBy = new ArrayList<>(); // Ensure it's not null
        }
        return likedBy;
    }

    public void setLikedBy(List<String> likedBy) {
        this.likedBy = likedBy;
    }



    // Helper method
    @Exclude // Exclude from Firestore serialization if you manage likes in a subcollection
    public boolean isLikedByCurrentUser(String currentUserId) {
        if (currentUserId == null || likedBy == null) {
            return false;
        }
        return likedBy.contains(currentUserId);
    }
}
