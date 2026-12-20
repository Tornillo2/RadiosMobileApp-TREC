package com.mobile.radiosmobile.Fragments;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.cast.framework.CastContext;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.Session;
import com.google.android.gms.cast.framework.SessionManager;
import com.google.android.gms.cast.framework.SessionManagerListener;
import com.google.android.material.snackbar.Snackbar;
import com.mobile.radiosmobile.Adapter.ListItems;
import com.mobile.radiosmobile.Adapter.MainIniciAdapter;
import com.mobile.radiosmobile.Adapter.MainIniciItem;
import com.mobile.radiosmobile.Adapter.Novetats;
import com.mobile.radiosmobile.Adapter.Podcasts;
import com.mobile.radiosmobile.Adapter.Radios;
import com.mobile.radiosmobile.Api.ApiUtils;
import com.mobile.radiosmobile.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import androidx.media3.common.util.UnstableApi;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

@UnstableApi
public class Inici extends Fragment {

    public CastContext mCastContext;
    private ConstraintLayout loading;
    private RecyclerView recyclerView;
    private MainIniciAdapter mainAdapter;
    private List<MainIniciItem> iniciItems = new ArrayList<>();

    @Override
    public void onResume() {
        super.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
    }


    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_radios, container, false);


        loading = root.findViewById(R.id.loading);
        recyclerView = root.findViewById(R.id.recyclerViewInici);
        recyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        recyclerView.setHasFixedSize(true);
        recyclerView.setItemViewCacheSize(20);
        
        mainAdapter = new MainIniciAdapter(getActivity(), iniciItems);
        recyclerView.setAdapter(mainAdapter);

        String url = ApiUtils.mode + ApiUtils.domain + ApiUtils.port + ApiUtils.directori + ApiUtils.inici + ApiUtils.key;
        obtenerJson(url);

        return root;
    }

    public void obtenerJson(final String url) {
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder().url(url).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                e.printStackTrace();
                Snackbar.make(getContext(),getView(),"No s'ha pogut carregar el contingut. Torna-ho a provar d'aquí uns segons.",Snackbar.LENGTH_LONG).show();
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (response.isSuccessful() && response.body() != null) {
                    final String json = response.body().string();
                    // Procesar JSON en segundo plano
                    List<MainIniciItem> items = parseJsonInBackground(json);
                    if (isAdded() && getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            loading.setVisibility(View.GONE);
                            iniciItems.clear();
                            iniciItems.addAll(items);
                            mainAdapter.notifyDataSetChanged();
                        });
                    }
                }
            }
        });
    }

    private List<MainIniciItem> parseJsonInBackground(String json) {
        List<MainIniciItem> items = new ArrayList<>();
        try {
            JSONArray jsonArray = new JSONArray(json);
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject jsonObject = jsonArray.getJSONObject(i);
                String type = jsonObject.getString("type");

                switch (type) {
                    case "slide":
                        items.add(new MainIniciItem(MainIniciItem.TYPE_SLIDE, parseSlide(jsonObject.getJSONArray("json"))));
                        break;
                    case "radios":
                        items.add(new MainIniciItem(MainIniciItem.TYPE_RADIOS, "RÀDIOS" + (jsonObject.has("name") ? jsonObject.getString("name") : ""), parseRadios(jsonObject.getJSONArray("json"))));
                        saveRadiosToPreferences(jsonObject.getJSONArray("json").toString());
                        break;
                    case "podcasts":
                        items.add(new MainIniciItem(MainIniciItem.TYPE_PODCASTS, "PÒDCASTS" + (jsonObject.has("name") ? jsonObject.getString("name") : ""), parsePodcasts(jsonObject.getJSONArray("json"))));
                        break;
                    case "image":
                        MainIniciItem imgItem = new MainIniciItem(MainIniciItem.TYPE_IMAGE, 
                                jsonObject.has("name_text") ? jsonObject.getString("name_text") : null, null);
                        imgItem.setUrlImage(jsonObject.getString("url"));
                        imgItem.setUrlAudio(jsonObject.getString("url_audio"));
                        imgItem.setUrlImageStation(jsonObject.getString("url_image_station"));
                        imgItem.setTypeStation(jsonObject.getString("type_station"));
                        imgItem.setNameStation(jsonObject.getString("name_station"));
                        imgItem.setEpgStation(jsonObject.getString("epg_station"));
                        items.add(imgItem);
                        break;
                    case "list":
                        MainIniciItem listItem = new MainIniciItem(MainIniciItem.TYPE_LIST, jsonObject.getString("name"), parseList(jsonObject.getJSONArray("json")));
                        listItem.setWithNumbers(jsonObject.getBoolean("numbers"));
                        items.add(listItem);
                        break;
                }
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return items;
    }

    private List<Novetats> parseSlide(JSONArray slideArray) throws JSONException {
        List<Novetats> list = new ArrayList<>();
        for (int i = 0; i < slideArray.length(); i++) {
            JSONObject item = slideArray.getJSONObject(i);
            list.add(new Novetats(item.getString("name"), item.getString("image")));
        }
        return list;
    }

    private List<Radios> parseRadios(JSONArray radiosArray) throws JSONException {
        List<Radios> list = new ArrayList<>();
        for (int i = 0; i < radiosArray.length(); i++) {
            JSONObject radio = radiosArray.getJSONObject(i);
            list.add(new Radios(radio.getString("nom"), radio.getString("url_logo"), radio.getString("url_musica"), 
                    radio.getInt("si_epg"), radio.getString("url_epg"), 
                    radio.has("can_rewind") ? radio.getBoolean("can_rewind") : false));
        }
        return list;
    }

    private List<Podcasts> parsePodcasts(JSONArray podcastsArray) throws JSONException {
        List<Podcasts> list = new ArrayList<>();
        for (int i = 0; i < podcastsArray.length(); i++) {
            JSONObject podcast = podcastsArray.getJSONObject(i);
            list.add(new Podcasts(podcast.getString("name_podcast"), podcast.getString("image_podcast"), 
                    podcast.getString("type_podcast"), podcast.getString("url_podcast")));
        }
        return list;
    }

    private List<ListItems> parseList(JSONArray listArray) throws JSONException {
        List<ListItems> list = new ArrayList<>();
        for (int i = 0; i < listArray.length(); i++) {
            JSONObject item = listArray.getJSONObject(i);
            list.add(new ListItems(item.getString("name"), item.getString("image"), item.getString("type"), 
                    item.getString("url"), item.has("new") ? item.getBoolean("new") : false));
        }
        return list;
    }

    public void saveRadiosToPreferences(String json) {
        if (getActivity() == null) return;
        SharedPreferences prefs = getActivity().getSharedPreferences("Radios", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("radios_data", json);
        editor.apply();
    }

}
