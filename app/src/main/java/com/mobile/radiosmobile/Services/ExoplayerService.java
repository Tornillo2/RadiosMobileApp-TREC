package com.mobile.radiosmobile.Services;

import static android.app.PendingIntent.getActivity;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.cast.CastPlayer;
import androidx.media3.cast.SessionAvailabilityListener;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaItem.RequestMetadata;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.CommandButton;
import androidx.media3.session.MediaConstants;
import androidx.media3.session.MediaLibraryService;
import androidx.media3.session.MediaSession;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionError;
import androidx.media3.session.SessionResult;
import androidx.media3.session.LibraryResult;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.preference.PreferenceManager;

import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mobile.radiosmobile.Adapter.FavoritsAdapter;
import com.mobile.radiosmobile.Adapter.HistorialAdapter;
import com.mobile.radiosmobile.Adapter.SongsDownloadAdapter;
import com.mobile.radiosmobile.Api.ApiUtils;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Service_android_auto.ApiResponse;
import com.mobile.radiosmobile.Service_android_auto.ApiService;
import com.google.android.gms.cast.framework.CastContext;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.SessionManager;
import com.google.android.gms.cast.framework.SessionManagerListener;
import com.mobile.radiosmobile.Activities.MainActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@UnstableApi
public class ExoplayerService extends MediaLibraryService implements Player.Listener {
    private static final String TAG = "ExoplayerService";
    public static final String ACTION_FAVORITE = "com.mobile.radiosmobile.ACTION_FAVORITE";

    private static Player staticPlayer;
    private static MediaLibrarySession staticMediaSession;

    private ExoPlayer exoPlayer;
    private Player player;
    private MediaLibrarySession mediaSession;

    public static Player getPlayer() {
        return staticPlayer;
    }

    public static MediaLibrarySession getMediaSession() {
        return staticMediaSession;
    }

    private String currentUrl;
    private String currentName;
    private String currentImage;
    private String originalImage;
    private String currentEpgUrl;
    private String queEs = "radio";
    private int currentIndex = -1;
    private long pendingSeekPosition = -1;

    private long seekForwardTime = 30000;
    private long seekBackwardTime = 10000;

    private String current_title_epg = "Ràdios Mobile";

    private ScheduledExecutorService epgExecutor;
    private ScheduledExecutorService progressExecutor;
    private CastContext castContext;
    private SessionManager sessionManager;
    private SessionManagerListener<CastSession> sessionManagerListener;

    private boolean isErrorState = false;
    private String errorTitleCached = "";

    private final android.os.Handler bufferingHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable bufferingTimeoutRunnable = () -> {
        Player player = getActivePlayer();
        if (player != null && player.getPlaybackState() == Player.STATE_BUFFERING && !player.isPlaying()) {
            Log.w(TAG, "Buffering timeout reached (8s). Forcing retry/reprepare...");
            try {
                player.stop();
                player.prepare();
                player.play();
            } catch (Exception e) {
                Log.e(TAG, "Buffering timeout retry failed", e);
            }
        }
    };

    private CastPlayer castPlayer;

    private void initializeCastPlayer() {
        try {
            CastContext context = CastContext.getSharedInstance(this);
            castPlayer = new CastPlayer(context);
            castPlayer.addListener(this);
            castPlayer.setSessionAvailabilityListener(new SessionAvailabilityListener() {
                @Override
                public void onCastSessionAvailable() {
                    Log.i(TAG, "Cast session available! Switching playback to CastPlayer...");
                    transferPlayback(exoPlayer, castPlayer);
                    if (mediaSession != null) {
                        mediaSession.setPlayer(castPlayer);
                    }
                }

                @Override
                public void onCastSessionUnavailable() {
                    Log.i(TAG, "Cast session unavailable! Switching playback to ExoPlayer...");
                    transferPlayback(castPlayer, exoPlayer);
                    if (mediaSession != null) {
                        mediaSession.setPlayer(player);
                    }
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "CastPlayer initialization error", e);
        }
    }

    private MediaItem buildMediaItem(String url, String title, String artist, String image, String que) {
        MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
            .setTitle(title != null ? title : "Ràdio")
            .setArtist(artist != null ? artist : "Ràdios Mobile")
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType("podcast".equals(que) ? MediaMetadata.MEDIA_TYPE_PODCAST : MediaMetadata.MEDIA_TYPE_RADIO_STATION);

        Bundle extras = new Bundle();
        extras.putString("que_es", que != null ? que : "radio");
        metaBuilder.setExtras(extras);

        if (image != null && !image.isEmpty()) {
            try {
                metaBuilder.setArtworkUri(Uri.parse(image));
            } catch (Exception e) {
                Log.e(TAG, "Error parsing image URI", e);
            }
        }

        MediaMetadata metadata = metaBuilder.build();

        MediaItem.Builder mediaItemBuilder = new MediaItem.Builder()
            .setMediaId(url != null ? url : "")
            .setUri(url)
            .setMediaMetadata(metadata);

        if (url != null) {
            if (url.contains(".m3u8")) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8);
            } else if (url.contains(".mp3")) {
                mediaItemBuilder.setMimeType(MimeTypes.AUDIO_MPEG);
            } else if (url.contains(".aac")) {
                mediaItemBuilder.setMimeType(MimeTypes.AUDIO_AAC);
            } else {
                mediaItemBuilder.setMimeType(MimeTypes.AUDIO_MPEG);
            }
        }

        return mediaItemBuilder.build();
    }

    private void transferPlayback(Player from, Player to) {
        if (from == null || to == null) return;
        MediaItem item = from.getCurrentMediaItem();
        long position = from.getCurrentPosition();

        from.stop();

        if (item == null && currentUrl != null) {
            item = buildMediaItem(currentUrl, currentName, current_title_epg, currentImage, queEs);
        }

        if (item != null) {
            to.setMediaItem(item, position > 0 ? position : 0);
            to.setPlayWhenReady(true);
            to.prepare();
            to.play();
        }
        updateMetadata(currentName, current_title_epg, currentImage);
    }

    public Player getActivePlayer() {
        if (castPlayer != null && castPlayer.isCastSessionAvailable()) {
            return castPlayer;
        }
        return exoPlayer;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        initializePlayer();
        initializeMediaSession();
        initializeCastPlayer();

        DefaultMediaNotificationProvider notificationProvider = new DefaultMediaNotificationProvider(this);
        notificationProvider.setSmallIcon(R.drawable.tune_noti);

        setMediaNotificationProvider(notificationProvider);

        initializeCast();
        epgExecutor = Executors.newSingleThreadScheduledExecutor();
    }

    private void initializePlayer() {
        DefaultLoadControl loadControl = new DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                60000, // Min buffer (1 min)
                120000, // Max buffer (2 min)
                1500, // Buffer for playback (1 sec)
                4000 // Buffer for re-playback
            ).setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(120000, true) // Back buffer (2 min) per a retrocessos instantanis
            .build();

        DefaultHttpDataSource.Factory httpDataSourceFactory = new DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(10000)
                .setReadTimeoutMs(10000)
                .setAllowCrossProtocolRedirects(true);

        exoPlayer = new ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(
                    new DefaultMediaSourceFactory(httpDataSourceFactory)
            )
            .setSeekBackIncrementMs(seekBackwardTime)
            .setSeekForwardIncrementMs(seekForwardTime)
            .build();

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        int volumeValue;
        try {
            volumeValue = prefs.getInt("volume", 100);
        } catch (ClassCastException e) {
            volumeValue = (int) prefs.getFloat("volume", 100f);
        }
        exoPlayer.setVolume(volumeValue / 100f);

        exoPlayer.setAudioAttributes(
            new AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            true
        );
        exoPlayer.setHandleAudioBecomingNoisy(true);
        exoPlayer.addListener(this);

