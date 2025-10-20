package com.example.locallink;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration; // For real-time updates

import java.util.ArrayList;
import java.util.List;

public class MapFragment extends Fragment implements OnMapReadyCallback, GoogleMap.OnInfoWindowClickListener {

    private static final String TAG = "MapFragment";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final float DEFAULT_ZOOM = 12f;

    private GoogleMap mMap;
    private FirebaseFirestore db;
    private FusedLocationProviderClient fusedLocationClient;

    // Listener registrations to detach them onStop
    private ListenerRegistration issuesListenerRegistration;
    private ListenerRegistration eventsListenerRegistration;

    // To keep track of markers to avoid duplicates if listeners fire multiple times
    private List<Marker> issueMarkers = new ArrayList<>();
    private List<Marker> eventMarkers = new ArrayList<>();


    public MapFragment() {
        // Required empty public constructor
    }

    public static MapFragment newInstance() {
        return new MapFragment();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = FirebaseFirestore.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        View view = inflater.inflate(R.layout.fragment_map, container, false); // Create this layout

        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager().findFragmentById(R.id.map_view_container);
        if (mapFragment == null) {
            mapFragment = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction().replace(R.id.map_view_container, mapFragment).commit();
        }
        mapFragment.getMapAsync(this);

        return view;
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.setOnInfoWindowClickListener(this); // Set the info window click listener
        mMap.getUiSettings().setZoomControlsEnabled(true);

        enableMyLocation();
        fetchAndDisplayIssues();
        fetchAndDisplayEvents();
    }

    private void enableMyLocation() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(requireActivity(), location -> {
                        if (location != null && mMap != null) {
                            LatLng currentLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, DEFAULT_ZOOM));
                        }
                    });
        } else {
            ActivityCompat.requestPermissions(requireActivity(),
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocation();
            } else {
                Toast.makeText(getContext(), "Location permission denied.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void fetchAndDisplayIssues() {
        // Clear existing issue markers before fetching new ones to avoid duplicates on re-fetch
        for (Marker marker : issueMarkers) {
            marker.remove();
        }
        issueMarkers.clear();

        issuesListenerRegistration = db.collection("issues")
                // Optional: Add .whereGreaterThan("timestamp", someRecentDate) to limit old issues
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.w(TAG, "Issues listen failed.", error);
                        return;
                    }
                    if (mMap == null || value == null) return;

                    // Clear markers again in case of updates from snapshot listener
                    // More robust would be to track and update individual markers
                    for (Marker marker : issueMarkers) {
                        marker.remove();
                    }
                    issueMarkers.clear();


                    for (QueryDocumentSnapshot doc : value) {
                        // Assuming your Issue model has getLocation() and getTitle() or similar
                        // For simplicity, directly accessing fields here.
                        // In a real app, use .toObject(Issue.class)
                        GeoPoint geoPoint = doc.getGeoPoint("location");
                        String title = doc.getString("description"); // Or a specific 'title' field
                        if (title == null) title = "Reported Issue"; // Fallback title
                        String documentId = doc.getId();

                        if (geoPoint != null) {
                            LatLng position = new LatLng(geoPoint.getLatitude(), geoPoint.getLongitude());
                            Marker marker = mMap.addMarker(new MarkerOptions()
                                    .position(position)
                                    .title(title) // This will be shown in the default info window
                                    .icon(getBitmapDescriptor(R.drawable.ic_marker_red_24))); // Custom red marker

                            if (marker != null) {
                                marker.setTag(new MapMarkerData(documentId, title, "issue"));
                                issueMarkers.add(marker);
                            }
                        }
                    }
                    Log.d(TAG, "Displayed " + issueMarkers.size() + " issues.");
                });
    }

    private void fetchAndDisplayEvents() {
        // Clear existing event markers
        for (Marker marker : eventMarkers) {
            marker.remove();
        }
        eventMarkers.clear();

        eventsListenerRegistration = db.collection("events")
                // Optional: Add .whereGreaterThan("eventTimestamp", Timestamp.now()) to show only upcoming
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.w(TAG, "Events listen failed.", error);
                        return;
                    }
                    if (mMap == null || value == null) return;


                    for (Marker marker : eventMarkers) {
                        marker.remove();
                    }
                    eventMarkers.clear();

                    for (QueryDocumentSnapshot doc : value) {
                        // Assuming your Event model has getLocation() and getTitle()
                        // For simplicity, directly accessing fields here.
                        GeoPoint geoPoint = doc.getGeoPoint("location");
                        String title = doc.getString("title");
                        if (title == null) title = "Local Event"; // Fallback title
                        String documentId = doc.getId();

                        if (geoPoint != null) {
                            LatLng position = new LatLng(geoPoint.getLatitude(), geoPoint.getLongitude());
                            Marker marker = mMap.addMarker(new MarkerOptions()
                                    .position(position)
                                    .title(title) // This will be shown in the default info window
                                    .icon(getBitmapDescriptor(R.drawable.ic_marker_blue_24))); // Custom blue marker
                            if (marker != null) {
                                marker.setTag(new MapMarkerData(documentId, title, "event"));
                                eventMarkers.add(marker);
                            }
                        }
                    }
                    Log.d(TAG, "Displayed " + eventMarkers.size() + " events.");
                });
    }


    // Helper method to convert vector drawable to BitmapDescriptor
    private BitmapDescriptor getBitmapDescriptor(int id) {
        Drawable vectorDrawable = ContextCompat.getDrawable(requireContext(), id);
        if (vectorDrawable == null) return BitmapDescriptorFactory.defaultMarker(); // Fallback

        int width = vectorDrawable.getIntrinsicWidth();
        int height = vectorDrawable.getIntrinsicHeight();
        vectorDrawable.setBounds(0, 0, width, height);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        vectorDrawable.draw(canvas);
        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }


    @Override
    public void onInfoWindowClick(@NonNull Marker marker) {
        MapMarkerData markerData = (MapMarkerData) marker.getTag();
        if (markerData == null) {
            Log.w(TAG, "Marker tag is null, cannot navigate.");
            return;
        }

        String documentId = markerData.getDocumentId();
        String type = markerData.getType();

        if ("issue".equals(type)) {
            Intent intent = new Intent(getActivity(), IssueDetailActivity.class); // Create this activity
            intent.putExtra("ISSUE_ID", documentId);
            startActivity(intent);
        } else if ("event".equals(type)) {
            Intent intent = new Intent(getActivity(), EventDetailActivity.class); // Create this activity
            intent.putExtra("EVENT_ID", documentId);
            startActivity(intent);
        } else {
            Toast.makeText(getContext(), "Unknown item type: " + marker.getTitle(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        // Detach listeners to prevent memory leaks and unnecessary background work
        if (issuesListenerRegistration != null) {
            issuesListenerRegistration.remove();
        }
        if (eventsListenerRegistration != null) {
            eventsListenerRegistration.remove();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Important: Nullify the map object when the view is destroyed
        // to prevent memory leaks associated with the GoogleMap object.
        if (mMap != null) {
            // According to some sources, explicitly clearing the map might help with resource release.
            // mMap.clear(); // Clears all markers, polylines, etc. from the map.
            // However, the main concern is the map object itself.
        }
        // The SupportMapFragment handles its own lifecycle for the map,
        // but it's good practice to ensure our reference is cleaned up.
    }
}

