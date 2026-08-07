package com.oswram.tiksaver_mobil;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class BackendVideoDownloader {
    private static final Pattern CONTENT_DISPOSITION_FILENAME = Pattern.compile("(?:filename\\*=UTF-8''|filename=)(?:\"([^\"]+)\"|([^;]+))", Pattern.CASE_INSENSITIVE);
    private final String baseUrl;

    BackendVideoDownloader(String baseUrl) {
        this.baseUrl = baseUrl != null ? baseUrl.trim() : "";
    }

    DownloadedFile download(String videoUrl) throws Exception {
        if (baseUrl.isEmpty()) {
            throw new IOException("No hay servidor propio configurado para procesar enlaces protegidos.");
        }

        HttpURLConnection connection = null;

        try {
            URL endpoint = new URL(baseUrl + "/api/download");
            connection = (HttpURLConnection) endpoint.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(180000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Accept", "video/mp4,video/*,application/octet-stream,*/*;q=0.8");
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");

            JSONObject payload = new JSONObject();
            payload.put("url", videoUrl);
            payload.put("format", "mp4-compatible");

            try (OutputStream outputStream = connection.getOutputStream()) {
                outputStream.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            int statusCode = connection.getResponseCode();
            if (statusCode < 200 || statusCode >= 300) {
                String errorBody = readErrorBody(connection);
                throw new IOException(errorBody.isEmpty()
                        ? "El servidor propio no pudo procesar el video."
                        : errorBody);
            }

            String contentType = connection.getContentType();
            String contentDisposition = connection.getHeaderField("Content-Disposition");
            String fileName = getSuggestedFileName(contentDisposition);
            String mimeType = contentType != null ? contentType : "video/mp4";
            byte[] fileBytes = readResponseBytes(connection);

            if (fileBytes.length == 0) {
                throw new IOException("El servidor propio devolvió un archivo vacío.");
            }

            return new DownloadedFile(fileName, mimeType, fileBytes);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private byte[] readResponseBytes(HttpURLConnection connection) throws IOException {
        try (InputStream inputStream = new BufferedInputStream(connection.getInputStream());
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            return outputStream.toByteArray();
        }
    }

    private String readErrorBody(HttpURLConnection connection) throws IOException {
        InputStream errorStream = connection.getErrorStream();

        if (errorStream == null) {
            return "";
        }

        try (InputStream inputStream = new BufferedInputStream(errorStream);
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            String body = outputStream.toString(StandardCharsets.UTF_8.name());
            try {
                JSONObject errorJson = new JSONObject(body);
                return errorJson.optString("error", body);
            } catch (Exception ignored) {
                return body;
            }
        }
    }

    private String getSuggestedFileName(String contentDisposition) {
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

        return String.format(Locale.US, "video-tiktok-%d.mp4", System.currentTimeMillis());
    }
}
