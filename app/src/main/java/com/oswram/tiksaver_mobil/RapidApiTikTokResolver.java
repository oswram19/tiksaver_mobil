package com.oswram.tiksaver_mobil;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class RapidApiTikTokResolver {
    private final String apiUrl;
    private final String apiHost;
    private final String apiKey;

    RapidApiTikTokResolver(String apiUrl, String apiHost, String apiKey) {
        this.apiUrl = apiUrl != null ? apiUrl.trim() : "";
        this.apiHost = apiHost != null ? apiHost.trim() : "";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
    }

    boolean isConfigured() {
        return !apiUrl.isEmpty() && !apiHost.isEmpty() && !apiKey.isEmpty();
    }

    String resolve(String videoUrl) throws Exception {
        if (!isConfigured()) {
            throw new IOException("RapidAPI no está configurado.");
        }

        HttpURLConnection connection = null;

        try {
            String endpointUrl = apiUrl
                    + "?url=" + URLEncoder.encode(videoUrl, StandardCharsets.UTF_8.name())
                    + "&format=json";
            URL endpoint = new URL(endpointUrl);
            connection = (HttpURLConnection) endpoint.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(60000);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("x-rapidapi-host", apiHost);
            connection.setRequestProperty("x-rapidapi-key", apiKey);

            int statusCode = connection.getResponseCode();
            String body = readBody(statusCode >= 200 && statusCode < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());

            if (statusCode < 200 || statusCode >= 300) {
                throw new IOException(parseApiError(body, statusCode));
            }

            String mediaUrl = findVideoUrl(new JSONObject(body));
            if (mediaUrl == null || mediaUrl.isEmpty()) {
                throw new IOException("RapidAPI no devolvió una URL de video en la respuesta.");
            }

            return mediaUrl;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String readBody(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }

        try (InputStream inputStream = new BufferedInputStream(stream);
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            return outputStream.toString(StandardCharsets.UTF_8.name());
        }
    }

    private String parseApiError(String body, int statusCode) {
        try {
            JSONObject errorJson = new JSONObject(body);
            String message = errorJson.optString("message",
                    errorJson.optString("error", ""));
            if (!message.isEmpty()) {
                return message;
            }
        } catch (JSONException ignored) {
        }

        return "RapidAPI no pudo procesar el video. Código HTTP " + statusCode + ".";
    }

    private String findVideoUrl(Object value) throws JSONException {
        return findVideoUrl(value, "");
    }

    private String findVideoUrl(Object value, String key) throws JSONException {
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            JSONArray names = object.names();

            if (names == null) {
                return null;
            }

            String fallback = null;
            for (int index = 0; index < names.length(); index++) {
                String childKey = names.getString(index);
                String candidate = findVideoUrl(object.get(childKey), childKey);

                if (candidate == null) {
                    continue;
                }

                if (isPreferredVideoField(childKey)) {
                    return candidate;
                }

                if (fallback == null) {
                    fallback = candidate;
                }
            }

            return fallback;
        }

        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;

            for (int index = 0; index < array.length(); index++) {
                String candidate = findVideoUrl(array.get(index), key);

                if (candidate != null) {
                    return candidate;
                }
            }

            return null;
        }

        if (value instanceof String) {
            String candidate = ((String) value).replace("\\/", "/").replace("&amp;", "&");
            return looksLikeVideoUrl(candidate, key) ? candidate : null;
        }

        return null;
    }

    private boolean isPreferredVideoField(String key) {
        String normalizedKey = key != null ? key.toLowerCase(Locale.US) : "";
        return normalizedKey.contains("nowm")
                || normalizedKey.contains("no_watermark")
                || normalizedKey.contains("download")
                || normalizedKey.contains("play")
                || normalizedKey.equals("video");
    }

    private boolean looksLikeVideoUrl(String candidate, String key) {
        String normalizedCandidate = candidate.toLowerCase(Locale.US);
        String normalizedKey = key != null ? key.toLowerCase(Locale.US) : "";

        if (!candidate.startsWith("https://")) {
            return false;
        }

        if (normalizedKey.contains("cover")
                || normalizedKey.contains("avatar")
                || normalizedKey.contains("image")
                || normalizedKey.contains("music")) {
            return false;
        }

        if (normalizedCandidate.contains(".jpg")
                || normalizedCandidate.contains(".jpeg")
                || normalizedCandidate.contains(".png")
                || normalizedCandidate.contains(".webp")) {
            return false;
        }

        return normalizedCandidate.contains(".mp4")
                || normalizedCandidate.contains("video")
                || normalizedCandidate.contains("tiktokcdn")
                || normalizedCandidate.contains("tiktokv.com")
                || normalizedCandidate.contains("byteoversea")
                || normalizedCandidate.contains("bytecdn");
    }
}