        player = new ForwardingPlayer(exoPlayer) {
            private Player getTarget() {
                return getActivePlayer();
            }

            private void tornarAlDirecteAmbMarge() {
                long margeSeguretatMs = 15000L; // Els 15 segons que vols mantenir carregats

                if (exoPlayer.isCurrentMediaItemDynamic()) {
                    // Si és HLS (.m3u8), seekToDefaultPosition() va al directe respectant
                    // els 15 segons de retard configurats al LiveConfiguration
                    exoPlayer.seekToDefaultPosition();
                } else {
                    // Si és Icecast/MP3 (s'ha anat carregant en segon pla durant la pausa):
                    // Saltem fins a (tot el que hi ha carregat - 15 segons)
                    long carregatFinsA = exoPlayer.getBufferedPosition();
                    long posicioActual = exoPlayer.getCurrentPosition();

                    if ((carregatFinsA - posicioActual) > margeSeguretatMs) {
                        exoPlayer.seekTo(carregatFinsA - margeSeguretatMs);
                    }
                }
            }

            @Override
            public void play() {
                if ("radio".equals(queEs) && getTarget() == exoPlayer) {
                    tornarAlDirecteAmbMarge();
                }
                getTarget().play();
            }

            @Override
            public void pause() {
                getTarget().pause();
            }

            @Override
            public void prepare() {
                getTarget().prepare();
            }

            @Override
            public void stop() {
                getTarget().stop();
            }

            @Override
            public void setMediaItem(@NonNull MediaItem mediaItem) {
                getTarget().setMediaItem(mediaItem);
            }

            @Override
            public void setMediaItem(@NonNull MediaItem mediaItem, long startPositionMs) {
                getTarget().setMediaItem(mediaItem, startPositionMs);
            }

            @Override
            public void seekTo(long positionMs) {
                getTarget().seekTo(positionMs);
            }

            @Override
            public void seekTo(int mediaItemIndex, long positionMs) {
                getTarget().seekTo(mediaItemIndex, positionMs);
            }

            @Override
            public int getPlaybackState() {
                return getTarget().getPlaybackState();
            }

            @Override
            public boolean isPlaying() {
                return getTarget().isPlaying();
            }

            @Override
            public long getCurrentPosition() {
                return getTarget().getCurrentPosition();
            }

            @Override
            public long getDuration() {
                return getTarget().getDuration();
            }

            @Override
            public MediaItem getCurrentMediaItem() {
                return getTarget().getCurrentMediaItem();
            }

            @Override
            public void seekToNext() {
                handleNext();
            }

            @Override
            public void seekToNextMediaItem() {
                handleNext();
            }

            @Override
            public void seekForward() {
                handleNext();
            }

            @Override
            public void seekToPrevious() {
                handlePrevious();
            }

            @Override
            public void seekToPreviousMediaItem() {
                handlePrevious();
            }

            @Override
            public void seekBack() {
                handlePrevious();
            }

            private void handleNext() {
                if ("radio".equals(queEs)) {
                    navigateRadio("next");
                } else {
                    getTarget().seekTo(getTarget().getCurrentPosition() + seekForwardTime);
                }
            }

            private void handlePrevious() {
                if ("radio".equals(queEs)) {
                    navigateRadio("previous");
                } else {
                    getTarget().seekTo(getTarget().getCurrentPosition() - seekBackwardTime);
                }
            }

            @Override
            public Commands getAvailableCommands() {
                Commands.Builder builder = getTarget().getAvailableCommands().buildUpon();
                builder.add(COMMAND_SEEK_TO_NEXT);
                builder.add(COMMAND_SEEK_TO_PREVIOUS);
                builder.add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM);
                builder.add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM);
                builder.add(COMMAND_SEEK_FORWARD);
                builder.add(COMMAND_SEEK_BACK);
                builder.add(COMMAND_GET_CURRENT_MEDIA_ITEM);
                builder.add(COMMAND_GET_TIMELINE);
                builder.add(COMMAND_SET_SPEED_AND_PITCH);
                return builder.build();
            }
        };
    }

    private void initializeMediaSession() {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        mediaSession = new MediaLibrarySession.Builder(this, player, new LibraryCallback())
            .setSessionActivity(pendingIntent)
            .build();
        staticPlayer = player;
        staticMediaSession = mediaSession;
    }

    private void initializeCast() {
        try {
            castContext = CastContext.getSharedInstance(this);
            sessionManager = castContext.getSessionManager();
            sessionManagerListener = new SessionManagerListener<CastSession>() {
                @Override public void onSessionStarting(CastSession session) {}
                @Override public void onSessionStarted(CastSession session, String s) { handleCastStart(session); }
                @Override public void onSessionStartFailed(CastSession session, int i) {}
                @Override public void onSessionEnding(CastSession session) {}
                @Override public void onSessionEnded(CastSession session, int i) {}
                @Override public void onSessionResuming(CastSession session, String s) {}
                @Override public void onSessionResumed(CastSession session, boolean b) { handleCastStart(session); }
                @Override public void onSessionResumeFailed(CastSession session, int i) {}
                @Override public void onSessionSuspended(CastSession session, int i) {}
            };
            sessionManager.addSessionManagerListener(sessionManagerListener, CastSession.class);
        } catch (Exception e) {
            Log.e(TAG, "Cast initialization failed", e);
        }
    }

    @Nullable
    @Override
    public MediaLibrarySession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    private boolean isFavorite(String url) {
        if (url == null) return false;
        SharedPreferences sharedPreferences = getSharedPreferences("Favorit", MODE_PRIVATE);
        String json = sharedPreferences.getString("courses", null);
        if (json == null) return false;
        List<FavoritsAdapter> favoriteList = new Gson().fromJson(json, new TypeToken<ArrayList<FavoritsAdapter>>() {}.getType());
        if (favoriteList == null) return false;
        for (FavoritsAdapter item : favoriteList) {
            if (url.equals(item.getUrl())) return true;
        }
        return false;
    }

    private void toggleFavorite() {
        if (currentUrl == null) return;
        SharedPreferences sharedPreferences = getSharedPreferences("Favorit", MODE_PRIVATE);
        Gson gson = new Gson();
        String json = sharedPreferences.getString("courses", null);
        ArrayList<FavoritsAdapter> currentFavorites = gson.fromJson(json, new TypeToken<ArrayList<FavoritsAdapter>>() {}.getType());
        if (currentFavorites == null) currentFavorites = new ArrayList<>();

        boolean found = false;
        for (int i = 0; i < currentFavorites.size(); i++) {
            if (currentUrl.equals(currentFavorites.get(i).getUrl())) {
                currentFavorites.remove(i);
                found = true;
                break;
            }
        }

        if (!found) {
            currentFavorites.add(new FavoritsAdapter(currentName, currentUrl, currentImage));
        }

        sharedPreferences.edit().putString("courses", gson.toJson(currentFavorites)).apply();
        updateSessionLayout();
    }

    private interface ApiResponseCallback {
        void onResult(List<ApiResponse> responses);
    }

    private class LibraryCallback implements MediaLibrarySession.Callback {

        @NonNull
        @Override
        public MediaSession.ConnectionResult onConnect(
                @NonNull MediaSession session,
                @NonNull MediaSession.ControllerInfo controller) {

            Log.i(TAG, "Android Auto connectat: " + controller.getPackageName());

            Player.Commands playerCommands =
                    session.getPlayer().getAvailableCommands()
                            .buildUpon()
                            .add(Player.COMMAND_PLAY_PAUSE)
                            .add(Player.COMMAND_STOP)
                            .add(Player.COMMAND_PREPARE)
                            .add(Player.COMMAND_SET_MEDIA_ITEM)
                            .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                            .add(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
                            .add(Player.COMMAND_SEEK_BACK)
                            .add(Player.COMMAND_SEEK_FORWARD)
                            .add(Player.COMMAND_SEEK_TO_NEXT)
                            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                            .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
                            .add(Player.COMMAND_GET_TIMELINE)
                            .build();

            SessionCommand favoriteCommand = new SessionCommand(ACTION_FAVORITE, new Bundle());

            return new MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailablePlayerCommands(playerCommands)
                    .setAvailableSessionCommands(
                            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                                    .buildUpon()
                                    .add(SessionCommand.COMMAND_CODE_LIBRARY_GET_LIBRARY_ROOT)
                                    .add(SessionCommand.COMMAND_CODE_LIBRARY_GET_CHILDREN)
                                    .add(SessionCommand.COMMAND_CODE_LIBRARY_GET_ITEM)
                                    .add(SessionCommand.COMMAND_CODE_LIBRARY_SUBSCRIBE)
                                    .add(SessionCommand.COMMAND_CODE_LIBRARY_UNSUBSCRIBE)
                                    .add(favoriteCommand)
                                    .build())
                    .build();
        }

        @NonNull
        @Override
        public ListenableFuture<SessionResult> onCustomCommand(
                @NonNull MediaSession session,
                @NonNull MediaSession.ControllerInfo controller,
                @NonNull SessionCommand customCommand,
                @NonNull Bundle args) {
            if (customCommand.customAction.equals(ACTION_FAVORITE)) {
                toggleFavorite();
                return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
            }
            return Futures.immediateFuture(new SessionResult(SessionError.ERROR_NOT_SUPPORTED));
        }

        @NonNull
        @Override
        public ListenableFuture<MediaSession.MediaItemsWithStartPosition> onPlaybackResumption(
                @NonNull MediaSession session, @NonNull MediaSession.ControllerInfo controller) {

            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
            boolean automatic = prefs.getBoolean("automatic_bluetooth", false);
            String que = prefs.getString("llista_automatic_bluetooth", "1");

            List<MediaItem> items = new ArrayList<>();

            if (automatic) {
                if ("1".equals(que)) {
                    addRecentPodcast(items, prefs);
                    addRecentRadio(items, prefs);
                } else {
                    addRecentRadio(items, prefs);
                    addRecentPodcast(items, prefs);
                }
            } else {
                addRecentItems(items);
            }

            if (items.isEmpty()) {
                return Futures.immediateFailedFuture(new UnsupportedOperationException());
            }

            long startPosition = 0;
            MediaItem firstItem = items.get(0);
            if (firstItem.mediaMetadata.extras != null) {
                startPosition = firstItem.mediaMetadata.extras.getLong("lloc", 0);
            }

            Intent intent = new Intent();
            intent.putExtra("url_music", firstItem.requestMetadata.mediaUri != null ? firstItem.requestMetadata.mediaUri.toString() : (firstItem.localConfiguration != null ? firstItem.localConfiguration.uri.toString() : null));
            intent.putExtra("name", firstItem.mediaMetadata.title != null ? firstItem.mediaMetadata.title.toString() : null);
            intent.putExtra("image", firstItem.mediaMetadata.artworkUri != null ? firstItem.mediaMetadata.artworkUri.toString() : null);
            intent.putExtra("epg", firstItem.mediaMetadata.extras != null ? firstItem.mediaMetadata.extras.getString("epg") : null);
            intent.putExtra("que_es", firstItem.mediaMetadata.extras != null ? firstItem.mediaMetadata.extras.getString("que_es") : null);
            intent.putExtra("index", firstItem.mediaMetadata.extras != null ? firstItem.mediaMetadata.extras.getInt("index", -1) : -1);
            intent.putExtra("lloc", startPosition);

            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                handleNewIntent(intent);
            });

            return Futures.immediateFuture(new MediaSession.MediaItemsWithStartPosition(items, 0, startPosition));
        }

        // ----------------------------------------------------------------------
        // QUAN L'USUARI PREM PLAY SOBRE UN ELEMENT D'ANDROID AUTO
        // ----------------------------------------------------------------------

        @NonNull
        @Override
        public ListenableFuture<List<MediaItem>> onAddMediaItems(
                @NonNull MediaSession session,
                @NonNull MediaSession.ControllerInfo controller,
                @NonNull List<MediaItem> mediaItems) {

            List<MediaItem> result = new ArrayList<>();

            for (MediaItem item : mediaItems) {
                // Recuperem les dades dels extras, prioritzant RequestMetadata si MediaMetadata arriba netejat
                Bundle extras = item.mediaMetadata.extras;
                if (extras == null || extras.isEmpty()) {
                    extras = item.requestMetadata.extras;
                }
                if (extras == null) extras = new Bundle();

                String mediaId = item.mediaId;
                
                // Recuperem el títol (prioritat: MediaMetadata -> Extras)
                String name = (item.mediaMetadata.title != null) ? item.mediaMetadata.title.toString() : null;
                if ((name == null || name.isEmpty() || name.equals("null")) && extras.containsKey("name")) {
                    name = extras.getString("name");
                }

                String image = extras.getString("image", "");
                String epg = extras.getString("epg", "");
                String type = extras.getString("que_es", "radio");
                long lloc = extras.getLong("lloc", 0L);

                Log.i(TAG, "onAddMediaItems: mediaId=" + mediaId + ", name=" + name + ", type=" + type + ", incomingLloc=" + lloc);
                if (lloc == 0) {
                    lloc = getSavedPosition(mediaId, name);
                    Log.i(TAG, "onAddMediaItems: resolved lloc from history=" + lloc);
                }

                // Si encara no tenim imatge, provem d'agafar artworkUri
                if ((image == null || image.isEmpty()) && item.mediaMetadata.artworkUri != null) {
                    image = item.mediaMetadata.artworkUri.toString();
                }

                Intent intent = new Intent();
                intent.putExtra("url_music", mediaId);
                intent.putExtra("name", (name != null) ? name : "Ràdios Mobile");
                intent.putExtra("image", image);
                intent.putExtra("epg", epg);
                intent.putExtra("que_es", type);
                intent.putExtra("lloc", lloc);
                intent.putExtra("index", -1);

                handleNewIntent(intent);

                Bundle updatedExtras = new Bundle(extras);
                updatedExtras.putLong("lloc", lloc);
                updatedExtras.putString("que_es", type);
                if (name != null) updatedExtras.putString("name", name);
                if (image != null) updatedExtras.putString("image", image);

                MediaMetadata updatedMetadata = item.mediaMetadata.buildUpon()
                        .setExtras(updatedExtras)
                        .build();

                MediaItem updatedItem = item.buildUpon()
                        .setUri(Uri.parse(mediaId))
                        .setMediaMetadata(updatedMetadata)
                        .setRequestMetadata(new RequestMetadata.Builder().setExtras(updatedExtras).build())
                        .build();

                result.add(updatedItem);
            }

            return Futures.immediateFuture(result);
        }

        // ----------------------------------------------------------------------
        // ROOT
        // ----------------------------------------------------------------------

        @NonNull
        @Override
        public ListenableFuture<LibraryResult<MediaItem>> onGetLibraryRoot(
                @NonNull MediaLibrarySession session,
                @NonNull MediaSession.ControllerInfo browser,
                @Nullable MediaLibraryService.LibraryParams params) {

            Bundle extras = new Bundle();

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM);

            MediaItem root =
                    new MediaItem.Builder()
                            .setMediaId("root")
                            .setMediaMetadata(
                                    new MediaMetadata.Builder()
                                            .setTitle("Radios Mobile")
                                            .setIsBrowsable(true)
                                            .setIsPlayable(false)
                                            .setExtras(extras)
                                            .build())
                            .build();

            return Futures.immediateFuture(
                    LibraryResult.ofItem(root, params));
        }

        // ----------------------------------------------------------------------
        // MENÚS
        // ----------------------------------------------------------------------

        @NonNull
        @Override
        public ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> onGetChildren(
                @NonNull MediaLibrarySession session,
                @NonNull MediaSession.ControllerInfo browser,
                @NonNull String parentId,
                int page,
                int pageSize,
                @Nullable MediaLibraryService.LibraryParams params) {

            List<MediaItem> items = new ArrayList<>();

            switch (parentId) {

                case "root":

                    items.add(createRootItem(
                            "inici",
                            "Inici",
                            "android.resource://com.mobile.radiosmobile/drawable/outline_home_24_white",
                            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM));

                    items.add(createRootItem(
                            "recents",
                            "Recents",
                            "android.resource://com.mobile.radiosmobile/drawable/outline_access_time_24",
                            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM));

                    items.add(createRootItem(
                            "biblioteca",
                            "Biblioteca",
                            "android.resource://com.mobile.radiosmobile/drawable/library_white",
                            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM));

                    return Futures.immediateFuture(
                            LibraryResult.ofItemList(
                                    ImmutableList.copyOf(items),
                                    params));

                case "biblioteca":

                    items.add(createBrowsableItem("preferits", "Preferits"));
                    items.add(createBrowsableItem("historial", "Historial"));
                    items.add(createBrowsableItem("baixades", "Baixades"));

                    return Futures.immediateFuture(
                            LibraryResult.ofItemList(
                                    ImmutableList.copyOf(items),
                                    params));

                case "recents":

                    addRecentItems(items);

                    return Futures.immediateFuture(
                            LibraryResult.ofItemList(
                                    ImmutableList.copyOf(items),
                                    params));

                case "preferits":

                    addFavoriteItems(items);

                    return Futures.immediateFuture(
                            LibraryResult.ofItemList(
                                    ImmutableList.copyOf(items),
                                    params));

                case "historial":

                    addHistorialItems(items);

                    return Futures.immediateFuture(
                            LibraryResult.ofItemList(
                                    ImmutableList.copyOf(items),
                                    params));

                case "baixades":

                    addBaixadesItems(items);

                    return Futures.immediateFuture(
                            LibraryResult.ofItemList(
                                    ImmutableList.copyOf(items),
                                    params));
            }

            if (parentId.startsWith("podcast_category:")) {
                try {
                    int index = Integer.parseInt(parentId.replace("podcast_category:", ""));
                    return getPodcastCategoryItems(index, params);
                } catch (Exception e) {
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params));
                }
            }

            if (parentId.startsWith("list_category:")) {
                try {
                    int index = Integer.parseInt(parentId.replace("list_category:", ""));
                    return getListCategoryItems(index, params);
                } catch (Exception e) {
                    return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params));
                }
            }

            if (parentId.startsWith("podcast:")) {
                String podcastUrl = parentId.replace("podcast:", "");
                int pipeIdx = podcastUrl.indexOf("|");
                if (pipeIdx != -1) {
                    podcastUrl = podcastUrl.substring(0, pipeIdx);
                }
                return getPodcastEpisodes(
                        podcastUrl,
                        params);
            }

            if (parentId.equals("inici")) {
                return getIniciItems(params);
            }

            return Futures.immediateFuture(
                    LibraryResult.ofItemList(
                            ImmutableList.of(),
                            params));
        }

        @NonNull
        @Override
        public ListenableFuture<LibraryResult<MediaItem>> onGetItem(
                @NonNull MediaLibrarySession session,
                @NonNull MediaSession.ControllerInfo browser,
                @NonNull String mediaId) {
            return Futures.immediateFuture(
                    LibraryResult.ofError(SessionError.ERROR_NOT_SUPPORTED));
        }

        @NonNull
        @Override
        public ListenableFuture<LibraryResult<Void>> onSubscribe(
                @NonNull MediaLibrarySession session,
                @NonNull MediaSession.ControllerInfo browser,
                @NonNull String parentId,
                @Nullable MediaLibraryService.LibraryParams params) {
            Log.i(TAG, "onSubscribe: parentId=" + parentId);
            if ("inici".equals(parentId)) {
                session.notifyChildrenChanged(parentId, Integer.MAX_VALUE, null);
            }
            return Futures.immediateFuture(LibraryResult.ofVoid());
        }

        // ----------------------------------------------------------------------
        // HELPERS
        // ----------------------------------------------------------------------

        private void fetchApiResponses(ApiResponseCallback callback) {
            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(ApiUtils.mode + ApiUtils.domain + ApiUtils.port)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();

            ApiService api = retrofit.create(ApiService.class);

            api.getApiResponse(ApiUtils.directori + ApiUtils.inici + ApiUtils.key + ApiUtils.withEPG)
                    .enqueue(new Callback<List<ApiResponse>>() {
                        @Override
                        public void onResponse(
                                Call<List<ApiResponse>> call,
                                Response<List<ApiResponse>> response) {
                            if (response.isSuccessful() && response.body() != null) {
                                callback.onResult(response.body());
                            } else {
                                callback.onResult(null);
                            }
                        }

                        @Override
                        public void onFailure(
                                Call<List<ApiResponse>> call,
                                Throwable t) {
                            callback.onResult(null);
                        }
                    });
        }

        private MediaItem createRootItem(
                String id,
                String title,
                String icon,
                int browsableStyle,
                int playableStyle) {

            Bundle extras = new Bundle();

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    browsableStyle);

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    playableStyle);

            if (playableStyle == MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM) {
                extras.putInt(
                        "android.media.browse.CONTENT_STYLE_GRID_COLUMNS",
                        2);
            }

            MediaMetadata metadata =
                    new MediaMetadata.Builder()
                            .setTitle(title)
                            .setArtworkUri(Uri.parse(icon))
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .setExtras(extras)
                            .build();

            return new MediaItem.Builder()
                    .setMediaId(id)
                    .setMediaMetadata(metadata)
                    .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                    .build();
        }

        private MediaItem createRootItem(
                String id,
                String title,
                String icon,
                int style) {
            return createRootItem(id, title, icon, style, style);
        }

        private MediaItem createBrowsableItem(
                String id,
                String title) {

            Bundle extras = new Bundle();

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

            MediaMetadata metadata =
                    new MediaMetadata.Builder()
                            .setTitle(title)
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .setExtras(extras)
                            .build();

            return new MediaItem.Builder()
                    .setMediaId(id)
                    .setMediaMetadata(metadata)
                    .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                    .build();
        }

        private MediaItem createRadioItem(ApiResponse.JsonContent item, String groupTitle) {

            Bundle extras = new Bundle();

            extras.putString(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE,
                    groupTitle != null && !groupTitle.isEmpty() ? groupTitle : "Ràdios");

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM);

            extras.putInt("android.media.browse.CONTENT_STYLE_GRID_COLUMNS", 2);

            String name = item.nom != null && !item.nom.isEmpty() ? item.nom : (item.name != null ? item.name : "");
            String image = item.url_logo != null && !item.url_logo.isEmpty() ? item.url_logo : (item.image != null ? item.image : "");
            String url = item.url_musica != null && !item.url_musica.isEmpty() ? item.url_musica : (item.url != null ? item.url : "");

            extras.putString("name", name);
            extras.putString("image", image);
            extras.putString("epg", item.url_epg != null ? item.url_epg : "");
            extras.putString("que_es", "radio");

            MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                            .setTitle(name)
                            .setSubtitle(item.current_epg_title)
                            .setIsBrowsable(false)
                            .setIsPlayable(true)
                            .setExtras(extras);
            if (image != null && !image.isEmpty()) {
                try {
                    metaBuilder.setArtworkUri(Uri.parse(image));
                } catch (Exception e) {}
            }
            MediaMetadata metadata = metaBuilder.build();

            return new MediaItem.Builder()
                    .setMediaId(url)
                    .setUri(url)
                    .setMediaMetadata(metadata)
                    .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                    .build();
        }

        private MediaItem createPodcastCategoryFolder(ApiResponse apiResponse, int index) {

            Bundle extras = new Bundle();

            String rawName = apiResponse.name;
            String title = "Pòdcasts";
            if (rawName != null && !rawName.trim().isEmpty()) {
                if (rawName.startsWith(" ") || rawName.startsWith("-") || rawName.startsWith("+")) {
                    title = "Pòdcasts" + rawName;
                } else {
                    title = "Pòdcasts " + rawName;
                }
            }

            extras.putString(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE,
                    "Pòdcasts");

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM);

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM);

            extras.putInt("android.media.browse.CONTENT_STYLE_GRID_COLUMNS", 2);

            MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                            .setTitle(title)
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .setExtras(extras);

            if (apiResponse.json != null && !apiResponse.json.isEmpty()) {
                ApiResponse.JsonContent first = apiResponse.json.get(0);
                String img = first.image_podcast != null && !first.image_podcast.isEmpty() ? first.image_podcast : first.image;
                if (img != null && !img.isEmpty()) {
                    try {
                        metaBuilder.setArtworkUri(Uri.parse(img));
                    } catch (Exception e) {}
                }
            }

            MediaMetadata metadata = metaBuilder.build();

            return new MediaItem.Builder()
                    .setMediaId("podcast_category:" + index)
                    .setMediaMetadata(metadata)
                    .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                    .build();
        }

        private MediaItem createPodcastFolder(ApiResponse.JsonContent item) {

            Bundle extras = new Bundle();

            extras.putString(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE,
                    "Pòdcasts");

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

            String name = item.name_podcast != null && !item.name_podcast.isEmpty() ? item.name_podcast : (item.name != null ? item.name : "");
            String image = item.image_podcast != null && !item.image_podcast.isEmpty() ? item.image_podcast : (item.image != null ? item.image : "");
            String url = item.url_podcast != null && !item.url_podcast.isEmpty() ? item.url_podcast : (item.url != null ? item.url : "");

            String uniqueMediaId = "podcast:" + url + "|" + System.currentTimeMillis();

            MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                            .setTitle(name)
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .setExtras(extras);
            if (image != null && !image.isEmpty()) {
                try {
                    metaBuilder.setArtworkUri(Uri.parse(image));
                } catch (Exception e) {}
            }
            MediaMetadata metadata = metaBuilder.build();

            return new MediaItem.Builder()
                    .setMediaId(uniqueMediaId)
                    .setMediaMetadata(metadata)
                    .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                    .build();
        }

        private MediaItem createListCategoryFolder(ApiResponse apiResponse, int index) {

            Bundle extras = new Bundle();

            String title = apiResponse.name != null && !apiResponse.name.trim().isEmpty() ? apiResponse.name : "Llista";

            extras.putString(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE,
                    "Llistes");

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

            MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                            .setTitle(title)
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .setExtras(extras);

            if (apiResponse.json != null && !apiResponse.json.isEmpty()) {
                ApiResponse.JsonContent first = apiResponse.json.get(0);
                String img = first.image != null && !first.image.isEmpty() ? first.image : first.url_logo;
                if (img != null && !img.isEmpty()) {
                    try {
                        metaBuilder.setArtworkUri(Uri.parse(img));
                    } catch (Exception e) {}
                }
            }

            MediaMetadata metadata = metaBuilder.build();

            return new MediaItem.Builder()
                    .setMediaId("list_category:" + index)
                    .setMediaMetadata(metadata)
                    .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                    .build();
        }

        private MediaItem createPodcastItem(ApiResponse.JsonContent item,
                                            String groupTitle) {

            Bundle extras = new Bundle();

            extras.putString(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE,
                    "Llistes");

            extras.putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

            String name = item.name != null && !item.name.isEmpty() ? item.name : (item.nom != null ? item.nom : "");
            String image = item.image != null && !item.image.isEmpty() ? item.image : (item.url_logo != null ? item.url_logo : "");
            String url = item.url != null && !item.url.isEmpty() ? item.url : (item.url_musica != null ? item.url_musica : "");

            extras.putString("name", name);
            extras.putString("image", image);
            extras.putString("que_es", "podcast");

            MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                            .setTitle(name)
                            .setIsBrowsable(false)
                            .setIsPlayable(true)
                            .setExtras(extras);
            if (image != null && !image.isEmpty()) {
                try {
                    metaBuilder.setArtworkUri(Uri.parse(image));
                } catch (Exception e) {}
            }
            MediaMetadata metadata = metaBuilder.build();

            return new MediaItem.Builder()
                    .setMediaId(url)
                    .setUri(url)
                    .setMediaMetadata(metadata)
                    .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                    .build();
        }

        private ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> getIniciItems(
                LibraryParams params) {

            Log.i(TAG, "Recarregant la pàgina d'inici (Inici) d'Android Auto des del servidor...");
            SettableFuture<LibraryResult<ImmutableList<MediaItem>>> future =
                    SettableFuture.create();

            fetchApiResponses(responses -> {
                if (responses == null) {
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN));
                    return;
                }

                List<MediaItem> items = new ArrayList<>();

                for (int i = 0; i < responses.size(); i++) {
                    ApiResponse apiResponse = responses.get(i);
                    String type = apiResponse.type;

                    if ("radios".equals(type) || "radio".equals(type)) {
                        if (apiResponse.json != null) {
                            saveRadiosToPreferences(new Gson().toJson(apiResponse.json));
                            String radioGroupTitle = "Ràdios";
                            if (apiResponse.name != null && !apiResponse.name.trim().isEmpty()) {
                                if (apiResponse.name.startsWith(" ") || apiResponse.name.startsWith("-") || apiResponse.name.startsWith("+")) {
                                    radioGroupTitle = "Ràdios" + apiResponse.name;
                                } else {
                                    radioGroupTitle = "Ràdios " + apiResponse.name;
                                }
                            }
                            for (ApiResponse.JsonContent radio : apiResponse.json) {
                                items.add(createRadioItem(radio, radioGroupTitle));
                            }
                        }
                    } else if ("podcasts".equals(type) || "podcast".equals(type)) {
                        items.add(createPodcastCategoryFolder(apiResponse, i));
                    } else if ("list".equals(type) || "lista".equals(type)) {
                        items.add(createListCategoryFolder(apiResponse, i));
                    }
                }

                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params));
            });

            return future;
        }

        private ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> getPodcastCategoryItems(
                int index,
                @Nullable LibraryParams params) {

            SettableFuture<LibraryResult<ImmutableList<MediaItem>>> future =
                    SettableFuture.create();

            fetchApiResponses(responses -> {
                if (responses == null || index < 0 || index >= responses.size()) {
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN));
                    return;
                }

                ApiResponse category = responses.get(index);
                List<MediaItem> items = new ArrayList<>();

                if (category.json != null) {
                    for (ApiResponse.JsonContent podcast : category.json) {
                        items.add(createPodcastFolder(podcast));
                    }
                }

                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params));
            });

            return future;
        }

        private ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> getListCategoryItems(
                int index,
                @Nullable LibraryParams params) {

            SettableFuture<LibraryResult<ImmutableList<MediaItem>>> future =
                    SettableFuture.create();

            fetchApiResponses(responses -> {
                if (responses == null || index < 0 || index >= responses.size()) {
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN));
                    return;
                }

                ApiResponse category = responses.get(index);
                List<MediaItem> items = new ArrayList<>();

                if (category.json != null) {
                    for (ApiResponse.JsonContent podcast : category.json) {
                        items.add(createPodcastItem(podcast, category.name));
                    }
                }

                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params));
            });

            return future;
        }

        // ----------------------------------------------------------------------
        // RECENTS
        // ----------------------------------------------------------------------

        private void addRecentItems(List<MediaItem> items) {
            SharedPreferences prefs =
                    PreferenceManager.getDefaultSharedPreferences(getApplicationContext());

            Log.i("ExoplayerService",items.toString());

            addRecentPodcast(items, prefs);
            addRecentRadio(items, prefs);
        }

        private void addRecentPodcast(List<MediaItem> items, SharedPreferences prefs) {
            String url = prefs.getString("url", null);
            if (url != null && !url.isEmpty() && prefs.getString("name", null) != null) {

                Bundle extras = new Bundle();

                extras.putString(
                        MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE,
                        "Pòdcast");

                extras.putInt(
                        MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                        MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM);

                extras.putInt("android.media.browse.CONTENT_STYLE_GRID_COLUMNS", 2);

                extras.putString("name", prefs.getString("name", ""));
                extras.putString("image", prefs.getString("imatge", ""));
                extras.putString("que_es", "podcast");

                long savedPos = getSavedPosition(url, prefs.getString("name", ""));
                if (savedPos == 0) {
                    savedPos = prefs.getLong("position", 0);
                }
                extras.putLong("lloc", savedPos);

                long tot = prefs.getLong("tot", 0);
                String subtitle = null;
                if (tot > 0) {
                    long remainingMs = Math.max(0, tot - savedPos);
                    int minutesLeft = (int) (remainingMs / (1000 * 60));
                    subtitle = "Queden " + minutesLeft + " min";
                }

                MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                                .setTitle(prefs.getString("name", ""))
                                .setExtras(extras)
                                .setIsPlayable(true)
                                .setIsBrowsable(false)
                                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST);

                if (subtitle != null) {
                    metaBuilder.setSubtitle(subtitle);
                }
                if (tot > 0) {
                    metaBuilder.setDurationMs(tot);
                }

                String image = prefs.getString("imatge", "");
                if (image != null && !image.isEmpty()) {
                    try {
                        metaBuilder.setArtworkUri(Uri.parse(image));
                    } catch (Exception e) {}
                }
                MediaMetadata metadata = metaBuilder.build();

                items.add(
                        new MediaItem.Builder()
                                .setMediaId(url)
                                .setUri(url)
                                .setMediaMetadata(metadata)
                                .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                                .build());
            }
        }

        private void addRecentRadio(List<MediaItem> items, SharedPreferences prefs) {
            String url = prefs.getString("url_radio", null);
            if (url != null && !url.isEmpty() && prefs.getString("name_radio", null) != null) {

                Bundle extras = new Bundle();

                extras.putString(
                        MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE,
                        "Ràdio");

                extras.putInt(
                        MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                        MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM);

                extras.putInt("android.media.browse.CONTENT_STYLE_GRID_COLUMNS", 2);

                extras.putString("name",
                        prefs.getString("name_radio", ""));

                extras.putString("image",
                        prefs.getString("imatge_radio", ""));

                extras.putString("epg",
                        prefs.getString("epg_radio", ""));

                extras.putString("que_es", "radio");

                MediaMetadata metadata =
                        new MediaMetadata.Builder()
                                .setTitle(
                                        prefs.getString("name_radio", ""))
                                .setArtworkUri(Uri.parse(
                                        prefs.getString("imatge_radio", "")))
                                .setExtras(extras)
                                .setIsPlayable(true)
                                .setIsBrowsable(false)
                                .build();

                items.add(
                        new MediaItem.Builder()
                                .setMediaId(url)
                                .setUri(url)
                                .setMediaMetadata(metadata)
                                .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                                .build());
            }
        }

        private void addFavoriteItems(List<MediaItem> items) {

            SharedPreferences prefs =
                    getSharedPreferences("Favorit", MODE_PRIVATE);

            String json =
                    prefs.getString("courses", null);

            if (json == null)
                return;

            List<FavoritsAdapter> list =
                    new Gson().fromJson(
                            json,
                            new TypeToken<ArrayList<FavoritsAdapter>>() {
                            }.getType());

            for (FavoritsAdapter fav : list) {

                Bundle extras = new Bundle();

                extras.putInt(
                        MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                        MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

                extras.putString("name", fav.getName());
                extras.putString("image", fav.getImatge());
                extras.putString("que_es", "podcast");
                long savedPos = getSavedPosition(fav.getUrl(), fav.getName());
                if (savedPos > 0) {
                    extras.putLong("lloc", savedPos);
                }

                MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                                .setTitle(fav.getName())
                                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST)
                                .setExtras(extras)
                                .setIsPlayable(true)
                                .setIsBrowsable(false);
                if (fav.getImatge() != null && !fav.getImatge().isEmpty()) {
                    try {
                        metaBuilder.setArtworkUri(Uri.parse(fav.getImatge()));
                    } catch (Exception e) {}
                }
                MediaMetadata metadata = metaBuilder.build();

                items.add(
                        new MediaItem.Builder()
                                .setMediaId(fav.getUrl())
                                .setUri(fav.getUrl())
                                .setMediaMetadata(metadata)
                                .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                                .build());

            }

        }

        private void addHistorialItems(List<MediaItem> items) {

            SharedPreferences prefs =
                    getSharedPreferences("Historial", MODE_PRIVATE);

            String json =
                    prefs.getString("courses", null);

            if (json == null)
                return;

            List<HistorialAdapter> list =
                    new Gson().fromJson(
                            json,
                            new TypeToken<ArrayList<HistorialAdapter>>() {
                            }.getType());

            if (list != null) {
                Collections.reverse(list);
            }

            for (HistorialAdapter h : list) {

                long remainingMs = Math.max(0, h.getTot() - h.getNow());
                int minutesLeft = (int) (remainingMs / (1000 * 60));
                String subtitle = "Queden " + minutesLeft + " min";

                Bundle extras = new Bundle();

                extras.putInt(
                        MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                        MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

                extras.putString("name", h.getName());
                extras.putString("image", h.getImatge());
                extras.putString("que_es", "podcast");
                extras.putLong("lloc", h.getNow());

                MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                                .setTitle(h.getName())
                                .setSubtitle(subtitle)
                                .setDurationMs(h.getTot())
                                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST)
                                .setExtras(extras)
                                .setIsPlayable(true)
                                .setIsBrowsable(false);
                if (h.getImatge() != null && !h.getImatge().isEmpty()) {
                    try {
                        metaBuilder.setArtworkUri(Uri.parse(h.getImatge()));
                    } catch (Exception e) {}
                }
                MediaMetadata metadata = metaBuilder.build();

                items.add(
                        new MediaItem.Builder()
                                .setMediaId(h.getUrl())
                                .setUri(h.getUrl())
                                .setMediaMetadata(metadata)
                                .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                                .build());

            }

        }

        private void addBaixadesItems(List<MediaItem> items) {

            SharedPreferences prefs =
                    getSharedPreferences("SongsDownload", MODE_PRIVATE);

            String json =
                    prefs.getString("courses", null);

            if (json == null)
                return;

            List<SongsDownloadAdapter> list =
                    new Gson().fromJson(
                            json,
                            new TypeToken<ArrayList<SongsDownloadAdapter>>() {
                            }.getType());

            for (SongsDownloadAdapter song : list) {

                Bundle extras = new Bundle();

                extras.putInt(
                        MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                        MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

                extras.putString("name", song.getName());
                extras.putString("que_es", "podcast");
                long savedPos = getSavedPosition(song.getUrl(), song.getName());
                if (savedPos > 0) {
                    extras.putLong("lloc", savedPos);
                }

                MediaMetadata.Builder metaBuilder = new MediaMetadata.Builder()
                                .setTitle(song.getName())
                                .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST)
                                .setExtras(extras)
                                .setIsPlayable(true)
                                .setIsBrowsable(false);
                MediaMetadata metadata = metaBuilder.build();

                items.add(
                        new MediaItem.Builder()
                                .setMediaId(song.getUrl())
                                .setUri(song.getUrl())
                                .setMediaMetadata(metadata)
                                .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                                .build());

            }

        }
        // ----------------------------------------------------------------------
        // PODCAST EPISODES
        // ----------------------------------------------------------------------

        private ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> getPodcastEpisodes(
                String podcastUrl,
                @Nullable MediaLibraryService.LibraryParams params) {

            Log.i(TAG, "getPodcastEpisodes: requested podcastUrl=" + podcastUrl);
            SettableFuture<LibraryResult<ImmutableList<MediaItem>>> future =
                    SettableFuture.create();

            Executors.newSingleThreadExecutor().execute(() -> {

                try {

                    URL url = new URL(podcastUrl);

                    HttpURLConnection connection =
                            (HttpURLConnection) url.openConnection();

                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(60000);
                    connection.setReadTimeout(60000);

                    int responseCode = connection.getResponseCode();
                    Log.i(TAG, "getPodcastEpisodes: responseCode=" + responseCode + " for url=" + podcastUrl);

                    if (responseCode != HttpURLConnection.HTTP_OK) {
                        Log.e(TAG, "getPodcastEpisodes: HTTP error response code: " + responseCode);
                        future.set(
                                LibraryResult.ofError(
                                        SessionError.ERROR_UNKNOWN));

                        return;
                    }

                    Scanner scanner =
                            new Scanner(connection.getInputStream());

                    StringBuilder jsonBuilder =
                            new StringBuilder();

                    while (scanner.hasNextLine()) {
                        jsonBuilder.append(scanner.nextLine());
                    }

                    scanner.close();

                    String jsonString = jsonBuilder.toString();
                    Log.i(TAG, "getPodcastEpisodes: received json length=" + jsonString.length() + ", preview=" + (jsonString.length() > 300 ? jsonString.substring(0, 300) : jsonString));

                    JSONObject json =
                            new JSONObject(jsonString);

                    if (!json.has("items")) {
                        Log.e(TAG, "getPodcastEpisodes: JSON does not contain 'items'! Full JSON: " + jsonString);
                    }

                    JSONArray episodes =
                            json.getJSONArray("items");

                    Log.i(TAG, "getPodcastEpisodes: parsed episodes count=" + episodes.length());

                    List<MediaItem> mediaItems =
                            new ArrayList<>();

                    for (int i = 0; i < episodes.length(); i++) {
                        try {
                            JSONObject episode =
                                    episodes.getJSONObject(i);

                            String urlEpisode =
                                    episode.getJSONArray("enclosures")
                                            .getJSONObject(0)
                                            .getString("url");

                            String title =
                                    episode.getString("title");

                            String image =
                                    ApiUtils.mode + ApiUtils.domain + ApiUtils.port + ApiUtils.directori +"getImage" + ApiUtils.key +"&url=tune.png";

                            JSONObject imageObject =
                                    episode.optJSONObject("itunes_image");

                            if (imageObject != null) {

                                image =
                                        imageObject.optString(
                                                "href",
                                                image);
                            }

                            Bundle extras =
                                    new Bundle();

                            extras.putString(
                                    "name",
                                    title);

                            extras.putString(
                                    "image",
                                    image);

                            extras.putString(
                                    "que_es",
                                    "podcast");

                            extras.putInt(
                                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM);

                            MediaMetadata metadata =
                                    new MediaMetadata.Builder()
                                            .setTitle(title)
                                            .setArtworkUri(Uri.parse(image))
                                            .setExtras(extras)
                                            .setIsPlayable(true)
                                            .setIsBrowsable(false)
                                            .build();

                            mediaItems.add(

                                    new MediaItem.Builder()
                                            .setMediaId(urlEpisode)
                                            .setUri(urlEpisode)
                                            .setMediaMetadata(metadata)
                                            .setRequestMetadata(new RequestMetadata.Builder().setExtras(extras).build())
                                            .build()

                            );
                        } catch (Exception ex) {
                            Log.e(TAG, "getPodcastEpisodes: error parsing episode at index " + i, ex);
                        }
                    }

                    future.set(

                            LibraryResult.ofItemList(
                                    ImmutableList.copyOf(mediaItems),
                                    params)

                    );

                } catch (Exception e) {

                    Log.e(TAG,
                            "Error carregant episodis per url=" + podcastUrl,
                            e);

                    future.set(
                            LibraryResult.ofError(
                                    SessionError.ERROR_UNKNOWN));

                }

            });

            return future;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            if (intent.getAction().equals("STOP_ACTION")) {
                stopSelf();
                return START_NOT_STICKY;
            }
        }

        if (intent != null && intent.hasExtra("url_music")) {
            handleNewIntent(intent);
        }

        return super.onStartCommand(intent, flags, startId);
    }

    private void handleNewIntent(Intent intent) {
        currentUrl = intent.getStringExtra("url_music");
        if (currentUrl == null) {
            Log.e(TAG, "handleNewIntent: url_music is null");
            return;
        }
        currentName = intent.getStringExtra("name");
        if (currentName == null) currentName = "Ràdios Mobile";
        currentImage = intent.getStringExtra("image");
        originalImage = currentImage;
        currentEpgUrl = intent.getStringExtra("epg");
        queEs = intent.getStringExtra("que_es");
        if ("podcast".equals(queEs)) {
            currentIndex = -1;
        } else {
            currentIndex = intent.getIntExtra("index", -1);
        }
        long startPos = intent.getLongExtra("lloc", 0);
        Log.i(TAG, "handleNewIntent: incoming startPos=" + startPos + ", url=" + currentUrl + ", name=" + currentName + ", queEs=" + queEs);
        if (startPos == 0 && currentUrl != null) {
            startPos = getSavedPosition(currentUrl, currentName);
            Log.i(TAG, "handleNewIntent: resolved startPos from history=" + startPos);
        }
        pendingSeekPosition = startPos;

        current_title_epg = "Ràdios Mobile";

        Log.i(TAG, "handleNewIntent: " + currentName + " "+ currentImage + " " + currentEpgUrl + " (" + queEs + ")");

        MediaItem mediaItem = buildMediaItem(currentUrl, currentName, current_title_epg, currentImage, queEs);

        if (exoPlayer == null) {
            initializePlayer();
        }

        Player targetPlayer = getActivePlayer();
        targetPlayer.setMediaItem(mediaItem, startPos > 0 ? startPos : 0);
        targetPlayer.setPlayWhenReady(true);
        targetPlayer.prepare();
        targetPlayer.play();

        updateMetadata(currentName, current_title_epg, currentImage);
        updateSessionLayout();
        startEpgUpdates();
    }

    private void updateSessionLayout() {
        if (mediaSession == null) return;

        List<CommandButton> customLayout = new ArrayList<>();
        String urlToUse = (currentUrl != null) ? currentUrl : (player.getCurrentMediaItem() != null ? player.getCurrentMediaItem().mediaId : null);

        Log.i(TAG, "updateSessionLayout: queEs=" + queEs + ", url=" + urlToUse);

        if ("podcast".equals(queEs) && urlToUse != null) {
            boolean favorite = isFavorite(urlToUse);
            int iconRes = favorite ? R.drawable.baseline_favorite_24 : R.drawable.baseline_favorite_border_24;
            Log.i(TAG, "updateSessionLayout: Adding heart, favorite=" + favorite);
            
            customLayout.add(new CommandButton.Builder()
                .setSessionCommand(new SessionCommand(ACTION_FAVORITE, new Bundle()))
                .setDisplayName(favorite ? "Treure de preferits" : "Afegir a preferits")
                .setIconResId(iconRes)
                .setEnabled(true)
                .build());
        }

        Bundle extras = new Bundle();
        extras.putString("que_es", queEs);
        extras.putBoolean("androidx.media3.session.SESSION_EXTRAS_KEY_SLOT_RESERVATION_SKIP_TO_PREVIOUS", true);
        extras.putBoolean("androidx.media3.session.SESSION_EXTRAS_KEY_SLOT_RESERVATION_SKIP_TO_NEXT", true);
        extras.putBoolean("android.media.playback.EXTRA_RESERVE_PREV_SLOT", true);
        extras.putBoolean("android.media.playback.EXTRA_RESERVE_NEXT_SLOT", true);

        mediaSession.setCustomLayout(ImmutableList.copyOf(customLayout));
        mediaSession.setSessionExtras(extras);
    }

    private void startEpgUpdates() {
        if (epgExecutor != null) {
            epgExecutor.shutdownNow();
            epgExecutor = Executors.newSingleThreadScheduledExecutor();
        }

        if (currentEpgUrl != null && !currentEpgUrl.isEmpty()) {
            scheduleEpgFetch(0);
        }
    }

    private void scheduleEpgFetch(long delaySeconds) {
        epgExecutor.schedule(this::fetchEpg, delaySeconds, TimeUnit.SECONDS);
    }

    private void fetchEpg() {
        if (currentEpgUrl == null) return;

        try {
            Log.i("ExoplayerService","Updating EPG");

            URL url = new URL(currentEpgUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            conn.setRequestMethod("GET");
            int responseCode = conn.getResponseCode();

            if (responseCode != HttpURLConnection.HTTP_OK) {
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setDoOutput(true);

                try (OutputStreamWriter out = new OutputStreamWriter(new BufferedOutputStream(conn.getOutputStream()))) {
                    out.write("{}");
                }
                responseCode = conn.getResponseCode();
            }

            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP error code: " + responseCode);
            }

            StringBuilder resultResult = new StringBuilder();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String line;
                while ((line = in.readLine()) != null) resultResult.append(line);
            }

            JSONObject json = new JSONObject(resultResult.toString());
            long nextFetchSeconds = 60;

            if (json.has("Secondary")) {
                JSONObject secondary = json.getJSONObject("Secondary");
                String title = secondary.optString("Title", currentName);
                String image = secondary.optString("Image", currentImage);
                nextFetchSeconds = secondary.optInt("SecondsLeft", 60) + 2;
                current_title_epg = title;
                updateMetadata(currentName, title, image);
            } else if (json.has("nombre")) {
                String title = json.getString("nombre");
                nextFetchSeconds = json.optInt("remaining", 60) + 2;
                JSONObject images = json.optJSONObject("imagenes");
                String image = images != null ? images.optString("GEN_100x100", currentImage) : currentImage;
                current_title_epg = title;
                updateMetadata(currentName, title, image);
            }

            nextFetchSeconds = Math.max(nextFetchSeconds, 20);

            Log.i("ExoplayerService","Will Update EPG " + nextFetchSeconds);

            scheduleEpgFetch(nextFetchSeconds);

        } catch (Exception e) {
            Log.e(TAG, "EPG fetch error", e);
            scheduleEpgFetch(60);
        }
    }

    private void updateMetadata(String title, String description, String image) {
        String resolvedTitle = title;
        if (isErrorState) {
            if (resolvedTitle != null && resolvedTitle.startsWith("ERROR:")) {
                errorTitleCached = resolvedTitle;
            } else if (errorTitleCached != null && !errorTitleCached.isEmpty()) {
                resolvedTitle = errorTitleCached;
            }
        }
        final String currentResolvedTitle = resolvedTitle;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            if (image != null && !image.isEmpty()) {
                currentImage = image;
            }
            if (description != null) {
                current_title_epg = description;
            }

            Player activePlayer = getActivePlayer();
            if (activePlayer != null) {
                MediaItem currentItem = activePlayer.getCurrentMediaItem();
                if (currentItem == null && currentUrl != null) {
                    currentItem = buildMediaItem(currentUrl, currentName, description, currentImage, queEs);
                    activePlayer.setMediaItem(currentItem);
                }
                if (currentItem != null) {

                    String finalTitle = currentResolvedTitle;
                    String stateValue = "ready";

                    if (isErrorState) {
                        stateValue = "error";
                        if (errorTitleCached != null && !errorTitleCached.isEmpty()) {
                            finalTitle = errorTitleCached;
                        }
                    } else if (activePlayer.getPlaybackState() == Player.STATE_BUFFERING) {
                        if (finalTitle != null && !finalTitle.startsWith("CARREGANT - ")) {
                            finalTitle = "CARREGANT - " + finalTitle;
                        }
                        stateValue = "charging";
                    }

                    Bundle extras = currentItem.mediaMetadata.extras != null ?
                            new Bundle(currentItem.mediaMetadata.extras) : new Bundle();
                    extras.putString("STATE", stateValue);

                    if ((finalTitle == null ? currentItem.mediaMetadata.title == null : finalTitle.equals(currentItem.mediaMetadata.title)) &&
                        (description == null ? currentItem.mediaMetadata.artist == null : description.equals(currentItem.mediaMetadata.artist)) &&
                        stateValue.equals(extras.getString("STATE", ""))) {
                        
                        boolean imageSame = true;
                        if (image != null && !image.isEmpty()) {
                            if (currentItem.mediaMetadata.artworkUri == null || 
                                !image.equals(currentItem.mediaMetadata.artworkUri.toString())) {
                                imageSame = false;
                            }
                        } else if (currentItem.mediaMetadata.artworkUri != null) {
                            imageSame = false;
                        }
                        
                        if (imageSame) {
                            return;
                        }
                    }

                    MediaMetadata.Builder metaBuilder = currentItem.mediaMetadata.buildUpon()
                        .setTitle(finalTitle)
                        .setArtist(description)
                        .setExtras(extras);

                    if (image != null && !image.isEmpty()) {
                        Uri newUri = Uri.parse(image);
                        if (!newUri.equals(currentItem.mediaMetadata.artworkUri)) {
                            try {
                                metaBuilder.setArtworkUri(newUri);
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing metadata image URI", e);
                            }
                        }
                    }

                    MediaMetadata newMetadata = metaBuilder.build();

                    int itemIndex = activePlayer.getCurrentMediaItemIndex();
                    if (itemIndex >= 0 && itemIndex < activePlayer.getMediaItemCount()) {
                        activePlayer.replaceMediaItem(itemIndex,
                            currentItem.buildUpon().setMediaMetadata(newMetadata).build());
                    }

                    if (activePlayer != exoPlayer && exoPlayer != null && exoPlayer.getCurrentMediaItem() != null) {
                        int exoIndex = exoPlayer.getCurrentMediaItemIndex();
                        if (exoIndex >= 0 && exoIndex < exoPlayer.getMediaItemCount()) {
                            exoPlayer.replaceMediaItem(exoIndex,
                                exoPlayer.getCurrentMediaItem().buildUpon().setMediaMetadata(newMetadata).build());
                        }
                    }

                    Log.i(TAG, "Metadata updated: " + finalTitle + " - " + description + " (STATE: " + stateValue + ")");
                }
            }
        });
    }

    public void navigateRadio(String direction) {
        Log.i(TAG, "navigateRadio direction: " + direction + ", currentIndex: " + currentIndex);
        SharedPreferences prefs = getApplicationContext().getSharedPreferences("Radios", Context.MODE_PRIVATE);
        String jsonString = prefs.getString("radios_data", "[]");
        try {
            JSONArray jsonArray = new JSONArray(jsonString);
            if (jsonArray.length() == 0) {
                SharedPreferences defaultPrefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
                String recentUrl = defaultPrefs.getString("url_radio", null);
                String recentName = defaultPrefs.getString("name_radio", null);
                if (recentUrl != null && recentName != null) {
                    Intent intent = new Intent(this, ExoplayerService.class);
                    intent.putExtra("url_music", recentUrl);
                    intent.putExtra("name", recentName);
                    intent.putExtra("que_es", "radio");
                    intent.putExtra("image", defaultPrefs.getString("imatge_radio", ""));
                    intent.putExtra("epg", defaultPrefs.getString("epg_radio", ""));
                    intent.putExtra("index", 0);
                    handleNewIntent(intent);
                }
                return;
            }

            int indexToUse = currentIndex;
            if (indexToUse == -1) {
                for (int i = 0; i < jsonArray.length(); i++) {
                    JSONObject obj = jsonArray.getJSONObject(i);
                    String radioNom = obj.optString("nom", obj.optString("name", ""));
                    if (!radioNom.isEmpty() && (radioNom.equalsIgnoreCase(currentName) || currentName.contains(radioNom))) {
                        indexToUse = i;
                        break;
                    }
                }
            }

            int newIndex;
            if (direction.equals("next")) {
                newIndex = (indexToUse + 1) % jsonArray.length();
            } else {
                newIndex = (indexToUse - 1 + jsonArray.length()) % jsonArray.length();
            }

            JSONObject result = jsonArray.getJSONObject(newIndex);
            String urlMusica = result.optString("url_musica", result.optString("url", ""));
            String nomRadio = result.optString("nom", result.optString("name", "Ràdios Mobile"));
            String urlLogo = result.optString("url_logo", result.optString("image", ""));
            String urlEpg = result.optString("url_epg", "");

            Intent intent = new Intent(this, ExoplayerService.class);
            intent.putExtra("url_music", urlMusica);
            intent.putExtra("name", nomRadio);
            intent.putExtra("que_es", "radio");
            intent.putExtra("image", urlLogo);
            intent.putExtra("epg", urlEpg);
            intent.putExtra("index", newIndex);

            handleNewIntent(intent);
        } catch (Exception e) {
            Log.e(TAG, "Navigation error", e);
        }
    }

    @Override
    public void onPlaybackStateChanged(int playbackState) {
        bufferingHandler.removeCallbacks(bufferingTimeoutRunnable);
        if (playbackState == Player.STATE_BUFFERING) {
            // Només aplicar timeout de buffering per a pòdcasts, mai per a emissores de ràdio en directe
            if (!isErrorState && "podcast".equals(queEs)) {
                bufferingHandler.postDelayed(bufferingTimeoutRunnable, 15000);
            }
        } else if (playbackState == Player.STATE_READY) {
            if (!isErrorState) {
                saveRecent();
            }
            if (pendingSeekPosition > 0) {
                Log.i(TAG, "Exoplayer STATE_READY reached, executing pending seek to: " + pendingSeekPosition);
                Player playerToSeek = getActivePlayer();
                if (playerToSeek != null) {
                    playerToSeek.seekTo(pendingSeekPosition);
                }
                pendingSeekPosition = -1;
            }
        } else if (playbackState == Player.STATE_ENDED) {
            if ("podcast".equals(queEs)) {
                saveRecent();
                Log.i(TAG, "Podcast finished, playing first radio via navigateRadio...");
                navigateRadio("next");
            }
        }
        updateMetadata(currentName, current_title_epg, currentImage);
    }

    @Override
    public void onIsPlayingChanged(boolean isPlaying) {
        if (isPlaying) {
            isErrorState = false;
            errorTitleCached = "";
            if ("podcast".equals(queEs)) {
                startProgressUpdates();
            }
            updateMetadata(currentName, current_title_epg, currentImage);
        } else {
            saveRecent();
            if (progressExecutor != null) {
                progressExecutor.shutdownNow();
                progressExecutor = null;
            }
        }
    }

    private void saveRecent() {
        if (currentUrl == null) return;
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        SharedPreferences.Editor editor = prefs.edit();
        if ("radio".equals(queEs)) {
            editor.putString("name_radio", currentName);
            editor.putString("url_radio", currentUrl);
            editor.putString("imatge_radio", originalImage);
            editor.putString("epg_radio", currentEpgUrl);
            editor.apply();
            Log.i(TAG, "Recent radio saved: " + currentName);
        } else if ("podcast".equals(queEs)) {
            editor.putString("name", currentName);
            editor.putString("url", currentUrl);
            editor.putString("imatge", originalImage);
            Player activePlayer = getActivePlayer();
            if (activePlayer != null) {
                editor.putLong("position", activePlayer.getCurrentPosition());
                editor.putLong("tot", activePlayer.getDuration() > 0 ? activePlayer.getDuration() : 1);
            }
            editor.apply();

            updateHistorialList();
            Log.i(TAG, "Recent podcast saved: " + currentName);
        }

        if (mediaSession != null) {
            mediaSession.notifyChildrenChanged("recents", Integer.MAX_VALUE, null);
            mediaSession.notifyChildrenChanged("historial", Integer.MAX_VALUE, null);
        }
    }

    private void updateHistorialList() {
        Player activePlayer = getActivePlayer();
        if (activePlayer == null || currentUrl == null) return;

        SharedPreferences sharedPreferences = getSharedPreferences("Historial", MODE_PRIVATE);
        Gson gson = new Gson();
        String json = sharedPreferences.getString("courses", null);
        Type type = new TypeToken<ArrayList<HistorialAdapter>>() {}.getType();
        ArrayList<HistorialAdapter> courseModalArrayList = gson.fromJson(json, type);

        if (courseModalArrayList == null) {
            courseModalArrayList = new ArrayList<>();
        }

        for (int i = 0; i < courseModalArrayList.size(); i++) {
            if (courseModalArrayList.get(i).getName().equals(currentName)) {
                courseModalArrayList.remove(i);
                break;
            }
        }

        courseModalArrayList.add(new HistorialAdapter(
                currentName,
                currentUrl,
                originalImage,
                activePlayer.getCurrentPosition(),
                activePlayer.getDuration() > 0 ? activePlayer.getDuration() : 1
        ));

        sharedPreferences.edit().putString("courses", gson.toJson(courseModalArrayList)).apply();
    }

    private void startProgressUpdates() {
        if (progressExecutor != null) {
            progressExecutor.shutdownNow();
        }
        progressExecutor = Executors.newSingleThreadScheduledExecutor();
        progressExecutor.scheduleWithFixedDelay(this::saveRecent, 10, 10, TimeUnit.SECONDS);
    }

    @Override
    public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
        Log.i(TAG, "onMediaItemTransition: reason=" + reason);
        updateSessionLayout();
    }

    @Override
    public void onPlayerError(androidx.media3.common.PlaybackException error) {
        String errorMsg = error.getMessage() != null ? error.getMessage() : "Error de reproducció";
        Log.e(TAG, "Player error: " + errorMsg, error);

        isErrorState = true;
        String baseTitle = currentName != null ? currentName : "Ràdio";
        errorTitleCached = "ERROR: " + errorMsg + " - " + baseTitle;
        updateMetadata(errorTitleCached, "Reintentant connexió...", currentImage);

        bufferingHandler.removeCallbacks(bufferingTimeoutRunnable);
        android.os.Handler retryHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        retryHandler.postDelayed(() -> {
            Player activePlayer = getActivePlayer();
            if (activePlayer != null && currentUrl != null) {
                Log.i(TAG, "Retrying playback after error...");
                try {
                    activePlayer.prepare();
                    activePlayer.play();
                } catch (Exception e) {
                    Log.e(TAG, "Error retry failed", e);
                }
            }
        }, 2000);
    }

    private void handleCastStart(CastSession session) {
        // Managed by CastPlayer SessionAvailabilityListener
    }

    private long getSavedPosition(String url, String name) {
        Log.i(TAG, "getSavedPosition: searching for url=" + url + ", name=" + name);
        SharedPreferences historyPrefs = getSharedPreferences("Historial", MODE_PRIVATE);
        String historyJson = historyPrefs.getString("courses", null);
        if (historyJson != null) {
            try {
                ArrayList<HistorialAdapter> historyList = new Gson().fromJson(historyJson, new TypeToken<ArrayList<HistorialAdapter>>() {
                }.getType());
                if (historyList != null) {
                    for (HistorialAdapter hist : historyList) {
                        Log.i(TAG, "getSavedPosition: checking history item: name=" + hist.getName() + ", url=" + hist.getUrl() + ", now=" + hist.getNow() + ", tot=" + hist.getTot());
                        if ((url != null && !url.isEmpty() && hist.getUrl() != null && hist.getUrl().equals(url)) ||
                            (name != null && !name.isEmpty() && hist.getName() != null && hist.getName().equals(name))) {
                            Log.i(TAG, "getSavedPosition: MATCH FOUND! now=" + hist.getNow());
                            return hist.getNow();
                        }
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error recuperant lloc de l'historial", e);
            }
        }
        Log.i(TAG, "getSavedPosition: no match found, returning 0");
        return 0;
    }

    @Override
    public void onDestroy() {
        saveRecent();
        bufferingHandler.removeCallbacks(bufferingTimeoutRunnable);
        if (castPlayer != null) {
            castPlayer.release();
            castPlayer = null;
        }
        if (exoPlayer != null) {
            exoPlayer.release();
            exoPlayer = null;
        }
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (sessionManager != null && sessionManagerListener != null) {
            sessionManager.removeSessionManagerListener(sessionManagerListener, CastSession.class);
        }
        if (epgExecutor != null) epgExecutor.shutdownNow();
        if (progressExecutor != null) progressExecutor.shutdownNow();
        staticPlayer = null;
        staticMediaSession = null;
        super.onDestroy();
    }
    public void saveRadiosToPreferences(String json) {
        SharedPreferences prefs = getApplicationContext().getSharedPreferences("Radios", Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("radios_data", json);
        editor.apply();
        Log.i(TAG,"Guardant ràdios");
    }
}
