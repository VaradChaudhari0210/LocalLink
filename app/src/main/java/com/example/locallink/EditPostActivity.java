package com.example.locallink;

import android.Manifest;
import android.app.Activity;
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

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class EditPostActivity extends AppCompatActivity {

    private static final String TAG = "EditPostActivity";

    private TextInputEditText editTextEditPostContent;
    private ImageView imageViewEditPostImagePreview;
    private Button buttonChangePostImage, buttonSaveChanges;
    private ProgressBar progressBarEditPost;
    private Toolbar toolbarEditPost;

    private FirebaseFirestore db;
    private FirebaseStorage storage;
    private FirebaseUser currentUser;

    private String postId;
    private String existingImageUrl;
    private Uri newImageUri; // Uri of the newly selected image

    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private ActivityResultLauncher<String> requestPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_post);

        toolbarEditPost = findViewById(R.id.toolbarEditPost);
        setSupportActionBar(toolbarEditPost);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbarEditPost.setNavigationOnClickListener(v -> onBackPressed());

        editTextEditPostContent = findViewById(R.id.editTextEditPostContent);
        imageViewEditPostImagePreview = findViewById(R.id.imageViewEditPostImagePreview);
        buttonChangePostImage = findViewById(R.id.buttonChangePostImage);
        buttonSaveChanges = findViewById(R.id.buttonSaveChanges);
        progressBarEditPost = findViewById(R.id.progressBarEditPost);

        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "User not logged in. Please log in to edit posts.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        postId = getIntent().getStringExtra("POST_ID");
        String initialTextContent = getIntent().getStringExtra("POST_TEXT_CONTENT");
        existingImageUrl = getIntent().getStringExtra("POST_IMAGE_URL");

        if (postId == null || postId.isEmpty()) {
            Toast.makeText(this, "Error: Post ID missing.", Toast.LENGTH_LONG).show();
            Log.e(TAG, "Post ID is null or empty. Cannot edit post.");
            finish();
            return;
        }

        editTextEditPostContent.setText(initialTextContent);
        if (existingImageUrl != null && !existingImageUrl.isEmpty()) {
            imageViewEditPostImagePreview.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(existingImageUrl)
                    .placeholder(R.drawable.ic_image_placeholder_24)
                    .error(R.drawable.ic_broken_image_24)
                    .into(imageViewEditPostImagePreview);
        } else {
            imageViewEditPostImagePreview.setVisibility(View.GONE);
        }

        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        newImageUri = result.getData().getData();
                        imageViewEditPostImagePreview.setVisibility(View.VISIBLE);
                        Glide.with(this).load(newImageUri).into(imageViewEditPostImagePreview);
                        // When a new image is selected, we nullify existingImageUrl to indicate it's been replaced
                        // existingImageUrl = null; // No, we might need existingImageUrl to delete the old one
                    }
                });

        requestPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        openGallery();
                    } else {
                        Toast.makeText(this, "Storage permission denied.", Toast.LENGTH_LONG).show();
                    }
                });

        buttonChangePostImage.setOnClickListener(v -> checkStoragePermissionAndOpenGallery());
        buttonSaveChanges.setOnClickListener(v -> confirmAndSaveChanges());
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
        imagePickerLauncher.launch(galleryIntent);
    }

    private void confirmAndSaveChanges() {
        String updatedTextContent = editTextEditPostContent.getText().toString().trim();
        if (TextUtils.isEmpty(updatedTextContent)) {
            editTextEditPostContent.setError("Content cannot be empty");
            return;
        }
        progressBarEditPost.setVisibility(View.VISIBLE);
        buttonSaveChanges.setEnabled(false);

        if (newImageUri != null) {
            uploadNewImageAndThenUpdatePost(updatedTextContent, newImageUri);
        } else {
            // No new image selected, just update text content with existing image URL
            updatePostDocument(updatedTextContent, existingImageUrl);
        }
    }

    private void uploadNewImageAndThenUpdatePost(final String textContent, Uri imageFileUri) {
        // If there was an old image, delete it from Firebase Storage
        if (existingImageUrl != null && !existingImageUrl.isEmpty()) {
            StorageReference oldImageRef = storage.getReferenceFromUrl(existingImageUrl);
            oldImageRef.delete().addOnSuccessListener(aVoid ->
                    Log.d(TAG, "Old post image deleted successfully.")
            ).addOnFailureListener(e ->
                    Log.e(TAG, "Failed to delete old post image.", e)
            );
        }

        // Upload the new image
        StorageReference storageRef = storage.getReference();
        final String imageFileName = UUID.randomUUID().toString() + ".jpg";
        StorageReference newImageRef = storageRef.child("post_images/" + imageFileName);

        try {
            Bitmap bitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), imageFileUri);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos); // Quality can be adjusted
            byte[] data = baos.toByteArray();

            UploadTask uploadTask = newImageRef.putBytes(data);
            uploadTask.addOnSuccessListener(taskSnapshot -> newImageRef.getDownloadUrl()
                    .addOnSuccessListener(downloadUri -> {
                        updatePostDocument(textContent, downloadUri.toString());
                    }).addOnFailureListener(e -> {
                        Log.e(TAG, "Failed to get new image download URL", e);
                        handleUpdateFailure(e.getMessage());
                    })).addOnFailureListener(e -> {
                Log.e(TAG, "New image upload failed", e);
                handleUpdateFailure(e.getMessage());
            });
        } catch (IOException e) {
            Log.e(TAG, "Error compressing new image", e);
            handleUpdateFailure("Error processing image.");
        }
    }

    private void updatePostDocument(String textContent, @Nullable String finalImageUrl) {
        Map<String, Object> updatedPostData = new HashMap<>();
        updatedPostData.put("textContent", textContent);
        updatedPostData.put("imageUrl", finalImageUrl); // Can be null if no image or image removed
        updatedPostData.put("timestamp", FieldValue.serverTimestamp()); // Update timestamp on edit

        db.collection("posts").document(postId)
                .update(updatedPostData)
                .addOnSuccessListener(aVoid -> {
                    progressBarEditPost.setVisibility(View.GONE);
                    buttonSaveChanges.setEnabled(true);
                    Toast.makeText(EditPostActivity.this, "Post updated successfully!", Toast.LENGTH_SHORT).show();
                    Intent resultIntent = new Intent();
                    // You can put extras if the calling activity needs specific data back
                    setResult(Activity.RESULT_OK, resultIntent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating post " + postId, e);
                    handleUpdateFailure("Error updating post: " + e.getMessage());
                });
    }

    private void handleUpdateFailure(String message) {
        progressBarEditPost.setVisibility(View.GONE);
        buttonSaveChanges.setEnabled(true);
        Toast.makeText(EditPostActivity.this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed(); // Or finish();
        return true;
    }
}
