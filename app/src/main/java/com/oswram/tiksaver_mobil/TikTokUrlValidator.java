package com.oswram.tiksaver_mobil;

import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class TikTokUrlValidator {
    enum LinkMediaType {
        VIDEO,
        IMAGE,
        SHORT_OR_UNKNOWN,
        INVALID
    }

    private static final Set<String> TIKTOK_HOSTS = new HashSet<>(Arrays.asList(
            "tiktok.com",
            "www.tiktok.com",
            "m.tiktok.com",
            "vm.tiktok.com",
            "vt.tiktok.com"
    ));

    private static final int MAX_URL_LENGTH = 2048;
    private static final Pattern TIKTOK_VIDEO_PATH = Pattern.compile("^/@[^/]+/video/\\d+/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIKTOK_PHOTO_PATH = Pattern.compile("^/@[^/]+/photo/\\d+/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIKTOK_SHORT_LINK_PATH = Pattern.compile("^/[A-Za-z0-9_-]{5,}/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIKTOK_LEGACY_VIDEO_PATH = Pattern.compile("^/v/\\d+\\.html/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIKTOK_REDIRECT_PATH = Pattern.compile("^/t/[A-Za-z0-9_-]+/?$", Pattern.CASE_INSENSITIVE);

    private TikTokUrlValidator() {
    }

    @SuppressWarnings("unused")
    static String getValidationError(String rawUrl) {
        if (rawUrl == null || rawUrl.isEmpty()) {
            return "Pega un enlace para continuar.";
        }

        if (rawUrl.length() > MAX_URL_LENGTH) {
            return "El enlace es demasiado largo.";
        }

        URI uri;

        try {
            uri = URI.create(rawUrl);
        } catch (IllegalArgumentException error) {
            return "El enlace no parece ser una URL válida.";
        }

        if (!"https".equals(uri.getScheme()) || uri.getUserInfo() != null) {
            return "Usa un enlace HTTPS válido.";
        }

        return "";
    }

    static boolean isTikTokUrl(String url) {
        return detectLinkMediaType(url) != LinkMediaType.INVALID;
    }

    static LinkMediaType detectLinkMediaType(String url) {
        if (url == null || url.trim().isEmpty()) {
            return LinkMediaType.INVALID;
        }

        try {
            URI uri = URI.create(url.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) {
                return LinkMediaType.INVALID;
            }

            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";
            String path = uri.getPath() != null ? uri.getPath() : "";

            boolean isTikTokHost = TIKTOK_HOSTS.contains(host) || host.endsWith(".tiktok.com");
            if (!isTikTokHost) {
                return LinkMediaType.INVALID;
            }

            if (TIKTOK_PHOTO_PATH.matcher(path).matches()) {
                return LinkMediaType.IMAGE;
            }

            if (TIKTOK_VIDEO_PATH.matcher(path).matches() || TIKTOK_LEGACY_VIDEO_PATH.matcher(path).matches()) {
                return LinkMediaType.VIDEO;
            }

            boolean isShortHost = "vm.tiktok.com".equals(host)
                    || "vt.tiktok.com".equals(host)
                    || "lite.tiktok.com".equals(host);
            if (isShortHost
                    || TIKTOK_SHORT_LINK_PATH.matcher(path).matches()
                    || TIKTOK_REDIRECT_PATH.matcher(path).matches()
                    || (path.length() > 1 && host.endsWith("tiktok.com"))) {
                return LinkMediaType.SHORT_OR_UNKNOWN;
            }

            return LinkMediaType.INVALID;
        } catch (IllegalArgumentException error) {
            return LinkMediaType.INVALID;
        }
    }
}
