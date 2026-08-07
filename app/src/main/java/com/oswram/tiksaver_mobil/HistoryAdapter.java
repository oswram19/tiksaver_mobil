package com.oswram.tiksaver_mobil;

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

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
    private final List<DownloadedVideo> videos = new ArrayList<>();
    private final OnVideoActionListener listener;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault());

    public interface OnVideoActionListener {
        void onOpen(DownloadedVideo video);
        void onShare(DownloadedVideo video);
    }

    public HistoryAdapter(OnVideoActionListener listener) {
        this.listener = listener;
    }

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

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DownloadedVideo video = videos.get(position);
        holder.nameText.setText(video.getName());
        holder.dateText.setText(dateFormat.format(new Date(video.getDateAdded() * 1000L)));

        Glide.with(holder.itemView.getContext())
                .load(video.getUri())
                .placeholder(R.drawable.ic_launcher_foreground)
                .centerCrop()
                .into(holder.thumbnailView);

        holder.openButton.setOnClickListener(v -> listener.onOpen(video));
        holder.shareButton.setOnClickListener(v -> listener.onShare(video));
    }

    @Override
    public int getItemCount() {
        return videos.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView thumbnailView;
        final TextView nameText;
        final TextView dateText;
        final View openButton;
        final View shareButton;

        ViewHolder(View itemView) {
            super(itemView);
            thumbnailView = itemView.findViewById(R.id.thumbnailView);
            nameText = itemView.findViewById(R.id.videoNameText);
            dateText = itemView.findViewById(R.id.videoDateText);
            openButton = itemView.findViewById(R.id.openButton);
            shareButton = itemView.findViewById(R.id.shareButton);
        }
    }
}
