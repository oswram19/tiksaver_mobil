package com.oswram.tiksaver_mobil;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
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
        videos.clear();
        videos.addAll(newVideos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false);
        return new ViewHolder(view);
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DownloadedVideo video = videos.get(position);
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

        holder.openButton.setOnClickListener(v -> listener.onOpen(video));
        holder.shareButton.setOnClickListener(v -> listener.onShare(video));
        holder.deleteButton.setOnClickListener(v -> listener.onDelete(video));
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
        final ImageView thumbnailView;
        final TextView mediaTypeBadge;
        final TextView nameText;
        final TextView dateText;
        final View openButton;
        final View shareButton;
        final View deleteButton;

        ViewHolder(View itemView) {
            super(itemView);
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
