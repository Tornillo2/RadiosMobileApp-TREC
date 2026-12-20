package com.mobile.radiosmobile.Service_android_auto;


import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Url;

public interface ApiService {
    @GET
    Call<List<ApiResponse>> getApiResponse(@Url String url);
}
