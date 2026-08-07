package com.oswram.tiksaver_mobil;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class VideoDownloader {
    private static final Pattern CONTENT_DISPOSITION_FILENAME = Pattern.compile("(?:filename\\*=UTF-8''|filename=)(?:\"([^\"]+)\"|([^;]+))", Pattern.CASE_INSENSITIVE);
    private final TikTokVideoResolver tiktokVideoResolver = new TikTokVideoResolver();
    private final RapidApiTikTokResolver rapidApiTikTokResolver = new RapidApiTikTokResolver(
            BuildConfig.RAPIDAPI_TIKTOK_URL,
            BuildConfig.RAPIDAPI_TIKTOK_HOST,
            BuildConfig.RAPIDAPI_TIKTOK_KEY
    );
    private final BackendVideoDownloader backendVideoDownloader = new BackendVideoDownloader(BuildConfig.TIKSAVE_API_BASE_URL);

    DownloadedFile download(String videoUrl) throws Exception {
        try {
            return downloadDirect(videoUrl);
        } catch (IOException error) {
            if (!TikTokUrlValidator.isTikTokUrl(videoUrl)) {
                throw error;
            }

            try {
                String mediaUrl = tiktokVideoResolver.resolve(videoUrl);
                return downloadDirect(mediaUrl);
            } catch (IOException directTikTokError) {
                try {
                    String rapidApiMediaUrl = rapidApiTikTokResolver.resolve(videoUrl);
                    return downloadDirect(rapidApiMediaUrl);
                } catch (Exception rapidApiError) {
                    if (rapidApiTikTokResolver.isConfigured()) {
                        String message = rapidApiError.getMessage();
                        throw new IOException(message != null && !message.isEmpty()
                                ? "RapidAPI falló: " + message
                                : "RapidAPI no pudo procesar el video.", rapidApiError);
                    }

                    return backendVideoDownloader.download(videoUrl);
                }
            }
        }
    }

    private DownloadedFile downloadDirect(String videoUrl) throws IOException {
        HttpURLConnection connection = null;

        try {
            URL endpoint = new URL(videoUrl);
            connection = (HttpURLConnection) endpoint.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(180000);
            connection.setRequestProperty("Accept", "video/mp4,video/*,application/octet-stream,*/*;q=0.8");
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36");
            connection.setRequestProperty("Accept-Language", "es-US,es;q=0.9,en-US;q=0.8,en;q=0.7");
            connection.setRequestProperty("Referer", "https://www.tiktok.com/");

            int statusCode = connection.getResponseCode();

            if (statusCode < 200 || statusCode >= 300) {
                throw new IOException("No se pudo acceder al recurso. Verifica que el enlace sea público.");
            }

            String contentType = connection.getContentType();
            if (!isVideoResponse(contentType)) {
                throw new IOException("TikTok devolvió una miniatura o una página, no el archivo de video.");
            }

            String contentDisposition = connection.getHeaderField("Content-Disposition");
            String fileName = getSuggestedFileName(videoUrl, contentType, contentDisposition);
            String mimeType = contentType != null ? contentType : "video/mp4";
            byte[] fileBytes = readResponseBytes(connection);

            if (fileBytes.length == 0) {
                throw new IOException("El recurso devolvió un archivo vacío.");
            }

            return new DownloadedFile(fileName, mimeType, fileBytes);
        } catch (IOException error) {
            String message = error.getMessage();
            boolean looksLikeConnectionError = message != null
                    && (message.contains("ECONNREFUSED") || message.contains("failed to connect") || message.contains("Unable to resolve host"));

            if (looksLikeConnectionError) {
                throw new IOException("No se pudo conectar. Verifica la URL o tu conexión.", error);
            }

            throw error;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private byte[] readResponseBytes(HttpURLConnection connection) throws IOException {
        try (InputStream inputStream = new BufferedInputStream(connection.getInputStream());
             ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                byteArrayOutputStream.write(buffer, 0, bytesRead);
            }

            return byteArrayOutputStream.toByteArray();
        }
    }

    private boolean isVideoResponse(String contentType) {
        if (contentType == null) {
            return true;
        }

        String normalizedType = contentType.toLowerCase(Locale.US);
        return normalizedType.startsWith("video/")
                || normalizedType.contains("application/octet-stream")
                || normalizedType.contains("binary/octet-stream");
    }

    private String getSuggestedFileName(String videoUrl, String contentType, String contentDisposition) {
        if (contentDisposition != null) {
            Matcher matcher = CONTENT_DISPOSITION_FILENAME.matcher(contentDisposition);
            if (matcher.find()) {
                String encodedName = matcher.group(1);
                if (encodedName == null) {
                    encodedName = matcher.group(2);
                }
                if (encodedName != null && !encodedName.trim().isEmpty()) {
                    return encodedName.trim();
                }
            }
        }

        String path = URI.create(videoUrl).getPath();
        if (path != null && !path.isEmpty()) {
            String fileName = path.substring(path.lastIndexOf('/') + 1);
            if (!fileName.isEmpty() && fileName.contains(".")) {
                return fileName;
            }
        }

        if (contentType != null && contentType.toLowerCase(Locale.US).contains("video/mp4")) {
            return "video-tiktok.mp4";
        }

        return "video-tiktok.bin";
    }
}
