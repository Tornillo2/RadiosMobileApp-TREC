package com.mobile.radiosmobile.Adapter;

import com.google.gson.annotations.SerializedName;

public class Podcasts {
    private String name;
    private String image;
    private String type;
    private String url;


    public Podcasts(String name, String image, String type, String url) {

        this.name = name;
        this.image = image;
        this.type = type;
        this.url = url;


    }

    /*
     *GETTERS AND SETTERS
     */

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public String getImage() {
        return image;
    }

    public String getUrl() {
        return url;
    }

}
