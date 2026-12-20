package com.mobile.radiosmobile.Fragments;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mobile.radiosmobile.Activities.MainActivity;
import com.mobile.radiosmobile.Adapter.FavoritsAdapter;
import com.mobile.radiosmobile.Adapter.PodcastEpisodesAdapter;
import com.mobile.radiosmobile.Adapter.RSSAdapter;
import com.mobile.radiosmobile.Adapter.SongsDownloadAdapter;
import com.mobile.radiosmobile.Api.ApiUtils;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.PlaybackHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import androidx.media3.common.util.UnstableApi;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

@UnstableApi
public class PodcastRssFragment extends Fragment {

    private static final String ARG_URL = "url";
    private static final String ARG_NAME = "name";

    private String podcastUrl;
    private String podcastName;

    private RecyclerView recyclerViewEpisodes;
    private View progressBar;

    private PodcastEpisodesAdapter episodesAdapter;
    private final List<RSSAdapter> episodesList = new ArrayList<>();

    public static PodcastRssFragment newInstance(String url, String name) {
        PodcastRssFragment fragment = new PodcastRssFragment();
        Bundle args = new Bundle();
        args.putString(ARG_URL, url);
        args.putString(ARG_NAME, name);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            podcastUrl = getArguments().getString(ARG_URL);
            podcastName = getArguments().getString(ARG_NAME);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).uncheckBottomNav();
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_podcast_rss, container, false);

        recyclerViewEpisodes = root.findViewById(R.id.recyclerViewEpisodes);
        progressBar = root.findViewById(R.id.progressBar4);

        recyclerViewEpisodes.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerViewEpisodes.setHasFixedSize(true);
        recyclerViewEpisodes.setItemViewCacheSize(20);

        episodesAdapter = new PodcastEpisodesAdapter(getContext(), episodesList, episode -> {
            PlaybackHelper.play(requireContext(), episode.getUrl(), episode.getName(), episode.getImatge(), "podcast", null, 0, true);
        }, (episode, view) -> {
            PopupMenu popupMenu = new PopupMenu(requireContext(), view);
            popupMenu.getMenu().add(0, 1, 0, "Afegir a preferits");
            popupMenu.getMenu().add(0, 2, 1, "Descarregar");
            popupMenu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    saveFavorites(episode);
                    return true;
                } else if (item.getItemId() == 2) {
                    Toast.makeText(getContext(), "Descarregant...", Toast.LENGTH_SHORT).show();
                    DownloadPodcastTask task = new DownloadPodcastTask();
                    task.setContext(requireContext(), episode.getName());
                    task.execute(episode.getUrl());
                    return true;
                }
                return false;
            });
            popupMenu.show();
        });



        recyclerViewEpisodes.setAdapter(episodesAdapter);

        if (podcastUrl != null) {
            fetchRssFeed(podcastUrl);
        }

        return root;
    }

    private void saveFavorites(RSSAdapter episode) {
        if (getContext() == null) return;
        SharedPreferences sharedPreferences = requireContext().getSharedPreferences("Favorit", Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String json = sharedPreferences.getString("courses", null);
        Type type = new TypeToken<ArrayList<FavoritsAdapter>>() {}.getType();
        ArrayList<FavoritsAdapter> list = gson.fromJson(json, type);
        if (list == null) {
            list = new ArrayList<>();
        }
        list.add(new FavoritsAdapter(episode.getName(), episode.getUrl(), episode.getImatge()));
        sharedPreferences.edit().putString("courses", gson.toJson(list)).apply();
        Toast.makeText(requireContext(), "Afegit correctament!", Toast.LENGTH_SHORT).show();
    }

    private void saveSongDownload(String name, String url) {
        if (getContext() == null) return;
        SharedPreferences sharedPreferences = requireContext().getSharedPreferences("SongsDownload", Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String json = sharedPreferences.getString("courses", null);
        Type type = new TypeToken<ArrayList<SongsDownloadAdapter>>() {}.getType();
        ArrayList<SongsDownloadAdapter> list = gson.fromJson(json, type);
        if (list == null) {
            list = new ArrayList<>();
        }
        list.add(new SongsDownloadAdapter(name, url));
        sharedPreferences.edit().putString("courses", gson.toJson(list)).apply();
    }

    private class DownloadPodcastTask extends AsyncTask<String, Integer, String> {
        private android.app.ProgressDialog mPDialog;
        private Context mContext;
        private String songName;

        void setContext(Context context, String name) {
            mContext = context;
            songName = name;
            if (context instanceof android.app.Activity) {
                ((android.app.Activity) context).runOnUiThread(() -> {
                    mPDialog = new android.app.ProgressDialog(mContext);
                    mPDialog.setMessage("DESCARREGANT Si us plau, espereu...");
                    mPDialog.setIndeterminate(true);
                    mPDialog.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
                    mPDialog.setCancelable(false);
                    mPDialog.show();
                });
            }
        }

        @Override
        protected void onPreExecute() {
            super.onPreExecute();
            if (mPDialog != null) mPDialog.show();
        }

        @Override
        protected String doInBackground(String... urls) {
            String url = urls[0];
            String filename = url.substring(url.lastIndexOf("/") + 1);
            if (filename.contains("?")) {
                filename = filename.split("\\?")[0];
            }

            File file = new File(mContext.getExternalFilesDir(null), filename);
            if (file.exists()) {
                return "Aquest fitxer ja està descarregat";
            }
            try {
                OkHttpClient client = new OkHttpClient();
                Request request = new Request.Builder().url(url).build();
                Response response = client.newCall(request).execute();

                long downloaded = 0;
                long total = response.body().contentLength();

                byte[] buffer = new byte[1024];
                int read;
                InputStream inputStream = response.body().byteStream();
                OutputStream outputStream = new FileOutputStream(file);
                String path = file.getAbsolutePath();

                while ((read = inputStream.read(buffer)) != -1) {
                    downloaded += read;
                    publishProgress((int) (downloaded * 100 / total));
                    outputStream.write(buffer, 0, read);
                }

                outputStream.flush();
                outputStream.close();
                inputStream.close();

                saveSongDownload(songName, path);

                return null;
            } catch (Exception e) {
                e.printStackTrace();
                if (file.exists()) {
                    file.delete();
                }
                return e.toString();
            }
        }

        @Override
        protected void onProgressUpdate(Integer... values) {
            super.onProgressUpdate(values);
            if (mPDialog != null) {
                mPDialog.setIndeterminate(false);
                mPDialog.setMax(100);
                mPDialog.setProgress(values[0]);
            }
        }

        @Override
        protected void onPostExecute(String result) {
            if (mPDialog != null) mPDialog.dismiss();
            if (result != null) {
                Toast.makeText(mContext, "Error de descàrrega: " + result, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(mContext, "Fitxer descarregat correctament", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void fetchRssFeed(String url) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS) // Tiempo máximo para establecer la conexión
                .readTimeout(60, TimeUnit.SECONDS)    // Tiempo máximo entre bytes recibidos (descarga del RSS)
                .writeTimeout(60, TimeUnit.SECONDS)   // Tiempo máximo para enviar datos (útil en POST/PUT)
                .callTimeout(60, TimeUnit.SECONDS)    // Límite global para toda la petición (conexión + lectura/escritura)
                .build();

        Request request = new Request.Builder().url(url).build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                e.printStackTrace();
                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                    });
                }
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                String podcastTitle = podcastName;
                CharSequence podcastDesc = "";
                String podcastImage = "";
                List<RSSAdapter> parsedEpisodes = new ArrayList<>();

                if (response.isSuccessful() && response.body() != null) {
                    try {
                        String json = response.body().string();
                        JSONObject reader = new JSONObject(json);

                        podcastImage = reader.optString("image", "");
                        podcastTitle = reader.optString("title", podcastName);
                        String rawDesc = reader.optString("description", "");
                        if (!rawDesc.isEmpty()) {
                            try {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                    podcastDesc = Html.fromHtml(rawDesc, Html.FROM_HTML_MODE_LEGACY);
                                } else {
                                    podcastDesc = Html.fromHtml(rawDesc);
                                }
                            } catch (Exception e) {
                                podcastDesc = rawDesc;
                            }
                        }

                        JSONArray itemsArray = reader.optJSONArray("items");
                        if (itemsArray != null) {
                            for (int i = 0; i < itemsArray.length(); i++) {
                                JSONObject hero = itemsArray.optJSONObject(i);
                                if (hero == null) continue;

                                String name = hero.optString("title", "Episodi");

                                String link = "";
                                JSONArray enclosure = hero.optJSONArray("enclosures");
                                if (enclosure != null && enclosure.length() > 0) {
                                    JSONObject program = enclosure.optJSONObject(0);
                                    if (program != null) {
                                        link = program.optString("url", "");
                                    }
                                }
                                if (link.isEmpty()) {
                                    link = hero.optString("link", "");
                                }

                                String imatge = podcastImage;
                                JSONObject imageObj = hero.optJSONObject("itunes_image");
                                if (imageObj != null) {
                                    imatge = imageObj.optString("href", podcastImage);
                                }
                                if (imatge.isEmpty()) {
                                    imatge = ApiUtils.mode + ApiUtils.domain + ApiUtils.port + ApiUtils.directori +"getImage" + ApiUtils.key +"&url=tune.png";
                                }

                                parsedEpisodes.add(new RSSAdapter(name, link, imatge));
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                final String finalTitle = podcastTitle;
                final CharSequence finalDesc = podcastDesc;
                final String finalImage = podcastImage;

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        episodesAdapter.setHeaderData(finalTitle, finalDesc, finalImage);
                        episodesList.clear();
                        episodesList.addAll(parsedEpisodes);
                        episodesAdapter.notifyDataSetChanged();
                    });
                }
            }
        });
    }
}
