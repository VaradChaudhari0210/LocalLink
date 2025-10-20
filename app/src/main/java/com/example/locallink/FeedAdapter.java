package com.example.locallink;

import android.content.Context;
import android.graphics.PorterDuff;
import android.text.format.DateUtils;
import android.util.Base64;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton; // Changed for Like button
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat; // For tinting if needed
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;

import java.util.List;

public class FeedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_POST = 1;
    private static final int VIEW_TYPE_ISSUE = 2;

    private List<FeedableItem> feedItems;
    private Context context;
    private OnFeedItemActionListener actionListener;
    private String currentUserId;

    public interface OnFeedItemActionListener {
        // Post-specific actions
        void onPostLikeClicked(String postId, boolean isCurrentlyLiked);
        void onPostAuthorClicked(String userId);
        void onPostShareClicked(Post post);
        void onPostOptionsClicked(Post post, View anchorView, int position);

        // Generic action for any feed item click
        void onFeedItemClicked(FeedableItem item);

        // Add issue-specific actions here if needed in the future
        // e.g., void onIssueStatusClicked(Issue issue);
    }

    public FeedAdapter(Context context, List<FeedableItem> feedItems, OnFeedItemActionListener listener) {
        this.context = context;
        this.feedItems = feedItems;
        this.actionListener = listener;
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            this.currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
    }

    @Override
    public int getItemViewType(int position) {
        FeedableItem item = feedItems.get(position);
        if (item instanceof Post) {
            return VIEW_TYPE_POST;
        } else if (item instanceof Issue) {
            return VIEW_TYPE_ISSUE;
        }
        // Fallback, should ideally not happen if data is clean
        Log.e("FeedAdapter", "Unknown item type at position " + position);
        return super.getItemViewType(position);
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_POST) {
            View view = inflater.inflate(R.layout.post_item, parent, false);
            return new PostViewHolder(view);
        } else if (viewType == VIEW_TYPE_ISSUE) {
            View view = inflater.inflate(R.layout.issue_item_feed, parent, false);
            return new IssueViewHolder(view);
        }
        // Should not happen if getItemViewType is correct
        throw new IllegalArgumentException("Invalid view type: " + viewType);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        FeedableItem item = feedItems.get(position);
        if (holder.getItemViewType() == VIEW_TYPE_POST) {
            ((PostViewHolder) holder).bind((Post) item, actionListener, currentUserId);
        } else if (holder.getItemViewType() == VIEW_TYPE_ISSUE) {
            ((IssueViewHolder) holder).bind((Issue) item, actionListener);
        }

        holder.itemView.setOnClickListener(v -> {
            if (actionListener != null && item != null && item.getItemId() != null) {
                actionListener.onFeedItemClicked(item);
            } else {
                Log.e("FeedAdapter", "Item or Item ID is null, cannot process click.");
            }
        });
    }

    @Override
    public int getItemCount() {
        return feedItems.size();
    }

    // --- Post ViewHolder ---
    static class PostViewHolder extends RecyclerView.ViewHolder {
        ImageView imageViewUserAvatar, imageViewPostImage, imageViewPostOptions;
        TextView textViewAuthor, textViewTimestamp, textViewContent, textViewPostLikeCount;
        ImageButton buttonPostLike; // Changed from Button
        Button buttonPostShare;

        public PostViewHolder(@NonNull View itemView) {
            super(itemView);
            imageViewUserAvatar = itemView.findViewById(R.id.imageViewPostUserAvatar);
            textViewAuthor = itemView.findViewById(R.id.textViewPostAuthor);
            textViewTimestamp = itemView.findViewById(R.id.textViewPostTimestamp);
            textViewContent = itemView.findViewById(R.id.textViewPostContent);
            imageViewPostImage = itemView.findViewById(R.id.imageViewPostImage);
            imageViewPostOptions = itemView.findViewById(R.id.imageViewPostOptions);

            buttonPostLike = itemView.findViewById(R.id.buttonPostLike);
            textViewPostLikeCount = itemView.findViewById(R.id.textViewPostLikeCount);
            buttonPostShare = itemView.findViewById(R.id.buttonPostShare);
            // Comment button is removed from layout, so no findViewById for it
        }

        public void bind(final Post post, final OnFeedItemActionListener listener, String currentUserId) {
            textViewAuthor.setText(post.getAuthorName());
            textViewContent.setText(post.getTextContent());

            if (post.getUserAvatarUrl() != null && !post.getUserAvatarUrl().isEmpty()) {
                Glide.with(itemView.getContext()).load(post.getUserAvatarUrl())
                        .placeholder(R.drawable.ic_person_24).error(R.drawable.ic_person_24)
                        .into(imageViewUserAvatar);
            } else {
                imageViewUserAvatar.setImageResource(R.drawable.ic_person_24);
            }

            if (post.getTimestamp() != null) {
                textViewTimestamp.setText(DateUtils.getRelativeTimeSpanString(
                        post.getTimestamp().toDate().getTime(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
            } else {
                textViewTimestamp.setText("Just now");
            }

            // Image Loading Logic (Base64 or URL)
            String imageIdentifier = (post.getImageUrl() != null && !post.getImageUrl().isEmpty())
                    ? post.getImageUrl() : post.getImageUrl();
            if (imageIdentifier != null && !imageIdentifier.isEmpty()) {
                try {
                    if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
                        byte[] imageBytes = Base64.decode(post.getImageUrl(), Base64.DEFAULT);
                        Glide.with(itemView.getContext()).asBitmap().load(imageBytes)
                                .placeholder(R.drawable.ic_image_placeholder_24).error(R.drawable.ic_broken_image_24)
                                .into(imageViewPostImage);
                    } else { // Load from URL
                        Glide.with(itemView.getContext()).load(post.getImageUrl())
                                .placeholder(R.drawable.ic_image_placeholder_24).error(R.drawable.ic_broken_image_24)
                                .into(imageViewPostImage);
                    }
                    imageViewPostImage.setVisibility(View.VISIBLE);
                } catch (IllegalArgumentException e) {
                    Log.e("FeedAdapter_Post", "Image Base64 decoding error for post: " + post.getItemId(), e);
                    imageViewPostImage.setVisibility(View.GONE);
                } catch (Exception e) { // Catch broader exceptions for general Glide issues
                    Log.e("FeedAdapter_Post", "Image loading error for post: " + post.getItemId(), e);
                    imageViewPostImage.setVisibility(View.GONE);
                }
            } else {
                imageViewPostImage.setVisibility(View.GONE);
            }

            // Like Button and Count
            int likeCount = post.getLikeCount();
            if (likeCount > 0) {
                textViewPostLikeCount.setText(likeCount + (likeCount == 1 ? " Like" : " Likes"));
                textViewPostLikeCount.setVisibility(View.VISIBLE);
            } else {
                textViewPostLikeCount.setText("0 Likes"); // Or "Like" or hide
                textViewPostLikeCount.setVisibility(View.VISIBLE); // Or View.GONE
            }

            final boolean isLikedByCurrentUser = post.isLikedByCurrentUser(currentUserId);
            if (isLikedByCurrentUser) {
                buttonPostLike.setImageResource(R.drawable.ic_like_filled_24);
                buttonPostLike.setColorFilter(ContextCompat.getColor(itemView.getContext(), R.color.red), PorterDuff.Mode.SRC_IN);
            } else {
                buttonPostLike.setImageResource(R.drawable.ic_like_outline_24);
                buttonPostLike.setColorFilter(ContextCompat.getColor(itemView.getContext(), R.color.black), PorterDuff.Mode.SRC_IN);
            }

            // Action Listeners
            if (listener != null) {
                buttonPostLike.setOnClickListener(v -> {
                    if (post.getItemId() != null) {
                        listener.onPostLikeClicked(post.getItemId(), isLikedByCurrentUser);
                    }
                });
                buttonPostShare.setOnClickListener(v -> listener.onPostShareClicked(post));

                View.OnClickListener authorClickListener = v -> {
                    if (post.getUserId() != null) {
                        listener.onPostAuthorClicked(post.getUserId());
                    }
                };
                textViewAuthor.setOnClickListener(authorClickListener);
                imageViewUserAvatar.setOnClickListener(authorClickListener);

                if (currentUserId != null && post.getUserId() != null && currentUserId.equals(post.getUserId())) {
                    imageViewPostOptions.setVisibility(View.VISIBLE);
                    imageViewPostOptions.setOnClickListener(v -> listener.onPostOptionsClicked(post, v, getAdapterPosition()));
                } else {
                    imageViewPostOptions.setVisibility(View.GONE);
                }
            }
        }
    }

    // --- Issue ViewHolder ---
    static class IssueViewHolder extends RecyclerView.ViewHolder {
        TextView textViewIssueFeedTitle, textViewIssueFeedDescriptionSnippet,
                textViewIssueFeedStatus, textViewIssueFeedTimestamp;

        public IssueViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewIssueFeedTitle = itemView.findViewById(R.id.textViewIssueFeedTitle);
            textViewIssueFeedDescriptionSnippet = itemView.findViewById(R.id.textViewIssueFeedDescriptionSnippet);
            textViewIssueFeedStatus = itemView.findViewById(R.id.textViewIssueFeedStatus);
            textViewIssueFeedTimestamp = itemView.findViewById(R.id.textViewIssueFeedTimestamp);
        }

        public void bind(final Issue issue, final OnFeedItemActionListener listener) {
            String title = issue.getDescription(); // Or a specific title field if Issue model has one
            if (title != null && title.length() > 50) { // Max length for display
                title = title.substring(0, 50) + "...";
            }
            textViewIssueFeedTitle.setText("Issue: " + (title != null ? title : "N/A"));

            // Use a snippet of the description or a dedicated summary field if available
            String descriptionSnippet = issue.getDescription();
            if (descriptionSnippet != null && descriptionSnippet.length() > 100) {
                descriptionSnippet = descriptionSnippet.substring(0, 100) + "...";
            }
            textViewIssueFeedDescriptionSnippet.setText(descriptionSnippet);

            textViewIssueFeedStatus.setText("Status: " + (issue.getStatus() != null ? issue.getStatus().toUpperCase() : "N/A"));
            // Consider styling status background/text color based on issue.getStatus()

            if (issue.getTimestamp() != null) {
                textViewIssueFeedTimestamp.setText(DateUtils.getRelativeTimeSpanString(
                        issue.getTimestamp().toDate().getTime(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
            } else {
                textViewIssueFeedTimestamp.setText("");
            }
        }
    }
}
