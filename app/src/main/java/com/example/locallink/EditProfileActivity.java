package com.example.locallink;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
// Firebase Storage is no longer needed for this activity
// import com.google.firebase.storage.FirebaseStorage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import de.hdodenhof.circleimageview.CircleImageView;

public class EditProfileActivity extends AppCompatActivity {

    private static final String TAG = "EditProfileActivity";

    private CircleImageView imageViewEditProfileAvatar;
    private FloatingActionButton fabChangeProfileImage;
    private TextInputEditText editTextEditProfileName;
    private Button buttonSaveProfileChanges;
    private ProgressBar progressBarEditProfile;
    private Toolbar toolbarEditProfile;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    // private FirebaseStorage storage; // No longer needed

    private Uri imageUri; // Uri of the newly selected image from gallery
    private String currentImageBase64; // To store the existing Base64 image
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private ActivityResultLauncher<String> requestPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        // --- View & Firebase Initialization ---
        toolbarEditProfile = findViewById(R.id.toolbarEditProfile);
        imageViewEditProfileAvatar = findViewById(R.id.imageViewEditProfileAvatar);
        fabChangeProfileImage = findViewById(R.id.fabChangeProfileImage);
        editTextEditProfileName = findViewById(R.id.editTextEditProfileName);
        buttonSaveProfileChanges = findViewById(R.id.buttonSaveProfileChanges);
        progressBarEditProfile = findViewById(R.id.progressBarEditProfile);

        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();
        // storage = FirebaseStorage.getInstance(); // No longer needed
        db = FirebaseFirestore.getInstance(); // Initialize Firestore

        setupToolbar();

        if (currentUser == null) {
            Toast.makeText(this, "No user logged in. Please log in again.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        loadCurrentUserProfile();
        initializeLaunchers();

        // --- Listeners ---
        fabChangeProfileImage.setOnClickListener(v -> checkStoragePermissionAndOpenGallery());
        buttonSaveProfileChanges.setOnClickListener(v -> saveProfileChanges());
    }

    private void setupToolbar() {
        setSupportActionBar(toolbarEditProfile);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Edit Profile");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbarEditProfile.setNavigationOnClickListener(v -> onBackPressed());
    }

    private void initializeLaunchers() {
        // For picking an image from the gallery
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        imageUri = result.getData().getData();
                        Glide.with(this).load(imageUri).into(imageViewEditProfileAvatar);
                    }
                });

        // For requesting storage permission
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

    private void loadCurrentUserProfile() {
        if (currentUser == null) return;

        editTextEditProfileName.setText(currentUser.getDisplayName());

        // Fetch user data from Firestore to get the Base64 profile picture
        db.collection("users").document(currentUser.getUid()).get().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null) {
                DocumentSnapshot document = task.getResult();
                if (document.exists()) {
                    currentImageBase64 = document.getString("userAvatarUrl");
                    if (currentImageBase64 != null && !currentImageBase64.isEmpty()) {
                        try {
                            byte[] imageBytes = Base64.decode(currentImageBase64, Base64.DEFAULT);
                            Glide.with(this).asBitmap().load(imageBytes).into(imageViewEditProfileAvatar);
                        } catch (Exception e) {
                            Log.e(TAG, "Failed to decode Base64 image on load", e);
                            imageViewEditProfileAvatar.setImageResource(R.drawable.ic_person_24);
                        }
                    }
                }
            } else {
                Log.e(TAG, "Failed to load user data from Firestore", task.getException());
            }
        });
    }


    private void checkStoragePermissionAndOpenGallery() {
        String permission = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;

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

    private void setSavingState(boolean isSaving) {
        progressBarEditProfile.setVisibility(isSaving ? View.VISIBLE : View.GONE);
        buttonSaveProfileChanges.setEnabled(!isSaving);
        editTextEditProfileName.setEnabled(!isSaving);
        fabChangeProfileImage.setEnabled(!isSaving);
    }

    private void saveProfileChanges() {
        final String newName = Objects.requireNonNull(editTextEditProfileName.getText()).toString().trim();
        final boolean isNameChanged = !newName.equals(currentUser.getDisplayName());
        final boolean isImageChanged = (imageUri != null);

        if (TextUtils.isEmpty(newName)) {
            editTextEditProfileName.setError("Name cannot be empty");
            return;
        }

        if (!isNameChanged && !isImageChanged) {
            Toast.makeText(this, "No changes to save.", Toast.LENGTH_SHORT).show();
            return;
        }

        setSavingState(true);

        String newImageBase64 = null;
        if (isImageChanged) {
            try {
                newImageBase64 = convertImageUriToBase64(imageUri);
            } catch (IOException e) {
                Log.e(TAG, "Failed to convert image to Base64", e);
                Toast.makeText(this, "Failed to process new image.", Toast.LENGTH_SHORT).show();
                setSavingState(false);
                return;
            }
        }

        updateProfile(newName, newImageBase64);
    }

    private String convertImageUriToBase64(Uri imageUri) throws IOException {
        Bitmap bitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), imageUri);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
        byte[] byteArray = byteArrayOutputStream.toByteArray();
        return Base64.encodeToString(byteArray, Base64.DEFAULT);
    }

    private void updateProfile(String newName, @Nullable String newImageBase64) {
        // Step 1: Update Firebase Auth (only Display Name)
        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(newName)
                .build();

        currentUser.updateProfile(profileUpdates)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.d(TAG, "Firebase Auth display name updated.");
                        // Step 2: Update Firestore Document
                        updateUserDocumentInFirestore(newName, newImageBase64);
                    } else {
                        Log.e(TAG, "Failed to update Firebase Auth profile.", task.getException());
                        Toast.makeText(EditProfileActivity.this, "Error updating profile. Please try again.", Toast.LENGTH_LONG).show();
                        setSavingState(false);
                    }
                });
    }

    private void updateUserDocumentInFirestore(String newName, @Nullable String newImageBase64) {
        DocumentReference userRef = db.collection("users").document(currentUser.getUid());
        Map<String, Object> updates = new HashMap<>();
        updates.put("username", newName);

        // Only add the avatar URL to the update map if a new image was provided
        if (newImageBase64 != null) {
            updates.put("userAvatarUrl", newImageBase64);
        }

        userRef.update(updates)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Firestore user document updated successfully.");
                    Toast.makeText(EditProfileActivity.this, "Profile updated successfully!", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK); // To notify ProfileFragment if needed
                    finish();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to update Firestore user document: ", e);
                    Toast.makeText(EditProfileActivity.this, "Profile partially updated. Please try again.", Toast.LENGTH_LONG).show();
                    setSavingState(false);
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
