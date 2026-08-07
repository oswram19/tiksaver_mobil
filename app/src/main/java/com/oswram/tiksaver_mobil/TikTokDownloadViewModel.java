package com.oswram.tiksaver_mobil;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class TikTokDownloadViewModel extends ViewModel {
    private final TikTokRepository tikTokRepository;
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<VideoInfo> videoInfo = new MutableLiveData<>();
    private final MutableLiveData<UiMessage> statusMessage = new MutableLiveData<>(new UiMessage("", false));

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
        if (Boolean.TRUE.equals(isLoading.getValue())) {
            return;
        }

        isLoading.setValue(true);
        statusMessage.setValue(new UiMessage("Analizando enlace con TikWM...", false));
        videoInfo.setValue(null);

        tikTokRepository.analyzeTikTokLink(url, new RepositoryCallback<VideoInfo>() {
            @Override
            public void onSuccess(VideoInfo data) {
                videoInfo.postValue(data);
                statusMessage.postValue(new UiMessage("Análisis completado. Puedes descargar video o audio.", false));
                isLoading.postValue(false);
            }

            @Override
            public void onError(String message) {
                statusMessage.postValue(new UiMessage(message, true));
                isLoading.postValue(false);
            }
        });
    }

    @Override
    protected void onCleared() {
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
