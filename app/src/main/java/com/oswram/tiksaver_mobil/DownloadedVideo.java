package com.oswram.tiksaver_mobil;

import android.net.Uri;

public class DownloadedVideo {
    public enum MediaType {
        VIDEO,
        IMAGE,
        AUDIO
    }

    private final Uri uri;
    private final String name;
    private final long size;
    private final long dateAdded;
    private final MediaType mediaType;
    private final String mimeType;

    public DownloadedVideo(Uri uri, String name, long size, long dateAdded, MediaType mediaType, String mimeType) {
        this.uri = uri;
        this.name = name;
        this.size = size;
        this.dateAdded = dateAdded;
        this.mediaType = mediaType;
        this.mimeType = mimeType;
    }

    public Uri getUri() {
        return uri;
    }

    public String getName() {
        return name;
    }

    public long getSize() {
        return size;
    }

    public long getDateAdded() {
        return dateAdded;
    }

    public MediaType getMediaType() {
        return mediaType;
    }

    public String getMimeType() {
        return mimeType;
    }
}
