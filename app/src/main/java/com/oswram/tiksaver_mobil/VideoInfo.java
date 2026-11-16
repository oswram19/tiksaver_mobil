package com.oswram.tiksaver_mobil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class VideoInfo {
    private String title;
    private String thumbnailUrl;
    private String videoUrl; // active/selected URL
    private String audioUrl;
    private String authorName;
    private String authorUniqueId;
    private String authorAvatarUrl;
    private List<String> imageUrls = new ArrayList<>();
    private Integer durationSeconds;

    // Different video sizes / qualities
    private String hdVideoUrl;
    private Long hdSize;
    private String sdVideoUrl;
    private Long sdSize;
    private String wmVideoUrl;
    private Long wmSize;

    // Engagement stats & metadata
    private Long likesCount;
    private Long commentsCount;
    private Long sharesCount;
    private Long viewsCount;
    private Long createTime;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    public String getAudioUrl() {
        return audioUrl;
    }

    public void setAudioUrl(String audioUrl) {
        this.audioUrl = audioUrl;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getAuthorUniqueId() {
        return authorUniqueId;
    }

    public void setAuthorUniqueId(String authorUniqueId) {
        this.authorUniqueId = authorUniqueId;
    }

    public String getAuthorAvatarUrl() {
        return authorAvatarUrl;
    }

    public void setAuthorAvatarUrl(String authorAvatarUrl) {
        this.authorAvatarUrl = authorAvatarUrl;
    }

    public List<String> getImageUrls() {
        return Collections.unmodifiableList(imageUrls);
    }

    public void setImageUrls(List<String> imageUrls) {
        this.imageUrls = imageUrls == null ? new ArrayList<>() : new ArrayList<>(imageUrls);
    }

    public boolean isSlideshow() {
        return imageUrls != null && !imageUrls.isEmpty();
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getHdVideoUrl() {
        return hdVideoUrl;
    }

    public void setHdVideoUrl(String hdVideoUrl) {
        this.hdVideoUrl = hdVideoUrl;
    }

    public Long getHdSize() {
        return hdSize;
    }

    public void setHdSize(Long hdSize) {
        this.hdSize = hdSize;
    }

    public String getSdVideoUrl() {
        return sdVideoUrl;
    }

    public void setSdVideoUrl(String sdVideoUrl) {
        this.sdVideoUrl = sdVideoUrl;
    }

    public Long getSdSize() {
        return sdSize;
    }

    public void setSdSize(Long sdSize) {
        this.sdSize = sdSize;
    }

    public String getWmVideoUrl() {
        return wmVideoUrl;
    }

    public void setWmVideoUrl(String wmVideoUrl) {
        this.wmVideoUrl = wmVideoUrl;
    }

    public Long getWmSize() {
        return wmSize;
    }

    public void setWmSize(Long wmSize) {
        this.wmSize = wmSize;
    }

    public Long getLikesCount() {
        return likesCount;
    }

    public void setLikesCount(Long likesCount) {
        this.likesCount = likesCount;
    }

    public Long getCommentsCount() {
        return commentsCount;
    }

    public void setCommentsCount(Long commentsCount) {
        this.commentsCount = commentsCount;
    }

    public Long getSharesCount() {
        return sharesCount;
    }

    public void setSharesCount(Long sharesCount) {
        this.sharesCount = sharesCount;
    }

    public Long getViewsCount() {
        return viewsCount;
    }

    public void setViewsCount(Long viewsCount) {
        this.viewsCount = viewsCount;
    }

    public Long getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Long createTime) {
        this.createTime = createTime;
    }
}
