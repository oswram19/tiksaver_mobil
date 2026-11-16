package com.oswram.tiksaver_mobil;

import com.google.gson.annotations.SerializedName;

@SuppressWarnings("unused")
public class TikWmAuthor {
    private String id;
    @SerializedName("unique_id")
    private String uniqueId;
    private String nickname;
    private String avatar;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUniqueId() {
        return uniqueId;
    }

    public void setUniqueId(String uniqueId) {
        this.uniqueId = uniqueId;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }
}
