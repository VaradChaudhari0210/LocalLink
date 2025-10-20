package com.example.locallink;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout; // Import FrameLayout if you need to hide/show it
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

public class EventDetailActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "EventDetailActivity";

    private TextView textViewEventDetailTitle, textViewEventDetailDateTime,
            textViewEventDetailDescription, textViewEventDetailAddress, textViewEventDetailCreatedBy;
    private Button buttonEventDetailGetDirections;
    private ProgressBar progressBarEventDetail;
    private Toolbar toolbarEventDetail;
    private CollapsingToolbarLayout collapsingToolbarEventDetail;
    private SupportMapFragment mapFragment;
    private GoogleMap gMap;
    private FrameLayout mapContainer; // Reference to the FrameLayout

    private FirebaseFirestore db;
    private String eventId;
    private GeoPoint eventLocationGeoPoint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // EdgeToEdge.enable(this); // You can keep or remove this based on your preference
        setContentView(R.layout.activity_event_detail);

        toolbarEventDetail = findViewById(R.id.toolbarEventDetail);
        setSupportActionBar(toolbarEventDetail);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        collapsingToolbarEventDetail = findViewById(R.id.collapsingToolbarEventDetail);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_event_detail), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            // v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        textViewEventDetailTitle = findViewById(R.id.textViewEventDetailTitle);
        textViewEventDetailDateTime = findViewById(R.id.textViewEventDetailDateTime);
        textViewEventDetailDescription = findViewById(R.id.textViewEventDetailDescription);
        textViewEventDetailAddress = findViewById(R.id.textViewEventDetailAddress);
        textViewEventDetailCreatedBy = findViewById(R.id.textViewEventDetailCreatedBy);
        buttonEventDetailGetDirections = findViewById(R.id.buttonEventDetailGetDirections);
        progressBarEventDetail = findViewById(R.id.progressBarEventDetail);
        mapContainer = findViewById(R.id.map_container_event_detail); // Get reference to the container

        db = FirebaseFirestore.getInstance();
        eventId = getIntent().getStringExtra("EVENT_ID");

        if (eventId == null || eventId.isEmpty()) {
            Toast.makeText(this, "Error: Event ID missing.", Toast.LENGTH_LONG).show();
            Log.e(TAG, "Event ID is null or empty.");
            finish();
            return;
        }

        // --- Map Setup ---
        mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map_container_event_detail); // Check if already added

        if (mapFragment == null) {
            Log.d(TAG, "MapFragment not found, creating new instance.");
            mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.map_container_event_detail, mapFragment) // Add it to your FrameLayout
                    .commit();
        } else {
            Log.d(TAG, "MapFragment found existing instance.");
        }
        // Ensure getMapAsync is called. It's safe to call multiple times,
        // but it will only deliver the callback once the map is ready.
        mapFragment.getMapAsync(this);


        loadEventDetails(); // This will fetch data and then try to update the map

        buttonEventDetailGetDirections.setOnClickListener(v -> openDirections());
    }

    private void loadEventDetails() {
        progressBarEventDetail.setVisibility(View.VISIBLE);
        db.collection("events").document(eventId)
                .get()
                .addOnCompleteListener(task -> {
                    progressBarEventDetail.setVisibility(View.GONE);
                    if (task.isSuccessful()) {
                        DocumentSnapshot document = task.getResult();
                        if (document != null && document.exists()) {
                            // ... (parsing other event data) ...
                            String title = document.getString("title");
                            String description = document.getString("description");
                            Timestamp eventTimestamp = document.getTimestamp("eventTimestamp");
                            eventLocationGeoPoint = document.getGeoPoint("location"); // <<<<<< KEY: Fetch the GeoPoint
                            String address = document.getString("address");
                            String userId = document.getString("userId");

                            collapsingToolbarEventDetail.setTitle(title);
                            textViewEventDetailTitle.setText(title);
                            textViewEventDetailDescription.setText(description);
                            textViewEventDetailAddress.setText(address != null ? address : "Location not specified");

                            if (eventTimestamp != null) {
                                SimpleDateFormat sdf = new SimpleDateFormat("MMMM dd, yyyy 'at' hh:mm a", Locale.getDefault());
                                textViewEventDetailDateTime.setText(sdf.format(eventTimestamp.toDate()));
                            } else {
                                textViewEventDetailDateTime.setText("Date & Time TBD");
                            }
                            textViewEventDetailCreatedBy.setText(userId != null ? "User ID: " + userId : "Community");

                            // Check if map is ready and location is available
                            if (eventLocationGeoPoint != null) {
                                mapContainer.setVisibility(View.VISIBLE); // Ensure map container is visible
                                if (gMap != null) {
                                    Log.d(TAG, "Location loaded, map is ready. Updating map.");
                                    updateMapLocation();
                                } else {
                                    Log.d(TAG, "Location loaded, but map is not ready yet. Will update in onMapReady.");
                                }
                            } else {
                                Log.w(TAG, "Event location (GeoPoint) is null after loading details.");
                                mapContainer.setVisibility(View.GONE); // Hide map container if no location
                            }

                        } else {
                            Log.d(TAG, "No such event document");
                            Toast.makeText(EventDetailActivity.this, "Event not found.", Toast.LENGTH_SHORT).show();
                            mapContainer.setVisibility(View.GONE);
                        }
                    } else {
                        Log.e(TAG, "get failed with ", task.getException());
                        Toast.makeText(EventDetailActivity.this, "Error loading event details.", Toast.LENGTH_SHORT).show();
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
        if (eventLocationGeoPoint != null) {
            Log.d(TAG, "Map is ready, location was already loaded. Updating map.");
            updateMapLocation();
        } else {
            Log.d(TAG, "Map is ready, but location not yet loaded. Will update when loadEventDetails completes.");
            // Optionally, show a default state or hide map container until location is known
            // mapContainer.setVisibility(View.GONE); // Or show a placeholder
        }
    }

    private void updateMapLocation() {
        if (gMap == null) {
            Log.w(TAG, "updateMapLocation called but gMap is null.");
            return;
        }
        if (eventLocationGeoPoint == null) {
            Log.w(TAG, "updateMapLocation called but eventLocationGeoPoint is null.");
            mapContainer.setVisibility(View.GONE); // Hide if no location
            return;
        }

        mapContainer.setVisibility(View.VISIBLE); // Make sure it's visible if we have a location
        LatLng eventLatLng = new LatLng(eventLocationGeoPoint.getLatitude(), eventLocationGeoPoint.getLongitude());
        gMap.clear();
        gMap.addMarker(new MarkerOptions().position(eventLatLng).title("Event Location"));
        gMap.moveCamera(CameraUpdateFactory.newLatLngZoom(eventLatLng, 15f)); // Adjust zoom as needed
        Log.d(TAG, "Map updated with location: " + eventLatLng.toString());
    }

    // ... (openDirections and onSupportNavigateUp remain the same) ...
    private void openDirections() {
        if (eventLocationGeoPoint != null) {
            String uri = String.format(Locale.ENGLISH, "google.navigation:q=%f,%f",
                    eventLocationGeoPoint.getLatitude(), eventLocationGeoPoint.getLongitude());
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            mapIntent.setPackage("com.google.android.apps.maps");

            if (mapIntent.resolveActivity(getPackageManager()) != null) {
                startActivity(mapIntent);
            } else {
                String geoUri = String.format(Locale.ENGLISH, "geo:%f,%f",
                        eventLocationGeoPoint.getLatitude(), eventLocationGeoPoint.getLongitude());
                Intent generalMapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(geoUri));
                if (generalMapIntent.resolveActivity(getPackageManager()) != null) {
                    startActivity(generalMapIntent);
                } else {
                    Toast.makeText(this, "No map application found.", Toast.LENGTH_LONG).show();
                }
            }
        } else {
            Toast.makeText(this, "Location not available for this event.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
