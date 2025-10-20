package com.example.locallink;

import android.app.Activity;
import android.content.Context;
import android.content.Intent; // Make sure this is imported
import android.text.format.DateUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import androidx.appcompat.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
// Removed duplicate Log, View, ImageView, Glide imports from earlier in your file

public class PostAdapter extends RecyclerView.Adapter<PostAdapter.PostViewHolder> {

    private List<Post> postList;
    private Context context; // General context
    private Fragment callingFragment; // Specifically for starting activity for result
    private FirebaseFirestore db;
    private String currentUserId;

    public static final int EDIT_POST_REQUEST_CODE = 101; // Request code for EditPostActivity

    public interface OnPostActionListener {
        void onLikeClicked(String postId);
        void onAuthorClicked(String userId);
        void onPostDeleted(String postId, int position);
        void onShareClicked(Post post);
        void onPostItemClicked(String postId, String authorName); // New: To navigate to PostDetailActivity
        // Added authorName for potential Toolbar title
    }

    private OnPostActionListener actionListener;

    public PostAdapter(Context context, List<Post> postList, Fragment callingFragment, OnPostActionListener listener) {
        this.context = context;
        this.postList = postList;
        this.callingFragment = callingFragment;
        this.actionListener = listener;
        this.db = FirebaseFirestore.getInstance();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            this.currentUserId = currentUser.getUid();
        }
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.post_item, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        Post post = postList.get(position);
        // Ensure post has its ID set if it's not already (might be needed if ID is set outside constructor)
        // If your Post model gets the ID from the DocumentSnapshot, it should be fine.
        holder.bind(post, position, actionListener, currentUserId, db, context, callingFragment);
    }

    @Override
    public int getItemCount() {
        return postList.size();
    }

    static class PostViewHolder extends RecyclerView.ViewHolder {
        ImageView imageViewUserAvatar;
        TextView textViewAuthor, textViewTimestamp, textViewContent;
        ImageView imageViewPostImage, imageViewPostOptions;
        Button buttonShare;
        ImageButton buttonLike;

        public PostViewHolder(@NonNull View itemView) {
            super(itemView);
            imageViewUserAvatar = itemView.findViewById(R.id.imageViewPostUserAvatar);
            textViewAuthor = itemView.findViewById(R.id.textViewPostAuthor);
            textViewTimestamp = itemView.findViewById(R.id.textViewPostTimestamp);
            textViewContent = itemView.findViewById(R.id.textViewPostContent);
            imageViewPostImage = itemView.findViewById(R.id.imageViewPostImage);
            imageViewPostOptions = itemView.findViewById(R.id.imageViewPostOptions); // Options menu icon
            buttonLike = itemView.findViewById(R.id.buttonPostLike);
            buttonShare = itemView.findViewById(R.id.buttonPostShare);
        }

        public void bind(final Post post, final int position, final OnPostActionListener listener,
                         final String currentViewHolderUserId, final FirebaseFirestore firestoreDb,
                         final Context adapterContext, final Fragment callingFragment) {

            textViewAuthor.setText(post.getAuthorName());
            textViewContent.setText(post.getTextContent());
            String avatarData = post.getUserAvatarUrl();

            if (avatarData != null && !avatarData.isEmpty()) {
                try {
                    // Attempt to decode the Base64 string
                    byte[] imageBytes = Base64.decode(avatarData, Base64.DEFAULT);
                    Glide.with(itemView.getContext())
                            .asBitmap()
                            .load(imageBytes)
                            .placeholder(R.drawable.ic_person_24)
                            .error(R.drawable.ic_person_24) // Fallback if decoding fails
                            .into(imageViewUserAvatar);
                } catch (IllegalArgumentException e) {
                    // If it's not a valid Base64 string, maybe it's a regular URL (for backward compatibility)
                    Log.w("PostAdapter", "Avatar data is not valid Base64, trying as URL.");
                    Glide.with(itemView.getContext())
                            .load(avatarData)
                            .placeholder(R.drawable.ic_person_24)
                            .error(R.drawable.ic_person_24)
                            .into(imageViewUserAvatar);
                }
            } else {
                imageViewUserAvatar.setImageResource(R.drawable.ic_person_24);
            }

            if (post.getTimestamp() != null) {
                long now = System.currentTimeMillis();
                CharSequence relativeTime = DateUtils.getRelativeTimeSpanString(
                        post.getTimestamp().toDate().getTime(), now, DateUtils.MINUTE_IN_MILLIS);
                textViewTimestamp.setText(relativeTime);
            } else {
                textViewTimestamp.setText("Just now");
            }

            // Check if using imageBase64 or imageUrl
            String imageIdentifier = (post.getImageUrl() != null && !post.getImageUrl().isEmpty())
                    ? post.getImageUrl()
                    : post.getImageUrl(); // Fallback to imageUrl if imageBase64 is the primary

            if (imageIdentifier != null && !imageIdentifier.isEmpty()) {
                try {
                    if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) { // Prioritize Base64 if present
                        byte[] imageBytes = Base64.decode(post.getImageUrl(), Base64.DEFAULT);
                        Glide.with(itemView.getContext())
                                .asBitmap()
                                .load(imageBytes)
                                .placeholder(R.drawable.ic_image_placeholder_24)
                                .error(R.drawable.ic_broken_image_24)
                                .into(imageViewPostImage);
                    } else { // Load from URL
                        Glide.with(itemView.getContext())
                                .load(post.getImageUrl())
                                .placeholder(R.drawable.ic_image_placeholder_24)
                                .error(R.drawable.ic_broken_image_24)
                                .into(imageViewPostImage);
                    }
                    imageViewPostImage.setVisibility(View.VISIBLE);
                } catch (IllegalArgumentException e) {
                    Log.e("PostAdapter", "Image loading error for post: " + post.getPostId(), e);
                    imageViewPostImage.setVisibility(View.GONE);
                } catch (OutOfMemoryError e) {
                    Log.e("PostAdapter", "OutOfMemoryError for post: " + post.getPostId(), e);
                    imageViewPostImage.setVisibility(View.GONE);
                    Toast.makeText(itemView.getContext(), "Error displaying an image (too large).", Toast.LENGTH_SHORT).show();
                }
            } else {
                imageViewPostImage.setVisibility(View.GONE);
            }


            if (currentViewHolderUserId != null && post.getUserId() != null && currentViewHolderUserId.equals(post.getUserId())) {
                imageViewPostOptions.setVisibility(View.VISIBLE);
                imageViewPostOptions.setOnClickListener(v -> showPopupMenu(v, post, position, firestoreDb, adapterContext, callingFragment, listener));
            } else {
                imageViewPostOptions.setVisibility(View.GONE);
            }

            // Click listener for the entire item view to go to PostDetailActivity
            itemView.setOnClickListener(v -> {
                if (listener != null && post.getPostId() != null) {
                    // Option 1: Delegate to Fragment/Activity (Recommended for cleaner separation)
                    listener.onPostItemClicked(post.getPostId(), post.getAuthorName());

                    // Option 2: Start directly from adapter
                    // Intent intent = new Intent(itemView.getContext(), PostDetailActivity.class);
                    // intent.putExtra(PostDetailActivity.EXTRA_POST_ID, post.getPostId());
                    // itemView.getContext().startActivity(intent);
                    // Log.d("PostAdapter", "Clicked post ID: " + post.getPostId());
                } else {
                    Log.e("PostAdapter", "Listener or Post ID is null, cannot open detail view.");
                }
            });


            if (listener != null) {
                buttonLike.setOnClickListener(v -> listener.onLikeClicked(post.getPostId()));
                buttonShare.setOnClickListener(v -> listener.onShareClicked(post));

                View.OnClickListener authorClickListener = v -> listener.onAuthorClicked(post.getUserId());
                textViewAuthor.setOnClickListener(authorClickListener);
                imageViewUserAvatar.setOnClickListener(authorClickListener);
            }
        }

        private void showPopupMenu(View view, final Post post, final int position, final FirebaseFirestore dbInstance,
                                   final Context menuContext, final Fragment callingFragment, final OnPostActionListener actionListener) {
            PopupMenu popup = new PopupMenu(menuContext, view);
            popup.getMenuInflater().inflate(R.menu.post_options_menu, popup.getMenu());

            popup.setOnMenuItemClickListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.action_edit_post) {
                    Intent editIntent = new Intent(menuContext, EditPostActivity.class);
                    editIntent.putExtra("POST_ID", post.getPostId());
                    editIntent.putExtra("POST_TEXT_CONTENT", post.getTextContent());
                    // Pass the correct image identifier (URL or Base64, depending on your model)
                    if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
                        editIntent.putExtra("POST_IMAGE_BASE64", post.getImageUrl());
                    } else if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
                        editIntent.putExtra("POST_IMAGE_URL", post.getImageUrl());
                    }


                    if (callingFragment != null) {
                        callingFragment.startActivityForResult(editIntent, EDIT_POST_REQUEST_CODE);
                    } else if (menuContext instanceof Activity) {
                        ((Activity) menuContext).startActivityForResult(editIntent, EDIT_POST_REQUEST_CODE);
                    } else {
                        menuContext.startActivity(editIntent);
                        Toast.makeText(menuContext, "Cannot get result for edit.", Toast.LENGTH_SHORT).show();
                    }
                    return true;
                } else if (itemId == R.id.action_delete_post) {
                    showDeleteConfirmationDialog(post, position, dbInstance, menuContext, actionListener);
                    return true;
                }
                // Add case for R.id.action_share_content if you put share in the menu
                return false;
            });
            popup.show();
        }

        private void showDeleteConfirmationDialog(final Post post, final int position, final FirebaseFirestore dbInstance,
                                                  final Context dialogContext, final OnPostActionListener actionListener) {
            new AlertDialog.Builder(dialogContext)
                    .setTitle("Delete Post")
                    .setMessage("Are you sure you want to delete this post?")
                    .setPositiveButton("Delete", (dialog, which) -> deletePostFromFirestore(post, position, dbInstance, dialogContext, actionListener))
                    .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                    .setIcon(android.R.drawable.ic_dialog_alert)
                    .show();
        }

        private void deletePostFromFirestore(final Post post, final int position, final FirebaseFirestore dbInstance,
                                             final Context toastContext, final OnPostActionListener actionListener) {
            if (post.getPostId() == null || post.getPostId().isEmpty()) {
                Toast.makeText(toastContext, "Error: Post ID is missing.", Toast.LENGTH_SHORT).show();
                Log.e("PostAdapter", "Cannot delete post: Post ID is null or empty");
                return;
            }

            // If you were storing images in Firebase Storage and had their paths, you'd delete them here.
            // Since you might be using Base64 or URLs from other services, deletion is tied to the Firestore doc.

            dbInstance.collection("posts").document(post.getPostId())
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(toastContext, "Post deleted", Toast.LENGTH_SHORT).show();
                        Log.d("PostAdapter", "Post deleted successfully: " + post.getPostId());
                        if (actionListener != null) {
                            // This callback is important if the Fragment is NOT using a SnapshotListener
                            // and needs to manually remove the item from its list.
                            actionListener.onPostDeleted(post.getPostId(), position);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(toastContext, "Error deleting post: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        Log.e("PostAdapter", "Error deleting post: " + post.getPostId(), e);
                    });
        }
    }
}
