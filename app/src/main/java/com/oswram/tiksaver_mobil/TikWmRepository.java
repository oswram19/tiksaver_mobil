package com.oswram.tiksaver_mobil;

import androidx.annotation.NonNull;

import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.net.ssl.SSLException;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

@SuppressWarnings("IfCanBeSwitch")
public class TikWmRepository {
    private static final Set<String> ALLOWED_HOSTS = new HashSet<>(Arrays.asList(
            "tiktok.com",
            "www.tiktok.com",
            "m.tiktok.com",
            "vm.tiktok.com",
            "vt.tiktok.com"
    ));
    private final TikWmApiService apiService;
    private Call<TikWmResponse> activeCall;

    public TikWmRepository() {
        this(TikWmRetrofitClient.getApiService());
    }

    TikWmRepository(TikWmApiService apiService) {
        this.apiService = apiService;
    }

    public synchronized void analyzeVideo(String rawUrl, RepositoryCallback<VideoInfo> callback) {
        String trimmedUrl = rawUrl == null ? "" : rawUrl.trim();
        String validationMessage = validateTikTokUrl(trimmedUrl);

        if (!validationMessage.isEmpty()) {
            callback.onError(validationMessage);
            return;
        }

        cancelActiveRequest();
        activeCall = apiService.analyzeVideo(trimmedUrl, 1);
        activeCall.enqueue(new Callback<>() {
            @Override
            public void onResponse(@NonNull Call<TikWmResponse> call, @NonNull Response<TikWmResponse> response) {
                if (!response.isSuccessful()) {
                    callback.onError(mapHttpError(response.code()));
                    return;
                }

                TikWmResponse body = response.body();
                if (body == null) {
                    callback.onError("El proveedor devolvió una respuesta vacía.");
                    return;
                }

                if (body.getCode() == null) {
                    callback.onError("La respuesta del proveedor no contiene el estado esperado.");
                    return;
                }

                if (body.getCode() != 0) {
                    callback.onError(mapProviderMessage(body.getMsg()));
                    return;
                }

                TikWmData data = body.getData();
                if (data == null) {
                    callback.onError("El proveedor no devolvió datos del video.");
                    return;
                }

                List<String> imageUrls = pickHttpsUrls(data.getImages());
                if (!imageUrls.isEmpty()) {
                    VideoInfo videoInfo = createBaseVideoInfo(data);
                    videoInfo.setThumbnailUrl(imageUrls.get(0));
                    videoInfo.setImageUrls(imageUrls);
                    videoInfo.setAudioUrl(pickFirstHttps(data.getMusic()));
                    callback.onSuccess(videoInfo);
                    return;
                }

                String hdUrl = pickFirstHttps(data.getHdPlay());
                String sdUrl = pickFirstHttps(data.getPlay());
                String wmUrl = pickFirstHttps(data.getWmPlay());

                String finalVideoUrl = !hdUrl.isEmpty() ? hdUrl : (!sdUrl.isEmpty() ? sdUrl : wmUrl);
                if (finalVideoUrl.isEmpty()) {
                    callback.onError("No se encontró una URL de descarga de video disponible.");
                    return;
                }

                VideoInfo videoInfo = createBaseVideoInfo(data);
                videoInfo.setThumbnailUrl(pickFirstHttps(data.getCover(), data.getOriginCover()));
                videoInfo.setVideoUrl(finalVideoUrl);
                videoInfo.setHdVideoUrl(hdUrl);
                videoInfo.setHdSize(data.getHdSize());
                videoInfo.setSdVideoUrl(sdUrl);
                videoInfo.setSdSize(data.getSize());
                videoInfo.setWmVideoUrl(wmUrl);
                videoInfo.setWmSize(data.getWmSize());
                videoInfo.setAudioUrl(pickFirstHttps(data.getMusic()));

                callback.onSuccess(videoInfo);
            }

            @Override
            public void onFailure(@NonNull Call<TikWmResponse> call, @NonNull Throwable throwable) {
                if (call.isCanceled()) {
                    callback.onError("La solicitud fue cancelada.");
                    return;
                }

                callback.onError(mapNetworkError(throwable));
            }
        });
    }

    public synchronized void cancelActiveRequest() {
        if (activeCall != null && !activeCall.isCanceled()) {
            activeCall.cancel();
        }
        activeCall = null;
    }

    private String validateTikTokUrl(String url) {
        if (url.isEmpty()) {
            return "Pega un enlace de TikTok para continuar.";
        }

        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException error) {
            return "La URL ingresada no es válida.";
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            return "Solo se aceptan enlaces HTTPS.";
        }

        if (uri.getUserInfo() != null) {
            return "La URL no es válida.";
        }

        String host = uri.getHost();
        if (host == null || host.trim().isEmpty()) {
            return "La URL no contiene un dominio válido.";
        }

        String normalizedHost = host.toLowerCase(Locale.US);
        if (!ALLOWED_HOSTS.contains(normalizedHost)) {
            return "Dominio no permitido. Usa un enlace oficial de TikTok.";
        }

