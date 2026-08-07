package com.oswram.tiksaver_mobil;

public class TikTokRepository {
    private final TikWmRepository tikWmRepository;

    public TikTokRepository() {
        this(new TikWmRepository());
    }

    TikTokRepository(TikWmRepository tikWmRepository) {
        this.tikWmRepository = tikWmRepository;
    }

    public void analyzeTikTokLink(String url, RepositoryCallback<VideoInfo> callback) {
        tikWmRepository.analyzeVideo(url, callback);
    }

    public void cancelActiveRequest() {
        tikWmRepository.cancelActiveRequest();
    }
}
