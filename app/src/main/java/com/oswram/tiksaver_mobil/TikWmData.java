package com.oswram.tiksaver_mobil;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class TikWmData {
    private String id;
    private String title;
    private String cover;
    @SerializedName("origin_cover")
    private String originCover;
    private String play;
    @SerializedName("hdplay")
    private String hdPlay;
    @SerializedName("wmplay")
    private String wmPlay;
    private String music;
    @SerializedName("images")
    private List<String> images;
    private Integer duration;
    private TikWmAuthor author;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCover() {
        return cover;
    }

    public void setCover(String cover) {
        this.cover = cover;
    }

    public String getOriginCover() {
        return originCover;
    }

    public void setOriginCover(String originCover) {
        this.originCover = originCover;
    }

    public String getPlay() {
        return play;
    }

    public void setPlay(String play) {
        this.play = play;
    }

    public String getHdPlay() {
        return hdPlay;
    }

    public void setHdPlay(String hdPlay) {
        this.hdPlay = hdPlay;
    }

    public String getWmPlay() {
        return wmPlay;
    }

    public void setWmPlay(String wmPlay) {
        this.wmPlay = wmPlay;
    }

    public String getMusic() {
        return music;
    }

    public void setMusic(String music) {
        this.music = music;
    }

    public List<String> getImages() {
        return images;
    }

    public void setImages(List<String> images) {
        this.images = images;
    }

    public Integer getDuration() {
        return duration;
    }

    public void setDuration(Integer duration) {
        this.duration = duration;
    }

    public TikWmAuthor getAuthor() {
        return author;
    }

    public void setAuthor(TikWmAuthor author) {
        this.author = author;
    }
}
