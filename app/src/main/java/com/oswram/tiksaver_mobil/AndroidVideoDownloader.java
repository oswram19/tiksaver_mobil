package com.oswram.tiksaver_mobil;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;

import java.net.URI;
import java.net.URISyntaxException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AndroidVideoDownloader {

    public long downloadVideo(Context context, String videoUrl, String title) {
        String normalizedUrl = requireHttpsUrl(videoUrl, "video");
        String timestamp = getTimestamp();
        String fileName = sanitizeFileName("TikTok_" + timestamp + ".mp4");
        return enqueueDownload(context, normalizedUrl, fileName, "video/mp4", title);
    }

    public long downloadAudio(Context context, String audioUrl, String title) {
        String normalizedUrl = requireHttpsUrl(audioUrl, "audio");
        String timestamp = getTimestamp();
        String fileName = sanitizeFileName("TikTok_Audio_" + timestamp + ".mp3");
        return enqueueDownload(context, normalizedUrl, fileName, "audio/mpeg", title);
    }

    private long enqueueDownload(Context context, String url, String fileName, String mimeType, String title) {
        DownloadManager downloadManager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) {
            throw new IllegalStateException("DownloadManager no está disponible en este dispositivo.");
        }

        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url))
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(false)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    .setMimeType(mimeType);

            String safeTitle = sanitizeFileName(title == null ? "" : title.trim());
            request.setTitle(safeTitle.isEmpty() ? fileName : safeTitle);
            request.setDescription("Descargando en la carpeta Descargas");
            return downloadManager.enqueue(request);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("No se pudo iniciar la descarga. Revisa la URL.", error);
        }
    }

    private String requireHttpsUrl(String candidateUrl, String resourceName) {
        String normalized = normalizeUrlCandidate(candidateUrl);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("No hay URL de " + resourceName + " disponible.");
        }

        try {
            URI uri = new URI(normalized);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getHost().isEmpty()) {
                throw new IllegalArgumentException("La URL de " + resourceName + " no es HTTPS válida.");
            }
            return normalized;
        } catch (URISyntaxException error) {
            throw new IllegalArgumentException("La URL de " + resourceName + " no es válida.");
        }
    }

    private String getTimestamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
    }

    private String sanitizeFileName(String fileName) {
        String sanitized = fileName.replaceAll("[\\\\/:*?\"<>|\\n\\r\\t]+", "_").trim();
        return sanitized.isEmpty() ? "TikTok_" + getTimestamp() + ".mp4" : sanitized;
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
}
