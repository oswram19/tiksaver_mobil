package com.oswram.tiksaver_mobil;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.app.DownloadManager;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import android.content.BroadcastReceiver;

public class MainActivity extends AppCompatActivity {
    private EditText urlInput;
    private ImageView clearButton;
    private androidx.appcompat.widget.SwitchCompat autoPasteSwitch;
    private TextView pasteButton;
    private TextView downloadButton;
    private TextView downloadVideoButton;
    private TextView downloadAudioButton;
    private TextView statusText;
    private ImageView historyButton;
    private ProgressBar analysisProgressBar;
    private ImageView coverImageView;
    private TextView titleText;
    private TextView authorText;
    private TextView durationText;
    private TikTokDownloadViewModel viewModel;
    private final AndroidVideoDownloader videoDownloader = new AndroidVideoDownloader();
    private final Set<Long> pendingDownloadIds = new HashSet<>();
    private final Map<Long, String> pendingDownloadFolders = new HashMap<>();
    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private VideoInfo currentVideoInfo;
    private boolean isLoading;
    private boolean isDownloadInProgress;
    private boolean isCompletedProgressVisible;
    private long activeDownloadId = -1L;
    private String activeDownloadKind = "archivo";
    private boolean isDownloadReceiverRegistered;
    private BroadcastReceiver downloadReceiver;
    private String lastDetectedUrl = "";
    private final Runnable downloadProgressRunnable = this::updateDownloadProgress;
    private final Runnable hideCompletedProgressRunnable = () -> {
        isCompletedProgressVisible = false;
        refreshProgressBarState();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        urlInput = findViewById(R.id.urlInput);
        clearButton = findViewById(R.id.clearButton);
        autoPasteSwitch = findViewById(R.id.autoPasteSwitch);
        pasteButton = findViewById(R.id.pasteButton);
        downloadButton = findViewById(R.id.downloadButton);
        downloadVideoButton = findViewById(R.id.downloadVideoButton);
        downloadAudioButton = findViewById(R.id.downloadAudioButton);
        statusText = findViewById(R.id.statusText);
        analysisProgressBar = findViewById(R.id.analysisProgressBar);
        coverImageView = findViewById(R.id.coverImageView);
        titleText = findViewById(R.id.titleText);
        authorText = findViewById(R.id.authorText);
        durationText = findViewById(R.id.durationText);
        historyButton = findViewById(R.id.historyButton);
        downloadButton.setText("Analizar");
        downloadReceiver = createDownloadReceiver();

        viewModel = new ViewModelProvider(this).get(TikTokDownloadViewModel.class);
        observeViewModel();

        urlInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearButton.setVisibility(s.length() > 0 ? ImageView.VISIBLE : ImageView.GONE);
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {}
        });

        clearButton.setOnClickListener(view -> {
            if (isLoading) {
                viewModel.cancelAnalysis();
            }
            urlInput.setText("");
            setVideoInfo(null);
            setStatus("Listo para descargar.", false);
        });

        pasteButton.setOnClickListener(view -> pasteFromClipboard());
        downloadButton.setOnClickListener(view -> analyzeVideo());
        downloadVideoButton.setOnClickListener(view -> startPrimaryDownload());
        downloadAudioButton.setOnClickListener(view -> startAudioDownload());
        historyButton.setOnClickListener(view -> {
            Intent intent = new Intent(this, HistoryActivity.class);
            startActivity(intent);
        });

        boolean autoPasteEnabled = getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                .getBoolean("auto_paste_enabled", true);
        autoPasteSwitch.setChecked(autoPasteEnabled);
        autoPasteSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            getSharedPreferences("tiksave_prefs", MODE_PRIVATE)
                    .edit()
                    .putBoolean("auto_paste_enabled", isChecked)
                    .apply();
            if (isChecked) {
                checkClipboardForUrl();
            }
        });

        setLoading(false);
        setVideoInfo(null);

        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (autoPasteSwitch.isChecked()) {
            checkClipboardForUrl();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerDownloadReceiver();
    }

    @Override
    protected void onStop() {
        stopDownloadProgressTracking();
        unregisterDownloadReceiver();
        super.onStop();
    }

    private void pasteFromClipboard() {
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData primaryClip = clipboardManager != null ? clipboardManager.getPrimaryClip() : null;

        if (primaryClip == null || primaryClip.getItemCount() == 0) {
            setStatus("El portapapeles no contiene texto.", true);
            return;
        }

        CharSequence clipboardText = primaryClip.getItemAt(0).coerceToText(this);

        if (clipboardText == null || clipboardText.toString().trim().isEmpty()) {
            setStatus("El portapapeles no contiene texto.", true);
            return;
        }

        String text = clipboardText.toString().trim();
        String extractedUrl = extractUrl(text);
        
        if (extractedUrl.isEmpty()) {
            setStatus("No se encontró un enlace válido en el portapapeles.", true);
            return;
        }

        urlInput.setText(extractedUrl);
        urlInput.setSelection(urlInput.getText().length());
        setStatus("Enlace detectado. Pulsa Analizar para continuar.", false);
    }

    private void checkClipboardForUrl() {
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboardManager == null || !clipboardManager.hasPrimaryClip()) {
            return;
        }

        ClipData primaryClip = clipboardManager.getPrimaryClip();
        if (primaryClip == null || primaryClip.getItemCount() == 0) {
            return;
        }

        CharSequence clipboardText = primaryClip.getItemAt(0).coerceToText(this);
        if (clipboardText == null) {
            return;
        }

        String text = clipboardText.toString().trim();
        String extractedUrl = extractUrl(text);

        if (!extractedUrl.isEmpty() && TikTokUrlValidator.isTikTokUrl(extractedUrl)) {
            if (!extractedUrl.equals(lastDetectedUrl)) {
                lastDetectedUrl = extractedUrl;
                urlInput.setText(extractedUrl);
                urlInput.setSelection(urlInput.getText().length());
                setStatus("Enlace de TikTok detectado automáticamente.", false);
                analyzeVideo();
            }
        }
    }

    private void handleIntent(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) {
            return;
        }

        String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
        if (sharedText != null && !sharedText.trim().isEmpty()) {
            String extractedUrl = extractUrl(sharedText);
            if (!extractedUrl.isEmpty() && TikTokUrlValidator.isTikTokUrl(extractedUrl)) {
                urlInput.setText(extractedUrl);
                urlInput.setSelection(urlInput.getText().length());
                setStatus("Enlace compartido cargado.", false);
                analyzeVideo();
            }
        }
    }

    private String extractUrl(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        // Basic URL extraction
        int startIndex = text.indexOf("http");
        if (startIndex < 0) {
            return "";
        }
        int endIndex = text.indexOf(" ", startIndex);
        if (endIndex < 0) {
            endIndex = text.length();
        }
        return text.substring(startIndex, endIndex).trim();
    }

    private void analyzeVideo() {
        if (isLoading) {
            viewModel.cancelAnalysis();
            return;
        }
        hideKeyboard();
        viewModel.analyzeVideo(urlInput.getText().toString());
    }

    private void setLoading(boolean isLoading) {
        this.isLoading = isLoading;
        urlInput.setEnabled(!isLoading);
        pasteButton.setEnabled(!isLoading);
        clearButton.setEnabled(true);
        downloadButton.setEnabled(true);
        downloadButton.setText(isLoading ? "Cancelar" : "Analizar");
        refreshProgressBarState();
        updateDownloadButtons();
    }

    private void setStatus(String message, boolean isError) {
        statusText.setText(message);
        statusText.setTextColor(ContextCompat.getColor(this, isError ? R.color.status_error : R.color.status_normal));
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, this::setLoading);
        viewModel.getStatusMessage().observe(this, uiMessage -> {
            if (uiMessage != null) {
                setStatus(uiMessage.getText(), uiMessage.isError());
            }
        });
        viewModel.getVideoInfo().observe(this, this::setVideoInfo);
    }

    private void setVideoInfo(VideoInfo info) {
        currentVideoInfo = info;

        if (info == null) {
            titleText.setText("");
            authorText.setText("");
            durationText.setText("");
            coverImageView.setImageDrawable(null);
            downloadVideoButton.setText("Descargar video");
            updateDownloadButtons();
            return;
        }

        titleText.setText(info.getTitle());
        authorText.setText(info.getAuthorName() == null || info.getAuthorName().trim().isEmpty()
                ? "Autor: no disponible"
                : "Autor: " + info.getAuthorName());
        durationText.setText(formatDuration(info.getDurationSeconds()));

        String coverUrl = info.getThumbnailUrl();
        if (coverUrl == null || coverUrl.trim().isEmpty()) {
            coverImageView.setImageDrawable(null);
        } else {
            Glide.with(this).load(coverUrl).into(coverImageView);
        }

        if (info.isSlideshow()) {
            downloadVideoButton.setText("Descargar imágenes");
        } else {
            downloadVideoButton.setText("Descargar video");
        }

        updateDownloadButtons();
    }

    private String formatDuration(Integer durationSeconds) {
        if (durationSeconds == null || durationSeconds < 0) {
            return "Duración: no disponible";
        }
        int minutes = durationSeconds / 60;
        int seconds = durationSeconds % 60;
        return String.format(Locale.US, "Duración: %02d:%02d", minutes, seconds);
    }

    private void updateDownloadButtons() {
        boolean hasImages = currentVideoInfo != null && hasHttpsImages(currentVideoInfo.getImageUrls());
        boolean hasVideoUrl = currentVideoInfo != null && !currentVideoInfo.isSlideshow() && isHttpsUrl(currentVideoInfo.getVideoUrl());
        boolean hasAudioUrl = currentVideoInfo != null && !currentVideoInfo.isSlideshow() && isHttpsUrl(currentVideoInfo.getAudioUrl());
        boolean allowDownloads = !isLoading && !isDownloadInProgress;

        downloadVideoButton.setEnabled(allowDownloads && (hasVideoUrl || hasImages));
        downloadAudioButton.setEnabled(allowDownloads && hasAudioUrl);
        downloadVideoButton.setAlpha(downloadVideoButton.isEnabled() ? 1f : 0.65f);
        downloadAudioButton.setAlpha(downloadAudioButton.isEnabled() ? 1f : 0.65f);
    }

    private void startPrimaryDownload() {
        if (currentVideoInfo != null && currentVideoInfo.isSlideshow()) {
            downloadAllImages(currentVideoInfo.getImageUrls());
            return;
        }

        startVideoDownload();
    }

    private void startVideoDownload() {
        if (currentVideoInfo == null) {
            setStatus("Primero analiza un enlace de TikTok.", true);
            return;
        }

        try {
            long downloadId = videoDownloader.downloadVideo(this, currentVideoInfo.getVideoUrl(), currentVideoInfo.getTitle());
            pendingDownloadIds.add(downloadId);
            pendingDownloadFolders.put(downloadId, "Descargas");
            startDownloadProgressTracking(downloadId, "video");
            setStatus("Descarga de video iniciada. Revisa las notificaciones.", false);
        } catch (IllegalArgumentException | IllegalStateException error) {
            setStatus(error.getMessage() == null ? "No se pudo iniciar la descarga de video." : error.getMessage(), true);
        }
    }

    private void downloadAllImages(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            setStatus("No hay imágenes disponibles para descargar.", true);
            return;
        }

        DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) {
            setStatus("DownloadManager no está disponible en este dispositivo.", true);
            return;
        }

        int startedDownloads = 0;
        String timestamp = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new java.util.Date());

        for (int index = 0; index < imageUrls.size(); index++) {
            String imageUrl = normalizeUrlCandidate(imageUrls.get(index));
            if (!isHttpsUrl(imageUrl)) {
                continue;
            }

            String fileName = "TikTok_Image_" + timestamp + "_" + String.format(Locale.US, "%02d", index + 1) + ".jpg";
            try {
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(imageUrl))
                        .setAllowedOverMetered(true)
                        .setAllowedOverRoaming(false)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_PICTURES, "TikSave/" + fileName)
                        .setMimeType("image/jpeg");
                request.setTitle(fileName);
                request.setDescription("Descargando en Pictures/TikSave");

                long downloadId = downloadManager.enqueue(request);
                pendingDownloadIds.add(downloadId);
                pendingDownloadFolders.put(downloadId, "Pictures/TikSave");
                startedDownloads++;
            } catch (IllegalArgumentException error) {
                // Continue with the remaining HTTPS images if one URL cannot be enqueued.
            }
        }

        if (startedDownloads == 0) {
            setStatus("No se encontraron imágenes HTTPS válidas para descargar.", true);
            return;
        }

        setStatus("Descarga de imágenes iniciada en Pictures/TikSave.", false);
    }

    private void startAudioDownload() {
        if (currentVideoInfo == null) {
            setStatus("Primero analiza un enlace de TikTok.", true);
            return;
        }

        try {
            long downloadId = videoDownloader.downloadAudio(this, currentVideoInfo.getAudioUrl(), currentVideoInfo.getTitle());
            pendingDownloadIds.add(downloadId);
            pendingDownloadFolders.put(downloadId, "Descargas");
            startDownloadProgressTracking(downloadId, "audio");
            setStatus("Descarga de audio iniciada. Revisa las notificaciones.", false);
        } catch (IllegalArgumentException | IllegalStateException error) {
            setStatus(error.getMessage() == null ? "No se pudo iniciar la descarga de audio." : error.getMessage(), true);
        }
    }

    private BroadcastReceiver createDownloadReceiver() {
        return new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || !DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) {
                    return;
                }

                long downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
                if (downloadId < 0 || !pendingDownloadIds.contains(downloadId)) {
                    return;
                }

                handleDownloadCompleted(downloadId);
            }
        };
    }

    private void registerDownloadReceiver() {
        if (isDownloadReceiverRegistered) {
            return;
        }

        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(downloadReceiver, filter);
        }
        isDownloadReceiverRegistered = true;
    }

    private void unregisterDownloadReceiver() {
        if (!isDownloadReceiverRegistered) {
            return;
        }

        unregisterReceiver(downloadReceiver);
        isDownloadReceiverRegistered = false;
    }

    private void handleDownloadCompleted(long downloadId) {
        pendingDownloadIds.remove(downloadId);
        String downloadFolder = pendingDownloadFolders.remove(downloadId);
        DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) {
            if (downloadId == activeDownloadId) {
                stopDownloadProgressTracking();
            }
            setStatus("No se pudo verificar el estado de la descarga.", true);
            return;
        }

        DownloadManager.Query query = new DownloadManager.Query().setFilterById(downloadId);
        try (Cursor cursor = downloadManager.query(query)) {
            if (cursor == null || !cursor.moveToFirst()) {
                setStatus("No se encontró la descarga finalizada.", true);
                return;
            }

            int statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            if (statusColumn < 0) {
                setStatus("No se pudo leer el estado de la descarga.", true);
                return;
            }

            int status = cursor.getInt(statusColumn);
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                if (downloadId == activeDownloadId) {
                    showCompletedProgress();
                }
                setStatus("Descarga completada en " + (downloadFolder == null ? "la carpeta indicada" : downloadFolder) + ".", false);
            } else if (status == DownloadManager.STATUS_FAILED) {
                int reasonColumn = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                int reason = reasonColumn >= 0 ? cursor.getInt(reasonColumn) : 0;
                if (downloadId == activeDownloadId) {
                    stopDownloadProgressTracking();
                }
                setStatus("La descarga falló (" + mapDownloadReason(reason) + ").", true);
            }
        }
    }

    private String mapDownloadReason(int reason) {
        switch (reason) {
            case DownloadManager.ERROR_INSUFFICIENT_SPACE:
                return "espacio insuficiente en el dispositivo";
            case DownloadManager.ERROR_CANNOT_RESUME:
                return "la descarga no se puede reanudar";
            case DownloadManager.ERROR_DEVICE_NOT_FOUND:
                return "no se encuentra el almacenamiento (SD o USB)";
            case DownloadManager.ERROR_FILE_ALREADY_EXISTS:
                return "el archivo ya existe en la carpeta";
            case DownloadManager.ERROR_FILE_ERROR:
                return "error al escribir el archivo";
            case DownloadManager.ERROR_HTTP_DATA_ERROR:
                return "error de red: datos HTTP corruptos";
            case DownloadManager.ERROR_TOO_MANY_REDIRECTS:
                return "demasiadas redirecciones del servidor";
            case DownloadManager.ERROR_UNHANDLED_HTTP_CODE:
                return "el servidor devolvió un código no soportado";
            case DownloadManager.ERROR_UNKNOWN:
                return "error desconocido en el sistema";
            default:
                if (reason >= 400 && reason < 500) {
                    return "error del servidor o enlace inválido (HTTP " + reason + ")";
                } else if (reason >= 500) {
                    return "el servidor de TikTok falló (HTTP " + reason + ")";
                }
                return "error inesperado (código " + reason + "). Revisa tu conexión.";
        }
    }

    private boolean isHttpsUrl(String url) {
        String normalizedUrl = normalizeUrlCandidate(url);
        if (normalizedUrl.isEmpty()) {
            return false;
        }
        Uri uri = Uri.parse(normalizedUrl);
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && !uri.getHost().isEmpty();
    }

    private boolean hasHttpsImages(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return false;
        }

        for (String imageUrl : imageUrls) {
            if (isHttpsUrl(imageUrl)) {
                return true;
            }
        }

        return false;
    }

    private String normalizeUrlCandidate(String value) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) {
            return "";
        }
        return normalized
                .replace("\\/", "/")
                .replace("\\u002F", "/")
                .replace("\\u0026", "&")
                .replace("&amp;", "&");
    }

    private void hideKeyboard() {
        InputMethodManager inputMethodManager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);

        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(urlInput.getWindowToken(), 0);
        }
    }

    private void startDownloadProgressTracking(long downloadId, String kind) {
        progressHandler.removeCallbacks(hideCompletedProgressRunnable);
        activeDownloadId = downloadId;
        activeDownloadKind = kind;
        isDownloadInProgress = true;
        isCompletedProgressVisible = false;
        analysisProgressBar.setIndeterminate(false);
        analysisProgressBar.setProgress(0);
        refreshProgressBarState();
        updateDownloadButtons();
        progressHandler.removeCallbacks(downloadProgressRunnable);
        progressHandler.post(downloadProgressRunnable);
        setStatus("Descargando " + kind + "... 0%", false);
    }

    private void stopDownloadProgressTracking() {
        isDownloadInProgress = false;
        isCompletedProgressVisible = false;
        activeDownloadId = -1L;
        progressHandler.removeCallbacks(downloadProgressRunnable);
        progressHandler.removeCallbacks(hideCompletedProgressRunnable);
        refreshProgressBarState();
        updateDownloadButtons();
    }

    private void showCompletedProgress() {
        isDownloadInProgress = false;
        isCompletedProgressVisible = true;
        activeDownloadId = -1L;
        progressHandler.removeCallbacks(downloadProgressRunnable);
        analysisProgressBar.setIndeterminate(false);
        analysisProgressBar.setProgress(100, true);
        refreshProgressBarState();
        updateDownloadButtons();
        progressHandler.removeCallbacks(hideCompletedProgressRunnable);
        progressHandler.postDelayed(hideCompletedProgressRunnable, 1200L);
    }

    private void updateDownloadProgress() {
        if (!isDownloadInProgress || activeDownloadId < 0) {
            return;
        }

        DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) {
            stopDownloadProgressTracking();
            return;
        }

        DownloadManager.Query query = new DownloadManager.Query().setFilterById(activeDownloadId);
        try (Cursor cursor = downloadManager.query(query)) {
            if (cursor == null || !cursor.moveToFirst()) {
                stopDownloadProgressTracking();
                return;
            }

            int statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            if (statusColumn < 0) {
                stopDownloadProgressTracking();
                return;
            }

            int status = cursor.getInt(statusColumn);
            if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PAUSED || status == DownloadManager.STATUS_PENDING) {
                int downloadedColumn = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                int totalColumn = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                if (downloadedColumn >= 0 && totalColumn >= 0) {
                    long downloaded = cursor.getLong(downloadedColumn);
                    long total = cursor.getLong(totalColumn);
                    if (downloaded >= 0L && total > 0L) {
                        int progress = (int) Math.floor((downloaded * 100.0d) / total);
                        progress = Math.max(0, Math.min(99, progress));
                        analysisProgressBar.setIndeterminate(false);
                        analysisProgressBar.setProgress(progress, true);
                        setStatus("Descargando " + activeDownloadKind + "... " + progress + "% ("
                                + formatBytes(downloaded) + " / " + formatBytes(total) + ")", false);
                    } else {
                        analysisProgressBar.setIndeterminate(true);
                        setStatus("Descargando " + activeDownloadKind + "...", false);
                    }
                }
                progressHandler.postDelayed(downloadProgressRunnable, 250L);
                return;
            }

            if (status == DownloadManager.STATUS_SUCCESSFUL || status == DownloadManager.STATUS_FAILED) {
                handleDownloadCompleted(activeDownloadId);
                return;
            }

            progressHandler.postDelayed(downloadProgressRunnable, 250L);
        }
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0d);
        }
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0d * 1024.0d));
    }

    private void refreshProgressBarState() {
        if (isLoading) {
            analysisProgressBar.setIndeterminate(true);
            analysisProgressBar.setVisibility(ProgressBar.VISIBLE);
            return;
        }

        if (isDownloadInProgress || isCompletedProgressVisible) {
            analysisProgressBar.setVisibility(ProgressBar.VISIBLE);
            return;
        }

        analysisProgressBar.setVisibility(ProgressBar.GONE);
    }
}
