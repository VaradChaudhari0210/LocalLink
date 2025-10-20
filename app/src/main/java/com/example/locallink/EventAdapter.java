package com.example.locallink;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log; // Added for logging
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.Timestamp; // Ensure this is imported
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

public class EventAdapter extends RecyclerView.Adapter<EventAdapter.EventViewHolder> {

    private List<Event> eventList;
    private Context context;
    private Fragment callingFragment; // For startActivityForResult
    private String currentUserId;
    private FirebaseFirestore db;

    public static final int EDIT_EVENT_REQUEST_CODE = 201;

    public interface OnEventActionListener {
        void onEventClick(String eventId, String eventTitle); // For clicking the item to view details
        void onEventDeleted(String eventId); // Callback after successful deletion
        void onEventShareClicked(Event event); // For sharing the event
    }

    private OnEventActionListener listener;

    public EventAdapter(Context context, List<Event> eventList, Fragment callingFragment, OnEventActionListener listener) {
        this.context = context;
        this.eventList = eventList;
        this.callingFragment = callingFragment;
        this.listener = listener;
        this.db = FirebaseFirestore.getInstance();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            this.currentUserId = currentUser.getUid();
        }
    }

    @NonNull
    @Override
    public EventViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.event_item, parent, false);
        return new EventViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull EventViewHolder holder, int position) {
        Event event = eventList.get(position);
        holder.bind(event); // Removed position from here, as it's accessible via getAdapterPosition()
    }

    @Override
    public int getItemCount() {
        return eventList.size();
    }

    class EventViewHolder extends RecyclerView.ViewHolder {
        ImageView imageViewEventBanner, imageViewEventOptions;
        TextView textViewEventTitle, textViewEventDateTime, textViewEventAddress, textViewEventDescription;

        public EventViewHolder(@NonNull View itemView) {
            super(itemView);
            imageViewEventBanner = itemView.findViewById(R.id.imageViewEventItemBanner);
            imageViewEventOptions = itemView.findViewById(R.id.imageViewEventOptions);
            textViewEventTitle = itemView.findViewById(R.id.textViewEventItemTitle);
            textViewEventDateTime = itemView.findViewById(R.id.textViewEventItemDateTime);
            textViewEventAddress = itemView.findViewById(R.id.textViewEventItemAddress);
            textViewEventDescription = itemView.findViewById(R.id.textViewEventItemDescription);
        }

        public void bind(final Event event) {
            textViewEventTitle.setText(event.getTitle());
            textViewEventDescription.setText(event.getDescription());
            textViewEventAddress.setText(event.getAddress() != null ? event.getAddress() : "Location TBD");

            if (event.getEventTimestamp() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault());
                textViewEventDateTime.setText(sdf.format(event.getEventTimestamp().toDate()));
            } else {
                textViewEventDateTime.setText("Date TBD");
            }

            if (event.getImageUrl() != null && !event.getImageUrl().isEmpty()) {
                imageViewEventBanner.setVisibility(View.VISIBLE);
                Glide.with(context)
                        .load(event.getImageUrl())
                        .placeholder(R.drawable.ic_image_placeholder_24) // Ensure this drawable exists
                        .error(R.drawable.ic_broken_image_24)       // Ensure this drawable exists
                        .into(imageViewEventBanner);
            } else {
                imageViewEventBanner.setVisibility(View.GONE); // Or set a default placeholder
            }

            itemView.setOnClickListener(v -> {
                if (listener != null && event.getEventId() != null) {
                    listener.onEventClick(event.getEventId(), event.getTitle());
                } else {
                    Log.w("EventAdapter", "Listener or Event ID is null for event: " + event.getTitle());
                }
            });

            if (currentUserId != null && event.getUserId() != null && currentUserId.equals(event.getUserId())) {
                imageViewEventOptions.setVisibility(View.VISIBLE);
                imageViewEventOptions.setOnClickListener(v -> showOptionsMenu(v, event));
            } else {
                imageViewEventOptions.setVisibility(View.GONE);
            }
        }

        private void showOptionsMenu(View view, final Event event) {
            PopupMenu popup = new PopupMenu(context, view);
            popup.getMenuInflater().inflate(R.menu.event_options_menu, popup.getMenu());
            popup.setOnMenuItemClickListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.action_edit_event) {
                    Intent editIntent = new Intent(context, EditEventActivity.class);
                    editIntent.putExtra("EVENT_ID", event.getEventId());
                    if (callingFragment != null) {
                        callingFragment.startActivityForResult(editIntent, EDIT_EVENT_REQUEST_CODE);
                    } else if (context instanceof Activity) {
                        ((Activity) context).startActivityForResult(editIntent, EDIT_EVENT_REQUEST_CODE);
                    } else {
                        context.startActivity(editIntent);
                        Toast.makeText(context, "Cannot get result for edit.", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                } else if (itemId == R.id.action_delete_event) {
                    showDeleteConfirmationDialog(event);
                    return true;
                }
                return false;
            });
            popup.show();
        }

        private void showDeleteConfirmationDialog(final Event event) {
            new AlertDialog.Builder(context)
                    .setTitle("Delete Event")
                    .setMessage("Are you sure you want to delete this event: " + event.getTitle() + "?")
                    .setPositiveButton("Delete", (dialog, which) -> deleteEvent(event))
                    .setNegativeButton("Cancel", null)
                    .setIcon(android.R.drawable.ic_dialog_alert)
                    .show();
        }

        private void deleteEvent(final Event event) {
            if (event.getEventId() == null || event.getEventId().isEmpty()) {
                Toast.makeText(context, "Cannot delete: Event ID missing.", Toast.LENGTH_SHORT).show();
                return;
            }

            if (event.getImageUrl() != null && !event.getImageUrl().isEmpty()) {
                StorageReference imageRef = FirebaseStorage.getInstance().getReferenceFromUrl(event.getImageUrl());
                imageRef.delete().addOnSuccessListener(aVoid ->
                        Log.d("EventAdapter", "Event image deleted from Storage for event: " + event.getEventId())
                ).addOnFailureListener(e ->
                        Log.e("EventAdapter", "Error deleting event image from Storage for event: " + event.getEventId(), e)
                );
            }

            db.collection("events").document(event.getEventId())
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(context, "Event '" + event.getTitle() + "' deleted.", Toast.LENGTH_SHORT).show();
                        if (listener != null) {
                            listener.onEventDeleted(event.getEventId()); // Notify listener
                        }
                        // If not using SnapshotListener in the Fragment, manually remove from list and notify
                        // int currentPosition = getAdapterPosition();
                        // if (currentPosition != RecyclerView.NO_POSITION && currentPosition < eventList.size()) {
                        //     eventList.remove(currentPosition);
                        //     notifyItemRemoved(currentPosition);
                        //     notifyItemRangeChanged(currentPosition, eventList.size());
                        // }
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(context, "Error deleting event: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        Log.e("EventAdapter", "Error deleting event " + event.getEventId(), e);
                    });
        }
    }

    public void setEvents(List<Event> newEvents) {
        this.eventList.clear();
        this.eventList.addAll(newEvents);
        notifyDataSetChanged(); // Or use DiffUtil for better performance
    }
}
