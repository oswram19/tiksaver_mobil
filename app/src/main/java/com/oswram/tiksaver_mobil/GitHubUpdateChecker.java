package com.oswram.tiksaver_mobil;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

@SuppressWarnings({"ReassignedVariable", "ForLoopReplaceableByWhile", "IfCanBeSwitch", "ConstantValue"})
public final class GitHubUpdateChecker {
    public static final String RELEASES_WEB_URL = "https://github.com/oswram19/tiksaver_mobil/releases";
    private static final String API_ALL_RELEASES_URL = "https://api.github.com/repos/oswram19/tiksaver_mobil/releases?per_page=20";
    private static final String API_TAGS_URL = "https://api.github.com/repos/oswram19/tiksaver_mobil/tags?per_page=20";

    public static final class ReleaseInfo {
        private final String tagName;
        private final String title;
        private final String notes;
        private final String htmlUrl;
        private final String apkDownloadUrl;
        private final String apiAssetUrl;
        private final boolean isNewer;

        public ReleaseInfo(
                String tagName,
                String title,
                String notes,
                String htmlUrl,
                String apkDownloadUrl,
                String apiAssetUrl,
                boolean isNewer
        ) {
            this.tagName = tagName;
            this.title = title;
            this.notes = notes;
            this.htmlUrl = htmlUrl;
            this.apkDownloadUrl = apkDownloadUrl;
            this.apiAssetUrl = apiAssetUrl;
            this.isNewer = isNewer;
        }

        public String getTagName() {
            return tagName;
        }

        public String getTitle() {
            return title;
        }

        public String getNotes() {
            return notes;
        }

        public String getHtmlUrl() {
            return htmlUrl;
        }

        public String getApkDownloadUrl() {
            return apkDownloadUrl;
        }

        public String getApiAssetUrl() {
            return apiAssetUrl;
        }

        public boolean isNewer() {
            return isNewer;
        }
    }

    public interface UpdateCheckCallback {
        void onResult(ReleaseInfo releaseInfo);
        void onError(String message);
    }

    public interface ApkUrlCallback {
        void onResolved(String directDownloadUrl);
    }

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build();
    private static final OkHttpClient NO_REDIRECT_CLIENT = HTTP_CLIENT.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private GitHubUpdateChecker() {
    }

    private static Request.Builder newGitHubRequest(String url, String acceptHeader) {
        Request.Builder builder = new Request.Builder()
                .url(url)
                .header("Accept", acceptHeader)
                .header("User-Agent", "TikSaver-Mobil-Android")
                .header("Cache-Control", "no-cache");
        String token = BuildConfig.GITHUB_TOKEN;
        if (token != null && !token.trim().isEmpty()) {
            builder.header("Authorization", "Bearer " + token.trim());
        }
        return builder;
    }

