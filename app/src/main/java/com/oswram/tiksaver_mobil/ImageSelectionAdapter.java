package com.oswram.tiksaver_mobil;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@SuppressWarnings({"ReassignedVariable", "ForLoopReplaceableByWhile", "StringValueOfMethod"})
public class ImageSelectionAdapter extends RecyclerView.Adapter<ImageSelectionAdapter.ViewHolder> {
    public interface OnSelectionChangedListener {
        void onSelectionChanged(int selectedCount, int totalCount);
        void onImageZoomRequested(String imageUrl);
    }

    private final Context context;
    private final List<String> imageUrls = new ArrayList<>();
    private final Set<Integer> selectedPositions = new HashSet<>();
    private final OnSelectionChangedListener listener;

    public ImageSelectionAdapter(Context context, OnSelectionChangedListener listener) {
        this.context = context;
        this.listener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setImages(List<String> newUrls) {
        imageUrls.clear();
        selectedPositions.clear();
        if (newUrls != null) {
            imageUrls.addAll(newUrls);
            int size = imageUrls.size();
            for (int i = 0; i < size; i++) {
                selectedPositions.add(i);
            }
        }
        notifyDataSetChanged();
        notifySelectionChanged();
    }

    @SuppressLint("NotifyDataSetChanged")
    public void selectAll() {
        selectedPositions.clear();
        int size = imageUrls.size();
        for (int i = 0; i < size; i++) {
            selectedPositions.add(i);
        }
        notifyDataSetChanged();
        notifySelectionChanged();
    }

    @SuppressLint("NotifyDataSetChanged")
    public void deselectAll() {
        selectedPositions.clear();
        notifyDataSetChanged();
        notifySelectionChanged();
    }

    public boolean isAllSelected() {
        return !imageUrls.isEmpty() && selectedPositions.size() == imageUrls.size();
    }

    public int getSelectedCount() {
        return selectedPositions.size();
    }

    @SuppressWarnings("unused")
    public int getTotalCount() {
        return imageUrls.size();
    }

    public List<String> getSelectedUrls() {
        List<Integer> sortedPositions = new ArrayList<>(selectedPositions);
        Collections.sort(sortedPositions);
        List<String> selected = new ArrayList<>();
        for (int pos : sortedPositions) {
            if (pos >= 0 && pos < imageUrls.size()) {
                selected.add(imageUrls.get(pos));
            }
        }
        return selected;
    }

    public List<Integer> getSelectedIndices() {
        List<Integer> sortedPositions = new ArrayList<>(selectedPositions);
        Collections.sort(sortedPositions);
        return sortedPositions;
    }

    private void togglePosition(int position) {
        if (selectedPositions.contains(position)) {
            selectedPositions.remove(position);
        } else {
            selectedPositions.add(position);
        }
        notifyItemChanged(position);
        notifySelectionChanged();
    }

    private void notifySelectionChanged() {
        if (listener != null) {
            listener.onSelectionChanged(selectedPositions.size(), imageUrls.size());
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_image_select, parent, false);
        return new ViewHolder(view);
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String url = imageUrls.get(position);
        boolean isSelected = selectedPositions.contains(position);

        holder.indexBadge.setText("" + (position + 1));
        holder.checkBox.setChecked(isSelected);
        holder.unselectedOverlay.setVisibility(isSelected ? View.GONE : View.VISIBLE);

        int strokeColor = ContextCompat.getColor(context, isSelected ? R.color.tik_brand : R.color.line_divider);
        int strokeWidth = (int) (isSelected ? 2 * context.getResources().getDisplayMetrics().density : 1 * context.getResources().getDisplayMetrics().density);
        holder.card.setStrokeColor(ColorStateList.valueOf(strokeColor));
        holder.card.setStrokeWidth(strokeWidth);

        Glide.with(context)
                .load(url)
                .centerCrop()
                .placeholder(R.drawable.bg_input)
                .into(holder.imageView);

        holder.card.setOnClickListener(v -> togglePosition(holder.getBindingAdapterPosition()));
        holder.zoomButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onImageZoomRequested(url);
            }
        });
    }

    @Override
    public int getItemCount() {
        return imageUrls.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final ImageView imageView;
        final View unselectedOverlay;
        final TextView indexBadge;
        final CheckBox checkBox;
        final TextView zoomButton;

        ViewHolder(View itemView) {
            super(itemView);
            card = (MaterialCardView) itemView;
            imageView = itemView.findViewById(R.id.itemImageView);
            unselectedOverlay = itemView.findViewById(R.id.unselectedOverlay);
            indexBadge = itemView.findViewById(R.id.itemIndexBadge);
            checkBox = itemView.findViewById(R.id.itemCheckBox);
            zoomButton = itemView.findViewById(R.id.itemZoomButton);
        }
    }
}
