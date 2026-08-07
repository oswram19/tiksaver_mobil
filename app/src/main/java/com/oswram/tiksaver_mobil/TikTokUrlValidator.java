package com.oswram.tiksaver_mobil;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

final class TikTokUrlValidator {
    private static final int MAX_URL_LENGTH = 2048;
    private static final Pattern TIKTOK_VIDEO_PATH = Pattern.compile("^/@[^/]+/video/\\d+/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIKTOK_SHORT_LINK_PATH = Pattern.compile("^/[A-Za-z0-9_-]{5,}/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIKTOK_LEGACY_VIDEO_PATH = Pattern.compile("^/v/\\d+\\.html/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIKTOK_REDIRECT_PATH = Pattern.compile("^/t/[A-Za-z0-9_-]+/?$", Pattern.CASE_INSENSITIVE);

    private TikTokUrlValidator() {
    }

    static String getValidationError(String rawUrl) {
        if (rawUrl.isEmpty()) {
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
        try {
            URI uri = URI.create(url);
            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";
            String path = uri.getPath() != null ? uri.getPath() : "";
            boolean isTikTokHost = host.equals("tiktok.com")
                    || host.equals("www.tiktok.com")
                    || host.equals("m.tiktok.com")
                    || host.equals("vm.tiktok.com")
                    || host.equals("vt.tiktok.com");

            if (!isTikTokHost) {
                return false;
            }

            boolean isShortHost = host.equals("vm.tiktok.com") || host.equals("vt.tiktok.com");
            return TIKTOK_VIDEO_PATH.matcher(path).matches()
                    || TIKTOK_SHORT_LINK_PATH.matcher(path).matches()
                    || TIKTOK_LEGACY_VIDEO_PATH.matcher(path).matches()
                    || TIKTOK_REDIRECT_PATH.matcher(path).matches()
                    || isShortHost;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }
}
