package com.example.locallink;

import android.Manifest;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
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
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class EditEventActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "EditEventActivity";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final float DEFAULT_ZOOM = 15f;

    private GoogleMap mMap;
    private SupportMapFragment mapFragment;
    private FusedLocationProviderClient fusedLocationClient;
    private Marker eventLocationMarker;
    private LatLng selectedLatLng; // Will hold the potentially modified LatLng
    private String selectedAddressString; // Will hold the potentially modified address

    private TextInputEditText editTextEventTitle, editTextEventDescription, editTextEventDate, editTextEventTime;
    private TextView textViewSelectedLocationAddress;
    private MaterialButton buttonSaveChangesEvent;
    private ProgressBar progressBarEditEvent;
    private Toolbar toolbar;

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;
    private Calendar eventCalendar;
    private String eventId;
    private Event currentEvent; // To store the loaded event data

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // EdgeToEdge.enable(this); // Optional, keep if you like the effect
        setContentView(R.layout.activity_edit_event);

        toolbar = findViewById(R.id.toolbarEditEvent);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        // Optional: Handle window insets if not using EdgeToEdge or if needed specifically
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_edit_event), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        editTextEventTitle = findViewById(R.id.editTextEditEventTitle);
        editTextEventDescription = findViewById(R.id.editTextEditEventDescription);
        editTextEventDate = findViewById(R.id.editTextEditEventDate);
        editTextEventTime = findViewById(R.id.editTextEditEventTime);
        textViewSelectedLocationAddress = findViewById(R.id.textViewSelectedEditLocationAddress);
        buttonSaveChangesEvent = findViewById(R.id.buttonSaveChangesEvent);
        progressBarEditEvent = findViewById(R.id.progressBarEditEvent);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        eventCalendar = Calendar.getInstance(); // Initialize calendar

        eventId = getIntent().getStringExtra("EVENT_ID");
        if (eventId == null || eventId.isEmpty()) {
            Toast.makeText(this, "Event ID missing. Cannot edit.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (currentUser == null) {
            Toast.makeText(this, "You need to be logged in to edit events.", Toast.LENGTH_LONG).show();
            finish(); // Or redirect to login
            return;
        }

        mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map_container_edit_event);
        if (mapFragment == null) {
            mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.map_container_edit_event, mapFragment)
                    .commit();
        }
        // getMapAsync will be called after mapFragment is ready,
        // so we load event data first and then call getMapAsync in its success.

        setupDateTimePickers();
        buttonSaveChangesEvent.setOnClickListener(v -> saveEventChanges());

        loadEventDataAndSetupMap();
    }

    private void loadEventDataAndSetupMap() {
        progressBarEditEvent.setVisibility(View.VISIBLE);
        db.collection("events").document(eventId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    progressBarEditEvent.setVisibility(View.GONE);
                    if (documentSnapshot.exists()) {
                        currentEvent = documentSnapshot.toObject(Event.class);
                        if (currentEvent != null) {
                            // Authorization check
                            if (!currentUser.getUid().equals(currentEvent.getUserId())) {
                                Toast.makeText(this, "You are not authorized to edit this event.", Toast.LENGTH_LONG).show();
                                finish();
                                return;
                            }
                            populateEventData();
                            mapFragment.getMapAsync(this); // Now that data is loaded, setup map
                        } else {
                            Toast.makeText(this, "Failed to parse event data.", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    } else {
                        Toast.makeText(this, "Event not found.", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    progressBarEditEvent.setVisibility(View.GONE);
                    Toast.makeText(this, "Failed to load event: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    Log.e(TAG, "Error loading event", e);
                    finish();
                });
    }

    private void populateEventData() {
        if (currentEvent == null) return;

        editTextEventTitle.setText(currentEvent.getTitle());
        editTextEventDescription.setText(currentEvent.getDescription());

        if (currentEvent.getEventTimestamp() != null) {
            eventCalendar.setTime(currentEvent.getEventTimestamp().toDate());
            updateDateLabel();
            updateTimeLabel();
        }

        selectedAddressString = currentEvent.getAddress();
        textViewSelectedLocationAddress.setText(selectedAddressString);

        if (currentEvent.getLocation() != null) {
            selectedLatLng = new LatLng(currentEvent.getLocation().getLatitude(), currentEvent.getLocation().getLongitude());
        }
    }

    private void setupDateTimePickers() {
        editTextEventDate.setOnClickListener(v -> showDatePickerDialog());
        editTextEventTime.setOnClickListener(v -> showTimePickerDialog());
    }

    private void showDatePickerDialog() {
        DatePickerDialog datePickerDialog = new DatePickerDialog(this,
                (view, year, monthOfYear, dayOfMonth) -> {
                    eventCalendar.set(Calendar.YEAR, year);
                    eventCalendar.set(Calendar.MONTH, monthOfYear);
                    eventCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    updateDateLabel();
                }, eventCalendar.get(Calendar.YEAR), eventCalendar.get(Calendar.MONTH), eventCalendar.get(Calendar.DAY_OF_MONTH));
        datePickerDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        datePickerDialog.show();
    }

    private void showTimePickerDialog() {
        TimePickerDialog timePickerDialog = new TimePickerDialog(this,
                (view, hourOfDay, minute) -> {
                    eventCalendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    eventCalendar.set(Calendar.MINUTE, minute);
                    updateTimeLabel();
                }, eventCalendar.get(Calendar.HOUR_OF_DAY), eventCalendar.get(Calendar.MINUTE), false);
        timePickerDialog.show();
    }

    private void updateDateLabel() {
        String myFormat = "MMM dd, yyyy";
        SimpleDateFormat sdf = new SimpleDateFormat(myFormat, Locale.US);
        editTextEventDate.setText(sdf.format(eventCalendar.getTime()));
    }

    private void updateTimeLabel() {
        String myFormat = "hh:mm a";
        SimpleDateFormat sdf = new SimpleDateFormat(myFormat, Locale.US);
        editTextEventTime.setText(sdf.format(eventCalendar.getTime()));
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.getUiSettings().setZoomControlsEnabled(true);

        if (currentEvent != null && currentEvent.getLocation() != null) {
            selectedLatLng = new LatLng(currentEvent.getLocation().getLatitude(), currentEvent.getLocation().getLongitude());
            updateMarkerAndAddress(selectedLatLng); // Show existing marker
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(selectedLatLng, DEFAULT_ZOOM));
        } else {
            // If no existing location, try to get current device location
            enableMyLocationAndSetInitialMap();
        }

        mMap.setOnMapClickListener(latLng -> updateMarkerAndAddress(latLng));
        mMap.setOnMarkerDragListener(new GoogleMap.OnMarkerDragListener() {
            @Override public void onMarkerDragStart(@NonNull Marker marker) {}
            @Override public void onMarkerDrag(@NonNull Marker marker) {}
            @Override public void onMarkerDragEnd(@NonNull Marker marker) {
                updateMarkerAndAddress(marker.getPosition());
            }
        });
    }

    private void updateMarkerAndAddress(LatLng latLng) {
        selectedLatLng = latLng;
        if (eventLocationMarker == null) {
            eventLocationMarker = mMap.addMarker(new MarkerOptions().position(latLng).draggable(true).title("Event Location"));
        } else {
            eventLocationMarker.setPosition(latLng);
        }
        // No need to animate camera on every click if user is just fine-tuning
        // mMap.animateCamera(CameraUpdateFactory.newLatLng(latLng));
        getAddressFromLatLng(latLng);
    }

    private void getAddressFromLatLng(LatLng latLng) {
        Geocoder geocoder = new Geocoder(this, Locale.getDefault());
        try {
            List<Address> addresses = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address address = addresses.get(0);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i <= address.getMaxAddressLineIndex(); i++) {
                    sb.append(address.getAddressLine(i));
                    if (i < address.getMaxAddressLineIndex()) sb.append(", ");
                }
                selectedAddressString = sb.toString();
                textViewSelectedLocationAddress.setText(selectedAddressString);
            } else {
                selectedAddressString = "Address not found";
                textViewSelectedLocationAddress.setText(selectedAddressString);
            }
        } catch (IOException e) {
            Log.e(TAG, "Geocoder IOException", e);
            selectedAddressString = "Unable to get address";
            textViewSelectedLocationAddress.setText(selectedAddressString);
        }
    }

    private void enableMyLocationAndSetInitialMap() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            if (mMap != null) { // Ensure map is ready
                mMap.setMyLocationEnabled(true);
                fusedLocationClient.getLastLocation()
                        .addOnSuccessListener(this, location -> {
                            if (location != null && selectedLatLng == null) { // Only move if no event location set
                                LatLng currentLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, DEFAULT_ZOOM));
                                // Don't automatically set marker here unless user interaction
                            } else if (selectedLatLng == null) {
                                Log.d(TAG, "Current location is null. Using default or allowing user to pick.");
                                LatLng defaultLocation = new LatLng(37.7749, -122.4194); // San Francisco
                                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 10));
                            }
                        });
            }
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocationAndSetInitialMap();
            } else {
                Toast.makeText(this, "Location permission denied. Map features may be limited.", Toast.LENGTH_LONG).show();
                if (mMap != null && selectedLatLng == null) { // Default view if permission denied and no loc set
                    LatLng defaultLocation = new LatLng(37.7749, -122.4194); // San Francisco
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 10));
                }
            }
        }
    }

    private void saveEventChanges() {
        String title = editTextEventTitle.getText().toString().trim();
        String description = editTextEventDescription.getText().toString().trim();
        String dateStr = editTextEventDate.getText().toString().trim();
        String timeStr = editTextEventTime.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            editTextEventTitle.setError("Title is required");
            return;
        }
        if (TextUtils.isEmpty(description)) {
            editTextEventDescription.setError("Description is required");
            return;
        }
        if (TextUtils.isEmpty(dateStr)) {
            editTextEventDate.setError("Date is required");
            return;
        }
        if (TextUtils.isEmpty(timeStr)) {
            editTextEventTime.setError("Time is required");
            return;
        }
        if (selectedLatLng == null || TextUtils.isEmpty(selectedAddressString) || selectedAddressString.equals("Address not found") || selectedAddressString.equals("Unable to get address") ) {
            Toast.makeText(this, "Please select a valid location on the map.", Toast.LENGTH_LONG).show();
            return;
        }

        progressBarEditEvent.setVisibility(View.VISIBLE);
        buttonSaveChangesEvent.setEnabled(false);

        Date eventDate = eventCalendar.getTime();
        Timestamp eventTimestamp = new Timestamp(eventDate);
        GeoPoint eventGeoPoint = new GeoPoint(selectedLatLng.latitude, selectedLatLng.longitude);

        Map<String, Object> updatedEventData = new HashMap<>();
        // userId and organizerName usually don't change, createdTimestamp also doesn't change
        updatedEventData.put("title", title);
        updatedEventData.put("description", description);
        updatedEventData.put("address", selectedAddressString);
        updatedEventData.put("location", eventGeoPoint);
        updatedEventData.put("eventTimestamp", eventTimestamp);
        // If you had an imageUrl, you'd handle its update here (not included in this simplified version)

        db.collection("events").document(eventId)
                .update(updatedEventData)
                .addOnSuccessListener(aVoid -> {
                    progressBarEditEvent.setVisibility(View.GONE);
                    buttonSaveChangesEvent.setEnabled(true);
                    Toast.makeText(EditEventActivity.this, "Event updated successfully!", Toast.LENGTH_SHORT).show();
                    setResult(Activity.RESULT_OK); // Notify calling activity/fragment
                    finish();
                })
                .addOnFailureListener(e -> {
                    progressBarEditEvent.setVisibility(View.GONE);
                    buttonSaveChangesEvent.setEnabled(true);
                    Toast.makeText(EditEventActivity.this, "Error updating event: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    Log.w(TAG, "Error updating event document", e);
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
