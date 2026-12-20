package com.mobile.radiosmobile.Adapter;

public class HistorialAdapter {
    public HistorialAdapter(String name, String url,String iamtge,long now, long tot) {
        this.name = name;
        this.url = url;
        this.imatge = iamtge;
        this.now = now;
        this.tot = tot;
    }
    private String name;
    private String url;
    private String imatge;
    private long tot;
    private long now;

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

    public long getTot() {
        return tot;
    }

    public void setTot(long tot) {
        this.tot = tot;
    }
    public long getNow() {
        return now;
    }

    public void setNow(long now) {
        this.now = now;
    }

}
