package com.mobile.radiosmobile.Service_android_auto;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class ApiResponse {

    @SerializedName("type")
    public String type;

    @SerializedName("name")
    public String name;

    @SerializedName("json")
    public List<JsonContent> json;

    public static class JsonContent {
        @SerializedName("name")
        public String name;

        @SerializedName("image")
        public String image;

        @SerializedName("nom")
        public String nom;

        @SerializedName("url_logo")
        public String url_logo;

        @SerializedName("url_musica")
        public String url_musica;

        @SerializedName("url_epg")
        public String url_epg;

        @SerializedName("currentEpgTitle")
        public String current_epg_title;

        @SerializedName("name_podcast")
        public String name_podcast;

        @SerializedName("image_podcast")
        public String image_podcast;

        @SerializedName("type_podcast")
        public String type_podcast;

        @SerializedName("url_podcast")
        public String url_podcast;

        @SerializedName("url")
        public String url;
    }
}