        return "";
    }

    public static boolean isRetryableError(String message) {
        if (message == null) return false;
        String normalized = message.toLowerCase(Locale.US);
        return normalized.contains("conexión") || 
               normalized.contains("timeout") || 
               normalized.contains("tiempo de espera") ||
               normalized.contains("fallas temporales") ||
               normalized.contains("limitado");
    }

    private String mapHttpError(int statusCode) {
        if (statusCode == 429) {
            return "El proveedor está temporalmente limitado. Intenta más tarde.";
        }
        if (statusCode == 404) {
            return "El video no está disponible o fue eliminado.";
        }
        if (statusCode >= 500) {
            return "El proveedor está experimentando fallas temporales.";
        }
        return "Error HTTP al consultar el proveedor (" + statusCode + ").";
    }

    private String mapProviderMessage(String message) {
        String normalized = safeTrim(message).toLowerCase(Locale.US);

        if (normalized.isEmpty()) {
            return "El proveedor no pudo procesar este enlace.";
        }
        if (normalized.contains("private")) {
            return "El video es privado y no se puede descargar.";
        }
        if (normalized.contains("not found") || normalized.contains("deleted")) {
            return "El video no está disponible o fue eliminado.";
        }
        if (normalized.contains("limit") || normalized.contains("rate")) {
            return "El proveedor está temporalmente limitado. Intenta más tarde.";
        }
        if (normalized.contains("invalid")) {
            return "La URL no pudo ser procesada por el proveedor.";
        }

        return "El proveedor devolvió un error: " + message;
    }

    private String mapNetworkError(Throwable throwable) {
        if (throwable instanceof UnknownHostException) {
            return "No hay conexión a Internet.";
        }
        if (throwable instanceof SocketTimeoutException) {
            return "Tiempo de espera agotado al consultar TikWM.";
        }
        if (throwable instanceof SSLException) {
            return "No se pudo establecer una conexión segura.";
        }
        if (throwable instanceof com.google.gson.JsonSyntaxException) {
            return "Respuesta inválida del proveedor.";
        }

        String message = throwable.getMessage();
        if (message != null && !message.trim().isEmpty()) {
            String normalized = message.toLowerCase(Locale.US);
            if (normalized.contains("private")) {
                return "El video es privado y no se puede descargar.";
            }
            if (normalized.contains("timeout")) {
                return "Tiempo de espera agotado al consultar TikWM.";
            }
            if (normalized.contains("unable to resolve host")) {
                return "No hay conexión a Internet.";
            }
            if (normalized.contains("deleted") || normalized.contains("not found")) {
                return "El video no está disponible o fue eliminado.";
            }
            if (normalized.contains("json")) {
                return "Respuesta inválida del proveedor.";
            }
        }

        return "No se pudo consultar TikWM en este momento.";
    }

    private String normalizeTitle(String title) {
        String trimmed = safeTrim(title);
        return trimmed.isEmpty() ? "Video de TikTok" : trimmed;
    }

    private VideoInfo createBaseVideoInfo(TikWmData data) {
        VideoInfo videoInfo = new VideoInfo();
        videoInfo.setTitle(normalizeTitle(data.getTitle()));
        videoInfo.setDurationSeconds(data.getDuration());
        videoInfo.setLikesCount(data.getDiggCount());
        videoInfo.setCommentsCount(data.getCommentCount());
        videoInfo.setSharesCount(data.getShareCount());
        videoInfo.setViewsCount(data.getPlayCount());
        videoInfo.setCreateTime(data.getCreateTime());

        TikWmAuthor author = data.getAuthor();
        if (author != null) {
            String nickname = safeTrim(author.getNickname());
            String uniqueId = safeTrim(author.getUniqueId());
            videoInfo.setAuthorName(!nickname.isEmpty() ? nickname : uniqueId);
            videoInfo.setAuthorUniqueId(uniqueId);
            videoInfo.setAuthorAvatarUrl(pickFirstHttps(author.getAvatar()));
        } else {
            videoInfo.setAuthorName("");
            videoInfo.setAuthorUniqueId("");
            videoInfo.setAuthorAvatarUrl("");
        }

        return videoInfo;
    }

    private List<String> pickHttpsUrls(List<String> candidates) {
        List<String> urls = new ArrayList<>();
        if (candidates == null) {
            return urls;
        }

        for (String candidate : candidates) {
            String normalized = normalizeUrlCandidate(candidate);
            if (!normalized.isEmpty() && isHttpsUrl(normalized)) {
                urls.add(normalized);
            }
        }

        return urls;
    }

    private String pickFirstHttps(String... candidates) {
        for (String candidate : candidates) {
            String normalized = normalizeUrlCandidate(candidate);
            if (!normalized.isEmpty() && isHttpsUrl(normalized)) {
                return normalized;
            }
        }
        return "";
    }

    private boolean isHttpsUrl(String candidate) {
        try {
            URI uri = new URI(candidate);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && !uri.getHost().isEmpty();
        } catch (URISyntaxException error) {
            return false;
        }
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeUrlCandidate(String value) {
        String normalized = safeTrim(value);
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
