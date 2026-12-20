package com.mobile.radiosmobile.Fragments;

import android.content.ComponentName;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.google.android.material.button.MaterialButton;
import com.mobile.radiosmobile.Components.WavySlider;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.ExoplayerService;

import java.util.Locale;

@UnstableApi
public class Reproduint extends Fragment {
    private static final String TAG = "Reproduint";
    
    private Player player;
    private MediaController mediaController;
    private ListenableFuture<MediaController> controllerFuture;

    private ImageView icon;
    private WavySlider seekBar;
    private TextView nom;
    private TextView desc;
    private MaterialButton playPause;
    private MaterialButton endarrere;
    private MaterialButton endavant;
    private View layout;
    
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updateProgressAction = this::updateProgress;
    
    private long seekForwardTime = 30000;
    private long seekBackwardTime = 10000;
    private float width;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_reproduint, container, false);

        seekBar = root.findViewById(R.id.seekBar);
        icon = root.findViewById(R.id.imageView2);
        nom = root.findViewById(R.id.nom_musica);
        desc = root.findViewById(R.id.desc_musica);
        layout = root.findViewById(R.id.layout_reproductor);
        playPause = root.findViewById(R.id.play_pause);
        endarrere = root.findViewById(R.id.endarrere_10);
        endavant = root.findViewById(R.id.endavant_30);

        nom.setSelected(true);
        updateOrientationMetrics();

        setupListeners();

        return root;
    }

    private void setupListeners() {
        playPause.setOnClickListener(v -> {
            if (player != null) {
                if (player.isPlaying()) player.pause();
                else player.play();
            }
        });

        endarrere.setOnClickListener(v -> {
            if (player != null) {
                player.seekTo(Math.max(0, player.getCurrentPosition() - seekBackwardTime));
            }
        });

        endavant.setOnClickListener(v -> {
            if (player != null) {
                player.seekTo(Math.min(player.getDuration(), player.getCurrentPosition() + seekForwardTime));
            }
        });

        seekBar.addOnChangeListener(new WavySlider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull WavySlider slider, float v, boolean fromUser) {
                if (fromUser && player != null) {
                    player.seekTo((long) v);
                }
            }
        });
    }

    private void updateProgress() {
        if (player != null) {
            long position = player.getCurrentPosition();
            long duration = player.getDuration();
            
            // DETERMINAR SI ÉS LIVE O PODCAST/CANÇÓ
            boolean isPodcast = false;
            MediaMetadata metadata = player.getMediaMetadata();
            
            // 1. MediaType (més robust en Media3)
            if (metadata.mediaType != null) {
                int type = metadata.mediaType;
                if (type == MediaMetadata.MEDIA_TYPE_PODCAST || type == MediaMetadata.MEDIA_TYPE_MUSIC) {
                    isPodcast = true;
                }
            }
            
            // 2. Extras (Item, Metadata o Session)
            if (!isPodcast) {
                String qItem = (player.getCurrentMediaItem() != null && player.getCurrentMediaItem().mediaMetadata.extras != null) 
                        ? player.getCurrentMediaItem().mediaMetadata.extras.getString("que_es") : null;
                String qMeta = (metadata.extras != null) ? metadata.extras.getString("que_es") : null;
                String qSess = (mediaController != null) ? mediaController.getSessionExtras().getString("que_es") : null;
                
                if ("podcast".equals(qItem) || "podcast".equals(qMeta) || "podcast".equals(qSess)) {
                    isPodcast = true;
                }
            }
            
            // 3. Fallback per durada: si té durada vàlida, segur que no és live
            if (!isPodcast && duration > 0 && duration != Long.MAX_VALUE) {
                isPodcast = true;
            }

            seekBar.setVisibility(View.VISIBLE);
            if (isPodcast) {
                seekBar.setLive(false);
                if (duration > 0 && duration != Long.MAX_VALUE) {
                    seekBar.setValueTo(duration);
                    seekBar.setValue(position);
                }
            } else {
                // For live streams, show a full-width wave
                seekBar.setLive(true);
            }



            seekBar.setAnimating(player.isPlaying());
            
            if (player.isPlaying()) {
                handler.removeCallbacks(updateProgressAction);
                handler.postDelayed(updateProgressAction, 1000);
            }
        }
    }






    private void updateOrientationMetrics() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int orientation = getResources().getConfiguration().orientation;
        width = (orientation == Configuration.ORIENTATION_LANDSCAPE) ? metrics.xdpi * 4 : metrics.xdpi * 2;
    }

    @Override
    public void onStart() {
        super.onStart();
        initializeController();
    }

    private void initializeController() {
        Context context = getContext();
        if (context == null) return;

        SessionToken sessionToken = new SessionToken(context, new ComponentName(context, ExoplayerService.class));
        controllerFuture = new MediaController.Builder(context, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                player = mediaController;
                player.addListener(new Player.Listener() {
                    @Override
                    public void onIsPlayingChanged(boolean isPlaying) {
                        playPause.setIconResource(isPlaying ? R.drawable.pause : R.drawable.play);
                        seekBar.setAnimating(isPlaying);
                        if (isPlaying) handler.post(updateProgressAction);
                        else handler.removeCallbacks(updateProgressAction);
                    }

                    @Override
                    public void onMediaMetadataChanged(@NonNull MediaMetadata metadata) {
                        updateUI(metadata);
                    }
                    
                    @Override
                    public void onPlaybackStateChanged(int playbackState) {
                        if (playbackState == Player.STATE_READY) {
                            long duration = player.getDuration();
                            if (duration > 0 && duration != Long.MAX_VALUE) {
                                seekBar.setValueTo(duration);
                            }
                            updateProgress();
                        }
                    }
                });
                updateUI(player.getMediaMetadata());
                if (player.isPlaying()) handler.post(updateProgressAction);
            } catch (Exception e) {
                Log.e(TAG, "Controller connection failed", e);
            }
        }, MoreExecutors.directExecutor());
    }

    private Uri currentArtworkUri = null;
    private void updateUI(MediaMetadata metadata) {
        if (metadata.title != null) nom.setText(metadata.title);
        if (metadata.artist != null) desc.setText(metadata.artist);
        else if (metadata.albumTitle != null) desc.setText(metadata.albumTitle);
        
        if (metadata.artworkUri != null && !metadata.artworkUri.equals(currentArtworkUri)) {
            currentArtworkUri = metadata.artworkUri;
            Glide.with(this)
                .asBitmap()
                .load(metadata.artworkUri)
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                        icon.setImageBitmap(resource);
                        updateBackgroundTint(resource);
                    }
                    @Override public void onLoadCleared(@Nullable Drawable placeholder) {}
                });
        }
    }

    private void updateBackgroundTint(Bitmap bitmap) {
        int colorVal = getDominantColor(bitmap);

        // 1. Detectar si el tema d'Android és clar o fosc
        int nightModeFlags = getContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        boolean isLightTheme = (nightModeFlags != Configuration.UI_MODE_NIGHT_YES);

        // Si és tema clar: comença a dalt amb Blanc i text Negre
        // Si és tema fosc: comença a dalt amb Negre i text Blanc
        int textColor = isLightTheme ? Color.BLACK : Color.WHITE;
        int gradientStartColor = isLightTheme ? Color.WHITE : Color.BLACK;

        nom.setTextColor(textColor);
        desc.setTextColor(textColor);

        // 2. Generar les 2 tonalitats més fosques a partir del color principal
        float[] hsv = new float[3];
        Color.colorToHSV(colorVal, hsv);

        // Tonalitat 1: 30% més fosca
        float[] hsv1 = hsv.clone();
        hsv1[2] *= 0.7f;
        int darkerColor1 = Color.HSVToColor(hsv1);

        // Tonalitat 2: 60% més fosca
        float[] hsv2 = hsv.clone();
        hsv2[2] *= 0.4f;
        int darkerColor2 = Color.HSVToColor(hsv2);

        // 3. Gradient vertical: de DALT (Blanc/Negre segons tema UI) a BAIX (Color imatge)
        layout.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { gradientStartColor, colorVal }
        ));

        // 4. Color dels controls (Slider i Botons)
        int sliderColor = darkerColor1;
        if (hsv1[2] < 0.3f && textColor == Color.WHITE) {
            sliderColor = Color.WHITE;
        }

        seekBar.setTrackColor(sliderColor);

        ColorStateList tintList = ColorStateList.valueOf(sliderColor);
        endarrere.setBackgroundTintList(tintList);
        playPause.setBackgroundTintList(tintList);
        endavant.setBackgroundTintList(tintList);

        ColorStateList tintList2 = ColorStateList.valueOf(darkerColor2);
        endarrere.setIconTint(tintList2);
        playPause.setIconTint(tintList2);
        endavant.setIconTint(tintList2);

        Drawable unwrappedDrawable = AppCompatResources.getDrawable(requireContext(), R.drawable.color);
        if (unwrappedDrawable != null) {
            Drawable wrappedDrawable = DrawableCompat.wrap(unwrappedDrawable);
            DrawableCompat.setTint(wrappedDrawable, colorVal);
            View colorView = rootView().findViewById(R.id.color);
            if (colorView != null) colorView.setBackground(wrappedDrawable);
        }
    }

    private View rootView() { return getView() != null ? getView() : layout; }

    public static int getDominantColor(Bitmap bitmap) {
        if (null == bitmap) return Color.TRANSPARENT;
        
        // Optimize: scale down bitmap to a very small size for faster processing
        Bitmap smallBitmap = Bitmap.createScaledBitmap(bitmap, 40, 40, false);
        
        int redBucket = 0, greenBucket = 0, blueBucket = 0, alphaBucket = 0;
        int width = smallBitmap.getWidth(), height = smallBitmap.getHeight();
        int[] pixels = new int[width * height];
        smallBitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        
        for (int pixel : pixels) {
            redBucket += (pixel >> 16) & 0xFF;
            greenBucket += (pixel >> 8) & 0xFF;
            blueBucket += (pixel & 0xFF);
            alphaBucket += (pixel >>> 24);
        }
        
        int count = pixels.length;
        if (smallBitmap != bitmap) smallBitmap.recycle();
        
        return Color.argb(alphaBucket / count, redBucket / count, greenBucket / count, blueBucket / count);
    }

    @Override
    public void onStop() {
        super.onStop();
        handler.removeCallbacks(updateProgressAction);
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
    }
}
