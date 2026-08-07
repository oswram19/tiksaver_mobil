package com.oswram.tiksaver_mobil;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class TikTokVideoResolver {
    private static final Pattern MEDIA_FILE_URL_PATTERN = Pattern.compile("(?:https?:\\\\/\\\\/|https?://)[^\"'\\s<>]+(?:\\\\/|/)[^\"'\\s<>]*(?:\\.(?:mp4|m4v))(?:\\?[^\"'\\s<>]*)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_URL_PATTERN = Pattern.compile("(?:https?:\\\\/\\\\/|https?://)[^\"'\\s<>\\\\]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern STANDARD_VIDEO_ID_PATTERN = Pattern.compile("/@[^/]+/video/(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEGACY_VIDEO_ID_PATTERN = Pattern.compile("/v/(\\d+)\\.html", Pattern.CASE_INSENSITIVE);

    String resolve(String videoUrl) throws IOException {
        String expandedUrl = expandRedirects(videoUrl);
        String videoId = extractVideoId(expandedUrl);
        String[] candidates = new String[]{
                expandedUrl,
                buildTikTokOEmbedUrl(expandedUrl),
                buildTikTokNodeUrl(expandedUrl),
                buildTikTokItemDetailUrl(videoId),
                buildTikTokApiDetailUrl(videoId)
        };

        for (String candidate : candidates) {
            if (candidate == null || candidate.isEmpty()) {
                continue;
            }

            for (String mediaUrl : extractMediaUrls(readUrlBody(candidate))) {
                if (isDownloadableVideoUrl(mediaUrl)) {
                    return mediaUrl;
                }
            }
        }

        throw new IOException("TikTok solo devolvió miniaturas o datos protegidos. No se encontró un video descargable directo.");
    }

    private String expandRedirects(String rawUrl) throws IOException {
        HttpURLConnection connection = null;

        try {
            URL endpoint = new URL(rawUrl);
            connection = (HttpURLConnection) endpoint.openConnection();
            connection.setInstanceFollowRedirects(true);
            connection.setRequestMethod("GET");
            applyBrowserHeaders(connection);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);

            int statusCode = connection.getResponseCode();
            if (statusCode < 200 || statusCode >= 400) {
                return rawUrl;
            }

            return connection.getURL().toString();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String buildTikTokOEmbedUrl(String videoUrl) {
        try {
            return "https://www.tiktok.com/oembed?url=" + URLEncoder.encode(videoUrl, StandardCharsets.UTF_8.name());
        } catch (Exception ignored) {
            return null;
        }
    }

    private String buildTikTokNodeUrl(String videoUrl) {
        try {
            URI uri = URI.create(videoUrl);
            String path = uri.getPath();

            if (path == null || path.isEmpty()) {
                return null;
            }

            Matcher matcher = Pattern.compile("^/(@[^/]+)/video/(\\d+)(?:/)?$", Pattern.CASE_INSENSITIVE).matcher(path);
            if (!matcher.matches()) {
                return null;
            }

            return "https://www.tiktok.com/node/share/video/" + matcher.group(1) + "/" + matcher.group(2) + "/";
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private String buildTikTokItemDetailUrl(String videoId) {
        if (videoId == null || videoId.isEmpty()) {
            return null;
        }

        return "https://www.tiktok.com/api/item/detail/?itemId=" + videoId;
    }

    private String buildTikTokApiDetailUrl(String videoId) {
        if (videoId == null || videoId.isEmpty()) {
            return null;
        }

        return "https://api16-normal-c-useast1a.tiktokv.com/aweme/v1/feed/?aweme_id=" + videoId;
    }

    private String extractVideoId(String videoUrl) {
        try {
            URI uri = URI.create(videoUrl);
            String path = uri.getPath() != null ? uri.getPath() : "";
            Matcher standardMatcher = STANDARD_VIDEO_ID_PATTERN.matcher(path);

            if (standardMatcher.find()) {
                return standardMatcher.group(1);
            }

            Matcher legacyMatcher = LEGACY_VIDEO_ID_PATTERN.matcher(path);
            if (legacyMatcher.find()) {
                return legacyMatcher.group(1);
            }
        } catch (IllegalArgumentException ignored) {
        }

        return null;
    }

    private String readUrlBody(String url) throws IOException {
        HttpURLConnection connection = null;

        try {
            URL endpoint = new URL(url);
            connection = (HttpURLConnection) endpoint.openConnection();
            connection.setRequestMethod("GET");
            applyBrowserHeaders(connection);
            connection.setRequestProperty("Accept", "text/html,application/json,*/*;q=0.8");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(60000);

            int statusCode = connection.getResponseCode();
            if (statusCode < 200 || statusCode >= 300) {
                return "";
            }

            try (InputStream inputStream = new BufferedInputStream(connection.getInputStream());
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[16 * 1024];
                int bytesRead;

                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }

                return outputStream.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private List<String> extractMediaUrls(String content) {
        Set<String> mediaUrls = new LinkedHashSet<>();

        if (content == null || content.isEmpty()) {
            return new ArrayList<>(mediaUrls);
        }

        String normalizedContent = normalizeEscapedText(content);
        collectJsonMediaUrls(normalizedContent, mediaUrls);
        collectMatchingUrls(normalizedContent, MEDIA_FILE_URL_PATTERN, mediaUrls);

        Matcher matcher = ANY_URL_PATTERN.matcher(normalizedContent);
        while (matcher.find()) {
            String candidate = normalizeEscapedText(matcher.group(0));

            if (looksLikeTikTokVideoUrl(candidate)) {
                mediaUrls.add(candidate);
            }
        }

        return new ArrayList<>(mediaUrls);
    }

    private void collectJsonMediaUrls(String content, Set<String> mediaUrls) {
        try {
            Object root = new JSONObject(content);
            collectJsonMediaUrls(root, "", mediaUrls);
        } catch (JSONException ignored) {
            int jsonStart = content.indexOf('{');
            int jsonEnd = content.lastIndexOf('}');

            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                try {
                    Object root = new JSONObject(content.substring(jsonStart, jsonEnd + 1));
                    collectJsonMediaUrls(root, "", mediaUrls);
                } catch (JSONException ignoredAgain) {
                    collectLikelyJsonFieldUrls(content, mediaUrls);
                }
            } else {
                collectLikelyJsonFieldUrls(content, mediaUrls);
            }
        }
    }

    private void collectJsonMediaUrls(Object value, String parentKey, Set<String> mediaUrls) throws JSONException {
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            JSONArray names = object.names();

            if (names == null) {
                return;
            }

            for (int index = 0; index < names.length(); index++) {
                String key = names.getString(index);
                collectJsonMediaUrls(object.get(key), key, mediaUrls);
            }
            return;
        }

        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;

            for (int index = 0; index < array.length(); index++) {
                collectJsonMediaUrls(array.get(index), parentKey, mediaUrls);
            }
            return;
        }

        if (value instanceof String) {
            String candidate = normalizeEscapedText((String) value);
            if (isLikelyVideoField(parentKey) && looksLikeTikTokVideoUrl(candidate)) {
                mediaUrls.add(candidate);
            }
        }
    }

    private void collectLikelyJsonFieldUrls(String content, Set<String> mediaUrls) {
        Pattern fieldPattern = Pattern.compile("\"(?:playAddr|play_addr|downloadAddr|download_addr|urlList|url_list|uri)\"\\s*:\\s*(\"[^\"]+\"|\\[[^\\]]+\\])", Pattern.CASE_INSENSITIVE);
        Matcher fieldMatcher = fieldPattern.matcher(content);

        while (fieldMatcher.find()) {
            collectMatchingUrls(fieldMatcher.group(1), ANY_URL_PATTERN, mediaUrls);
        }
    }

    private void collectMatchingUrls(String content, Pattern pattern, Set<String> mediaUrls) {
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            String candidate = normalizeEscapedText(matcher.group(0));

            if (looksLikeTikTokVideoUrl(candidate)) {
                mediaUrls.add(candidate);
            }
        }
    }

    private boolean looksLikeTikTokVideoUrl(String candidate) {
        String normalizedCandidate = candidate.toLowerCase();
        return candidate.startsWith("https://")
                && !looksLikeImageUrl(normalizedCandidate)
                && (normalizedCandidate.contains("tiktokcdn")
                || normalizedCandidate.contains("tiktokv.com")
                || normalizedCandidate.contains("byteoversea")
                || normalizedCandidate.contains("bytecdn"))
                && (normalizedCandidate.contains("/video/")
                || normalizedCandidate.contains("/tos-")
                || normalizedCandidate.contains("playwm")
                || normalizedCandidate.contains("play_addr")
                || normalizedCandidate.contains("download_addr"));
    }

    private boolean isLikelyVideoField(String key) {
        String normalizedKey = key != null ? key.toLowerCase(Locale.US) : "";
        return normalizedKey.contains("play")
                || normalizedKey.contains("download")
                || normalizedKey.contains("video")
                || normalizedKey.contains("url");
    }

    private boolean looksLikeImageUrl(String candidate) {
        return candidate.contains("cover")
                || candidate.contains("avatar")
                || candidate.contains("image")
                || candidate.contains("thumbnail")
                || candidate.contains(".webp")
                || candidate.contains(".jpg")
                || candidate.contains(".jpeg")
                || candidate.contains(".png");
    }

    private boolean isDownloadableVideoUrl(String candidate) {
        HttpURLConnection connection = null;

        try {
            URL endpoint = new URL(candidate);
            connection = (HttpURLConnection) endpoint.openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Range", "bytes=0-0");
            connection.setRequestProperty("Accept", "video/mp4,video/*,application/octet-stream,*/*;q=0.8");
            applyBrowserHeaders(connection);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);

            int statusCode = connection.getResponseCode();
            String contentType = connection.getContentType();
            String normalizedType = contentType != null ? contentType.toLowerCase(Locale.US) : "";

            return (statusCode == 200 || statusCode == 206)
                    && !normalizedType.startsWith("image/")
                    && !normalizedType.contains("text/html")
                    && !normalizedType.contains("application/json");
        } catch (IOException ignored) {
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String normalizeEscapedText(String value) {
        return value
                .replace("\\/", "/")
                .replace("\\u002F", "/")
                .replace("\\u0026", "&")
                .replace("&amp;", "&");
    }

    private void applyBrowserHeaders(HttpURLConnection connection) {
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36");
        connection.setRequestProperty("Accept-Language", "es-US,es;q=0.9,en-US;q=0.8,en;q=0.7");
        connection.setRequestProperty("Referer", "https://www.tiktok.com/");
    }
}
