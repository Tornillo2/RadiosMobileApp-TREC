package com.mobile.radiosmobile.Fragments;

import static android.graphics.Color.rgb;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.Activities.SongsDownload;
import com.mobile.radiosmobile.Components.Animations;
import com.mobile.radiosmobile.Activities.Historial;
import com.mobile.radiosmobile.Activities.Preferits;
import com.mobile.radiosmobile.Api.ApiUtils;
import com.mobile.radiosmobile.Services.PlaybackHelper;
import androidx.media3.common.util.UnstableApi;
import com.mobile.radiosmobile.R;
import com.squareup.picasso.Picasso;


import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;


@UnstableApi
public class Biblioteca extends Fragment {
    SharedPreferences.Editor myEditor;
    Boolean isExpanded;
    SharedPreferences myPreferences;
    View root_activity;

    TextView badge;
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_podcasts, container, false);
        root_activity = root;
        badge = root.findViewById(R.id.badgeLlistes);
        TextView textView1 = root.findViewById(R.id.textView7);
        textView1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(
                        getActivity(), Preferits.class);
                startActivity(i);
                getActivity().overridePendingTransition(R.anim.one, R.anim.two);
            }
        });

        TextView historial = root.findViewById(R.id.historial);
        historial.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(
                        getActivity(), Historial.class);
                startActivity(i);
                getActivity().overridePendingTransition(R.anim.one, R.anim.two);
            }
        });

        TextView llistes = root.findViewById(R.id.llistes);
        llistes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                /*Intent i = new Intent(
                        getActivity(), Llistes_musica.class);
                startActivity(i);
                getActivity().overridePendingTransition(R.anim.one, R.anim.two);*/
                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                builder.setTitle("Opció no disponible")
                        .setMessage("Aquesta opció actualment no està disponible, ja t'avisarem un cop ho estigui. Perdonin les molèsties.")
                        .setPositiveButton("Ok", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                // Código a ejecutar al hacer clic en el botón
                                dialog.dismiss();
                            }
                        });

                AlertDialog dialog = builder.create();
                dialog.show();
            }
        });

        TextView baixades = root.findViewById(R.id.baixades);
        baixades.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(
                        getActivity(), SongsDownload.class);
                startActivity(i);
                getActivity().overridePendingTransition(R.anim.one, R.anim.two);
            }
        });


        ImageButton imageButton = root.findViewById(R.id.viewMoreBtn);
        TextView textView = root.findViewById(R.id.textView4);
        LinearLayout layout = root.findViewById(R.id.layout);
        textView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Animations.toggleArrow(imageButton, isExpanded);
                if (isExpanded){
                    Animations.collapse(layout);
                    isExpanded = false;
                }else {
                    Animations.expand(layout);
                    isExpanded = true;
                }
            }
        });




        isExpanded = false;
        imageButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.i("click","boto mes clicat");
                Animations.toggleArrow(v, isExpanded);
                if (isExpanded){
                    Animations.collapse(layout);
                    isExpanded = false;
                }else {
                    Animations.expand(layout);
                    isExpanded = true;
                }
            }
        });
        myPreferences = PreferenceManager.getDefaultSharedPreferences(getActivity());
        myEditor = myPreferences.edit();

        actualitzar_podcast();



        // radio
        actualitzar_radio();

        new CountNovetatLlistes().execute();
        return root;
    }
    public void actualitzar_radio(){
        RoundedImageView imageView1 = root_activity.findViewById(R.id.imatge_continuar_radio);
        TextView textView1 = root_activity.findViewById(R.id.text_radio);

        if (myPreferences.getString("name_radio",null) != null) {

            textView1.setText(myPreferences.getString("name_radio", null));
            Picasso.get().load(myPreferences.getString("imatge_radio", null)).into(imageView1);

            imageView1.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (myPreferences.getString("name_radio",null) != null) {

                            PlaybackHelper.play(getActivity(), myPreferences.getString("url_radio", null), myPreferences.getString("name_radio", null), myPreferences.getString("imatge_radio", null), "radio", null, 0, false);
                        getActivity().overridePendingTransition(R.anim.right_in, R.anim.right_out);



                    } else {
                        Snackbar.make(imageView1,"No es pot reproduir",Snackbar.LENGTH_LONG).show();
                    }
                }
            });

        } else {
            imageView1.setImageResource(R.drawable.baseline_close_24);
        }
        new CountDownTimer(1000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {

            }

            @Override
            public void onFinish() {
                actualitzar_radio();
            }
        }.start();
    }

    @SuppressLint("ResourceAsColor")
    public void actualitzar_podcast() {
        RoundedImageView imageView = root_activity.findViewById(R.id.imatge_continuar_podcast);
        TextView textView = root_activity.findViewById(R.id.text_podcast);
        CircularProgressIndicator circularProgressIndicator = root_activity.findViewById(R.id.progress_podcast);
        if (myPreferences.getString("name",null) != null) {

            textView.setText(myPreferences.getString("name", null));
            Picasso.get().load(myPreferences.getString("imatge", null)).into(imageView);
            final RemoteMediaClient[] remoteMediaClient = new RemoteMediaClient[1];
            imageView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (myPreferences.getString("name",null) != null) {



                            PlaybackHelper.play(getActivity(), myPreferences.getString("url", null), myPreferences.getString("name", null), myPreferences.getString("imatge", null), "podcast", null, myPreferences.getLong("position", 0), true);
                        getActivity().overridePendingTransition(R.anim.right_in, R.anim.right_out);



                    } else {
                        Snackbar.make(imageView,"No es pot reproduir",Snackbar.LENGTH_LONG).show();
                    }
                }
            });
            if (remoteMediaClient[0] != null) {
                Log.i("position", remoteMediaClient[0].getApproximateStreamPosition() + "");
            }

            circularProgressIndicator.setMax(Math.toIntExact(myPreferences.getLong("tot", 0)));
            circularProgressIndicator.setIndicatorColor(R.color.indicator);
            circularProgressIndicator.setProgress(Math.toIntExact(myPreferences.getLong("position", 0)));
        } else {
            imageView.setImageResource(R.drawable.baseline_close_24);
        }
        new CountDownTimer(1000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {

            }

            @Override
            public void onFinish() {
                actualitzar_podcast();
            }
        }.start();
    }
    @Override
    public void onDestroy() {
        Log.i("destruit","si");

        super.onDestroy();

    }

    public class CountNovetatLlistes extends AsyncTask<Void, Void, Integer> {
        @Override
        protected Integer doInBackground(Void... voids) {
            int novetatCount = 0;

            try {
                // Crea un cliente OkHttp
                OkHttpClient client = new OkHttpClient();

                // URL del JSON
                String url = ApiUtils.mode+ApiUtils.domain+ApiUtils.port+ApiUtils.directori+ApiUtils.llistes+ApiUtils.key;

                // Crea una solicitud GET
                Request request = new Request.Builder()
                        .url(url)
                        .build();

                // Realiza la solicitud y obtiene la respuesta
                okhttp3.Response response = client.newCall(request).execute();

                if (response.isSuccessful()) {
                    // La solicitud fue exitosa
                    ResponseBody responseBody = response.body();
                    if (responseBody != null) {
                        String jsonStr = responseBody.string();

                        // Parsea el JSON
                        JSONArray jsonArray = new JSONArray(jsonStr);

                        // Itera a través de los elementos del JSON
                        for (int i = 0; i < jsonArray.length(); i++) {
                            JSONObject jsonObject = jsonArray.getJSONObject(i);

                            // Verifica si el elemento "novetat" existe y tiene valor "1"
                            if (jsonObject.has("novetat") && jsonObject.getInt("novetat") == 1) {
                                // El elemento "novetat" con valor "1" existe en este objeto JSON
                                novetatCount++;
                            }
                        }
                    }
                } else {
                    // La solicitud no fue exitosa
                    System.out.println("Error en la solicitud: " + response.code());
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            return novetatCount;
        }

        @Override
        protected void onPostExecute(Integer novetats) {
            if (novetats != 0){

                badge.setVisibility(View.VISIBLE);
                badge.setText(novetats+"");
            }
        }
    }

}