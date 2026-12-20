package com.mobile.radiosmobile.Adapter;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.cast.MediaInfo;
import com.google.android.gms.cast.MediaMetadata;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import com.google.android.gms.common.images.WebImage;
import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.ExoplayerService;
import com.mobile.radiosmobile.Services.PlaybackHelper;
import com.squareup.picasso.Picasso;

import java.util.List;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class RadiosAdapter extends RecyclerView.Adapter<RadiosAdapter.ViewHolder> {
    private List<Radios> radios;
    private Context context;

    public RadiosAdapter(Context context, List<Radios> radios) {
        this.context = context;
        this.radios = radios;
    }

    public void updateData(List<Radios> newRadios) {
        this.radios = newRadios;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.model_radio, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Radios radio = radios.get(position);
        
        Picasso.get().load(radio.getUrl_logo())
                .placeholder(R.drawable.tune)
                .error(R.drawable.tune)
                .fit()
                .centerInside()
                .into(holder.imatge);
        
        holder.nom_radio.setText(radio.getNom());
        holder.nom_radio.setSelected(true);

        if (radio.getCan_rewind()) {
            holder.can_rewind.setVisibility(View.VISIBLE);
        } else {
            holder.can_rewind.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            startPlayback(radio, position);
        });
    }

    @Override
    public int getItemCount() {
        return radios != null ? radios.size() : 0;
    }

    private void startPlayback(Radios radio, int index) {
        PlaybackHelper.play(context, radio.getUrl_musica(), radio.getNom(), radio.getUrl_logo(), "radio", radio.getUrl_epg(), 0, radio.getCan_rewind(), index);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        RoundedImageView imatge;
        TextView nom_radio;
        ImageView can_rewind;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imatge = itemView.findViewById(R.id.imatge_podcast);
            nom_radio = itemView.findViewById(R.id.nom_podcast);
            can_rewind = itemView.findViewById(R.id.can_rewind);
        }
    }
}
