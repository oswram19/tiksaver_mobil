package com.oswram.tiksaver_mobil;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class HistoryActivity extends AppCompatActivity {
    private HistoryAdapter adapter;
    private View emptyState;
    private final List<DownloadedVideo> allItems = new ArrayList<>();
    private DownloadedVideo.MediaType currentFilter = null; // null = ALL

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        RecyclerView recyclerView = findViewById(R.id.historyRecyclerView);
        emptyState = findViewById(R.id.emptyState);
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

    private void loadHistory() {
        allItems.clear();
        queryMediaCollection(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                DownloadedVideo.MediaType.VIDEO,
                "video/*"
        );
        queryMediaCollection(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                DownloadedVideo.MediaType.IMAGE,
                "image/*"
        );
        queryMediaCollection(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                DownloadedVideo.MediaType.AUDIO,
                "audio/*"
        );

        allItems.sort((a, b) -> Long.compare(b.getDateAdded(), a.getDateAdded()));
        applyFilter();
    }

    private void queryMediaCollection(Uri collection, DownloadedVideo.MediaType mediaType, String defaultMimeType) {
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
                    String name = cursor.getString(nameColumn);
                    long size = cursor.getLong(sizeColumn);
                    long dateAdded = cursor.getLong(dateColumn);
                    String rawMimeType = mimeColumn >= 0 ? cursor.getString(mimeColumn) : null;
                    String mimeType = (rawMimeType == null || rawMimeType.trim().isEmpty())
                            ? defaultMimeType
                            : rawMimeType;

                    Uri contentUri = ContentUris.withAppendedId(collection, id);
                    allItems.add(new DownloadedVideo(contentUri, name, size, dateAdded, mediaType, mimeType));
                } while (cursor.moveToNext());
            }
        } catch (Exception ignored) {
        }
    }

    private void applyFilter() {
        List<DownloadedVideo> filtered = new ArrayList<>();
        for (DownloadedVideo item : allItems) {
            if (currentFilter == null || item.getMediaType() == currentFilter) {
                filtered.add(item);
            }
        }
        adapter.setVideos(filtered);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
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
            int deleted = getContentResolver().delete(item.getUri(), null, null);
            if (deleted > 0) {
                allItems.remove(item);
                applyFilter();
                Toast.makeText(this, "Archivo eliminado del historial.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "No se pudo eliminar el archivo.", Toast.LENGTH_SHORT).show();
            }
        } catch (SecurityException e) {
            Toast.makeText(this, "El sistema requiere permiso adicional para borrar este archivo.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error al eliminar el archivo.", Toast.LENGTH_SHORT).show();
        }
    }
}
