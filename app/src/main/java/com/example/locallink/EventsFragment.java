package com.example.locallink;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import android.content.Intent;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Locale;

public class EventsFragment extends Fragment implements EventAdapter.OnEventActionListener {

    private static final String TAG = "EventsFragment";

    private RecyclerView recyclerViewUpcomingEvents, recyclerViewPreviousEvents;
    private EventAdapter upcomingEventsAdapter, previousEventsAdapter;
    private List<Event> upcomingEventList, previousEventList;
    private FirebaseFirestore db;
    private ListenerRegistration eventsListener;

    private TextView textViewNoUpcomingEvents, textViewNoPreviousEvents;
    private ProgressBar progressBarEvents;
    private SwipeRefreshLayout swipeRefreshLayoutEvents;
    private FloatingActionButton fabCreateEvent;


    public static EventsFragment newInstance() {
        return new EventsFragment();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = FirebaseFirestore.getInstance();
        upcomingEventList = new ArrayList<>();
        previousEventList = new ArrayList<>();
        upcomingEventsAdapter = new EventAdapter(getContext(), upcomingEventList, this, this);
        previousEventsAdapter = new EventAdapter(getContext(), previousEventList, this, this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_events, container, false); // CREATE THIS LAYOUT

        recyclerViewUpcomingEvents = view.findViewById(R.id.recyclerViewUpcomingEvents);
        recyclerViewPreviousEvents = view.findViewById(R.id.recyclerViewPreviousEvents);
        textViewNoUpcomingEvents = view.findViewById(R.id.textViewNoUpcomingEvents);
        textViewNoPreviousEvents = view.findViewById(R.id.textViewNoPreviousEvents);
        progressBarEvents = view.findViewById(R.id.progressBarEvents);
        swipeRefreshLayoutEvents = view.findViewById(R.id.swipeRefreshLayoutEvents);
        fabCreateEvent = view.findViewById(R.id.fabCreateEvent);


        recyclerViewUpcomingEvents.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerViewUpcomingEvents.setAdapter(upcomingEventsAdapter);
        recyclerViewUpcomingEvents.setNestedScrollingEnabled(false); // If inside NestedScrollView

        recyclerViewPreviousEvents.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerViewPreviousEvents.setAdapter(previousEventsAdapter);
        recyclerViewPreviousEvents.setNestedScrollingEnabled(false); // If inside NestedScrollView

        swipeRefreshLayoutEvents.setOnRefreshListener(this::loadEvents);
        fabCreateEvent.setOnClickListener(v -> {
            Intent intent = new Intent(getActivity(), CreateEventActivity.class);
            startActivity(intent);
        });

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        loadEvents();
    }

    @Override
    public void onStop() {
        super.onStop();
        if (eventsListener != null) {
            eventsListener.remove();
        }
    }

    private void loadEvents() {
        if (!swipeRefreshLayoutEvents.isRefreshing()) {
            progressBarEvents.setVisibility(View.VISIBLE);
        }
        textViewNoUpcomingEvents.setVisibility(View.GONE);
        textViewNoPreviousEvents.setVisibility(View.GONE);

        if (eventsListener != null) {
            eventsListener.remove();
        }

        Query eventsQuery = db.collection("events").orderBy("eventTimestamp", Query.Direction.ASCENDING); // Get all, sort by event date

        eventsListener = eventsQuery.addSnapshotListener((snapshots, e) -> {
            progressBarEvents.setVisibility(View.GONE);
            swipeRefreshLayoutEvents.setRefreshing(false);

            if (e != null) {
                Log.w(TAG, "Listen failed for events.", e);
                Toast.makeText(getContext(), "Error loading events.", Toast.LENGTH_SHORT).show();
                return;
            }

            if (snapshots != null) {
                upcomingEventList.clear();
                previousEventList.clear();
                Timestamp now = new Timestamp(new Date()); // Current time

                for (QueryDocumentSnapshot doc : snapshots) {
                    Event event = doc.toObject(Event.class);
                    event.setEventId(doc.getId());

                    if (event.getEventTimestamp() != null) {
                        if (event.getEventTimestamp().compareTo(now) >= 0) {
                            upcomingEventList.add(event);
                        } else {
                            previousEventList.add(event);
                        }
                    } else {
                        // Handle events with no timestamp (e.g., add to a separate list or log an error)
                        Log.w(TAG, "Event with null timestamp: " + event.getEventId());
                    }
                }

                // Sort previous events by date descending to show newest past events first
                previousEventList.sort((o1, o2) -> o2.getEventTimestamp().compareTo(o1.getEventTimestamp()));


                upcomingEventsAdapter.notifyDataSetChanged();
                previousEventsAdapter.notifyDataSetChanged();

                textViewNoUpcomingEvents.setVisibility(upcomingEventList.isEmpty() ? View.VISIBLE : View.GONE);
                textViewNoPreviousEvents.setVisibility(previousEventList.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }

    @Override
    public void onEventClick(String eventId, String eventTitle) {
        Intent intent = new Intent(getActivity(), EventDetailActivity.class); // Ensure EventDetailActivity exists
        intent.putExtra("EVENT_ID", eventId);
        startActivity(intent);
    }

    @Override
    public void onEventDeleted(String eventId) {
        // With SnapshotListener, the list will update automatically.
        // You might want to remove it manually from the local list for immediate UI feedback
        // if the SnapshotListener takes a moment, but generally, it's not strictly necessary.
        Toast.makeText(getContext(), "Event deletion processed.", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onEventShareClicked(final Event event) {
        if (getContext() == null || event == null) return;

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");

        String subject = "Event: " + (event.getTitle() != null ? event.getTitle() : "LocalLink Event");
        StringBuilder shareBody = new StringBuilder();

        shareBody.append("Check out this event on LocalLink: ").append(event.getTitle()).append("\n\n");

        if (event.getDescription() != null && !event.getDescription().isEmpty()) {
            shareBody.append(event.getDescription()).append("\n");
        }
        if (event.getEventTimestamp() != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("EEE, MMM dd, yyyy 'at' hh:mm a", Locale.getDefault());
            shareBody.append("When: ").append(sdf.format(event.getEventTimestamp().toDate())).append("\n");
        }
        if (event.getAddress() != null && !event.getAddress().isEmpty()) {
            shareBody.append("Where: ").append(event.getAddress()).append("\n");
        }
        if (event.getOrganizerName() != null && !event.getOrganizerName().isEmpty()) {
            shareBody.append("Organizer: ").append(event.getOrganizerName()).append("\n");
        }

        if (event.getImageUrl() != null && !event.getImageUrl().isEmpty()) {
            shareBody.append("Image: ").append(event.getImageUrl()).append("\n");
        }

        // Add a placeholder or actual link to your app/website for the event
        String appLink = "\nMore details: https://yourlocallinkapp.com/event/" + event.getEventId();
        shareBody.append(appLink);

        shareIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareBody.toString());

        try {
            startActivity(Intent.createChooser(shareIntent, "Share Event via"));
        } catch (android.content.ActivityNotFoundException ex) {
            Toast.makeText(getContext(), "No app found to handle sharing.", Toast.LENGTH_SHORT).show();
        }
    }


    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == EventAdapter.EDIT_EVENT_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            // Event was edited, SnapshotListener should refresh the list.
            Toast.makeText(getContext(), "Event updated!", Toast.LENGTH_SHORT).show();
        }
    }


}

