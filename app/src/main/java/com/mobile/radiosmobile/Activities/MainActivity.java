package com.mobile.radiosmobile.Activities;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.ProgressDialog;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.preference.PreferenceManager;
import android.text.InputType;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;


import com.google.android.gms.cast.framework.CastButtonFactory;
import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.mobile.radiosmobile.Fragments.PodcastRssFragment;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.FragmentManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.FileProvider;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.Insets;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textview.MaterialTextView;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.Api.ApiUtils;
import com.mobile.radiosmobile.BuildConfig;
import com.mobile.radiosmobile.Fragments.Biblioteca;
import com.mobile.radiosmobile.Fragments.Inici;
import com.mobile.radiosmobile.Fragments.Mes;
import com.mobile.radiosmobile.Fragments.Reproduint;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Receiver.BluetoothReceiver;
import com.mobile.radiosmobile.Services.BluetoothMonitorService;
import com.mobile.radiosmobile.Services.ExoplayerService;
import com.mobile.radiosmobile.Services.NotificationsService;
import com.mobile.radiosmobile.Services.ServicioHelper;

import com.squareup.picasso.Picasso;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import com.squareup.picasso.Target;
import jp.wasabeef.blurry.Blurry;
import android.widget.ImageView;
import java.util.Calendar;
import java.util.List;
import java.util.Objects;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;

import android.widget.ImageButton;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import androidx.media3.common.util.UnstableApi;
import com.mobile.radiosmobile.Services.PlaybackHelper;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

@UnstableApi
public class MainActivity extends AppCompatActivity {
    private MediaController mediaController;
    private ListenableFuture<MediaController> controllerFuture;
    private BottomSheetBehavior<ConstraintLayout> bottomSheetBehavior;
    private BluetoothReceiver receiver;


