package com.example.locallink;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
// import android.text.format.DateUtils; // Not used in this version, but was in original
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout; // Import FrameLayout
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

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.appbar.CollapsingToolbarLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class IssueDetailActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "IssueDetailActivity";

    private TextView textViewIssueDetailDescription, textViewIssueDetailReportedBy,
            textViewIssueDetailTimestamp, textViewIssueDetailStatus, textViewIssueDetailAddress;
    private Button buttonIssueDetailGetDirections;
    private ProgressBar progressBarIssueDetail;
    private Toolbar toolbarIssueDetail;
    private CollapsingToolbarLayout collapsingToolbarIssueDetail;
    private SupportMapFragment mapFragment;
    private GoogleMap gMap;
    private FrameLayout mapContainer; // Reference to the FrameLayout

    private FirebaseFirestore db;
    private String issueId;
    private GeoPoint issueLocationGeoPoint; // To store fetched location

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // EdgeToEdge.enable(this); // Keep or remove based on preference
        setContentView(R.layout.activity_issue_detail);

        toolbarIssueDetail = findViewById(R.id.toolbarIssueDetail);
        setSupportActionBar(toolbarIssueDetail);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        collapsingToolbarIssueDetail = findViewById(R.id.collapsingToolbarIssueDetail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_issue_detail), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            // v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        textViewIssueDetailDescription = findViewById(R.id.textViewIssueDetailDescription);
        textViewIssueDetailReportedBy = findViewById(R.id.textViewIssueDetailReportedBy);
        textViewIssueDetailTimestamp = findViewById(R.id.textViewIssueDetailTimestamp);
        textViewIssueDetailStatus = findViewById(R.id.textViewIssueDetailStatus);
        textViewIssueDetailAddress = findViewById(R.id.textViewIssueDetailAddress);
        buttonIssueDetailGetDirections = findViewById(R.id.buttonIssueDetailGetDirections);
        progressBarIssueDetail = findViewById(R.id.progressBarIssueDetail);
        mapContainer = findViewById(R.id.map_container_issue_detail); // Get reference to map container

        db = FirebaseFirestore.getInstance();
        issueId = getIntent().getStringExtra("ISSUE_ID");

        if (issueId == null || issueId.isEmpty()) {
            Toast.makeText(this, "Error: Issue ID missing.", Toast.LENGTH_LONG).show();
            Log.e(TAG, "Issue ID is null or empty.");
            finish();
            return;
        }

        // --- Map Setup ---
        mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map_container_issue_detail);

        if (mapFragment == null) {
            Log.d(TAG, "MapFragment not found, creating new instance.");
            mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.map_container_issue_detail, mapFragment)
                    .commit();
        } else {
            Log.d(TAG, "MapFragment found existing instance.");
        }
        // It's crucial for the SupportMapFragment to be fully added to the view hierarchy
        // before getMapAsync is guaranteed to work immediately.
        // Calling it here is standard.
        mapFragment.getMapAsync(this);


        loadIssueDetails(); // This will fetch data and then try to update map

        buttonIssueDetailGetDirections.setOnClickListener(v -> openDirections());
    }

    private void loadIssueDetails() {
        progressBarIssueDetail.setVisibility(View.VISIBLE);
        db.collection("issues").document(issueId)
                .get()
                .addOnCompleteListener(task -> {
                    progressBarIssueDetail.setVisibility(View.GONE);
                    if (task.isSuccessful()) {
                        DocumentSnapshot document = task.getResult();
                        if (document != null && document.exists()) {
                            String description = document.getString("description");
                            String reporterName = document.getString("reporterName");
                            Timestamp timestamp = document.getTimestamp("timestamp");
                            String status = document.getString("status");
                            issueLocationGeoPoint = document.getGeoPoint("location"); // <<<<<< KEY: Fetch GeoPoint
                            String address = document.getString("address");

                            collapsingToolbarIssueDetail.setTitle(description != null && description.length() > 30 ? description.substring(0, 30) + "..." : description);
                            textViewIssueDetailDescription.setText(description);
                            textViewIssueDetailReportedBy.setText(reporterName != null ? reporterName : "N/A");
                            textViewIssueDetailStatus.setText(status != null ? status.toUpperCase() : "N/A");

                            if (timestamp != null) {
                                SimpleDateFormat sdf = new SimpleDateFormat("MMMM dd, yyyy 'at' hh:mm a", Locale.getDefault());
                                textViewIssueDetailTimestamp.setText(sdf.format(timestamp.toDate()));
                            } else {
                                textViewIssueDetailTimestamp.setText("N/A");
                            }

                            if (address != null) {
                                textViewIssueDetailAddress.setText(address);
                            } else if (issueLocationGeoPoint != null) {
                                textViewIssueDetailAddress.setText(String.format(Locale.US, "Lat: %.5f, Lng: %.5f",
                                        issueLocationGeoPoint.getLatitude(), issueLocationGeoPoint.getLongitude()));
                            } else {
                                textViewIssueDetailAddress.setText("Location not specified");
                            }

                            // Check if map is ready and location is available
                            if (issueLocationGeoPoint != null) {
                                mapContainer.setVisibility(View.VISIBLE); // Ensure map container is visible
                                if (gMap != null) {
                                    Log.d(TAG, "Location loaded, map is ready. Updating map.");
                                    updateMapLocation();
                                } else {
                                    Log.d(TAG, "Location loaded, but map is not ready yet. Will update in onMapReady.");
                                }
                            } else {
                                Log.w(TAG, "Issue location (GeoPoint) is null after loading details.");
                                mapContainer.setVisibility(View.GONE); // Hide map container if no location
                            }

                        } else {
                            Log.d(TAG, "No such document with ID: " + issueId);
                            Toast.makeText(IssueDetailActivity.this, "Issue not found.", Toast.LENGTH_SHORT).show();
                            mapContainer.setVisibility(View.GONE);
                        }
                    } else {
                        Log.e(TAG, "get failed with ", task.getException());
                        Toast.makeText(IssueDetailActivity.this, "Error loading issue details.", Toast.LENGTH_SHORT).show();
                        mapContainer.setVisibility(View.GONE);
                    }
                });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        gMap = googleMap;
        Log.d(TAG, "Map is ready (onMapReady called).");

        // Configure for mini-map look
        gMap.getUiSettings().setScrollGesturesEnabled(false);
        gMap.getUiSettings().setZoomGesturesEnabled(false);
        gMap.getUiSettings().setRotateGesturesEnabled(false);
        gMap.getUiSettings().setTiltGesturesEnabled(false);
        gMap.getUiSettings().setMapToolbarEnabled(false);
        gMap.getUiSettings().setZoomControlsEnabled(false);


        // If location data was already loaded before map was ready, update map now
        if (issueLocationGeoPoint != null) {
            Log.d(TAG, "Map is ready, location was already loaded. Updating map.");
            updateMapLocation();
        } else {
            Log.d(TAG, "Map is ready, but location not yet loaded. Will update when loadIssueDetails completes.");
            // mapContainer.setVisibility(View.GONE); // Or show a placeholder
        }
    }

    private void updateMapLocation() {
        if (gMap == null) {
            Log.w(TAG, "updateMapLocation called but gMap is null.");
            return;
        }
        if (issueLocationGeoPoint == null) {
            Log.w(TAG, "updateMapLocation called but issueLocationGeoPoint is null.");
            mapContainer.setVisibility(View.GONE); // Hide if no location
            return;
        }

        mapContainer.setVisibility(View.VISIBLE); // Make sure it's visible if we have a location
        LatLng issueLatLng = new LatLng(issueLocationGeoPoint.getLatitude(), issueLocationGeoPoint.getLongitude());
        gMap.clear();
        gMap.addMarker(new MarkerOptions().position(issueLatLng).title("Issue Location"));
        gMap.moveCamera(CameraUpdateFactory.newLatLngZoom(issueLatLng, 15f));
        Log.d(TAG, "Map updated with issue location: " + issueLatLng.toString());
    }

    private void openDirections() {
        if (issueLocationGeoPoint != null) {
            String uri = String.format(Locale.ENGLISH, "google.navigation:q=%f,%f",
                    issueLocationGeoPoint.getLatitude(), issueLocationGeoPoint.getLongitude());
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            mapIntent.setPackage("com.google.android.apps.maps");

            if (mapIntent.resolveActivity(getPackageManager()) != null) {
                startActivity(mapIntent);
            } else {
                String geoUri = String.format(Locale.ENGLISH, "geo:%f,%f",
                        issueLocationGeoPoint.getLatitude(), issueLocationGeoPoint.getLongitude());
                Intent generalMapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(geoUri));
                if (generalMapIntent.resolveActivity(getPackageManager()) != null) {
                    startActivity(generalMapIntent);
                } else {
                    Toast.makeText(this, "No map application found to handle directions.", Toast.LENGTH_LONG).show();
                }
            }
        } else {
            Toast.makeText(this, "Location not available for this issue.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
