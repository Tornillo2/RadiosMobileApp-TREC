package com.mobile.radiosmobile.Adapter;

import com.google.gson.annotations.SerializedName;

public class Radios {
    private String nom;
    private String url_logo;
    private String url_musica;
    private int si_te_podcast;
    private String url_epg;
    private Boolean can_rewind;


    public Radios(String nom, String url_logo, String url_musica, int si_te_podcast, String url_epg, Boolean can_rewind) {

        this.nom = nom;
        this.url_logo = url_logo;
        this.url_musica = url_musica;
        this.si_te_podcast = si_te_podcast;
        this.url_epg = url_epg;
        this.can_rewind = can_rewind;


    }

    /*
     *GETTERS AND SETTERS
     */

    public String getNom() {
        return nom;
    }

    public String getUrl_logo() {
        return url_logo;
    }

    public String getUrl_musica() {
        return url_musica;
    }

    public String getUrl_epg() {
        return url_epg;
    }

    public Boolean getCan_rewind() {
        return can_rewind;
    }
}
