package com.example.locallink;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.Timestamp; // Ensure this is imported
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentChange; // Crucial import
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Transaction;
// import com.google.firebase.storage.FirebaseStorage; // If deleting images from Storage

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FeedFragment extends Fragment implements FeedAdapter.OnFeedItemActionListener {

    private static final String TAG = "FeedFragment";

    private RecyclerView recyclerViewFeed;
    private FeedAdapter feedAdapter;
    private List<FeedableItem> feedItemList;
    private ProgressBar progressBarFeed;
    private FloatingActionButton fabCreateContent;
    private SwipeRefreshLayout swipeRefreshLayoutFeed; // Changed name from swipeRefreshLayoutEvents
    private TextView textViewNoContent;

    private FirebaseFirestore db;
    private ListenerRegistration postsListener;
    private ListenerRegistration issuesListener;
    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;
    private boolean isInitialLoad = true; // Flag to handle initial data population

    public static FeedFragment newInstance() {
        return new FeedFragment();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d(TAG, "onCreate called");
        feedItemList = new ArrayList<>(); // Initialize list here
        // Firebase instances will be initialized in onViewCreated or where first needed
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_feed, container, false);
        Log.d(TAG, "onCreateView called");

        recyclerViewFeed = view.findViewById(R.id.recyclerViewFeed);
        progressBarFeed = view.findViewById(R.id.progressBarFeed);
        fabCreateContent = view.findViewById(R.id.fabCreateContent);
        swipeRefreshLayoutFeed = view.findViewById(R.id.swipeRefreshLayoutFeed); // Corrected ID usage
        textViewNoContent = view.findViewById(R.id.textViewNoContent);

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Log.d(TAG, "onViewCreated called");

        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();
        db = FirebaseFirestore.getInstance();

        if (getContext() != null) {
            // feedItemList should already be initialized from onCreate
            feedAdapter = new FeedAdapter(getContext(), feedItemList, this);
            setupRecyclerView();
        } else {
            Log.e(TAG, "Context is null in onViewCreated, cannot initialize adapter.");
        }

        fabCreateContent.setOnClickListener(v -> showCreateContentDialog());
        swipeRefreshLayoutFeed.setOnRefreshListener(() -> {
            Log.d(TAG, "Swipe to refresh triggered.");
            // isInitialLoad = true; // Handled by attachListeners now
            attachListeners(true); // Pass true to indicate it's a refresh
        });

        if (currentUser == null) {
            if (textViewNoContent != null) {
                textViewNoContent.setText("Please log in to see the feed.");
                textViewNoContent.setVisibility(View.VISIBLE);
            }
            if (progressBarFeed != null) progressBarFeed.setVisibility(View.GONE);
            if (swipeRefreshLayoutFeed != null) swipeRefreshLayoutFeed.setRefreshing(false);
        }
        // Listeners will be attached in onStart()
    }

    private void setupRecyclerView() {
        if (recyclerViewFeed == null || feedAdapter == null || getContext() == null) {
            Log.e(TAG, "Cannot setup RecyclerView: a component is null or context is null.");
            return;
        }
        recyclerViewFeed.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerViewFeed.setAdapter(feedAdapter);
        Log.d(TAG, "RecyclerView setup complete.");
    }

    private void showCreateContentDialog() {
        if (getContext() == null) {
            Log.e(TAG, "Cannot show create content dialog, context is null.");
            return;
        }
        final CharSequence[] options = {"Create a Community Post", "Report an Issue", "Cancel"};
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("What would you like to do?");
        builder.setItems(options, (dialog, item) -> {
            if (getActivity() == null) return;
            if (options[item].equals("Create a Community Post")) {
                startActivity(new Intent(getActivity(), CreatePostActivity.class));
            } else if (options[item].equals("Report an Issue")) {
                startActivity(new Intent(getActivity(), ReportIssueActivity.class));
            } else if (options[item].equals("Cancel")) {
                dialog.dismiss();
            }
        });
        builder.show();
    }

    @Override
    public void onStart() {
        super.onStart();
        Log.d(TAG, "onStart called. Current user: " + (currentUser != null ? currentUser.getUid() : "null"));
        if (currentUser != null) {
            // isInitialLoad = true; // This will be set true inside attachListeners if needed
            attachListeners(false); // Initial attach, not a manual refresh
        } else {
            Log.d(TAG, "No current user in onStart, not attaching listeners. Displaying login message.");
            updateFeedDisplayState(); // Ensure UI reflects no user state
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        Log.d(TAG, "onStop called. Removing listeners.");
        removeListeners();
    }

    private void removeListeners() {
        if (postsListener != null) {
            postsListener.remove();
            postsListener = null;
            Log.d(TAG, "Posts listener removed.");
        }
        if (issuesListener != null) {
            issuesListener.remove();
            issuesListener = null;
            Log.d(TAG, "Issues listener removed.");
        }
    }

    private void attachListeners(boolean isManualRefresh) {
        if (currentUser == null) {
            Log.d(TAG, "No current user, aborting attachListeners.");
            if (swipeRefreshLayoutFeed != null) swipeRefreshLayoutFeed.setRefreshing(false);
            updateFeedDisplayState(); // Update UI to show "no content" or login message
            return;
        }

        Log.d(TAG, "attachListeners called. isManualRefresh: " + isManualRefresh);

        // Reset isInitialLoad if it's a new attachment cycle (not just a background update)
        // or if it's a manual refresh.
        if (postsListener == null && issuesListener == null || isManualRefresh) {
            isInitialLoad = true;
            Log.d(TAG, "isInitialLoad set to true.");
        }


        if (isInitialLoad || isManualRefresh) {
            if (progressBarFeed != null) progressBarFeed.setVisibility(View.VISIBLE);
            if (textViewNoContent != null) textViewNoContent.setVisibility(View.GONE);
            Log.d(TAG, "Progress bar visible, no content text gone for initial/manual load.");
        }
        if (isManualRefresh && swipeRefreshLayoutFeed != null) {
            swipeRefreshLayoutFeed.setRefreshing(true);
            Log.d(TAG, "SwipeRefreshLayout refreshing.");
        }

        // Always remove old listeners before attaching new ones to avoid multiple listeners
        removeListeners();

        if (isInitialLoad || isManualRefresh) {
            feedItemList.clear();
            if (feedAdapter != null) feedAdapter.notifyDataSetChanged();
            Log.d(TAG, "feedItemList cleared due to initial load or manual refresh.");
        }

        // Listener for Posts
        Query postsQuery = db.collection("posts").orderBy("timestamp", Query.Direction.DESCENDING).limit(50);
        postsListener = postsQuery.addSnapshotListener((snapshots, e) -> {
            boolean wasInitialLoadForThisListener = isInitialLoad; // Capture state for this specific callback
            if (e != null) {
                Log.w(TAG, "Posts listen failed.", e);
                if (wasInitialLoadForThisListener) isInitialLoad = false;
                sortAndNotifyAdapter();
                updateFeedDisplayState();
                return;
            }
            if (snapshots != null) {
                Log.d(TAG, "Posts snapshot: " + snapshots.getDocumentChanges().size() + " changes. Initial: " + wasInitialLoadForThisListener);
                boolean dataChanged = false;
                for (DocumentChange dc : snapshots.getDocumentChanges()) {
                    Post post = dc.getDocument().toObject(Post.class);
                    if (post == null) continue;
                    post.setItemId(dc.getDocument().getId());
                    int existingIndex = findItemIndexById(post.getItemId(), Post.TYPE);
                    switch (dc.getType()) {
                        case ADDED:
                            if (existingIndex == -1) { feedItemList.add(post); dataChanged = true; Log.d(TAG, "Post ADDED: " + post.getItemId());}
                            else { feedItemList.set(existingIndex, post); dataChanged = true; Log.d(TAG, "Post REPLACED on ADDED: " + post.getItemId());}
                            break;
                        case MODIFIED:
                            if (existingIndex != -1) { feedItemList.set(existingIndex, post); dataChanged = true; Log.d(TAG, "Post MODIFIED: " + post.getItemId());}
                            else { feedItemList.add(post); dataChanged = true; Log.d(TAG, "Post MODIFIED but ADDED: " + post.getItemId());}
                            break;
                        case REMOVED:
                            if (existingIndex != -1) { feedItemList.remove(existingIndex); dataChanged = true; Log.d(TAG, "Post REMOVED: " + post.getItemId());}
                            break;
                    }
                }
                if (dataChanged || wasInitialLoadForThisListener) {
                    sortAndNotifyAdapter();
                }
            }
            if (wasInitialLoadForThisListener) isInitialLoad = false;
            updateFeedDisplayState();
        });
        Log.d(TAG, "Posts listener attached.");

        // Listener for Issues
        Query issuesQuery = db.collection("issues").orderBy("timestamp", Query.Direction.DESCENDING).limit(50);
        issuesListener = issuesQuery.addSnapshotListener((snapshots, e) -> {
            boolean wasInitialLoadForThisListener = isInitialLoad; // Capture state
            if (e != null) {
                Log.w(TAG, "Issues listen failed.", e);
                if (wasInitialLoadForThisListener) isInitialLoad = false;
                sortAndNotifyAdapter();
                updateFeedDisplayState();
                return;
            }
            if (snapshots != null) {
                Log.d(TAG, "Issues snapshot: " + snapshots.getDocumentChanges().size() + " changes. Initial: " + wasInitialLoadForThisListener);
                boolean dataChanged = false;
                for (DocumentChange dc : snapshots.getDocumentChanges()) {
                    Issue issue = dc.getDocument().toObject(Issue.class);
                    if (issue == null) continue;
                    issue.setItemId(dc.getDocument().getId());
                    int existingIndex = findItemIndexById(issue.getItemId(), Issue.TYPE);
                    switch (dc.getType()) {
                        case ADDED:
                            if (existingIndex == -1) { feedItemList.add(issue); dataChanged = true; Log.d(TAG, "Issue ADDED: " + issue.getItemId());}
                            else { feedItemList.set(existingIndex, issue); dataChanged = true; Log.d(TAG, "Issue REPLACED on ADDED: " + issue.getItemId());}
                            break;
                        case MODIFIED:
                            if (existingIndex != -1) { feedItemList.set(existingIndex, issue); dataChanged = true; Log.d(TAG, "Issue MODIFIED: " + issue.getItemId());}
                            else { feedItemList.add(issue); dataChanged = true; Log.d(TAG, "Issue MODIFIED but ADDED: " + issue.getItemId());}
                            break;
                        case REMOVED:
                            if (existingIndex != -1) { feedItemList.remove(existingIndex); dataChanged = true; Log.d(TAG, "Issue REMOVED: " + issue.getItemId());}
                            break;
                    }
                }
                if (dataChanged || wasInitialLoadForThisListener) {
                    sortAndNotifyAdapter();
                }
            }
            if (wasInitialLoadForThisListener && issuesListener != null) { // Check if this listener is still the active one
                // Only this listener should set isInitialLoad to false if it's the one responsible for the "initial" part
                // This logic needs to be careful if both listeners are expected to contribute to the "initial load" state.
                // A simpler approach might be to set isInitialLoad = false after both have fired once, or after a timeout.
                // For now, let's assume either can complete the "initial" phase view.
                isInitialLoad = false;
            }
            updateFeedDisplayState();
        });
        Log.d(TAG, "Issues listener attached.");
    }


    private int findItemIndexById(String id, String type) {
        if (id == null || type == null) return -1;
        for (int i = 0; i < feedItemList.size(); i++) {
            FeedableItem item = feedItemList.get(i);
            if (item != null && id.equals(item.getItemId()) && type.equals(item.getItemType())) {
                return i;
            }
        }
        return -1;
    }

    private synchronized void sortAndNotifyAdapter() {
        if (feedItemList == null) {
            Log.w(TAG, "sortAndNotifyAdapter called with null feedItemList.");
            return;
        }

        try {
            Collections.sort(feedItemList, (o1, o2) -> {
                if (o1 == null || o2 == null) return 0;
                Timestamp t1 = o1.getTimestamp();
                Timestamp t2 = o2.getTimestamp();
                if (t1 == null && t2 == null) return 0;
                if (t1 == null) return 1;
                if (t2 == null) return -1;
                return t2.compareTo(t1);
            });
        } catch (Exception ex) {
            Log.e(TAG, "Error during sorting feed items: ", ex);
        }

        if (feedAdapter != null) {
            feedAdapter.notifyDataSetChanged();
            Log.d(TAG, "Adapter notified. Item count: " + feedItemList.size());
        } else {
            Log.w(TAG, "feedAdapter is null in sortAndNotifyAdapter.");
        }
    }

    private synchronized void updateFeedDisplayState() {
        if (getView() == null || getContext() == null) {
            Log.w(TAG, "updateFeedDisplayState called but view or context is null.");
            // If called before view is ready or after destroyed, just return.
            if (swipeRefreshLayoutFeed != null) swipeRefreshLayoutFeed.setRefreshing(false); // Ensure this stops
            return;
        }

        if (progressBarFeed != null) progressBarFeed.setVisibility(View.GONE);
        if (swipeRefreshLayoutFeed != null) swipeRefreshLayoutFeed.setRefreshing(false);

        if (currentUser == null) { // Added check for current user
            if (textViewNoContent != null) {
                textViewNoContent.setText("Please log in to see the feed.");
                textViewNoContent.setVisibility(View.VISIBLE);
            }
        } else if (feedItemList.isEmpty()) {
            if (textViewNoContent != null) {
                textViewNoContent.setText("No posts or issues found.");
                textViewNoContent.setVisibility(View.VISIBLE);
            }
        } else {
            if (textViewNoContent != null) {
                textViewNoContent.setVisibility(View.GONE);
            }
        }
        Log.d(TAG, "Feed display state updated. Is empty: " + feedItemList.isEmpty() + ". Current user: " + (currentUser != null));
    }


    @Override
    public void onDestroyView() {
        super.onDestroyView();
        Log.d(TAG, "onDestroyView called. Removing listeners as a safeguard.");
        removeListeners();
        recyclerViewFeed = null;
        feedAdapter = null;
        progressBarFeed = null;
        fabCreateContent = null;
        swipeRefreshLayoutFeed = null;
        textViewNoContent = null;
        Log.d(TAG, "Views nullified in onDestroyView.");
    }

    // --- FeedAdapter.OnFeedItemActionListener Implementation ---

    @Override
    public void onFeedItemClicked(FeedableItem item) {
        if (getContext() == null || item == null || item.getItemId() == null) {
            Log.e(TAG, "Cannot handle feed item click, context or item/ID is null.");
            return;
        }

        Log.d(TAG, "Feed item clicked. Type: " + item.getItemType() + ", ID: " + item.getItemId());
        if (item.getItemType().equals(Post.TYPE)) {
            Intent intent = new Intent(getContext(), PostDetailActivity.class);
            intent.putExtra(PostDetailActivity.EXTRA_POST_ID, item.getItemId());
            startActivity(intent);
        } else if (item.getItemType().equals(Issue.TYPE)) {
            Intent intent = new Intent(getContext(), IssueDetailActivity.class);
            intent.putExtra("ISSUE_ID", item.getItemId());
            startActivity(intent);
        }
    }

    @Override
    public void onPostLikeClicked(String postId, boolean isCurrentlyLiked) {
        if (currentUser == null) {
            if (getContext() != null) Toast.makeText(getContext(), "Please log in to like posts.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (postId == null || getContext() == null || db == null) {
            Log.e(TAG, "Cannot process like: postId, context, or db is null.");
            return;
        }

        Log.d(TAG, "Like clicked for post: " + postId + ", was client-side liked: " + isCurrentlyLiked);

        DocumentReference postRef = db.collection("posts").document(postId);
        String currentUserId = currentUser.getUid();

        db.runTransaction((Transaction.Function<Void>) transaction -> {
            DocumentSnapshot snapshot = transaction.get(postRef);
            if (!snapshot.exists()) {
                throw new FirebaseFirestoreException("Post " + postId + " not found while trying to like.", FirebaseFirestoreException.Code.NOT_FOUND);
            }

            long newLikeCount;
            List<String> likedByList = (List<String>) snapshot.get("likedBy");
            if (likedByList == null) {
                likedByList = new ArrayList<>();
            }
            long currentDbLikeCount = snapshot.getLong("likeCount") != null ? snapshot.getLong("likeCount") : 0;


            if (likedByList.contains(currentUserId)) { // User is unliking
                Log.d(TAG, "User " + currentUserId + " is UNLIKING post " + postId + " (DB state)");
                transaction.update(postRef, "likedBy", FieldValue.arrayRemove(currentUserId));
                newLikeCount = Math.max(0, currentDbLikeCount - 1);
            } else { // User is liking
                Log.d(TAG, "User " + currentUserId + " is LIKING post " + postId + " (DB state)");
                transaction.update(postRef, "likedBy", FieldValue.arrayUnion(currentUserId));
                newLikeCount = currentDbLikeCount + 1;
            }
            transaction.update(postRef, "likeCount", newLikeCount);
            return null;
        }).addOnSuccessListener(aVoid -> {
            Log.d(TAG, "Like transaction successful for post: " + postId);
            // UI will update automatically due to SnapshotListener
        }).addOnFailureListener(e -> {
            Log.e(TAG, "Like transaction failed for post: " + postId, e);
            if (getContext() != null) {
                Toast.makeText(getContext(), "Failed to update like: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }


    @Override
    public void onPostAuthorClicked(String userId) {
        if (getContext() == null || userId == null) return;
        Toast.makeText(getContext(), "Author profile clicked: " + userId, Toast.LENGTH_SHORT).show();
        // Intent intent = new Intent(getContext(), ProfileActivity.class);
        // intent.putExtra("USER_ID", userId);
        // startActivity(intent);
    }

    @Override
    public void onPostShareClicked(Post post) {
        if (getContext() == null || post == null) return;
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        String shareBody = "Check out this post on LocalLink: " +
                (post.getTextContent() != null ? post.getTextContent() : "(no text content)");
        // Add more details if needed
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Post from LocalLink by " + (post.getAuthorName() != null ? post.getAuthorName(): "A User"));
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareBody);
        try {
            startActivity(Intent.createChooser(shareIntent, "Share Post via"));
        } catch (Exception e) {
            if(getContext() != null) Toast.makeText(getContext(), "No app found to handle sharing.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPostOptionsClicked(Post post, View anchorView, int position) {
        if (getContext() == null || currentUser == null || post == null || post.getUserId() == null || !currentUser.getUid().equals(post.getUserId())) {
            Log.d(TAG, "Post options condition not met or user mismatch for post: " + (post != null ? post.getItemId() : "null post"));
            return;
        }
        PopupMenu popup = new PopupMenu(getContext(), anchorView);
        popup.getMenuInflater().inflate(R.menu.post_options_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            if (getActivity() == null) return false;
            int itemId = item.getItemId();
            if (itemId == R.id.action_edit_post) {
                Intent editIntent = new Intent(getActivity(), EditPostActivity.class);
                editIntent.putExtra("POST_ID", post.getItemId());
                startActivity(editIntent);
                return true;
            } else if (itemId == R.id.action_delete_post) {
                showDeletePostConfirmationDialog(post, position);
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showDeletePostConfirmationDialog(Post post, int position) {
        if (getContext() == null || post == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle("Delete Post")
                .setMessage("Are you sure you want to delete this post?")
                .setPositiveButton("Delete", (dialog, which) -> deletePostFromFirestore(post, position))
                .setNegativeButton("Cancel", null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void deletePostFromFirestore(Post post, int position) {
        if (post == null || post.getItemId() == null || getContext() == null || db == null) {
            Log.e(TAG, "Cannot delete post, essential object is null.");
            return;
        }
        Log.d(TAG, "Attempting to delete post from Firestore: " + post.getItemId());

        // Optional: Delete image from Firebase Storage
        // ...

        db.collection("posts").document(post.getItemId())
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Post deleted successfully from Firestore: " + post.getItemId());
                    if(getContext() != null) Toast.makeText(getContext(), "Post deleted", Toast.LENGTH_SHORT).show();
                    // SnapshotListener will handle UI update.
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error deleting post from Firestore: " + post.getItemId(), e);
                    if (getContext() != null) {
                        Toast.makeText(getContext(), "Error deleting post: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
