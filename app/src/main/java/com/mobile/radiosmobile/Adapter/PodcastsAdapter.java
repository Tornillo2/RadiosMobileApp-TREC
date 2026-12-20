package com.mobile.radiosmobile.Adapter;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.Fragments.PodcastRssFragment;
import com.mobile.radiosmobile.R;
import com.squareup.picasso.Picasso;

import java.util.List;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class PodcastsAdapter extends RecyclerView.Adapter<PodcastsAdapter.ViewHolder> {
    private List<Podcasts> podcasts;
    private Context context;

    public PodcastsAdapter(Context context, List<Podcasts> podcasts) {
        this.context = context;
        this.podcasts = podcasts;
    }

    public void updateData(List<Podcasts> newPodcasts) {
        this.podcasts = newPodcasts;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.model_poodcasts, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Podcasts podcast = podcasts.get(position);
        
        holder.badge.setVisibility(View.GONE);
        Picasso.get().load(podcast.getImage())
                .placeholder(R.drawable.tune)
                .error(R.drawable.tune)
                .fit()
                .centerInside()
                .into(holder.imatge);
        
        holder.nom_radio.setText(podcast.getName());
        holder.nom_radio.setSelected(true);

        holder.itemView.setOnClickListener(v -> {
            if (podcast.getType().equals("rss")) {
                PodcastRssFragment fragment = PodcastRssFragment.newInstance(podcast.getUrl(), podcast.getName());
                if (context instanceof androidx.fragment.app.FragmentActivity) {
                    androidx.fragment.app.FragmentActivity activity = (androidx.fragment.app.FragmentActivity) context;
                    activity.getSupportFragmentManager()
                            .beginTransaction()
                            .replace(R.id.nav_host_fragment_activity_main, fragment)
                            .addToBackStack(null)
                            .commit();
                }
            } else {
                Toast.makeText(context, "Format de podcast no compatible", Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public int getItemCount() {
        return podcasts != null ? podcasts.size() : 0;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        RoundedImageView imatge;
        TextView nom_radio;
        TextView badge;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imatge = itemView.findViewById(R.id.imatge_podcast);
            nom_radio = itemView.findViewById(R.id.nom_podcast);
            badge = itemView.findViewById(R.id.badgeTextView);
        }
    }
}
