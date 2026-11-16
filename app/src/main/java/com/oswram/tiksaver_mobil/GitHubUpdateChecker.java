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

@SuppressWarnings({"ReassignedVariable", "ForLoopReplaceableByWhile", "IfCanBeSwitch"})
public final class GitHubUpdateChecker {
    public static final String RELEASES_WEB_URL = "https://github.com/oswram19/tiksaver_mobil/releases";
    private static final String API_LATEST_RELEASE_URL = "https://api.github.com/repos/oswram19/tiksaver_mobil/releases/latest";
    private static final String API_ALL_RELEASES_URL = "https://api.github.com/repos/oswram19/tiksaver_mobil/releases";

    public static final class ReleaseInfo {
        private final String tagName;
        private final String title;
        private final String notes;
        private final String htmlUrl;
        private final String apkDownloadUrl;
        private final boolean isNewer;

        public ReleaseInfo(
                String tagName,
                String title,
                String notes,
                String htmlUrl,
                String apkDownloadUrl,
                boolean isNewer
        ) {
            this.tagName = tagName;
            this.title = title;
            this.notes = notes;
            this.htmlUrl = htmlUrl;
            this.apkDownloadUrl = apkDownloadUrl;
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

        public boolean isNewer() {
            return isNewer;
        }
    }

    public interface UpdateCheckCallback {
        void onResult(ReleaseInfo releaseInfo);
        void onError(String message);
    }

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private GitHubUpdateChecker() {
    }

    public static void checkForUpdates(String currentVersion, UpdateCheckCallback callback) {
        Request request = new Request.Builder()
                .url(API_LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TikSaver-Mobil-Android")
                .build();

        HTTP_CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                MAIN_HANDLER.post(() -> callback.onError("No se pudo conectar con GitHub para verificar actualizaciones."));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (ResponseBody body = response.body()) {
                    if (response.code() == 404) {
                        fetchFirstReleaseFallback(currentVersion, callback);
                        return;
                    }
                    if (!response.isSuccessful() || body == null) {
                        MAIN_HANDLER.post(() -> callback.onError("GitHub devolvió el código HTTP " + response.code()));
                        return;
                    }
                    String jsonStr = body.string();
                    JsonObject obj = JsonParser.parseString(jsonStr).getAsJsonObject();
                    ReleaseInfo info = parseReleaseObject(obj, currentVersion);
                    MAIN_HANDLER.post(() -> callback.onResult(info));
                } catch (Exception e) {
                    MAIN_HANDLER.post(() -> callback.onError("Error al leer la información de versión desde GitHub."));
                }
            }
        });
    }

    private static void fetchFirstReleaseFallback(String currentVersion, UpdateCheckCallback callback) {
        Request request = new Request.Builder()
                .url(API_ALL_RELEASES_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TikSaver-Mobil-Android")
                .build();

        HTTP_CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                MAIN_HANDLER.post(() -> callback.onError("No se pudo conectar con GitHub Releases."));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (ResponseBody body = response.body()) {
                    if (!response.isSuccessful() || body == null) {
                        MAIN_HANDLER.post(() -> callback.onResult(
                                new ReleaseInfo(currentVersion, "", "", RELEASES_WEB_URL, "", false)
                        ));
                        return;
                    }
                    JsonArray array = JsonParser.parseString(body.string()).getAsJsonArray();
                    if (array.isEmpty()) {
                        MAIN_HANDLER.post(() -> callback.onResult(
                                new ReleaseInfo(currentVersion, "", "", RELEASES_WEB_URL, "", false)
                        ));
                        return;
                    }
                    JsonObject firstRelease = array.get(0).getAsJsonObject();
                    ReleaseInfo info = parseReleaseObject(firstRelease, currentVersion);
                    MAIN_HANDLER.post(() -> callback.onResult(info));
                } catch (Exception e) {
                    MAIN_HANDLER.post(() -> callback.onResult(
                            new ReleaseInfo(currentVersion, "", "", RELEASES_WEB_URL, "", false)
                    ));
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
        if (obj.has("assets") && obj.get("assets").isJsonArray()) {
            JsonArray assets = obj.getAsJsonArray("assets");
            for (int i = 0; i < assets.size(); i++) {
                JsonObject asset = assets.get(i).getAsJsonObject();
                String assetName = getStringOrEmpty(asset, "name").toLowerCase(Locale.US);
                String downloadUrl = getStringOrEmpty(asset, "browser_download_url");
                if (assetName.endsWith(".apk") && !downloadUrl.isEmpty()) {
                    apkUrl = downloadUrl;
                    break;
                }
            }
        }

        boolean newer = isRemoteVersionNewer(currentVersion, tagName);
        return new ReleaseInfo(tagName, title, notes, htmlUrl, apkUrl, newer);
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
