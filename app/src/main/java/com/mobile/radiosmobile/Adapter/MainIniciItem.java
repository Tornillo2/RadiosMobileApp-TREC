package com.mobile.radiosmobile.Adapter;

import org.json.JSONArray;
import java.util.List;

public class MainIniciItem {
    public static final int TYPE_SLIDE = 0;
    public static final int TYPE_RADIOS = 1;
    public static final int TYPE_PODCASTS = 2;
    public static final int TYPE_LIST = 3;
    public static final int TYPE_IMAGE = 4;

    private int type;
    private String title;
    private Object data;
    
    // Image specific fields
    private String urlImage;
    private String urlAudio;
    private String urlImageStation;
    private String typeStation;
    private String nameStation;
    private String epgStation;
    private boolean withNumbers;

    public MainIniciItem(int type, Object data) {
        this.type = type;
        this.data = data;
    }

    public MainIniciItem(int type, String title, Object data) {
        this.type = type;
        this.title = title;
        this.data = data;
    }

    public int getType() { return type; }
    public String getTitle() { return title; }
    public Object getData() { return data; }
    public boolean isWithNumbers() { return withNumbers; }
    public void setWithNumbers(boolean withNumbers) { this.withNumbers = withNumbers; }

    public String getUrlImage() { return urlImage; }
    public void setUrlImage(String urlImage) { this.urlImage = urlImage; }

    public String getUrlAudio() { return urlAudio; }
    public void setUrlAudio(String urlAudio) { this.urlAudio = urlAudio; }

    public String getUrlImageStation() { return urlImageStation; }
    public void setUrlImageStation(String urlImageStation) { this.urlImageStation = urlImageStation; }

    public String getTypeStation() { return typeStation; }
    public void setTypeStation(String typeStation) { this.typeStation = typeStation; }

    public String getNameStation() { return nameStation; }
    public void setNameStation(String nameStation) { this.nameStation = nameStation; }

    public String getEpgStation() { return epgStation; }
    public void setEpgStation(String epgStation) { this.epgStation = epgStation; }
}
