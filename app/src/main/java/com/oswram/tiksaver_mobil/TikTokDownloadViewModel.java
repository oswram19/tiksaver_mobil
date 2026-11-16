package com.oswram.tiksaver_mobil;

import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class TikTokDownloadViewModel extends ViewModel {
    private final TikTokRepository tikTokRepository;
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<VideoInfo> videoInfo = new MutableLiveData<>();
    private final MutableLiveData<UiMessage> statusMessage = new MutableLiveData<>(new UiMessage("", false));
    private final Handler retryHandler = new Handler(Looper.getMainLooper());
    private int retryCount = 0;
    private static final int MAX_RETRIES = 2;

    public TikTokDownloadViewModel() {
        this(new TikTokRepository());
    }

    TikTokDownloadViewModel(TikTokRepository tikTokRepository) {
        this.tikTokRepository = tikTokRepository;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public LiveData<VideoInfo> getVideoInfo() {
        return videoInfo;
    }

    public LiveData<UiMessage> getStatusMessage() {
        return statusMessage;
    }

    public void analyzeVideo(String url) {
        analyzeVideo(url, false);
    }

    private void analyzeVideo(String url, boolean isRetry) {
        if (!isRetry) {
            if (Boolean.TRUE.equals(isLoading.getValue())) {
                return;
            }
            retryCount = 0;
            retryHandler.removeCallbacksAndMessages(null);
        }

        isLoading.setValue(true);
        if (isRetry) {
            statusMessage.setValue(new UiMessage("Reintentando análisis (" + retryCount + "/" + MAX_RETRIES + ")...", false));
        } else {
            TikTokUrlValidator.LinkMediaType linkType = TikTokUrlValidator.detectLinkMediaType(url);
            if (linkType == TikTokUrlValidator.LinkMediaType.IMAGE) {
                statusMessage.setValue(new UiMessage("Enlace de imagen detectado. Analizando con TikWM...", false));
            } else if (linkType == TikTokUrlValidator.LinkMediaType.VIDEO) {
                statusMessage.setValue(new UiMessage("Enlace de video detectado. Analizando con TikWM...", false));
            } else {
                statusMessage.setValue(new UiMessage("Analizando enlace con TikWM...", false));
            }
        }
        videoInfo.setValue(null);

        tikTokRepository.analyzeTikTokLink(url, new RepositoryCallback<VideoInfo>() {
            @Override
            public void onSuccess(VideoInfo data) {
                retryCount = 0;
                videoInfo.postValue(data);
                if (data != null && data.isSlideshow()) {
                    int imageCount = data.getImageUrls().size();
                    String message = imageCount == 1
                            ? "Se verificó que el enlace es una imagen (1 foto disponible)."
                            : "Se verificó que el enlace es una galería (" + imageCount + " imágenes disponibles).";
                    statusMessage.postValue(new UiMessage(message, false));
                } else {
                    statusMessage.postValue(new UiMessage("Se verificó que el enlace es un video. Puedes descargar video o audio.", false));
                }
                isLoading.postValue(false);
            }

            @Override
            public void onError(String message) {
                if (TikWmRepository.isRetryableError(message) && retryCount < MAX_RETRIES) {
                    retryCount++;
                    retryHandler.postDelayed(() -> analyzeVideo(url, true), 2000); // Wait 2 seconds before retry
                    return;
                }
                
                String finalMessage = message;
                if (retryCount > 0) {
                    finalMessage = "Error tras reintentar: " + message;
                }
                
                statusMessage.postValue(new UiMessage(finalMessage, true));
                isLoading.postValue(false);
            }
        });
    }

    public void cancelAnalysis() {
        retryHandler.removeCallbacksAndMessages(null);
        tikTokRepository.cancelActiveRequest();
        isLoading.setValue(false);
        statusMessage.setValue(new UiMessage("Análisis cancelado.", false));
    }

    @Override
    protected void onCleared() {
        retryHandler.removeCallbacksAndMessages(null);
        tikTokRepository.cancelActiveRequest();
        super.onCleared();
    }

    public static final class UiMessage {
        private final String text;
        private final boolean isError;

        public UiMessage(String text, boolean isError) {
            this.text = text;
            this.isError = isError;
        }

        public String getText() {
            return text;
        }

        public boolean isError() {
            return isError;
        }
    }
}
