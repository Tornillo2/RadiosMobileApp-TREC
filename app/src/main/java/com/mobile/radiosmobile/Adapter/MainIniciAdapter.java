package com.mobile.radiosmobile.Adapter;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.PlaybackHelper;
import com.squareup.picasso.Picasso;

import java.util.List;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class MainIniciAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private List<MainIniciItem> items;
    private Context context;
    private Handler sliderHandler = new Handler(Looper.getMainLooper());

    public MainIniciAdapter(Context context, List<MainIniciItem> items) {
        this.context = context;
        this.items = items;
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(context);
        switch (viewType) {
            case MainIniciItem.TYPE_SLIDE:
                return new SlideViewHolder(inflater.inflate(R.layout.item_slide, parent, false));
            case MainIniciItem.TYPE_RADIOS:
            case MainIniciItem.TYPE_PODCASTS:
            case MainIniciItem.TYPE_LIST:
                return new HorizontalListViewHolder(inflater.inflate(R.layout.item_horizontal_list, parent, false));
            case MainIniciItem.TYPE_IMAGE:
                return new ImageViewHolder(inflater.inflate(R.layout.item_image, parent, false));
            default:
                throw new IllegalArgumentException("Invalid view type");
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        MainIniciItem item = items.get(position);
        switch (holder.getItemViewType()) {
            case MainIniciItem.TYPE_SLIDE:
                bindSlide((SlideViewHolder) holder, item);
                break;
            case MainIniciItem.TYPE_RADIOS:
                bindRadios((HorizontalListViewHolder) holder, item);
                break;
            case MainIniciItem.TYPE_PODCASTS:
                bindPodcasts((HorizontalListViewHolder) holder, item);
                break;
            case MainIniciItem.TYPE_LIST:
                bindList((HorizontalListViewHolder) holder, item);
                break;
            case MainIniciItem.TYPE_IMAGE:
                bindImage((ImageViewHolder) holder, item);
                break;
        }
    }

    private void bindSlide(SlideViewHolder holder, MainIniciItem item) {
        List<Novetats> novetatsList = (List<Novetats>) item.getData();
        String[] images = new String[novetatsList.size()];
        String[] names = new String[novetatsList.size()];
        for (int i = 0; i < novetatsList.size(); i++) {
            images[i] = novetatsList.get(i).getImatge();
            names[i] = novetatsList.get(i).getName();
        }

        if (holder.recyclerView.getAdapter() instanceof NovetatsAdapter) {
            holder.adapter = (NovetatsAdapter) holder.recyclerView.getAdapter();
            holder.adapter.updateData(images, names);
        } else {
            holder.adapter = new NovetatsAdapter(context, images, names);
            holder.recyclerView.setAdapter(holder.adapter);
        }

        // Auto-slide logic
        if (holder.sliderRunnable != null) {
            sliderHandler.removeCallbacks(holder.sliderRunnable);
        }
        
        holder.sliderRunnable = new Runnable() {
            @Override
            public void run() {
                if (holder.recyclerView != null && holder.adapter != null && holder.adapter.getItemCount() > 0) {
                    int nextItem = (holder.getCurrentPosition() + 1) % holder.adapter.getItemCount();
                    holder.recyclerView.smoothScrollToPosition(nextItem);
                    sliderHandler.postDelayed(this, 5000);
                }
            }
        };
        sliderHandler.postDelayed(holder.sliderRunnable, 5000);
    }

    private void bindRadios(HorizontalListViewHolder holder, MainIniciItem item) {
        holder.title.setText(item.getTitle() != null ? item.getTitle() : "RÀDIOS");
        List<Radios> radiosList = (List<Radios>) item.getData();
        if (holder.recyclerView.getAdapter() instanceof RadiosAdapter) {
            ((RadiosAdapter) holder.recyclerView.getAdapter()).updateData(radiosList);
        } else {
            RadiosAdapter adapter = new RadiosAdapter(context, radiosList);
            holder.recyclerView.setAdapter(adapter);
        }
    }

    private void bindPodcasts(HorizontalListViewHolder holder, MainIniciItem item) {
        holder.title.setText(item.getTitle() != null ? item.getTitle() : "PÒDCASTS");
        List<Podcasts> podcastsList = (List<Podcasts>) item.getData();
        if (holder.recyclerView.getAdapter() instanceof PodcastsAdapter) {
            ((PodcastsAdapter) holder.recyclerView.getAdapter()).updateData(podcastsList);
        } else {
            PodcastsAdapter adapter = new PodcastsAdapter(context, podcastsList);
            holder.recyclerView.setAdapter(adapter);
        }
    }

    private void bindList(HorizontalListViewHolder holder, MainIniciItem item) {
        holder.title.setText(item.getTitle());
        List<ListItems> itemsList = (List<ListItems>) item.getData();
        if (holder.recyclerView.getAdapter() instanceof ListAdapter) {
            ((ListAdapter) holder.recyclerView.getAdapter()).updateData(itemsList);
        } else {
            ListAdapter adapter = new ListAdapter(context, itemsList, item.isWithNumbers());
            holder.recyclerView.setAdapter(adapter);
        }
    }

    private void bindImage(ImageViewHolder holder, MainIniciItem item) {
        if (item.getTitle() != null) {
            holder.title.setText(item.getTitle());
            holder.title.setVisibility(View.VISIBLE);
        } else {
            holder.title.setVisibility(View.GONE);
        }
        Picasso.get().load(item.getUrlImage()).placeholder(R.drawable.tune).error(R.drawable.tune).into(holder.imageView);
        holder.imageView.setOnClickListener(v -> {
            switch (item.getTypeStation()) {
                case "podcast":
                    PlaybackHelper.play(context, item.getUrlAudio(), item.getNameStation(), item.getUrlImageStation(), "podcast", null, 0, true);
                    break;
                case "radio":
                    PlaybackHelper.play(context, item.getUrlAudio(), item.getNameStation(), item.getUrlImageStation(), "radio", item.getEpgStation(), 0, false);
                    break;
                default:
                    break;
            }
        });
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        if (holder instanceof SlideViewHolder) {
            SlideViewHolder slideHolder = (SlideViewHolder) holder;
            if (slideHolder.sliderRunnable != null) {
                sliderHandler.removeCallbacks(slideHolder.sliderRunnable);
            }
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class SlideViewHolder extends RecyclerView.ViewHolder {
        RecyclerView recyclerView;
        Runnable sliderRunnable;
        NovetatsAdapter adapter;
        LinearLayoutManager layoutManager;

        SlideViewHolder(View itemView) {
            super(itemView);
            recyclerView = itemView.findViewById(R.id.recyclerViewSlide);
            layoutManager = new LinearLayoutManager(itemView.getContext(), LinearLayoutManager.HORIZONTAL, false);
            recyclerView.setLayoutManager(layoutManager);
            recyclerView.setNestedScrollingEnabled(false);

            PagerSnapHelper snapHelper = new PagerSnapHelper();
            snapHelper.attachToRecyclerView(recyclerView);
        }

        public int getCurrentPosition() {
            int pos = layoutManager.findFirstVisibleItemPosition();
            return pos != RecyclerView.NO_POSITION ? pos : 0;
        }
    }

    static class HorizontalListViewHolder extends RecyclerView.ViewHolder {
        TextView title;
        RecyclerView recyclerView;
        HorizontalListViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.textViewTitle);
            recyclerView = itemView.findViewById(R.id.recyclerViewHorizontal);
            LinearLayoutManager lm = new LinearLayoutManager(itemView.getContext(), LinearLayoutManager.HORIZONTAL, false);
            lm.setInitialPrefetchItemCount(5);
            recyclerView.setLayoutManager(lm);
            recyclerView.setNestedScrollingEnabled(false);
        }
    }

    static class ImageViewHolder extends RecyclerView.ViewHolder {
        TextView title;
        RoundedImageView imageView;
        ImageViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.textViewImageName);
            imageView = itemView.findViewById(R.id.roundedImageView);
        }
    }
}
