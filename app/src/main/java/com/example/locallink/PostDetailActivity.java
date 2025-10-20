package com.example.locallink;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.CollapsingToolbarLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import de.hdodenhof.circleimageview.CircleImageView;

public class PostDetailActivity extends AppCompatActivity {

    private static final String TAG = "PostDetailActivity";
    public static final String EXTRA_POST_ID = "POST_ID";

    private CircleImageView imageViewUserAvatar;
    private TextView textViewAuthor, textViewTimestamp, textViewContent;
    private ImageView imageViewPostImage;
    private ProgressBar progressBar;
    private Toolbar toolbar;
    private CollapsingToolbarLayout collapsingToolbarLayout;

    private FirebaseFirestore db;
    private String postId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // EdgeToEdge.enable(this); // Optional
        setContentView(R.layout.activity_post_detail);

        toolbar = findViewById(R.id.toolbarPostDetail);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        collapsingToolbarLayout = findViewById(R.id.collapsingToolbarPostDetail);
        // We'll set the title later when data is loaded

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_post_detail), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            // Adjust padding for the root CoordinatorLayout's direct children if needed
            // The AppBarLayout and NestedScrollView usually handle insets appropriately.
            // v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        imageViewUserAvatar = findViewById(R.id.imageViewPostDetailUserAvatar);
        textViewAuthor = findViewById(R.id.textViewPostDetailAuthor);
        textViewTimestamp = findViewById(R.id.textViewPostDetailTimestamp);
        textViewContent = findViewById(R.id.textViewPostDetailContent);
        imageViewPostImage = findViewById(R.id.imageViewPostDetailImage);
        progressBar = findViewById(R.id.progressBarPostDetail);

        db = FirebaseFirestore.getInstance();

        postId = getIntent().getStringExtra(EXTRA_POST_ID);

        if (postId == null || postId.isEmpty()) {
            Toast.makeText(this, "Error: Post ID missing.", Toast.LENGTH_LONG).show();
            Log.e(TAG, "Post ID is null or empty.");
            finish();
            return;
        }

        loadPostDetails();
    }

    private void loadPostDetails() {
        progressBar.setVisibility(View.VISIBLE);
        db.collection("posts").document(postId)
                .get()
                .addOnCompleteListener(task -> {
                    progressBar.setVisibility(View.GONE);
                    if (task.isSuccessful()) {
                        DocumentSnapshot document = task.getResult();
                        if (document != null && document.exists()) {
                            Post post = document.toObject(Post.class); // Assuming you have a Post.java model
                            if (post != null) {
                                displayPostData(post);
                            } else {
                                Log.e(TAG, "Failed to parse post data for ID: " + postId);
                                Toast.makeText(PostDetailActivity.this, "Error loading post details.", Toast.LENGTH_SHORT).show();
                            }
                        } else {
                            Log.d(TAG, "No such document with ID: " + postId);
                            Toast.makeText(PostDetailActivity.this, "Post not found.", Toast.LENGTH_SHORT).show();
                            finish(); // Optional: finish if post not found
                        }
                    } else {
                        Log.e(TAG, "get failed with ", task.getException());
                        Toast.makeText(PostDetailActivity.this, "Error loading post details.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void displayPostData(Post post) {
        // Set Toolbar title (e.g., from author or a snippet of content)
        String title = "Post by " + (post.getAuthorName() != null ? post.getAuthorName() : "User");
        if (post.getTextContent() != null && post.getTextContent().length() > 30) {
            title = post.getTextContent().substring(0, 30) + "...";
        } else if (post.getTextContent() != null && !post.getTextContent().isEmpty()) {
            title = post.getTextContent();
        }
        collapsingToolbarLayout.setTitle(title);
        // If not using CollapsingToolbarLayout, set title directly on toolbar:
        // getSupportActionBar().setTitle(title);


        textViewAuthor.setText(post.getAuthorName() != null ? post.getAuthorName() : "Anonymous");

        if (post.getUserAvatarUrl() != null && !post.getUserAvatarUrl().isEmpty()) {
            Glide.with(this)
                    .load(post.getUserAvatarUrl())
                    .placeholder(R.drawable.ic_person_24) // your placeholder
                    .error(R.drawable.ic_person_24)       // your error placeholder
                    .into(imageViewUserAvatar);
        } else {
            imageViewUserAvatar.setImageResource(R.drawable.ic_person_24);
        }

        if (post.getTimestamp() != null) {
            long now = System.currentTimeMillis();
            CharSequence relativeTime = DateUtils.getRelativeTimeSpanString(
                    post.getTimestamp().toDate().getTime(), now, DateUtils.SECOND_IN_MILLIS);
            textViewTimestamp.setText(relativeTime);
        } else {
            textViewTimestamp.setText("Just now");
        }

        textViewContent.setText(post.getTextContent());

        if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
            imageViewPostImage.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(post.getImageUrl()) // Assuming this is the direct URL to the image
                    .placeholder(R.drawable.ic_image_placeholder_24) // Replace with your placeholder
                    .error(R.drawable.ic_broken_image_24)           // Replace with your error drawable
                    .into(imageViewPostImage);
        } else {
            imageViewPostImage.setVisibility(View.GONE);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed(); // Or finish();
        return true;
    }
}

