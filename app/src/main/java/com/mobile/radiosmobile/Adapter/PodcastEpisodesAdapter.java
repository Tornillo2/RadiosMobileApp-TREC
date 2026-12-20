package com.mobile.radiosmobile.Adapter;

import android.content.Context;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.R;
import com.squareup.picasso.Picasso;

import java.util.List;

public class PodcastEpisodesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_EPISODE = 1;

    private final Context context;
    private List<RSSAdapter> episodes;
    private final OnEpisodeClickListener clickListener;
    private final OnEpisodeLongClickListener longClickListener;

    private String headerTitle = "";
    private CharSequence headerDesc = "";
    private String headerImage = "";
    private boolean hasHeader = false;

    public interface OnEpisodeClickListener {
        void onEpisodeClick(RSSAdapter episode);
    }

    public interface OnEpisodeLongClickListener {
        void onEpisodeLongClick(RSSAdapter episode, View view);
    }

    public PodcastEpisodesAdapter(Context context, List<RSSAdapter> episodes, OnEpisodeClickListener clickListener, OnEpisodeLongClickListener longClickListener) {
        this.context = context;
        this.episodes = episodes;
        this.clickListener = clickListener;
        this.longClickListener = longClickListener;
    }

    public void setHeaderData(String title, CharSequence desc, String image) {
        this.headerTitle = title;
        this.headerDesc = desc;
        this.headerImage = image;
        this.hasHeader = true;
    }

    public void updateData(List<RSSAdapter> newEpisodes) {
        this.episodes = newEpisodes;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        if (hasHeader && position == 0) {
            return TYPE_HEADER;
        }
        return TYPE_EPISODE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_HEADER) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_podcast_header, parent, false);
            return new HeaderViewHolder(view);
        } else {
            View view = LayoutInflater.from(context).inflate(R.layout.item_podcast_episode, parent, false);
            return new EpisodeViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (getItemViewType(position) == TYPE_HEADER) {
            HeaderViewHolder headerHolder = (HeaderViewHolder) holder;
            headerHolder.titlePodcast.setText(headerTitle);
            headerHolder.descPodcast.setText(headerDesc);

            if (headerImage != null && !headerImage.isEmpty()) {
                Glide.with(context)
                        .load(Uri.parse(headerImage))
                        .placeholder(R.drawable.tune)
                        .error(R.drawable.tune)
                        .into(headerHolder.imagePodcast);
            } else {
                headerHolder.imagePodcast.setImageResource(R.drawable.tune);
            }
        } else {
            int episodeIndex = hasHeader ? position - 1 : position;
            if (episodeIndex < 0 || episodeIndex >= episodes.size()) return;

            RSSAdapter episode = episodes.get(episodeIndex);
            EpisodeViewHolder episodeHolder = (EpisodeViewHolder) holder;
            episodeHolder.name.setText(episode.getName());
            episodeHolder.name.setSelected(true);

            if (episode.getImatge() != null && !episode.getImatge().isEmpty()) {
                Picasso.get().load(episode.getImatge())
                        .placeholder(R.drawable.tune)
                        .error(R.drawable.tune)
                        .resize(120, 120)
                        .centerCrop()
                        .into(episodeHolder.imageView);
            } else {
                episodeHolder.imageView.setImageResource(R.drawable.tune);
            }

            episodeHolder.itemView.setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onEpisodeClick(episode);
                }
            });

            episodeHolder.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) {
                    longClickListener.onEpisodeLongClick(episode, v);
                    return true;
                }
                return false;
            });
        }
    }

    @Override
    public int getItemCount() {
        int count = episodes != null ? episodes.size() : 0;
        return hasHeader ? count + 1 : count;
    }

    public static class HeaderViewHolder extends RecyclerView.ViewHolder {
        ImageView imagePodcast;
        TextView titlePodcast;
        TextView descPodcast;

        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            imagePodcast = itemView.findViewById(R.id.image_podcast);
            titlePodcast = itemView.findViewById(R.id.name_podcast);
            descPodcast = itemView.findViewById(R.id.desc_podcast);
        }
    }

    public static class EpisodeViewHolder extends RecyclerView.ViewHolder {
        RoundedImageView imageView;
        TextView name;

        public EpisodeViewHolder(@NonNull View itemView) {
            super(itemView);
            imageView = itemView.findViewById(R.id.image_podcast_info);
            name = itemView.findViewById(R.id.name);
        }
    }
}
