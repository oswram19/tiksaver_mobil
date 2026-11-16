package com.oswram.tiksaver_mobil;

import android.content.ContentUris;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HistoryActivity extends AppCompatActivity {
    private static final String PREFS_HISTORY = "tiksave_history_prefs";
    private static final String KEY_HIDDEN_URIS = "hidden_uris";

    private HistoryAdapter adapter;
    private View emptyState;
    private TextView clearAllHistoryButton;
    private final List<DownloadedVideo> allItems = new ArrayList<>();
    private DownloadedVideo.MediaType currentFilter = null; // null = ALL

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        RecyclerView recyclerView = findViewById(R.id.historyRecyclerView);
        emptyState = findViewById(R.id.emptyState);
        clearAllHistoryButton = findViewById(R.id.clearAllHistoryButton);
        RadioGroup filterGroup = findViewById(R.id.historyFilterGroup);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter(new HistoryAdapter.OnVideoActionListener() {
            @Override
            public void onOpen(DownloadedVideo item) {
                openItem(item);
            }

            @Override
            public void onShare(DownloadedVideo item) {
                shareItem(item);
            }

            @Override
            public void onDelete(DownloadedVideo item) {
                deleteItem(item);
            }
        });
        recyclerView.setAdapter(adapter);

        clearAllHistoryButton.setOnClickListener(v -> confirmClearAllHistory());

        filterGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.filterVideosButton) {
                currentFilter = DownloadedVideo.MediaType.VIDEO;
            } else if (checkedId == R.id.filterImagesButton) {
                currentFilter = DownloadedVideo.MediaType.IMAGE;
            } else if (checkedId == R.id.filterAudioButton) {
                currentFilter = DownloadedVideo.MediaType.AUDIO;
            } else {
                currentFilter = null;
            }
            applyFilter();
        });

        loadHistory();
    }

    private Set<String> getHiddenUris() {
        SharedPreferences prefs = getSharedPreferences(PREFS_HISTORY, MODE_PRIVATE);
        Set<String> saved = prefs.getStringSet(KEY_HIDDEN_URIS, null);
        return saved == null ? new HashSet<>() : new HashSet<>(saved);
    }

    private void addHiddenUri(String uriString) {
        Set<String> hidden = getHiddenUris();
        hidden.add(uriString);
        getSharedPreferences(PREFS_HISTORY, MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_HIDDEN_URIS, hidden)
                .apply();
    }

    private void addHiddenUris(List<String> uriStrings) {
        Set<String> hidden = getHiddenUris();
        hidden.addAll(uriStrings);
        getSharedPreferences(PREFS_HISTORY, MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_HIDDEN_URIS, hidden)
                .apply();
    }

    private void loadHistory() {
        allItems.clear();
        Set<String> hiddenUris = getHiddenUris();

        queryMediaCollection(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                DownloadedVideo.MediaType.VIDEO,
                "video/*",
                hiddenUris
        );
        queryMediaCollection(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                DownloadedVideo.MediaType.IMAGE,
                "image/*",
                hiddenUris
        );
        queryMediaCollection(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                DownloadedVideo.MediaType.AUDIO,
                "audio/*",
                hiddenUris
        );

        allItems.sort((a, b) -> Long.compare(b.getDateAdded(), a.getDateAdded()));
        applyFilter();
    }

    private void queryMediaCollection(
            Uri collection,
            DownloadedVideo.MediaType mediaType,
            String defaultMimeType,
            Set<String> hiddenUris
    ) {
        String[] projection = {
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.MIME_TYPE
        };

        String selection = MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?";
        String[] selectionArgs = {"TikTok_%"};
        String sortOrder = MediaStore.MediaColumns.DATE_ADDED + " DESC";

        try (Cursor cursor = getContentResolver().query(collection, projection, selection, selectionArgs, sortOrder)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
                int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
                int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
                int dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED);
                int mimeColumn = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE);

                do {
                    long id = cursor.getLong(idColumn);
                    Uri contentUri = ContentUris.withAppendedId(collection, id);
                    if (hiddenUris.contains(contentUri.toString())) {
                        continue;
                    }

                    String name = cursor.getString(nameColumn);
                    long size = cursor.getLong(sizeColumn);
                    long dateAdded = cursor.getLong(dateColumn);
                    String rawMimeType = mimeColumn >= 0 ? cursor.getString(mimeColumn) : null;
                    String mimeType = (rawMimeType == null || rawMimeType.trim().isEmpty())
                            ? defaultMimeType
                            : rawMimeType;

                    allItems.add(new DownloadedVideo(contentUri, name, size, dateAdded, mediaType, mimeType));
                } while (cursor.moveToNext());
            }
        } catch (Exception ignored) {
        }
    }

    private List<DownloadedVideo> getFilteredItems() {
        List<DownloadedVideo> filtered = new ArrayList<>();
        for (DownloadedVideo item : allItems) {
            if (currentFilter == null || item.getMediaType() == currentFilter) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    private void applyFilter() {
        List<DownloadedVideo> filtered = getFilteredItems();
        adapter.setVideos(filtered);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (clearAllHistoryButton != null) {
            clearAllHistoryButton.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private void openItem(DownloadedVideo item) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(item.getUri(), item.getMimeType());
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Abrir archivo"));
        } catch (Exception e) {
            Toast.makeText(this, "No se encontró una app para abrir este archivo.", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareItem(DownloadedVideo item) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(item.getMimeType());
            intent.putExtra(Intent.EXTRA_STREAM, item.getUri());
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Compartir archivo"));
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo compartir este archivo.", Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteItem(DownloadedVideo item) {
        try {
            getContentResolver().delete(item.getUri(), null, null);
        } catch (Exception ignored) {
        }
        addHiddenUri(item.getUri().toString());
        allItems.remove(item);
        applyFilter();
        Toast.makeText(this, "Elemento eliminado del historial.", Toast.LENGTH_SHORT).show();
    }

    private void confirmClearAllHistory() {
        List<DownloadedVideo> toClear = getFilteredItems();
        if (toClear.isEmpty()) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("¿Borrar todo el historial?")
                .setMessage("Se eliminarán los " + toClear.size() + " elementos mostrados en esta categoría.")
                .setPositiveButton("Borrar todo", (dialog, which) -> {
                    List<String> urisToHide = new ArrayList<>();
                    for (DownloadedVideo item : toClear) {
                        try {
                            getContentResolver().delete(item.getUri(), null, null);
                        } catch (Exception ignored) {
                        }
                        urisToHide.add(item.getUri().toString());
                        allItems.remove(item);
                    }
                    addHiddenUris(urisToHide);
                    applyFilter();
                    Toast.makeText(this, "Historial borrado correctamente.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }
}
