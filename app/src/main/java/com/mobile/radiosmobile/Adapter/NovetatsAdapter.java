package com.mobile.radiosmobile.Adapter;

import android.app.Dialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.makeramen.roundedimageview.RoundedImageView;
import com.mobile.radiosmobile.R;
import com.squareup.picasso.Picasso;

public class NovetatsAdapter extends RecyclerView.Adapter<NovetatsAdapter.ViewHolder> {

    private Context mContext;
    private String[] mImageResources;
    private String[] mNames;

    public NovetatsAdapter(Context context, String[] imageResources, String[] names) {
        mContext = context;
        mImageResources = imageResources;
        mNames = names;
    }

    public void updateData(String[] imageResources, String[] names) {
        mImageResources = imageResources;
        mNames = names;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(mContext).inflate(R.layout.slide_view_item, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Picasso.get().load(mImageResources[position])
                .into(holder.imageView);
        holder.desc.setText(mNames[position]);
        holder.desc.setSelected(true);

        holder.imageView.setOnClickListener(v -> {
            Dialog dialog = new Dialog(mContext);
            dialog.setContentView(R.layout.dialog);
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dialog.setCancelable(false);
            dialog.getWindow().getAttributes().windowAnimations = R.style.animation;

            RoundedImageView roundedImageView = dialog.findViewById(R.id.slide_view_image);
            Picasso.get().load(mImageResources[position]).into(roundedImageView);

            TextView textView = dialog.findViewById(R.id.textview);
            textView.setText(mNames[position]);

            ImageButton imageButton = dialog.findViewById(R.id.close);
            imageButton.setOnClickListener(v1 -> dialog.dismiss());

            dialog.show();
        });
    }

    @Override
    public int getItemCount() {
        return mImageResources.length;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView imageView;
        TextView desc;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            imageView = itemView.findViewById(R.id.slide_view_image);
            desc = itemView.findViewById(R.id.desc);
        }
    }
}
