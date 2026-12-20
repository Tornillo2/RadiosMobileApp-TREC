package com.mobile.radiosmobile.Services;

import android.content.Context;
import android.content.Intent;
import androidx.core.content.ContextCompat;
import androidx.media3.common.util.UnstableApi;
import com.mobile.radiosmobile.Activities.MainActivity;

@UnstableApi
public class PlaybackHelper {

    public static void play(Context context, String url, String name, String image, String queEs, String epg, long position, boolean canRewind) {
        play(context, url, name, image, queEs, epg, position, canRewind, -1);
    }

    public static void play(Context context, String url, String name, String image, String queEs, String epg, long position, boolean canRewind, int index) {
        Intent serviceIntent = new Intent(context, ExoplayerService.class);
        serviceIntent.putExtra("url_music", url);
        serviceIntent.putExtra("name", name);
        serviceIntent.putExtra("image", image);
        serviceIntent.putExtra("que_es", queEs);
        if (epg != null) serviceIntent.putExtra("epg", epg);
        if (position > 0) serviceIntent.putExtra("lloc", position);
        serviceIntent.putExtra("can_rewind", canRewind);
        if (index != -1) serviceIntent.putExtra("index", index);
        
        ContextCompat.startForegroundService(context, serviceIntent);
        
        // Ensure MainActivity is shown and can expand the player
        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("expand_player", true);
        context.startActivity(intent);
    }
}
