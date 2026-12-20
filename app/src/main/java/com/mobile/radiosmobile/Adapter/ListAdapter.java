package com.mobile.radiosmobile.Adapter;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;

import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.Components.GradientTextView;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.PlaybackHelper;
import com.squareup.picasso.Picasso;

import java.util.List;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class ListAdapter extends RecyclerView.Adapter<ListAdapter.ViewHolder> {
    private List<ListItems> items;
    private Context context;
    private boolean with_numbers;

    public ListAdapter(Context context, List<ListItems> items, boolean with_numbers) {
        this.context = context;
        this.items = items;
        this.with_numbers = with_numbers;
    }

    public void updateData(List<ListItems> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.model_list, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ListItems item = items.get(position);
        
        if (item.getNew()) {
            holder.badge.setVisibility(View.VISIBLE);
        } else {
            holder.badge.setVisibility(View.GONE);
        }

        if (with_numbers) {
            boolean isDarkMode = isDarkModeEnabled();
            if (isDarkMode) {
                holder.number.setGradientColors(Color.parseColor("#001835"), Color.parseColor("#003066"));
            } else {
                holder.number.setGradientColors(Color.parseColor("#D2EDFF"), Color.parseColor("#95DAFF"));
            }

            ConstraintLayout.LayoutParams params = (ConstraintLayout.LayoutParams) holder.imatge.getLayoutParams();
            params.setMargins(dpToPx(42), 0, 0, 0);
            holder.imatge.setLayoutParams(params);
            
            holder.number.setText(String.valueOf(position + 1));
            holder.number.setVisibility(View.VISIBLE);
        } else {
            holder.number.setVisibility(View.GONE);
            ConstraintLayout.LayoutParams params = (ConstraintLayout.LayoutParams) holder.imatge.getLayoutParams();
            params.setMargins(0, 0, 0, 0);
            holder.imatge.setLayoutParams(params);
        }

        Picasso.get().load(item.getImage())
                .placeholder(R.drawable.tune)
                .error(R.drawable.tune)
                .fit()
                .centerInside()
                .into(holder.imatge);
        
        holder.nom_radio.setText(item.getName());
        holder.nom_radio.setSelected(true);

        holder.itemView.setOnClickListener(v -> {
            switch (item.getType()) {
                case "podcast":
                    PlaybackHelper.play(context, item.getUrl(), item.getName(), item.getImage(), "podcast", null, 0, true);
                    if (context instanceof Activity) {
                        ((Activity) context).overridePendingTransition(R.anim.right_in, R.anim.right_out);
                    }
                    break;
                case "radio":
                    PlaybackHelper.play(context, item.getUrl(), item.getName(), item.getImage(), "radio", null, 0, false);
                    if (context instanceof Activity) {
                        ((Activity) context).overridePendingTransition(R.anim.right_in, R.anim.right_out);
                    }
                    break;
                default:
                    Toast.makeText(context, "Format de reproducció no compatible", Toast.LENGTH_LONG).show();
                    break;
            }
        });
    }

    @Override
    public int getItemCount() {
        return items != null ? items.size() : 0;
    }

    private int dpToPx(int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    private boolean isDarkModeEnabled() {
        int nightModeFlags = context.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        RoundedImageView imatge;
        TextView nom_radio;
        TextView badge;
        GradientTextView number;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imatge = itemView.findViewById(R.id.imatge_list);
            nom_radio = itemView.findViewById(R.id.nom_list);
            badge = itemView.findViewById(R.id.badgeTextView);
            number = itemView.findViewById(R.id.number_list);
        }
    }
}