    TextView segons;
    TextView segons2;
    SharedPreferences myPreferences;
    BottomSheetDialog bottomSheetDialog;
    BottomSheetDialog bottomSheetDialog2;
    CountDownTimer countDownTimer2;
    CountDownTimer countDownTimer;
    SharedPreferences.Editor myEditor;
    AppBarLayout appBarLayout;

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        super.onCreateOptionsMenu(menu);
        getMenuInflater().inflate(R.menu.cast, menu);
        CastButtonFactory.setUpMediaRouteButton(getApplicationContext(),
                menu,
                R.id.media_route_menu_item);
        return true;
    }


    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent != null) {
            Bundle extras = intent.getExtras();
            if (extras != null) {
                if (extras.getBoolean("expand_player", false)) {
                    if (bottomSheetBehavior != null) {
                        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                    }
                }
                if (extras.getBoolean("start_playback", false)) {
                    String url = extras.getString("music_url");
                    String name = extras.getString("nom");
                    String image = extras.getString("image");
                    String queEs = extras.getString("que_es");
                    String epg = extras.getString("epg");
                    long position = extras.getLong("lloc", 0);
                    boolean canRewind = extras.getBoolean("can_rewind", true);
                    PlaybackHelper.play(this, url, name, image, queEs, epg, position, canRewind);
                }
                if (extras.containsKey("rss_url") && extras.containsKey("name")) {
                    String rssUrl = extras.getString("rss_url");
                    String rssName = extras.getString("name");
                    PodcastRssFragment fragment = PodcastRssFragment.newInstance(rssUrl, rssName);
                    getSupportFragmentManager().beginTransaction()
                            .replace(R.id.nav_host_fragment_activity_main, fragment)
                            .addToBackStack(null)
                            .commit();
                }
            }
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
    }


            @Override
    protected void onStart() {
        super.onStart();
        initializeController();
    }

    private void initializeController() {
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, ExoplayerService.class));
        controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();

                // Check current state immediately on connection
                int currentState = mediaController.getPlaybackState();
                boolean isPlayingNow = mediaController.isPlaying();
                if (bottomSheetBehavior != null) {
                    bottomSheetBehavior.setDraggable(isPlayingNow || currentState != Player.STATE_IDLE);
                }
                if (currentState != Player.STATE_IDLE && currentState != Player.STATE_ENDED) {
                    findViewById(R.id.ara).setVisibility(View.VISIBLE);
                    bottomSheetBehavior.setPeekHeight((int) (170 * getResources().getDisplayMetrics().density));
                } else {
                    findViewById(R.id.ara).setVisibility(View.GONE);
                    bottomSheetBehavior.setPeekHeight((int) (90 * getResources().getDisplayMetrics().density));
                }

                MaterialButton playPauseBtn = findViewById(R.id.playpause);
                if (playPauseBtn != null) {
                    playPauseBtn.setIconResource(isPlayingNow ? R.drawable.pause : R.drawable.play);
                }

                // Cargar metadatos inmediatamente al conectar con el servicio
                androidx.media3.common.MediaMetadata initialMetadata = mediaController.getMediaMetadata();
                if (initialMetadata.title == null && mediaController.getCurrentMediaItem() != null) {
                    initialMetadata = mediaController.getCurrentMediaItem().mediaMetadata;
                }
                updateMetadataUI(initialMetadata);

                mediaController.addListener(new Player.Listener() {
                    @Override
                    public void onIsPlayingChanged(boolean isPlaying) {
                        MaterialButton playPauseBtn = findViewById(R.id.playpause);
                        if (playPauseBtn != null) {
                            playPauseBtn.setIconResource(isPlaying ? R.drawable.pause : R.drawable.play);
                        }
                        if (bottomSheetBehavior != null) {
                            bottomSheetBehavior.setDraggable(isPlaying || mediaController.getPlaybackState() != Player.STATE_IDLE);
                        }
                    }

                    @Override
                    public void onPlaybackStateChanged(int playbackState) {
                        if (bottomSheetBehavior != null) {
                            boolean isPlaying = mediaController.isPlaying();
                            bottomSheetBehavior.setDraggable(isPlaying || playbackState != Player.STATE_IDLE);
                            if (playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED) {
                                findViewById(R.id.ara).setVisibility(View.VISIBLE);
                                bottomSheetBehavior.setPeekHeight((int) (170 * getResources().getDisplayMetrics().density));
                            } else {
                                findViewById(R.id.ara).setVisibility(View.GONE);
                                bottomSheetBehavior.setPeekHeight((int) (90 * getResources().getDisplayMetrics().density));
                            }
                        }
                    }
                    
                    @Override
                    public void onMediaMetadataChanged(androidx.media3.common.MediaMetadata metadata) {
                        updateMetadataUI(metadata);
                    }

                    @Override
                    public void onMediaItemTransition(@androidx.annotation.Nullable androidx.media3.common.MediaItem mediaItem, int reason) {
                        if (mediaItem != null) {
                            updateMetadataUI(mediaItem.mediaMetadata);
                        }
                    }
                });
            } catch (Exception e) {
                Log.e("MainActivity", "Controller connection failed", e);
            }
        }, MoreExecutors.directExecutor());
    }

    private void updateMetadataUI(androidx.media3.common.MediaMetadata metadata) {
        if (metadata == null) return;
        MaterialTextView textView = findViewById(R.id.text_ara);
        TextView textViewSubtitol = findViewById(R.id.text_ara_subtitol);
        TextView playerTitle = findViewById(R.id.text_reproduint_titol);
        ImageView blurredBg = findViewById(R.id.blurred_bg);

        if (metadata.title != null && textView != null) {
            textView.setText(metadata.title);
            if (playerTitle != null) {
                playerTitle.setText(metadata.title);
            }
        }
        if (metadata.artist != null && textViewSubtitol != null) {
            textViewSubtitol.setText(metadata.artist);
        } else if (metadata.displayTitle != null && textViewSubtitol != null) {
            textViewSubtitol.setText(metadata.displayTitle);
        } else if (textViewSubtitol != null) {
            textViewSubtitol.setText("Ràdio");
        }

        if (metadata.artworkUri != null && blurredBg != null) {
            Picasso.get().load(metadata.artworkUri).into(new Target() {
                @Override
                public void onBitmapLoaded(Bitmap bitmap, Picasso.LoadedFrom from) {
                    Blurry.with(MainActivity.this)
                            .radius(25)
                            .sampling(2)
                            .from(bitmap)
                            .into(blurredBg);
                }
                @Override public void onBitmapFailed(Exception e, Drawable errorDrawable) {}
                @Override public void onPrepareLoad(Drawable placeHolderDrawable) {}
            });
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
    }




    @Override
    protected void onDestroy() {
        if (receiver != null) {
            unregisterReceiver(receiver);
        }
        super.onDestroy();
    }


    BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        setTheme(R.style.AppTheme);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);



        View mainContainer = findViewById(R.id.container2);

        ViewCompat.setOnApplyWindowInsetsListener(mainContainer, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());

            if (v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                params.bottomMargin = insets.bottom;
                v.setLayoutParams(params);
            }

            return windowInsets;
        });

        ServicioHelper.guardarEstadoServicio(this, false);

        try {
            Intent serviceIntent = new Intent(this, BluetoothMonitorService.class);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }

            Log.d("MainActivity", "Service start requested");
        } catch (Exception e) {
            Log.e("MainActivity", "Error starting service", e);
        }

        Toolbar toolbar = findViewById(R.id.toolbar2);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }

        appBarLayout = findViewById(R.id.appBarLayout);
        myPreferences = PreferenceManager.getDefaultSharedPreferences(MainActivity.this);

        Calendar rightNow = Calendar.getInstance();
        int hour = rightNow.get(Calendar.HOUR_OF_DAY);
        Log.i("hora",hour+"");
        TextView toolbar_persona = findViewById(R.id.text_persona);
        if (hour >= 12 && hour <= 19){
            toolbar_persona.setText("Bona tarda "+myPreferences.getString("nom_persona", null)+",");
        } else if (hour >= 20 && hour <=23) {
            toolbar_persona.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
        } else if (hour == 0) {
            toolbar_persona.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
        } else if (hour == 1) {
            toolbar_persona.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
        } else if (hour == 2) {
            toolbar_persona.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
        } else if (hour == 3) {
            toolbar_persona.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
        } else if (hour == 4) {
            toolbar_persona.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
        } else {
            toolbar_persona.setText("Bon dia "+myPreferences.getString("nom_persona", null)+",");
        }


        receiver = new BluetoothReceiver();
        IntentFilter filter = new IntentFilter();
        filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        registerReceiver(receiver, filter);




        getSupportFragmentManager().beginTransaction()
                .replace(R.id.nav_host_fragment_activity_main, new Inici())
                .commit();


        bottomNav = (BottomNavigationView) findViewById(R.id.nav_view);


        bottomNav.setOnItemSelectedListener(new NavigationBarView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment_activity_main);
                Fragment selectedFragment = null;

                switch (item.getItemId()) {
                    case R.id.navigation_radios:
                        Log.i("bar","home");
                        if (currentFragment instanceof Inici) {
                            return true;
                        }
                        selectedFragment = new Inici();
                        break;
                    case R.id.navigation_podcasts:
                        Log.i("bar","llibreria");
                        if (currentFragment instanceof Biblioteca) {
                            return true;
                        }
                        selectedFragment = new Biblioteca();
                        break;
                    case R.id.navigation_configuracio:
                        Log.i("bar","més");
                        if (currentFragment instanceof Mes) {
                            return true;
                        }
                        selectedFragment = new Mes();
                        break;
                }

                if (selectedFragment != null) {
                    getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
                    FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
                    ft.replace(R.id.nav_host_fragment_activity_main, selectedFragment);
                    ft.commit();
                }
                return true;
            }
        });

        //bottom nav
        comprovar_exoplayerservice();
        // Bottom Sheet logic
        ConstraintLayout bottomSheet = findViewById(R.id.bottom_sheet);
        bottomSheetBehavior = BottomSheetBehavior.from(bottomSheet);
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        bottomSheetBehavior.setPeekHeight((int) (90 * getResources().getDisplayMetrics().density));
        
        handleIntent(getIntent());

        bottomSheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                boolean isPlaying = mediaController != null && (mediaController.isPlaying() || mediaController.getPlaybackState() != Player.STATE_IDLE);
                if (newState == BottomSheetBehavior.STATE_EXPANDED && !isPlaying) {
                    bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
                    Toast.makeText(MainActivity.this, "No hi ha res reproduint-se", Toast.LENGTH_SHORT).show();
                    return;
                }
                View miniPlayer = findViewById(R.id.ara);
                View playerToolbar = findViewById(R.id.toolbar_reproductor);
                if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                    findViewById(R.id.collapsed_container).setVisibility(View.GONE);
                    playerToolbar.setVisibility(View.VISIBLE);
                    playerToolbar.setAlpha(1.0f);
                    appBarLayout.setVisibility(View.GONE);
                    if (getSupportFragmentManager().findFragmentById(R.id.full_player_container) == null) {
                        getSupportFragmentManager().beginTransaction()
                                .replace(R.id.full_player_container, new Reproduint())
                                .commit();
                    }
                } else if (newState == BottomSheetBehavior.STATE_COLLAPSED) {
                    findViewById(R.id.collapsed_container).setVisibility(View.VISIBLE);
                    findViewById(R.id.collapsed_container).setAlpha(1.0f);
                    playerToolbar.setVisibility(View.INVISIBLE);
                    appBarLayout.setVisibility(View.VISIBLE);
                    appBarLayout.setAlpha(1.0f);
                } else if (newState == BottomSheetBehavior.STATE_HIDDEN) {
                    findViewById(R.id.collapsed_container).setVisibility(View.GONE);
                    playerToolbar.setVisibility(View.INVISIBLE);
                    appBarLayout.setVisibility(View.VISIBLE);
                    appBarLayout.setAlpha(1.0f);
                }
            }

            @Override
            public void onSlide(@NonNull View bottomSheet, float slideOffset) {
                // Smoothly animate alpha instead of toggling visibility
                View collapsedContainer = findViewById(R.id.collapsed_container);
                View playerToolbar = findViewById(R.id.toolbar_reproductor);
                
                // Clamp slideOffset between 0 and 1 for alpha calculations
                float clampedOffset = Math.max(0f, Math.min(1f, slideOffset));
                
                collapsedContainer.setAlpha(Math.max(0f, 1 - clampedOffset * 2));
                playerToolbar.setAlpha(Math.max(0f, (clampedOffset - 0.5f) * 2));
                
                if (clampedOffset > 0.1) {
                    playerToolbar.setVisibility(View.VISIBLE);
                } else {
                    playerToolbar.setVisibility(View.INVISIBLE);
                }
                
                if (clampedOffset < 0.9) {
                    collapsedContainer.setVisibility(View.VISIBLE);
                } else {
                    collapsedContainer.setVisibility(View.INVISIBLE);
                }
                
                // Animate main app bar alpha
                float alpha = Math.max(0f, 1 - clampedOffset * 1.2f);
                appBarLayout.setAlpha(alpha);
                
                if (alpha < 0.1) {
                    appBarLayout.setVisibility(View.GONE);
                } else {
                    appBarLayout.setVisibility(View.VISIBLE);
                }
            }
        });

        ConstraintLayout constraintLayout = findViewById(R.id.ara);
        constraintLayout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mediaController != null && (mediaController.isPlaying() || mediaController.getPlaybackState() != Player.STATE_IDLE)) {
                    bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                } else {
                    Toast.makeText(MainActivity.this, "No hi ha res reproduint-se", Toast.LENGTH_SHORT).show();
                }
            }
        });
        
        MaterialButton miniPlayPause = findViewById(R.id.playpause);
        miniPlayPause.setVisibility(View.VISIBLE);
        miniPlayPause.setOnClickListener(v -> {
            if (mediaController != null) {
                if (mediaController.isPlaying()) mediaController.pause();
                else mediaController.play();
            }
        });



        countDownTimer = new CountDownTimer(5000,1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                Log.i("segons",millisUntilFinished+"");
                if (millisUntilFinished < 1000 && millisUntilFinished > 0){
                    segons.setText("Continuar en 1 segons");
                } else if (millisUntilFinished < 2000 && millisUntilFinished > 1000){
                    segons.setText("Continuar en 2 segons");
                } else if (millisUntilFinished < 3000 && millisUntilFinished > 2000){
                    segons.setText("Continuar en 3 segons");
                } else if (millisUntilFinished < 4000 && millisUntilFinished > 3000){
                    segons.setText("Continuar en 4 segons");
                } else if (millisUntilFinished < 5000 && millisUntilFinished > 4000){
                    segons.setText("Continuar en 5 segons");
                }

            }

            @Override
            public void onFinish() {
                bottomSheetDialog.cancel();
                if (myPreferences.getString("name",null) != null) {
                    PlaybackHelper.play(MainActivity.this, 
                        myPreferences.getString("url", null),
                        myPreferences.getString("name", null),
                        myPreferences.getString("imatge", null),
                        "podcast",
                        null,
                        myPreferences.getLong("position", 0),
                        true);
                } else {
                    Snackbar.make(segons,"No es pot reproduir",Snackbar.LENGTH_LONG).show();

                }
            }
        };

        countDownTimer2 = new CountDownTimer(5000,1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                Log.i("segons",millisUntilFinished+"");
                if (millisUntilFinished < 1000 && millisUntilFinished > 0){
                    segons2.setText("Continuar en 1 segons");
                } else if (millisUntilFinished < 2000 && millisUntilFinished > 1000){
                    segons2.setText("Continuar en 2 segons");
                } else if (millisUntilFinished < 3000 && millisUntilFinished > 2000){
                    segons2.setText("Continuar en 3 segons");
                } else if (millisUntilFinished < 4000 && millisUntilFinished > 3000){
                    segons2.setText("Continuar en 4 segons");
                } else if (millisUntilFinished < 5000 && millisUntilFinished > 4000){
                    segons2.setText("Continuar en 5 segons");
                }

            }

            @Override
            public void onFinish() {
                bottomSheetDialog2.cancel();
                if (myPreferences.getString("name_radio",null) != null) {
                    PlaybackHelper.play(MainActivity.this,
                        myPreferences.getString("url_radio", null),
                        myPreferences.getString("name_radio", null),
                        myPreferences.getString("imatge_radio", null),
                        "radio",
                        myPreferences.getString("epg_radio", null),
                        0,
                        true);
                } else {
                    Snackbar.make(segons,"No es pot reproduir",Snackbar.LENGTH_LONG).show();

                }
            }
        };



        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(System.currentTimeMillis());
        calendar.set(Calendar.HOUR_OF_DAY, 19);

        /*AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(MainActivity.this,Notification.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(MainActivity.this,0,intent,PendingIntent.FLAG_IMMUTABLE);
        alarmManager.setInexactRepeating(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(),AlarmManager.INTERVAL_DAY,pendingIntent);*/




        Intent launchIntent = getPackageManager().getLaunchIntentForPackage("com.mobile.radios_mobile");
        if (launchIntent != null){
            AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);

            builder.setTitle("Atenció!")
                    .setMessage("Per fer servir aquesta aplicació hauras de desinstalar l'anterior i desactivar l'optimització de bateria per aquesta app")
                    .setCancelable(false)
                    .setPositiveButton("D'acord",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    finishAffinity();
                                }
                            });


            AlertDialog dialog = builder.create();
            dialog.show();
            Log.i("alert","SI0");
        }

        Mihilo2 hilo = new Mihilo2();
        String url = ApiUtils.mode+ApiUtils.domain+ApiUtils.port+ApiUtils.directori+ApiUtils.versio+ApiUtils.key;
        hilo.execute(url);

        myPreferences = PreferenceManager.getDefaultSharedPreferences(MainActivity.this);
        myEditor = myPreferences.edit();



        // podcast
        actualitzar_podcast();



        // radio
        actualitzar_radio();



        new CountNovetatMusica().execute();

        new CountNovetatLlistes().execute();

        //inserir json de les notificacions

        new Notificacions().execute(ApiUtils.mode+ApiUtils.domain+ApiUtils.port+ApiUtils.directori+ApiUtils.notificacions+ApiUtils.key);


        //notificacions
        JobScheduler jobScheduler = (JobScheduler) getSystemService(Context.JOB_SCHEDULER_SERVICE);

        JobInfo jobInfo = new JobInfo.Builder(1, new ComponentName(this, NotificationsService.class))
                .setPeriodic(30 * 60 * 1000) // 30 minutos en milisegundos
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY) // Opcional: especifica el tipo de red
                .setRequiresCharging(false) // Opcional: especifica si requiere carga
                .build();

        jobScheduler.schedule(jobInfo);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 1001);
            }
        }


    }



    public class Notificacions extends AsyncTask<String,Void,String> {
        protected String doInBackground(String... strings) {
            HttpURLConnection connection = null;
            URL url;
            String result;
            result = "";

            try {
                // conectarse a servidor web

                url = new URL(strings[0]);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setUseCaches(false);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                OutputStreamWriter out = new OutputStreamWriter(new BufferedOutputStream(connection.getOutputStream()),"UTF-8");
                out.write(result);
                out.close();
                connection = (HttpURLConnection) url.openConnection();
                InputStream inputstream = connection.getInputStream();
                BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                String line = in.readLine();
                String body = "";
                while (line != null) {
                    result = result + line;
                    line = in.readLine();
                }
                connection.disconnect();
                /*int data = inputstream.read();

                while (data != -1) {
                    result += (char) data;
                    data = inputstream.read();
                }*/

            } catch (MalformedURLException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }

            android.util.Log.i("RESULT", String.valueOf(result));
            return result;
        }


        protected void onPostExecute(String data) {
            super.onPostExecute(data);
            Log.i("postexecute", String.valueOf(data));

            SharedPreferences preferences = getSharedPreferences("notificacions", Context.MODE_PRIVATE);

            // Guarda el JSON en las preferencias
            preferences.edit().putString("json", data).apply();


        }

    }


    public void comprovar_exoplayerservice() {
        // This is now mostly handled by MediaController listener
        boolean servicioActivo = ServicioHelper.obtenerEstadoServicio(this);
        ConstraintLayout bottomSheet = findViewById(R.id.bottom_sheet);
        if (servicioActivo) {
            bottomSheet.setVisibility(View.VISIBLE);
        } else {
            // Only hide if not playing anything
            if (mediaController == null || !mediaController.isPlaying()) {
                // bottomSheet.setVisibility(View.GONE); 
            }
        }
    }

    public void actualitzar_radio(){
        RoundedImageView imageView1 = findViewById(R.id.imatge_continuar_radio);
        TextView textView1 = findViewById(R.id.text_radio);

        if (myPreferences.getString("name_radio",null) != null) {

            textView1.setText(myPreferences.getString("name_radio", null));
            Picasso.get().load(myPreferences.getString("imatge_radio", null)).fit().centerInside().into(imageView1);

            imageView1.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (myPreferences.getString("name_radio",null) != null) {


                            PlaybackHelper.play(MainActivity.this,
                                myPreferences.getString("url_radio", null),
                                myPreferences.getString("name_radio", null),
                                myPreferences.getString("imatge_radio", null),
                                "radio",
                                myPreferences.getString("epg_radio", null),
                                0,
                                true);



                    } else {
                        Snackbar.make(imageView1,"No es pot reproduir",Snackbar.LENGTH_LONG).show();
                    }
                }
            });

        } else {
            imageView1.setImageResource(R.drawable.baseline_close_24);
        }
    }

    @SuppressLint("ResourceAsColor")
    public void actualitzar_podcast() {
        RoundedImageView imageView = findViewById(R.id.imatge_continuar_podcast);
        TextView textView = findViewById(R.id.text_podcast);
        CircularProgressIndicator circularProgressIndicator = findViewById(R.id.progress_podcast);
        if (myPreferences.getString("name",null) != null) {

            textView.setText(myPreferences.getString("name", null));
            Picasso.get().load(myPreferences.getString("imatge", null)).fit().centerInside().into(imageView);

            imageView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (myPreferences.getString("name",null) != null) {

                            PlaybackHelper.play(MainActivity.this,
                                myPreferences.getString("url", null),
                                myPreferences.getString("name", null),
                                myPreferences.getString("imatge", null),
                                "podcast",
                                null,
                                myPreferences.getLong("position", 0),
                                true);


                    } else {
                        Snackbar.make(imageView,"No es pot reproduir",Snackbar.LENGTH_LONG).show();
                    }
                }
            });


            circularProgressIndicator.setMax(Math.toIntExact(myPreferences.getLong("tot", 0)));
            circularProgressIndicator.setIndicatorColor(R.color.indicator);
            circularProgressIndicator.setProgress(Math.toIntExact(myPreferences.getLong("position", 0)));
        } else {
            imageView.setImageResource(R.drawable.baseline_close_24);
        }
    }

    public void bottoms() {
        myPreferences = PreferenceManager.getDefaultSharedPreferences(MainActivity.this);
        SharedPreferences preferences = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this);

        boolean automatic_podcasts = preferences.getBoolean("automatic_podcasts",false);
        if (getIntent().getExtras() != null) {
            if (getIntent().getExtras().getInt("continuar") == 0) {
                automatic_podcasts = false;
            }
        }

        String que = preferences.getString("llista_automatic",null);
        Log.i("automatic_podcasts",automatic_podcasts+"  "+que+ "    "+myPreferences.getString("name_radio",null));
        if (myPreferences.getString("name",null) != null && automatic_podcasts && que.equals("1")) {

            bottomSheetDialog = new BottomSheetDialog(MainActivity.this);

            View vista = LayoutInflater.from(getApplicationContext()).inflate(R.layout.modal_continuar, null);
            segons = vista.findViewById(R.id.segons_text);
            countDownTimer.start();
            bottomSheetDialog.setOnShowListener(new DialogInterface.OnShowListener() {
                @Override
                public void onShow(DialogInterface dialog) {
                    BottomSheetDialog d = (BottomSheetDialog) dialog;

                    // This is gotten directly from the source of BottomSheetDialog
                    // in the wrapInBottomSheet() method
                    FrameLayout bottomSheet = (FrameLayout) d.findViewById(com.google.android.material.R.id.design_bottom_sheet);

                    // Right here!
                    BottomSheetBehavior.from(bottomSheet)
                            .setState(BottomSheetBehavior.STATE_EXPANDED);
                }
            });
            RoundedImageView imatge_vista = vista.findViewById(R.id.imatge_vista);
            TextView nom = vista.findViewById(R.id.nom);
            nom.setText(myPreferences.getString("name", null));
            TextView continuar_text = vista.findViewById(R.id.textView2);
            Typeface typeface = ResourcesCompat.getFont(context, R.font.allerta_regular);
            continuar_text.setTypeface(typeface);
            final ProgressBar progressBar = vista.findViewById(R.id.progress_bar);
            final ObjectAnimator objectAnimator = ObjectAnimator.ofInt(progressBar, "progress", progressBar.getProgress(), 100).setDuration(5000);
            objectAnimator.start();
            objectAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    int progress = (int) valueAnimator.getAnimatedValue();
                    Log.i("progress",progress+"");
                    progressBar.setProgress(progress);
                }
            });

            Button cancel = vista.findViewById(R.id.cancel);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    countDownTimer.cancel();
                    bottomSheetDialog.cancel();
                    objectAnimator.cancel();
                }
            });
            FrameLayout continuar = vista.findViewById(R.id.segons);
            continuar.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    countDownTimer.cancel();
                    bottomSheetDialog.cancel();
                    objectAnimator.cancel();
                    if (myPreferences.getString("name",null) != null) {
                        PlaybackHelper.play(MainActivity.this,
                            myPreferences.getString("url", null),
                            myPreferences.getString("name", null),
                            myPreferences.getString("imatge", null),
                            "podcast",
                            null,
                            myPreferences.getLong("position", 0),
                            true);
                    } else {
                        Toast.makeText(getApplicationContext(),"No es pot reproduir",Toast.LENGTH_LONG).show();

                    }
                }
            });


            bottomSheetDialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
                @Override
                public void onCancel(DialogInterface dialog) {
                    countDownTimer.cancel();
                    objectAnimator.cancel();
                }
            });
            Picasso.get().load(myPreferences.getString("imatge", null)).fit().centerInside().into(imatge_vista);
            bottomSheetDialog.setCancelable(true);
            bottomSheetDialog.setContentView(vista);

            bottomSheetDialog.show();
        } else if ((myPreferences.getString("name_radio",null) != null && automatic_podcasts && que.equals("1"))) {
            bottomSheetDialog2 = new BottomSheetDialog(MainActivity.this);

            View vista = LayoutInflater.from(getApplicationContext()).inflate(R.layout.modal_continuar, null);
            segons2 = vista.findViewById(R.id.segons_text);
            countDownTimer2.start();

            bottomSheetDialog2.setOnShowListener(new DialogInterface.OnShowListener() {
                @Override
                public void onShow(DialogInterface dialog) {
                    BottomSheetDialog d = (BottomSheetDialog) dialog;

                    // This is gotten directly from the source of BottomSheetDialog
                    // in the wrapInBottomSheet() method
                    FrameLayout bottomSheet = (FrameLayout) d.findViewById(com.google.android.material.R.id.design_bottom_sheet);

                    // Right here!
                    BottomSheetBehavior.from(bottomSheet)
                            .setState(BottomSheetBehavior.STATE_EXPANDED);
                }
            });
            RoundedImageView imatge_vista = vista.findViewById(R.id.imatge_vista);
            TextView nom = vista.findViewById(R.id.nom);
            nom.setText(myPreferences.getString("name_radio", null));
            TextView continuar_text = vista.findViewById(R.id.textView2);
            Typeface typeface = ResourcesCompat.getFont(context, R.font.allerta_regular);
            continuar_text.setTypeface(typeface);
            final ProgressBar progressBar = (ProgressBar) vista.findViewById(R.id.progress_bar);
            final ObjectAnimator objectAnimator = ObjectAnimator.ofInt(progressBar, "progress", progressBar.getProgress(), 100).setDuration(5000);
            objectAnimator.start();
            objectAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    int progress = (int) valueAnimator.getAnimatedValue();
                    Log.i("progress",progress+"");
                    progressBar.setProgress(progress);
                }
            });

            Button cancel = vista.findViewById(R.id.cancel);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    countDownTimer2.cancel();
                    objectAnimator.cancel();
                    bottomSheetDialog2.cancel();
                }
            });
            FrameLayout continuar = vista.findViewById(R.id.segons);
            continuar.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    countDownTimer2.cancel();
                    bottomSheetDialog2.cancel();
                    objectAnimator.cancel();
                    if (myPreferences.getString("name_radio",null) != null) {
                        PlaybackHelper.play(MainActivity.this,
                            myPreferences.getString("url_radio", null),
                            myPreferences.getString("name_radio", null),
                            myPreferences.getString("imatge_radio", null),
                            "radio",
                            myPreferences.getString("epg_radio", null),
                            0,
                            true);
                    } else {
                        Toast.makeText(getApplicationContext(),"No es pot reproduir",Toast.LENGTH_LONG).show();

                    }
                }
            });


            Picasso.get().load(myPreferences.getString("imatge_radio", null)).fit().centerInside().into(imatge_vista);
            bottomSheetDialog2.setCancelable(true);
            bottomSheetDialog2.setOnCancelListener(new DialogInterface.OnCancelListener() {
                @Override
                public void onCancel(DialogInterface dialog) {
                    countDownTimer2.cancel();
                    objectAnimator.cancel();
                }
            });
            bottomSheetDialog2.setContentView(vista);

            bottomSheetDialog2.show();
        } else if (myPreferences.getString("name_radio",null) != null && automatic_podcasts && que.equals("2")){
            bottomSheetDialog2 = new BottomSheetDialog(MainActivity.this);

            View vista = LayoutInflater.from(getApplicationContext()).inflate(R.layout.modal_continuar, null);
            segons2 = vista.findViewById(R.id.segons_text);
            countDownTimer2.start();
            bottomSheetDialog2.setOnShowListener(new DialogInterface.OnShowListener() {
                @Override
                public void onShow(DialogInterface dialog) {
                    BottomSheetDialog d = (BottomSheetDialog) dialog;

                    // This is gotten directly from the source of BottomSheetDialog
                    // in the wrapInBottomSheet() method
                    FrameLayout bottomSheet = (FrameLayout) d.findViewById(com.google.android.material.R.id.design_bottom_sheet);

                    // Right here!
                    BottomSheetBehavior.from(bottomSheet)
                            .setState(BottomSheetBehavior.STATE_EXPANDED);
                }
            });
            RoundedImageView imatge_vista = vista.findViewById(R.id.imatge_vista);
            TextView nom = vista.findViewById(R.id.nom);
            nom.setText(myPreferences.getString("name_radio", null));
            TextView continuar_text = vista.findViewById(R.id.textView2);
            Typeface typeface = ResourcesCompat.getFont(context, R.font.allerta_regular);
            continuar_text.setTypeface(typeface);
            final ProgressBar progressBar = (ProgressBar) vista.findViewById(R.id.progress_bar);
            final ObjectAnimator objectAnimator = ObjectAnimator.ofInt(progressBar, "progress", progressBar.getProgress(), 100).setDuration(5000);
            objectAnimator.start();
            objectAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator valueAnimator) {
                    int progress = (int) valueAnimator.getAnimatedValue();
                    Log.i("progress",progress+"");
                    progressBar.setProgress(progress);
                }
            });

            Button cancel = vista.findViewById(R.id.cancel);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    countDownTimer2.cancel();
                    bottomSheetDialog2.cancel();
                    objectAnimator.cancel();
                }
            });

            FrameLayout continuar = vista.findViewById(R.id.segons);
            continuar.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    countDownTimer2.cancel();
                    bottomSheetDialog2.cancel();
                    objectAnimator.cancel();
                    if (myPreferences.getString("name_radio",null) != null) {
                        PlaybackHelper.play(MainActivity.this,
                            myPreferences.getString("url_radio", null),
                            myPreferences.getString("name_radio", null),
                            myPreferences.getString("imatge_radio", null),
                            "radio",
                            myPreferences.getString("epg_radio", null),
                            0,
                            true);
                    } else {
                        Toast.makeText(getApplicationContext(),"No es pot reproduir",Toast.LENGTH_LONG).show();

                    }
                }
            });
            Picasso.get().load(myPreferences.getString("imatge_radio", null)).fit().centerInside().into(imatge_vista);
            bottomSheetDialog2.setCancelable(true);
            bottomSheetDialog2.setOnCancelListener(new DialogInterface.OnCancelListener() {
                @Override
                public void onCancel(DialogInterface dialog) {
                    countDownTimer2.cancel();
                    objectAnimator.cancel();
                }
            });
            bottomSheetDialog2.setContentView(vista);

            bottomSheetDialog2.show();

        }
    }



    String version_url;
    final Context context = this;
    private static final int MY_PERMISSION_REQUEST_WRITE_EXTERNAL_STORAGE = 1001;
    public class Mihilo2 extends AsyncTask<String,Void,String> {
        protected String doInBackground(String... strings) {
            HttpURLConnection connection = null;
            URL url;
            String result;
            result = "";

            try {
                // conectarse a servidor web

                url = new URL(strings[0]);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setUseCaches(false);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                OutputStreamWriter out = new OutputStreamWriter(new BufferedOutputStream(connection.getOutputStream()),"UTF-8");
                out.write(result);
                out.close();
                connection = (HttpURLConnection) url.openConnection();
                InputStream inputstream = connection.getInputStream();
                BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                String line = in.readLine();
                String body = "";
                while (line != null) {
                    result = result + line;
                    line = in.readLine();
                }
                connection.disconnect();
                /*int data = inputstream.read();

                while (data != -1) {
                    result += (char) data;
                    data = inputstream.read();
                }*/

            } catch (MalformedURLException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }

            android.util.Log.i("RESULT", String.valueOf(result));
            return result;
        }


        protected void onPostExecute(String data){
            super.onPostExecute(data);
            if (isFinishing() || isDestroyed()) return;
            Log.i("postexecute", String.valueOf(data));
            if (data == ""){

            } else {
                if (myPreferences.getString("nom_persona", null) != null) {

                    Calendar rightNow = Calendar.getInstance();
                    int hour = rightNow.get(Calendar.HOUR_OF_DAY);
                    Log.i("hora",hour+"");
                    TextView textView = findViewById(R.id.text_persona);
                    if (hour >= 12 && hour <= 19){
                        textView.setText("Bona tarda "+myPreferences.getString("nom_persona", null)+",");
                    } else if (hour >= 20 && hour <=23) {
                        textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                    } else if (hour == 0) {
                        textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                    } else if (hour == 1) {
                        textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                    } else if (hour == 2) {
                        textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                    } else if (hour == 3) {
                        textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                    } else if (hour == 4) {
                        textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                    } else {
                        textView.setText("Bon dia "+myPreferences.getString("nom_persona", null)+",");
                    }


                } else {
                    AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                    builder.setTitle("Insereixi el seu nom");

// Set up the input
                    final EditText input = new EditText(MainActivity.this);
// Specify the type of input expected; this, for example, sets the input as a password, and will mask the text
                    input.setInputType(InputType.TYPE_CLASS_TEXT);
                    builder.setView(input);

// Set up the buttons
                    builder.setPositiveButton("OK", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            myEditor.putString("nom_persona",input.getText().toString());
                            myEditor.commit();
                            Calendar rightNow = Calendar.getInstance();
                            int hour = rightNow.get(Calendar.HOUR_OF_DAY);
                            Log.i("hora",hour+"");
                            TextView textView = findViewById(R.id.text_persona);
                            if (hour >= 12 && hour <= 19){
                                textView.setText("Bona tarda "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour >= 20 && hour <=23) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 0) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 1) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 2) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 3) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 4) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else {
                                textView.setText("Bon dia "+myPreferences.getString("nom_persona", null)+",");
                            }

                        }
                    });
                    builder.setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            dialog.cancel();
                            myEditor.putString("nom_persona","");
                            myEditor.commit();
                            Calendar rightNow = Calendar.getInstance();
                            int hour = rightNow.get(Calendar.HOUR_OF_DAY);
                            Log.i("hora",hour+"");
                            TextView textView = findViewById(R.id.text_persona);
                            if (hour >= 12 && hour <= 19){
                                textView.setText("Bona tarda "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour >= 20 && hour <=23) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 0) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 1) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 2) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 3) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else if (hour == 4) {
                                textView.setText("Bona nit "+myPreferences.getString("nom_persona", null)+",");
                            } else {
                                textView.setText("Bon dia "+myPreferences.getString("nom_persona", null)+",");
                            }
                        }
                    });

                    builder.show();
                }

                try {
                    JSONObject jsonObject = new JSONObject(data);
                    String latestVersionName = jsonObject.getString("version");
                    String detalls_version = jsonObject.getString("detalls_version");
                    version_url = jsonObject.getString("url_version");

                    Boolean oblig = jsonObject.getBoolean("obligatori");


                    final String versionName = BuildConfig.VERSION_NAME;

                    android.util.Log.i("version", versionName);
                    android.util.Log.i("version", latestVersionName);

                    if (versionName.contains("beta")) {
                        if (bottomSheetDialog != null) {
                            countDownTimer.cancel();
                            bottomSheetDialog.cancel();
                        } else if (bottomSheetDialog2 != null) {
                            countDownTimer2.cancel();
                            bottomSheetDialog2.cancel();
                        }
                        AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);

                        builder.setTitle("Atenció!")
                                .setMessage("Hola "+myPreferences.getString("nom_persona", null)+",\n" +
                                        "\n" +
                                        "Tens l'aplicació beta de Radios Mobile això pot comportar que pugui contenir errors i tancaments inesperats. Sempre podràs tornar a la versió anterior.\n" +
                                        "\n" +
                                        "Si tens alguna pregunta o inquietud, no dubtis a posar-te en contacte amb mi.\n" +
                                        "\n" +
                                        "Gràcies,\n" +
                                        "Equip de Radios Mobile")
                                .setCancelable(false)
                                .setPositiveButton("D'acord",
                                        new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                dialog.dismiss();
                                                bottoms();
                                            }
                                        });


                        AlertDialog dialog = builder.create();
                        dialog.show();
                    } else {

                        if (!latestVersionName.equals(versionName)) {

                            androidx.appcompat.app.AlertDialog.Builder alert = new androidx.appcompat.app.AlertDialog.Builder(context);
                            alert.setCancelable(false);
                            alert.setTitle(getString(R.string.download_new_version_title));
                            alert.setMessage(getString(R.string.download_your_version_message) + ": " + versionName + "\n"
                                    + getString(R.string.download_latest_version_message) + ": " + latestVersionName + "\n"
                                    + "Detalls versió: " + detalls_version);
                            alert.setPositiveButton(getString(R.string.download_yes), new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface dialog, int whichButton) {
                                    checkWriteExternalStoragePermission();

// instantiate it within the onCreate method

                                }
                            });
                            if (!oblig) {
                                alert.setNegativeButton(getString(R.string.download_no), new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int whichButton) {
                                        Toast.makeText(context, "Et perdràs experiències úniques", Toast.LENGTH_LONG).show();
                                    }
                                });
                            }
                            alert.show();
                        } else {
                            bottoms();
                        }
                    }


                } catch (JSONException e) {
                    e.printStackTrace();
                }
            }

        }

    }

    private void checkWriteExternalStoragePermission() {
        if (ActivityCompat.checkSelfPermission(MainActivity.this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                ) {
            // If we have permission than we can Start the Download the task
            downloadTask();
        } else {
            //  If we don't have permission than requesting  the permission
            requestWriteExternalStoragePermission();
        }
    }

    private void requestWriteExternalStoragePermission() {
        if (ActivityCompat.checkSelfPermission(MainActivity.this, Manifest.permission.WRITE_EXTERNAL_STORAGE)!= PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(MainActivity.this, Manifest.permission.REQUEST_INSTALL_PACKAGES)!= PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(MainActivity.this,  new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE}, MY_PERMISSION_REQUEST_WRITE_EXTERNAL_STORAGE);
            //ActivityCompat.requestPermissions(MainActivity.this,  new String[] {Manifest.permission.REQUEST_INSTALL_PACKAGES}, 200);
            downloadTask();
        } else{
            ActivityCompat.requestPermissions(MainActivity.this,new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE}, MY_PERMISSION_REQUEST_WRITE_EXTERNAL_STORAGE);
            //ActivityCompat.requestPermissions(MainActivity.this,  new String[] {Manifest.permission.REQUEST_INSTALL_PACKAGES}, 200);
        }
    }
    private void downloadTask() {
        Log.i("update","updating");
        UpdateApp atualizaApp = new UpdateApp();
        atualizaApp.setContext(MainActivity.this);
        atualizaApp.execute(version_url);

        /*// This @DownloadApk class is provided by our library
        // Pass the Context when creating object of DownloadApk
        DownloadApk downloadApk = new DownloadApk(MainActivity.this);

        // For starting download call the method startDownloadingApk() by passing the URL and the optional filename
        downloadApk.startDownloadingApk(version_url, "Radio Mobile");*/
    }

    public class UpdateApp extends AsyncTask<String, Integer, String> {
        private ProgressDialog mPDialog;
        private Context mContext;

        void setContext(Activity context) {
            mContext = context;
            context.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    mPDialog = new ProgressDialog(mContext);
                    mPDialog.setMessage("DESCARREGANT Si us plau, espereu...");
                    mPDialog.setIndeterminate(true);
                    mPDialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
                    mPDialog.setCancelable(false);
                    mPDialog.show();
                }
            });
        }

        @Override
        protected String doInBackground(String... arg0) {
            try {

                URL url = new URL(arg0[0]);
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setRequestMethod("GET");
                c.setDoOutput(true);
                c.connect();
                int lenghtOfFile = c.getContentLength();

                String PATH = Objects.requireNonNull(mContext.getExternalFilesDir(null)).getAbsolutePath();
                File file = new File(PATH);
                boolean isCreate = file.mkdirs();
                File outputFile = new File(file, "my_apk.apk");
                if (outputFile.exists()) {
                    boolean isDelete = outputFile.delete();
                }
                FileOutputStream fos = new FileOutputStream(outputFile);

                InputStream is = c.getInputStream();

                byte[] buffer = new byte[1024];
                int len1;
                long total = 0;
                while ((len1 = is.read(buffer)) != -1) {
                    total += len1;
                    fos.write(buffer, 0, len1);
                    publishProgress((int) ((total * 100) / lenghtOfFile));
                }
                fos.close();
                is.close();
                if (mPDialog != null)
                    mPDialog.dismiss();
                installApk();
            } catch (Exception e) {
                Log.e("UpdateAPP", "Update error! " + e.getMessage());
            }
            return null;
        }

        @Override
        protected void onPreExecute() {
            super.onPreExecute();
            if (mPDialog != null)
                mPDialog.show();

        }


        @Override
        protected void onProgressUpdate(Integer... values) {
            super.onProgressUpdate(values);
            if (mPDialog != null) {
                mPDialog.setIndeterminate(false);
                mPDialog.setMax(100);
                mPDialog.setProgress(values[0]);
                Log.i("progress",values[0].toString());
            }
        }

        @Override
        protected void onPostExecute(String result) {
            if (mPDialog != null)
                mPDialog.dismiss();
            if (result != null)
                Toast.makeText(mContext, "Error de descàrrega: " + result, Toast.LENGTH_LONG).show();
            else
                Toast.makeText(mContext, "Fitxer descarregat correctament", Toast.LENGTH_SHORT).show();
        }


        private void installApk() {
            try {
                String PATH = Objects.requireNonNull(mContext.getExternalFilesDir(null)).getAbsolutePath();
                File file = new File(PATH + "/my_apk.apk");
                Intent intent = new Intent(Intent.ACTION_VIEW);
                if (Build.VERSION.SDK_INT >= 24) {
                    Uri downloaded_apk = FileProvider.getUriForFile(mContext, mContext.getApplicationContext().getPackageName() + ".provider", file);
                    intent.setDataAndType(downloaded_apk, "application/vnd.android.package-archive");
                    List<ResolveInfo> resInfoList = mContext.getPackageManager().queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY);
                    for (ResolveInfo resolveInfo : resInfoList) {
                        mContext.grantUriPermission(mContext.getApplicationContext().getPackageName() + ".provider", downloaded_apk, Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    }
                    intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(intent);
                } else {
                    intent.setAction(Intent.ACTION_VIEW);
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    intent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
                    intent.setDataAndType(Uri.fromFile(file), "application/vnd.android.package-archive");
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                startActivity(intent);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    public class CountNovetatMusica extends AsyncTask<Void, Void, Integer> {
        @Override
        protected Integer doInBackground(Void... voids) {
            int newTrueCount = 0;

            try {
                // Crea un cliente OkHttp
                OkHttpClient client = new OkHttpClient();

                // URL del JSON
                String url = ApiUtils.mode + ApiUtils.domain + ApiUtils.port + ApiUtils.directori + ApiUtils.inici + ApiUtils.key;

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
                        JsonElement jsonElement = JsonParser.parseString(jsonStr);

                        // Cuenta las apariciones de `"new": true`
                        newTrueCount = countNewTrue(jsonElement);
                    }
                } else {
                    // La solicitud no fue exitosa
                    Log.e("CountNewTrueTask", "Error en la solicitud: " + response.code());
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

            return newTrueCount;
        }

        @Override
        protected void onPostExecute(Integer newTrueCount) {
            if (isFinishing() || isDestroyed()) return;
            if (newTrueCount != 0) {
                // Supongamos que `bottomNav` es una instancia de BottomNavigationView y que has configurado el ID
                bottomNav.getOrCreateBadge(R.id.navigation_radios).setNumber(newTrueCount);
            }
        }

        // Función recursiva para contar `"new": true` en un JsonElement
        private int countNewTrue(JsonElement element) {
            int count = 0;

            if (element.isJsonObject()) {
                JsonObject jsonObject = element.getAsJsonObject();
                for (String key : jsonObject.keySet()) {
                    JsonElement value = jsonObject.get(key);
                    if (key.equals("new") && value.isJsonPrimitive() && value.getAsBoolean()) {
                        count++;
                    } else {
                        count += countNewTrue(value);
                    }
                }
            } else if (element.isJsonArray()) {
                JsonArray jsonArray = element.getAsJsonArray();
                for (JsonElement item : jsonArray) {
                    count += countNewTrue(item);
                }
            }

            return count;
        }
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
            if (isFinishing() || isDestroyed()) return;
            if (novetats != 0){
                bottomNav.getOrCreateBadge(R.id.navigation_podcasts).setNumber(novetats);
            }
        }
    }

    public void uncheckBottomNav() {
        if (bottomNav != null) {
            bottomNav.getMenu().setGroupCheckable(0, true, false);
            for (int i = 0; i < bottomNav.getMenu().size(); i++) {
                bottomNav.getMenu().getItem(i).setChecked(false);
            }
            bottomNav.getMenu().setGroupCheckable(0, true, true);
        }
    }

    @Override
    public void onBackPressed() {
        if (bottomSheetBehavior != null && bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED) {
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            return;
        }

        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack();
            if (bottomNav != null) {
                bottomNav.getMenu().setGroupCheckable(0, true, true);
                bottomNav.setSelectedItemId(R.id.navigation_radios);
            }
            return;
        }

        Fragment current = fm.findFragmentById(R.id.nav_host_fragment_activity_main);
        if (current instanceof Inici) {
            finish();
        } else {
            if (bottomNav != null) {
                bottomNav.setSelectedItemId(R.id.navigation_radios);
            } else {
                super.onBackPressed();
            }
        }
    }

}