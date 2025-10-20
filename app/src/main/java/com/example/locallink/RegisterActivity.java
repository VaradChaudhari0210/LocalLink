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
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
// FirebaseStorage is no longer needed
// import com.google.firebase.storage.FirebaseStorage;
// import com.google.firebase.storage.StorageReference;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Objects;

import de.hdodenhof.circleimageview.CircleImageView;

public class RegisterActivity extends AppCompatActivity {

    private static final String TAG = "RegisterActivity";

    private TextInputEditText editTextName, editTextEmail, editTextPassword;
    private Button buttonRegister;
    private ProgressBar progressBar;
    private TextView textViewLoginLink;
    private CircleImageView imageViewAvatar;
    private FloatingActionButton fabAddImage;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    // FirebaseStorage is no longer needed
    // private FirebaseStorage storage;

    private Uri imageUri; // This will still hold the Uri from the image picker
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private ActivityResultLauncher<String> requestPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        // storage = FirebaseStorage.getInstance(); // No longer needed

        // Initialize Views
        editTextName = findViewById(R.id.editTextRegisterName);
        editTextEmail = findViewById(R.id.editTextRegisterEmail);
        editTextPassword = findViewById(R.id.editTextRegisterPassword);
        buttonRegister = findViewById(R.id.buttonRegister);
        progressBar = findViewById(R.id.progressBarRegister);
        textViewLoginLink = findViewById(R.id.textViewLoginLink);
        imageViewAvatar = findViewById(R.id.imageViewRegisterAvatar);
        fabAddImage = findViewById(R.id.fabAddProfileImage);

        initializeLaunchers();

        // Set Click Listeners
        buttonRegister.setOnClickListener(v -> registerUser());
        fabAddImage.setOnClickListener(v -> checkStoragePermissionAndOpenGallery());
        textViewLoginLink.setOnClickListener(v -> {
            startActivity(new Intent(RegisterActivity.this, LoginActivity.class));
            finish();
        });
    }

    private void initializeLaunchers() {
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        imageUri = result.getData().getData();
                        Glide.with(this).load(imageUri).into(imageViewAvatar);
                    }
                });

        requestPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        openGallery();
                    } else {
                        Toast.makeText(this, "Storage permission is required to select a profile picture.", Toast.LENGTH_LONG).show();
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
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        imagePickerLauncher.launch(intent);
    }

    private void setInProgress(boolean inProgress) {
        progressBar.setVisibility(inProgress ? View.VISIBLE : View.GONE);
        buttonRegister.setEnabled(!inProgress);
        editTextName.setEnabled(!inProgress);
        editTextEmail.setEnabled(!inProgress);
        editTextPassword.setEnabled(!inProgress);
        fabAddImage.setEnabled(!inProgress);
    }

    private void registerUser() {
        String name = Objects.requireNonNull(editTextName.getText()).toString().trim();
        String email = Objects.requireNonNull(editTextEmail.getText()).toString().trim();
        String password = Objects.requireNonNull(editTextPassword.getText()).toString().trim();

        if (TextUtils.isEmpty(name)) {
            editTextName.setError("Name is required.");
            return;
        }
        if (TextUtils.isEmpty(email)) {
            editTextEmail.setError("Email is required.");
            return;
        }
        if (TextUtils.isEmpty(password) || password.length() < 6) {
            editTextPassword.setError("Password is required (min 6 characters).");
            return;
        }

        setInProgress(true);

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();
                        if (firebaseUser != null) {
                            String imageBase64 = null;
                            if (imageUri != null) {
                                // If an image was selected, convert it to a Base64 string
                                try {
                                    imageBase64 = convertImageUriToBase64(imageUri);
                                } catch (IOException e) {
                                    Log.e(TAG, "Failed to convert image to Base64", e);
                                    Toast.makeText(this, "Failed to process image.", Toast.LENGTH_SHORT).show();
                                    // Proceed without the image
                                }
                            }
                            // Save user info to Firestore and update Auth profile
                            updateProfileAndFirestore(firebaseUser, name, email, imageBase64);
                        }
                    } else {
                        Toast.makeText(RegisterActivity.this, "Authentication failed: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                        setInProgress(false);
                    }
                });
    }

    /**
     * Converts an image Uri to a compressed Base64 string.
     * @param imageUri The Uri of the image to convert.
     * @return A Base64 encoded string of the compressed image.
     * @throws IOException If the image cannot be read.
     */
    private String convertImageUriToBase64(Uri imageUri) throws IOException {
        Bitmap bitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), imageUri);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        // Compress the image to reduce its size. Adjust quality as needed.
        // 75 is a good balance between quality and size.
        bitmap.compress(Bitmap.CompressFormat.JPEG, 75, byteArrayOutputStream);
        byte[] byteArray = byteArrayOutputStream.toByteArray();
        return Base64.encodeToString(byteArray, Base64.DEFAULT);
    }

    private void updateProfileAndFirestore(FirebaseUser firebaseUser, String name, String email, @Nullable String imageBase64) {
        // Firebase Auth does not support Base64 for profile pictures, so we don't update the Auth photoUri.
        // We only set the display name. The profile picture will be loaded from Firestore.
        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build();

        firebaseUser.updateProfile(profileUpdates).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                Log.w(TAG, "Updating Firebase Auth display name failed.", task.getException());
            }
        });

        // Create user document in Firestore with the Base64 string
        User user = new User(name, email, imageBase64);

        db.collection("users").document(firebaseUser.getUid()).set(user)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "User document created in Firestore.");
                    Toast.makeText(RegisterActivity.this, "Registration successful.", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(RegisterActivity.this, MainActivity.class));
                    finishAffinity(); // Finishes this activity and all parents
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error creating user document", e);
                    setInProgress(false);
                    Toast.makeText(RegisterActivity.this, "Registration failed: Could not save user data.", Toast.LENGTH_LONG).show();
                });
    }
}
