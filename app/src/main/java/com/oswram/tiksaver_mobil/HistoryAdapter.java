package com.oswram.tiksaver_mobil;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@SuppressWarnings("IfCanBeSwitch")
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
    private final List<DownloadedVideo> videos = new ArrayList<>();
    private final OnVideoActionListener listener;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault());
    private ViewHolder currentlyRevealedHolder = null;

    public interface OnVideoActionListener {
        void onOpen(DownloadedVideo video);
        void onShare(DownloadedVideo video);
        void onDelete(DownloadedVideo video);
    }

    public HistoryAdapter(OnVideoActionListener listener) {
        this.listener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setVideos(List<DownloadedVideo> newVideos) {
        currentlyRevealedHolder = null;
        videos.clear();
        videos.addAll(newVideos);
        notifyDataSetChanged();
    }

    public void closeAnyRevealedItem() {
        if (currentlyRevealedHolder != null) {
            currentlyRevealedHolder.foregroundCard.animate()
                    .translationX(0f)
                    .setDuration(160L)
                    .start();
            currentlyRevealedHolder = null;
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false);
        return new ViewHolder(view);
    }

    @SuppressLint({"SetTextI18n", "ClickableViewAccessibility"})
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DownloadedVideo video = videos.get(position);
        holder.foregroundCard.setTranslationX(0f);
        holder.nameText.setText(video.getName());

        String dateStr = dateFormat.format(new Date(video.getDateAdded() * 1000L));
        String sizeStr = formatSize(video.getSize());
        holder.dateText.setText(sizeStr.isEmpty() ? dateStr : sizeStr + " • " + dateStr);

        if (video.getMediaType() == DownloadedVideo.MediaType.AUDIO) {
            holder.mediaTypeBadge.setText("🎵");
            holder.thumbnailView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            holder.thumbnailView.setImageResource(R.drawable.bg_logo_mark);
        } else {
            holder.mediaTypeBadge.setText(video.getMediaType() == DownloadedVideo.MediaType.IMAGE ? "🖼️" : "🎬");
            holder.thumbnailView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(holder.itemView.getContext())
                    .load(video.getUri())
                    .placeholder(R.drawable.bg_input)
                    .centerCrop()
                    .into(holder.thumbnailView);
        }

        holder.openButton.setOnClickListener(v -> {
            closeAnyRevealedItem();
            listener.onOpen(video);
        });
        holder.shareButton.setOnClickListener(v -> {
            closeAnyRevealedItem();
            listener.onShare(video);
        });
        holder.deleteButton.setOnClickListener(v -> {
            currentlyRevealedHolder = null;
            holder.foregroundCard.setTranslationX(0f);
            listener.onDelete(video);
        });

        final float revealWidthPx = 94f * holder.itemView.getResources().getDisplayMetrics().density;
        final int touchSlop = ViewConfiguration.get(holder.itemView.getContext()).getScaledTouchSlop();

        holder.foregroundCard.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private float startTranslationX;
            private boolean isSwiping = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (currentlyRevealedHolder != null && currentlyRevealedHolder != holder) {
                            closeAnyRevealedItem();
                        }
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startTranslationX = holder.foregroundCard.getTranslationX();
                        isSwiping = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (!isSwiping && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                            isSwiping = true;
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                        }
                        if (isSwiping) {
                            float targetX = Math.max(-revealWidthPx, Math.min(0f, startTranslationX + dx));
                            holder.foregroundCard.setTranslationX(targetX);
                            return true;
                        }
                        break;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (isSwiping) {
                            float currentX = holder.foregroundCard.getTranslationX();
                            boolean shouldReveal = currentX < (-revealWidthPx * 0.35f);
                            float finalX = shouldReveal ? -revealWidthPx : 0f;
                            holder.foregroundCard.animate()
                                    .translationX(finalX)
                                    .setDuration(160L)
                                    .start();
                            currentlyRevealedHolder = shouldReveal ? holder : null;
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                            return true;
                        } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                            if (holder.foregroundCard.getTranslationX() < -10f) {
                                closeAnyRevealedItem();
                                return true;
                            }
                        }
                        break;
                }
                return false;
            }
        });
    }

    private String formatSize(long bytes) {
        if (bytes <= 0) {
            return "";
        }
        double mb = bytes / (1024.0d * 1024.0d);
        if (mb < 0.1d) {
            double kb = bytes / 1024.0d;
            return String.format(Locale.US, "%.0f KB", kb);
        }
        return String.format(Locale.US, "%.1f MB", mb);
    }

    @Override
    public int getItemCount() {
        return videos.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final View foregroundCard;
        final ImageView thumbnailView;
        final TextView mediaTypeBadge;
        final TextView nameText;
        final TextView dateText;
        final View openButton;
        final View shareButton;
        final View deleteButton;

        ViewHolder(View itemView) {
            super(itemView);
            foregroundCard = itemView.findViewById(R.id.foregroundCard);
            thumbnailView = itemView.findViewById(R.id.thumbnailView);
            mediaTypeBadge = itemView.findViewById(R.id.mediaTypeBadge);
            nameText = itemView.findViewById(R.id.videoNameText);
            dateText = itemView.findViewById(R.id.videoDateText);
            openButton = itemView.findViewById(R.id.openButton);
            shareButton = itemView.findViewById(R.id.shareButton);
            deleteButton = itemView.findViewById(R.id.deleteButton);
        }
    }
}
