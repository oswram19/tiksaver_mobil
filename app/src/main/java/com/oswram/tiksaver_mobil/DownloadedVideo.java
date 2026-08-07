package com.oswram.tiksaver_mobil;

import android.net.Uri;

public class DownloadedVideo {
    private final Uri uri;
    private final String name;
    private final long size;
    private final long dateAdded;

    public DownloadedVideo(Uri uri, String name, long size, long dateAdded) {
        this.uri = uri;
        this.name = name;
        this.size = size;
        this.dateAdded = dateAdded;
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
}
