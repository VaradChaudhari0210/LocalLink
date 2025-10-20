package com.example.locallink;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ImageButton;
import android.util.Base64;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

import de.hdodenhof.circleimageview.CircleImageView;

public class ProfileFragment extends Fragment implements PostAdapter.OnPostActionListener {

    private static final String TAG = "ProfileFragment";

    private CircleImageView imageViewProfileUserAvatar;
    private TextView textViewProfileUserName, textViewProfileUserEmail, textViewProfileNoPosts;
    private RecyclerView recyclerViewProfileUserPosts;
    private ImageButton buttonProfileSettings;
    private ProgressBar progressBarProfile;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private PostAdapter postAdapter;
    private List<Post> userPostsList;
    private ListenerRegistration userPostsListener;

    public ProfileFragment() {
        // Required empty public constructor
    }

    public static ProfileFragment newInstance() {
        return new ProfileFragment();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        currentUser = mAuth.getCurrentUser();
        userPostsList = new ArrayList<>();

        if (getContext() != null) {
            // 'this' refers to ProfileFragment itself, which is a Fragment and implements OnPostActionListener
            postAdapter = new PostAdapter(getContext(), userPostsList, this, this);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        imageViewProfileUserAvatar = view.findViewById(R.id.imageViewProfileUserAvatar);
        textViewProfileUserName = view.findViewById(R.id.textViewProfileUserName);
        textViewProfileUserEmail = view.findViewById(R.id.textViewProfileUserEmail);
        textViewProfileNoPosts = view.findViewById(R.id.textViewProfileNoPosts);
        recyclerViewProfileUserPosts = view.findViewById(R.id.recyclerViewProfileUserPosts);
        progressBarProfile = view.findViewById(R.id.progressBarProfile);

        recyclerViewProfileUserPosts.setLayoutManager(new LinearLayoutManager(getContext()));
        if (postAdapter != null) {
            recyclerViewProfileUserPosts.setAdapter(postAdapter);
        } else {
            // Fallback or error handling if adapter is null
            Log.e(TAG, "PostAdapter is null in onCreateView. Context might have been null in onCreate.");
            // Re-initialize if necessary, though this indicates an issue in onCreate
            if (getContext() != null) {
                postAdapter = new PostAdapter(getContext(), userPostsList, this, this);
                recyclerViewProfileUserPosts.setAdapter(postAdapter);
            }
        }

        imageViewProfileUserAvatar = view.findViewById(R.id.imageViewProfileUserAvatar);
        textViewProfileUserName = view.findViewById(R.id.textViewProfileUserName);
        textViewProfileUserEmail = view.findViewById(R.id.textViewProfileUserEmail);
        // ... etc.

        // Find the new settings button
        buttonProfileSettings = view.findViewById(R.id.buttonProfileSettings);

        // Add the click listener for the settings button
        buttonProfileSettings.setOnClickListener(v -> openSettings());

        return view;
    }

    private void openSettings() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new SettingsFragment()) // Use your main container ID
                    .addToBackStack(null) // Allows the user to press back to return to the profile
                    .commit();
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (currentUser != null) {
            loadUserProfile();
            loadUserPosts();
        } else {
            // Handle case where user is not logged in
            if (getActivity() != null) {
                Toast.makeText(getContext(), "Please log in to view your profile.", Toast.LENGTH_LONG).show();
                // Consider navigating to LoginActivity
                // Intent loginIntent = new Intent(getActivity(), LoginActivity.class);
                // loginIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                // startActivity(loginIntent);
                // getActivity().finish();
            }
        }
    }

    private void loadUserProfile() {
        if (currentUser == null || getContext() == null) return;

        // Set the name and email directly from Firebase Auth user object
        textViewProfileUserName.setText(currentUser.getDisplayName() != null && !currentUser.getDisplayName().isEmpty() ? currentUser.getDisplayName() : "No Name");
        textViewProfileUserEmail.setText(currentUser.getEmail());

        // --- NEW LOGIC: Fetch the profile picture from Firestore ---
        db.collection("users").document(currentUser.getUid()).get()
                .addOnCompleteListener(task -> {
                    if (getContext() == null) { // Check context again in async callback
                        return;
                    }
                    if (task.isSuccessful() && task.getResult() != null) {
                        DocumentSnapshot document = task.getResult();
                        if (document.exists()) {
                            // Get the userAvatarUrl which contains the Base64 string
                            String base64Image = document.getString("userAvatarUrl");

                            if (base64Image != null && !base64Image.isEmpty()) {
                                // Decode the Base64 string and load it with Glide
                                try {
                                    byte[] imageBytes = Base64.decode(base64Image, Base64.DEFAULT);
                                    Glide.with(getContext())
                                            .asBitmap()
                                            .load(imageBytes)
                                            .placeholder(R.drawable.ic_person_24)
                                            .error(R.drawable.ic_person_24)
                                            .into(imageViewProfileUserAvatar);
                                } catch (IllegalArgumentException e) {
                                    Log.e(TAG, "Base64 string is invalid.", e);
                                    imageViewProfileUserAvatar.setImageResource(R.drawable.ic_person_24); // Fallback
                                }
                            } else {
                                // Field is null or empty, show default avatar
                                imageViewProfileUserAvatar.setImageResource(R.drawable.ic_person_24);
                            }
                        } else {
                            // User document doesn't exist in Firestore, use default avatar
                            Log.d(TAG, "No user document found in Firestore for UID: " + currentUser.getUid());
                            imageViewProfileUserAvatar.setImageResource(R.drawable.ic_person_24);
                        }
                    } else {
                        // Failed to fetch document, use default avatar
                        Log.e(TAG, "Failed to fetch user document from Firestore.", task.getException());
                        imageViewProfileUserAvatar.setImageResource(R.drawable.ic_person_24);
                    }
                });
    }

                                    private void loadUserPosts() {
        if (currentUser == null) return;
        progressBarProfile.setVisibility(View.VISIBLE);
        textViewProfileNoPosts.setVisibility(View.GONE);

        if (userPostsListener != null) {
            userPostsListener.remove(); // Remove previous listener to avoid duplicates
        }

        Query userPostsQuery = db.collection("posts")
                .whereEqualTo("userId", currentUser.getUid())
                .orderBy("timestamp", Query.Direction.DESCENDING);

        userPostsListener = userPostsQuery.addSnapshotListener((snapshots, e) -> {
            progressBarProfile.setVisibility(View.GONE);
            if (e != null) {
                Log.w(TAG, "Listen failed for user posts.", e);
                Toast.makeText(getContext(), "Error loading your posts.", Toast.LENGTH_SHORT).show();
                return;
            }

            if (snapshots != null) {
                userPostsList.clear();
                for (QueryDocumentSnapshot doc : snapshots) {
                    Post post = doc.toObject(Post.class);
                    post.setPostId(doc.getId());
                    userPostsList.add(post);
                }
                if (postAdapter != null) {
                    postAdapter.notifyDataSetChanged(); // Or use DiffUtil for better performance
                }

                if (userPostsList.isEmpty()) {
                    textViewProfileNoPosts.setVisibility(View.VISIBLE);
                } else {
                    textViewProfileNoPosts.setVisibility(View.GONE);
                }
            }
        });
    }

    private void logoutUser() {
        mAuth.signOut();
        if (getActivity() != null) {
            Intent intent = new Intent(getActivity(), LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            getActivity().finish();
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (userPostsListener != null) {
            userPostsListener.remove(); // Detach Firestore listener
        }
    }

    // --- Implementation of PostAdapter.OnPostActionListener ---
    @Override
    public void onLikeClicked(String postId) {
        // Since these are the user's own posts, liking might be disabled or handled differently.
        Toast.makeText(getContext(), "Like clicked on your post: " + postId, Toast.LENGTH_SHORT).show();
        // Implement actual like logic if needed (e.g., update Firestore)
    }

    @Override
    public void onAuthorClicked(String userId) {
        // This is the user's own profile, so clicking the author might do nothing,
        // or you could refresh the profile.
        // Toast.makeText(getContext(), "You are viewing your own profile.", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onPostDeleted(String postId, int position) {
        Log.d(TAG, "Callback: Post deleted from adapter - ID: " + postId + " at original position: " + position);
        // With SnapshotListener, Firestore will automatically update the list.
        // This callback is mainly for confirmation or additional UI logic if needed.
        Toast.makeText(getContext(), "Post deleted.", Toast.LENGTH_SHORT).show();

        // The list (userPostsList) should be updated by the SnapshotListener.
        // We just need to ensure the "No posts" message is correctly shown if the list becomes empty.
        if (userPostsList.isEmpty()) {
            textViewProfileNoPosts.setVisibility(View.VISIBLE);
        } else {
            textViewProfileNoPosts.setVisibility(View.GONE);
        }
    }


    // If you used startActivityForResult for EditPostActivity from PostAdapter,
    // you would handle the result here.
    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PostAdapter.EDIT_POST_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            // Post was successfully edited.
            // If NOT using SnapshotListener, you'd re-fetch posts here.
            // With SnapshotListener, Firestore updates will automatically refresh the UI.
            Log.d(TAG, "Post edited, SnapshotListener should update the UI.");
            Toast.makeText(getContext(), "Post updated!", Toast.LENGTH_SHORT).show();
            // Optionally, scroll to the top or the edited post's position if you can determine it.
        }
    }

    @Override
    public void onShareClicked(final Post post) {
        if (getContext() == null || post == null) return;

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");

        String subject = "Check out this post on LocalLink by " + post.getAuthorName();
        StringBuilder shareBody = new StringBuilder();

        if (post.getTextContent() != null && !post.getTextContent().isEmpty()) {
            shareBody.append(post.getTextContent()).append("\n\n");
        } else {
            shareBody.append("A post by ").append(post.getAuthorName()).append("\n\n");
        }

        if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
            shareBody.append("Image: ").append(post.getImageUrl()).append("\n");
        }

        // Add a placeholder or actual link to your app/website for the post
        String appLink = "\nView on LocalLink: https://yourlocallinkapp.com/post/" + post.getPostId();
        shareBody.append(appLink);

        shareIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareBody.toString());

        try {
            startActivity(Intent.createChooser(shareIntent, "Share Post via"));
        } catch (android.content.ActivityNotFoundException ex) {
            Toast.makeText(getContext(), "No app found to handle sharing.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPostItemClicked(String postId, String authorName) {
        if (getContext() == null) return;
        Log.d(TAG, "Post item clicked. ID: " + postId + ", Author: " + authorName); // For debugging
        Intent intent = new Intent(getContext(), PostDetailActivity.class);
        intent.putExtra(PostDetailActivity.EXTRA_POST_ID, postId);
        // You could also pass authorName if PostDetailActivity wants to use it for an initial title
        // intent.putExtra("POST_AUTHOR_NAME", authorName);
        startActivity(intent);
    }
}
