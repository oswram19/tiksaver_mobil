package com.oswram.tiksaver_mobil;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;

final class DownloadStorage {
    private final ContentResolver contentResolver;

    DownloadStorage(ContentResolver contentResolver) {
        this.contentResolver = contentResolver;
    }

    void saveToDownloads(DownloadedFile downloadedFile) throws IOException {
        ContentValues contentValues = new ContentValues();
        contentValues.put(MediaStore.Downloads.DISPLAY_NAME, downloadedFile.fileName);
        contentValues.put(MediaStore.Downloads.MIME_TYPE, downloadedFile.mimeType);
        contentValues.put(MediaStore.Downloads.RELATIVE_PATH, "Download/TikSave");
        contentValues.put(MediaStore.Downloads.IS_PENDING, 1);

        Uri fileUri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues);

        if (fileUri == null) {
            throw new IOException("No se pudo crear el archivo de descarga.");
        }

        try (OutputStream outputStream = new BufferedOutputStream(contentResolver.openOutputStream(fileUri))) {
            if (outputStream == null) {
                throw new IOException("No se pudo abrir el archivo de descarga.");
            }

            outputStream.write(downloadedFile.bytes);
        } catch (IOException error) {
            contentResolver.delete(fileUri, null, null);
            throw error;
        }

        contentValues.clear();
        contentValues.put(MediaStore.Downloads.IS_PENDING, 0);
        contentResolver.update(fileUri, contentValues, null, null);
    }
}
