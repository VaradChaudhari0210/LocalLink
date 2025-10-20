package com.example.locallink;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.util.Base64;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class CreatePostActivity extends AppCompatActivity {

    private static final String TAG = "CreatePostActivity";

    private TextInputEditText editTextCreatePostContent;
    private ImageView imageViewCreatePostPreview;
    private Button buttonAddImage, buttonSubmitPost;
    private ProgressBar progressBarCreatePost;
    private Toolbar toolbarCreatePost;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;

    private Uri selectedImageUri;
    private String selectedImageBase64;

    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private ActivityResultLauncher<String> requestPermissionLauncher;

    private static final int MAX_BASE64_SIZE_BYTES = 700 * 1024; // 700KB limit for post image
    private static final int COMPRESSION_QUALITY = 60; // Adjust quality (0-100)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_post);

        toolbarCreatePost = findViewById(R.id.toolbarCreatePost);
        setSupportActionBar(toolbarCreatePost);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Create Post");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbarCreatePost.setNavigationOnClickListener(v -> onBackPressed());

        editTextCreatePostContent = findViewById(R.id.editTextCreatePostContent);
        imageViewCreatePostPreview = findViewById(R.id.imageViewCreatePostPreview);
        buttonAddImage = findViewById(R.id.buttonAddImage);
        buttonSubmitPost = findViewById(R.id.buttonSubmitPost);
        progressBarCreatePost = findViewById(R.id.progressBarCreatePost);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "You need to be logged in to create a post.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        initializeLaunchers();

        buttonAddImage.setOnClickListener(v -> checkStoragePermissionAndOpenGallery());
        buttonSubmitPost.setOnClickListener(v -> submitPost());
    }

    private void initializeLaunchers() {
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        selectedImageUri = result.getData().getData();
                        imageViewCreatePostPreview.setVisibility(View.VISIBLE);
                        Glide.with(this).load(selectedImageUri).into(imageViewCreatePostPreview);

                        try {
                            Bitmap bitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), selectedImageUri);
                            Bitmap scaledBitmap = scaleBitmap(bitmap, 800);

                            ByteArrayOutputStream baos = new ByteArrayOutputStream();
                            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESSION_QUALITY, baos);
                            byte[] imageBytes = baos.toByteArray();
                            selectedImageBase64 = Base64.encodeToString(imageBytes, Base64.DEFAULT);

                            if (selectedImageBase64.getBytes().length > MAX_BASE64_SIZE_BYTES) {
                                Toast.makeText(this, "Image is too large. Please select a smaller one.", Toast.LENGTH_LONG).show();
                                selectedImageBase64 = null;
                                imageViewCreatePostPreview.setVisibility(View.GONE);
                                selectedImageUri = null;
                            } else {
                                Log.d(TAG, "Image selected and converted. Size: " + selectedImageBase64.length());
                            }
                        } catch (IOException e) {
                            Log.e(TAG, "Error converting image to Base64", e);
                            Toast.makeText(this, "Error processing image.", Toast.LENGTH_SHORT).show();
                            selectedImageBase64 = null;
                        }
                    }
                });

        requestPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        openGallery();
                    } else {
                        Toast.makeText(this, "Storage permission is required to select an image.", Toast.LENGTH_LONG).show();
                    }
                });
    }

    private Bitmap scaleBitmap(Bitmap originalBitmap, int maxSize) {
        int width = originalBitmap.getWidth();
        int height = originalBitmap.getHeight();
        float bitmapRatio = (float) width / (float) height;
        if (bitmapRatio > 1) { // Landscape
            width = maxSize;
            height = (int) (width / bitmapRatio);
        } else { // Portrait or square
            height = maxSize;
            width = (int) (height * bitmapRatio);
        }
        return Bitmap.createScaledBitmap(originalBitmap, width, height, true);
    }

    private void checkStoragePermissionAndOpenGallery() {
        String permission = Manifest.permission.READ_EXTERNAL_STORAGE;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            permission = Manifest.permission.READ_MEDIA_IMAGES;
        }
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            openGallery();
        } else {
            requestPermissionLauncher.launch(permission);
        }
    }

    private void openGallery() {
        Intent galleryIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryIntent.setType("image/*");
        imagePickerLauncher.launch(galleryIntent);
    }

    private void setInProgress(boolean inProgress) {
        progressBarCreatePost.setVisibility(inProgress ? View.VISIBLE : View.GONE);
        buttonSubmitPost.setEnabled(!inProgress);
        buttonAddImage.setEnabled(!inProgress);
        editTextCreatePostContent.setEnabled(!inProgress);
    }

    private void submitPost() {
        String textContent = editTextCreatePostContent.getText().toString().trim();

        if (TextUtils.isEmpty(textContent) && selectedImageUri == null) {
            Toast.makeText(this, "Please write something or add an image.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentUser == null) {
            Toast.makeText(this, "User not authenticated.", Toast.LENGTH_SHORT).show();
            return;
        }

        setInProgress(true);

        // **MODIFIED FLOW**: Get user data from Firestore first
        db.collection("users").document(currentUser.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    String authorName;
                    String authorAvatarBase64 = null;

                    if (documentSnapshot.exists()) {
                        // User document found, get the accurate name and avatar
                        authorName = documentSnapshot.getString("username");
                        authorAvatarBase64 = documentSnapshot.getString("userAvatarUrl");
                        Log.d(TAG, "User data fetched from Firestore.");
                    } else {
                        // Fallback if user document is missing
                        authorName = currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "Anonymous";
                        Log.w(TAG, "User document not found. Using display name as fallback.");
                    }

                    // Proceed to create the post with the fetched user data
                    createPostDocument(textContent, authorName, authorAvatarBase64);
                })
                .addOnFailureListener(e -> {
                    // Fallback on failure to fetch user doc
                    Log.e(TAG, "Failed to fetch user document", e);
                    String authorName = currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "Anonymous";
                    createPostDocument(textContent, authorName, null);
                });
    }

    private void createPostDocument(String textContent, String authorName, @Nullable String authorAvatarBase64) {
        Map<String, Object> postData = new HashMap<>();
        postData.put("userId", currentUser.getUid());
        postData.put("authorName", authorName);
        postData.put("userAvatarUrl", authorAvatarBase64); // Can be null, which is fine
        postData.put("textContent", textContent);
        postData.put("imageUrl", selectedImageBase64); // The Base64 of the post's image (can be null)
        postData.put("timestamp", FieldValue.serverTimestamp());
        postData.put("likes", new ArrayList<String>()); // Initialize likes array

        db.collection("posts").add(postData)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Post created successfully with ID: " + documentReference.getId());
                    Toast.makeText(CreatePostActivity.this, "Post created successfully!", Toast.LENGTH_SHORT).show();
                    finish(); // No need to call setInProgress(false) since we are finishing
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error adding post to Firestore", e);
                    Toast.makeText(CreatePostActivity.this, "Error creating post: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    setInProgress(false); // Only call on failure
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
