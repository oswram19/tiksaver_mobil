package com.oswram.tiksaver_mobil;

@SuppressWarnings("unused")
public class TikWmResponse {
    private Integer code;
    private String msg;
    private TikWmData data;

    public Integer getCode() {
        return code;
    }

    public void setCode(Integer code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public TikWmData getData() {
        return data;
    }

    public void setData(TikWmData data) {
        this.data = data;
    }
}