    public static void checkForUpdates(String currentVersion, UpdateCheckCallback callback) {
        Request request = newGitHubRequest(API_ALL_RELEASES_URL, "application/vnd.github+json").build();

        HTTP_CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                MAIN_HANDLER.post(() -> callback.onError("No se pudo conectar con GitHub para verificar actualizaciones."));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (ResponseBody body = response.body()) {
                    if (response.code() == 404) {
                        MAIN_HANDLER.post(() -> callback.onError(
                                "No se pudo acceder a las versiones en GitHub (HTTP 404). Verifica que el repositorio oswram19/tiksaver_mobil sea público o tenga un token válido."
                        ));
                        return;
                    }
                    if (!response.isSuccessful() || body == null) {
                        MAIN_HANDLER.post(() -> callback.onError("GitHub devolvió el código HTTP " + response.code()));
                        return;
                    }

                    JsonArray array = JsonParser.parseString(body.string()).getAsJsonArray();
                    JsonObject bestRelease = null;
                    String bestTag = "";

                    for (int i = 0; i < array.size(); i++) {
                        JsonObject candidate = array.get(i).getAsJsonObject();
                        if (candidate.has("draft") && !candidate.get("draft").isJsonNull() && candidate.get("draft").getAsBoolean()) {
                            continue;
                        }
                        String tag = getStringOrEmpty(candidate, "tag_name");
                        if (tag.isEmpty()) {
                            continue;
                        }
                        if (bestRelease == null || isRemoteVersionNewer(bestTag, tag)) {
                            bestRelease = candidate;
                            bestTag = tag;
                        }
                    }

                    if (bestRelease != null) {
                        ReleaseInfo info = parseReleaseObject(bestRelease, currentVersion);
                        MAIN_HANDLER.post(() -> callback.onResult(info));
                    } else {
                        fetchTagsFallback(currentVersion, callback);
                    }
                } catch (Exception e) {
                    MAIN_HANDLER.post(() -> callback.onError("Error al leer la información de versión desde GitHub."));
                }
            }
        });
    }

    private static void fetchTagsFallback(String currentVersion, UpdateCheckCallback callback) {
        Request request = newGitHubRequest(API_TAGS_URL, "application/vnd.github+json").build();

        HTTP_CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                MAIN_HANDLER.post(() -> callback.onError("No se pudo consultar las etiquetas de versión en GitHub."));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (ResponseBody body = response.body()) {
                    if (!response.isSuccessful() || body == null) {
                        MAIN_HANDLER.post(() -> callback.onError("No se encontraron lanzamientos publicados en GitHub."));
                        return;
                    }
                    JsonArray tags = JsonParser.parseString(body.string()).getAsJsonArray();
                    String bestTag = "";
                    for (int i = 0; i < tags.size(); i++) {
                        JsonObject tagObj = tags.get(i).getAsJsonObject();
                        String name = getStringOrEmpty(tagObj, "name");
                        if (!name.isEmpty() && (bestTag.isEmpty() || isRemoteVersionNewer(bestTag, name))) {
                            bestTag = name;
                        }
                    }
                    if (bestTag.isEmpty()) {
                        MAIN_HANDLER.post(() -> callback.onResult(
                                new ReleaseInfo("v" + currentVersion, "", "", RELEASES_WEB_URL, "", "", false)
                        ));
                        return;
                    }
                    boolean newer = isRemoteVersionNewer(currentVersion, bestTag);
                    String tagUrl = RELEASES_WEB_URL + "/tag/" + bestTag;
                    ReleaseInfo info = new ReleaseInfo(bestTag, bestTag, "", tagUrl, "", "", newer);
                    MAIN_HANDLER.post(() -> callback.onResult(info));
                } catch (Exception e) {
                    MAIN_HANDLER.post(() -> callback.onError("Error al procesar las etiquetas de GitHub."));
                }
            }
        });
    }

    public static void resolveApkDownloadUrl(ReleaseInfo releaseInfo, ApkUrlCallback callback) {
        String apiAssetUrl = releaseInfo.getApiAssetUrl();
        String token = BuildConfig.GITHUB_TOKEN;
        if (apiAssetUrl == null || apiAssetUrl.isEmpty() || token == null || token.trim().isEmpty()) {
            MAIN_HANDLER.post(() -> callback.onResolved(releaseInfo.getApkDownloadUrl()));
            return;
        }

        Request request = newGitHubRequest(apiAssetUrl, "application/octet-stream").build();
        NO_REDIRECT_CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                MAIN_HANDLER.post(() -> callback.onResolved(releaseInfo.getApkDownloadUrl()));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (ResponseBody ignored = response.body()) {
                    String location = response.header("Location");
                    if (location != null && !location.trim().isEmpty()) {
                        String directUrl = location.trim();
                        MAIN_HANDLER.post(() -> callback.onResolved(directUrl));
                    } else {
                        MAIN_HANDLER.post(() -> callback.onResolved(releaseInfo.getApkDownloadUrl()));
                    }
                }
            }
        });
    }

    private static ReleaseInfo parseReleaseObject(JsonObject obj, String currentVersion) {
        String tagName = getStringOrEmpty(obj, "tag_name");
        String title = getStringOrEmpty(obj, "name");
        String notes = getStringOrEmpty(obj, "body");
        String htmlUrl = getStringOrEmpty(obj, "html_url");
        if (htmlUrl.isEmpty()) {
            htmlUrl = RELEASES_WEB_URL;
        }

        String apkUrl = "";
        String apiAssetUrl = "";
        if (obj.has("assets") && obj.get("assets").isJsonArray()) {
            JsonArray assets = obj.getAsJsonArray("assets");
            for (int i = 0; i < assets.size(); i++) {
                JsonObject asset = assets.get(i).getAsJsonObject();
                String assetName = getStringOrEmpty(asset, "name").toLowerCase(Locale.US);
                String downloadUrl = getStringOrEmpty(asset, "browser_download_url");
                String assetApi = getStringOrEmpty(asset, "url");
                if (assetName.endsWith(".apk") && !downloadUrl.isEmpty()) {
                    apkUrl = downloadUrl;
                    apiAssetUrl = assetApi;
                    break;
                }
            }
        }

        boolean newer = isRemoteVersionNewer(currentVersion, tagName);
        return new ReleaseInfo(tagName, title, notes, htmlUrl, apkUrl, apiAssetUrl, newer);
    }

    private static String getStringOrEmpty(JsonObject obj, String key) {
        if (obj == null || !obj.has(key)) {
            return "";
        }
        JsonElement el = obj.get(key);
        return (el == null || el.isJsonNull()) ? "" : el.getAsString().trim();
    }

    static boolean isRemoteVersionNewer(String currentVersion, String remoteTag) {
        String cleanCurrent = normalizeVersion(currentVersion);
        String cleanRemote = normalizeVersion(remoteTag);
        if (cleanRemote.isEmpty() || cleanRemote.equalsIgnoreCase(cleanCurrent)) {
            return false;
        }

        String[] currentParts = cleanCurrent.split("\\.");
        String[] remoteParts = cleanRemote.split("\\.");
        int maxLen = Math.max(currentParts.length, remoteParts.length);

        for (int i = 0; i < maxLen; i++) {
            int curVal = i < currentParts.length ? parseLeadingInt(currentParts[i]) : 0;
            int remVal = i < remoteParts.length ? parseLeadingInt(remoteParts[i]) : 0;
            if (remVal > curVal) {
                return true;
            }
            if (remVal < curVal) {
                return false;
            }
        }

        return false;
    }

    private static String normalizeVersion(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("v") || trimmed.startsWith("V")) {
            trimmed = trimmed.substring(1).trim();
        }
        return trimmed;
    }

    private static int parseLeadingInt(String part) {
        if (part == null || part.isEmpty()) {
            return 0;
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
            } else {
                break;
            }
        }
        if (digits.length() == 0) {
            return 0;
        }
        try {
            return Integer.parseInt(digits.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
