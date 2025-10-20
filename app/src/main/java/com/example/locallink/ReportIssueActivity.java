package com.example.locallink;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.util.HashMap;
import java.util.Map;

public class ReportIssueActivity extends AppCompatActivity implements OnMapReadyCallback, GoogleMap.OnMarkerDragListener {

    private static final String TAG = "ReportIssueActivity";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final float DEFAULT_ZOOM = 15f;

    private GoogleMap mMap;
    private SupportMapFragment mapFragment;
    private FusedLocationProviderClient fusedLocationClient;

    private Marker issueMarker;
    private LatLng selectedLocation;

    private TextInputEditText editTextIssueDescription;
    private MaterialButton buttonSubmitIssue;
    private ProgressBar progressBarReportIssue;

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_report_issue);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_report_issue), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        editTextIssueDescription = findViewById(R.id.editTextIssueDescription);
        buttonSubmitIssue = findViewById(R.id.buttonSubmitIssue);
        progressBarReportIssue = findViewById(R.id.progressBarReportIssue);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Initialize map
        mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map_container_report_issue);
        if (mapFragment == null) {
            mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.map_container_report_issue, mapFragment)
                    .commit();
        }
        mapFragment.getMapAsync(this);

        buttonSubmitIssue.setOnClickListener(v -> submitIssue());
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.setOnMarkerDragListener(this); // Set the drag listener
        mMap.getUiSettings().setZoomControlsEnabled(true);

        // Check for location permission and get current location
        enableMyLocationAndSetInitialMarker();
    }

    private void enableMyLocationAndSetInitialMarker() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(this, location -> {
                        if (location != null) {
                            LatLng currentLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                            updateMapLocation(currentLatLng, "Drag this marker to the issue location");
                        } else {
                            Log.d(TAG, "Current location is null. Using default.");
                            // Use a default location if current location is not available
                            LatLng defaultLocation = new LatLng(37.422, -122.084); // Googleplex
                            updateMapLocation(defaultLocation, "Drag this marker to the issue location");
                            Toast.makeText(this, "Could not get current location. Set a default location.", Toast.LENGTH_LONG).show();
                        }
                    });
        } else {
            // Permission to access the location is missing. Request it.
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    private void updateMapLocation(LatLng latLng, String markerTitle) {
        selectedLocation = latLng; // Update the selected location
        if (issueMarker == null) {
            MarkerOptions markerOptions = new MarkerOptions()
                    .position(latLng)
                    .title(markerTitle)
                    .draggable(true); // Make the marker draggable
            issueMarker = mMap.addMarker(markerOptions);
        } else {
            issueMarker.setPosition(latLng);
        }
        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, DEFAULT_ZOOM));
    }


    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission was granted.
                enableMyLocationAndSetInitialMarker();
            } else {
                // Permission denied.
                Toast.makeText(this, "Location permission denied. Cannot get current location.", Toast.LENGTH_LONG).show();
                // Use a default location if permission is denied
                LatLng defaultLocation = new LatLng(37.422, -122.084); // Googleplex
                updateMapLocation(defaultLocation, "Drag this marker to the issue location");
            }
        }
    }

    // --- GoogleMap.OnMarkerDragListener Callbacks ---
    @Override
    public void onMarkerDragStart(@NonNull Marker marker) {
        Log.d(TAG, "Marker drag start");
    }

    @Override
    public void onMarkerDrag(@NonNull Marker marker) {
        // Log.d(TAG, "Marker dragging at: " + marker.getPosition().latitude + ", " + marker.getPosition().longitude);
    }

    @Override
    public void onMarkerDragEnd(@NonNull Marker marker) {
        selectedLocation = marker.getPosition(); // Update selected location when dragging ends
        Log.d(TAG, "Marker drag end at: " + selectedLocation.latitude + ", " + selectedLocation.longitude);
        Toast.makeText(this, "Location selected: " + String.format("%.5f, %.5f", selectedLocation.latitude, selectedLocation.longitude), Toast.LENGTH_SHORT).show();
    }
    // --- End GoogleMap.OnMarkerDragListener ---


    private void submitIssue() {
        String description = editTextIssueDescription.getText().toString().trim();
        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "You must be logged in to report an issue.", Toast.LENGTH_LONG).show();
            // Optionally, redirect to LoginActivity
            return;
        }

        if (TextUtils.isEmpty(description)) {
            editTextIssueDescription.setError("Description cannot be empty");
            editTextIssueDescription.requestFocus();
            return;
        }

        if (selectedLocation == null) {
            Toast.makeText(this, "Please select a location on the map.", Toast.LENGTH_LONG).show();
            return;
        }

        progressBarReportIssue.setVisibility(View.VISIBLE);
        buttonSubmitIssue.setEnabled(false);

        GeoPoint issueGeoPoint = new GeoPoint(selectedLocation.latitude, selectedLocation.longitude);

        Map<String, Object> issueData = new HashMap<>();
        issueData.put("userId", currentUser.getUid());
        issueData.put("reporterName", currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "Anonymous"); // Or get name from User profile
        issueData.put("description", description);
        issueData.put("location", issueGeoPoint);
        issueData.put("timestamp", Timestamp.now()); // Server timestamp is also an option via @ServerTimestamp in a model class
        issueData.put("status", "reported"); // Initial status

        db.collection("issues")
                .add(issueData)
                .addOnSuccessListener(documentReference -> {
                    progressBarReportIssue.setVisibility(View.GONE);
                    buttonSubmitIssue.setEnabled(true);
                    Toast.makeText(ReportIssueActivity.this, "Issue reported successfully!", Toast.LENGTH_SHORT).show();
                    Log.d(TAG, "DocumentSnapshot written with ID: " + documentReference.getId());
                    finish(); // Close the activity after successful submission
                })
                .addOnFailureListener(e -> {
                    progressBarReportIssue.setVisibility(View.GONE);
                    buttonSubmitIssue.setEnabled(true);
                    Toast.makeText(ReportIssueActivity.this, "Error reporting issue: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    Log.w(TAG, "Error adding document", e);
                });
    }
}
