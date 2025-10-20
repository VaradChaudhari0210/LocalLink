package com.example.locallink;

import android.Manifest;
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

public class CreateEventActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String TAG = "CreateEventActivity";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final float DEFAULT_ZOOM = 15f;

    private GoogleMap mMap;
    private SupportMapFragment mapFragment;
    private FusedLocationProviderClient fusedLocationClient;
    private Marker eventLocationMarker;
    private LatLng selectedLatLng;
    private String selectedAddressString;

    private TextInputEditText editTextEventTitle, editTextEventDescription, editTextEventDate, editTextEventTime;
    private TextView textViewSelectedLocationAddress;
    private MaterialButton buttonCreateEvent;
    private ProgressBar progressBarCreateEvent;
    private Toolbar toolbar;

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private Calendar eventCalendar;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_create_event);

        toolbar = findViewById(R.id.toolbarCreateEvent);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());


        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main_create_event), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        editTextEventTitle = findViewById(R.id.editTextEventTitle);
        editTextEventDescription = findViewById(R.id.editTextEventDescription);
        editTextEventDate = findViewById(R.id.editTextEventDate);
        editTextEventTime = findViewById(R.id.editTextEventTime);
        textViewSelectedLocationAddress = findViewById(R.id.textViewSelectedLocationAddress);
        buttonCreateEvent = findViewById(R.id.buttonCreateEvent);
        progressBarCreateEvent = findViewById(R.id.progressBarCreateEvent);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        eventCalendar = Calendar.getInstance();

        mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map_container_create_event);
        if (mapFragment == null) {
            mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.map_container_create_event, mapFragment)
                    .commit();
        }
        mapFragment.getMapAsync(this);

        setupDateTimePickers();
        buttonCreateEvent.setOnClickListener(v -> createEvent());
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
        datePickerDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000); // Prevent past dates
        datePickerDialog.show();
    }

    private void showTimePickerDialog() {
        TimePickerDialog timePickerDialog = new TimePickerDialog(this,
                (view, hourOfDay, minute) -> {
                    eventCalendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    eventCalendar.set(Calendar.MINUTE, minute);
                    updateTimeLabel();
                }, eventCalendar.get(Calendar.HOUR_OF_DAY), eventCalendar.get(Calendar.MINUTE), false); // Use false for 12-hour format
        timePickerDialog.show();
    }

    private void updateDateLabel() {
        String myFormat = "MMM dd, yyyy"; // E.g., Oct 26, 2023
        SimpleDateFormat sdf = new SimpleDateFormat(myFormat, Locale.US);
        editTextEventDate.setText(sdf.format(eventCalendar.getTime()));
    }

    private void updateTimeLabel() {
        String myFormat = "hh:mm a"; // E.g., 10:30 AM
        SimpleDateFormat sdf = new SimpleDateFormat(myFormat, Locale.US);
        editTextEventTime.setText(sdf.format(eventCalendar.getTime()));
    }


    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.getUiSettings().setZoomControlsEnabled(true);

        mMap.setOnMapClickListener(latLng -> {
            updateMarkerAndAddress(latLng);
        });
        mMap.setOnMarkerDragListener(new GoogleMap.OnMarkerDragListener() {
            @Override
            public void onMarkerDragStart(@NonNull Marker marker) {}
            @Override
            public void onMarkerDrag(@NonNull Marker marker) {}
            @Override
            public void onMarkerDragEnd(@NonNull Marker marker) {
                updateMarkerAndAddress(marker.getPosition());
            }
        });

        enableMyLocationAndSetInitialMap();
    }

    private void updateMarkerAndAddress(LatLng latLng) {
        selectedLatLng = latLng;
        if (eventLocationMarker == null) {
            eventLocationMarker = mMap.addMarker(new MarkerOptions().position(latLng).draggable(true).title("Event Location"));
        } else {
            eventLocationMarker.setPosition(latLng);
        }
        mMap.animateCamera(CameraUpdateFactory.newLatLng(latLng));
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
            mMap.setMyLocationEnabled(true);
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(this, location -> {
                        if (location != null) {
                            LatLng currentLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, DEFAULT_ZOOM));
                            // Optionally, add the initial marker at current location
                            // updateMarkerAndAddress(currentLatLng);
                        } else {
                            Log.d(TAG, "Current location is null. Using default or allowing user to pick.");
                            // Default to a general area if current location is unavailable
                            LatLng defaultLocation = new LatLng(37.7749, -122.4194); // San Francisco
                            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 10));
                        }
                    });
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
                LatLng defaultLocation = new LatLng(37.7749, -122.4194); // San Francisco
                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 10));
            }
        }
    }

    private void createEvent() {
        String title = editTextEventTitle.getText().toString().trim();
        String description = editTextEventDescription.getText().toString().trim();
        String dateStr = editTextEventDate.getText().toString().trim();
        String timeStr = editTextEventTime.getText().toString().trim();

        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "You need to be logged in to create an event.", Toast.LENGTH_LONG).show();
            return; // Redirect to login
        }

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

        progressBarCreateEvent.setVisibility(View.VISIBLE);
        buttonCreateEvent.setEnabled(false);

        // Combine date and time into a single Timestamp for eventTimestamp
        Date eventDate = eventCalendar.getTime();
        Timestamp eventTimestamp = new Timestamp(eventDate);
        GeoPoint eventGeoPoint = new GeoPoint(selectedLatLng.latitude, selectedLatLng.longitude);

        Map<String, Object> eventData = new HashMap<>();
        eventData.put("userId", currentUser.getUid());
        eventData.put("title", title);
        eventData.put("description", description);
        eventData.put("address", selectedAddressString);
        eventData.put("location", eventGeoPoint);
        eventData.put("eventTimestamp", eventTimestamp);
        eventData.put("createdTimestamp", Timestamp.now()); // Firestore server timestamp is better, see model

        db.collection("events")
                .add(eventData)
                .addOnSuccessListener(documentReference -> {
                    progressBarCreateEvent.setVisibility(View.GONE);
                    buttonCreateEvent.setEnabled(true);
                    Toast.makeText(CreateEventActivity.this, "Event created successfully!", Toast.LENGTH_SHORT).show();
                    Log.d(TAG, "Event document written with ID: " + documentReference.getId());
                    finish(); // Close activity
                })
                .addOnFailureListener(e -> {
                    progressBarCreateEvent.setVisibility(View.GONE);
                    buttonCreateEvent.setEnabled(true);
                    Toast.makeText(CreateEventActivity.this, "Error creating event: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    Log.w(TAG, "Error adding event document", e);
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}

