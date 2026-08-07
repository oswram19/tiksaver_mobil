package com.oswram.tiksaver_mobil;

import retrofit2.Call;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.POST;

public interface TikWmApiService {
    @FormUrlEncoded
    @POST("api/")
    Call<TikWmResponse> analyzeVideo(
            @Field("url") String url,
            @Field("hd") int hd
    );
}
