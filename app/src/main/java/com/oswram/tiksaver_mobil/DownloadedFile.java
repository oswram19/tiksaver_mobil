package com.oswram.tiksaver_mobil;

final class DownloadedFile {
    final String fileName;
    final String mimeType;
    final byte[] bytes;

    DownloadedFile(String fileName, String mimeType, byte[] bytes) {
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.bytes = bytes;
    }
}
