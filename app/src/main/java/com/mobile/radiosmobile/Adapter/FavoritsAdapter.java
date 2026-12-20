package com.mobile.radiosmobile.Adapter;

public class FavoritsAdapter {
    public FavoritsAdapter(String name, String url,String iamtge) {
        this.name = name;
        this.url = url;
        this.imatge = iamtge;
    }
    private String name;
    private String url;
    private String imatge;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getImatge() {
        return imatge;
    }

    public void setImatge(String imatge) {
        this.imatge = imatge;
    }

}
